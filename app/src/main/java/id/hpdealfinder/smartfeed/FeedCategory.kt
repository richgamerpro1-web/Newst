package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.discovery.TenantCategory
import id.hpdealfinder.ui.swipe.SwipeDeckMath
import java.util.Locale

/** Filter di atas feed. Satu item bisa masuk beberapa kategori, mis. voucher kopi = Voucher dan Makanan. */
enum class FeedCategory(val label: String) {
    FOR_YOU("For You"),
    NEWS("Berita"),
    SHOPPING("Belanja"),
    PROMOTIONS("Promo"),
    MALL("Mall"),
    FOOD("Makanan"),
    FREEBIES("Gratis"),
    GIVEAWAYS("Giveaway"),
    VOUCHERS("Voucher"),
    FLASH_SALES("Flash Sale");

    companion object {
        /** Kategori isi yang bisa disukai atau dibisukan (For You adalah gabungan semuanya). */
        val CONTENT: List<FeedCategory> = entries - FOR_YOU

        fun fromName(name: String?): FeedCategory? = entries.firstOrNull { it.name == name }
    }
}

/** Jenis barang, dipakai untuk minat pengguna dan tab Belanja. */
enum class DealTopic(val label: String) {
    ELECTRONICS("Elektronik"),
    FASHION("Fashion"),
    BEAUTY("Kecantikan"),
    FOOD("Makanan & minuman"),
    GROCERY("Belanja harian"),
    HOME("Rumah & hobi"),
    KIDS("Anak & keluarga"),
    ENTERTAINMENT("Hiburan & event"),
    TECH("AI & teknologi");

    companion object {
        fun fromName(name: String?): DealTopic? = entries.firstOrNull { it.name == name }
    }
}

data class ContentLabels(val primary: FeedCategory, val categories: Set<FeedCategory>, val topics: Set<DealTopic>)

/**
 * Menentukan kategori dari isi yang benar-benar ada di postingan. Aturan tab lama (cachedSection dan deteksi makanan)
 * dipakai ulang supaya Mall, Promo, Makan, dan Gratisan tetap berisi hal yang sama seperti sebelumnya.
 */
object ContentClassifier {
    private fun words(vararg list: String) =
        Regex("(?<![\\p{L}\\p{N}])(?:${list.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }})(?![\\p{L}\\p{N}])")

    private val GIVEAWAY = words("giveaway", "give away", "undian", "raffle", "lucky draw", "lucky dip", "spin wheel", "menangkan", "kuis berhadiah")
    private val VOUCHER = words(
        "voucher", "e-voucher", "evoucher", "vocer", "kupon", "coupon", "cashback", "cash back", "kode promo", "promo code", "kode voucher"
    )
    private val FLASH = words(
        "flash sale", "flashsale", "flash deal", "flash deals", "promo kilat", "midnight sale", "hari ini saja", "hanya hari ini",
        "khusus hari ini", "today only", "one day only"
    )
    private val DISCOUNT = words(
        "promo", "promosi", "diskon", "disc", "discount", "sale", "potongan", "hemat", "b1g1", "buy 1 get 1",
        "beli 1 gratis 1", "harga spesial", "special price", "tebus murah", "clearance", "cuci gudang"
    )
    private val TOPICS = listOf(
        DealTopic.ELECTRONICS to words(
            "elektronik", "electronic", "electronics", "gadget", "hp", "smartphone", "laptop", "tablet", "tv", "smart tv", "headphone",
            "earphone", "tws", "kamera", "camera", "smartwatch", "powerbank", "charger", "samsung", "iphone", "xiaomi", "oppo", "vivo",
            "ibox", "erafone", "electronic city", "hartono", "gaming", "monitor", "printer", "kulkas", "ac", "mesin cuci"
        ),
        DealTopic.FASHION to words(
            "fashion", "baju", "kaos", "kemeja", "celana", "jaket", "dress", "gaun", "sepatu", "sneakers", "sandal", "tas", "dompet", "topi",
            "hijab", "gamis", "batik", "jeans", "outfit", "ootd", "uniqlo", "h&m", "zara", "cotton on", "nike", "adidas", "puma", "crocs",
            "payless", "matahari", "sogo", "jam tangan", "aksesoris", "koleksi terbaru"
        ),
        DealTopic.BEAUTY to words(
            "skincare", "skin care", "makeup", "make up", "kosmetik", "beauty", "kecantikan", "parfum", "perfume", "sunscreen", "serum",
            "lipstik", "lip tint", "lipcream", "facial", "salon", "haircut", "sociolla", "watsons", "guardian", "sephora", "body lotion", "masker wajah"
        ),
        DealTopic.GROCERY to words(
            "alfamart", "indomaret", "alfamidi", "supermarket", "hypermart", "superindo", "transmart", "sembako", "minyak goreng", "deterjen",
            "belanja bulanan", "kebutuhan rumah", "popok", "susu"
        ),
        DealTopic.HOME to words(
            "furniture", "perabot", "dekorasi", "miniso", "ikea", "informa", "azko", "ace hardware", "peralatan rumah", "kasur", "sprei",
            "buku", "gramedia", "alat tulis", "mainan koleksi", "figur"
        ),
        DealTopic.KIDS to words("anak", "kids", "bayi", "baby", "mainan", "toys", "playground", "keluarga", "family", "timezone", "kidzania"),
        DealTopic.ENTERTAINMENT to words(
            "konser", "concert", "festival", "bioskop", "cinema", "xxi", "cgv", "cinepolis", "film", "movie", "pameran", "exhibition",
            "live music", "meet and greet", "meet & greet", "bazaar", "bazar", "pop up", "pop-up", "tiket", "wahana", "event"
        )
    )

