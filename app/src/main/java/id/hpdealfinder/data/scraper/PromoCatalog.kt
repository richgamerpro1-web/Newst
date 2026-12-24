package id.hpdealfinder.data.scraper

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PlainText
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.net.URLEncoder

/**
 * Umpan RSS publik katalogpromosi.com: puluhan promo dan acara Indonesia per hari, tanggal terbitnya asli, bisa dicari
 * per kata, tanpa kunci dan tanpa akun.
 *
 * Yang diambil hanya judul, kalimat pembuka, serta keterangan waktu, tempat, dan cara klaimnya, selalu dengan tautan ke
 * artikelnya. Isi dan syaratnya hanya ditampilkan di HP; ke AI cloud paling jauh fakta di kartunya (judul, satu kalimat
 * keuntungan, masa berlaku, tempat, tautan).
 */
object PromoCatalog {
    const val CHANNEL = "CATALOG"
    const val LABEL = "Katalog promo"
    const val HOST = "katalogpromosi.com"
    const val PROMO = LABEL
    const val EVENT = "Katalog acara"

    fun latest(page: Int = 1): String = "https://$HOST/feed/" + if (page > 1) "?paged=$page" else ""

    fun search(words: String): String = "https://$HOST/feed/?s=${URLEncoder.encode(words, "UTF-8")}"

    private const val MAX_OPENING_CHARS = 260
    private const val MAX_ANSWER_CHARS = 200
    private const val MAX_TERM_CHARS = 140
    private const val MAX_LIST_ITEM_CHARS = 70
    private const val MAX_LIST_ITEMS = 5
    private const val MAX_TERMS = 3
    private const val PERIOD = "Periode: "
    private const val PLACE = "Lokasi: "
    private const val TERMS_HEADER = "Syarat:"

    /** Artikelnya panjang dan berulang; keterangan yang dipakai selalu ada di bagian awal. */
    private const val MAX_ARTICLE_CHARS = 40_000
    private const val MAX_QUESTION_CHARS = 160

    private val LINE_END = Regex("(?i)<br\\s*/?>|</(?:p|li|h[1-6]|div|tr)>")
    private val HTML_TAG = Regex("<[^>]*>")
    private val POSTER = Regex("https://$HOST/wp-content/uploads/[^\"'\\s]+\\.(?:jpe?g|png|webp)", RegexOption.IGNORE_CASE)
    private val EVENT_CATEGORY = Regex("event|festival|konser|exhibition|pameran|bazaa?r", RegexOption.IGNORE_CASE)

    private fun question(words: String) = Regex("^(?:q\\s*:\\s*)?(?:$words)(?![a-z])", RegexOption.IGNORE_CASE)
    private val WHEN = question("kapan")
    private val WHERE = question("di ?mana")
    private val HOW = question("bagaimana cara")
    private val HEADING = Regex("^(?:q\\s*:|(?:apa|apakah|siapa|berapa|kapan|di ?mana|bagaimana|syarat|faq|cek|jangan|ajak|yuk)(?![a-z]))", RegexOption.IGNORE_CASE)
    private val TERMS = Regex("^syarat (?:&|dan) ketentuan", RegexOption.IGNORE_CASE)
    private val DATED = Regex("\\d{1,2}\\s+(?:jan|feb|mar|apr|mei|jun|jul|agu|sep|okt|nov|des)", RegexOption.IGNORE_CASE)
    private val SENTENCE_END = Regex("[.!](?=\\s+[\\p{Lu}\\d])")

    /** "Promo berlaku selama periode promo berlangsung" tidak memberi tahu apa-apa. */
    private val SAYS_NOTHING = Regex("berlaku selama (?:periode|masa) (?:promo|program|penawaran)(?:si)?(?: ini)?(?: masih)?(?: berlangsung)?\\.?$", RegexOption.IGNORE_CASE)

    fun parse(xml: String, nowMillis: Long, parseDate: (String) -> Long): List<RawThreadPost> =
        Jsoup.parse(xml, "", Parser.xmlParser()).select("item").mapNotNull { item ->
            val title = plain(item.selectFirst("title")?.text().orEmpty())
            val link = item.selectFirst("link")?.text()?.trim().orEmpty()
            val publishedAt = parseDate(item.selectFirst("pubDate")?.text()?.trim().orEmpty())
            if (title.length < 8 || !link.startsWith("https://$HOST/") || publishedAt <= 0L || publishedAt > nowMillis + MallHuntConstants.MILLIS_PER_HOUR) {
                return@mapNotNull null
            }
            val article = item.selectFirst("content|encoded")?.text().orEmpty().take(MAX_ARTICLE_CHARS)
            RawThreadPost(
                postId = "katalog_${link.trimEnd('/').substringAfterLast('/').hashCode().toUInt()}",
                author = HOST,
                text = summarize(title, article),
                postUrl = link,
                publishedAtIso = MallHuntConstants.currentWibDateIso(publishedAt),
                sourceMethod = if (isEvent(item)) EVENT else PROMO,
                takenAtMillis = publishedAt,
                imageUrls = listOfNotNull(POSTER.find(article)?.value),
                sourceChannel = CHANNEL
            )
        }

    private fun isEvent(item: Element): Boolean = item.select("category").any { EVENT_CATEGORY.containsMatchIn(it.text()) }

