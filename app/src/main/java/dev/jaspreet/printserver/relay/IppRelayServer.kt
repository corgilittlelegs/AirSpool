package dev.jaspreet.printserver.relay

import android.util.Log
import dev.jaspreet.printserver.access.ClientAccessGate
import dev.jaspreet.printserver.access.NetworkService
import dev.jaspreet.printserver.activity.ActivityLog
import dev.jaspreet.printserver.activity.ActivityStatus
import dev.jaspreet.printserver.http.HttpBodyFraming
import dev.jaspreet.printserver.http.HttpHead
import dev.jaspreet.printserver.http.bodyFraming
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.SequenceInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore

/**
 * Accepts LAN HTTP connections and relays each transaction over a pooled
 * IPP-USB channel. Thread-per-connection: both socket and USB I/O block.
 */
class IppRelayServer(
    private val port: Int,
    private val pool: ChannelPool,
    private val monitor: ActivityMonitor = ActivityMonitor.NONE,
    private val leaseTimeoutMs: Long = 60_000,
    private val maxConcurrentClients: Int = 64,
    private val clientAccessGate: ClientAccessGate = ClientAccessGate.ALLOW_ALL,
) {
    @Volatile private var serverSocket: ServerSocket? = null
    private val activeSockets = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()
    private val executor = Executors.newCachedThreadPool()

    // Caps concurrent client threads: without this, a peer on the LAN opening many
    // connections at once (accidentally or maliciously) grows one thread per
    // connection unboundedly and can exhaust memory. Connections beyond the cap are
    // closed immediately instead of queuing, so they fail fast rather than hang.
    private val clientSlots = Semaphore(maxConcurrentClients)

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
                // Parse the head BEFORE leasing, so an idle keep-alive
                // connection never pins a printer channel.
                val head = try { HttpHead.parse(cin) ?: break } catch (_: SocketTimeoutException) { break } catch (_: IOException) { break }
                if (!clientAccessGate.allows(clientAddress, NetworkService.TIER1_IPP)) {
                    writeForbidden(cout)
                    break
                }
                val channel = try {
                    pool.lease(leaseTimeoutMs)
                } catch (e: Exception) {
                    Log.w(TAG, "no free printer channel available, rejecting request", e)
                    writeServiceUnavailable(cout)
                    break
                }

                var relayInput: InputStream = cin
                var activityId: Int? = null
                var sentToChannel = false
                monitor.begin()
                try {
                    val framing = head.bodyFraming()
                    if (
                        head.startLine.endsWith("HTTP/1.1", ignoreCase = true) &&
                        framing !is HttpBodyFraming.Empty &&
                        head.get("Expect")?.contains("100-continue", ignoreCase = true) == true
                    ) {
                        cout.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
                        cout.flush()
                        head.remove("Expect")
                    }

                    val mediaType = head.get("Content-Type")?.substringBefore(';')?.trim()
                    val isIpp = mediaType.equals("application/ipp", ignoreCase = true)
                    if (isIpp) {
                        val (peeked, opId) = peekIppOperation(cin, framing)
                        relayInput = peeked
                        if (opId != null && opId in PRINT_OPERATIONS) {
                            activityId = ActivityLog.record(
                                tier = 1, name = "Print request", status = ActivityStatus.PRINTING,
                                clientAddress = clientAddress,
                                sizeBytes = (framing as? HttpBodyFraming.ContentLength)?.length,
                            )
                        }
                    }

                    sentToChannel = true
                    val printerClosed = HttpRelay.forward(head, relayInput, cout, channel)
                    if (printerClosed) {
                        pool.discard(channel)
                    } else {
                        pool.release(channel)
                    }
                    activityId?.let { id ->
                        ActivityLog.update(id) { it.copy(status = ActivityStatus.PRINTED, completedAt = System.currentTimeMillis()) }
                    }
                    if (printerClosed) break
                } catch (e: Exception) {
                    if (sentToChannel) {
                        // Channel state unknown mid-transaction: never reuse it.
                        Log.w(TAG, "discarding channel after transaction failure", e)
                        pool.discard(channel)
                    } else {
                        // Request failed before a single byte was written to the USB channel.
                        Log.w(TAG, "releasing untouched channel after client request failure", e)
                        pool.release(channel)
                    }
                    activityId?.let { id ->
                        ActivityLog.update(id) { it.copy(status = ActivityStatus.FAILED, completedAt = System.currentTimeMillis(), failureReason = e.message) }
                    }
                    break
                } finally {
                    monitor.end()
                }
                if (head.get("Connection")?.equals("close", ignoreCase = true) == true) break
            }
        }
        } finally {
            activeSockets.remove(client)
        }
    }

    /**
     * Reads up to the first 4 decoded body bytes of an IPP request (version-major,
     * version-minor, operation-id) without touching anything beyond that — no
     * attribute-group or document parsing. Respects HTTP framing so it never blocks
     * past Content-Length, never steals keep-alive bytes, and handles chunked bodies.
     * Always returns a stream that reproduces the original wire bytes verbatim via
     * SequenceInputStream.
     */
    private fun peekIppOperation(cin: InputStream, framing: HttpBodyFraming): Pair<InputStream, Int?> = when (framing) {
        is HttpBodyFraming.Empty -> cin to null
        is HttpBodyFraming.ContentLength -> {
            if (framing.length < 4L) {
                cin to null
            } else {
                val peek = ByteArray(4)
                var read = 0
                while (read < 4) {
                    val n = cin.read(peek, read, 4 - read)
                    if (n < 0) break
                    read += n
                }
                val combined = SequenceInputStream(ByteArrayInputStream(peek, 0, read), cin)
                val opId = if (read == 4) {
                    ((peek[2].toInt() and 0xFF) shl 8) or (peek[3].toInt() and 0xFF)
                } else null
                combined to opId
            }
        }
        is HttpBodyFraming.Chunked -> peekChunkedIppOperation(cin)
    }

    private fun peekChunkedIppOperation(cin: InputStream): Pair<InputStream, Int?> {
        val raw = ByteArrayOutputStream()
        val payload = ByteArray(4)
        var payloadRead = 0
        while (payloadRead < 4 && raw.size() < MAX_CHUNK_PEEK_RAW_BYTES) {
            val lineBytes = readRawLineBounded(cin, raw, MAX_CHUNK_PEEK_RAW_BYTES - raw.size())
                ?: break
            val line = lineBytes.trimEnd('\r', '\n')
            val hex = line.substringBefore(';').trim()
            if (hex.isEmpty() || hex.any { !it.isAsciiHex() }) break
            val chunkSize = hex.toLongOrNull(16) ?: break
            if (chunkSize == 0L) break

            val toRead = minOf(chunkSize, (4 - payloadRead).toLong()).toInt()
            var read = 0
            while (read < toRead) {
                val n = cin.read(payload, payloadRead + read, toRead - read)
                if (n < 0) break
                raw.write(payload, payloadRead + read, n)
                read += n
            }
            payloadRead += read
            if (read < toRead) break
            // If this chunk ended before we got 4 bytes, consume its CRLF separator into raw
            // before reading the next chunk-size line.
            if (payloadRead < 4 && chunkSize == toRead.toLong()) {
                val sep = readRawLineBounded(cin, raw, MAX_CHUNK_PEEK_RAW_BYTES - raw.size()) ?: break
                if (sep != "\r\n" && sep != "\n") break
            }
        }
        val combined = SequenceInputStream(ByteArrayInputStream(raw.toByteArray()), cin)
        val opId = if (payloadRead == 4) {
            ((payload[2].toInt() and 0xFF) shl 8) or (payload[3].toInt() and 0xFF)
        } else null
        return combined to opId
    }

    private fun readRawLineBounded(cin: InputStream, raw: ByteArrayOutputStream, maxBytes: Int): String? {
        if (maxBytes <= 0) return null
        val line = StringBuilder()
        var count = 0
        while (count < maxBytes) {
            val b = cin.read()
            if (b < 0) return if (count == 0) null else line.toString()
            raw.write(b)
            count++
            line.append(b.toChar())
            if (b == '\n'.code) return line.toString()
        }
        return null
    }

    private fun Char.isAsciiHex(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private fun writeServiceUnavailable(cout: OutputStream) {
        try {
            cout.write("HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
            cout.flush()
        } catch (_: IOException) {
            // Client already gone; nothing more we can do.
        }
    }

    private fun writeForbidden(cout: OutputStream) {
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

    private companion object {
        const val TAG = "IppRelayServer"
        const val MAX_CHUNK_PEEK_RAW_BYTES = 1024

        // IPP operation-ids that initiate a print (Print-Job, Create-Job, Send-Document).
        // Everything else (Get-Printer-Attributes, Validate-Job, Cancel-Job, ...) stays silent.
        val PRINT_OPERATIONS = setOf(0x0002, 0x0005, 0x0006)
    }
}
