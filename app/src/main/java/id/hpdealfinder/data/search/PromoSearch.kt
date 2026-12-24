package id.hpdealfinder.data.search

import id.hpdealfinder.data.DayFit
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.PlainText
import id.hpdealfinder.data.PromoDays
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import java.util.Locale
import kotlin.math.abs

/** Jenis promo yang disebut di kotak cari, beserta sebutan lainnya di postingan. */
enum class DealKind(internal val words: List<String>) {
    /** Sebutan umum: semua jenis promo di bawah ini juga termasuk. */
    ANY(listOf("promo", "promosi", "promoan", "penawaran", "deals")),
    DISCOUNT(
        listOf(
            "diskon", "diskonan", "discount", "disc", "sale", "potongan", "obral", "murah", "hemat", "tebus murah",
            "cuci gudang", "harga spesial", "special price", "flash sale"
        )
    ),
    FREE(
        listOf(
            "gratis", "gratisan", "free", "freebie", "freebies", "cuma cuma", "hibah", "dihibahkan", "bagi bagi", "rp 0", "rp0",
            "tanpa bayar", "traktir"
        )
    ),
    BUY_ONE_GET_ONE(
        listOf("b1g1", "bogo", "buy 1 get 1", "beli 1 gratis 1", "buy one get one", "beli satu gratis satu", "beli 1 dapat 2")
    ),
    VOUCHER(listOf("voucher", "voucer", "kupon", "coupon", "kode promo", "promo code")),
    CASHBACK(listOf("cashback", "cash back")),
    GIVEAWAY(listOf("giveaway", "give away", "undian", "raffle", "lucky draw", "lucky dip", "spin wheel", "bagi bagi hadiah"))
}

/** Satu hal yang dicari: kata yang diketik, padanannya, dan hal yang lebih khusus (hp → iphone, samsung). */
data class SearchTerm(
    val typed: String,
    val words: List<String>,
    /** Nama kota atau mall, bukan barangnya. */
    val isPlace: Boolean = false,
    /** "Sepatu atau tas" adalah satu hal yang dicari dengan dua pilihan. */
    val options: List<String> = listOf(typed)
) {
    /** Bazar, konser, festival, dan sejenisnya. */
    val isEvent: Boolean get() = !isPlace && options.any { it in PromoSearch.EVENT_WORDS }

    /** Natal, tahun baru, Ramadan: acaranya tetap dicari sebagai acara. */
    val isSeason: Boolean get() = options.any { it in PromoSearch.SEASONS }
}

/** Isi kotak cari yang sudah dipahami. */
data class SearchQuery(
    val raw: String,
    /** Wajib ada di hasil: makanan, merek, tempat, kota, topik. */
    val terms: List<SearchTerm>,
    /** Kata promo umum; wajib hanya bila tidak ada [terms], selain itu cuma menaikkan urutan. */
    val deals: List<DealKind>,
    /** "@akun" tanpa tanda @. */
    val handles: List<String>,
    /** Kata yang berarti saja, berurutan: "ada promo mcd gak hari ini?" → "promo mcd". Dipakai untuk mencari di internet. */
    val keywords: String = raw,
    /** "Diskon atau gratisan": salah satu saja cukup. */
    val anyDealWillDo: Boolean = false,
    /** "Akhir pekan ini", "25 desember". Hanya mengatur urutan; artinya dihitung [PromoDays.window]. */
    val time: String? = null
) {
    /** Tidak ada yang bisa disaring (kosong, atau hanya "yang terbaru hari ini"). */
    val isEmpty: Boolean get() = terms.isEmpty() && deals.isEmpty() && handles.isEmpty()

    /** Kata khususnya saja, mis. "promo kopi terbaru di bandung" → "kopi bandung". */
    val specificText: String get() = terms.joinToString(" ") { it.typed }

    val isAiTopic: Boolean get() = terms.any { MallHuntConstants.isAiTopicText(it.typed) }

    /** Mencari acara ("bazaar jakarta", "event tahun baru"), bukan barang yang didiskon. */
    val isEventTopic: Boolean get() = terms.any { it.isEvent } && terms.all { it.isEvent || it.isPlace || it.isSeason }

    /** Hanya menyebut tempat: "gratisan bandung". */
    val isPlaceOnly: Boolean get() = terms.isNotEmpty() && terms.all { it.isPlace }

    /** "Berita hari ini": semua beritanya, bukan postingan yang memuat kata "berita". */
    val isNewsOnly: Boolean get() = deals.isEmpty() && terms.singleOrNull()?.typed in PromoSearch.NEWS_WORDS

    /** Barang atau acaranya saja, tanpa tempat. */
    val subjectText: String get() = terms.filterNot { it.isPlace }.joinToString(" ") { it.typed }
    val placeText: String get() = terms.filter { it.isPlace }.joinToString(" ") { it.typed }

    /** Satu kata kunci untuk tiap pilihan: "promo sepatu atau tas" → "promo sepatu", "promo tas". */
    val alternatives: List<String>
        get() = keywords.split(' ').let { words ->
            val slots = mutableListOf<MutableList<String>>()
            var isOption = false
            // Kata yang diapit "atau" adalah pilihan; sisanya ikut di semua pilihan.
            PromoSearch.phrasesOf(words).forEach { phrase ->
                when {
                    phrase in PromoSearch.OR_WORDS -> isOption = slots.isNotEmpty()
                    isOption -> {
                        slots.last().add(phrase)
                        isOption = false
                    }
                    else -> slots.add(mutableListOf(phrase))
                }
            }
            slots.fold(listOf("")) { sofar, options -> sofar.flatMap { start -> options.map { "$start $it".trim() } } }
        }
}

