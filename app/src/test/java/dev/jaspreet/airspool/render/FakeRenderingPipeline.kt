package dev.jaspreet.airspool.render

import dev.jaspreet.airspool.jobs.ColorMode
import dev.jaspreet.airspool.jobs.PrintQuality
import java.io.File
import java.io.IOException

class FakeRenderingPipeline(
    private val result: ByteArray = "FAKE-PCL".toByteArray(),
    private val failWith: IOException? = null,
) : RenderingPipeline {
    val rendered = mutableListOf<File>()
    val formats = mutableListOf<String>()
    val qualities = mutableListOf<PrintQuality>()
    val colorModes = mutableListOf<ColorMode>()
    val mediaSizes = mutableListOf<String?>()

    override fun render(
        document: File,
        output: File,
        format: String,
        quality: PrintQuality,
        colorMode: ColorMode,
        media: String?,
    ) {
        rendered += document
        formats += format
        qualities += quality
        colorModes += colorMode
        mediaSizes += media
        failWith?.let { throw it }
        output.writeBytes(result)
    }
}
