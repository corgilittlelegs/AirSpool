package dev.jaspreet.airspool.ui

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.jaspreet.airspool.R
import dev.jaspreet.airspool.access.ClientAccessMode
import dev.jaspreet.airspool.access.ClientAccessSettings
import dev.jaspreet.airspool.activity.ActivityEntry
import dev.jaspreet.airspool.activity.ActivityKind
import dev.jaspreet.airspool.activity.ActivityStatus
import dev.jaspreet.airspool.jobs.JobState
import dev.jaspreet.airspool.jobs.QueueEntry
import dev.jaspreet.airspool.scan.ScanProgressPhase
import dev.jaspreet.airspool.scan.ScanTone
import dev.jaspreet.airspool.scan.ScanToneSettings
import dev.jaspreet.airspool.scan.SupplyCartridge
import dev.jaspreet.airspool.service.ScanProgress
import dev.jaspreet.airspool.service.ScanState
import dev.jaspreet.airspool.service.ServerStatus
import dev.jaspreet.airspool.ui.components.CmykShimmerBar
import dev.jaspreet.airspool.ui.components.PrintingIllustration
import dev.jaspreet.airspool.ui.components.ScanningIllustration
import dev.jaspreet.airspool.ui.components.UsbConnectionIllustration
import dev.jaspreet.airspool.ui.components.WarningIllustration
import dev.jaspreet.airspool.ui.components.WirelessSharingIllustration
import dev.jaspreet.airspool.ui.theme.AirSpoolThemeTokens
import dev.jaspreet.airspool.ui.theme.ThemeMode
import dev.jaspreet.airspool.ui.theme.ThemeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private enum class AirSpoolTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    ACTIVITY("Activity", Icons.Rounded.Timeline),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

private enum class HeroVisualState {
    OFFLINE,
    READY,
    PRINTING,
    SCANNING,
    WARNING,
}

private val TabEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AirSpoolApp(
    status: ServerStatus,
    scanToneSettings: ScanToneSettings,
    clientAccessSettings: ClientAccessSettings,
    themeSettings: ThemeSettings,
    activityEntries: List<ActivityEntry>,
    queueEntries: List<QueueEntry>,
    retryableJobIds: Set<Int> = emptySet(),
    onStartServerClick: () -> Unit,
    onStopServerClick: () -> Unit,
    onBatteryExemptionClick: () -> Unit,
    onCancelJob: (Int) -> Unit,
    onRetryJob: (Int) -> Unit,
    onScanToneSettingsChange: (brightness: Int, contrast: Int) -> Unit,
    onClientAccessSave: (restricted: Boolean, rules: String) -> String?,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val appName = stringResource(id = R.string.app_name)
    val versionName = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.1.0"
        } catch (_: Exception) {
            "0.1.0"
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(AirSpoolTab.HOME) }
    var showLicensesDialog by rememberSaveable { mutableStateOf(false) }
    var showClientAccessDialog by rememberSaveable { mutableStateOf(false) }
    var showToneSheet by rememberSaveable { mutableStateOf(false) }
    var licensesText by remember { mutableStateOf("") }

    // Retain last active status snapshot so stopping doesn't flash placeholders during transitions.
    var lastActiveStatus by remember { mutableStateOf(status) }
    if (status.running) lastActiveStatus = status

    // Shared 1-minute ticker for relative timestamps.
    var nowMinuteMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(queueEntries.isNotEmpty(), activityEntries.isNotEmpty()) {
        while (queueEntries.isNotEmpty() || activityEntries.isNotEmpty()) {
            nowMinuteMs = System.currentTimeMillis()
            delay(60_000L)
        }
    }

    // 1-second ticker while scanning so elapsed time stays live.
    val scanProgress = status.scanProgress
    var scanNowMs by remember(scanProgress?.startedAtMs, scanProgress?.phase) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(scanProgress?.startedAtMs, scanProgress?.phase, status.scanState) {
        while (scanProgress != null && status.scanState == ScanState.SCANNING) {
            scanNowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    LaunchedEffect(showLicensesDialog) {
        if (showLicensesDialog && licensesText.isEmpty()) {
            licensesText = withContext(Dispatchers.IO) {
                try {
                    context.assets.open("licenses/NOTICE.md").bufferedReader().use { it.readText() }
                } catch (_: Exception) {
                    "Error loading licenses notice."
                }
            }
        }
    }

    var isBatteryOptimizationIgnored by remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        mutableStateOf(pm.isIgnoringBatteryOptimizations(context.packageName))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                isBatteryOptimizationIgnored = pm.isIgnoringBatteryOptimizations(context.packageName)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasActiveJob = queueEntries.isNotEmpty() || activityEntries.any {
        it.status == ActivityStatus.PRINTING || it.status == ActivityStatus.SCANNING
    }
    val activeStatus = if (status.running) status else lastActiveStatus

    val sem = AirSpoolThemeTokens.semantic
    Scaffold(
        containerColor = sem.canvas,
        topBar = {
            AirSpoolTopBar(
                appName = appName,
                running = status.running,
                hasScan = status.scanState == ScanState.READY || status.scanState == ScanState.SCANNING,
            )
        },
        bottomBar = {
            FloatingPillNavBar(
                selectedTab = selectedTab,
                hasActiveActivity = hasActiveJob || status.scanState == ScanState.SCANNING,
                onSelect = { selectedTab = it },
            )
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (fadeIn(tween(240, easing = TabEase)) +
                    slideInHorizontally(tween(260, easing = TabEase)) { dir * it / 10 })
                    .togetherWith(
                        fadeOut(tween(180)) +
                            slideOutHorizontally(tween(200, easing = TabEase)) { -dir * it / 12 },
                    )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            label = "tab_content",
        ) { tab ->
            when (tab) {
                AirSpoolTab.HOME -> HomeTab(
                    status = status,
                    activeStatus = activeStatus,
                    queueEntries = queueEntries,
                    activityEntries = activityEntries,
                    scanToneSettings = scanToneSettings,
                    clientAccessSettings = clientAccessSettings,
                    isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
                    scanNowMs = scanNowMs,
                    onStartServerClick = onStartServerClick,
                    onStopServerClick = onStopServerClick,
                    onBatteryExemptionClick = onBatteryExemptionClick,
                    onOpenToneSheet = { showToneSheet = true },
                    onOpenActivity = { selectedTab = AirSpoolTab.ACTIVITY },
                )

                AirSpoolTab.ACTIVITY -> ActivityTab(
                    queueEntries = queueEntries,
                    activityEntries = activityEntries,
                    retryableJobIds = retryableJobIds,
                    nowMs = nowMinuteMs,
                    tier = activeStatus.tier,
                    onCancelJob = onCancelJob,
                    onRetryJob = onRetryJob,
                )

                AirSpoolTab.SETTINGS -> SettingsTab(
                    status = activeStatus,
                    versionName = versionName,
                    themeSettings = themeSettings,
                    scanToneSettings = scanToneSettings,
                    clientAccessSettings = clientAccessSettings,
                    isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onOpenClientAccess = { showClientAccessDialog = true },
                    onBatteryExemptionClick = onBatteryExemptionClick,
                    onOpenToneSheet = { showToneSheet = true },
                    onOpenLicenses = { showLicensesDialog = true },
                )
            }
        }
    }

    if (showToneSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showToneSheet = false },
            sheetState = sheetState,
            containerColor = sem.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            ScanToneSheetContent(
                settings = scanToneSettings,
                onChange = onScanToneSettingsChange,
                onDismiss = { showToneSheet = false },
            )
        }
    }

    if (showLicensesDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLicensesDialog = false },
            sheetState = sheetState,
            containerColor = sem.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            LicensesSheetContent(
                rawNotice = licensesText,
                onDismiss = { showLicensesDialog = false },
            )
        }
    }

    if (showClientAccessDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showClientAccessDialog = false },
            sheetState = sheetState,
            containerColor = sem.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            RestrictedAccessSheetContent(
                settings = clientAccessSettings,
                onDismiss = { showClientAccessDialog = false },
                onSave = { restricted, rules ->
                    onClientAccessSave(restricted, rules).also { error ->
                        if (error == null) showClientAccessDialog = false
                    }
                },
            )
        }
    }
}

