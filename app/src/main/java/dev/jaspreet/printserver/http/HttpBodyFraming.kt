package dev.jaspreet.printserver.http

import java.io.IOException
import java.util.Locale

internal sealed class HttpBodyFraming {
    data object Empty : HttpBodyFraming()
    data class ContentLength(val length: Long) : HttpBodyFraming()
    data object Chunked : HttpBodyFraming()
}

internal fun parseChunkSize(sizeLine: String): Long {
    val hex = sizeLine.substringBefore(';').trim()
    if (hex.startsWith('-')) throw IOException("Negative chunk size: $sizeLine")
    if (hex.isEmpty() || hex.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
        throw IOException("Bad chunk size: $sizeLine")
    }
    return hex.toLongOrNull(16) ?: throw IOException("Bad chunk size: $sizeLine")
}

internal fun readChunkTrailers(from: java.io.InputStream, onLine: ((String) -> Unit)? = null) {
    var count = 0
    while (true) {
        val line = HttpHead.readLine(from) ?: throw IOException("EOF in trailers")
        if (line.isEmpty()) {
            onLine?.invoke(line)
            return
        }
        if (++count > HttpHead.MAX_HEADER_COUNT) {
            throw IOException("Too many chunk trailer lines (max ${HttpHead.MAX_HEADER_COUNT})")
        }
        onLine?.invoke(line)
    }
}

internal fun HttpHead.bodyFraming(): HttpBodyFraming {
    val transferEncodings = getAll("Transfer-Encoding")
    val contentLengths = getAll("Content-Length")

    if (transferEncodings.isNotEmpty()) {
        if (contentLengths.isNotEmpty()) throw IOException("Content-Length is not allowed with Transfer-Encoding")
        val codings = transferEncodings.flatMap { value ->
            value.split(',').map { it.trim().lowercase(Locale.ROOT) }
        }
        if (codings.any { it.isEmpty() } || codings != listOf("chunked")) {
            throw IOException("Unsupported Transfer-Encoding: ${transferEncodings.joinToString(",")}")
        }
        return HttpBodyFraming.Chunked
    }

    if (contentLengths.isEmpty()) return HttpBodyFraming.Empty
    if (contentLengths.size != 1) throw IOException("Duplicate Content-Length headers")

    val raw = contentLengths.single().trim()
    if (raw.isEmpty() || raw.any { it !in '0'..'9' }) throw IOException("Invalid Content-Length: $raw")
    return HttpBodyFraming.ContentLength(raw.toLongOrNull() ?: throw IOException("Content-Length is too large: $raw"))
}
