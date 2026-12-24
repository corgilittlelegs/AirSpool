package dev.jaspreet.airspool.profile

import kotlin.math.abs

/**
 * Plain-Kotlin specification for a supported paper size, bridging PWG 5101.1 IPP keywords
 * (e.g. `"iso_a4_210x297mm"`) with the bundled PPD's `*PageSize` option name (e.g. `"A4"`)
 * and dimensions/margins in hundredths of a millimeter (IPP `media-col` units).
 *
 * Margins default to 296 hundredths of a mm (8.4 pt ≈ 2.96 mm), matching the bundled
 * `hp_deskjet_2300_series.ppd` `*ImageableArea` entries.
 */
data class MediaSizeSpec(
    val ippName: String,
    val ppdName: String,
    val widthHundredthsMm: Int,
    val heightHundredthsMm: Int,
    val leftMarginHundredthsMm: Int = DEFAULT_MARGIN_HMM,
    val rightMarginHundredthsMm: Int = DEFAULT_MARGIN_HMM,
    val topMarginHundredthsMm: Int = DEFAULT_MARGIN_HMM,
    val bottomMarginHundredthsMm: Int = DEFAULT_MARGIN_HMM,
) {
    companion object {
        const val DEFAULT_MARGIN_HMM = 296
    }
}

/** Registry of verified PWG media sizes backed by the bundled PPD `*PageSize` table. */
object MediaSizes {
    private const val DIMENSION_TOLERANCE_HMM = 100 // 1 mm rounding tolerance for client media-col

    val all: List<MediaSizeSpec> = listOf(
        MediaSizeSpec("iso_a4_210x297mm", "A4", 21000, 29700),
        MediaSizeSpec("na_letter_8.5x11in", "Letter", 21590, 27940),
        MediaSizeSpec("na_legal_8.5x14in", "Legal", 21590, 35560),
        MediaSizeSpec("iso_a5_148x210mm", "A5", 14800, 21000),
        MediaSizeSpec("iso_a6_105x148mm", "A6", 10500, 14800),
        MediaSizeSpec("iso_b5_176x250mm", "B5", 17600, 25000),
        MediaSizeSpec("jis_b5_182x257mm", "JB5", 18200, 25700),
        MediaSizeSpec("na_executive_7.25x10.5in", "Executive", 18415, 26670),
        MediaSizeSpec("na_invoice_5.5x8.5in", "Statement", 13970, 21590),
        MediaSizeSpec("na_index-3x5_3x5in", "Card3x5", 7620, 12700),
        MediaSizeSpec("na_index-4x6_4x6in", "Photo4x6", 10160, 15240),
        MediaSizeSpec("na_5x7_5x7in", "Photo5x7", 12700, 17780),
        MediaSizeSpec("na_index-5x8_5x8in", "Card5x8", 12700, 20320),
        MediaSizeSpec("na_govt-letter_8x10in", "Photo8x10", 20320, 25400),
        MediaSizeSpec("na_number-10_4.125x9.5in", "Env10", 10477, 24130),
        MediaSizeSpec("iso_dl_110x220mm", "EnvDL", 11000, 22000),
        MediaSizeSpec("iso_c5_162x229mm", "EnvC5", 16200, 22900),
        MediaSizeSpec("iso_c6_114x162mm", "EnvC6", 11400, 16200),
        MediaSizeSpec("na_monarch_3.875x7.5in", "EnvMonarch", 9842, 19050),
    )

    private val byName: Map<String, MediaSizeSpec> = all.associateBy { it.ippName }

    fun byIppName(name: String): MediaSizeSpec? = byName[name]

    fun matchByDimensions(
        widthHundredthsMm: Int,
        heightHundredthsMm: Int,
        allowedNames: Collection<String>,
    ): MediaSizeSpec? = allowedNames
        .asSequence()
        .mapNotNull(::byIppName)
        .filter {
            abs(it.widthHundredthsMm - widthHundredthsMm) <= DIMENSION_TOLERANCE_HMM &&
                abs(it.heightHundredthsMm - heightHundredthsMm) <= DIMENSION_TOLERANCE_HMM
        }
        .minByOrNull {
            abs(it.widthHundredthsMm - widthHundredthsMm) +
                abs(it.heightHundredthsMm - heightHundredthsMm)
        }
}
