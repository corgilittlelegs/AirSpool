package dev.jaspreet.airspool.render

import java.io.File
import java.io.IOException

/** Renders PDF pages to raw PPM (P6) files via Ghostscript. */
class GhostscriptRenderer(private val dpi: Int = 300, private val maxPages: Int? = null) {

    /**
     * Renders a single 1-based [pageNumber] to [outPpm] so callers can stream, encode, and
     * delete one uncompressed page at a time instead of holding every page on disk at once.
     */
    fun renderPageToPpm(pdf: File, pageNumber: Int, outPpm: File) {
        val code = GhostscriptNative.run(
            arrayOf(
                "gs", "-dSAFER", "-dBATCH", "-dNOPAUSE",
                "-dFirstPage=$pageNumber",
                "-dLastPage=$pageNumber",
                "-sDEVICE=ppmraw", "-r$dpi",
                "-o", outPpm.absolutePath,
                pdf.absolutePath,
            ),
        )
        if (code != 0) throw IOException("Ghostscript failed on page $pageNumber with code $code")
        if (!outPpm.exists() || outPpm.length() <= 0L) {
            throw IOException("Ghostscript produced no output for page $pageNumber")
        }
    }

    fun renderToPpm(pdf: File, outPpm: File) {
        // No -dQUIET: gs's own diagnostics (missing device, malformed PDF, etc.)
        // are what explain a gs_error_Fatal, and now route to logcat via
        // gsapi_set_stdio in gsjni.c instead of the invisible real stdout/stderr.
        val args = buildList {
            addAll(listOf("gs", "-dSAFER", "-dBATCH", "-dNOPAUSE"))
            if (maxPages != null) {
                // Render one page beyond the explicit limit so callers can reject instead
                // of silently truncating the document.
                add("-dLastPage=${maxPages + 1}")
            }
            addAll(listOf("-sDEVICE=ppmraw", "-r$dpi", "-o", outPpm.absolutePath, pdf.absolutePath))
        }.toTypedArray()
        val code = GhostscriptNative.run(args)
        if (code != 0) throw IOException("Ghostscript failed with code $code")
        // gs expands a "%03d"-style pattern itself into one file per page, so
        // outPpm never exists as a literal path in that case — check the
        // directory instead. Single-file (non-pattern) callers keep the
        // original exact-file check.
        val producedSomething = if (outPpm.name.contains('%')) {
            outPpm.parentFile?.listFiles { f -> f.name.endsWith(".ppm") && f.length() > 0L }?.isNotEmpty() == true
        } else {
            outPpm.exists() && outPpm.length() > 0L
        }
        if (!producedSomething) throw IOException("Ghostscript produced no output")
    }
}
