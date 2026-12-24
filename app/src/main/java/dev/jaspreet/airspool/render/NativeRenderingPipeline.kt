package dev.jaspreet.airspool.render

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import dev.jaspreet.airspool.jobs.ColorMode
import dev.jaspreet.airspool.jobs.PrintQuality
import dev.jaspreet.airspool.profile.MediaSizes
import java.io.File
import java.io.IOException

/**
 * Ghostscript (PDF -> PPM pages) or Android's built-in JPEG decoder (single-page
 * image/jpeg jobs), then hpcups (RGB -> PCL3-GUI). Multi-page PDFs: ppmraw with %d
 * in the output name emits one file per page; pages are encoded in order and
 * concatenated into [output].
 */
class NativeRenderingPipeline(
    private val workDir: File,
    private val ppdPath: String,
    /** Verified profile this pipeline was built from, if any — included in render-failure
     *  logs only (not part of the render path itself). Optional/defaulted so existing
     *  callers/tests that don't have a profile in scope don't need to change. */
    private val profileId: String? = null,
    private val limits: RenderingLimits = RenderingLimits.forDirectory(workDir),
    private val onProgress: (completedPages: Int, totalPages: Int, message: String) -> Unit = { _, _, _ -> },
) : RenderingPipeline {

    companion object {
        private const val TAG = "NativeRenderingPipeline"

        // Bounds a decoded JPEG's memory footprint (ARGB_8888 bitmap + RGB copies below);
        // 50 megapixels is well beyond any realistic printed page at this pipeline's max dpi.
        // FastDraft/Normal/Best all live in the bundled PPD; Best differs from Normal only
        // via the OutputMode option string below, not resolution — both render at 600dpi.
        // Photo(1200dpi) has no reachable IPP print-quality mapping (see PrintOptions.kt).
        //
        // internal (not private) and on the companion object so this is the single source of
        // truth other code can reference directly instead of duplicating the mapping by hand —
        // e.g. PrinterCapabilitiesTest asserts the IPP-advertised resolutions against this exact
        // function rather than reflecting into a private method or hand-copying the DRAFT=300/
        // NORMAL,HIGH=600 rule (which could then silently drift from the real renderer).
        internal fun dpiFor(quality: PrintQuality): Int = if (quality == PrintQuality.DRAFT) 300 else 600

        internal fun hpcupsOptions(quality: PrintQuality, colorMode: ColorMode, media: String? = null): String {
            val outputMode = when (quality) {
                PrintQuality.DRAFT -> "FastDraft"
                PrintQuality.NORMAL -> "Normal"
                PrintQuality.HIGH -> "Best"
            }
            val colorModel = if (colorMode == ColorMode.COLOR) "RGB" else "KGray"
            val pageSize = media?.let(MediaSizes::byIppName)?.ppdName
            return if (pageSize != null) {
                "ColorModel=$colorModel OutputMode=$outputMode PageSize=$pageSize"
            } else {
                "ColorModel=$colorModel OutputMode=$outputMode"
            }
        }

        private const val MIN_JPEG_DECODE_PIXELS = 16_000_000L

        /** Adaptive JPEG decode pixel budget derived from the process heap and [limits]. */
        private fun jpegTargetPixels(limits: RenderingLimits): Long {
            val heapBudget = Runtime.getRuntime().maxMemory() / 16L
            return heapBudget.coerceIn(MIN_JPEG_DECODE_PIXELS, limits.maxPixelsPerPage)
        }

        /** Returns the PDF page count via Android's PDFium-backed [PdfRenderer], or null if unavailable. */
        internal fun countPdfPages(pdf: File): Int? = try {
            ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount.takeIf { count -> count > 0 } }
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun render(
        document: File, output: File, format: String,
        quality: PrintQuality, colorMode: ColorMode, media: String?,
    ) {
        val dpi = dpiFor(quality)
        val options = hpcupsOptions(quality, colorMode, media)
        when (format) {
            "image/jpeg" -> renderJpeg(document, output, dpi, options, format, quality, colorMode)
            "image/pwg-raster" -> renderPwgRaster(document, output, options, format, quality, colorMode)
            else -> renderPdf(document, output, dpi, options, format, quality, colorMode)
        }
    }

    private fun renderPwgRaster(
        raster: File, output: File, options: String,
        format: String, quality: PrintQuality, colorMode: ColorMode,
    ) {
        onProgress(0, 1, "Encoding raster")
        val code = HpcupsNative.encodeRasterGuarded(
            raster.absolutePath,
            ppdPath,
            output.absolutePath,
            options,
            limits,
        )
        checkResult(code, format, quality, colorMode)
        checkEncodedSize(output.length())
        onProgress(1, 1, "Encoded raster")
    }

    private fun renderJpeg(
        jpeg: File, output: File, dpi: Int, options: String,
        format: String, quality: PrintQuality, colorMode: ColorMode,
    ) {
        // Check the declared dimensions before decoding actual pixels — a tiny file can
        // claim an enormous width/height (decompression bomb) and blow up memory on the
        // full decode below. inJustDecodeBounds only parses the header, no pixel buffer.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(jpeg.absolutePath, bounds)
        val declaredPixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || declaredPixels > limits.maxPixelsPerPage) {
            throw IOException("JPEG dimensions ${bounds.outWidth}x${bounds.outHeight} exceed limit")
        }
        var sampleSize = 1
        val targetPixels = jpegTargetPixels(limits)
        while ((bounds.outWidth / sampleSize).toLong() * (bounds.outHeight / sampleSize).toLong() > targetPixels) {
            sampleSize *= 2
        }
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeFile(jpeg.absolutePath, decodeOptions)
            ?: throw IOException("Could not decode JPEG")
        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixelsLong = width.toLong() * height.toLong()
            if (width <= 0 || height <= 0 || pixelsLong > limits.maxPixelsPerPage || pixelsLong > Int.MAX_VALUE / 3L) {
                throw IOException("Decoded JPEG dimensions ${width}x$height exceed limit")
            }
            // Convert row-by-row to avoid holding a second full-frame IntArray in heap
            // alongside the ARGB_8888 bitmap and packed RGB buffer.
            val rowPixels = IntArray(width)
            val rgb = ByteArray((pixelsLong * 3L).toInt())
            var i = 0
            for (y in 0 until height) {
                bitmap.getPixels(rowPixels, 0, width, 0, y, width, 1)
                for (pixel in rowPixels) {
                    rgb[i++] = ((pixel shr 16) and 0xFF).toByte()
                    rgb[i++] = ((pixel shr 8) and 0xFF).toByte()
                    rgb[i++] = (pixel and 0xFF).toByte()
                }
            }
            onProgress(0, 1, "Encoding image")
            val code = HpcupsNative.encodeGuarded(rgb, width, height, dpi, ppdPath, output.absolutePath, options)
            checkResult(code, format, quality, colorMode)
            checkEncodedSize(output.length())
            onProgress(1, 1, "Encoded image")
        } finally {
            bitmap.recycle()
        }
    }

    private fun renderPdf(
        pdf: File, output: File, dpi: Int, options: String,
        format: String, quality: PrintQuality, colorMode: ColorMode,
    ) {
        val renderTmpRoot = File(workDir, "render-tmp").apply { mkdirs() }
        val pageDir = File(renderTmpRoot, "pages-${System.nanoTime()}").apply { mkdirs() }
        try {
            val pageCount = countPdfPages(pdf)
            if (pageCount != null) {
                if (pageCount > limits.maxPages) {
                    throw IOException("Document has $pageCount pages; limit is ${limits.maxPages}")
                }
                val renderer = GhostscriptRenderer(dpi)
                output.outputStream().use { out ->
                    var encodedBytes = 0L
                    for (pageNumber in 1..pageCount) {
                        ensureStorageAvailable(pageDir, "render page $pageNumber")
                        onProgress(pageNumber - 1, pageCount, "Rendering page $pageNumber of $pageCount")
                        val pageFile = File(pageDir, "page-%03d.ppm".format(pageNumber))
                        val pageOut = File(pageDir, "page-%03d.pcl".format(pageNumber))
                        try {
                            renderer.renderPageToPpm(pdf, pageNumber, pageFile)
                            if (pageFile.length() > limits.maxTotalRasterBytes) {
                                throw IOException("Decoded page $pageNumber exceeds ${limits.maxTotalRasterBytes} bytes")
                            }
                            encodedBytes = encodeAndAppendPage(
                                pageFile, pageOut, out, dpi, options,
                                format, quality, colorMode, encodedBytes,
                            )
                            onProgress(pageNumber, pageCount, "Rendered page $pageNumber of $pageCount")
                        } finally {
                            // Free scratch space immediately so peak usage stays at ~1 page
                            // regardless of how many pages the PDF contains.
                            pageFile.delete()
                            pageOut.delete()
                        }
                    }
                }
            } else {
                // Fallback for PDFs that PdfRenderer cannot open: render all pages via
                // Ghostscript (no artificial page cap unless explicitly configured), then
                // encode and delete each page sequentially.
                val maxPagesOverride = limits.maxPages.takeIf { it != Int.MAX_VALUE }
                val pattern = File(pageDir, "page-%03d.ppm")
                GhostscriptRenderer(dpi, maxPagesOverride).renderToPpm(pdf, pattern)
                val pages = pageDir.listFiles { f -> f.name.endsWith(".ppm") }?.sortedBy { it.name }
                    ?: emptyList()
                if (pages.isEmpty()) throw IOException("Ghostscript produced no pages")
                if (maxPagesOverride != null && pages.size > maxPagesOverride) {
                    throw IOException("Document produced ${pages.size} pages; limit is $maxPagesOverride")
                }

                output.outputStream().use { out ->
                    var encodedBytes = 0L
                    for (page in pages) {
                        val pageOut = File(pageDir, "${page.name}.pcl")
                        try {
                            if (page.length() > limits.maxTotalRasterBytes) {
                                throw IOException("Decoded page ${page.name} exceeds ${limits.maxTotalRasterBytes} bytes")
                            }
                            encodedBytes = encodeAndAppendPage(
                                page, pageOut, out, dpi, options,
                                format, quality, colorMode, encodedBytes,
                            )
                        } finally {
                            page.delete()
                            pageOut.delete()
                        }
                    }
                }
            }
        } finally {
            pageDir.deleteRecursively()
        }
    }

    private fun encodeAndAppendPage(
        pageFile: File,
        pageOut: File,
        out: java.io.OutputStream,
        dpi: Int,
        options: String,
        format: String,
        quality: PrintQuality,
        colorMode: ColorMode,
        encodedBytesSoFar: Long,
    ): Long {
        val img = pageFile.inputStream().buffered().use { PpmImage.parse(it, limits.maxPixelsPerPage) }
        val code = HpcupsNative.encodeGuarded(
            img.rgb, img.width, img.height, dpi, ppdPath, pageOut.absolutePath, options,
        )
        checkResult(code, format, quality, colorMode, page = pageFile.name)
        val pageBytes = pageOut.length()
        if (pageBytes > limits.maxEncodedBytes - encodedBytesSoFar) {
            throw IOException("Encoded renderer output exceeds ${limits.maxEncodedBytes} bytes")
        }
        pageOut.inputStream().use { it.copyTo(out) }
        return encodedBytesSoFar + pageBytes
    }

    private fun ensureStorageAvailable(dir: File, action: String) {
        val usable = dir.usableSpace
        if (usable > 0L && usable < limits.storageReserveBytes) {
            throw IOException(
                "Insufficient storage space to $action (only ${usable / 1_000_000}MB free; keeping ${limits.storageReserveBytes / 1_000_000}MB reserve)",
            )
        }
    }

    private fun checkEncodedSize(bytes: Long) {
        if (bytes > limits.maxEncodedBytes) {
            throw IOException("Encoded renderer output exceeds ${limits.maxEncodedBytes} bytes")
        }
    }

    /**
     * Maps a raw hpcups return code to [HpcupsResult] and throws [IOException] on anything
     * but success. Logs the profile id (if known), format, quality, color mode, and (for
     * multi-page PDFs) which page failed, so a failure is diagnosable from Logcat alone —
     * `JobQueue.process()` catches this as a generic `Exception` and only records a coarse
     * `document-format-error` job-state reason, so this message/log line is the actual detail.
     */
    private fun checkResult(
        code: Int, format: String, quality: PrintQuality, colorMode: ColorMode, page: String? = null,
    ) {
        val result = HpcupsResult.fromCode(code)
        if (result is HpcupsResult.Success) return

        val context = buildString {
            append("profile=").append(profileId ?: "unknown")
            append(" format=").append(format)
            append(" quality=").append(quality)
            append(" colorMode=").append(colorMode)
            if (page != null) append(" page=").append(page)
        }
        val message = when (result) {
            is HpcupsResult.SetupFailure ->
                "hpcups setup failed (code ${result.code}: ${result.reason}) [$context]"
            is HpcupsResult.RenderFailure ->
                "hpcups render failed (exit code ${result.code}) [$context]"
            HpcupsResult.Success -> return // unreachable, satisfies exhaustiveness
        }
        Log.e(TAG, message)
        throw IOException(message)
    }
}
