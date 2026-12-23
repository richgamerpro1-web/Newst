package id.hpdealfinder.data.scraper

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PlainText
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.PostJudge
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.data.search.SearchQuery
import id.hpdealfinder.data.search.SearchTerm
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
    const val LABEL = "Berita"
    const val HOST = "news.google.com"
    private const val MAX_PER_FEED = 8
    private const val MAX_TITLE_CHARS = 140

    /** Situs terjemahan otomatis menerbitkan puluhan judul per jam; satu media tidak boleh memenuhi daftarnya. */
    private const val MAX_PER_PUBLISHER = 2
    private val AUTO_TRANSLATED = setOf("vietnam.vn", "news.lavx.hu")

    fun url(query: String): String =
        "https://$HOST/rss/search?q=${URLEncoder.encode(query, "UTF-8")}&hl=id&gl=ID&ceid=ID:id"

    private val NOISE = Regex(
        "^(?:foto|video|infografis|galeri)\\s*:|halaman \\d+|terpopuler|live streaming|link (?:live|nonton)|(?<![a-z])(?:codes?|kode redeem|redeem code|free fire|ff max|" +
            "mobile legends|roblox|genshin|pubg|efootball|fc mobile|slot|togel|casino|judi|gacor|prediksi skor|drakor|sinopsis|saham|ihsg|kurs|" +
            "bitcoin|btc|zcash|crypto|kripto|altcoin|download|unduh|apk|rpg)(?![a-z])"
    )
    private val PAID_DEAL = Regex("(?<![a-z])(?:promo|diskon|voucher|cashback|potongan|beli \\d gratis \\d|buy \\d get \\d|sale|harga spesial|tebus murah|giveaway|obral)(?![a-z])")
    private val FREE = Regex("(?<![a-z])gratis(?:kan)?(?![a-z])")

    /** Acara yang batal atau sudah selesai, dan berita tentang urusannya (keluhan, lalu lintas, himbauan): bukan ajakan datang. */
    private val NOT_AN_INVITATION = Regex(
        "(?<![a-z])(?:(?:di)?batal(?:kan)?|refund|ditunda|usai (?:digelar|konser|acara)|sukses (?:digelar|gelar|menggelar)|berlangsung meriah|ricuh|" +
            "meriahkan|telah berakhir|tewas|dibubarkan|(?:di)?kritik(?:an)?|soroti|disorot|ketimpangan|kecewa|(?:di)?keluh(?:an|kan)?|polemik|protes|penipuan|" +
            "calo|tersangka|antre(?:an)?|membeludak|padati|(?:men)?dorong|minta|antisipasi|(?:meng)?imbau(?:an)?|cuaca|wamen[a-z]*|(?:rute|jalur) alternatif|(?:rekayasa |pengalihan )?(?:lalu lintas|lalin)|(?:ke)?macet(?:an)?)(?![a-z])"
    )

    /** Judul acara yang bisa didatangi menyebut kapan, tiketnya, atau bahwa acaranya akan ada. */
    private val INVITATION = Regex(
        "(?<![a-z0-9])(?:akan|bakal|siap|segera|(?:di|meng)?gelar|menggelar|(?:di)?helat|(?:meng)?hadir(?:kan)?|dihadirkan|suguhkan|sajikan|tampil(?:kan)?|manggung|" +
            "guncang|semarak(?:kan)?|kembali|dibuka|dimulai|jadwal(?:nya)?|rundown|tiket(?:nya)?|line ?up|catat|rekomendasi|daftar|deretan|gratis|promo|diskon|" +
            "hari ini|besok|malam ini|(?:pekan|minggu|bulan) ini|akhir pekan|weekend|libur(?:an)?|nataru|natal|tahun baru|lebaran|20\\d\\d|" +
            "\\d{1,2} (?:event|acara|konser|festival|pameran|bazaa?r|agenda|jan|feb|mar|apr|mei|jun|jul|agu|sep|okt|nov|des)[a-z]*)(?![a-z0-9])"
    )

    /** Cerita di sekitar acaranya: jasa titip antre, izin, pencurian, pejabat meninjau. */
    private val SIDE_STORY = Regex(
        "(?<![a-z])(?:jasa|rela|izin|tolak|penolakan|curi|pencuri(?:an)?|copet|pelaku|dugaan|diduga|viral|covid|influenza|tabungan|lamaran|kelulusan|pemenang|" +
            "diplomasi|royalti|pajak|suvenir|merchandise|sumbangkan|omc|tinjau|kenakan|antusias|demi|kerahkan|personel|dilarang|larangan|(?:men)?jelang konser|" +
            "(?:saat|selama) konser)(?![a-z])"
    )

    /** Layanan warga yang gratis (makan di masjid, bantuan untuk murid) adalah kabar kegiatan, bukan promo untuk dicari. */
    private val COMMUNITY = Regex(
        "(?<![a-z])(?:masjid|musala|mushola|gereja|pesantren|ponpes|puskesmas|posyandu|kelurahan|desa|relawan|pol(?:isi|ri|da|res(?:ta)?|sek)|satpas|satlantas|tni|kemnaker|" +
            "disdukcapil|adminduk|pelatihan|literasi|bakti sosial|bansos|bantuan|(?:di)?salurkan|penyaluran|bupati|wabup|siswa|murid|khitanan?|sunatan|" +
            "lapas|rutan|warga binaan|donor darah)(?![a-z])"
    )

    /** "Terjual 4 juta kopi" menghitung eksemplar gim atau buku, bukan minuman. */
    private val COPIES_SOLD = Regex("(?<![a-z])(?:juta|jt|ribu|rb) kopi(?![a-z])")
    private const val NEARBY_WORDS = 3
    private val YEAR = Regex("(?<!\\d)20\\d\\d(?!\\d)")
    private val SITE_ENDING = Regex("\\.(?:com|co\\.id|or\\.id|go\\.id|web\\.id|id|net|org|tv)$")

    /**
     * [query]: isi kotak cari, atau null untuk sinkron biasa. Berita tanpa tanggal terbit atau di luar topik dibuang.
     */
    fun parse(xml: String, query: SearchQuery?, nowMillis: Long, parseDate: (String) -> Long): List<RawThreadPost> {
        val seenTitles = HashSet<String>()
        return Jsoup.parse(xml, "", Parser.xmlParser()).select("item").asSequence().mapNotNull { item ->
            val publisher = publisherName(item.selectFirst("source")?.text().orEmpty())
            val title = withoutPublisher(Jsoup.parse(item.selectFirst("title")?.text().orEmpty()).text().trim(), publisher)
            val link = item.selectFirst("link")?.text()?.trim().orEmpty()
            val publishedAt = parseDate(item.selectFirst("pubDate")?.text()?.trim().orEmpty())
            val lower = title.lowercase(Locale.ROOT)
            when {
                title.length < 24 || !link.startsWith("https://") || publisher.lowercase(Locale.ROOT) in AUTO_TRANSLATED -> null
                publishedAt <= 0L || publishedAt > nowMillis + MallHuntConstants.MILLIS_PER_HOUR -> null
                isAboutPastYear(title, nowMillis) || NOISE.containsMatchIn(lower) || !isOnTopic(lower, query) -> null
                !seenTitles.add(PromoSearch.normalize(title).split(' ').take(7).joinToString(" ")) -> null
                else -> RawThreadPost(
                    postId = "news_${(item.selectFirst("guid")?.text()?.ifBlank { null } ?: link).hashCode().toUInt()}",
                    author = publisher.take(40),
                    // Keterangan foto di media sosial juga tercatat sebagai "judul".
                    text = PlainText.excerpt(title, MAX_TITLE_CHARS),
                    postUrl = link,
                    publishedAtIso = MallHuntConstants.currentWibDateIso(publishedAt),
                    sourceMethod = "Berita",
                    takenAtMillis = publishedAt,
                    sourceChannel = CHANNEL
                )
            }
        }.sortedByDescending { it.takenAtMillis }.groupBy { it.author }.values.flatMap { it.take(MAX_PER_PUBLISHER) }
            .sortedByDescending { it.takenAtMillis }.take(MAX_PER_FEED)
    }

    /** Sebagian media tercatat sebagai alamat: "https://www.contoh.co.id/" → "contoh.co.id". */
    private fun publisherName(source: String): String =
        source.trim(' ', '|').replace(Regex("^https?://(?:www\\.)?", RegexOption.IGNORE_CASE), "").trimEnd('/').ifBlank { "Google Berita" }

    /** Google menulis "Judul - Media", dan sebutan medianya sering sedikit berbeda: "kumparan.com" dan "Kumparan". */
    internal fun withoutPublisher(title: String, publisher: String): String {
        val cut = title.lastIndexOf(" - ")
        if (cut <= 0) return title
        val tail = siteKey(title.substring(cut + 3))
        val name = siteKey(publisher)
        val isSame = tail.length >= 3 && name.length >= 3 && (tail.startsWith(name) || name.startsWith(tail) || tail.endsWith(name) || name.endsWith(tail))
        if (!isSame && !SITE_ENDING.containsMatchIn(title.trim().lowercase(Locale.ROOT))) return title
        // Kadang tertulis dua kali: "Judul - kumparan - Kumparan.com".
        return withoutPublisher(title.substring(0, cut).trim(), publisher)
    }

    private fun siteKey(name: String): String =
        name.trim().lowercase(Locale.ROOT).removePrefix("www.").replace(SITE_ENDING, "").filter(Char::isLetterOrDigit)

    /** Artikel lama kadang muncul lagi dengan tanggal terbit baru; tahun di judulnya ("Expo 2023") yang jujur. */
    private fun isAboutPastYear(title: String, nowMillis: Long): Boolean {
        val latest = YEAR.findAll(title).maxOfOrNull { it.value.toInt() } ?: return false
        return latest < MallHuntConstants.currentWibDateIso(nowMillis).take(4).toInt()
    }

    /** Google juga mengembalikan berita yang cuma menyinggung; judulnya sendiri harus soal yang dicari. */
    private fun isOnTopic(lowerTitle: String, query: SearchQuery?): Boolean {
        val terms = query?.terms.orEmpty()
        val haystack = " ${PromoSearch.normalize(COPIES_SOLD.replace(lowerTitle, " "))} "
        val isEvent = PostJudge.isCityEvent(lowerTitle)
        val cities = Places.citiesIn(lowerTitle)
        fun matches(term: SearchTerm): Boolean = term.words.any { PromoSearch.containsWord(haystack, it) } ||
            (term.isEvent && isEvent) ||
            (term.isPlace && Places.mallAndCity(term.typed).second.let { wanted -> cities.any { it == wanted || it.startsWith("$wanted ") } })

        if ((query == null || query.isAiTopic) && PostJudge.isAboutAi(lowerTitle)) return terms.all(::matches)
        if (NOT_AN_INVITATION.containsMatchIn(lowerTitle)) return false
        val isPaidDeal = PAID_DEAL.containsMatchIn(lowerTitle)
        val isWantedEvent = isEvent && query != null && (query.isEventTopic || query.isPlaceOnly)
        val isCommunity = COMMUNITY.containsMatchIn(lowerTitle) && !COMMUNITY.containsMatchIn(query?.keywords.orEmpty())
        if (isCommunity && !isPaidDeal && !isWantedEvent) return false
        val isDeal = isPaidDeal || FREE.containsMatchIn(lowerTitle)
        val isInvitation = INVITATION.containsMatchIn(lowerTitle) && !SIDE_STORY.containsMatchIn(lowerTitle)
        return when {
            query == null || terms.isEmpty() -> isDeal
            !terms.all(::matches) -> false
            query.isEventTopic -> isInvitation
            query.isPlaceOnly -> (isEvent && isInvitation) || isDeal
            else -> isPaidDeal || (isDeal && isFreeThingWanted(haystack, query))
        }
    }

    /** "Dari kedai kopi, warga bangun perpustakaan gratis" bukan kopi gratis: katanya harus berdekatan. */
    private fun isFreeThingWanted(haystack: String, query: SearchQuery): Boolean {
        val things = query.terms.filterNot { it.isPlace || it.isEvent }.flatMap { it.words }
        val words = haystack.trim().split(' ')
        return words.indices.filter { words[it].startsWith("gratis") }.any { i ->
            val nearby = words.subList(maxOf(0, i - NEARBY_WORDS), minOf(words.size, i + NEARBY_WORDS + 1)).joinToString(" ", " ", " ")
            things.any { PromoSearch.containsWord(nearby, it) }
        }
    }
}
