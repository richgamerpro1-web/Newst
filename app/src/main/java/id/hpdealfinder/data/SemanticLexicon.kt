package id.hpdealfinder.data

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class KategoriPromo(val label: String, val code: String) {
    FREEBIES("Freebies", "FREEBIES"),
    PROMO("Promo", "PROMO"),
    EVENT("Event", "EVENT"),
    GIVEAWAY("Giveaway", "GIVEAWAY"),
    AI("AI Terkini", "AI"),
    SOSIAL("Media Sosial", "SOSIAL"),

    /** Artikel berita dari RSS media. Tidak pernah dihasilkan AI dan bukan penawaran. */
    BERITA("Berita", "BERITA");

    companion object {
        fun fromCode(code: String?): KategoriPromo =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.label.equals(code, ignoreCase = true) }
                ?: SOSIAL
    }
}

enum class EffortLevel(val label: String, val shortLabel: String, val code: String) {
    GRATIS_MURNI("Gratis Murni (Rp 0)", "Gratis Murni", "GRATIS_MURNI"),
    MODAL_REVIEW("Modal Review / Follow", "Modal Review", "MODAL_REVIEW"),
    SYARAT_BELANJA("Syarat Belanja / B1G1", "Syarat Belanja", "SYARAT_BELANJA");

    companion object {
        fun fromCode(code: String?): EffortLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MODAL_REVIEW
    }
}

enum class StockStatus(val label: String, val code: String) {
    TERSEDIA("TERSEDIA", "TERSEDIA"),
    HABIS("STOK HABIS", "HABIS"),
    BELUM_TERVERIFIKASI("BELUM TERVERIFIKASI", "BELUM_TERVERIFIKASI");

    companion object {
        fun fromCode(code: String?): StockStatus {
            val norm = code?.trim()?.uppercase(Locale.ROOT).orEmpty()
            return when {
                norm == "TERSEDIA" -> TERSEDIA
                norm == "HABIS" || norm == "STOK HABIS" || norm == "STOK_HABIS" -> HABIS
                else -> BELUM_TERVERIFIKASI
            }
        }
    }
}

enum class PromoValidityStatus(val label: String, val code: String) {
    AKTIF("Promo Aktif", "AKTIF"),
    KEDALUWARSA("Kedaluwarsa", "KEDALUWARSA"),
    PERLU_VERIFIKASI("Perlu Verifikasi", "PERLU_VERIFIKASI");

    companion object {
        fun fromCode(code: String?): PromoValidityStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PERLU_VERIFIKASI
    }
}

enum class SortMode(val label: String, val shortLabel: String) {
    /** Peringkat feed pintar: wilayah, minat, kebaruan, sumber, dan masa berlaku. */
    RECOMMENDED("Untukmu (paling relevan)", "Untukmu"),
    NEWEST("No.1 Paling Baru", "No.1 Terbaru"),
    MOST_ENGAGED("No.1 Like & Komen Terbanyak", "Like & Komen"),
    POPULAR_AND_NEWEST("Campuran (Baru + Populer)", "Campuran");

    companion object {
        fun fromName(raw: String?): SortMode {
            if (raw.isNullOrBlank()) return NEWEST
            if (raw.equals("MOST_LIKED", ignoreCase = true)) return MOST_ENGAGED
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NEWEST
        }
    }
}

@Serializable
data class SourceLink(
    val title: String,
    val url: String
)

object MallHuntConstants {
    const val MILLIS_PER_SECOND = 1_000L
    const val MILLIS_PER_MINUTE = 60_000L
    const val MILLIS_PER_HOUR = 3_600_000L
    const val MILLIS_PER_DAY = 86_400_000L
    const val FEED_MAX_AGE_MILLIS = 7L * MILLIS_PER_DAY
    const val SAVED_TTL_MILLIS = 14L * MILLIS_PER_DAY

    val WIB_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    val CITY_FILTERS = listOf(
        "Semua Kota",
        "Jakarta",
        "Tangerang & BSD",
        "Bekasi",
        "Depok",
        "Bogor",
        "Bandung",
        "Surabaya",
        "Medan",
        "Semarang",
        "Yogyakarta",
        "Bali",
        "Makassar"
    )

    val FREE_SLANG_SYNONYMS = listOf(
        "free", "freebie", "freebies", "gratis", "gratisan", "hibah", "dihibahkan",
        "bagi-bagi", "bagi bagi", "cuma-cuma", "cuma cuma", "tanpa bayar", "rp 0", "rp0",
        "0 rupiah", "sampel gratis", "sample gratis", "free sample", "tester", "voucher gratis",
        "tiket gratis", "kelebihan tiket", "no min spend", "tanpa minimum belanja",
        "b1g1", "buy 1 get 1", "beli 1 gratis 1", "tebus murah", "giveaway", "traktir"
    )

