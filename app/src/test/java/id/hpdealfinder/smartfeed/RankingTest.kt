package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.VerificationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mesin peringkat: tiap faktor bekerja, tidak mengarang minat, dan sumber tidak mendominasi. */
class RankingTest {
    private val engine = RecommendationEngine(testCatalog.ranking, testCatalog.regions, testCatalog.malls)
    private val features = FeatureCache(testCatalog.sources, testCatalog.malls)

    private fun rank(items: List<PromoItem>, context: FeedContext = FeedContext(), category: FeedCategory = FeedCategory.FOR_YOU) =
        engine.rank(items, features::of, category, context, NOW)

    private fun order(items: List<PromoItem>, context: FeedContext = FeedContext(), category: FeedCategory = FeedCategory.FOR_YOU) =
        rank(items, context, category).map { it.item.id }

    private val jakartaPusat = promo("jakpus", regions = listOf("jakarta-pusat"), mallId = "grand-indonesia", text = "Diskon baju")
    private val kuta = promo("kuta", regions = listOf("kuta"), mallId = "beachwalk", text = "Diskon baju")

    @Test
    fun urutanBerubahMengikutiWilayah() {
        val items = listOf(jakartaPusat, kuta)
        assertEquals("jakpus", order(items, FeedContext(regionId = "jakarta-pusat")).first())
        assertEquals("kuta", order(items, FeedContext(regionId = "badung")).first())
        assertEquals("kuta", order(items, FeedContext(regionId = "seminyak")).first())
    }

    @Test
    fun tanpaWilayahFaktorLokasiTidakDihitung() {
        val signals = rank(listOf(jakartaPusat)).single().signals
        assertNull(signals.location)
        val unknown = rank(listOf(promo("x")), FeedContext(regionId = "kuta")).single().signals
        assertTrue("lokasi yang tidak disebut tidak dianggap dekat", unknown.location!! < 0.45f)
    }

    @Test
    fun penggunaBaruTidakDiberiMinatKarangan() {
        val empty = InterestProfile.from(emptyList(), testCatalog.ranking, NOW)
        assertFalse(empty.isLearned)
        assertEquals(emptyList<String>(), empty.topInterests())
        val ranked = rank(listOf(jakartaPusat, kuta), FeedContext(profile = empty))
        ranked.forEach {
            assertNull(it.signals.interest)
            assertNull(it.signals.engagement)
            assertFalse(it.reasons.any { reason -> reason.startsWith("Mirip") || reason.startsWith("Pilihanmu") })
        }
    }

    private fun opens(count: Int, topic: DealTopic, category: FeedCategory = FeedCategory.PROMOTIONS) =
        List(count) { FeedEvent("i$it", FeedAction.OPEN, category, setOf(topic), "akun:a$it", NOW - it * HOUR) }

    @Test
    fun minatBaruDipakaiSetelahDatanyaCukup() {
        val config = testCatalog.ranking
        val few = InterestProfile.from(opens(config.minInteractionsToLearn - 1, DealTopic.ELECTRONICS), config, NOW)
        assertFalse(few.isLearned)
        val enough = InterestProfile.from(opens(config.minInteractionsToLearn, DealTopic.ELECTRONICS), config, NOW)
        assertTrue(enough.isLearned)
        assertTrue(DealTopic.ELECTRONICS.label in enough.topInterests())

        val phone = promo("hp", text = "Diskon smartphone")
        val shoes = promo("sepatu", text = "Diskon sepatu", ageHours = 0)
        assertEquals("sepatu", order(listOf(phone, shoes), FeedContext(profile = few)).first())
        assertEquals("hp", order(listOf(phone, shoes), FeedContext(profile = enough)).first())
        // Mematikan pembelajaran langsung mengembalikan urutan netral.
        val off = FeedContext(profile = enough, prefs = SmartFeedPrefs(learnFromActivity = false))
        assertEquals("sepatu", order(listOf(phone, shoes), off).first())
    }

    @Test
    fun penolakanMenurunkanYangSerupa() {
        val disliked = List(3) { FeedEvent("x$it", FeedAction.LESS_LIKE_THIS, FeedCategory.PROMOTIONS, setOf(DealTopic.FASHION), "akun:toko", NOW) }
        val profile = InterestProfile.from(opens(10, DealTopic.ELECTRONICS) + disliked, testCatalog.ranking, NOW)
        val shoes = promo("sepatu", text = "Diskon sepatu", ageHours = 0)
        val pans = promo("panci", text = "Diskon panci dan wajan", ageHours = 2)
        assertEquals("panci", order(listOf(shoes, pans), FeedContext(profile = profile)).first())
        // Sumber yang ditolak langsung turun, juga sebelum minatnya cukup data.
        val early = InterestProfile.from(disliked, testCatalog.ranking, NOW)
        assertFalse(early.isLearned)
        assertTrue(early.affinityTo("akun:toko")!! < 0.3f)
    }

