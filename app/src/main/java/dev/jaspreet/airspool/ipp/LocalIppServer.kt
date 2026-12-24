package dev.jaspreet.airspool.ipp

import com.hp.jipp.encoding.AttributeGroup
import dev.jaspreet.airspool.access.ClientAccessGate
import dev.jaspreet.airspool.access.NetworkService
import com.hp.jipp.encoding.AttributeGroup.Companion.groupOf
import com.hp.jipp.encoding.IppInputStream
import com.hp.jipp.encoding.IppOutputStream
import com.hp.jipp.encoding.IppPacket
import com.hp.jipp.encoding.Tag
import com.hp.jipp.model.JobState as IppJobState
import com.hp.jipp.model.Operation
import com.hp.jipp.model.PrinterState
import com.hp.jipp.model.Status
import com.hp.jipp.model.Types
import dev.jaspreet.airspool.http.BodyReader
import dev.jaspreet.airspool.http.BodyTooLargeException
import dev.jaspreet.airspool.http.DecodedBodyInputStream
import dev.jaspreet.airspool.http.HttpBodyFraming
import dev.jaspreet.airspool.http.HttpHead
import dev.jaspreet.airspool.http.bodyFraming
import dev.jaspreet.airspool.jobs.ColorMode
import dev.jaspreet.airspool.jobs.JobQueue
import dev.jaspreet.airspool.jobs.JobQueueCapacityException
import dev.jaspreet.airspool.jobs.JobState
import dev.jaspreet.airspool.jobs.PrintJob
import dev.jaspreet.airspool.jobs.PrintQuality
import dev.jaspreet.airspool.profile.MediaSizes
import dev.jaspreet.airspool.render.RenderingLimits
import dev.jaspreet.airspool.render.availableStorageBudget
import dev.jaspreet.airspool.scan.SupplyStatus
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore

/**
 * A synthetic IPP printer: the app IS the printer as far as clients can tell.
 * Tier-2 counterpart of IppRelayServer (there is no printer-side IPP to relay).
 */
