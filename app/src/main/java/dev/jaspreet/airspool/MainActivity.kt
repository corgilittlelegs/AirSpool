package dev.jaspreet.airspool

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.jaspreet.airspool.activity.ActivityLog
import dev.jaspreet.airspool.access.ClientAccessSettingsState
import dev.jaspreet.airspool.jobs.QueueState
import dev.jaspreet.airspool.scan.ScanToneSettingsState
import dev.jaspreet.airspool.service.ServerService
import dev.jaspreet.airspool.service.ServerState
import dev.jaspreet.airspool.ui.AirSpoolApp
import dev.jaspreet.airspool.ui.theme.AirSpoolTheme
import dev.jaspreet.airspool.ui.theme.ThemeSettingsState
import dev.jaspreet.airspool.usb.UsbPrinterManager

class MainActivity : AppCompatActivity() {

    // Runs after the user grants (or denies) the USB permission dialog triggered by
    // startServerIfPermitted() below. Never re-prompts on denial to avoid an infinite loop.
    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != UsbPrinterManager.ACTION_USB_PERMISSION) return
            startServerAfterPermissionResult()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Server works even if denied; user simply won't see the shade notification. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ClientAccessSettingsState.initialize(applicationContext)
        ThemeSettingsState.initialize(applicationContext)
        if (savedInstanceState == null) {
            requestNotificationPermissionIfNeeded()
        }

        // Setup the compose view and bind our state & action handlers
        setContent {
            val status by ServerState.status.collectAsStateWithLifecycle()
            val activityEntries by ActivityLog.entries.collectAsStateWithLifecycle()
            val queueEntries by QueueState.entries.collectAsStateWithLifecycle()
            val retryableJobIds by QueueState.retryableIds.collectAsStateWithLifecycle()
            val scanToneSettings by ScanToneSettingsState.settings.collectAsStateWithLifecycle()
            val clientAccessSettings by ClientAccessSettingsState.settings.collectAsStateWithLifecycle()
            val themeSettings by ThemeSettingsState.settings.collectAsStateWithLifecycle()

            AirSpoolTheme(themeSettings = themeSettings) {
                AirSpoolApp(
                    status = status,
                    scanToneSettings = scanToneSettings,
                    clientAccessSettings = clientAccessSettings,
                    themeSettings = themeSettings,
                    activityEntries = activityEntries,
                    queueEntries = queueEntries,
                    retryableJobIds = retryableJobIds,
                    onStartServerClick = { startServerIfPermitted() },
                    onStopServerClick = { stopService(Intent(this, ServerService::class.java)) },
                    onBatteryExemptionClick = { requestBatteryExemption() },
                    onCancelJob = { id -> QueueState.cancel(id) },
                    onRetryJob = { id ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            val newId = QueueState.retry(id)
                            if (newId == null) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Job no longer available to retry",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        }
                    },
                    onScanToneSettingsChange = { brightness, contrast ->
                        ScanToneSettingsState.update(brightness, contrast)
                    },
                    onClientAccessSave = ClientAccessSettingsState::save,
                    onThemeModeChange = ThemeSettingsState::setMode,
                    onDynamicColorChange = ThemeSettingsState::setDynamicColor,
                )
            }
        }

        ContextCompat.registerReceiver(
            this, usbPermissionReceiver, IntentFilter(UsbPrinterManager.ACTION_USB_PERMISSION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        if (savedInstanceState == null) {
            handleUsbAttachIntent(intent)
        }
    }

    // MainActivity is singleTask (see AndroidManifest.xml) so it is never duplicated.
    // USB_DEVICE_ATTACHED normally arrives through UsbAttachActivity, which only forwards
    // here (with EXTRA_REQUEST_USB_START) when permission is missing or FGS start failed.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUsbAttachIntent(intent)
    }

    private fun handleUsbAttachIntent(intent: Intent?) {
        if (intent?.action == "android.hardware.usb.action.USB_DEVICE_ATTACHED" ||
            intent?.getBooleanExtra(EXTRA_REQUEST_USB_START, false) == true
        ) {
            intent.removeExtra(EXTRA_REQUEST_USB_START)
            startServerIfPermitted()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(usbPermissionReceiver) }
        super.onDestroy()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun requestBatteryExemption() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Battery optimization is already disabled for this app", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
            )
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "Battery settings are unavailable on this device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startServerAfterPermissionResult() {
        val usb = UsbPrinterManager(this)
        val device = usb.findPrinter() ?: run {
            ServerState.update { it.copy(message = "No USB printer detected — plug one in and try again") }
            return
        }
        if (!usb.hasPermission(device)) {
            ServerState.update { it.copy(message = "USB permission denied — tap Start to try again") }
            return
        }
        startForegroundService(Intent(this, ServerService::class.java))
    }

    // Only calls startForegroundService() once USB permission for the printer is already
    // held — see the comment in ServerService.onStartCommand for why that ordering matters.
    // If permission isn't held yet, requests it and relies on usbPermissionReceiver to
    // handle the user's decision without looping on denial.
    private fun startServerIfPermitted() {
        val usb = UsbPrinterManager(this)
        val device = usb.findPrinter() ?: run {
            ServerState.update { it.copy(message = "No USB printer detected — plug one in and try again") }
            return
        }
        if (!usb.hasPermission(device)) {
            usb.requestPermission(device)
            return
        }
        startForegroundService(Intent(this, ServerService::class.java))
    }

    companion object {
        const val EXTRA_REQUEST_USB_START = "dev.jaspreet.airspool.EXTRA_REQUEST_USB_START"
    }
}