    private val AI_WORD_REGEX = Regex("\\b(ai|a\\.i\\.|llm|agi|gpt|gpt-4|gpt-5|gpt4|gpt5|sora|veo)\\b")

    val AI_BRAND_AND_TECH_TERMS = listOf(
        "artificial intelligence", "kecerdasan buatan", "gemini", "chatgpt", "openai",
        "claude", "anthropic", "deepseek", "grok", "perplexity", "midjourney",
        "copilot", "generative ai", "machine learning", "agent ai", "ai agent",
        "agen ai", "qwen", "mistral", "llama", "huggingface", "notebooklm",
        "cursor ai", "ai studio", "model ai", "fitur ai", "tools ai", "bot ai",
        "chatbot", "prompt", "stable diffusion", "runway", "elevenlabs"
    )

    /** Frasa "berlaku selama stok ada" yang JANGAN dianggap stok habis. */
    private val STILL_AVAILABLE_PHRASES = listOf(
        "sampai stok habis", "hingga stok habis", "sampai persediaan habis", "hingga persediaan habis",
        "sampai habis", "hingga habis", "selama stok", "selama persediaan", "sebelum habis",
        "sebelum kehabisan", "jangan sampai kehabisan", "takut kehabisan", "while stock", "while supplies"
    )

    private val SOLD_OUT_REGEX = Regex(
        "(?<![a-z])(sold ?out|stok(nya)? (sudah |udah |telah )?habis|(sudah|udah|telah) habis|habis terjual|" +
            "(promo|voucher|kuota|slot|tiket|kupon) (sudah |udah )?habis|ludes|sudah tutup|" +
            "(sudah|udah|telah) berakhir|expired|kehabisan)(?![a-z])"
    )

    /**
     * Deteksi postingan yang menyatakan promo sudah habis / berakhir, tanpa salah menangkap
     * kalimat seperti "berlaku sampai stok habis" atau "promo berakhir 31 Des".
     */
    fun looksSoldOutOrEnded(text: String): Boolean = id.hpdealfinder.core.NewstCore.viaRust(
        native = { id.hpdealfinder.core.NewstCore.nativeLooksSoldOut(text) },
        kotlin = { kotlinLooksSoldOutOrEnded(text) }
    )

    /** Implementasi Kotlin (cadangan & acuan uji kesetaraan untuk versi Rust). */
    internal fun kotlinLooksSoldOutOrEnded(text: String): Boolean {
        var lower = text.lowercase(Locale.ROOT)
        STILL_AVAILABLE_PHRASES.forEach { phrase -> lower = lower.replace(phrase, " ") }
        return SOLD_OUT_REGEX.containsMatchIn(lower)
    }

    fun isAiTopicText(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return AI_WORD_REGEX.containsMatchIn(lower) ||
            AI_BRAND_AND_TECH_TERMS.any { lower.contains(it) }
    }

    private val semanticGroups = listOf(
        FREE_SLANG_SYNONYMS,
        listOf(
            "review", "gmap", "gmaps", "google maps", "ulasan", "follow", "repost", "ig story"
        ),
        listOf(
            "promo", "promosi", "diskon", "discount", "potongan", "cashback",
            "b1g1", "buy 1 get 1", "beli 1 gratis 1", "voucher", "kupon", "tebus murah", "flash sale"
        ),
        listOf(
            "event", "bazaar", "bazar", "pameran", "pop-up", "pop up", "popup",
            "grand opening", "soft opening", "opening", "festival", "meet and greet", "mall"
        ),
        listOf(
            "giveaway", "undian", "raffle", "lucky draw", "lucky dip", "spin wheel", "hadiah"
        ),
        listOf("ai", "gemini", "chatgpt", "openai", "claude", "deepseek", "grok", "llm", "chatbot")
    )

    fun expandLocalQuery(rawQuery: String): List<String> {
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()
        val expanded = linkedSetOf(q)
        semanticGroups.forEach { group ->
            if (group.any { term -> q.contains(term) || term.contains(q) }) {
                expanded.addAll(group)
            }
        }
        return expanded.toList()
    }

    /** WIB selalu UTC+7 tanpa jam musim panas, jadi jam cukup dihitung, tidak perlu SimpleDateFormat. */
    private const val WIB_OFFSET_MILLIS = 7L * MILLIS_PER_HOUR

