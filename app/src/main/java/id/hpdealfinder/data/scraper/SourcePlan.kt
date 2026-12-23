package id.hpdealfinder.data.scraper

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.SyncFocus
import id.hpdealfinder.data.search.DealKind
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.data.search.SearchQuery
import java.util.Calendar
import java.util.Locale

/** Seberapa luas satu sinkronisasi mengambil data. */
enum class SyncDepth {
    /** Tombol Sync, pertama kali dibuka, pencarian, dan sinkron per jam. */
    FULL,

    /** Pembaruan diam-diam tiap puluhan detik: sedikit halaman, bergiliran. Satu halaman Threads sekitar 130 KB. */
    LIGHT
}

/**
 * Halaman mana saja yang dibuka pada satu sinkronisasi.
 *
 * Pencarian publik Threads tidak punya urutan "terbaru", jadi yang menentukan kesegaran adalah kata yang dicari.
 * Diukur 22 Desember 2026: kata tunggal ("giveaway", "voucher", "kfc") hampir seluruhnya berisi postingan berumur
 * beberapa hari, sedangkan "promo kopi" atau "promo mall" kebanyakan berisi postingan berbulan-bulan lalu. Untuk barang
 * dan kota, "promo X" dan "diskon X" paling banyak menemukan penawaran baru; "X hari ini" hampir selalu kosong.
 */
