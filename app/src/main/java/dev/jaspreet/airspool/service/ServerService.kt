package dev.jaspreet.airspool.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import dev.jaspreet.airspool.MainActivity
import dev.jaspreet.airspool.R
import dev.jaspreet.airspool.access.ClientAccessGate
import dev.jaspreet.airspool.access.ClientAccessSettingsState
import dev.jaspreet.airspool.access.PolicyClientAccessGate
import dev.jaspreet.airspool.discovery.DiscoveryAdvertiser
import dev.jaspreet.airspool.discovery.NsdAdvertiser
import dev.jaspreet.airspool.activity.ActivityLog
import dev.jaspreet.airspool.activity.ActivityStatus
import dev.jaspreet.airspool.activity.toActivityStatus
import dev.jaspreet.airspool.escl.EsclTxtRecords
import dev.jaspreet.airspool.escl.LocalEsclServer
import dev.jaspreet.airspool.ipp.LocalIppServer
import dev.jaspreet.airspool.ipp.PrinterCapabilities
import dev.jaspreet.airspool.ipp.PrinterQuery
import dev.jaspreet.airspool.ipp.TxtRecords
import dev.jaspreet.airspool.jobs.JobQueue
import dev.jaspreet.airspool.profile.VerifiedPrinterProfile
import dev.jaspreet.airspool.profile.VerifiedPrinterProfiles
import dev.jaspreet.airspool.jobs.QueueState
import dev.jaspreet.airspool.relay.ActivityMonitor
import dev.jaspreet.airspool.relay.ChannelPool
import dev.jaspreet.airspool.relay.IppRelayServer
import dev.jaspreet.airspool.relay.Raw9100Relay
import dev.jaspreet.airspool.render.RendererProcessPipeline
import dev.jaspreet.airspool.scan.LedmCapabilities
import dev.jaspreet.airspool.scan.ScanColorMode
import dev.jaspreet.airspool.scan.ScanPipeline
import dev.jaspreet.airspool.scan.ScanProgressPhase
import dev.jaspreet.airspool.scan.ScanToneSettingsState
import dev.jaspreet.airspool.scan.ScannerCapabilities
import dev.jaspreet.airspool.scan.LedmSupplyStatus
import dev.jaspreet.airspool.scan.SupplyStatus
import dev.jaspreet.airspool.usb.DeviceId
import dev.jaspreet.airspool.usb.DeviceIdInfo
import dev.jaspreet.airspool.usb.LegacyPrinterSession
import dev.jaspreet.airspool.usb.UsbPrinterManager
import dev.jaspreet.airspool.usb.UsbTransport
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class ServerService : Service() {

    @Volatile private var pool: ChannelPool? = null
    @Volatile private var ippServer: IppRelayServer? = null
    @Volatile private var rawRelay: Raw9100Relay? = null
    @Volatile private var legacyTransport: UsbTransport? = null
    @Volatile private var legacySession: LegacyPrinterSession? = null
    @Volatile private var advertiser: DiscoveryAdvertiser? = null
    @Volatile private var wakeLock: PowerManager.WakeLock? = null
    private val wakeLockLock = Any()
    @Volatile private var jobQueue: JobQueue? = null
    @Volatile private var localIppServer: LocalIppServer? = null
    @Volatile private var localEsclServer: LocalEsclServer? = null
    @Volatile private var clientAccessGate: ClientAccessGate = ClientAccessGate.ALLOW_ALL
    private val pipelineActive = AtomicBoolean(false)
    private val shutdownRequested = AtomicBoolean(false)
    private val lifecycleLock = Any()
    @Volatile private var startupThread: Thread? = null
    @Volatile private var preserveStatusOnDestroy = false
    @Volatile private var servedDeviceId: Int? = null
    private val supplyRefreshInFlight = AtomicBoolean(false)
    @Volatile private var lastSupplyRefreshAtMs = 0L

    private val detachReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != UsbManager.ACTION_USB_DEVICE_DETACHED) return
            val detached = IntentCompat.getParcelableExtra(
                intent, UsbManager.EXTRA_DEVICE, UsbDevice::class.java,
            )
            val served = servedDeviceId ?: return // no printer being served yet — ignore all detaches
            if (detached != null && detached.deviceId != served) {
                // Some other peripheral on the same hub detached — the served printer is still connected.
                return
            }
            preserveStatusOnDestroy = true
            update { ServerStatus(message = "Printer disconnected") }
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ClientAccessSettingsState.initialize(applicationContext)
        clientAccessGate = PolicyClientAccessGate(
            policyProvider = { ClientAccessSettingsState.settings.value.policy },
            onRejected = { clientAddress, service ->
                val now = System.currentTimeMillis()
                val id = ActivityLog.record(
                    tier = service.tier,
                    name = "Blocked ${service.displayName}",
                    status = ActivityStatus.FAILED,
                    startedAt = now,
                    clientAddress = clientAddress,
                )
                ActivityLog.update(id) {
                    it.copy(completedAt = now, failureReason = "Restricted access")
                }
            },
        )
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "airspool:jobs")
            .apply { setReferenceCounted(true) }
        ContextCompat.registerReceiver(
            this, detachReceiver, IntentFilter(UsbManager.ACTION_USB_DEVICE_DETACHED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForeground() must be called unconditionally and immediately: once the caller
        // has invoked Context.startForegroundService(), Android requires this service to call
        // startForeground() within the promotion window regardless of what happens after —
        // calling stopSelf() instead does NOT satisfy that requirement and crashes with
        // ForegroundServiceDidNotStartInTimeException. So the USB device/permission check (a
        // foregroundServiceType="connectedDevice" service must already hold USB permission at
        // this call, or the OS throws SecurityException) has to happen in the caller
        // (MainActivity) BEFORE it ever calls startForegroundService(), not here.
        startForeground(NOTIFICATION_ID, buildNotification("Starting print server…"))
        if (pipelineActive.compareAndSet(false, true)) {
            shutdownRequested.set(false)
            startupThread = thread(name = "pipeline-start") { startPipeline() }
        }
        return START_NOT_STICKY
    }

    private fun startPipeline() {
        try {
            if (isShuttingDown()) return
            val usb = UsbPrinterManager(this)
            val device = usb.findPrinter()
                ?: return fail("No USB printer connected")
            if (!usb.hasPermission(device)) {
                usb.requestPermission(device)
                return fail("Grant the USB permission dialog, then toggle the server on again")
            }
            val deviceIdInfo = DeviceId.parse(usb.readDeviceId(device))
            if (isShuttingDown()) return
            val bindAddr = WifiAddress.get(this)
                ?: return fail("Wi-Fi is not connected")
            val name = device.productName ?: "USB Printer"
            servedDeviceId = device.deviceId

            val ippTransports = usb.openIppTransports(device)
            if (isShuttingDown()) {
                ippTransports.forEach { runCatching { it.close() } }
                return
            }
            if (ippTransports.isNotEmpty()) {
                startIppPipeline(name, ippTransports, bindAddr, device, deviceIdInfo)
            } else {
                val profile = VerifiedPrinterProfiles.match(
                    deviceIdInfo, vendorId = device.vendorId, productId = device.productId,
                )
                if (profile == null) {
                    val detected = listOfNotNull(deviceIdInfo.manufacturer, deviceIdInfo.model)
                        .joinToString(" ")
                        .ifBlank { "this printer" }
                    return fail(
                        "$detected is not a verified printer for on-device rendering — " +
                            "only the HP DeskJet 2300 series is currently supported",
                        manufacturer = deviceIdInfo.manufacturer,
                        model = deviceIdInfo.model,
                        unsupportedDevice = true,
                    )
                }
                startLegacyPipeline(usb, device, bindAddr, deviceIdInfo, profile)
            }
        } catch (e: Exception) {
            if (isShuttingDown()) {
                stopPipeline()
                return
            }
            Log.e(TAG, "Pipeline start failed", e)
            fail(e.message ?: "Unknown startup error")
        } finally {
            startupThread = null
        }
    }

    private fun isShuttingDown(): Boolean = shutdownRequested.get() || Thread.currentThread().isInterrupted

    private fun startIppPipeline(
        name: String,
        transports: List<UsbTransport>,
        bindAddr: java.net.Inet4Address,
        device: android.hardware.usb.UsbDevice,
        deviceIdInfo: DeviceIdInfo,
    ) {
        val channelPool = ChannelPool(transports).also { pool = it }
        channelPool.onAllChannelsDead = {
            preserveStatusOnDestroy = true
            update { ServerStatus(message = "Printer stopped responding — replug it") }
            stopSelf()
        }
        val info = PrinterQuery.getAttributes(channelPool)
        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        val monitor = object : ActivityMonitor {
            override fun begin() = acquireWakeLock(10 * 60 * 1000L)
            override fun end() = releaseWakeLock()
        }
        val server = IppRelayServer(
            IPP_PORT, channelPool, monitor, clientAccessGate = clientAccessGate,
        ).also { ippServer = it }
        server.start(bindAddr)
        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        advertiser = NsdAdvertiser(this).also {
            it.advertiseIpp(info.makeAndModel, IPP_PORT, TxtRecords.forIpp(info))
        }
        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        update {
            it.copy(
                running = true, printerName = info.makeAndModel, ippSupported = true,
                ip = bindAddr.hostAddress, port = IPP_PORT, message = "Serving ${info.makeAndModel}",
                manufacturer = deviceIdInfo.manufacturer, model = deviceIdInfo.model,
                serialNumber = device.serialNumber,
                vidPid = "%04X:%04X".format(device.vendorId, device.productId),
                pdls = deviceIdInfo.commands, tier = 1, connectedAt = System.currentTimeMillis(),
                scanState = ScanState.UNAVAILABLE, scanPort = null,
                scanFailureReason = "No eSCL scan server is available for Tier 1 IPP-USB printers",
                scanCapabilities = null,
            )
        }
        notify("Serving ${info.makeAndModel} at ${bindAddr.hostAddress}:$IPP_PORT")
    }

    private fun startLegacyPipeline(
        usb: UsbPrinterManager,
        device: android.hardware.usb.UsbDevice,
        bindAddr: java.net.Inet4Address,
        deviceIdInfo: DeviceIdInfo,
        profile: VerifiedPrinterProfile,
    ) {
        val initialLegacyTransport = usb.openLegacyTransport(device)
            ?: return fail("Printer has no usable USB interface")
        initialLegacyTransport.close()

        // Tier-2: the app itself is the IPP printer; rendering happens on-device.
        val pipeline = RendererProcessPipeline(this, profileId = profile.id)
        val spoolDir = File(cacheDir, "spool")
        JobQueue.cleanStaleSpool(spoolDir.apply { mkdirs() }) // drop leftovers from a run killed mid-job
        // Clean any PPM scratch directories left behind if the :renderer process was killed mid-PDF.
        File(cacheDir, "render-tmp").deleteRecursively()
        val jobActivityIds = java.util.concurrent.ConcurrentHashMap<Int, Int>()
        val wakeLockedJobs = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
        // One session per pipeline run, shared by JobQueue's rendered-job writes and
        // Raw9100Relay's raw-client writes so the two can never interleave on the real USB
        // bulk-OUT endpoint — see LegacyPrinterSession.
        val legacySession = LegacyPrinterSession { legacyTransportFor(usb, device) }.also { this.legacySession = it }
        val queue = JobQueue(
            pipeline, legacySession,
            pageCountProvider = { job ->
                if (job.format == "application/pdf") {
                    dev.jaspreet.airspool.render.NativeRenderingPipeline.countPdfPages(job.spoolFile)
                } else {
                    1
                }
            },
            timeoutForJob = { job ->
                val pages = job.totalPages ?: if (job.format == "application/pdf") {
                    dev.jaspreet.airspool.render.NativeRenderingPipeline.countPdfPages(job.spoolFile)
                } else {
                    1
                }
                val perPageMs = 30_000L
                ((pages ?: 1).toLong() * perPageMs).coerceIn(120_000L, 60L * 60_000L)
            },
            onPipelineStuck = {
                preserveStatusOnDestroy = true
                update { ServerStatus(message = "Rendering got stuck — restart the app to recover") }
                stopSelf()
            },
            onJobStateChanged = { job ->
                if (job.state == dev.jaspreet.airspool.jobs.JobState.PROCESSING) {
                    if (wakeLockedJobs.add(job.id)) acquireWakeLock(10 * 60 * 1000L)
                } else if (job.state == dev.jaspreet.airspool.jobs.JobState.COMPLETED ||
                    job.state == dev.jaspreet.airspool.jobs.JobState.ABORTED ||
                    job.state == dev.jaspreet.airspool.jobs.JobState.CANCELED
                ) {
                    if (wakeLockedJobs.remove(job.id)) releaseWakeLock()
                    if (job.state == dev.jaspreet.airspool.jobs.JobState.COMPLETED) {
                        scheduleSupplyRefresh(usb, device)
                    }
                }
                val status = job.state.toActivityStatus()
                // computeIfAbsent (not getOrPut — that's a plain get-then-put on a
                // ConcurrentHashMap, not atomic) because JobQueue.submit() enqueues the job
                // before firing this callback, so the worker thread can race the submitting
                // thread here for the same new job id.
                val activityId = jobActivityIds.computeIfAbsent(job.id) {
                    ActivityLog.record(
                        tier = 2, name = job.name, status = status,
                        clientAddress = job.clientAddress, format = job.format, jobId = job.id,
                    )
                }
                ActivityLog.update(activityId) { e ->
                    e.copy(
                        status = status,
                        // job.spooledBytes is captured by JobQueue at the moment the document
                        // finishes spooling (submit()/enqueue()) and survives past spoolFile's
                        // deletion on terminal states — safe to read unconditionally, unlike
                        // job.spoolFile.length() which would read 0/throw once the file is gone.
                        sizeBytes = job.spooledBytes,
                        completedAt = if (status != ActivityStatus.PRINTING) System.currentTimeMillis() else e.completedAt,
                        failureReason = if (status == ActivityStatus.FAILED) job.stateReason else e.failureReason,
                    )
                }
                QueueState.refresh()
            },
        ).also { jobQueue = it; QueueState.attach(it) }
        val caps = PrinterCapabilities.fromProfile(
            profile,
            java.net.URI.create("ipp://${bindAddr.hostAddress}:$IPP_PORT/ipp/print"),
        )
        val supplyResult = querySupplyStatusWithRetry(usb, device)
        lastSupplyRefreshAtMs = System.currentTimeMillis()
        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        val ipp = LocalIppServer(
            IPP_PORT,
            caps,
            queue,
            spoolDir,
            supplyStatusProvider = { ServerState.status.value.supplyStatus ?: supplyResult.status },
            clientAccessGate = clientAccessGate,
        )
            .also { localIppServer = it }
        ipp.start(bindAddr)

        // Raw 9100 stays available for PC-driver clients.
        val relay = Raw9100Relay(
            RAW_PORT, legacySession, clientAccessGate = clientAccessGate,
        ).also { rawRelay = it }
        relay.start(bindAddr)

        // Scan side (Spec B): open the LEDM scan interface and, if the live ScanCaps
        // query succeeds, start the eSCL server on it. A missing scan interface or a
        // failed capability query just means this printer doesn't support (or we can't
        // yet drive) scanning -- the print pipeline above must not be affected.
        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        var scanResult = queryScanCapabilitiesWithRetry(usb, device)
        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        var liveScanCapabilities = scanResult.capabilities
        var scanState = if (liveScanCapabilities != null) ScanState.READY else ScanState.UNAVAILABLE
        var scanFailureReason = scanResult.failureReason
        if (liveScanCapabilities != null) {
            // Starting the eSCL server (binding ESCL_PORT) is likewise isolated: a
            // bind failure here (e.g. stale TIME_WAIT/address-in-use) must not take
            // down the print pipeline that's already running above.
            try {
                LocalEsclServer(
                    port = ESCL_PORT,
                    makeAndModel = caps.makeAndModel,
                    capabilities = liveScanCapabilities,
                    spoolDir = spoolDir,
                    performScan = { resolution, colorMode, brightness, contrast, output ->
                        if (isShuttingDown()) {
                            throw java.io.IOException("Server is shutting down")
                        }
                        acquireWakeLock(15 * 60 * 1000L)
                        update {
                            it.copy(
                                scanState = ScanState.SCANNING,
                                scanFailureReason = null,
                                scanProgress = ScanProgress(
                                    phase = ScanProgressPhase.STARTING,
                                    resolution = resolution,
                                    colorMode = colorMode,
                                ),
                            )
                        }
                        var transientBusy = false
                        try {
                            val closed = legacySession.tryRunExclusive(
                                "scan", LegacyPrinterSession.DEFAULT_TIMEOUT_MS,
                            ) { closeLegacyTransportForScan() }
                            if (closed == null) {
                                transientBusy = true
                                throw java.io.IOException(
                                    "Printer busy with an active print job — try scanning again in a moment",
                                )
                            }
                            scanWithCandidateFallback(usb, device, output, resolution, colorMode, brightness, contrast)
                            val outputBytes = output.length()
                            if (!isShuttingDown()) {
                                update {
                                    it.copy(
                                        scanState = ScanState.READY,
                                        scanFailureReason = null,
                                        scanProgress = ScanProgress(
                                            phase = ScanProgressPhase.READY,
                                            resolution = resolution,
                                            colorMode = colorMode,
                                            startedAtMs = it.scanProgress?.startedAtMs ?: System.currentTimeMillis(),
                                            outputBytes = outputBytes,
                                        ),
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            val reason = e.message ?: e.javaClass.simpleName
                            if (!isShuttingDown()) {
                                update {
                                    it.copy(
                                        // Keep scanner READY on transient lock contention so UI
                                        // doesn't latch FAILED when a print job finishes.
                                        scanState = if (transientBusy) ScanState.READY else ScanState.FAILED,
                                        scanFailureReason = reason,
                                        scanProgress = if (transientBusy) {
                                            it.scanProgress?.copy(phase = ScanProgressPhase.READY)
                                        } else {
                                            it.scanProgress?.copy(phase = ScanProgressPhase.FAILED)
                                        },
                                    )
                                }
                            }
                            throw e
                        } finally {
                            releaseWakeLock()
                        }
                    },
                    defaultToneSettings = { ScanToneSettingsState.settings.value },
                    clientAccessGate = clientAccessGate,
                ).also { localEsclServer = it }.start(bindAddr)
            } catch (e: Exception) {
                scanFailureReason = e.message ?: e.javaClass.simpleName
                Log.w(TAG, "eSCL server start failed, scan server not started: $scanFailureReason")
                localEsclServer = null
                liveScanCapabilities = null
                scanState = ScanState.FAILED
            }
        }

        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        advertiser = NsdAdvertiser(this).also {
            // Raw 9100 (_pdl-datastream._tcp) is deliberately NOT advertised over mDNS
            // here: a second Bonjour service type under the same instance name made
            // macOS's Add Printer picker see two candidates for one printer and fall
            // back to a generic, unclassified Bonjour entry instead of confidently
            // resolving driverless/AirPrint support via the _ipp._tcp entry alone.
            // The port-9100 socket itself (Raw9100Relay above) stays open for clients
            // that already have a vendor driver and connect to it by IP directly.
            it.advertiseIpp(caps.makeAndModel, IPP_PORT, TxtRecords.forIpp(caps.toPrinterInfo()))
            if (liveScanCapabilities != null) {
                it.advertiseEscl(caps.makeAndModel, ESCL_PORT, EsclTxtRecords.forEscl(liveScanCapabilities, caps.makeAndModel))
            }
        }
        if (isShuttingDown()) {
            stopPipeline()
            return
        }
        val hostAddress = bindAddr.hostAddress ?: "unknown"
        update {
            it.copy(
                running = true, printerName = caps.makeAndModel, ippSupported = true,
                ip = hostAddress, port = IPP_PORT,
                message = legacyServingMessage(caps.makeAndModel, scanState, scanFailureReason),
                manufacturer = deviceIdInfo.manufacturer, model = deviceIdInfo.model,
                serialNumber = device.serialNumber,
                vidPid = "%04X:%04X".format(device.vendorId, device.productId),
                pdls = deviceIdInfo.commands, tier = 2, connectedAt = System.currentTimeMillis(),
                scanState = scanState,
                scanPort = if (scanState == ScanState.READY) ESCL_PORT else null,
                scanFailureReason = scanFailureReason,
                scanCapabilities = liveScanCapabilities,
                supplyStatus = supplyResult.status,
                supplyFailureReason = supplyResult.failureReason,
                profileId = profile.id,
                profileName = profile.displayName,
            )
        }
        notify(legacyNotificationMessage(caps.makeAndModel, hostAddress, scanState, scanFailureReason))
    }

    private fun updateScanProgressPhase(
        phase: ScanProgressPhase,
        resolution: Int,
        colorMode: ScanColorMode,
    ) {
        if (isShuttingDown()) return
        update {
            val current = it.scanProgress
            it.copy(
                scanState = ScanState.SCANNING,
                scanFailureReason = null,
                scanProgress = ScanProgress(
                    phase = phase,
                    resolution = resolution,
                    colorMode = colorMode,
                    startedAtMs = current?.startedAtMs ?: System.currentTimeMillis(),
                    outputBytes = current?.outputBytes,
                ),
            )
        }
    }

    // legacyTransportFor is only ever invoked as legacySession's transportProvider lambda
    // (from inside writeExclusive/tryWriteExclusive), and closeLegacyTransportForScan is
    // invoked both as a legacySession.tryWriteExclusive block (see performScan above) and
    // from closeLegacyTransport() at teardown (also through legacySession's lock) — so all
    // mutation of the legacyTransport field, in steady state and at teardown, is serialized
    // by legacySession's own lock. A separate usbIoLock would just be a second, redundant
    // lock around the same field for the same call paths, so it has been removed rather than
    // kept alongside legacySession's lock. (Teardown ordering matters here too: JobQueue.shutdown
    // and LocalEsclServer.stop both join their worker before returning, so by the time
    // closeLegacyTransport() runs, no write or scan still holds the lock.)
    private fun legacyTransportFor(
        usb: UsbPrinterManager,
        device: android.hardware.usb.UsbDevice,
    ): UsbTransport =
        legacyTransport ?: (usb.openLegacyTransport(device)
            ?: throw java.io.IOException("Printer interface no longer available"))
            .also { legacyTransport = it }

    private fun scheduleSupplyRefresh(
        usb: UsbPrinterManager,
        device: android.hardware.usb.UsbDevice,
    ) {
        if (isShuttingDown()) return
        val now = System.currentTimeMillis()
        if (now - lastSupplyRefreshAtMs < SUPPLY_REFRESH_MIN_INTERVAL_MS) return
        if (!supplyRefreshInFlight.compareAndSet(false, true)) return
        thread(name = "supply-refresh") {
            try {
                if (isShuttingDown() || ServerState.status.value.scanState == ScanState.SCANNING) return@thread
                val result = querySupplyStatusWithRetry(usb, device)
                lastSupplyRefreshAtMs = System.currentTimeMillis()
                if (!isShuttingDown() && result.status != null) {
                    update { it.copy(supplyStatus = result.status, supplyFailureReason = null) }
                }
            } finally {
                supplyRefreshInFlight.set(false)
            }
        }
    }

    private fun closeLegacyTransportForScan() {
        runCatching { legacyTransport?.close() }
        legacyTransport = null
    }

    private fun scanWithCandidateFallback(
        usb: UsbPrinterManager,
        device: android.hardware.usb.UsbDevice,
        output: File,
        resolution: Int,
        colorMode: ScanColorMode,
        brightness: Int,
        contrast: Int,
    ) {
        val candidates = usb.scanTransportCandidates(device)
        if (candidates.isEmpty()) {
            throw java.io.IOException("Scan interface no longer available")
        }
        var lastFailure: Exception? = null
        for (candidate in candidates) {
            try {
                Log.i(TAG, "scan_diag candidate=${candidate.label} result=starting")
                scanWithRetry(
                    openScanTransport = {
                        candidate.open() ?: throw java.io.IOException("Scan interface ${candidate.label} unavailable")
                    },
                    output = output,
                    resolution = resolution,
                    colorMode = colorMode,
                    brightness = brightness,
                    contrast = contrast,
                    candidateLabel = candidate.label,
                    attempts = 1,
                    onProgress = { phase -> updateScanProgressPhase(phase, resolution, colorMode) },
                )
                Log.i(TAG, "scan_diag candidate=${candidate.label} result=success")
                return
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw e
            } catch (e: Exception) {
                lastFailure = e
                Log.w(TAG, "scan_diag candidate=${candidate.label} result=failure reason=${e.message ?: e.javaClass.simpleName}", e)
            }
        }
        throw lastFailure ?: java.io.IOException("All scan interfaces failed")
    }

    /** ScanCaps is a startup probe against a second USB interface, so keep it bounded
     *  and retryable: a transient open/read failure should not permanently hide scanning,
     *  but a genuinely scan-incapable printer should still fail startup promptly. Each
     *  attempt opens and closes its own transport. */
    private fun queryScanCapabilitiesWithRetry(
        usb: UsbPrinterManager,
        device: android.hardware.usb.UsbDevice,
    ): ScanCapsProbeResult {
        var lastFailure: String? = null
        repeat(RETRY_ATTEMPTS) { attempt ->
            val startedAt = System.currentTimeMillis()
            try {
                val capsTransport = usb.openScanTransport(device)
                    ?: return ScanCapsProbeResult(
                        capabilities = null,
                        failureReason = "Scan interface unavailable",
                    )
                try {
                    val caps = LedmCapabilities.query(capsTransport)
                    Log.i(
                        TAG,
                        "scan_diag op=ScanCaps attempt=${attempt + 1}/$RETRY_ATTEMPTS result=success durationMs=${System.currentTimeMillis() - startedAt}",
                    )
                    return ScanCapsProbeResult(capabilities = caps, failureReason = null)
                } finally {
                    capsTransport.close()
                }
            } catch (e: Exception) {
                lastFailure = e.message ?: e.javaClass.simpleName
                Log.w(
                    TAG,
                    "scan_diag op=ScanCaps attempt=${attempt + 1}/$RETRY_ATTEMPTS result=failure durationMs=${System.currentTimeMillis() - startedAt} reason=$lastFailure",
                    e,
                )
                if (attempt < RETRY_ATTEMPTS - 1) Thread.sleep(RETRY_DELAY_MS)
            }
        }
        val failure = lastFailure ?: "ScanCaps query failed"
        Log.w(TAG, "ScanCaps query failed after $RETRY_ATTEMPTS attempts, scan server not started: $failure")
        return ScanCapsProbeResult(capabilities = null, failureReason = failure)
    }

    private fun querySupplyStatusWithRetry(
        usb: UsbPrinterManager,
        device: android.hardware.usb.UsbDevice,
    ): SupplyProbeResult {
        var lastFailure: String? = null
        repeat(SUPPLY_RETRY_ATTEMPTS) { attempt ->
            val startedAt = System.currentTimeMillis()
            try {
                val status = LedmSupplyStatus.query(
                    openTransport = {
                        usb.openScanTransport(device)
                            ?: throw java.io.IOException("LEDM device-management interface unavailable")
                    },
                )
                Log.i(
                    TAG,
                    "supply_diag attempt=${attempt + 1}/$SUPPLY_RETRY_ATTEMPTS result=success durationMs=${System.currentTimeMillis() - startedAt} source=${status.sourcePath} cartridges=${status.cartridges.size}",
                )
                return SupplyProbeResult(status = status, failureReason = null)
            } catch (e: Exception) {
                lastFailure = e.message ?: e.javaClass.simpleName
                Log.w(
                    TAG,
                    "supply_diag attempt=${attempt + 1}/$SUPPLY_RETRY_ATTEMPTS result=failure durationMs=${System.currentTimeMillis() - startedAt} reason=$lastFailure",
                    e,
                )
                if (attempt < SUPPLY_RETRY_ATTEMPTS - 1) Thread.sleep(RETRY_DELAY_MS)
            }
        }
        return SupplyProbeResult(status = null, failureReason = lastFailure ?: "Supply status query failed")
    }

    /** Runs one scan attempt and records structured diagnostics. The caller controls
     *  [attempts]; production uses one attempt per selected scan interface so a physical
     *  scan is never duplicated after the carriage has started moving, while tests can
     *  still exercise bounded retry behavior through this seam. */
    private fun scanWithRetry(
        openScanTransport: () -> UsbTransport,
        output: File,
        resolution: Int,
        colorMode: ScanColorMode,
        brightness: Int,
        contrast: Int,
        candidateLabel: String = "default",
        attempts: Int = SCAN_RETRY_ATTEMPTS,
        onProgress: (ScanProgressPhase) -> Unit = {},
    ) {
        repeat(attempts) { attempt ->
            val startedAt = System.currentTimeMillis()
            try {
                ScanPipeline(openScanTransport, onProgress = onProgress).scan(output, resolution, colorMode, brightness, contrast)
                val outputBytes = validateScanOutput(output)
                Log.i(
                    TAG,
                    "scan_diag op=ScanJob candidate=$candidateLabel attempt=${attempt + 1}/$attempts result=success durationMs=${System.currentTimeMillis() - startedAt} resolution=$resolution colorMode=$colorMode brightness=$brightness contrast=$contrast outputBytes=$outputBytes",
                )
                return
            } catch (e: Exception) {
                val reason = e.message ?: e.javaClass.simpleName
                Log.w(
                    TAG,
                    "scan_diag op=ScanJob candidate=$candidateLabel attempt=${attempt + 1}/$attempts result=failure durationMs=${System.currentTimeMillis() - startedAt} resolution=$resolution colorMode=$colorMode brightness=$brightness contrast=$contrast reason=$reason",
                    e,
                )
                if (attempt == attempts - 1) throw e
                Thread.sleep(SCAN_RETRY_DELAY_MS)
            }
        }
    }

    private fun validateScanOutput(output: File): Long {
        val size = output.length()
        if (size < MIN_VALID_SCAN_BYTES) {
            throw java.io.IOException("Scan output too small: $size bytes")
        }
        val header = output.inputStream().use { input ->
            ByteArray(3).also { bytes ->
                val read = input.read(bytes)
                if (read < bytes.size) throw java.io.IOException("Scan output truncated: $read header bytes")
            }
        }
        val isJpeg = (header[0].toInt() and 0xFF) == 0xFF &&
            (header[1].toInt() and 0xFF) == 0xD8 &&
            (header[2].toInt() and 0xFF) == 0xFF
        if (!isJpeg) {
            throw java.io.IOException(
                "Scan output is not JPEG: header=" +
                    header.joinToString("") { "%02x".format(it.toInt() and 0xFF) },
            )
        }
        return size
    }

    private data class ScanCapsProbeResult(
        val capabilities: ScannerCapabilities?,
        val failureReason: String?,
    )

    private data class SupplyProbeResult(
        val status: SupplyStatus?,
        val failureReason: String?,
    )

    private fun legacyServingMessage(
        makeAndModel: String,
        scanState: ScanState,
        scanFailureReason: String?,
    ): String = when (scanState) {
        ScanState.READY -> "Serving $makeAndModel (printing and scanning)"
        ScanState.FAILED -> "Serving $makeAndModel; scanning failed: ${scanFailureReason ?: "unknown error"}"
        ScanState.UNAVAILABLE -> "Serving $makeAndModel; scanning unavailable: ${scanFailureReason ?: "not detected"}"
        ScanState.STARTING -> "Serving $makeAndModel; scanning starting"
        ScanState.SCANNING -> "Serving $makeAndModel; scanning"
    }

    private fun legacyNotificationMessage(
        makeAndModel: String,
        hostAddress: String,
        scanState: ScanState,
        scanFailureReason: String?,
    ): String = when (scanState) {
        ScanState.READY -> "Printing ready at $hostAddress:$IPP_PORT; scanning ready at $hostAddress:$ESCL_PORT"
        ScanState.FAILED -> "Printing ready; scanning failed: ${scanFailureReason ?: "unknown error"}"
        ScanState.UNAVAILABLE -> "Printing ready; scanning unavailable: ${scanFailureReason ?: "not detected"}"
        ScanState.STARTING -> "Printing ready; scanning starting for $makeAndModel"
        ScanState.SCANNING -> "Printing ready; scanning active for $makeAndModel"
    }

    private fun fail(
        message: String,
        manufacturer: String? = null,
        model: String? = null,
        unsupportedDevice: Boolean = false,
    ) {
        if (isShuttingDown()) return
        preserveStatusOnDestroy = true
        update {
            ServerStatus(
                message = message,
                manufacturer = manufacturer,
                model = model,
                unsupportedDevice = unsupportedDevice,
            )
        }
        notify(message)
        stopSelf()
    }

    private fun stopPipeline() = synchronized(lifecycleLock) {
        advertiser?.stopAll(); advertiser = null
        ippServer?.stop(); ippServer = null
        localIppServer?.stop(); localIppServer = null
        // Both stop()/shutdown() below join their worker before returning, so by the time
        // closeLegacyTransport() runs, any in-flight write or scan has already released
        // legacySession's lock — see JobQueue.shutdown and LocalEsclServer.stop.
        localEsclServer?.stop(); localEsclServer = null
        jobQueue?.shutdown(); jobQueue = null
        QueueState.detach()
        rawRelay?.stop(); rawRelay = null
        closeLegacyTransport()
        pool?.closeAll(); pool = null
        servedDeviceId = null
        pipelineActive.set(false)
    }

    /** Routes teardown's transport close through legacySession's lock — see [legacyTransportFor]
     *  for why an unguarded close here would otherwise race an in-flight print write or scan. */
    private fun closeLegacyTransport() {
        val session = legacySession
        legacySession = null
        if (session == null) {
            closeLegacyTransportForScan()
            return
        }
        val closed = session.tryRunExclusive("teardown", LegacyPrinterSession.DEFAULT_TIMEOUT_MS) {
            closeLegacyTransportForScan()
        }
        if (closed == null) {
            Log.w(
                TAG,
                "Teardown could not acquire the legacy printer transport lock within " +
                    "${LegacyPrinterSession.DEFAULT_TIMEOUT_MS}ms — leaving it open for GC",
            )
        }
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        synchronized(wakeLockLock) {
            wakeLock?.acquire(timeoutMs)
        }
    }

    private fun releaseWakeLock() {
        synchronized(wakeLockLock) {
            if (wakeLock?.isHeld == true) {
                runCatching { wakeLock?.release() }
            }
        }
    }

    override fun onDestroy() {
        shutdownRequested.set(true)
        startupThread?.interrupt()
        stopPipeline()
        runCatching { unregisterReceiver(detachReceiver) }
        synchronized(wakeLockLock) {
            while (wakeLock?.isHeld == true) {
                runCatching { wakeLock?.release() }
            }
        }
        if (preserveStatusOnDestroy) {
            update { it.copy(running = false, ip = null, port = null, scanPort = null, connectedAt = null) }
        } else {
            update { ServerStatus() }
        }
        ActivityLog.clear()
        super.onDestroy()
    }

    private fun update(transform: (ServerStatus) -> ServerStatus) = ServerState.update(transform)

    private fun buildNotification(text: String): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Print server", NotificationManager.IMPORTANCE_LOW)
        )
        val tap = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(tap)
            .setOngoing(true)
            .build()
    }

    private fun notify(text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    companion object {
        private const val TAG = "ServerService"
        private const val CHANNEL_ID = "airspool"
        private const val NOTIFICATION_ID = 1
        const val IPP_PORT = 8631
        const val RAW_PORT = 9100
        const val ESCL_PORT = 8632
        private const val RETRY_ATTEMPTS = 4
        private const val SUPPLY_RETRY_ATTEMPTS = 2
        private const val SUPPLY_REFRESH_MIN_INTERVAL_MS = 15_000L
        private const val RETRY_DELAY_MS = 400L
        private const val SCAN_RETRY_ATTEMPTS = 3
        private const val SCAN_RETRY_DELAY_MS = 5000L // HPLIP's own guidance: "retry after a few seconds"
        private const val MIN_VALID_SCAN_BYTES = 1024L
    }
}
