package id.hpdealfinder.data.ai

import id.hpdealfinder.data.local.PromoItem
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Jawaban OFFLINE DEGRADED MODE: disusun dari data yang sudah ada di HP (feed, item tersimpan, hasil AI
 * yang sudah di-cache di tiap kartu) dengan aturan biasa — BUKAN AI generatif, dan selalu ditandai begitu.
 * Juga dipakai sebagai "statistik lokal" untuk fitur Ringkasan 30 Hari (gaya skill last30days).
 */
object OfflineDigest {
    const val WINDOW_DAYS = 30
    const val BADGE = "Mode Offline · disusun dari data di HP, bukan AI generatif"

    /** Pertanyaan cepat di chatbot. */
    const val LAST30_PROMPT = "Ringkas 30 hari terakhir: tren promo, gratisan, event, dan berita AI di APK ini."

    private val LAST30_HINTS = listOf("30 hari", "last30", "last 30", "sebulan", "bulan terakhir", "30 days")
    private val SUMMARY_HINTS = listOf("ringkas", "rangkum", "rekap", "kesimpulan", "simpulkan", "summary", "tren")
    private val STOPWORDS = setOf(
        "yang", "di", "ke", "dan", "atau", "ada", "apa", "apakah", "ini", "itu", "untuk", "dengan", "dari",
        "saya", "aku", "gue", "dong", "nih", "ya", "tolong", "cari", "carikan", "info", "hari", "mana", "berapa",
        "the", "a", "of", "in", "is"
    )

    fun isLast30DaysRequest(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.ROOT)
        return LAST30_HINTS.any { it in lower }
    }

    private fun isSummaryRequest(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.ROOT)
        return isLast30DaysRequest(prompt) || SUMMARY_HINTS.any { it in lower }
    }

    fun withinWindow(items: List<PromoItem>, nowMillis: Long, days: Int = WINDOW_DAYS): List<PromoItem> {
        val from = nowMillis - days * 24L * 60 * 60 * 1000
        return items.filter { it.eventTimestampMillis in from..nowMillis + 60_000L }
    }

    private fun isCloudEnriched(item: PromoItem): Boolean =
        item.aiSourceLabel.startsWith("Dijawab oleh") && !item.aiSourceLabel.contains("Offline", ignoreCase = true)

    private fun dateWib(millis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"), Locale.ROOT)
        cal.timeInMillis = millis
        return String.format(Locale.ROOT, "%02d/%02d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
    }

    private fun line(item: PromoItem): String {
        val place = listOf(item.namaMall, item.kotaLokasi).filter { it.isNotBlank() && it != "Belum disebutkan" }
            .joinToString(", ")
        val benefit = item.freeItem.takeIf { it.isNotBlank() && it != "Belum disebutkan" }?.let { " — $it" }.orEmpty()
        return "• ${item.namaEvent.take(80)}$benefit" +
            (if (place.isNotBlank()) " ($place)" else "") +
            " · ${item.authorHandle} · ${dateWib(item.eventTimestampMillis)} · ♥ ${item.likeCount}"
    }

    /** Statistik + sorotan 30 hari terakhir. Deterministik, tanpa jaringan. */
    fun last30Days(feed: List<PromoItem>, saved: List<PromoItem>, nowMillis: Long): String {
        val all = (feed + saved).distinctBy { it.id }
        val window = withinWindow(all, nowMillis)
        if (window.isEmpty()) {
            return "Belum ada postingan dalam $WINDOW_DAYS hari terakhir di HP ini. Tekan Sync saat internet tersedia."
        }
        val bySection = window.groupingBy { it.kategori.label }.eachCount().entries.sortedByDescending { it.value }
        val active = window.filter { (it.expiresAtMillis ?: Long.MAX_VALUE) > nowMillis }
        val soon = active.filter { it.expiresAtMillis != null && it.expiresAtMillis - nowMillis <= 3L * 24 * 60 * 60 * 1000 }
        val places = window.map { it.namaMall }.filter { it.isNotBlank() && it != "Belum disebutkan" }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3)
        val authors = window.groupingBy { it.authorHandle }.eachCount().entries.sortedByDescending { it.value }.take(3)
        val top = window.sortedWith(compareByDescending<PromoItem> { it.likeCount + it.replyCount * 2 + it.repostCount * 3 }
            .thenByDescending { it.eventTimestampMillis }).take(5)
        val enriched = window.count { isCloudEnriched(it) }
        val savedInWindow = window.count { it.isSaved }
        return buildString {
            appendLine("📰 Ringkasan $WINDOW_DAYS hari terakhir (${dateWib(nowMillis - WINDOW_DAYS * 86_400_000L)}–${dateWib(nowMillis)})")
            appendLine("Total ${window.size} postingan · ${active.size} masih berlaku · $savedInWindow tersimpan.")
            appendLine("Per kategori: " + bySection.joinToString(", ") { "${it.key} ${it.value}" } + ".")
            if (places.isNotEmpty()) appendLine("Lokasi tersering: " + places.joinToString(", ") { "${it.key} (${it.value})" } + ".")
            if (authors.isNotEmpty()) appendLine("Akun paling aktif: " + authors.joinToString(", ") { "${it.key} (${it.value})" } + ".")
            if (soon.isNotEmpty()) appendLine("⏰ ${soon.size} segera berakhir (≤ 3 hari).")
            appendLine()
            appendLine("Paling ramai:")
            top.forEach { appendLine(line(it)) }
            appendLine()
            append("$enriched dari ${window.size} sudah dirapikan AI cloud gratis; sisanya hasil AI Offline v1.0.")
        }.trim()
    }

    /** Jawaban tanpa AI generatif: ringkasan (bila diminta) atau pencarian kata kunci di data HP. */
    fun answer(prompt: String, feed: List<PromoItem>, saved: List<PromoItem>, nowMillis: Long): String {
        if (isSummaryRequest(prompt)) return last30Days(feed, saved, nowMillis)
        val terms = prompt.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 && it !in STOPWORDS }
            .distinct()
        val all = (feed + saved).distinctBy { it.id }
        if (terms.isEmpty()) return last30Days(feed, saved, nowMillis)
        val scored = all.map { item ->
            val hay = listOf(item.namaEvent, item.freeItem, item.ringkasan, item.namaMall, item.kotaLokasi,
                item.kategori.label, item.authorHandle, item.tags.joinToString(" "))
                .joinToString(" ").lowercase(Locale.ROOT)
            item to terms.count { it in hay }
        }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<PromoItem, Int>> { it.second }.thenByDescending { it.first.eventTimestampMillis })
            .take(5)
        if (scored.isEmpty()) {
            return "Tidak ada postingan di HP yang cocok dengan \"${prompt.take(60)}\". " +
                "Coba kata kunci lain, atau tanyakan lagi saat AI cloud gratis pulih."
        }
        return buildString {
            appendLine("🔎 ${scored.size} postingan di HP yang cocok:")
            scored.forEach { appendLine(line(it.first)) }
        }.trim()
    }
}
