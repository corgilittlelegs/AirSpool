package dev.jaspreet.airspool.render

import dev.jaspreet.airspool.jobs.ColorMode
import dev.jaspreet.airspool.jobs.PrintQuality
import java.io.File

/** Snapshot of an in-flight render's page progress. */
data class RenderProgress(
    val completedPages: Int,
    val totalPages: Int,
    val message: String,
)

/** Optional capability implemented by renderers that report live page progress. */
interface RenderProgressProvider {
    fun currentProgress(): RenderProgress?
}

/** Converts one spooled document (PDF or JPEG) into printer-ready bytes (PCL3-GUI for hpcups models). */
interface RenderingPipeline {
    /** Renders [document] ([format] is an IPP document-format MIME type) and writes printer bytes to [output]. Throws IOException on failure. */
    fun render(
        document: File,
        output: File,
        format: String = "application/pdf",
        quality: PrintQuality = PrintQuality.NORMAL,
        colorMode: ColorMode = ColorMode.COLOR,
        media: String? = null,
    )
}
