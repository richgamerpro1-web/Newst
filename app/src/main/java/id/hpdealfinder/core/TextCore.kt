package id.hpdealfinder.core

import java.util.Locale

/**
 * Normalisasi teks untuk dedup. Versi Rust: `rust/newst-core/src/text.rs`.
 * Fungsi `kotlin*` adalah implementasi asli (cadangan dan acuan uji kesetaraan).
 */
object TextCore {

    private val STOP_WORDS = setOf(
        "yang", "dan", "atau", "untuk", "dari", "dengan", "di", "ke", "ini", "itu",
        "yuk", "guys", "gaes", "nih", "info", "aja", "banget", "ya", "yg", "the", "and"
    )

    /** Signature repost lintas akun (dipakai FreeAiRouter untuk menggabungkan postingan kembar). */
    fun dedupSignature(event: String, item: String, mall: String, rawText: String): String =
        NewstCore.viaRust(
            native = { NewstCore.nativeDedupSignature(event, item, mall, rawText) ?: error("null") },
            kotlin = { kotlinDedupSignature(event, item, mall, rawText) }
        )

    /** Token kata untuk kemiripan Jaccard di deduplicatePosts. */
    fun normalizeTokens(text: String): Set<String> =
        NewstCore.viaRust(
            native = {
                val joined = NewstCore.nativeNormalizeTokens(text) ?: error("null")
                if (joined.isEmpty()) emptySet() else joined.split('\n').toSet()
            },
            kotlin = { kotlinNormalizeTokens(text) }
        )

    internal fun kotlinDedupSignature(event: String, item: String, mall: String, rawText: String): String {
        val tokens = rawText.lowercase(Locale.ROOT)
            .replace(Regex("https?://\\S+"), " ")
            .replace(Regex("[@#][a-z0-9._]+"), " ")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { (it.length >= 2 || it.any(Char::isDigit)) && !STOP_WORDS.contains(it) }
            .distinct()
            .take(16)

        if (tokens.size >= 4) {
            val core = tokens.sorted().joinToString("_")
            return "sig_${core.hashCode().toUInt()}_${core.take(36)}"
        }

        val fallbackNorm = "${event}_${item}_${mall}_${rawText}".lowercase(Locale.ROOT)
            .replace(Regex("[@#][a-z0-9._]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(140)
        return "sig_${fallbackNorm.hashCode().toUInt()}"
    }

    internal fun kotlinNormalizeTokens(text: String): Set<String> {
        val cleaned = text.lowercase(Locale.ROOT)
            .replace(Regex("https?://\\S+"), " ")
            .replace(Regex("[@#][a-z0-9._]+"), " ")
            .replace(Regex("[^a-z0-9\\s]"), " ")
        return cleaned.split(Regex("\\s+"))
            .filter { it.length >= 2 || it.any(Char::isDigit) }
            .toSet()
    }
}
