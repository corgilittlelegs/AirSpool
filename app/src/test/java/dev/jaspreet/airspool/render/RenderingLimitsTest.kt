package dev.jaspreet.airspool.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class RenderingLimitsTest {
    @Test
    fun `default limits impose no arbitrary page or aggregate byte cap`() {
        val limits = RenderingLimits()
        assertEquals(Int.MAX_VALUE, limits.maxPages)
        assertEquals(Long.MAX_VALUE, limits.maxTotalRasterBytes)
        assertEquals(Long.MAX_VALUE, limits.maxEncodedBytes)
        assertEquals(Long.MAX_VALUE, limits.maxRasterInputBytes)
    }

    @Test
    fun `forDirectory derives limits from available storage minus reserve`() {
        val dir = kotlin.io.path.createTempDirectory("render-limits-dir").toFile()
        try {
            val limits = RenderingLimits.forDirectory(dir, reserveBytes = 1_000L)
            val usable = dir.usableSpace
            if (usable > 1_000L) {
                assertTrue(limits.maxTotalRasterBytes > 0L)
                assertTrue(limits.maxTotalRasterBytes <= usable)
                assertEquals(limits.maxTotalRasterBytes, limits.maxEncodedBytes)
                assertEquals(limits.maxTotalRasterBytes, limits.maxRasterInputBytes)
            } else {
                assertTrue(limits.maxTotalRasterBytes > 0L)
            }
            assertEquals(Int.MAX_VALUE, limits.maxPages)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test(expected = IOException::class)
    fun `rejects more decoded pages than configured`() {
        val pages = (1..3).map { File("page-$it.ppm") }
        validateRenderedPages(pages, RenderingLimits(maxPages = 2))
    }

    @Test(expected = IOException::class)
    fun `rejects aggregate decoded raster bytes above configured limit`() {
        val dir = kotlin.io.path.createTempDirectory("render-limits").toFile()
        try {
            val first = File(dir, "one.ppm").apply { writeBytes(ByteArray(6)) }
            val second = File(dir, "two.ppm").apply { writeBytes(ByteArray(5)) }
            validateRenderedPages(listOf(first, second), RenderingLimits(maxTotalRasterBytes = 10))
        } finally {
            dir.deleteRecursively()
        }
    }
}
