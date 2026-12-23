package dev.jaspreet.printserver.relay

import dev.jaspreet.printserver.http.BodyCopier
import dev.jaspreet.printserver.http.HttpBodyFraming
import dev.jaspreet.printserver.http.HttpHead
import dev.jaspreet.printserver.http.bodyFraming
import dev.jaspreet.printserver.usb.UsbTransport
import dev.jaspreet.printserver.usb.UsbTransportInputStream
import dev.jaspreet.printserver.usb.UsbTransportOutputStream
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

object HttpRelay {
    /** An IPP-USB printer's response (status + attributes, no document body) is small;
     *  cap it tightly so a misbehaving printer cannot exhaust Android heap. */
    private const val MAX_RESPONSE_BYTES = 8L * 1024L * 1024L

    /** Bounded sink: throws once the printer's response exceeds [MAX_RESPONSE_BYTES],
     *  instead of buffering an unbounded amount of memory. */
    private class BoundedByteArrayOutputStream(private val limit: Long) : ByteArrayOutputStream() {
        private var total = 0L
        override fun write(b: Int) { total++; check(); super.write(b) }
        override fun write(b: ByteArray, off: Int, len: Int) { total += len; check(); super.write(b, off, len) }
        private fun check() { if (total > limit) throw IOException("Printer response exceeded $limit bytes") }
    }

    /**
     * Forwards one already-parsed HTTP request ([head] + remaining body on
     * [clientIn]) over [usb] and streams the printer's response to [clientOut].
     * The caller owns channel lease/release/discard.
     *
     * Once the printer's response has been fully read off USB, the transaction
     * is complete from the printer's point of view — a failure delivering that
     * response to [clientOut] (client vanished, socket reset) is not a channel
     * fault and must not cause the caller to discard the USB channel.
     */
    fun forward(head: HttpHead, clientIn: InputStream, clientOut: OutputStream, usb: UsbTransport): Boolean {
        val usbOut = UsbTransportOutputStream(usb)
        val usbIn = BufferedInputStream(UsbTransportInputStream(usb))

        // Only send 100-continue for HTTP/1.1 clients; strip the header before
        // relaying so the printer never runs a second handshake mid-transaction.
        if (head.startLine.endsWith("HTTP/1.1", ignoreCase = true) &&
            head.get("Expect")?.contains("100-continue", ignoreCase = true) == true &&
            head.bodyFraming() !is HttpBodyFraming.Empty
        ) {
            clientOut.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
            clientOut.flush()
            head.remove("Expect")
        }

        val isHeadRequest = head.startLine.startsWith("HEAD ", ignoreCase = true)
        head.set("Host", "localhost")   // some printer firmware rejects unknown hosts
        usbOut.write(head.serialize())
        BodyCopier.copy(head, clientIn, usbOut)
        usbOut.flush()

        // Skip any unsolicited interim 1xx responses from the printer before reading
        // the final response head (RFC 9110 §15.2).
        var respHead: HttpHead
        var interimCount = 0
        while (true) {
            respHead = HttpHead.parse(usbIn) ?: throw IOException("Printer closed channel without response")
            val statusCode = respHead.startLine.split(' ').getOrNull(1)?.toIntOrNull()
            if (statusCode != null && statusCode in 100..199 && statusCode != 101) {
                if (++interimCount > MAX_INTERIM_RESPONSES) {
                    throw IOException("Too many interim 1xx responses from printer")
                }
                continue
            }
            break
        }

        val statusCode = respHead.startLine.split(' ').getOrNull(1)?.toIntOrNull()
        val bodylessResponse = isHeadRequest || statusCode == 204 || statusCode == 304 ||
            (statusCode != null && statusCode in 100..199)
        val respBody = BoundedByteArrayOutputStream(MAX_RESPONSE_BYTES)
        if (!bodylessResponse) {
            BodyCopier.copy(respHead, usbIn, respBody)
        }

        try {
            clientOut.write(respHead.serialize())
            respBody.writeTo(clientOut)
            clientOut.flush()
        } catch (_: IOException) {
            // Printer already handled the request; the client just isn't there to hear back.
        }
        val connTokens = respHead.getAll("Connection")
            .flatMap { it.split(',') }
            .map { it.trim().lowercase(java.util.Locale.ROOT) }
        val isHttp10 = respHead.startLine.startsWith("HTTP/1.0", ignoreCase = true)
        return "close" in connTokens || (isHttp10 && "keep-alive" !in connTokens)
    }

    private const val MAX_INTERIM_RESPONSES = 8
}