@Composable
private fun AirSpoolTopBar(
    appName: String,
    running: Boolean,
    hasScan: Boolean,
) {
    val sem = AirSpoolThemeTokens.semantic
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(sem.canvas)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_stat_airspool),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = appName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        val pillBg by animateColorAsState(
            targetValue = if (running) sem.okContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            animationSpec = tween(260),
            label = "top_pill_bg",
        )
        val pillFg by animateColorAsState(
            targetValue = if (running) sem.ok else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = tween(260),
            label = "top_pill_fg",
        )
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(pillBg)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusDot(color = pillFg, pulsing = running)
            Text(
                text = when {
                    running && hasScan -> "IPP · eSCL"
                    running -> "LAN"
                    else -> "USB"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = pillFg,
            )
        }
    }
}

@Composable
private fun FloatingPillNavBar(
    selectedTab: AirSpoolTab,
    hasActiveActivity: Boolean,
    onSelect: (AirSpoolTab) -> Unit,
) {
    val sem = AirSpoolThemeTokens.semantic
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = sem.navBar,
            shadowElevation = 6.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AirSpoolTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    val bg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(220),
                        label = "nav_bg_${tab.name}",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(220),
                        label = "nav_fg_${tab.name}",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(tab) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = fg,
                                    modifier = Modifier.size(19.dp),
                                )
                                if (tab == AirSpoolTab.ACTIVITY && hasActiveActivity) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(sem.scan),
                                    )
                                }
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTab(
    status: ServerStatus,
    activeStatus: ServerStatus,
    queueEntries: List<QueueEntry>,
    activityEntries: List<ActivityEntry>,
    scanToneSettings: ScanToneSettings,
    clientAccessSettings: ClientAccessSettings,
    isBatteryOptimizationIgnored: Boolean,
    scanNowMs: Long,
    onStartServerClick: () -> Unit,
    onStopServerClick: () -> Unit,
    onBatteryExemptionClick: () -> Unit,
    onOpenToneSheet: () -> Unit,
    onOpenActivity: () -> Unit,
) {
    val sem = AirSpoolThemeTokens.semantic
    val clipboardManager = LocalClipboardManager.current
    var copiedUrl by remember { mutableStateOf(false) }
    LaunchedEffect(copiedUrl) {
        if (copiedUrl) {
            delay(1_800L)
            copiedUrl = false
        }
    }

    val isPrinting = status.running && (
        queueEntries.any { it.state == JobState.PROCESSING } ||
            activityEntries.any { it.status == ActivityStatus.PRINTING }
        )
    val isScanning = status.running && status.scanState == ScanState.SCANNING
    val lowInk = status.running && (status.supplyStatus?.cartridges?.any { (it.levelPercent ?: 100) <= 15 } == true)

    val visualState = when {
        !status.running -> HeroVisualState.OFFLINE
        isScanning -> HeroVisualState.SCANNING
        isPrinting -> HeroVisualState.PRINTING
        lowInk || status.scanState == ScanState.FAILED -> HeroVisualState.WARNING
        else -> HeroVisualState.READY
    }

    val displayPrinterName = when (activeStatus.tier) {
        2 -> activeStatus.profileName
            ?: listOfNotNull(activeStatus.manufacturer, activeStatus.model).joinToString(" ").ifBlank { null }
            ?: activeStatus.printerName
            ?: "Unknown Printer"
        else -> activeStatus.printerName ?: "Unknown Printer"
    }

    val (badgeLabel, badgeFg, badgeBg) = when (visualState) {
        HeroVisualState.OFFLINE -> Triple("Offline", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
        HeroVisualState.SCANNING -> Triple("Scanning", sem.scan, sem.scanContainer)
        HeroVisualState.PRINTING -> Triple("Printing", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        HeroVisualState.WARNING -> Triple("Attention", sem.warn, sem.warnContainer)
        HeroVisualState.READY -> Triple("Sharing", sem.ok, sem.okContainer)
    }

    val heroSubtitle = when (visualState) {
        HeroVisualState.OFFLINE -> status.message
        HeroVisualState.SCANNING -> scanProgressSubtitle(status.scanProgress, scanNowMs)
        HeroVisualState.PRINTING -> {
            val job = queueEntries.firstOrNull { it.state == JobState.PROCESSING }?.name
                ?: activityEntries.firstOrNull { it.status == ActivityStatus.PRINTING }?.name
                ?: "Print job"
            "$job · ${if (activeStatus.tier == 2) "Rendering on device" else "IPP-USB relay"}"
        }
        HeroVisualState.WARNING -> when {
            status.scanState == ScanState.FAILED -> status.scanFailureReason ?: "Scanner reported an error"
            lowInk -> {
                val low = status.supplyStatus?.cartridges?.firstOrNull { (it.levelPercent ?: 100) <= 15 }
                "${low?.name ?: "Cartridge"} at ${low?.levelPercent ?: 0}%"
            }
            else -> "Check printer status"
        }
        HeroVisualState.READY -> when (activeStatus.tier) {
            1 -> "Direct IPP-USB passthrough"
            2 -> "On-device rendering active"
            else -> "Ready on local Wi-Fi"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Compact single-line Battery Optimization warning chip (non-intrusive!)
        AnimatedVisibility(
            visible = !isBatteryOptimizationIgnored,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBatteryExemptionClick),
                shape = RoundedCornerShape(18.dp),
                color = sem.warnContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = sem.warn,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Battery optimization may stop sharing",
                            style = MaterialTheme.typography.labelMedium,
                            color = sem.warn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "Fix",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = sem.warn,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        // Expressive Bento Hero Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = sem.card,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(badgeBg)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            StatusDot(color = badgeFg, pulsing = visualState != HeroVisualState.OFFLINE)
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeFg,
                            )
                        }
                        Text(
                            text = if (!status.running) "Connect Printer" else displayPrinterName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = heroSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Tactile Power Toggle Tile (only when running; offline card has the full-width CTA)
                    if (status.running) {
                        FilledTonalIconButton(
                            onClick = onStopServerClick,
                            modifier = Modifier.size(50.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = "Stop sharing printer",
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                // Live animated hardware illustration
                AnimatedContent(
                    targetState = visualState,
                    transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(220)) },
                    label = "hero_illustration",
                ) { state ->
                    when (state) {
                        HeroVisualState.OFFLINE -> UsbConnectionIllustration()
                        HeroVisualState.READY -> WirelessSharingIllustration()
                        HeroVisualState.PRINTING -> PrintingIllustration()
                        HeroVisualState.SCANNING -> ScanningIllustration(phase = status.scanProgress?.phase)
                        HeroVisualState.WARNING -> WarningIllustration()
                    }
                }

                // Active progress feedback (strictly honest phase chips for scan, shimmer for print)
                AnimatedVisibility(visible = visualState == HeroVisualState.PRINTING) {
                    CmykShimmerBar()
                }
                AnimatedVisibility(visible = visualState == HeroVisualState.SCANNING) {
                    ScanPhaseChips(phase = status.scanProgress?.phase)
                }

                // Clear primary CTA when unplugged/offline so first-time users never miss it
                if (!status.running) {
                    if (status.unsupportedDevice && (status.manufacturer != null || status.model != null)) {
                        Text(
                            text = "Detected: ${status.manufacturer ?: "Unknown"} ${status.model ?: ""}".trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Button(
                        onClick = onStartServerClick,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(25.dp),
                    ) {
                        Text("Start Sharing over Wi-Fi", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (status.running) {
            // Asymmetric 2-Column Bento Row: Vertical Ink Tanks + Scanner Tile (equal height)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InkBentoTile(
                    status = activeStatus,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                ScannerBentoTile(
                    status = activeStatus,
                    scanToneSettings = scanToneSettings,
                    onClick = onOpenToneSheet,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }

            // Copyable Network Endpoint Bento Strip
            val endpoint = if (activeStatus.ip != null && activeStatus.port != null) {
                "http://${activeStatus.ip}:${activeStatus.port}"
            } else {
                null
            }
            val accessLabel = if (clientAccessSettings.mode == ClientAccessMode.RESTRICTED) {
                "Restricted (${clientAccessSettings.rules.size})"
            } else {
                "Open LAN"
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = endpoint != null) {
                        endpoint?.let {
                            clipboardManager.setText(AnnotatedString(it))
                            copiedUrl = true
                        }
                    },
                shape = RoundedCornerShape(24.dp),
                color = sem.card,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (copiedUrl) {
                                "Copied endpoint URL"
                            } else if (activeStatus.ip != null && activeStatus.port != null) {
                                "${activeStatus.ip}:${activeStatus.port}"
                            } else {
                                activeStatus.printerName ?: "Advertising on Wi-Fi"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = if (copiedUrl) FontFamily.SansSerif else FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "AirPrint · Tier ${activeStatus.tier ?: 1} · $accessLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (endpoint != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (copiedUrl) sem.okContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (copiedUrl) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = if (copiedUrl) "Copied" else "Copy URL",
                                    tint = if (copiedUrl) sem.ok else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (copiedUrl) "Done" else "Copy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (copiedUrl) sem.ok else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Latest Job Peek Card (links straight to Activity tab)
            val activeQueueJob = queueEntries.firstOrNull()
            val latestActivity = activityEntries.firstOrNull()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenActivity),
                shape = RoundedCornerShape(24.dp),
                color = sem.card,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when {
                                activeQueueJob != null -> "${activeQueueJob.name} · ${if (activeQueueJob.state == JobState.PROCESSING) "Printing" else "Queued"}"
                                latestActivity != null -> "Last: ${latestActivity.name}"
                                else -> "No activity yet"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                queueEntries.isNotEmpty() -> "${queueEntries.size} in queue · Tap to manage"
                                activityEntries.isNotEmpty() -> "${activityEntries.size} job${if (activityEntries.size == 1) "" else "s"} this session · Tap for history"
                                else -> "Print or scan from Mac, Windows, iOS, or Linux"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open Activity",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun InkBentoTile(
    status: ServerStatus,
    modifier: Modifier = Modifier,
) {
    val sem = AirSpoolThemeTokens.semantic
    val cartridges = status.supplyStatus?.cartridges.orEmpty()

    Surface(
        modifier = modifier.defaultMinSize(minHeight = 148.dp),
        shape = RoundedCornerShape(26.dp),
        color = sem.card,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ink",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = Icons.Rounded.WaterDrop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (cartridges.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (status.supplyFailureReason != null) "Unavailable" else "Not reported",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "No LEDM ink level data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                val tankWidth = if (cartridges.size > 2) 20.dp else 28.dp
                Row(
                    modifier = Modifier.fillMaxWidth().height(84.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    cartridges.take(4).forEach { cartridge ->
                        val level = cartridge.levelPercent
                        val fraction = ((level ?: 0) / 100f).coerceIn(0f, 1f)
                        val isLow = level != null && level <= 15
                        val brush = supplyBrush(cartridge, sem)
                        val shortLabel = cartridgeShortLabel(cartridge)

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(tankWidth)
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(2.dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (level != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(fraction.coerceAtLeast(0.08f))
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(brush),
                                    )
                                }
                            }
                            Text(
                                text = level?.let { "$shortLabel $it" } ?: "$shortLabel —",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = if (isLow) sem.warn else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerBentoTile(
    status: ServerStatus,
    scanToneSettings: ScanToneSettings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sem = AirSpoolThemeTokens.semantic
    val isScanning = status.scanState == ScanState.SCANNING
    val canAdjustTone = status.scanCapabilities != null

    val (stateText, stateColor) = when (status.scanState) {
        ScanState.READY -> "Ready" to sem.ok
        ScanState.SCANNING -> "Scanning" to sem.scan
        ScanState.STARTING -> "Starting" to MaterialTheme.colorScheme.primary
        ScanState.FAILED -> "Error" to sem.err
        ScanState.UNAVAILABLE -> "Offline" to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 148.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(enabled = canAdjustTone, onClick = onClick),
        shape = RoundedCornerShape(26.dp),
        color = sem.card,
        tonalElevation = 0.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle sweeping scan line across the tile while actively scanning
            if (isScanning) {
                MiniTileScanLine(
                    color = sem.scan,
                    modifier = Modifier.matchParentSize(),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 148.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Scanner",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = stateColor,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stateText,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (canAdjustTone) {
                            "eSCL · Tap for tone"
                        } else {
                            status.scanFailureReason ?: "No scanner found"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (canAdjustTone) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${scanToneSettings.brightness} / ${scanToneSettings.contrast}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun MiniTileScanLine(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "tile_scan")
    val yFrac by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = TabEase),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tile_scan_y",
    )
    Canvas(modifier = modifier) {
        val y = size.height * yFrac
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, color.copy(alpha = 0.22f), Color.Transparent),
                startY = y - 16.dp.toPx(),
                endY = y + 16.dp.toPx(),
            ),
            topLeft = Offset(0f, y - 16.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(size.width, 32.dp.toPx()),
        )
        drawLine(
            color = color.copy(alpha = 0.72f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ScanPhaseChips(phase: ScanProgressPhase?) {
    val sem = AirSpoolThemeTokens.semantic
    val steps = listOf(
        ScanProgressPhase.STARTING to "Start",
        ScanProgressPhase.SCANNER_WORKING to "Scan",
        ScanProgressPhase.RECEIVING_IMAGE to "Receive",
        ScanProgressPhase.READY to "Ready",
    )
    val currentIdx = steps.indexOfFirst { it.first == phase }.coerceAtLeast(1)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        steps.forEachIndexed { idx, (_, label) ->
            val isCurrent = idx == currentIdx
            val isDone = idx < currentIdx
            val bg = when {
                isCurrent -> sem.scanContainer
                isDone -> sem.okContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val fg = when {
                isCurrent -> sem.scan
                isDone -> sem.ok
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = fg,
                )
            }
        }
    }
}

@Composable
private fun ActivityTab(
    queueEntries: List<QueueEntry>,
    activityEntries: List<ActivityEntry>,
    retryableJobIds: Set<Int>,
    nowMs: Long,
    tier: Int?,
    onCancelJob: (Int) -> Unit,
    onRetryJob: (Int) -> Unit,
) {
    val sem = AirSpoolThemeTokens.semantic
    var expandedId by remember { mutableStateOf<Int?>(null) }
    var showAll by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Activity",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${activityEntries.size} job${if (activityEntries.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Live Queue Bento Card
        if (queueEntries.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = sem.card,
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "LIVE QUEUE · ${queueEntries.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (tier == 2) "Tier 2 Serial" else "IPP Relay",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CmykShimmerBar()
                    queueEntries.forEachIndexed { index, entry ->
                        QueueRow(entry = entry, nowMs = nowMs, onCancel = { onCancelJob(entry.id) })
                        if (index != queueEntries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // Recent Activity Bento Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = sem.card,
            tonalElevation = 0.dp,
        ) {
            if (activityEntries.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Text(
                        text = "No activity yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Print and scan jobs over Wi-Fi during this session appear here with size, timing, and status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                val visible = if (showAll || activityEntries.size <= 15) activityEntries else activityEntries.take(15)
                Column(modifier = Modifier.fillMaxWidth()) {
                    visible.forEachIndexed { index, entry ->
                        key(entry.id) {
                            ActivityRow(
                                entry = entry,
                                nowMs = nowMs,
                                expanded = expandedId == entry.id,
                                canRetry = entry.jobId?.let { it in retryableJobIds } ?: false,
                                onClick = { expandedId = if (expandedId == entry.id) null else entry.id },
                                onRetry = { entry.jobId?.let(onRetryJob) },
                            )
                        }
                        if (index != visible.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                    if (activityEntries.size > 15) {
                        TextButton(
                            onClick = { showAll = !showAll },
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp),
                        ) {
                            Text(if (showAll) "Show less" else "Show all (${activityEntries.size})")
                        }
                    }
                }
            }
        }

        // Subtle status legend when empty isn't shown
        if (activityEntries.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            ) {
                LegendChip(color = sem.ok, label = "Done")
                LegendChip(color = MaterialTheme.colorScheme.primary, label = "Printing")
                LegendChip(color = sem.scan, label = "Scanning")
                LegendChip(color = sem.err, label = "Failed")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QueueRow(entry: QueueEntry, nowMs: Long, onCancel: () -> Unit) {
    val sem = AirSpoolThemeTokens.semantic
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val statusLabel = when (entry.state) {
                JobState.PROCESSING -> "Printing…"
                else -> "Queued" + (entry.position?.let { " · #$it" } ?: "")
            }
            Text(
                text = "$statusLabel · ${elapsedSince(entry.submittedAtMs, nowMs)} · ${formatBytes(entry.sizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.state == JobState.PENDING) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(sem.errContainer)
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = sem.err,
                )
            }
        }
    }
}

@Composable
private fun ActivityRow(
    entry: ActivityEntry,
    nowMs: Long,
    expanded: Boolean,
    canRetry: Boolean,
    onClick: () -> Unit,
    onRetry: () -> Unit,
) {
    val sem = AirSpoolThemeTokens.semantic
    val (accentColor, label) = when (entry.status) {
        ActivityStatus.PRINTED -> sem.ok to "Printed"
        ActivityStatus.PRINTING -> MaterialTheme.colorScheme.primary to "Printing…"
        ActivityStatus.SCANNED -> sem.ok to "Scanned"
        ActivityStatus.SCANNING -> sem.scan to "Scanning…"
        ActivityStatus.FAILED -> sem.err to ("Failed" + (entry.failureReason?.let { " · $it" } ?: ""))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (entry.kind == ActivityKind.SCAN) Icons.Rounded.DocumentScanner else Icons.Rounded.Description,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusDot(
                        color = accentColor,
                        pulsing = entry.status == ActivityStatus.PRINTING || entry.status == ActivityStatus.SCANNING,
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = relativeTime(entry, nowMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = expanded || canRetry) {
            Column(
                modifier = Modifier
                    .padding(start = 50.dp, top = 10.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                entry.clientAddress?.let { DetailLine("Client", it) }
                entry.sizeBytes?.let { DetailLine("Size", formatBytes(it)) }
                entry.completedAt?.let { DetailLine("Duration", "%.1fs".format((it - entry.startedAt) / 1000.0)) }
                entry.format?.let { DetailLine("Format", it) }
                if (canRetry) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    status: ServerStatus,
    versionName: String,
    themeSettings: ThemeSettings,
    scanToneSettings: ScanToneSettings,
    clientAccessSettings: ClientAccessSettings,
    isBatteryOptimizationIgnored: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onOpenClientAccess: () -> Unit,
    onBatteryExemptionClick: () -> Unit,
    onOpenToneSheet: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    val sem = AirSpoolThemeTokens.semantic
    var showAllSpecs by rememberSaveable { mutableStateOf(false) }
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "v$versionName",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Appearance Bento Card (Theme Mode + Material You toggle)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = sem.card,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (themeSettings.dynamicColor && supportsDynamic) "Material You wallpaper palette" else "Bento Teal palette",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Segmented Theme Mode Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val active = themeSettings.mode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(if (active) sem.card else Color.Transparent)
                                .clickable { onThemeModeChange(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (supportsDynamic) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Material You colors", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Adapt accents to your wallpaper",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = themeSettings.dynamicColor,
                            onCheckedChange = onDynamicColorChange,
                        )
                    }
                }
            }
        }

        // Network, Power & Scanner Controls Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = sem.card,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Rounded.Lock,
                    iconBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                    iconTint = MaterialTheme.colorScheme.onSurface,
                    title = "Restricted Access",
                    subtitle = if (clientAccessSettings.mode == ClientAccessMode.RESTRICTED) {
                        "Guest list active (${clientAccessSettings.rules.size} rule${if (clientAccessSettings.rules.size == 1) "" else "s"})"
                    } else {
                        "Open to all devices on Wi-Fi"
                    },
                    onClick = onOpenClientAccess,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                )
                SettingsRow(
                    icon = Icons.Rounded.Bolt,
                    iconBg = if (isBatteryOptimizationIgnored) sem.okContainer else sem.warnContainer,
                    iconTint = if (isBatteryOptimizationIgnored) sem.ok else sem.warn,
                    title = "Battery Optimization",
                    subtitle = if (isBatteryOptimizationIgnored) "Unrestricted background run" else "Tap to disable optimization",
                    trailingLabel = if (isBatteryOptimizationIgnored) "OK" else "Fix",
                    trailingColor = if (isBatteryOptimizationIgnored) sem.ok else sem.warn,
                    onClick = onBatteryExemptionClick,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                )
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    iconBg = sem.scanContainer,
                    iconTint = sem.scan,
                    title = "Scan Tone Defaults",
                    subtitle = "Brightness ${scanToneSettings.brightness} · Contrast ${scanToneSettings.contrast}",
                    onClick = onOpenToneSheet,
                )
            }
        }

        // Device Specifications Card (all 13 fields preserved, cleanly expandable)
        val timeFormat = remember { DateFormat.getTimeInstance() }
        val allSpecs = listOf(
            "Tier" to when (status.tier) {
                1 -> "Tier 1 (IPP-USB Passthrough)"
                2 -> "Tier 2 (On-Device Rendering)"
                else -> "N/A"
            },
            "Network Name" to (status.printerName ?: "N/A"),
            "Endpoint" to (if (status.ip != null && status.port != null) "${status.ip}:${status.port}" else "N/A"),
            "Scanner" to scanStatusLabel(status),
            "VID:PID" to (status.vidPid ?: "N/A"),
            "Network Access" to if (clientAccessSettings.mode == ClientAccessMode.RESTRICTED) {
                "Restricted (${clientAccessSettings.rules.size} rule${if (clientAccessSettings.rules.size == 1) "" else "s"})"
            } else {
                "Open"
            },
            "Manufacturer" to (status.manufacturer ?: "N/A"),
            "Model" to (status.model ?: "N/A"),
            "Verified Profile" to (status.profileName ?: "N/A"),
            "Serial" to (status.serialNumber ?: "N/A"),
            "PDLs" to if (status.pdls.isNotEmpty()) status.pdls.joinToString(", ") else "N/A",
            "Supplies" to suppliesSummaryLabel(status),
            "Scan Capabilities" to scanCapabilitiesLabel(status),
            "Connected At" to (status.connectedAt?.let { timeFormat.format(Date(it)) } ?: "N/A"),
        )
        val visibleSpecs = if (showAllSpecs) allSpecs else allSpecs.take(5)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = sem.card,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Device Specifications", style = MaterialTheme.typography.titleMedium)
                visibleSpecs.forEach { (label, value) ->
                    DetailLine(label = label, value = value)
                }
                TextButton(
                    onClick = { showAllSpecs = !showAllSpecs },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (showAllSpecs) "Show fewer specs" else "Show all ${allSpecs.size} specs",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // Licenses Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = sem.card,
            tonalElevation = 0.dp,
        ) {
            SettingsRow(
                icon = Icons.Rounded.Info,
                iconBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                title = "Third-Party Licenses",
                subtitle = "Ghostscript, HPLIP hpcups, CUPS, JIPP",
                onClick = onOpenLicenses,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingLabel: String? = null,
    trailingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingLabel != null) {
            Text(
                text = trailingLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = trailingColor,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScanToneSheetContent(
    settings: ScanToneSettings,
    onChange: (brightness: Int, contrast: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sem = AirSpoolThemeTokens.semantic
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Scan Tone Defaults", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Applied to incoming eSCL scan requests",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { onChange(ScanTone.DEFAULT, ScanTone.DEFAULT) }) {
                Text("Reset")
            }
        }

        ScanToneSlider(
            label = "Brightness",
            value = settings.brightness,
            accent = sem.scan,
            onValueChange = { onChange(it, settings.contrast) },
        )
        ScanToneSlider(
            label = "Contrast",
            value = settings.contrast,
            accent = sem.scan,
            onValueChange = { onChange(settings.brightness, it) },
        )

        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(24.dp),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ScanToneSlider(
    label: String,
    value: Int,
    accent: Color,
    onValueChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = accent,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = ScanTone.MIN.toFloat()..ScanTone.MAX.toFloat(),
            steps = 39,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = Modifier.semantics {
                contentDescription = "$label, range ${ScanTone.MIN} to ${ScanTone.MAX}, neutral ${ScanTone.DEFAULT}"
            },
        )
    }
}

private data class NoticeLibrary(
    val name: String,
    val license: String,
    val sourceUrl: String?,
    val extraNote: String? = null,
)

private data class ParsedNotice(
    val intro: String,
    val libraries: List<NoticeLibrary>,
    val notes: List<String>,
)

private fun cleanInlineMarkdown(text: String): String =
    text.replace("**", "").replace("`", "").trim()

private fun parseNoticeMarkdown(raw: String): ParsedNotice {
    val lines = raw.lines()
    val introLines = mutableListOf<String>()
    val libraries = mutableListOf<NoticeLibrary>()
    val noteLines = mutableListOf<String>()
    var inLibraries = false
    var afterLibraries = false

    val itemRegex = Regex("""^-\s+\*\*(.+?)\*\*\s+[—-]\s+(.+?)\.\s*(?:Source:\s*(\S+))?\s*$""")
    val urlRegex = Regex("""https?://\S+""")

    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.startsWith("#")) continue
        if (line.startsWith("- ")) {
            inLibraries = true
            val match = itemRegex.find(line)
            if (match != null) {
                libraries += NoticeLibrary(
                    name = match.groupValues[1].trim(),
                    license = match.groupValues[2].trim(),
                    sourceUrl = match.groupValues[3].trimEnd(')', '.', ',').ifBlank { null },
                )
            } else {
                val url = urlRegex.find(line)?.value?.trimEnd(')', '.', ',')
                val cleaned = cleanInlineMarkdown(line.removePrefix("- ").replace(url.orEmpty(), ""))
                libraries += NoticeLibrary(name = cleaned, license = "License", sourceUrl = url)
            }
            continue
        }
        if (inLibraries && !afterLibraries) {
            if (line.isBlank()) {
                afterLibraries = true
            } else if (libraries.isNotEmpty()) {
                val last = libraries.last()
                val cleaned = cleanInlineMarkdown(line).removePrefix("(").removeSuffix(")")
                libraries[libraries.lastIndex] = last.copy(
                    extraNote = listOfNotNull(last.extraNote, cleaned).joinToString(" "),
                )
            }
            continue
        }
        if (line.isBlank()) {
            if (afterLibraries && noteLines.isNotEmpty() && noteLines.last().isNotEmpty()) {
                noteLines += ""
            }
            continue
        }
        if (!inLibraries) {
            introLines += cleanInlineMarkdown(line)
        } else {
            noteLines += cleanInlineMarkdown(line)
        }
    }

    val notes = noteLines.joinToString("\n")
        .split(Regex("\n\\s*\n"))
        .map { it.replace("\n", " ").trim() }
        .filter { it.isNotEmpty() }

    return ParsedNotice(
        intro = introLines.joinToString(" ").trim(),
        libraries = libraries,
        notes = notes,
    )
}

@Composable
private fun LicensesSheetContent(
    rawNotice: String,
    onDismiss: () -> Unit,
) {
    val sem = AirSpoolThemeTokens.semantic
    val uriHandler = LocalUriHandler.current
    val parsed = remember(rawNotice) { parseNoticeMarkdown(rawNotice) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column {
                Text("Third-Party Licenses", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (parsed.libraries.isNotEmpty()) {
                        "${parsed.libraries.size} open-source components"
                    } else {
                        "Open-source notices"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (rawNotice.isBlank()) {
                Text(
                    text = "Loading notices…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (parsed.libraries.isEmpty()) {
                Text(
                    text = cleanInlineMarkdown(rawNotice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                if (parsed.intro.isNotEmpty()) {
                    Text(
                        text = parsed.intro,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                parsed.libraries.forEach { lib ->
                    val pillBg = when {
                        lib.license.contains("AGPL", ignoreCase = true) -> sem.warnContainer
                        lib.license.contains("GPL", ignoreCase = true) -> sem.scanContainer
                        else -> sem.okContainer
                    }
                    val pillFg = when {
                        lib.license.contains("AGPL", ignoreCase = true) -> sem.warn
                        lib.license.contains("GPL", ignoreCase = true) -> sem.scan
                        else -> sem.ok
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = lib.sourceUrl != null) {
                                lib.sourceUrl?.let { runCatching { uriHandler.openUri(it) } }
                            },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = lib.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(pillBg)
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = lib.license,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = pillFg,
                                    )
                                }
                            }
                            lib.sourceUrl?.let { url ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = url.removePrefix("https://").removePrefix("http://"),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open source link",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            lib.extraNote?.let { extra ->
                                Text(
                                    text = extra,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                parsed.notes.forEach { note ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(24.dp),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun RestrictedAccessSheetContent(
    settings: ClientAccessSettings,
    onDismiss: () -> Unit,
    onSave: (Boolean, String) -> String?,
) {
    val sem = AirSpoolThemeTokens.semantic
    var restricted by rememberSaveable(settings) {
        mutableStateOf(settings.mode == ClientAccessMode.RESTRICTED)
    }
    var rules by rememberSaveable(settings) { mutableStateOf(settings.rules.joinToString("\n")) }
    var error by rememberSaveable(settings) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (restricted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (restricted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column {
                Text("Restricted Access", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Limit printing & scanning to listed IPv4 clients",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Tactile toggle card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable {
                    restricted = !restricted
                    error = null
                },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Allow only listed devices",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (restricted) {
                            "Guest list active · Other clients blocked"
                        } else {
                            "Open to all devices on Wi-Fi"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = restricted,
                    onCheckedChange = {
                        restricted = it
                        error = null
                    },
                )
            }
        }

        // Expand IPv4 allowlist cleanly only when enabled
        AnimatedVisibility(
            visible = restricted,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = rules,
                    onValueChange = {
                        rules = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Allowed IPv4 addresses or CIDR") },
                    placeholder = { Text("192.168.1.100\n192.168.1.0/28") },
                    supportingText = { Text("One address or range per line") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    minLines = 3,
                    maxLines = 7,
                    isError = error != null,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                )

                if (rules.isBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = sem.warnContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = sem.warn,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Saving an empty list blocks every network client.",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.warn,
                            )
                        }
                    }
                }

                error?.let { msg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = sem.errContainer,
                    ) {
                        Text(
                            text = msg,
                            color = sem.err,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // Concise helper tip
        Text(
            text = "Wi-Fi guest list only (not password encryption). Devices stay discoverable, " +
                "and a router DHCP reservation keeps exact-address rules reliable.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Matching pill action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = { error = onSave(restricted, rules) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Text("Save", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatusDot(color: Color, pulsing: Boolean) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "dot_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = TabEase),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dot_alpha",
        ).value
    } else {
        1f
    }
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha)),
    )
}

private fun elapsedSince(startMs: Long, nowMs: Long): String {
    val minutes = (nowMs - startMs) / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m"
        else -> "${minutes / 60}h"
    }
}

private fun relativeTime(entry: ActivityEntry, nowMs: Long): String {
    val elapsedMs = nowMs - entry.startedAt
    val minutes = elapsedMs / 60_000
    return when {
        (entry.status == ActivityStatus.PRINTING || entry.status == ActivityStatus.SCANNING) && entry.completedAt == null && minutes < 1 -> "now"
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        else -> "${minutes / 60}h"
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

private fun formatElapsed(elapsedMs: Long): String {
    val totalSeconds = (elapsedMs.coerceAtLeast(0)) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun scanProgressTitle(phase: ScanProgressPhase?): String = when (phase) {
    ScanProgressPhase.STARTING -> "Starting scan"
    ScanProgressPhase.SCANNER_WORKING -> "Scanning page"
    ScanProgressPhase.RECEIVING_IMAGE -> "Receiving image"
    ScanProgressPhase.READY -> "Scan ready"
    ScanProgressPhase.FAILED -> "Scan failed"
    null -> "Scanning page"
}

private fun scanProgressSubtitle(progress: ScanProgress?, nowMs: Long): String {
    if (progress == null) return "eSCL scan job in progress"
    val mode = progress.colorMode.name.lowercase().replaceFirstChar(Char::uppercase)
    val elapsed = formatElapsed(nowMs - progress.startedAtMs)
    return "${scanProgressTitle(progress.phase)} · ${progress.resolution} dpi · $mode · $elapsed"
}

private fun scanStatusLabel(status: ServerStatus): String = when (status.scanState) {
    ScanState.READY -> "Ready on port ${status.scanPort ?: "N/A"}"
    ScanState.SCANNING -> scanProgressTitle(status.scanProgress?.phase)
    ScanState.FAILED -> "Failed${status.scanFailureReason?.let { ": $it" } ?: ""}"
    ScanState.STARTING -> "Starting"
    ScanState.UNAVAILABLE -> "Unavailable${status.scanFailureReason?.let { ": $it" } ?: ""}"
}

private fun scanCapabilitiesLabel(status: ServerStatus): String {
    val caps = status.scanCapabilities ?: return "N/A"
    val resolutions = caps.supportedResolutions.joinToString(", ") { "${it} dpi" }
    val modes = caps.supportedColorModes.joinToString(", ") { it.name.lowercase().replaceFirstChar(Char::uppercase) }
    return "$resolutions; $modes"
}

private fun suppliesSummaryLabel(status: ServerStatus): String {
    val supplyStatus = status.supplyStatus
        ?: return status.supplyFailureReason?.let { "Unavailable: $it" } ?: "N/A"
    return supplyStatus.cartridges.joinToString(", ") { cartridge ->
        cartridge.levelPercent?.let { "${cartridge.name} $it%" } ?: cartridge.name
    }
}

private fun cartridgeShortLabel(cartridge: SupplyCartridge): String = when {
    cartridge.color?.contains("cyan", ignoreCase = true) == true -> "C"
    cartridge.color?.contains("magenta", ignoreCase = true) == true -> "M"
    cartridge.color?.contains("yellow", ignoreCase = true) == true -> "Y"
    cartridge.color?.contains("black", ignoreCase = true) == true -> "K"
    cartridge.name.contains("black", ignoreCase = true) -> "K"
    cartridge.name.contains("color", ignoreCase = true) -> "C"
    else -> cartridge.name.take(1).uppercase()
}

private fun supplyBrush(
    cartridge: SupplyCartridge,
    sem: dev.jaspreet.airspool.ui.theme.AirSpoolSemanticColors,
): Brush = when {
    cartridge.levelPercent != null && cartridge.levelPercent <= 15 ->
        Brush.verticalGradient(listOf(sem.warn, sem.err))
    cartridge.color?.contains("black", ignoreCase = true) == true ||
        cartridge.name.contains("black", ignoreCase = true) ->
        Brush.verticalGradient(listOf(sem.inkBlack, sem.inkBlack.copy(alpha = 0.85f)))
    cartridge.color?.contains("cyan", ignoreCase = true) == true ->
        Brush.verticalGradient(listOf(sem.inkCyan, sem.inkCyan.copy(alpha = 0.8f)))
    cartridge.color?.contains("magenta", ignoreCase = true) == true ->
        Brush.verticalGradient(listOf(sem.inkMagenta, sem.inkMagenta.copy(alpha = 0.8f)))
    cartridge.color?.contains("yellow", ignoreCase = true) == true ->
        Brush.verticalGradient(listOf(sem.inkYellow, sem.inkYellow.copy(alpha = 0.85f)))
    cartridge.name.contains("color", ignoreCase = true) ->
        Brush.verticalGradient(listOf(sem.inkCyan, sem.inkMagenta, sem.inkYellow))
    else -> Brush.verticalGradient(listOf(sem.ok, sem.ok.copy(alpha = 0.8f)))
}
