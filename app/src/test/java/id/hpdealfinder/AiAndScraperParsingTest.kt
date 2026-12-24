package id.hpdealfinder

import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.LocalClassificationResult
import id.hpdealfinder.data.ai.PromoReader
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.notify.NotificationPolicy
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.smartfeed.ContentClassifier
import id.hpdealfinder.smartfeed.LocationScope
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import id.hpdealfinder.smartfeed.testCatalog
import id.hpdealfinder.ui.components.buildPromoShareText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiAndScraperParsingTest {

    private val router = FreeAiRouter()
    private val scraper = ThreadsScraperService(context = null)

    private val promoLocal = LocalClassificationResult(
        modelId = "semantic-instant-v1",
        isPromo = true,
        relevanceScore = 80,
        bestCapability = "BARANG_GRATIS",
        category = "FREEBIES",
        effortLevel = "GRATIS_MURNI",
        detectedCapabilities = listOf("BARANG_GRATIS"),
        validityIntent = "AKTIF"
    )

    private fun post(text: String, takenAt: Long = System.currentTimeMillis()) = RawThreadPost(
        postId = "p_${text.hashCode()}",
        author = "@promomall",
        text = text,
        postUrl = "https://www.threads.com/@promomall/post/ABC${text.hashCode().toUInt()}",
        publishedAtIso = "2026-12-20",
        sourceMethod = "test",
        takenAtMillis = takenAt
    )

    @Test
    fun parserAcceptsDirectJson() {
        val json = PromoReader.parse("""{"nama_event":"Kopi Gratis","free_item":"1 cup"}""", 1)[1]
        assertNotNull(json)
        assertEquals("Kopi Gratis", json!!.optString("nama_event"))
    }

    @Test
    fun parserUnwrapsOpenAiChoicesWithMarkdown() {
        val body = """{"choices":[{"message":{"content":"```json\n{\"nama_event\":\"Bazaar\",\"kategori\":\"Event\"}\n```"}}]}"""
        val json = PromoReader.parse(body, 1)[1]
        assertNotNull(json)
        assertEquals("Bazaar", json!!.optString("nama_event"))
    }

    @Test
    fun parserRejectsErrorObjectsAndEmptyBodies() {
        assertTrue(PromoReader.parse("""{"error":"Rate limit exceeded"}""", 1).isEmpty())
        assertTrue(PromoReader.parse("", 1).isEmpty())
        assertTrue(PromoReader.parse("maaf server sibuk", 1).isEmpty())
        assertTrue(PromoReader.parse("""{"choices":[{"message":{"content":"tidak ada promo"}}]}""", 1).isEmpty())
    }

    @Test
    fun autoQueueKeepsFirebaseLockedUntilSparkIsConfirmed() {
        // Bawaan aman: Gemini via Firebase (bisa ditagih di paket Blaze) tidak ada di antrean.
        val verified = verifiedGuard(1L)
        val lockedQueue = router.buildPriorityQueue(AiProviderId.AUTO, verified)
        assertFalse(AiProviderId.AI_9 in lockedQueue)
        assertEquals(8, lockedQueue.size)
        assertFalse(AiProviderId.AI_9 in router.buildPriorityQueue(AiProviderId.AI_9, verified))
        assertTrue(router.buildPriorityQueue(AiProviderId.AI_OFFLINE, verified).isEmpty())
        // Sebelum katalog divalidasi: harga tidak diketahui → antrean kosong (AI Offline).
        assertTrue(router.buildPriorityQueue(AiProviderId.AUTO).isEmpty())

        // Setelah pengguna memastikan paket Spark: AI-9 jadi cadangan awal yang terpisah dari Pollinations.
        val confirmed = verified.copy(firebaseNoBillingConfirmed = true)
        assertEquals(AiProviderId.AI_9, router.buildPriorityQueue(AiProviderId.AUTO, confirmed)[2])
        assertEquals(AiProviderId.AI_9, router.buildPriorityQueue(AiProviderId.AI_9, confirmed).first())
    }

    @Test
    fun offlineExtractionReadsEndDateFromText() {
        val tomorrowText = "GRATIS es kopi di Kota Kasablanka berlaku s/d 31 Desember 2099"
        val item = router.extractOfflineInstant(post(tomorrowText), promoLocal)
        assertEquals("Kota Kasablanka", item.namaMall)
        // 2099 di luar jangkauan wajar (400 hari) sehingga diabaikan
        assertEquals(PromoDateParser.NOT_MENTIONED, item.tanggalBerakhir)
    }

    @Test
    fun offlineExtractionDoesNotMarkWhileStocksLastAsSoldOut() {
        val item = router.extractOfflineInstant(post("Gratis tumbler di Grand Indonesia, berlaku sampai stok habis"), promoLocal)
        assertTrue(item.statusStok != StockStatus.HABIS)
        assertTrue(item.validityStatus != PromoValidityStatus.KEDALUWARSA)
    }

    @Test
    fun offlineExtractionMarksSoldOut() {
        val item = router.extractOfflineInstant(post("Update: voucher gratis di Margo City sudah habis ya"), promoLocal)
        assertEquals(StockStatus.HABIS, item.statusStok)
        assertEquals(PromoValidityStatus.KEDALUWARSA, item.validityStatus)
    }

    @Test
    fun officialThreadsApiPostsAreParsedWithTimestampAndMedia() {
        val body = """
            {"data":[
              {"id":"1789","text":"Promo gratis kopi di PIK Avenue","username":"kopiku",
               "permalink":"https://www.threads.net/@kopiku/post/DAbc123","timestamp":"2026-12-19T10:15:30+0000",
               "media_type":"IMAGE","media_url":"https://cdn.example.com/a.jpg"},
              {"id":"1790","text":"","username":"kosong"}
            ]}
        """.trimIndent()
        val posts = scraper.parseOfficialApiPosts(body)
        assertEquals(1, posts.size)
        val p = posts.first()
        assertEquals("@kopiku", p.author)
        assertEquals("https://www.threads.com/@kopiku/post/DAbc123", p.postUrl)
        assertEquals(1_797_675_330_000L, p.takenAtMillis)
        assertEquals(listOf("https://cdn.example.com/a.jpg"), p.imageUrls)
    }

    @Test
    fun iso8601VariantsParse() {
        val expected = 1_797_675_330_000L
        assertEquals(expected, scraper.parseIso8601ToMillis("2026-12-19T10:15:30+0000"))
        assertEquals(expected, scraper.parseIso8601ToMillis("2026-12-19T10:15:30Z"))
        assertEquals(expected, scraper.parseIso8601ToMillis("2026-12-19T17:15:30+07:00"))
        assertEquals(expected, scraper.parseIso8601ToMillis("2026-12-19T10:15:30.123Z"))
        assertEquals(expected, scraper.parseIso8601ToMillis("1797675330"))
        assertEquals(0L, scraper.parseIso8601ToMillis(""))
    }

    @Test
    fun shareTextContainsKeyInfo() {
        val item = router.extractOfflineInstant(post("Gratis donat di Paris Van Java, follow IG dulu"), promoLocal)
        val text = buildPromoShareText(item)
        assertTrue(text.contains(item.namaEvent))
        assertTrue(text.contains("Paris Van Java"))
        assertTrue(text.contains("MallHunt AI"))
    }

    /** Dari teks postingan sampai notifikasi: kota dikenali, promo habis tidak pernah dikabarkan. */
    @Test
    fun notificationsFollowRegionAndSkipSoldOut() {
        val now = System.currentTimeMillis()
        val texts = listOf(
            "Gratis es teh di Kota Kasablanka hari ini", "Gratis es teh di Paris Van Java hari ini", "Gratis es teh di Gandaria City sudah habis"
        )
        val items = texts.map { testCatalog.annotator.annotate(router.extractOfflineInstant(post(it), promoLocal), now, it).item }
        fun picked(region: String) = NotificationPolicy.select(
            items, { ContentClassifier.classify(it) }, NotificationPrefs(verifiedOnly = false, quietHours = false),
            LocationScope(testCatalog.regions, testCatalog.malls, region, null, SmartFeedPrefs()), emptySet(), emptySet(), emptyList(), now
        )
        assertEquals(listOf(items[0].id), picked("jakarta").map { it.id })
        assertEquals(2, picked("").size)
    }

    @Test
    fun placeNamesNeedWholeWords() {
        fun cityOf(text: String) = router.extractOfflineInstant(post(text), promoLocal).kotaLokasi
        assertEquals("Indonesia", cityOf("Gratis kopi, promo kembali hadir untuk pembalian barang"))
        assertEquals("Jakarta Pusat", cityOf("Gratis kopi di Jalan Medan Merdeka Barat"))
        assertEquals("Jakarta Pusat", cityOf("Gratis kopi di Medan Merdeka Selatan"))
        assertEquals("Medan", cityOf("Gratis kopi di Medan"))
        assertEquals("Bali", cityOf("Gratis kopi khusus Bali"))
        val hashtag = "Gratis kopi #promojakarta"
        val tagged = testCatalog.annotator.annotate(router.extractOfflineInstant(post(hashtag), promoLocal), System.currentTimeMillis(), hashtag).item
        assertEquals("kota di tagar dikenali saat wilayahnya ditandai", listOf("jakarta"), tagged.regionIds)
        assertEquals("Lotus bukan nama mall", "Cek Sumber", router.extractOfflineInstant(post("Gratis biskuit lotus"), promoLocal).namaMall)
    }
}