/**
 * Pencarian di data HP. Berbeda dari pencocokan lama (satu sinonim cocok sudah cukup, jadi "promo kopi" menampilkan
 * semua yang berbau promo), di sini setiap kata khusus harus cocok, kata umum hanya mengatur urutan, dan kata waktu
 * ("terbaru", "hari ini") tidak pernah membuang hasil: yang tidak berlaku di hari itu turun ke bawah.
 */
object PromoSearch {
    /**
     * [tiers]: tingkat kecocokan per id (0 paling cocok). [isPartial]: tidak ada yang cocok dengan semua kata.
     * [answers]: yang benar-benar diminta; sisanya cuma pelengkap ("konser jakarta" → festival di Jakarta).
     * [offTime]: tanggalnya tertulis, dan bukan di hari yang ditanyakan.
     */
    data class Hits(val tiers: Map<String, Int>, val isPartial: Boolean, val answers: Set<String> = emptySet(), val offTime: Set<String> = emptySet()) {
        /** Yang diminta ada, tetapi tidak satu pun di hari yang ditanyakan. */
        val isOnlyOtherDays: Boolean get() = answers.isNotEmpty() && offTime.containsAll(answers)
    }

    private const val STRONG = 0
    private const val WEAK = 1
    private const val LOOSE = 2
    private const val PARTIAL = 3

    /** Bukan persis yang diminta: di bawah semua yang persis. */
    private const val NOT_ASKED = 10
    private const val OFF_TIME = 1_000
    private const val FEW_EVENTS = 8
    private const val FEW_OFFERS = 3

    // ------------------------------------------------------------------ memahami pertanyaan

    private val HANDLE = Regex("(?<![A-Za-z0-9._])@([A-Za-z0-9._]{2,30})")

    fun parse(raw: String): SearchQuery {
        val (time, lower) = PromoDays.split(PlainText.unstyle(raw).lowercase(Locale.ROOT))
        val handles = HANDLE.findAll(lower).map { it.groupValues[1].trim('.') }.filter { it.isNotEmpty() }.distinct().toList()
        val tokens = normalize(HANDLE.replace(lower, " ")).split(' ').filter { it.isNotEmpty() }

        val terms = mutableListOf<SearchTerm>()
        val deals = linkedSetOf<DealKind>()
        val seen = hashSetOf<String>()
        val keywords = mutableListOf<String>()
        var anyDealWillDo = false
        var afterOr = false
        var lastWasDeal = false
        val phrases = phrasesOf(tokens)
        // "Berita chatgpt" mencari kabar ChatGPT; judul beritanya sendiri hampir tidak pernah memuat kata "berita".
        val hasTopic = handles.isNotEmpty() || phrases.any { it !in NEWS_WORDS && it !in TIME_WORDS && it !in FILLERS && it !in OR_WORDS && it !in AND_WORDS }
        for (phrase in phrases) {
            val deal = DEAL_BY_WORD[phrase]
            when {
                // "Kopi dan roti", "Jakarta dan Bandung": satu promo jarang memuat keduanya, jadi salah satu pun jawabannya.
                phrase in OR_WORDS || phrase in AND_WORDS -> {
                    afterOr = keywords.isNotEmpty()
                    continue
                }
                phrase in TIME_WORDS || phrase in FILLERS || YEAR.matches(phrase) || (hasTopic && phrase in NEWS_WORDS) -> continue
                phrase.length == 1 && !phrase[0].isDigit() -> continue
                !seen.add(phrase) -> continue
            }
            val previous = terms.lastOrNull()
            // "gi" dan "kokas" dikenali lewat nama lengkapnya. "Liburan" bukan tempat walau contohnya Dufan.
            val isPlace = deal == null && sameWords(phrase).any(Places::isPlaceName)
            val isOption = afterOr && if (deal != null) lastWasDeal else !lastWasDeal && previous != null && previous.isPlace == isPlace
            if (isOption) keywords.add("atau")
            keywords.add(phrase)
            when {
                deal != null -> {
                    deals.add(deal)
                    if (isOption) anyDealWillDo = true
                }
                isOption && previous != null -> {
                    val options = previous.options + phrase
                    terms[terms.lastIndex] = SearchTerm(options.joinToString(" atau "), (previous.words + relatedWords(phrase)).distinct(), isPlace, options)
                }
                else -> terms.add(SearchTerm(phrase, relatedWords(phrase), isPlace))
            }
            lastWasDeal = deal != null
            afterOr = false
        }
        return SearchQuery(raw.trim(), terms, deals.toList(), handles, keywords.joinToString(" "), anyDealWillDo, time)
    }

