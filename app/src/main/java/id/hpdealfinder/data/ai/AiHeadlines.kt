package id.hpdealfinder.data.ai

import id.hpdealfinder.data.AiNewsJudge
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed

/**
 * Berita AI dari Google Berita untuk chatbot. Judulnya tidak boleh dikirim ke AI cloud, jadi HP sendiri yang memilih
 * dan menuliskannya: peluncuran produk dulu, bukan sekadar artikel terakhir yang memuat kata "AI".
 */
object AiHeadlines {
    private const val TITLE = "📰 Berita AI terbaru (langsung dari HP):"
    private const val IN_SUMMARY = 3
    private const val MAX_AGE_DAYS = 2

    fun isAnnouncement(item: PromoItem): Boolean = AiNewsJudge.isAnnouncement("${item.namaEvent}\n${item.ringkasan}")

    /** Yang terbit sejak [freshFromMillis] dulu, lalu yang paling penting, lalu yang paling baru. */
    fun importantFirst(items: List<PromoItem>, freshFromMillis: Long): List<PromoItem> = items.sortedWith(
        compareBy<PromoItem> { it.eventTimestampMillis < freshFromMillis }
            .thenBy { AiNewsJudge.headlineRank(it.namaEvent) }
            .thenByDescending { it.eventTimestampMillis }
    )

    /** Beberapa kejadian yang berbeda, bukan satu peluncuran dari tiga media. Kosong bila tidak ada yang baru. */
    fun forSummary(feed: List<PromoItem>, nowMillis: Long): List<PromoItem> {
        val recent = feed.filter { it.sourceChannel == NewsFeed.CHANNEL && it.cachedSection == "AI" && nowMillis - it.eventTimestampMillis <= MAX_AGE_DAYS * MallHuntConstants.MILLIS_PER_DAY }
        val picked = mutableListOf<PromoItem>()
        for (item in importantFirst(recent, freshFromMillis = nowMillis - MallHuntConstants.MILLIS_PER_DAY)) {
            if (picked.size == IN_SUMMARY) break
            if (picked.none { it.authorHandle == item.authorHandle || ChatContext.isSameDeal(it, item) }) picked += item
        }
        return picked
    }

    fun write(news: List<PromoItem>, todayWibIso: String): String =
        news.joinToString("\n\n", prefix = "$TITLE\n\n") { OfflineDigest.line(it, todayWibIso) }

    /** [answer] ditutup beritanya. Yang disimpan untuk dipakai ulang jawabannya saja, supaya beritanya selalu yang terbaru. */
    fun appendTo(answer: String, material: ChatContext.Material, todayWibIso: String): String =
        if (material.phoneNews.isEmpty()) answer else "$answer\n\n${write(material.phoneNews, todayWibIso)}"

    /** Jawaban lama tanpa bagian yang ditulis HP, supaya judul beritanya tidak ikut terkirim sebagai riwayat. */
    fun removeFrom(answer: String): String = answer.substringBefore(TITLE).trimEnd()
}