    /** Judul, kalimat pembuka, waktu, tempat, dan syaratnya, masing-masing sebaris. */
    private fun summarize(title: String, article: String): String {
        val lines = LINE_END.replace(article, "\n").lineSequence().map { plain(HTML_TAG.replace(it, " ")) }.filter { it.isNotEmpty() }.toList()
        val terms = termsIn(lines).ifEmpty { listOfNotNull(answer(lines, HOW)) }
        return buildList {
            add(title)
            openingOf(lines, title)?.let(::add)
            answer(lines, WHEN)?.let { add(PERIOD + it) }
            answer(lines, WHERE)?.let { add(PLACE + it) }
            if (terms.isNotEmpty()) add(TERMS_HEADER)
            terms.forEach { add("- $it") }
        }.joinToString("\n")
    }

    /** Paragraf pertama biasanya mengulang judulnya dulu: "Promo Kopi Beli 1 Gratis 1 berlaku 22 Desember ...". */
    private fun openingOf(lines: List<String>, title: String): String? {
        val paragraph = lines.firstOrNull { it.length >= 40 } ?: return null
        val rest = if (paragraph.startsWith(title, ignoreCase = true)) paragraph.drop(title.length).trimStart(' ', ',', '.', '-', '–', ':').removePrefix("dan ") else paragraph
        // "... Rp166.000" lalu "/orang untuk pembelian 3 tiket": potongannya hanya terbaca bersama judulnya.
        val opening = if (rest.firstOrNull()?.isLetterOrDigit() == false) paragraph else rest
        return opening.takeIf { it.length >= 12 }?.replaceFirstChar(Char::uppercase)?.let { shorten(it, MAX_OPENING_CHARS) }
    }

    /** Jawaban atas "Kapan ...?" atau "Di mana ...?", di baris yang sama atau di baris berikutnya. */
    private fun answer(lines: List<String>, question: Regex): String? {
        val asked = lines.indexOfFirst { question.containsMatchIn(it) && it.substringBefore('?').length <= MAX_QUESTION_CHARS }
        if (asked < 0) return null
        val sameLine = lines[asked].substringAfter('?', "").trim()
        val reply = sameLine.ifEmpty { lines.getOrNull(asked + 1).orEmpty() }.removePrefix("A:").trim()
        if (reply.isEmpty() || '?' in reply || SAYS_NOTHING.containsMatchIn(reply)) return null
        if (!reply.endsWith(":")) return shorten(reply, MAX_ANSWER_CHARS)
        // "Berlaku di outlet berikut:" → kalimat utuh sebelumnya, ditambah isi daftarnya.
        val sentences = SENTENCE_END.findAll(reply).lastOrNull()?.let { reply.take(it.range.last + 1) }
        val list = lines.drop(asked + if (sameLine.isEmpty()) 2 else 1)
            .takeWhile { it.length <= MAX_LIST_ITEM_CHARS && !HEADING.containsMatchIn(it) }
            .filterNot { it.endsWith(":") }.take(MAX_LIST_ITEMS).joinToString(", ") { it.trimEnd('.', ',', ';', ' ') }
        return listOfNotNull(sentences, list.ifEmpty { null }).joinToString(" ").ifEmpty { null }?.let { shorten(it, MAX_ANSWER_CHARS) }
    }

    /** Isi "Syarat & Ketentuan". Baris tanggalnya sudah ada di Periode. */
    private fun termsIn(lines: List<String>): List<String> {
        val start = lines.indexOfFirst { TERMS.containsMatchIn(it) }
        if (start < 0) return emptyList()
        return lines.drop(start + 1).takeWhile { it.length <= MAX_TERM_CHARS && !HEADING.containsMatchIn(it) }
            .filterNot { DATED.containsMatchIn(it) || it.endsWith(":") || SAYS_NOTHING.containsMatchIn(it) }.take(MAX_TERMS).map { it.trimEnd('.', ' ') }
    }

    /** Judul dan kalimat pembukanya saja: di situlah jenis promonya disebut. */
    fun subjectOf(text: String): String = text.lines().take(2).filterNot(::isDetail).joinToString("\n")

    /** Baris keuntungan di kartu: kalimat pembukanya, karena judulnya sudah tampil di atasnya. */
    fun benefitOf(text: String): String = subjectOf(text).lines().last()

    /** Waktu dan tempatnya. Judul, pembuka, dan syaratnya sudah punya tempat sendiri di kartu. */
    fun detailsOf(text: String): String =
        text.lines().filter { it.startsWith(PERIOD) || it.startsWith(PLACE) }.joinToString("\n").ifEmpty { benefitOf(text) }

    private fun isDetail(line: String): Boolean = line.startsWith(PERIOD) || line.startsWith(PLACE) || line == TERMS_HEADER

    /** Kalimat utuh sebanyak yang muat. */
    private fun shorten(text: String, limit: Int): String {
        if (text.length <= limit) return text
        val end = SENTENCE_END.findAll(text.take(limit)).lastOrNull()?.range?.last ?: return PlainText.excerpt(text, limit)
        return if (end >= 40) text.take(end + 1) else PlainText.excerpt(text, limit)
    }

    private fun plain(html: String): String = Parser.unescapeEntities(html, false).replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()
}
