package dev.jaspreet.printserver.relay

import dev.jaspreet.printserver.usb.UsbTransport
import java.io.IOException
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pool of exclusive IPP-USB channels. IPP-USB rule: one complete HTTP
 * request/response per channel at a time. Lease before forwarding a
 * transaction; release only after the response fully streamed; discard
 * (never release) a channel that may hold a half-finished transaction.
 */
class ChannelPool(transports: List<UsbTransport>) {
    private val queue = ArrayBlockingQueue<UsbTransport>(maxOf(transports.size, 1))
    private val alive = AtomicInteger(transports.size)
    private val closed = AtomicBoolean(false)
    private val discarded = Collections.newSetFromMap(IdentityHashMap<UsbTransport, Boolean>())
    private val allTransports = transports.toList()

    /** Invoked once when the last channel is discarded (printer needs reconnect). */
    @Volatile var onAllChannelsDead: () -> Unit = {}

    init {
        transports.forEach { queue.put(it) }
    }

    fun lease(timeoutMs: Long = 60_000): UsbTransport =
        queue.poll(timeoutMs, TimeUnit.MILLISECONDS)
            ?: throw IOException("Timed out waiting for a free printer channel")

    fun release(transport: UsbTransport) {
        val shouldClose = synchronized(discarded) {
            if (closed.get() || discarded.contains(transport)) {
                true
            } else {
                !queue.offer(transport)
            }
        }
        if (shouldClose) {
            try { transport.close() } catch (_: Exception) {}
        }
    }

    fun discard(transport: UsbTransport) {
        val newlyDiscarded = synchronized(discarded) { discarded.add(transport) }
        if (!newlyDiscarded) return
        try { transport.close() } catch (_: Exception) {}
        if (alive.decrementAndGet() == 0 && !closed.get()) onAllChannelsDead()
    }

    fun closeAll() {
        synchronized(discarded) {
            if (!closed.compareAndSet(false, true)) return
            queue.clear()
            allTransports.forEach { discarded.add(it) }
        }
        allTransports.forEach { t ->
            try { t.close() } catch (_: Exception) {}
        }
    }
}
