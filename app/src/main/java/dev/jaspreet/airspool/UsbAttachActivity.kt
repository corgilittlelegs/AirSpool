package dev.jaspreet.airspool

import android.app.Activity
import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Bundle
import dev.jaspreet.airspool.service.ServerService
import dev.jaspreet.airspool.usb.UsbPrinterManager

/**
 * Transparent trampoline for `USB_DEVICE_ATTACHED` so plugging in a printer keeps Android's
 * USB auto-grant behavior without flashing or spawning a second `MainActivity` instance.
 *
 * Always calls [finish] unconditionally in [onCreate] (required by `Theme.NoDisplay`).
 */
class UsbAttachActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
                val usb = UsbPrinterManager(this)
                val device = usb.findPrinter()
                if (device != null && usb.hasPermission(device)) {
                    // Permission is already held (Android 14+ connectedDevice FGS requirement).
                    // Start ServerService directly with zero UI relaunch/flash.
                    val started = runCatching {
                        startForegroundService(Intent(this, ServerService::class.java))
                    }.isSuccess
                    if (!started) {
                        openMainActivityForUsbStart()
                    }
                } else {
                    // Need MainActivity's usbPermissionReceiver to prompt and start the service.
                    openMainActivityForUsbStart()
                }
            }
        } finally {
            finish()
        }
    }

    private fun openMainActivityForUsbStart() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_REQUEST_USB_START, true)
            },
        )
    }
}