class LocalIppServer(
    private val port: Int,
    private val capabilities: PrinterCapabilities,
    private val jobQueue: JobQueue,
    private val spoolDir: File,
    private val maxDocumentBytes: Long? = null,
    private val maxAggregateSpoolBytes: Long? = null,
    private val maxConcurrentClients: Int = 64,
    private val supplyStatusProvider: () -> SupplyStatus? = { null },
    private val clientAccessGate: ClientAccessGate = ClientAccessGate.ALLOW_ALL,
) {
    @Volatile private var serverSocket: ServerSocket? = null
    private val activeSockets = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()
    private val executor = Executors.newCachedThreadPool()

    // Same rationale as IppRelayServer: bound thread growth from concurrent
    // connections so a flood of LAN connections can't OOM the app.
    private val clientSlots = Semaphore(maxConcurrentClients)
    private val spoolBudgetLock = Any()

    val actualPort: Int get() = serverSocket?.localPort ?: port

    fun start(bindAddress: InetAddress?) {
        val ss = ServerSocket(port, 50, bindAddress)
        serverSocket = ss
        executor.execute {
            while (!ss.isClosed) {
                val client = try { ss.accept() } catch (_: IOException) { break }
                if (!clientSlots.tryAcquire()) {
                    try { client.close() } catch (_: IOException) {}
                    continue
                }
                executor.execute {
                    try { handleClient(client) } finally { clientSlots.release() }
                }
            }
        }
    }

    private fun handleClient(client: Socket) {
        val clientAddress = client.inetAddress?.hostAddress
        activeSockets.add(client)
        try {
        client.use {
            val cin: BufferedInputStream
            val cout: BufferedOutputStream
            try {
                client.soTimeout = 30_000
                cin = BufferedInputStream(client.getInputStream())
                cout = BufferedOutputStream(client.getOutputStream())
            } catch (_: IOException) {
                return
            }
            while (true) {
                val head = try { HttpHead.parse(cin) ?: break } catch (_: IOException) { break }
                if (!clientAccessGate.allows(clientAddress, NetworkService.TIER2_IPP)) {
                    writeForbidden(cout)
                    break
                }
                val parsedRequestMeta = RequestMeta()
                val response = try {
                    val framing = head.bodyFraming()
                    val effectiveMaxDocBytes = effectiveMaxDocumentBytes()
                    if (
                        head.startLine.endsWith("HTTP/1.1", ignoreCase = true) &&
                        framing !is HttpBodyFraming.Empty &&
                        !(framing is HttpBodyFraming.ContentLength && framing.length > effectiveMaxDocBytes) &&
                        head.get("Expect")?.contains("100-continue", ignoreCase = true) == true
                    ) {
                        cout.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
                        cout.flush()
                    }
                    val decodedBody = DecodedBodyInputStream(head, cin, effectiveMaxDocBytes)
                    handleIpp(decodedBody, clientAddress, parsedRequestMeta)
                } catch (e: BodyTooLargeException) {
                    errorResponse(parsedRequestMeta.requestId, Status.clientErrorRequestEntityTooLarge)
                        .copy(versionNumber = parsedRequestMeta.versionNumber)
                } catch (e: IOException) {
                    break
                } catch (e: Exception) {
                    android.util.Log.w("LocalIppServer", "IPP request failed: ${e.message}", e)
                    errorResponse(parsedRequestMeta.requestId, Status.serverErrorInternalError)
                        .copy(versionNumber = parsedRequestMeta.versionNumber)
                }
                val respBytes = ByteArrayOutputStream().also { IppOutputStream(it).write(response) }.toByteArray()
                val closeAfter = response.status == Status.clientErrorRequestEntityTooLarge ||
                    head.get("Connection")?.equals("close", ignoreCase = true) == true
                try {
                    val connHeader = if (closeAfter) "Connection: close\r\n" else ""
                    cout.write(
                        ("HTTP/1.1 200 OK\r\nContent-Type: application/ipp\r\n" +
                            connHeader +
                            "Content-Length: ${respBytes.size}\r\n\r\n").toByteArray(Charsets.ISO_8859_1)
                    )
                    cout.write(respBytes)
                    cout.flush()
                } catch (_: IOException) {
                    break
                }
                if (closeAfter) break
            }
        }
        } finally {
            activeSockets.remove(client)
        }
    }

    private class RequestMeta(
        var requestId: Int = 0,
        var versionNumber: Int = 0x0200,
    )

    /**
     * Parses the IPP attribute-group packet directly off [decodedBody] — a bounded, in-memory
     * prefix — then dispatches. Print-Job/Send-Document read whatever document bytes remain
     * *directly off the same stream* into a spool file (see [streamToFile]); no operation ever
     * materializes the document as a `ByteArray`.
     *
     * [input] (the [IppInputStream] wrapping [decodedBody]) is drained to its logical end no
     * matter which branch runs or whether it throws, so a persistent connection's next pipelined
     * request always finds the raw socket stream correctly positioned right after this body.
     */
    private fun handleIpp(
        decodedBody: DecodedBodyInputStream,
        clientAddress: String?,
        meta: RequestMeta = RequestMeta(),
    ): IppPacket {
        val input = IppInputStream(decodedBody)
        try {
            val request = input.readPacket()
            meta.requestId = request.requestId
            meta.versionNumber = request.versionNumber
            val response = when (request.code) {
                Operation.getPrinterAttributes.code -> getPrinterAttributes(request)
                Operation.validateJob.code -> validateJob(request)
                Operation.printJob.code -> printJob(request, input, clientAddress)
                Operation.createJob.code -> createJob(request, clientAddress)
                Operation.sendDocument.code -> sendDocument(request, input, clientAddress)
                Operation.closeJob.code -> closeJob(request, clientAddress)
                Operation.getJobAttributes.code -> jobAttributes(request, clientAddress)
                Operation.getJobs.code -> getJobs(request, clientAddress)
                Operation.cancelJob.code -> cancelJob(request, clientAddress)
                Operation.cancelMyJobs.code -> cancelMyJobs(request, clientAddress)
                Operation.identifyPrinter.code -> IppPacket(Status.successfulOk, request.requestId, operationGroup())
                else -> errorResponse(request.requestId, Status.serverErrorOperationNotSupported)
            }
            // RFC 2911 section 3.1.8 requires the response to use the request's IPP version.
            // JIPP's Status constructor defaults to IPP 2.0, which made otherwise successful
            // IPP 1.1 operations fail strict clients such as macOS's ipptool.
            return response.copy(versionNumber = request.versionNumber)
        } finally {
            // Attribute-only operations (Validate-Job, Create-Job, ...) never read `input`
            // themselves, so a client that incorrectly attaches trailing bytes to one of those
            // would otherwise leave them unread — drain unconditionally rather than trusting
            // each handler to fully consume its share.
            drainRemaining(input)
        }
    }

    private fun drainRemaining(input: InputStream) {
        val buf = ByteArray(65536)
        while (input.read(buf) >= 0) {
            // discard — this only runs past what a well-behaved handler already consumed.
        }
    }

    private fun getPrinterAttributes(request: IppPacket): IppPacket {
        val activeJobs = jobQueue.listActive()
        val liveState = if (activeJobs.any { it.state == JobState.PROCESSING }) {
            PrinterState.processing
        } else {
            PrinterState.idle
        }
        val full = capabilities.asPrinterAttributes(liveState)
            .plus(listOf(Types.queuedJobCount.of(activeJobs.size)))
            .plus(IppMarkerAttributes.from(supplyStatusProvider()))
        val requested = request[Tag.operationAttributes]?.getValues(Types.requestedAttributes)
        val filtered = if (requested.isNullOrEmpty() || requested.contains("all")) {
            full
        } else {
            AttributeGroup.groupOf(Tag.printerAttributes, full.filter { it.name in requested })
        }
        return IppPacket(Status.successfulOk, request.requestId, operationGroup(), filtered)
    }

    private fun validateJob(request: IppPacket): IppPacket {
        val format = documentFormat(request)
        if (!isFormatSupported(format)) {
            return documentFormatNotSupported(request.requestId, format)
        }
        return IppPacket(Status.successfulOk, request.requestId, operationGroup())
    }

    private fun printJob(request: IppPacket, input: InputStream, clientAddress: String?): IppPacket {
        val requestedUri = request[Tag.operationAttributes]?.getValue(Types.printerUri)
        if (requestedUri == null) {
            return errorResponse(request.requestId, Status.clientErrorBadRequest)
        }
        val format = documentFormat(request)
        if (!isFormatSupported(format)) {
            return documentFormatNotSupported(request.requestId, format)
        }
        spoolDir.mkdirs()
        val spool = File.createTempFile("job", spoolExtension(format), spoolDir)
        val written = try {
            streamToFile(input, spool, append = false)
        } catch (_: SpoolQuotaExceededException) {
            return errorResponse(request.requestId, Status.serverErrorNotAcceptingJobs)
        }
        if (written == 0L) {
            spool.delete()
            return errorResponse(request.requestId, Status.clientErrorBadRequest)
        }
        val name = request[Tag.operationAttributes]?.getValue(Types.jobName)?.value ?: "untitled"
        val jobId = try {
            jobQueue.submit(
                spool, name, format, clientAddress,
                resolveQuality(request), resolveColorMode(request), resolveMedia(request),
            )
        } catch (_: JobQueueCapacityException) {
            spool.delete()
            return errorResponse(request.requestId, Status.serverErrorTooManyJobs)
        }
        // Report the queue's real state — submit() only enqueues, it does not
        // guarantee the worker has started (previously this hardcoded "processing").
        val actualState = jobQueue.get(jobId)?.state ?: JobState.PENDING
        return IppPacket(
            Status.successfulOk, request.requestId,
            operationGroup(),
            groupOf(
                Tag.jobAttributes,
                Types.jobId.of(jobId),
                Types.jobUri.of(capabilities.printerUri.resolve("job/$jobId")),
                Types.jobState.of(ippState(actualState)),
                Types.jobStateReasons.of("none"),
            ),
        )
    }

    /** Create-Job: reserves a job-id before any document bytes arrive (two-phase print). */
    private fun createJob(request: IppPacket, clientAddress: String?): IppPacket {
        val requestedUri = request[Tag.operationAttributes]?.getValue(Types.printerUri)
        if (requestedUri == null) {
            return errorResponse(request.requestId, Status.clientErrorBadRequest)
        }
        val format = documentFormat(request)
        if (!isFormatSupported(format)) {
            return documentFormatNotSupported(request.requestId, format)
        }
        spoolDir.mkdirs()
        val spool = File.createTempFile("job", spoolExtension(format), spoolDir)
        val name = request[Tag.operationAttributes]?.getValue(Types.jobName)?.value ?: "untitled"
        val jobId = try {
            jobQueue.reserve(
                spool, name, format, clientAddress,
                resolveQuality(request), resolveColorMode(request), resolveMedia(request),
            )
        } catch (_: JobQueueCapacityException) {
            spool.delete()
            return errorResponse(request.requestId, Status.serverErrorTooManyJobs)
        }
        return IppPacket(
            Status.successfulOk, request.requestId,
            operationGroup(),
            groupOf(
                Tag.jobAttributes,
                Types.jobId.of(jobId),
                Types.jobUri.of(capabilities.printerUri.resolve("job/$jobId")),
                Types.jobState.of(IppJobState.pending),
                Types.jobStateReasons.of("job-incoming"),
            ),
        )
    }

    /** Send-Document: delivers the document bytes for a job reserved via Create-Job. */
    private fun sendDocument(request: IppPacket, input: InputStream, clientAddress: String?): IppPacket {
        val jobId = request[Tag.operationAttributes]?.getValue(Types.jobId)
            ?: return errorResponse(request.requestId, Status.clientErrorBadRequest)
        val job = jobQueue.getOwned(jobId, clientAddress)
            ?: return errorResponse(request.requestId, Status.clientErrorNotFound)
        // The first Send-Document claims the reserved job before any bytes are read. A
        // duplicate/replayed request now fails while the first one is still spooling instead
        // of appending to the same file or enqueueing the same job twice.
        if (jobQueue.beginSpoolingOwned(jobId, clientAddress) == null) {
            return errorResponse(request.requestId, Status.clientErrorNotPossible)
        }
        try {
            val written = streamToFile(input, job.spoolFile, append = true)
            if (written == 0L) {
                jobQueue.fail(jobId, "empty-document")
                return errorResponse(request.requestId, Status.clientErrorBadRequest)
            }
        } catch (e: BodyTooLargeException) {
            // streamToFile already truncated job.spoolFile back to its pre-call (empty)
            // length — but the job itself would otherwise stay PENDING forever: never
            // enqueued (correct — we must not race the worker with a truncated document),
            // yet also never finalized, so it shows as permanently "printing" in the
            // activity feed and never frees its queue slot. Finalize it as failed here,
            // distinctly from render/document-format failures, before the caller (handleClient)
            // turns this exception into the client-facing 413 response.
            jobQueue.fail(jobId, "request-entity-too-large")
            throw e
        } catch (_: SpoolQuotaExceededException) {
            jobQueue.fail(jobId, "spool-quota-exceeded")
            return errorResponse(request.requestId, Status.serverErrorNotAcceptingJobs)
        } catch (e: IOException) {
            jobQueue.fail(jobId, "document-receive-error")
            throw e
        }
        // We don't support multi-document jobs, so treat every Send-Document as final
        // regardless of the client's stated intent — matches Print-Job's one-shot model.
        jobQueue.enqueue(jobId)
        val actualState = jobQueue.get(jobId)?.state ?: JobState.PENDING
        return IppPacket(
            Status.successfulOk, request.requestId,
            operationGroup(),
            groupOf(
                Tag.jobAttributes,
                Types.jobId.of(jobId),
                Types.jobUri.of(capabilities.printerUri.resolve("job/$jobId")),
                Types.jobState.of(ippState(actualState)),
                Types.jobStateReasons.of("none"),
            ),
        )
    }

    /** Close-Job: no-op beyond validating the job exists — Send-Document already enqueues it. */
    private fun closeJob(request: IppPacket, clientAddress: String?): IppPacket {
        val jobId = request[Tag.operationAttributes]?.getValue(Types.jobId)
            ?: return errorResponse(request.requestId, Status.clientErrorBadRequest)
        val job = jobQueue.getOwned(jobId, clientAddress)
            ?: return errorResponse(request.requestId, Status.clientErrorNotFound)
        return IppPacket(
            Status.successfulOk, request.requestId,
            operationGroup(),
            jobAttributesGroup(job),
        )
    }

    private fun getJobs(request: IppPacket, clientAddress: String?): IppPacket {
        val jobGroups = jobQueue.listActiveForClient(clientAddress).map(::jobAttributesGroup)
        return IppPacket(Status.successfulOk, request.requestId, *(listOf(operationGroup()) + jobGroups).toTypedArray())
    }

    private fun cancelMyJobs(request: IppPacket, clientAddress: String?): IppPacket {
        jobQueue.listActiveForClient(clientAddress).forEach { jobQueue.cancelOwned(it.id, clientAddress) }
        return IppPacket(Status.successfulOk, request.requestId, operationGroup())
    }

    private fun jobAttributes(request: IppPacket, clientAddress: String?): IppPacket {
        val jobId = request[Tag.operationAttributes]?.getValue(Types.jobId)
            ?: return errorResponse(request.requestId, Status.clientErrorBadRequest)
        val job = jobQueue.getOwned(jobId, clientAddress)
            ?: return errorResponse(request.requestId, Status.clientErrorNotFound)
        return IppPacket(
            Status.successfulOk, request.requestId,
            operationGroup(),
            jobAttributesGroup(job),
        )
    }

    private fun jobAttributesGroup(job: PrintJob): AttributeGroup {
        val attrs = buildList {
            add(Types.jobId.of(job.id))
            add(Types.jobUri.of(capabilities.printerUri.resolve("job/${job.id}")))
            add(Types.jobState.of(ippState(job.state)))
            add(Types.jobStateReasons.of(job.stateReason))
            job.totalPages?.let { total -> add(Types.jobImpressions.of(total)) }
            if (job.totalPages != null || job.completedPages > 0) {
                add(Types.jobImpressionsCompleted.of(job.completedPages))
                add(Types.jobMediaSheetsCompleted.of(job.completedPages))
            }
            job.stateMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                add(Types.jobStateMessage.of(msg))
            }
        }
        return AttributeGroup.groupOf(Tag.jobAttributes, attrs)
    }

    private fun cancelJob(request: IppPacket, clientAddress: String?): IppPacket {
        val jobId = request[Tag.operationAttributes]?.getValue(Types.jobId)
            ?: return errorResponse(request.requestId, Status.clientErrorBadRequest)
        val job = jobQueue.getOwned(jobId, clientAddress)
            ?: return errorResponse(request.requestId, Status.clientErrorNotFound)
        return if (jobQueue.cancelOwned(jobId, clientAddress)) {
            IppPacket(Status.successfulOk, request.requestId, operationGroup())
        } else {
            // Surface *why* it couldn't be canceled (already processing/completed/etc)
            // via status-message, the standard IPP attribute for human-readable error text.
            val reason = job.state.name.lowercase()
            errorResponse(
                request.requestId, Status.clientErrorNotPossible,
                groupOf(Tag.operationAttributes, Types.statusMessage.of("job already $reason")),
            )
        }
    }

    private fun documentFormat(request: IppPacket): String =
        request[Tag.operationAttributes]?.getValue(Types.documentFormat) ?: "application/pdf"

    /** Authoritative check against the profile-declared format list — see
     *  [PrinterCapabilities.formats]. Centralized here so Validate-Job/Print-Job/Create-Job
     *  share one rule; Send-Document deliberately doesn't call this — its job's format was
     *  already validated and fixed at Print-Job/Create-Job time. */
    private fun isFormatSupported(format: String): Boolean = format in capabilities.formats

    private fun documentFormatNotSupported(requestId: Int, format: String): IppPacket = errorResponse(
        requestId, Status.clientErrorDocumentFormatNotSupported,
        groupOf(Tag.operationAttributes, Types.statusMessage.of("document-format $format is not supported")),
    )

    /** job-template attributes can legally arrive in either the job-attributes group
     *  (per RFC 8011) or the operation-attributes group — real clients aren't fully
     *  consistent here (jobName above is already read from operation-attributes for
     *  the same reason), so check both. */
    private fun <T : Any> IppPacket.jobTemplateValue(type: com.hp.jipp.encoding.AttributeType<T>): T? =
        this[Tag.jobAttributes]?.getValue(type) ?: this[Tag.operationAttributes]?.getValue(type)

    /** Missing or unsupported print-quality clamps to NORMAL — same silent-default
     *  pattern documentFormat() already uses for an unrecognized document format. */
    private fun resolveQuality(request: IppPacket): PrintQuality = when (request.jobTemplateValue(Types.printQuality)) {
        com.hp.jipp.model.PrintQuality.draft -> PrintQuality.DRAFT
        com.hp.jipp.model.PrintQuality.high -> PrintQuality.HIGH
        else -> PrintQuality.NORMAL
    }

    /** Missing/unrecognized print-color-mode, or "color" requested on a monochrome-only
     *  printer, clamps to the printer's actual default color mode. */
    private fun resolveColorMode(request: IppPacket): ColorMode {
        val requested = request.jobTemplateValue(Types.printColorMode)
        return when {
            requested == "monochrome" -> ColorMode.MONOCHROME
            requested == "color" && capabilities.color -> ColorMode.COLOR
            else -> if (capabilities.color) ColorMode.COLOR else ColorMode.MONOCHROME
        }
    }

    /** Resolves requested `media-col` (precedence per PWG 5100.7) or `media` against
     *  [PrinterCapabilities.mediaSupported]; returns null when omitted or unsupported. */
    private fun resolveMedia(request: IppPacket): String? {
        val mediaCol = request.jobTemplateValue(Types.mediaCol)
        if (mediaCol != null) {
            val byName = mediaCol.mediaSizeName?.asString()
            if (byName != null && byName in capabilities.mediaSupported) return byName
            val size = mediaCol.mediaSize
            val x = size?.xDimension
            val y = size?.yDimension
            if (x != null && y != null) {
                return MediaSizes.matchByDimensions(x, y, capabilities.mediaSupported)?.ippName
            }
            return null
        }
        val media = request.jobTemplateValue(Types.media)?.asString()
        return media?.takeIf { it in capabilities.mediaSupported }
    }

    /**
     * Streams whatever bytes remain on [input] straight to [file] — never materializing them as
     * a `ByteArray` — either truncating (Print-Job, a fresh spool file) or appending (Send-
     * Document, onto a Create-Job-reserved file). Returns the number of bytes written.
     *
     * On failure the file is restored to the state it had before this call: deleted outright for
     * a fresh (non-append) spool file, or truncated back to its pre-call length for an append —
     * an already-reserved job's spool file isn't ours to delete, only to fail cleanly against.
     */
    private fun streamToFile(input: InputStream, file: File, append: Boolean): Long {
        val originalLength = if (append) file.length() else 0L
        var written = 0L
        try {
            FileOutputStream(file, append).use { out ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    synchronized(spoolBudgetLock) {
                        val explicitCap = maxAggregateSpoolBytes
                        if (explicitCap != null) {
                            val onDisk = spoolDir.listFiles()?.sumOf { candidate ->
                                if (candidate.isFile) candidate.length() else 0L
                            } ?: throw SpoolQuotaExceededException()
                            if (n.toLong() > explicitCap - onDisk) {
                                throw SpoolQuotaExceededException()
                            }
                        } else {
                            val usable = spoolDir.usableSpace
                            if (usable > 0L && usable - n.toLong() < RenderingLimits.DEFAULT_STORAGE_RESERVE_BYTES) {
                                throw SpoolQuotaExceededException()
                            }
                        }
                        out.write(buf, 0, n)
                    }
                    written += n
                }
            }
            return written
        } catch (e: Exception) {
            if (append) {
                try { RandomAccessFile(file, "rw").use { it.setLength(originalLength) } } catch (_: IOException) {}
            } else {
                file.delete()
            }
            throw e
        }
    }

    private fun effectiveMaxDocumentBytes(): Long =
        maxDocumentBytes ?: availableStorageBudget(spoolDir)

    private fun spoolExtension(format: String): String = when (format) {
        "image/jpeg" -> ".jpg"
        "image/pwg-raster" -> ".pwg"
        else -> ".pdf"
    }

    private fun ippState(state: JobState): IppJobState = when (state) {
        JobState.PENDING -> IppJobState.pending
        JobState.SPOOLING -> IppJobState.pending
        JobState.PROCESSING -> IppJobState.processing
        JobState.COMPLETED -> IppJobState.completed
        JobState.ABORTED -> IppJobState.aborted
        JobState.CANCELED -> IppJobState.canceled
    }

    private fun operationGroup() = groupOf(
        Tag.operationAttributes,
        Types.attributesCharset.of("utf-8"),
        Types.attributesNaturalLanguage.of("en"),
    )

    private fun errorResponse(requestId: Int, status: Status, extra: AttributeGroup? = null): IppPacket =
        if (extra != null) IppPacket(status, requestId, operationGroup(), extra)
        else IppPacket(status, requestId, operationGroup())

    private fun writeForbidden(cout: BufferedOutputStream) {
        try {
            cout.write(
                "HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    .toByteArray(Charsets.ISO_8859_1),
            )
            cout.flush()
        } catch (_: IOException) {
            // Client already gone; nothing more we can do.
        }
    }

    fun stop() {
        try { serverSocket?.close() } catch (_: IOException) {}
        activeSockets.forEach { try { it.close() } catch (_: IOException) {} }
        activeSockets.clear()
        executor.shutdownNow()
        try { executor.awaitTermination(5_000, java.util.concurrent.TimeUnit.MILLISECONDS) } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private class SpoolQuotaExceededException : IOException("Aggregate spool quota exceeded")
}