    /**
     * Membuat SimpleDateFormat itu mahal dan dulu terjadi berkali-kali per kartu di UI thread saat feed digulir.
     * Satu per thread karena SimpleDateFormat tidak aman dipakai bersama.
     */
    private class CachedFormat(private val pattern: String, private val locale: Locale) : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat(pattern, locale).apply {
            timeZone = WIB_TIME_ZONE
            isLenient = false
        }
    }

    private val dayMonthFormat = CachedFormat("dd MMM", Locale("id", "ID"))
    private val isoDateFormat = CachedFormat("yyyy-MM-dd", Locale.US)

    private fun dayMonthWib(timestampMillis: Long): String = dayMonthFormat.get()!!.format(Date(timestampMillis))

    /** "HH:mm" atau "HH:mm:ss" dalam WIB. */
    private fun clockWib(timestampMillis: Long, withSeconds: Boolean): String {
        val secondOfDay = ((timestampMillis + WIB_OFFSET_MILLIS).mod(MILLIS_PER_DAY) / MILLIS_PER_SECOND).toInt()
        return buildString(8) {
            appendTwoDigits(secondOfDay / 3_600)
            append(':')
            appendTwoDigits(secondOfDay / 60 % 60)
            if (withSeconds) {
                append(':')
                appendTwoDigits(secondOfDay % 60)
            }
        }
    }

    private fun StringBuilder.appendTwoDigits(value: Int) {
        append('0' + value / 10)
        append('0' + value % 10)
    }

    fun formatClockWib(timestampMillis: Long): String = clockWib(timestampMillis, withSeconds = true)

    fun formatExactAppearanceWib(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val dateClock = "${dayMonthWib(timestampMillis)} · ${clockWib(timestampMillis, withSeconds = true)}"
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val rel = when {
            diff < MILLIS_PER_MINUTE -> "${(diff / MILLIS_PER_SECOND).coerceAtLeast(1L)} dtk lalu"
            diff < MILLIS_PER_HOUR -> "${(diff / MILLIS_PER_MINUTE).coerceAtLeast(1L)} mnt lalu"
            diff < MILLIS_PER_DAY -> "${(diff / MILLIS_PER_HOUR).coerceAtLeast(1L)} jam lalu"
            else -> "${(diff / MILLIS_PER_DAY).coerceAtLeast(1L)} hr lalu"
        }
        return "Muncul $dateClock WIB ($rel)"
    }

    fun formatRelativeTimeWib(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val clock = clockWib(timestampMillis, withSeconds = diff < MILLIS_PER_MINUTE)
        return when {
            diff < MILLIS_PER_MINUTE -> {
                val secs = (diff / MILLIS_PER_SECOND).coerceAtLeast(1L)
                if (secs <= 5L) "Baru saja · $clock WIB" else "$secs detik lalu · $clock WIB"
            }
            diff < MILLIS_PER_HOUR -> {
                val mins = (diff / MILLIS_PER_MINUTE).coerceAtLeast(1L)
                "$mins menit lalu · $clock WIB"
            }
            diff < MILLIS_PER_DAY -> {
                val hrs = (diff / MILLIS_PER_HOUR).coerceAtLeast(1L)
                "$hrs jam lalu · $clock WIB"
            }
            else -> {
                val days = (diff / MILLIS_PER_DAY).coerceAtLeast(1L)
                "$days hari lalu · ${dayMonthWib(timestampMillis)} $clock"
            }
        }
    }

    fun currentWibDateIso(nowMillis: Long = System.currentTimeMillis()): String =
        isoDateFormat.get()!!.format(Date(nowMillis))

    fun wibDateIsoOffsetDays(daysOffset: Int, nowMillis: Long = System.currentTimeMillis()): String {
        return currentWibDateIso(nowMillis + daysOffset * MILLIS_PER_DAY)
    }

    fun parseIsoDateToWibStartMillis(isoDate: String?): Long? {
        if (isoDate.isNullOrBlank()) return null
        return try {
            val clean = isoDate.trim().take(10)
            isoDateFormat.get()!!.parse(clean)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun remainingFeedDays(eventTimestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val expiresAt = eventTimestampMillis + FEED_MAX_AGE_MILLIS
        val diff = (expiresAt - nowMillis).coerceAtLeast(0L)
        return ((diff + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt().coerceIn(0, 7)
    }

    fun remainingSavedDays(expiresAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): Int {
        if (expiresAtMillis == null) return 14
        val diff = (expiresAtMillis - nowMillis).coerceAtLeast(0L)
        return ((diff + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt().coerceIn(0, 14)
    }
}
