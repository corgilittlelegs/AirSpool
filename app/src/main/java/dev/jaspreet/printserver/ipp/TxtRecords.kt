package dev.jaspreet.printserver.ipp

/** DNS-SD TXT records for the _ipp._tcp advertisement (IPP Everywhere + AirPrint keys). */
object TxtRecords {
    private const val MAX_TXT_ENTRY_BYTES = 255

    private fun MutableMap<String, String>.putBounded(key: String, value: String) {
        val prefixBytes = key.toByteArray(Charsets.UTF_8).size + 1 // key=
        val maxValBytes = MAX_TXT_ENTRY_BYTES - prefixBytes
        if (maxValBytes <= 0) return
        val encoded = value.toByteArray(Charsets.UTF_8)
        if (encoded.size <= maxValBytes) {
            put(key, value)
        } else {
            // Trim on a comma boundary when possible so lists like pdl/URF stay valid tokens.
            var trimmed = value
            while (trimmed.toByteArray(Charsets.UTF_8).size > maxValBytes) {
                val idx = trimmed.lastIndexOf(',')
                trimmed = if (idx > 0) trimmed.substring(0, idx) else trimmed.dropLast(1)
            }
            if (trimmed.isNotEmpty()) put(key, trimmed)
        }
    }

    fun forIpp(info: PrinterInfo): Map<String, String> = buildMap {
        putBounded("txtvers", "1")
        putBounded("qtotal", "1")
        putBounded("rp", "ipp/print")
        putBounded("ty", info.makeAndModel)
        putBounded("pdl", info.formats.joinToString(","))
        putBounded("color", if (info.color) "T" else "F")
        info.uuid?.let { putBounded("UUID", it) }
        if (info.urf.isNotEmpty()) putBounded("URF", info.urf.joinToString(","))
    }
}