    fun classify(item: PromoItem, extraTopic: DealTopic? = null): ContentLabels {
        val text = "${item.namaEvent} ${item.freeItem} ${item.ringkasan} ${item.tags.joinToString(" ")}".lowercase(Locale.ROOT)
        if (item.kategori == KategoriPromo.BERITA || item.cachedSection == "BERITA") {
            // Kabar dari situs mall juga muncul di filter Mall.
            val categories = if (item.mallId != null) setOf(FeedCategory.NEWS, FeedCategory.MALL) else setOf(FeedCategory.NEWS)
            return ContentLabels(FeedCategory.NEWS, categories, emptySet())
        }
        if (item.cachedSection == "AI") return ContentLabels(FeedCategory.FOR_YOU, emptySet(), setOf(DealTopic.TECH))

        // Voucher resmi hanya menulis nama tenantnya; jenisnya diketahui dari direktori mall, bukan ditebak.
        val tenantTopics = item.tags.mapNotNull(TENANT_TOPICS::get)
        val isFood = SwipeDeckMath.isFoodDeal(item) || DealTopic.FOOD in tenantTopics
        val topics = buildSet {
            if (isFood) add(DealTopic.FOOD)
            addAll(tenantTopics)
            extraTopic?.let(::add)
            TOPICS.forEach { (topic, regex) -> if (regex.containsMatchIn(text)) add(topic) }
        }
        if (item.cachedSection == "SOSIAL") return ContentLabels(FeedCategory.FOR_YOU, emptySet(), topics)

        val categories = buildSet {
            when (item.cachedSection) {
                "MALL" -> add(FeedCategory.MALL)
                "PROMO" -> add(FeedCategory.PROMOTIONS)
                "GRATISAN" -> add(FeedCategory.FREEBIES)
            }
            // Judul berita tentang promo tetap ada di tab promonya, dan juga muncul di filter Berita.
            if (item.sourceChannel == NewsFeed.CHANNEL) add(FeedCategory.NEWS)
            if (item.mallId != null) add(FeedCategory.MALL)
            if (isFood) add(FeedCategory.FOOD)
            if (item.kategori == KategoriPromo.GIVEAWAY || GIVEAWAY.containsMatchIn(text)) add(FeedCategory.GIVEAWAYS)
            if (VOUCHER.containsMatchIn(text)) add(FeedCategory.VOUCHERS)
            if (FLASH.containsMatchIn(text)) add(FeedCategory.FLASH_SALES)
            if (DISCOUNT.containsMatchIn(text)) add(FeedCategory.PROMOTIONS)
            val isDeal = FeedCategory.PROMOTIONS in this || FeedCategory.VOUCHERS in this
            if (isDeal && topics.any { it in SHOPPING_TOPICS }) add(FeedCategory.SHOPPING)
        }
        return ContentLabels(primaryOf(categories), categories, topics)
    }

    /** Yang paling khusus menang, supaya keragaman feed dihitung dari jenis yang benar-benar terasa berbeda. */
    private fun primaryOf(categories: Set<FeedCategory>): FeedCategory = PRIORITY.firstOrNull { it in categories } ?: FeedCategory.FOR_YOU

    private val TENANT_TOPICS: Map<String, DealTopic> = mapOf(
        TenantCategory.FOOD to DealTopic.FOOD,
        TenantCategory.FASHION to DealTopic.FASHION,
        TenantCategory.SPORTS to DealTopic.FASHION,
        TenantCategory.BEAUTY to DealTopic.BEAUTY,
        TenantCategory.ELECTRONICS to DealTopic.ELECTRONICS,
        TenantCategory.KIDS to DealTopic.KIDS,
        TenantCategory.ENTERTAINMENT to DealTopic.ENTERTAINMENT,
        TenantCategory.HOME to DealTopic.HOME,
        TenantCategory.GROCERY to DealTopic.GROCERY
    ).mapKeys { it.key.label }

    private val SHOPPING_TOPICS = setOf(
        DealTopic.ELECTRONICS, DealTopic.FASHION, DealTopic.BEAUTY, DealTopic.GROCERY, DealTopic.HOME, DealTopic.KIDS
    )
    private val PRIORITY = listOf(
        FeedCategory.NEWS, FeedCategory.FLASH_SALES, FeedCategory.GIVEAWAYS, FeedCategory.VOUCHERS, FeedCategory.FOOD,
        FeedCategory.SHOPPING, FeedCategory.FREEBIES, FeedCategory.PROMOTIONS, FeedCategory.MALL
    )
}
