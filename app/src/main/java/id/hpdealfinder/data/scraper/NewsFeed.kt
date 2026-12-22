package id.hpdealfinder.data.scraper

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PostJudge
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.data.search.SearchQuery
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URLEncoder
import java.util.Locale

/**
 * Berita promo dan AI dari umpan RSS Google Berita: tanpa kunci, tanpa akun, dan tanggal terbitnya asli.
 *
 * Google mengizinkan umpan ini untuk pembaca pribadi non-komersial. Karena itu judulnya hanya ditampilkan di HP
 * dengan nama medianya dan tautan ke sumber; tidak pernah dikirim ke AI cloud mana pun.
 */
object NewsFeed {
    const val CHANNEL = "NEWS"
    const val HOST = "news.google.com"
    private const val MAX_PER_FEED = 8

    fun url(query: String): String =
        "https://$HOST/rss/search?q=${URLEncoder.encode(query, "UTF-8")}&hl=id&gl=ID&ceid=ID:id"

    private val NOISE = Regex(
        "^(?:foto|video|infografis|galeri)\\s*:|halaman \\d+|live streaming|link (?:live|nonton)|(?<![a-z])(?:codes?|kode redeem|redeem code|free fire|ff max|" +
            "mobile legends|roblox|genshin|pubg|efootball|fc mobile|slot|togel|casino|judi|gacor|prediksi skor|drakor|sinopsis|saham|ihsg|kurs)(?![a-z])"
    )
    private val DEAL = Regex("(?<![a-z])(?:promo|diskon|gratis|voucher|cashback|potongan|beli \\d gratis \\d|buy \\d get \\d|sale|harga spesial|tebus murah|giveaway)(?![a-z])")

    /**
     * [query]: isi kotak cari, atau null untuk sinkron biasa. Berita tanpa tanggal terbit atau di luar topik dibuang.
     */
    fun parse(xml: String, query: SearchQuery?, nowMillis: Long, parseDate: (String) -> Long): List<RawThreadPost> {
        val seenTitles = HashSet<String>()
        return Jsoup.parse(xml, "", Parser.xmlParser()).select("item").asSequence().mapNotNull { item ->
            val publisher = item.selectFirst("source")?.text()?.trim().orEmpty().ifBlank { "Google Berita" }
            val title = Jsoup.parse(item.selectFirst("title")?.text().orEmpty()).text().trim().removeSuffix(" - $publisher").trim()
            val link = item.selectFirst("link")?.text()?.trim().orEmpty()
            val publishedAt = parseDate(item.selectFirst("pubDate")?.text()?.trim().orEmpty())
            val lower = title.lowercase(Locale.ROOT)
            when {
                title.length < 24 || !link.startsWith("https://") -> null
                publishedAt <= 0L || publishedAt > nowMillis + MallHuntConstants.MILLIS_PER_HOUR -> null
                NOISE.containsMatchIn(lower) || !isOnTopic(lower, query) -> null
                !seenTitles.add(PromoSearch.normalize(title).split(' ').take(7).joinToString(" ")) -> null
                else -> RawThreadPost(
                    postId = "news_${(item.selectFirst("guid")?.text()?.ifBlank { null } ?: link).hashCode().toUInt()}",
                    author = publisher.take(40),
                    text = title,
                    postUrl = link,
                    publishedAtIso = MallHuntConstants.currentWibDateIso(publishedAt),
                    sourceMethod = "Berita",
                    takenAtMillis = publishedAt,
                    sourceChannel = CHANNEL
                )
            }
        }.sortedByDescending { it.takenAtMillis }.take(MAX_PER_FEED).toList()
    }

    /** Google juga mengembalikan berita yang cuma menyinggung; judulnya sendiri harus soal yang dicari. */
    private fun isOnTopic(lowerTitle: String, query: SearchQuery?): Boolean {
        if (query == null || query.terms.isEmpty()) return DEAL.containsMatchIn(lowerTitle) || PostJudge.isAboutAi(lowerTitle)
        val haystack = " ${PromoSearch.normalize(lowerTitle)} "
        return query.terms.all { term -> term.words.any { PromoSearch.containsWord(haystack, it) } }
    }
}
