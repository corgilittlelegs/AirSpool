package dev.jaspreet.printserver.render

import android.content.Context
import java.io.File

object PpdAsset {
    private const val ASSET = "ppd/hp_deskjet_2300_series.ppd"
    private const val TARGET_NAME = "hp_deskjet_2300_series.ppd"
    private const val HASH_FILE_NAME = "hp_deskjet_2300_series.ppd.sha256"

    /** Extracts the bundled PPD atomically to filesDir and refreshes it if the
     *  bundled asset bytes changed (e.g. across app upgrades) or a prior write was truncated. */
    fun extract(context: Context): File {
        val target = File(context.filesDir, TARGET_NAME)
        val hashFile = File(context.filesDir, HASH_FILE_NAME)
        val bytes = context.assets.open(ASSET).use { it.readBytes() }
        val expectedHash = sha256Hex(bytes)
        val storedHash = runCatching { if (hashFile.exists()) hashFile.readText().trim() else null }.getOrNull()
        if (target.exists() && target.length() == bytes.size.toLong() && storedHash == expectedHash) {
            return target
        }
        val tmp = File(context.filesDir, "$TARGET_NAME.tmp.${System.nanoTime()}")
        try {
            tmp.outputStream().use { out ->
                out.write(bytes)
                out.flush()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            hashFile.writeText(expectedHash)
        } finally {
            if (tmp.exists()) tmp.delete()
        }
        return target
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
