package dev.jaspreet.airspool.render

import java.io.File
import java.io.IOException

data class RenderingLimits(
    val maxPages: Int = Int.MAX_VALUE,
    val maxPixelsPerPage: Long = 50_000_000L,
    val maxTotalRasterBytes: Long = Long.MAX_VALUE,
    val maxEncodedBytes: Long = Long.MAX_VALUE,
    val maxRasterInputBytes: Long = Long.MAX_VALUE,
    val maxRasterWidth: Int = 10_000,
    val maxRasterHeight: Int = 15_000,
    val storageReserveBytes: Long = DEFAULT_STORAGE_RESERVE_BYTES,
) {
    companion object {
        /** Safety reserve kept free on the target volume so OS/cache writes never hit ENOSPC. */
        const val DEFAULT_STORAGE_RESERVE_BYTES = 150L * 1_000_000L

        /**
         * Derives byte caps dynamically from the available storage on [dir]'s filesystem
         * rather than arbitrary fixed ceilings, while retaining single-page OOM/dimension guards.
         */
        fun forDirectory(
            dir: File?,
            reserveBytes: Long = DEFAULT_STORAGE_RESERVE_BYTES,
        ): RenderingLimits {
            val budget = availableStorageBudget(dir, reserveBytes)
            return RenderingLimits(
                maxTotalRasterBytes = budget,
                maxEncodedBytes = budget,
                maxRasterInputBytes = budget,
                storageReserveBytes = reserveBytes,
            )
        }
    }
}

/**
 * Returns usable free bytes on [dir]'s filesystem minus [reserveBytes]. When [dir] does not yet
 * exist or reports `usableSpace == 0` (e.g. virtual paths in unit tests), returns [Long.MAX_VALUE]
 * so callers fall back cleanly instead of falsely rejecting inputs.
 */
internal fun availableStorageBudget(
    dir: File?,
    reserveBytes: Long = RenderingLimits.DEFAULT_STORAGE_RESERVE_BYTES,
): Long {
    val target = dir ?: return Long.MAX_VALUE
    val usable = target.usableSpace
    if (usable <= 0L) return Long.MAX_VALUE
    return (usable - reserveBytes).coerceAtLeast(1L)
}

internal fun validateRenderedPages(pages: List<File>, limits: RenderingLimits) {
    if (pages.size > limits.maxPages) {
        throw IOException("Document produced ${pages.size} pages; limit is ${limits.maxPages}")
    }
    var total = 0L
    for (page in pages) {
        val length = page.length()
        if (length > limits.maxTotalRasterBytes - total) {
            throw IOException("Decoded raster output exceeds ${limits.maxTotalRasterBytes} bytes")
        }
        total += length
    }
}