    @Test
    fun pilihanPenggunaLangsungBerlaku() {
        val phone = promo("hp", text = "Diskon smartphone", ageHours = 3)
        val shoes = promo("sepatu", text = "Diskon sepatu", ageHours = 1)
        val context = FeedContext(prefs = SmartFeedPrefs(preferredTopics = setOf(DealTopic.ELECTRONICS)))
        val top = rank(listOf(phone, shoes), context).first()
        assertEquals("hp", top.item.id)
        assertTrue("Pilihanmu: Elektronik" in top.reasons)
    }

    @Test
    fun kategoriAktifMenaikkanYangPalingCocok() {
        // Keduanya makanan, tetapi yang satu memang promo makan dan yang lain giveaway berhadiah makanan.
        val food = promo("makan", text = "Diskon nasi goreng dan ayam bakar", ageHours = 5)
        val giveaway = promo("undian", text = "Giveaway voucher makan ayam bakar, follow dan tag teman", section = "GRATISAN", ageHours = 5)
        assertEquals("makan", order(listOf(giveaway, food), category = FeedCategory.FOOD).first())
        assertEquals("undian", order(listOf(giveaway, food), category = FeedCategory.GIVEAWAYS).first())
    }

    @Test
    fun yangBaruResmiDanBelumDilihatNaik() {
        val fresh = promo("baru", ageHours = 1)
        val old = promo("lama", ageHours = 90)
        assertEquals("baru", order(listOf(old, fresh)).first())

        val official = promo("resmi", handle = "@grandindo", verified = true).copy(verification = VerificationStatus.VERIFIED, lastCheckedAtMillis = NOW)
        val random = promo("acak")
        val ranked = rank(listOf(random, official))
        assertEquals("resmi", ranked.first().item.id)
        assertTrue("Sumber resmi" in ranked.first().reasons)

        val history = mapOf("baru" to ItemHistory(seenCount = 3, openedCount = 1))
        val other = promo("lain", ageHours = 8)
        assertEquals("lain", order(listOf(fresh, other), FeedContext(history = history)).first())
    }

    @Test
    fun popularitasHanyaDariAngkaYangAda() {
        val rss = promo("rss", sourceId = "resmi_moi_voucher")
        assertNull("situs resmi tidak punya angka suka", rank(listOf(rss)).single().signals.popularity)
        val liked = promo("ramai", likes = 900, ageHours = 6)
        val quiet = promo("sepi", likes = 0, ageHours = 6)
        assertEquals("ramai", order(listOf(quiet, liked)).first())
        assertNotNull(rank(listOf(liked)).single().signals.popularity)
    }

    @Test
    fun satuSumberTidakMemenuhiLayar() {
        val sameSource = List(6) { promo("s$it", handle = "@satu", title = "Promo unik nomor $it") }
        val others = List(3) { promo("o$it", ageHours = 20L + it) }
        val ids = rank(sameSource + others).map { it.item.authorHandle }
        // Tiga sumber lain cukup untuk menyelingi enam promo pertama, walau semuanya sekategori.
        val firstSix = ids.take(6)
        assertTrue("sumber yang sama berurutan: $firstSix", firstSix.zipWithNext().none { (a, b) -> a == b })
        assertEquals("tidak ada yang hilang", 9, ids.size)
    }

    @Test
    fun beritaDanPromoBercampurDiUntukmu() {
        val newsItems = List(6) { news("n$it", ageHours = 0) }
        val deals = List(4) { promo("p$it", text = "Diskon sepatu", ageHours = 12L + it) }
        val primaries = rank(newsItems + deals).map { features.of(it.item).labels.primary }
        assertTrue(primaries.toString(), primaries.take(5).any { it != FeedCategory.NEWS })
    }

    @Test
    fun laporanMenurunkanKualitas() {
        val item = promo("1", handle = "@grandindo").copy(verification = VerificationStatus.VERIFIED)
        val reported = rank(listOf(item), FeedContext(history = mapOf("1" to ItemHistory(reported = true)))).single()
        assertTrue(reported.signals.quality < 0.1f)
    }

    @Test
    fun ratusanItemSelesaiDalamSekejap() {
        val items = List(1_500) { promo("i$it", title = "Diskon barang nomor $it", likes = it, ageHours = (it % 70).toLong(), handle = "@h${it % 40}") }
        features.of(items.first())
        items.forEach { features.of(it) }
        val started = System.nanoTime()
        repeat(5) { rank(items, FeedContext(regionId = "kuta")) }
        val perRun = (System.nanoTime() - started) / 5_000_000
        assertTrue("terlalu lambat: $perRun ms", perRun < 400)
    }

    @Test
    fun konfigurasiRusakKembaliKeBawaan() {
        assertEquals(RankingConfig(), RankingConfig.parse("{bukan json"))
        assertEquals(0.5f, RankingConfig.parse("""{"weights":{"location":0.5}}""").weights.location)
    }
}
