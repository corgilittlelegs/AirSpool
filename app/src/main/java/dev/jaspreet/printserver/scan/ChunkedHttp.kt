package dev.jaspreet.printserver.scan

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

/** Decodes an HTTP/1.1 response's header and chunked-transfer-encoded body (RFC 7230
 *  §4.1) from a [PullReader]. See docs/superpowers/specs/2026-07-19-native-scan-pipeline-design.md
 *  for why LEDM responses are genuinely framed this way. */
object ChunkedHttp {

    /** Reads the status line and headers up to (not including) the blank line. */
    fun readHeader(reader: PullReader): String {
        val header = StringBuilder()
        var skippedLines = 0
        while (true) {
            val line = reader.readLine()
            if (line.startsWith("HTTP/1.1 ") || line == "HTTP/1.1") {
                header.append(line).append("\r\n")
                break
            }
            if (++skippedLines > MAX_HEADER_SYNC_LINES) {
                throw java.io.IOException("HTTP header not found")
            }
        }
        var headerCount = 0
        while (true) {
            val line = reader.readLine()
            if (line.isEmpty()) break
            if (++headerCount > MAX_HEADER_LINES) {
                throw java.io.IOException("Too many HTTP header lines")
            }
            header.append(line).append("\r\n")
        }
        return header.toString()
    }

    fun isSuccess(header: String): Boolean {
        val statusLine = header.lineSequence().firstOrNull() ?: return false
        return SUCCESS_STATUS_REGEX.containsMatchIn(statusLine)
    }

    fun isCreated(header: String): Boolean {
        val statusLine = header.lineSequence().firstOrNull() ?: return false
        return CREATED_STATUS_REGEX.containsMatchIn(statusLine)
    }

    fun headerValue(header: String, name: String): String? =
        header.lineSequence()
            .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.trim()

    /** Reads either a chunked or Content-Length-framed body into memory. */
    fun readBody(header: String, reader: PullReader, maxBytes: Long = DEFAULT_MAX_BODY_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        readBodyTo(header, reader, out, maxBytes)
        return out.toByteArray()
    }

    /** Streams either a chunked or Content-Length-framed body directly to [out]. */
    fun readBodyTo(
        header: String,
        reader: PullReader,
        out: OutputStream,
        maxBytes: Long = DEFAULT_MAX_BODY_BYTES,
    ): Long {
        val transferEncoding = headerValue(header, "Transfer-Encoding")
        if (transferEncoding?.contains("chunked", ignoreCase = true) == true) {
            return readChunkedBodyTo(reader, out, maxBytes)
        }
        val rawLength = headerValue(header, "Content-Length")
        if (rawLength != null) {
            if (rawLength.isEmpty() || rawLength.any { it !in '0'..'9' }) {
                throw IOException("Invalid Content-Length: $rawLength")
            }
            val length = rawLength.toLongOrNull()
                ?: throw IOException("Content-Length out of range: $rawLength")
            if (length > maxBytes) throw IOException("Body exceeds maximum size")
            var remaining = length
            while (remaining > 0L) {
                val piece = minOf(remaining, STREAM_CHUNK_BYTES.toLong()).toInt()
                out.write(reader.readExactly(piece))
                remaining -= piece
            }
            return length
        }
        // Preserve existing LEDM fallback: if neither header is present, attempt chunked decoding.
        return readChunkedBodyTo(reader, out, maxBytes)
    }

    /** Reads a chunked body into memory. Prefer [readChunkedBodyTo] for large payloads. */
    fun readChunkedBody(reader: PullReader, maxBytes: Long = DEFAULT_MAX_BODY_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        readChunkedBodyTo(reader, out, maxBytes)
        return out.toByteArray()
    }

    /** Streams a chunked body directly to [out] without holding the full payload in RAM:
     *  repeated (hex-size line, decoded chunk bytes, trailing CRLF), terminated by a
     *  zero-size chunk and trailer block. */
    fun readChunkedBodyTo(
        reader: PullReader,
        out: OutputStream,
        maxBytes: Long = DEFAULT_MAX_BODY_BYTES,
    ): Long {
        var total = 0L
        while (true) {
            val sizeToken = reader.readLine().substringBefore(';').trim()
            if (sizeToken.isEmpty() || sizeToken.any { !it.isAsciiHex() }) {
                throw IOException("Invalid chunk size")
            }
            val sizeLong = sizeToken.toLongOrNull(16)
                ?: throw IOException("Invalid chunk size")
            if (sizeLong > maxBytes - total) {
                throw IOException("Chunked body exceeds maximum size")
            }
            if (sizeLong == 0L) {
                // Drain optional trailer header lines through the terminating blank line.
                var trailerCount = 0
                while (reader.readLine().isNotEmpty()) {
                    if (++trailerCount > MAX_TRAILER_LINES) {
                        throw IOException("Too many chunk trailer lines")
                    }
                }
                break
            }
            var remaining = sizeLong
            while (remaining > 0L) {
                val piece = minOf(remaining, STREAM_CHUNK_BYTES.toLong()).toInt()
                out.write(reader.readExactly(piece))
                remaining -= piece
                total += piece
            }
            reader.readLine() // trailing CRLF after this chunk's data
        }
        return total
    }

    private fun Char.isAsciiHex(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private const val MAX_HEADER_SYNC_LINES = 32
    private const val MAX_HEADER_LINES = 100
    private const val MAX_TRAILER_LINES = 100
    private const val STREAM_CHUNK_BYTES = 16 * 1024
    private const val DEFAULT_MAX_BODY_BYTES = 64L * 1024L * 1024L
    private val SUCCESS_STATUS_REGEX = Regex("^HTTP/1\\.[01] 2\\d\\d(?:\\s|$)")
    private val CREATED_STATUS_REGEX = Regex("^HTTP/1\\.[01] 201(?:\\s|$)")
}
