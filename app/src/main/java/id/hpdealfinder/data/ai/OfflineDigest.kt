package id.hpdealfinder.data.ai

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.PlainText
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.PromoPeriod
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.scraper.PromoCatalog
import id.hpdealfinder.data.scraper.articleLabel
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
    private const val OFTEN = 3
    const val BADGE = "Mode Offline · disusun dari data di HP, bukan AI generatif"

    /** AI-nya tidak sedang bermasalah: jawabannya memang ada di HP, dan isinya tidak boleh dikirim ke AI cloud. */
    const val PHONE_BADGE = "Langsung dari data di HP · tidak dikirim ke AI"

    /** Pertanyaan cepat di chatbot. */
    const val LAST30_PROMPT = "Ringkas 30 hari terakhir: tren promo, gratisan, event, dan berita AI di APK ini."

    fun isFromPhone(modelLabel: String?): Boolean = modelLabel == BADGE || modelLabel == PHONE_BADGE

    private val LAST30_HINTS = listOf("30 hari", "last30", "last 30", "sebulan", "bulan terakhir", "30 days")
    private val SUMMARY_HINTS = listOf("ringkas", "rangkum", "rekap", "kesimpulan", "simpulkan", "summary", "tren")
    fun isLast30DaysRequest(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.ROOT)
        return LAST30_HINTS.any { it in lower }
    }

    fun isSummaryRequest(prompt: String): Boolean {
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

    /** Untuk kabar AI dan obrolan, kolom tempatnya berisi nama sumbernya. */
    private val NO_PLACE = setOf("", "Belum disebutkan", Places.UNKNOWN_MALL, Places.NATIONWIDE, "Threads", NewsFeed.LABEL, PromoCatalog.LABEL)

    /** Satu poin jawaban yang seluruhnya dari data kartu: judul, keuntungan, tempat, masa berlaku, tautan. */
    internal fun line(item: PromoItem, today: String, withStats: Boolean = true): String {
        val place = listOf(item.namaMall, item.kotaLokasi).filter { it !in NO_PLACE }.distinct().joinToString(", ")
        val isOffer = item.cachedSection != "AI" && item.cachedSection != "SOSIAL"
        val benefit = item.freeItem.takeIf { isOffer && it.isNotBlank() && it != "Belum disebutkan" && it !in BENEFIT_PLACEHOLDERS && it.take(30) !in item.namaEvent }
        // Tanpa keuntungan yang jelas ("Yuk, tulis ceritamu!"), sebagian isinya lebih berguna daripada judulnya saja.
        val about = benefit ?: item.ringkasan.takeIf { item.sourceChannel != PromoCatalog.CHANNEL }.orEmpty().replace(Regex("\\s+"), " ").replace(item.namaEvent.trimEnd('.', '…', ' '), " ").trim(' ', '.', '!', '?', ',', '-')
            .takeIf { it.length >= 20 }?.let { PlainText.excerpt(it, 140) }
        val until = when {
            PromoPeriod.hasEnded(item, today) -> " · SUDAH LEWAT"
            isOffer -> MallHuntConstants.parseIsoDateToWibStartMillis(item.tanggalBerakhir)?.let { " · sampai ${MallHuntConstants.formatDayWib(it)}" }.orEmpty()
            else -> ""
        }
        val link = item.sourceLinks.firstOrNull { it.url.startsWith("https://") }?.url?.let { "\n${it.substringBefore('?')}" } ?: " · ${item.authorHandle}"
        return "• ${PlainText.excerpt(item.namaEvent, 80)}${about?.let { " — $it" }.orEmpty()}" +
            (if (place.isNotBlank()) " ($place)" else "") + until +
            (if (withStats) " · ${postedAt(item, today)}" + stats(item) else "") + link
    }

    private fun postedAt(item: PromoItem, today: String): String = if (MallHuntConstants.currentWibDateIso(item.eventTimestampMillis) == today) {
        "hari ini ${MallHuntConstants.formatClockWib(item.eventTimestampMillis).take(5)}"
    } else {
        "diposting ${dateWib(item.eventTimestampMillis)}"
    }

    /** Tautan Google Berita tidak memuat nama medianya, jadi ditulis di sini. */
    private fun stats(item: PromoItem): String = when {
        item.sourceChannel == NewsFeed.CHANNEL -> " · ${item.authorHandle}"
        articleLabel(item.sourceChannel) == null -> " · ♥ ${item.likeCount}"
        else -> ""
    }

    /** Keterangan lengkap satu postingan, untuk "nomor 2 syaratnya apa?". */
    private fun details(item: PromoItem, today: String): String = buildString {
        append(line(item, today))
        // Artikel katalog menulis waktu dan tempatnya dalam kalimat utuh.
        if (item.sourceChannel == PromoCatalog.CHANNEL && item.ringkasan != item.freeItem) append("\n\n").append(item.ringkasan)
        val steps = item.syaratKlaim.filterNot { it.startsWith("Buka ") }
        append("\n\n").append(
            when {
                steps.isNotEmpty() -> "Syarat:\n" + steps.joinToString("\n") { "- $it" }
                item.sourceChannel == NewsFeed.CHANNEL -> "Di HP hanya ada judulnya. Buka tautannya untuk membaca beritanya."
                else -> "Syaratnya tidak disebut di postingannya. Buka tautannya untuk memastikan."
            }
        )
    }

    /**
     * Jawaban untuk hal yang isinya tidak dikirim ke AI cloud padahal ada di HP: "nomor 2 syaratnya apa?" tentang artikel
     * atau postingan dari akun pengguna, dan "berita chatgpt terbaru". null bila pertanyaannya bukan tentang itu.
     */
    fun answerAboutWithheld(prompt: String, history: List<ApkChatMessage>, feed: List<PromoItem>, saved: List<PromoItem>, nowMillis: Long): String? {
        val today = MallHuntConstants.currentWibDateIso(nowMillis)
        val material = ChatContext.select(prompt, history, feed, saved, nowMillis, maxItems = 1, shareOutside = false)
        if (material.kind != ChatContext.Kind.DETAIL) return newsAnswer(prompt, history, feed, saved, nowMillis, today)
        return material.items.firstOrNull()?.takeIf { !ChatContext.isFullyShareable(it) }?.let { details(it, today) }
    }

    private fun newsAnswer(prompt: String, history: List<ApkChatMessage>, feed: List<PromoItem>, saved: List<PromoItem>, nowMillis: Long, today: String): String? {
        val news = ChatContext.selectNews(prompt, history, feed, saved, nowMillis, maxItems = 6) ?: return null
        return buildString {
            append("📰 ").append(news.items.size).append(" berita terbaru")
            if (news.topic.isNotBlank()) append(" soal \"").append(news.topic).append('"')
            appendLine(":")
            news.items.forEach { appendLine().appendLine(line(it, today)) }
        }.trim()
    }

    /** Jawaban AI yang tersimpan, ditutup berita yang ada sekarang. */
    fun withPhoneNews(answer: String, prompt: String, feed: List<PromoItem>, nowMillis: Long): String =
        AiHeadlines.appendTo(answer, ChatContext.select(prompt, emptyList(), feed, emptyList(), nowMillis, maxItems = 1), MallHuntConstants.currentWibDateIso(nowMillis))

    /** Statistik + sorotan 30 hari terakhir. Deterministik, tanpa jaringan. [countsOnly]: hitungannya saja, sebagai pegangan AI. */
    fun last30Days(feed: List<PromoItem>, saved: List<PromoItem>, nowMillis: Long, countsOnly: Boolean = false): String {
        val all = (feed + saved).distinctBy { it.id }
        val window = withinWindow(all, nowMillis)
        if (window.isEmpty()) {
            return "Belum ada postingan dalam $WINDOW_DAYS hari terakhir di HP ini. Tekan Sync saat internet tersedia."
        }
        val bySection = window.groupingBy { it.kategori.label }.eachCount().entries.sortedByDescending { it.value }
        val today = MallHuntConstants.currentWibDateIso(nowMillis)
        val active = window.filterNot { PromoPeriod.hasEnded(it, today) }
        val soon = active.count { item -> PromoDateParser.daysUntil(item.tanggalBerakhir, nowMillis)?.let { it in 0..3 } == true }
        // "Tersering" baru berarti bila memang berkali-kali. Katalog dan situs berita bukan akun yang aktif.
        fun mostOften(names: List<String>) = names.groupingBy { it }.eachCount().entries.filter { it.value >= OFTEN }.sortedByDescending { it.value }.take(3)
        val places = mostOften(window.filter { it.cachedSection != "SOSIAL" && it.cachedSection != "AI" }.map { it.namaMall }.filter { it !in NO_PLACE })
        val authors = mostOften(window.filterNot { it.sourceChannel == PromoCatalog.CHANNEL || it.sourceChannel == NewsFeed.CHANNEL }.map { it.authorHandle })
        // Curhat yang viral tetap curhat. Satu akun cukup sekali, kecuali katalog: isinya promo banyak toko.
        val top = active.filter { it.cachedSection != "SOSIAL" }
            .sortedWith(compareByDescending<PromoItem> { it.likeCount + it.replyCount * 2 + it.repostCount * 3 }.thenByDescending { it.eventTimestampMillis })
            .distinctBy { if (it.sourceChannel == PromoCatalog.CHANNEL) it.id else it.authorHandle }.take(5)
        val enriched = window.count { isCloudEnriched(it) }
        val savedInWindow = window.count { it.isSaved }
        return buildString {
            appendLine("📰 Ringkasan $WINDOW_DAYS hari terakhir (${dateWib(nowMillis - WINDOW_DAYS * 86_400_000L)}–${dateWib(nowMillis)})")
            appendLine("Total ${window.size} postingan · ${active.size} masih berlaku · $savedInWindow tersimpan.")
            appendLine("Per kategori: " + bySection.joinToString(", ") { "${it.key} ${it.value}" } + ".")
            if (places.isNotEmpty()) appendLine("Lokasi tersering: " + places.joinToString(", ") { "${it.key} (${it.value})" } + ".")
            if (authors.isNotEmpty()) appendLine("Akun paling aktif: " + authors.joinToString(", ") { "${it.key} (${it.value})" } + ".")
            if (soon > 0) appendLine("⏰ $soon segera berakhir (≤ 3 hari).")
            if (countsOnly) return@buildString
            appendLine()
            if (top.isNotEmpty()) {
                appendLine("Paling ramai dan masih berlaku:")
                top.forEach { appendLine().appendLine(line(it, today)) }
                appendLine()
            }
            AiHeadlines.forSummary(all, nowMillis).takeIf { it.isNotEmpty() }?.let { appendLine(AiHeadlines.write(it, today)).appendLine() }
            append("$enriched dari ${window.size} sudah dirapikan AI cloud gratis; sisanya hasil AI Offline v1.0.")
        }.trim()
    }

    /** "Besok ada apa aja?" minta yang berlaku besok, bukan yang terbaru. */
    private fun ChatContext.Material.asksForOtherDay(today: String): Boolean = window != null && (window.startIso != today || window.endIso != today)

    /** Bila data di HP belum diperbarui hari ini, bilang terus terang, supaya yang lama tidak dikira yang terbaru. */
    private fun newestIntro(material: ChatContext.Material, all: List<PromoItem>, today: String): String {
        val newest = all.maxOf { it.eventTimestampMillis }
        val intro = "📰 Yang terbaru" + (material.window?.let { " untuk ${it.words} (${it.dates})" } ?: " di HP") + ":"
        return if (MallHuntConstants.currentWibDateIso(newest) >= today) intro else "$intro\nPostingan terakhir di HP dari ${dateWib(newest)}. Tekan Sync supaya dapat yang hari ini."
    }

    /** Jawaban tanpa AI generatif: ringkasan sebulan bila itu yang diminta, selain itu yang cocok dan terbaru di HP. */
    fun answer(prompt: String, feed: List<PromoItem>, saved: List<PromoItem>, nowMillis: Long, history: List<ApkChatMessage> = emptyList()): String {
        if (isLast30DaysRequest(prompt)) return last30Days(feed, saved, nowMillis)
        val material = ChatContext.select(prompt, history, feed, saved, nowMillis, maxItems = 5, shareOutside = false)
        val today = MallHuntConstants.currentWibDateIso(nowMillis)
        if (material.kind != ChatContext.Kind.DETAIL) newsAnswer(prompt, history, feed, saved, nowMillis, today)?.let { return it }
        return when {
            material.kind == ChatContext.Kind.DETAIL -> details(material.items.first(), today)
            // Tidak ada yang berlaku, atau datanya memang belum ada: hitungannya yang menjelaskan.
            material.kind == ChatContext.Kind.OVERVIEW && material.items.isEmpty() -> last30Days(feed, saved, nowMillis)
            material.items.isEmpty() -> "Tidak ada postingan di HP yang cocok dengan \"${prompt.take(60)}\". " +
                "Coba kata kunci lain, atau tanyakan lagi saat AI cloud gratis pulih."
            else -> buildString {
                appendLine(
                    when {
                        material.kind == ChatContext.Kind.ENDING_SOON -> "⏰ ${material.items.size} promo di HP yang berakhir ${ChatContext.endingIn(material)}:"
                        material.isPartial || material.isOffTime -> "🔎 ${ChatContext.nearestOnly(material)}"
                        material.kind == ChatContext.Kind.OVERVIEW && !material.asksForOtherDay(today) -> newestIntro(material, feed + saved, today)
                        else -> "🔎 ${material.items.size} postingan di HP yang cocok" + material.window?.let { " untuk ${it.words} (${it.dates})" }.orEmpty() + ":"
                    }
                )
                material.items.forEach { appendLine().appendLine(line(it, today)) }
                if (material.phoneNews.isNotEmpty()) appendLine().append(AiHeadlines.write(material.phoneNews, today))
            }.trim()
        }
    }
}
