package dev.jaspreet.printserver.usb

import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.IOException

class AndroidUsbTransport(
    private val connection: UsbDeviceConnection,
    private val iface: UsbInterface,
    private val outEndpoint: UsbEndpoint,
    private val inEndpoint: UsbEndpoint,
    private val zeroReadRetries: Int = 0,
    private val zeroReadDelayMs: Long = 0,
    private val readTimeoutMs: Int = DEFAULT_PRINT_READ_TIMEOUT_MS,
) : UsbTransport {

    override fun write(data: ByteArray, offset: Int, length: Int) {
        var off = offset
        var left = length
        while (left > 0) {
            val chunk = minOf(left, 16384)
            val n = connection.bulkTransfer(outEndpoint, data, off, chunk, WRITE_TIMEOUT_MS)
            if (n <= 0) throw IOException("USB bulk write failed at offset $off")
            off += n
            left -= n
        }
    }

    /** NOTE: HPLIP's own USB layer (io/hpmud/musb.c's musb_read) treats a 0-byte
     *  bulkTransfer result as "nothing yet, not an error". A prior tight retry loop with
     *  no delay made the real DeskJet 2300-series scan interface less reliable, so the
     *  default remains single-shot. The scan interface can opt into a small delayed
     *  recovery budget, which gives the motor-start transient time to settle without
     *  hammering the USB pipe. */
    override fun read(buffer: ByteArray): Int {
        var zeroReads = 0
        while (true) {
            val n = connection.bulkTransfer(inEndpoint, buffer, buffer.size, readTimeoutMs)
            if (n < 0) throw IOException("USB bulk read failed or timed out")
            if (n > 0) return n
            if (zeroReads >= zeroReadRetries) {
                throw IOException("USB bulk read returned 0 bytes (retries=$zeroReadRetries)")
            }
            zeroReads++
            if (zeroReadDelayMs > 0) Thread.sleep(zeroReadDelayMs)
        }
    }

    override fun close() {
        try { connection.releaseInterface(iface) } catch (_: Exception) {}
        try { connection.close() } catch (_: Exception) {}
    }

    companion object {
        private const val WRITE_TIMEOUT_MS = 30_000
        // Tier 1 IPP-USB / legacy print paths may wait longer while a printer warms up
        // or prints a previous job; the scan path explicitly passes HPLIP's 10s timeout.
        const val DEFAULT_PRINT_READ_TIMEOUT_MS = 60_000
    }
}