    /** Gabungkan kata yang memang satu sebutan: "buy 1 get 1", "es krim", "blok m". */
    internal fun phrasesOf(tokens: List<String>): List<String> {
        val phrases = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val length = (minOf(MAX_PHRASE_WORDS, tokens.size - i) downTo 1).first { n ->
                n == 1 || tokens.subList(i, i + n).joinToString(" ") in KNOWN_PHRASES
            }
            phrases.add(tokens.subList(i, i + length).joinToString(" "))
            i += length
        }
        return phrases
    }

    /** Kata itu sendiri, sinonimnya, dan contoh yang lebih khusus. Tidak berlaku sebaliknya: "iphone" tidak memuat semua hp. */
    private fun relatedWords(phrase: String): List<String> {
        val same = sameWords(phrase)
        return (same + same.flatMap { NARROWER[it].orEmpty() }).distinct()
    }

    private fun sameWords(phrase: String): List<String> = (listOf(phrase) + SAME_BY_WORD[phrase].orEmpty()).distinct()

    // ------------------------------------------------------------------ mencocokkan

    fun find(items: List<PromoItem>, query: SearchQuery, nowMillis: Long): Hits {
        val hits = findWords(items, query)
        val window = query.time?.let { PromoDays.window(it, nowMillis) } ?: return hits
        val fits = items.filter { it.id in hits.tiers }.associate { it.id to PromoDays.fit(it, window) }
        return hits.copy(
            tiers = hits.tiers.mapValues { (id, tier) -> tier + fits.getValue(id).let { if (it == DayFit.NO) OFF_TIME else it.ordinal } },
            offTime = fits.filterValues { it == DayFit.NO }.keys
        )
    }

    private fun findWords(items: List<PromoItem>, query: SearchQuery): Hits {
        if (query.isEmpty) return Hits(items.associate { it.id to STRONG }, isPartial = false)
        val docs = items.map { it.id to Doc(it) }

        val exact = docs.mapNotNull { (id, doc) -> exactTier(doc, query)?.let { id to it } }.toMap()
        if (exact.isNotEmpty()) {
            // Obrolan yang kebetulan memuat semua katanya, atau yang cuma menyebutnya sambil lalu, tidak dihitung sebagai jawaban.
            val answers = docs.filter { (id, doc) -> (exact[id] ?: LOOSE) < LOOSE && (doc.isOffer || query.isAiTopic) && doc.offersWhat(query) }.map { it.first }.toSet()
            val more = when {
                query.isEventTopic -> if (answers.size < FEW_EVENTS) otherEvents(docs, query) else emptyMap()
                answers.size < FEW_OFFERS -> sameThingAnywhere(docs, query)
                else -> emptyMap()
            }
            val tiers = (more + exact).mapValues { (id, tier) -> if (answers.isEmpty() || id in answers) tier else tier + NOT_ASKED }
            return Hits(tiers, isPartial = answers.isEmpty() && more.isNotEmpty(), answers = answers)
        }

        // Kata terakhir mungkin belum selesai diketik, atau ada salah ketik satu huruf.
        val loose = docs.filter { (_, doc) -> matchesHandles(doc, query) && query.terms.isNotEmpty() && query.terms.all { matchesLoosely(doc, it) } }
        if (loose.isNotEmpty()) return Hits(loose.associate { it.first to LOOSE }, isPartial = false)

        // Yang mendekati: "kopi bandung" → promo kopi yang tidak menyebut kota (sepatu di Bandung tidak), dan
        // "gratisan bandung" → gratisan yang berlaku di mana saja.
        // "bazaar jakarta" → festival atau pameran di Jakarta.
        val (places, subjects) = query.terms.partition { it.isPlace }
        val canBeClose = query.terms.size >= 2 || subjects.any { it.isEvent } || (places.isNotEmpty() && query.deals.isNotEmpty())
        if (!canBeClose) return Hits(emptyMap(), isPartial = false)
        val wantedCities = places.map { term -> term.words.map { Places.mallAndCity(it).second }.filter { it != Places.NATIONWIDE }.distinct() }.filter { it.isNotEmpty() }
        val partial = docs.mapNotNull { (id, doc) ->
            val otherEvents = subjects.count { doc.level(it) == null && it.isEvent && doc.isEvent }
            val missingSubjects = subjects.count(doc::lacks) - otherEvents
            val missingPlaces = places.count { doc.level(it) == null }
            val offersDeal = doc.offersWhat(query)
            val isRelated = when {
                subjects.isNotEmpty() -> missingSubjects < subjects.size
                query.deals.isNotEmpty() -> offersDeal
                else -> missingPlaces < places.size
            }
            val wrongDeal = if (offersDeal) 0 else 1
            if (!isRelated || wantedCities.any { cities -> cities.none(doc::mayBeIn) }) null else id to PARTIAL + missingSubjects * 4 + missingPlaces * 2 + otherEvents + wrongDeal
        }.toMap()
        return Hits(partial, isPartial = partial.isNotEmpty())
    }

    /** Bazar di Jakarta sedang sedikit? Festival dan pameran di Jakarta ikut disebut, di bawah bazarnya. */
    private fun otherEvents(docs: List<Pair<String, Doc>>, query: SearchQuery): Map<String, Int> {
        val places = query.terms.filter { it.isPlace }
        return docs.filter { (_, doc) -> doc.isEvent && matchesHandles(doc, query) && places.all { doc.level(it) != null } }.associate { it.first to PARTIAL }
    }

    /**
     * "Promo kopi bandung": promo kopi yang tidak menyebut kota juga berlaku di Bandung, dan lebih berguna daripada
     * cerita jalan-jalan ke Bandung yang kebetulan menyebut kopi.
     */
    private fun sameThingAnywhere(docs: List<Pair<String, Doc>>, query: SearchQuery): Map<String, Int> {
        val (places, things) = query.terms.partition { it.isPlace }
        if (places.isEmpty() || things.isEmpty()) return emptyMap()
        val cities = places.flatMap { it.words }.map { Places.mallAndCity(it).second }.filter { it != Places.NATIONWIDE }.distinct()
        return docs.filter { (_, doc) ->
            doc.isOffer && doc.offersWhat(query) && matchesHandles(doc, query) && things.all { doc.level(it) == STRONG } && cities.any(doc::mayBeIn)
        }.associate { it.first to WEAK }
    }

    /** Yang diminta tetapi tidak tertulis di [item]: "konser", "jakarta", "gratis". Kosong = semuanya ada. */
    fun missingIn(item: PromoItem, query: SearchQuery): List<String> {
        val doc = Doc(item)
        val deals = if (doc.offersWhat(query)) emptyList() else query.deals.filterNot(doc::offers)
        return query.terms.filter(doc::lacks).map { it.typed } + deals.map { it.words.first() }
    }

    /** Untuk konteks chatbot dan jawaban offline: yang paling cocok dulu, lalu yang terbaru. */
    fun ranked(items: List<PromoItem>, query: SearchQuery, nowMillis: Long): List<PromoItem> {
        val tiers = find(items, query, nowMillis).tiers
        return items.filter { it.id in tiers }
            .sortedWith(compareBy<PromoItem> { tiers.getValue(it.id) }.thenByDescending { it.eventTimestampMillis })
    }

    private fun exactTier(doc: Doc, query: SearchQuery): Int? {
        if (!matchesHandles(doc, query)) return null
        var tier = STRONG
        val namesPlace = query.terms.any { it.isPlace }
        for (term in query.terms) {
            val level = doc.level(term) ?: return null
            // Di kota yang diminta, tetapi barangnya cuma disebut sambil lalu ("busnya dapat kopi gratis").
            tier = maxOf(tier, if (namesPlace && !term.isPlace && level == WEAK) LOOSE else level)
        }
        if (query.deals.isEmpty()) return tier
        val dealMatches = doc.offersWhat(query)
        return when {
            query.terms.isNotEmpty() || query.handles.isNotEmpty() -> if (dealMatches) tier else maxOf(tier, WEAK)
            dealMatches -> tier
            else -> null
        }
    }

    private fun matchesHandles(doc: Doc, query: SearchQuery): Boolean =
        query.handles.isEmpty() || query.handles.any { it in doc.author }

    private fun matchesLoosely(doc: Doc, term: SearchTerm): Boolean {
        if (doc.level(term) != null) return true
        return term.options.filter { it.length >= 2 && ' ' !in it }.any { typed ->
            doc.allWords.any { word -> word.startsWith(typed) || (typed.length >= 5 && isOneTypoAway(typed, word)) }
        }
    }

    /** Beda satu huruf: salah, kurang, lebih, atau dua huruf tertukar ("starbuks", "dikson"). */
    internal fun isOneTypoAway(a: String, b: String): Boolean {
        if (a == b) return true
        if (abs(a.length - b.length) > 1 || a.first() != b.first()) return false
        var start = 0
        while (start < a.length && start < b.length && a[start] == b[start]) start++
        var endA = a.length
        var endB = b.length
        while (endA > start && endB > start && a[endA - 1] == b[endB - 1]) {
            endA--
            endB--
        }
        val restA = endA - start
        val restB = endB - start
        return (restA <= 1 && restB <= 1) ||
            (restA == 2 && restB == 2 && a[start] == b[start + 1] && a[start + 1] == b[start])
    }

    /** Teks satu kartu, disiapkan sekali per pencarian. */
    private class Doc(private val item: PromoItem) {
        val author: String = item.authorHandle.lowercase(Locale.ROOT)
        private val strongRaw = "${item.namaEvent} ${item.freeItem} ${item.namaMall} ${item.kotaLokasi}"
        private val strong = " ${withoutMallName(normalize(strongRaw))} ${normalize(author)} "
        private val weakRaw by lazy {
            "${item.ringkasan} ${item.syaratKlaim.joinToString(" ")} ${item.tags.joinToString(" ")} ${item.authorReplyNote.orEmpty()}"
        }
        private val weak by lazy { " ${withoutMallName(normalize(weakRaw))} " }

        /** Tagar dan nama akun menyambung banyak kata: #promokopi, @kopikenangan.id. */
        private val joined by lazy {
            (HASHTAG.findAll("$strongRaw $weakRaw".lowercase(Locale.ROOT)).map { it.groupValues[1] } +
                author.removePrefix("@").split('.', '_')).filter { it.length >= 4 }.toList()
        }
        val allWords: List<String> by lazy { (strong + weak).split(' ').filter { it.isNotEmpty() }.distinct() }

        fun level(term: SearchTerm): Int? = when {
            term.words.any { holds(strong, it, term) || inJoined(it) } || isSectionOf(term) -> STRONG
            term.words.any { holds(weak, it, term) } -> WEAK
            else -> null
        }

        /** Promo kopi yang menyebut "acara" sambil lalu bukan acara. */
        fun lacks(term: SearchTerm): Boolean = level(term).let { it == null || (it == WEAK && term.isEvent && !isEvent) }

        /** Pop-up "untuk menyambut konser" menyebut konser, tetapi bukan konsernya. */
        private fun holds(text: String, word: String, term: SearchTerm): Boolean = containsWord(text, word) &&
            (!term.isEvent || containsWord(ONLY_MENTIONS.fold(text) { left, before -> left.replace(" $before $word", " $before") }, word))

        val isOffer: Boolean get() = item.cachedSection != "SOSIAL" && item.cachedSection != "AI"
        val isEvent: Boolean by lazy { item.kategori == KategoriPromo.EVENT || EVENT_WORDS.any { containsWord(strong, it) } }

        /** Festival Citylink di Bandung nama mall, jadi promonya bukan jawaban untuk "festival bandung". */
        private fun withoutMallName(text: String): String = text.replace("festival citylink", "citylink").replace("festival citilink", "citylink")

        fun mayBeIn(city: String): Boolean = Places.matchesFilter(item.kotaLokasi, item.namaMall, city)

        /** "mall" dan "ai" juga nama bagian di aplikasi, jadi isi bagiannya ikut cocok walau katanya tidak tertulis. */
        private fun isSectionOf(term: SearchTerm): Boolean = term.options.any { typed ->
            when (typed) {
                "mall", "mal" -> item.cachedSection == "MALL"
                "ai" -> item.kategori == KategoriPromo.AI
                "event", "acara" -> item.kategori == KategoriPromo.EVENT
                in NEWS_WORDS -> item.sourceChannel == NewsFeed.CHANNEL || item.kategori == KategoriPromo.BERITA
                else -> false
            }
        }

        /** Jenis promonya sesuai? true juga bila tidak ada jenis yang diminta. */
        fun offersWhat(query: SearchQuery): Boolean = if (query.anyDealWillDo) query.deals.any(::offers) else query.deals.all(::offers)

        fun offers(deal: DealKind): Boolean =
            deal.words.any { containsWord(strong, it) || containsWord(weak, it) || inJoined(it) } || when (deal) {
                DealKind.ANY -> item.kategori == KategoriPromo.PROMO || DealKind.entries.any { it != DealKind.ANY && offers(it) }
                DealKind.DISCOUNT -> item.kategori == KategoriPromo.PROMO || PRICE_CUTS.any { offers(it) }
                DealKind.FREE -> item.kategori == KategoriPromo.FREEBIES
                DealKind.GIVEAWAY -> item.kategori == KategoriPromo.GIVEAWAY
                else -> false
            }

        private fun inJoined(word: String): Boolean {
            if (word.length < 4 || ' ' in word || word in WHOLE_WORDS) return false
            return joined.any { it.startsWith(word) || it.endsWith(word) }
        }
    }

    /**
     * [haystack] harus hasil [normalize] yang diapit spasi. Kata pendek harus utuh ("bali" bukan "balik", "ai" bukan
     * "air"), boleh berakhiran -nya/-ku/-mu; kata 5 huruf ke atas cukup cocok di awal kata ("promo" pada "promosi").
     */
    internal fun containsWord(haystack: String, word: String): Boolean {
        var from = haystack.indexOf(word)
        while (from >= 0) {
            val end = from + word.length
            if (from > 0 && haystack[from - 1] == ' ') {
                if (word.length >= 5 && word !in WHOLE_WORDS) return true
                if (end >= haystack.length || haystack[end] == ' ') return true
                if (SUFFIXES.any { haystack.startsWith(it, end) && haystack.getOrElse(end + it.length) { ' ' } == ' ' }) return true
            }
            from = haystack.indexOf(word, from + 1)
        }
        return false
    }

    /** Huruf kecil, tanda baca jadi satu spasi. Ditulis tanpa regex karena jalan untuk seluruh feed tiap huruf diketik. */
    internal fun normalize(text: String): String {
        val plain = PlainText.unstyle(text).lowercase(Locale.ROOT)
        val out = StringBuilder(plain.length)
        var pendingSpace = false
        for (c in plain) {
            if (c.isLetterOrDigit()) {
                if (pendingSpace && out.isNotEmpty()) out.append(' ')
                pendingSpace = false
                out.append(c)
            } else if (c != '\'' && c != '’') {
                pendingSpace = true
            }
        }
        return out.toString()
    }

    private val HASHTAG = Regex("#([\\p{L}\\p{N}_]{3,60})")
    private val SUFFIXES = listOf("nya", "ku", "mu")
    private val YEAR = Regex("20[2-3]\\d")

    /** Bentuk lain dari potongan harga. */
    private val PRICE_CUTS = listOf(DealKind.VOUCHER, DealKind.CASHBACK, DealKind.BUY_ONE_GET_ONE)

    // ------------------------------------------------------------------ kosakata

    /** Kata waktu tanpa tanggal tertentu; "besok" dan sejenisnya sudah dipisahkan [PromoDays.split]. */
    private val TIME_WORDS = setOf("kemarin", "tahun ini", "terbaru", "terkini", "baru", "update", "latest", "new")

    private val FILLERS = setOf(
        "yang", "yg", "di", "ke", "dari", "untuk", "buat", "dengan", "ada", "adakah", "apa", "apakah", "aja",
        "saja", "ini", "itu", "dong", "nih", "sih", "ya", "tolong", "cari", "cariin", "carikan", "info", "infonya", "daftar",
        "list", "rekomendasi", "dekat", "terdekat", "daerah", "sekitar", "sekitarnya", "mana", "dimana", "kapan", "berapa", "paling", "bisa",
        "mau", "lagi", "aku", "saya", "gue", "gw", "kamu", "bro", "kak", "min", "semua", "hari", "masih", "berlaku", "aktif", "ga", "gak",
        "nggak", "tidak", "gimana", "bagaimana", "kasih", "tau", "tahu", "jelaskan", "ringkas", "rangkum", "buatkan", "terus", "pas",
        "the", "a", "an", "in", "of", "for", "is", "are", "me", "any", "near"
    )
    internal val OR_WORDS = setOf("atau", "or")
    private val AND_WORDS = setOf("dan", "sama", "ama", "serta", "and")
    internal val NEWS_WORDS = setOf("berita", "beritanya", "kabar", "news")

    /** Sama artinya, berlaku dua arah. */
    private val SAME: List<List<String>> = listOf(
        // Makanan & minuman
        listOf("kopi", "coffee", "ngopi"), listOf("teh", "tea"), listOf("kafe", "cafe"), listOf("restoran", "resto", "restaurant", "rumah makan"),
        listOf("makanan", "makan", "food", "kuliner"), listOf("minuman", "minum", "drink", "drinks"),
        listOf("es krim", "ice cream", "eskrim", "gelato"), listOf("donat", "donut", "doughnut"), listOf("roti", "bread", "bakery"),
        listOf("kue", "cake"), listOf("ayam", "chicken"), listOf("all you can eat", "ayce", "buffet"),
        listOf("mcd", "mcdonald", "mcdonalds", "mekdi", "mcdonaldsid"), listOf("kfc", "kentucky"),
        listOf("starbucks", "sbux", "starbuck"), listOf("kopi kenangan", "kopken"), listOf("jco", "j co"),
        listOf("hokben", "hoka hoka bento"), listOf("janji jiwa", "janjiw"),
        // Belanja
        listOf("h m", "hnm"), listOf("tokopedia", "tokped"), listOf("alfamart", "alfa mart"), listOf("indomaret", "indo maret"),
        listOf("shopeepay", "shopee pay", "spay"), listOf("superindo", "super indo"),
        // Barang
        listOf("hp", "handphone", "ponsel", "smartphone", "hape"), listOf("laptop", "notebook"), listOf("tv", "televisi"),
        listOf("sepatu", "sneaker", "sneakers", "shoes"), listOf("baju", "pakaian", "busana", "fashion", "clothing"),
        listOf("tas", "bag", "totebag", "tote bag"), listOf("skincare", "skin care"), listOf("makeup", "make up", "kosmetik", "cosmetic"),
        listOf("parfum", "perfume", "fragrance"), listOf("mainan", "toys", "toy"), listOf("bayi", "baby"), listOf("anak", "kids"),
        listOf("buku", "book", "books"), listOf("popok", "diaper", "diapers"),
        // Hiburan & perjalanan
        listOf("bioskop", "cinema"), listOf("film", "movie"), listOf("konser", "concert"), listOf("tiket", "ticket", "tix"),
        listOf("bazaar", "bazar"), listOf("pameran", "expo", "exhibition"), listOf("festival", "fest"),
        listOf("pop up", "popup", "pop up store"), listOf("event", "acara"), listOf("game", "games", "gaming"),
        listOf("liburan", "wisata", "travel", "traveling"), listOf("pesawat", "flight"), listOf("kereta", "kai"), listOf("lari", "running", "fun run"),
        listOf("natal", "christmas", "xmas"), listOf("tahun baru", "new year", "malam tahun baru", "pergantian tahun", "malam pergantian tahun", "nye"),
        listOf("nataru", "natal dan tahun baru", "natal tahun baru"), listOf("jumat berkah", "jumberkah"), listOf("ramadan", "ramadhan", "puasa", "bukber"),
        listOf("lebaran", "idul fitri"),
        // Kota
        listOf("jakarta", "jkt"), listOf("yogyakarta", "jogja", "yogya", "jogjakarta"), listOf("bandung", "bdg"), listOf("surabaya", "sby"),
        listOf("semarang", "smg"), listOf("makassar", "mks"), listOf("tangerang", "tangsel"), listOf("bsd", "serpong"),
        // Mall
        listOf("mall", "mal", "plaza"), listOf("kota kasablanka", "kokas", "kasablanka"), listOf("grand indonesia", "gi"),
        listOf("pondok indah mall", "pim"), listOf("gandaria city", "gancit"), listOf("mall of indonesia", "moi"),
        listOf("senayan city", "sency"), listOf("paris van java", "pvj"), listOf("mall kelapa gading", "mkg", "kelapa gading"),
        listOf("tunjungan plaza", "tunjungan"), listOf("trans studio mall", "tsm"), listOf("blok m", "blokm"),
        listOf("gelora bung karno", "gbk"), listOf("festival citylink", "citylink"),
        // AI
        listOf("ai", "artificial intelligence", "kecerdasan buatan"), listOf("chatgpt", "chat gpt", "gpt"), listOf("claude", "anthropic")
    )

    /** Kata umum → contoh yang lebih khusus. Satu arah. */
    private val NARROWER: Map<String, List<String>> = mapOf(
        "kopi" to listOf("latte", "espresso", "americano", "cappuccino", "starbucks", "tomoro", "janji jiwa", "excelso", "kopken"),
        "kafe" to listOf("kopi", "coffee"),
        "teh" to listOf("matcha", "chatime", "boba"),
        "minuman" to listOf("kopi", "coffee", "teh", "tea", "boba", "jus", "juice", "matcha", "latte", "chatime", "mixue", "starbucks", "tealive"),
        "boba" to listOf("bubble tea", "chatime"),
        "makanan" to listOf(
            "restoran", "resto", "ayam", "burger", "pizza", "nasi", "mie", "ramen", "bakso", "sate", "sushi", "dimsum", "steak", "seafood",
            "donat", "roti", "kue", "cake", "dessert", "snack", "jajan", "es krim", "ice cream", "martabak", "seblak", "mcd", "mcdonald",
            "kfc", "hokben", "solaria", "richeese", "burger king", "pizza hut", "domino", "all you can eat", "ayce", "buffet", "breakfast",
            "lunch", "dinner", "gofood", "grabfood", "shopeefood"
        ),
        "restoran" to listOf("solaria", "hokben", "all you can eat", "ayce", "buffet", "steak", "sushi", "seafood"),
        "ayam" to listOf("kfc", "richeese", "geprek"),
        "burger" to listOf("whopper"),
        "pizza" to listOf("domino"),
        "mie" to listOf("ramen", "noodle", "gacoan", "indomie"),
        "es krim" to listOf("mixue"),
        "donat" to listOf("jco", "j co", "krispy kreme", "dunkin"),
        "minimarket" to listOf("alfamart", "indomaret", "alfamidi", "familymart", "family mart", "lawson", "circle k"),
        "supermarket" to listOf("hypermart", "superindo", "super indo", "transmart", "lotte mart", "ranch market", "aeon"),
        "hp" to listOf("iphone", "samsung", "galaxy", "xiaomi", "redmi", "poco", "oppo", "vivo", "realme", "infinix", "tecno"),
        "laptop" to listOf("macbook", "asus", "acer", "lenovo"),
        "elektronik" to listOf("handphone", "smartphone", "iphone", "samsung", "xiaomi", "laptop", "macbook", "tv", "kulkas", "mesin cuci", "headset", "earphone"),
        "sepatu" to listOf("sandal", "nike", "adidas", "converse", "vans", "new balance", "ortuseight", "ventela"),
        "baju" to listOf("kaos", "kemeja", "jaket", "hoodie", "dress", "celana", "outfit", "uniqlo", "zara"),
        "tas" to listOf("ransel", "backpack"),
        "skincare" to listOf("serum", "sunscreen", "moisturizer", "moisturiser", "toner", "sociolla", "wardah", "somethinc", "skintific", "body lotion"),
        "makeup" to listOf("lipstik", "lipstick", "lipcream", "cushion", "foundation", "maybelline", "sociolla"),
        "parfum" to listOf("body mist"),
        "mainan" to listOf("lego", "blind box", "pop mart", "popmart"),
        "bayi" to listOf("balita", "popok", "susu formula", "mpasi"),
        "buku" to listOf("novel", "gramedia", "periplus"),
        "bioskop" to listOf("film", "movie", "xxi", "cgv", "cinepolis", "nonton"),
        "film" to listOf("bioskop", "cinema", "xxi", "cgv", "cinepolis", "nonton"),
        "nonton" to listOf("bioskop", "film", "movie", "xxi", "cgv", "konser"),
        "konser" to listOf("fan meeting", "fanmeet", "live music", "music festival"),
        "event" to listOf("bazaar", "bazar", "festival", "pameran", "expo", "exhibition", "konser", "workshop", "pop up", "grand opening", "meet and greet"),
        "game" to listOf("steam", "playstation", "ps5", "nintendo", "mobile legends", "roblox", "epic games"),
        "liburan" to listOf("hotel", "pesawat", "staycation", "traveloka", "tiket com", "dufan", "ancol", "garuda", "airasia"),
        "hotel" to listOf("staycation", "villa", "resort"),
        "natal" to listOf("nataru"),
        "tahun baru" to listOf("nataru"),
        "nataru" to listOf("natal", "christmas", "tahun baru", "new year", "pergantian tahun"),
        "pesawat" to listOf("garuda", "airasia", "citilink", "lion air", "traveloka"),
        "kereta" to listOf("whoosh", "lrt", "mrt"),
        "ojol" to listOf("gojek", "goride", "grab", "maxim"),
        "gojek" to listOf("goride", "gocar", "gofood", "gosend"),
        "grab" to listOf("grabfood", "grabbike", "grabcar", "grabmart"),
        "ewallet" to listOf("gopay", "ovo", "shopeepay", "linkaja", "qris"),
        "ai" to listOf(
            "chatgpt", "openai", "gpt", "gemini", "claude", "anthropic", "deepseek", "grok", "llm", "copilot", "midjourney", "perplexity",
            "notebooklm", "chatbot"
        ),
        "chatgpt" to listOf("openai"),
        "openai" to listOf("chatgpt", "gpt"),
        "jakarta" to listOf("jaksel", "jakpus", "jakbar", "jaktim", "jakut", "dki"),
        "tangerang" to listOf("bsd", "serpong", "bintaro", "alam sutera", "karawaci"),
        "bali" to listOf("denpasar", "kuta", "seminyak", "canggu", "ubud")
    )

    /** Awalan katanya sering berarti lain (eventually, salesman, balikpapan, grabag), jadi harus utuh. */
    private val WHOLE_WORDS = setOf("event", "sale", "bali", "free", "drink", "ticket")

    private val SAME_BY_WORD: Map<String, List<String>> =
        HashMap<String, List<String>>().apply { SAME.forEach { group -> group.forEach { word -> put(word, group) } } }
    private val DEAL_BY_WORD: Map<String, DealKind> =
        HashMap<String, DealKind>().apply { DealKind.entries.forEach { kind -> kind.words.forEach { put(it, kind) } } }
    private val KNOWN_PHRASES: Set<String> =
        (SAME.flatten() + NARROWER.keys + NARROWER.values.flatten() + DEAL_BY_WORD.keys + TIME_WORDS).filterTo(HashSet()) { ' ' in it }
    private val MAX_PHRASE_WORDS = KNOWN_PHRASES.maxOf { phrase -> phrase.count { it == ' ' } + 1 }

    private val ONLY_MENTIONS = setOf("menyambut", "jelang", "menjelang", "sebelum", "setelah", "sesudah", "usai", "habis", "pulang")

    /** Semua sebutan acara; yang satu termasuk hasil "mendekati" untuk yang lain. */
    internal val EVENT_WORDS: Set<String> = (sameWords("event") + NARROWER.getValue("event").flatMap(::sameWords)).toSet()

    internal val SEASONS: Set<String> = listOf("natal", "tahun baru", "nataru", "ramadan", "lebaran").flatMap(::sameWords).toSet()

    private val INDEXED_WORDS: List<String> = (SAME.flatten() + NARROWER.values.flatten()).distinct().filter { it.length >= 3 }

    /**
     * Kata kunci yang ada di teks LENGKAP postingan. Kartu hanya menyimpan cuplikan atau ringkasan AI, jadi tanpa ini
     * "matcha" di akhir postingan panjang tidak akan pernah ditemukan.
     */
    fun keywordsIn(fullText: String, limit: Int = 12): List<String> {
        val haystack = " ${normalize(fullText)} "
        return INDEXED_WORDS.asSequence().filter { containsWord(haystack, it) }.take(limit).toList()
    }
}
