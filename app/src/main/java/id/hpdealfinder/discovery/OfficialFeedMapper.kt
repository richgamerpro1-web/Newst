package id.hpdealfinder.discovery

import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.SourceLink
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.intel.IntelArticle

/**
 * Mengubah entri RSS menjadi item feed. Hanya menyalin yang tertulis di sumber: besaran, tanggal, atau syarat yang
 * tidak disebut tetap kosong dan ditampilkan sebagai "belum disebutkan".
 */
object OfficialFeedMapper {
    const val NEWS_PREFIX = "berita_"
    const val DEAL_PREFIX = "resmi_"
    const val NO_AI_LABEL = "Langsung dari sumber, tanpa AI"

    /** Persen, potongan rupiah, atau beli-gratis yang tertulis di teks. Disalin apa adanya. */
    private val BENEFIT = Regex(
        "(?i)(?:(?:diskon|discount|disc\\.?|potongan|cashback|hemat|save|off)\\s*(?:hingga|sampai|s/d|up to|sebesar)?\\s*" +
            "(?:rp\\.?\\s?\\d[\\d.,]*(?:\\s?(?:rb|ribu|jt|juta|k))?|\\d{1,2}\\s?%)" +
            "|(?:hingga|up to)?\\s*\\d{1,2}\\s?%\\s*(?:off|diskon|cashback)" +
            "|(?:buy|beli)\\s*\\d+\\s*(?:get|gratis|free)\\s*\\d+)"
    )
    private val DEAL_WORDS = Regex("(?i)(?<![\\p{L}])(?:promo|promosi|diskon|discount|voucher|cashback|gratis|free gift|hadiah|giveaway|sale)(?![\\p{L}])")

    /** Hanya tanggal yang tertulis sebagai batas akhir. "Dibuka 15 Desember" bukan masa berlaku. */
    private val END_DATE = Regex(
        "(?i)(?:s/d|s\\.d\\.?|sampai(?:\\s+dengan)?|hingga|until|till|berakhir(?:\\s+pada)?|-|–|—)\\s*(?:tanggal\\s+|tgl\\.?\\s+)?" +
            "(\\d{1,2}\\s+[a-z]{3,9}(?:\\s+20\\d{2})?|\\d{1,2}/\\d{1,2}/(?:20)?\\d{2})(?![\\d%])"
    )

    internal fun endDateIn(text: String, referenceMillis: Long): String? =
        END_DATE.findAll(text).mapNotNull { PromoDateParser.normalizeToIso(it.groupValues[1], referenceMillis) }.maxOrNull()

    fun toItem(article: IntelArticle, feed: SourceFeed, mall: Mall?, tenants: TenantDirectory?, lastSeenMillis: Long): PromoItem {
        val title = article.titleOriginal.trim()
        val summary = article.summaryOriginal.trim()
        val text = "$title. $summary"
        val benefit = BENEFIT.find(text)?.value?.trim().orEmpty()
        val isArticle = feed.kind == FeedKind.NEWS ||
            (feed.kind == FeedKind.MALL_NEWS && benefit.isEmpty() && !DEAL_WORDS.containsMatchIn(text))
        val endDate = if (isArticle) null else endDateIn(text, article.publishedMillis)
        val mallName = mall?.name ?: feed.name
        val tenant = tenants?.tenants?.firstOrNull { it.name.equals(title, ignoreCase = true) }

        return PromoItem(
            id = (if (feed.kind == FeedKind.NEWS) NEWS_PREFIX else DEAL_PREFIX) + article.id.removePrefix("a_"),
            namaEvent = if (feed.kind == FeedKind.VOUCHER && !title.contains("voucher", ignoreCase = true)) "Voucher $title" else title,
            freeItem = benefit,
            ringkasan = summary.ifEmpty { emptySummary(feed.kind, title, mallName) },
            syaratKlaim = if (isArticle) emptyList() else claimSteps(feed.kind),
            namaMall = mall?.name.orEmpty(),
            kotaLokasi = "",
            kategori = when {
                isArticle -> KategoriPromo.BERITA
                feed.kind == FeedKind.EVENT -> KategoriPromo.EVENT
                else -> KategoriPromo.PROMO
            },
            effortLevel = EffortLevel.SYARAT_BELANJA,
            tanggalMulai = PromoDateParser.NOT_MENTIONED,
            tanggalBerakhir = endDate ?: PromoDateParser.NOT_MENTIONED,
            periodeTeks = endDate?.let { "Sampai $it" } ?: PromoDateParser.NOT_MENTIONED,
            kuotaInfo = "Tidak disebutkan",
            statusStok = StockStatus.BELUM_TERVERIFIKASI,
            validityStatus = if (endDate != null || isArticle) PromoValidityStatus.AKTIF else PromoValidityStatus.PERLU_VERIFIKASI,
            aiSourceLabel = NO_AI_LABEL,
            sourceLinks = listOf(SourceLink(feed.name, article.url)),
            tags = listOfNotNull(tenant?.category?.label),
            imageUrls = listOfNotNull(article.imageUrl?.takeIf { it.startsWith("https://") }),
            authorHandle = feed.name.substringBefore(" · "),
            sourceChannel = if (feed.kind == FeedKind.NEWS) "RSS_BERITA" else "RSS_RESMI",
            cachedSection = when {
                isArticle -> "BERITA"
                feed.kind == FeedKind.EVENT || feed.kind == FeedKind.MALL_NEWS -> "MALL"
                else -> "PROMO"
            },
            eventTimestampMillis = article.publishedMillis,
            isInFeed = true,
            isSaved = false,
            savedAtMillis = null,
            expiresAtMillis = null,
            updatedAtMillis = article.publishedMillis,
            mallId = mall?.id,
            sourceId = feed.id,
            lastCheckedAtMillis = lastSeenMillis
        )
    }

    private fun emptySummary(kind: FeedKind, title: String, mallName: String): String = when (kind) {
        FeedKind.VOUCHER -> "E-voucher $title diterbitkan di situs resmi $mallName. Besaran, syarat, dan masa berlakunya tidak ditulis " +
            "di feed resminya, jadi cek halaman sumber sebelum berangkat."
        FeedKind.EVENT -> "Acara ini diumumkan di situs resmi $mallName. Jadwal dan detailnya ada di halaman sumber."
        else -> "Detailnya ada di halaman sumber."
    }

    private fun claimSteps(kind: FeedKind): List<String> = when (kind) {
        FeedKind.VOUCHER -> listOf("Buka halaman voucher di situs resmi mall", "Ikuti cara klaim dan syarat yang tertulis di sana")
        else -> listOf("Cek jadwal dan ketentuannya di halaman sumber resmi")
    }
}