data class SourcePlan(
    val searches: List<String>,
    val handles: List<String>,
    val news: List<String>,
    val depth: SyncDepth = SyncDepth.FULL,
    /** Halaman akun pengguna sendiri; hanya dibuka bila sedang masuk Threads. */
    val personalPages: List<String> = emptyList(),
    /** Alamat umpan katalog promo; semuanya promo Indonesia yang baru terbit. */
    val catalogs: List<String> = emptyList()
) {
    companion object {
        private const val FULL_TOPICS = 7
        private const val FULL_HANDLES = 6
        private const val LIGHT_TOPICS = 2
        private const val LIGHT_HANDLES = 1
        private const val MAX_KEYWORD_SEARCHES = 4
        private const val MAX_ALTERNATIVES = 3

        /** Diurutkan supaya yang berdekatan berbeda jenis: tiap giliran tetap bercampur. */
        private val DEAL_TOPICS = listOf(
            "giveaway", "promo", "kfc", "voucher", "grand opening", "buy 1 get 1", "cashback", "freebies", "promo alfamart", "flash sale",
            "gratis", "mcd", "bazaar", "promo hari ini", "kuliner", "bagi bagi", "konser", "indomaret", "b1g1", "pop up store", "beli 1 gratis 1"
        )
        private val PERSONAL_PAGES = listOf("PERSONAL_FEED", "FOLLOWING", "MY_PROFILE")
        private val AI_TOPICS = listOf("ai", "chatgpt", "gemini", "claude", "openai")

        private const val DEAL_NEWS = "promo (alfamart OR indomaret OR mall OR kopi OR restoran) when:2d"
        private const val AI_NEWS = "(ChatGPT OR Gemini OR Claude OR \"kecerdasan buatan\") when:1d"
        private const val FOOD_NEWS = "promo (kopi OR restoran OR makanan OR kuliner) when:3d"
        private const val ANY_EVENT = "(event OR acara OR festival OR bazar OR konser OR pameran)"
        private val FOOD_CATALOGS = listOf("restoran", "kopi")

        /** Sinkron biasa. [round] naik satu tiap sinkron supaya topik dan akun bergiliran tanpa ada yang terlewat. */
        fun general(focus: SyncFocus?, depth: SyncDepth, handles: List<String>, round: Long, nowMillis: Long): SourcePlan {
            val deals = listOf("promo ${monthName(nowMillis)}") + seasonal(nowMillis) + DEAL_TOPICS
            if (depth == SyncDepth.LIGHT) {
                val topics = focus?.let { rotate(it.queries, round, LIGHT_TOPICS) }
                    ?: (rotate(deals, round, 1) + rotate(AI_TOPICS, round, 1))
                return SourcePlan(
                    topics, rotate(handles, round, LIGHT_HANDLES), news = emptyList(), depth = depth,
                    personalPages = if (focus == null) rotate(PERSONAL_PAGES, round, 1) else emptyList()
                )
            }
            val general = rotate(deals, round, FULL_TOPICS) + rotate(AI_TOPICS, round, 2)
            return when (focus) {
                null -> SourcePlan(
                    searches = (general + SyncFocus.entries.flatMap { rotate(it.queries, round, 1) }).distinct(),
                    handles = rotate(handles, round, FULL_HANDLES),
                    news = listOf(DEAL_NEWS, AI_NEWS),
                    personalPages = PERSONAL_PAGES,
                    catalogs = listOf(PromoCatalog.latest(), PromoCatalog.latest(page = 2))
                )
                SyncFocus.FOOD -> SourcePlan(
                    searches = (focus.queries + rotate(deals, round, 2)).distinct(),
                    handles = rotate(handles, round, FULL_HANDLES),
                    news = listOf(FOOD_NEWS),
                    catalogs = FOOD_CATALOGS.map(PromoCatalog::search)
                )
                SyncFocus.CLAUDE_REFERRAL -> SourcePlan(focus.queries, handles = emptyList(), news = emptyList())
            }
        }

        /** Mencari sesuatu: kata pengguna, kata khususnya saja, lalu variasi yang paling banyak menemukan penawaran baru. */
        fun forKeyword(query: SearchQuery, depth: SyncDepth): SourcePlan {
            val options = query.alternatives
            if (options.size > 1) {
                // "Sepatu atau tas": cari dua-duanya, bukan postingan yang memuat keduanya.
                val plans = options.take(MAX_ALTERNATIVES).map { forKeyword(PromoSearch.parse(it), depth) }
                val perPlan = maxOf(1, MAX_KEYWORD_SEARCHES / plans.size)
                return SourcePlan(
                    searches = plans.flatMap { it.searches.take(perPlan) }.distinct(),
                    handles = (plans.flatMap { it.handles } + OfficialAccounts.matching(query)).distinct(),
                    news = plans.flatMap { it.news }.distinct().take(MAX_ALTERNATIVES),
                    depth = depth,
                    catalogs = plans.flatMap { it.catalogs }.distinct()
                )
            }
            if (query.isNewsOnly) return SourcePlan(searches = emptyList(), handles = emptyList(), news = listOf(DEAL_NEWS, AI_NEWS), depth = depth)
            val accounts = OfficialAccounts.matching(query)
            val searches = searchesFor(query)
            return if (depth == SyncDepth.LIGHT) {
                SourcePlan(searches.take(1), accounts.take(1), news = emptyList(), depth = depth)
            } else {
                SourcePlan(searches.take(MAX_KEYWORD_SEARCHES), accounts, newsFor(query), catalogs = catalogsFor(query))
            }
        }

        private fun searchesFor(query: SearchQuery): List<String> {
            val typed = query.keywords.take(80)
            val specific = query.specificText
            val subject = query.subjectText
            val place = query.placeText
            val more = when {
                // "promo", "diskon", "gratis" saja: tambah kata yang isinya memang selalu baru.
                specific.isEmpty() -> if (query.deals.isEmpty()) emptyList() else listOf("promo hari ini", "giveaway", "voucher")
                query.isAiTopic -> listOf(specific)
                query.isEventTopic -> listOf(specific) + if (place.isEmpty()) emptyList() else listOf("event $place", "weekend $place")
                query.isPlaceOnly -> listOf("promo $place", "diskon $place", "event $place")
                place.isNotEmpty() -> listOf(specific, "promo $subject", "promo $place")
                else -> listOf(specific, "promo $specific", "diskon $specific")
            }
            return (listOf(typed) + more).filter { it.isNotEmpty() }.map { it.lowercase(Locale.ROOT) }.distinct()
        }

        private fun newsFor(query: SearchQuery): List<String> {
            val specific = query.specificText
            val place = query.placeText
            return when {
                specific.isEmpty() -> if (query.deals.isEmpty()) emptyList() else listOf(DEAL_NEWS)
                query.isAiTopic -> listOf("$specific when:3d")
                query.isEventTopic -> listOf("$specific when:7d") + if (place.isEmpty()) emptyList() else listOf("$ANY_EVENT $place when:7d")
                query.isPlaceOnly -> listOf("(promo OR diskon OR gratis OR event OR bazar) $place when:7d")
                else -> listOf("$specific (promo OR diskon OR gratis) when:7d")
            }
        }

        /** Katalog jarang menulis nama kota, jadi "kopi bandung" cukup dicari sebagai "kopi"; kotanya disaring di HP. */
        private fun catalogsFor(query: SearchQuery): List<String> {
            val words = when {
                query.isAiTopic || query.isEmpty || (query.terms.isEmpty() && query.deals.isEmpty()) -> return emptyList()
                // Bazar di kota itu mungkin sedang tidak ada; acara lainnya tetap berguna.
                query.isEventTopic -> return listOf(query.specificText, "event ${query.placeText}".trim()).distinct().map(PromoCatalog::search)
                query.isPlaceOnly -> query.specificText
                query.terms.isNotEmpty() -> query.subjectText
                query.deals.all { it == DealKind.ANY || it == DealKind.DISCOUNT } -> return listOf(PromoCatalog.latest(), PromoCatalog.latest(page = 2))
                else -> query.keywords
            }
            return listOf(PromoCatalog.search(words))
        }

        /** [count] butir berurutan mulai dari giliran ke-[round]; giliran berikutnya melanjutkan dari situ. */
        internal fun rotate(items: List<String>, round: Long, count: Int): List<String> {
            if (items.size <= count) return items
            val start = (round.mod(items.size.toLong()) * count).mod(items.size.toLong()).toInt()
            return List(count) { items[(start + it) % items.size] }
        }

        private fun monthIndex(nowMillis: Long): Int =
            Calendar.getInstance(MallHuntConstants.WIB_TIME_ZONE, Locale.US).apply { timeInMillis = nowMillis }.get(Calendar.MONTH)

        private fun monthName(nowMillis: Long): String = listOf(
            "januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus", "september", "oktober", "november", "desember"
        )[monthIndex(nowMillis)]

        private fun seasonal(nowMillis: Long): List<String> = when (monthIndex(nowMillis)) {
            Calendar.DECEMBER -> listOf("promo natal")
            Calendar.AUGUST -> listOf("promo kemerdekaan")
            else -> emptyList()
        }
    }
}
