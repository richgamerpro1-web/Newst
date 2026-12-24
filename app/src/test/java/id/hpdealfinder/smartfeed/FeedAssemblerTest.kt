package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Penyusunan feed: tanpa kembaran, sesuai wilayah, bertahap, dan tidak bergeser saat dibaca. */
class FeedAssemblerTest {
    private val assembler = FeedAssembler(testCatalog)

    private fun page(
        items: List<PromoItem>,
        identity: Any = "a",
        now: Long = NOW,
        category: FeedCategory = FeedCategory.FOR_YOU,
        sort: SortMode = SortMode.RECOMMENDED,
        revealed: RevealedPage? = null,
        touched: Int = 0,
        history: Map<String, ItemHistory> = emptyMap(),
        profile: InterestProfile = InterestProfile.EMPTY,
        tiers: Map<String, Int> = emptyMap()
    ) = assembler.arrange(
        FeedRequest(category.name, category, sort, identity, history = history, revealed = revealed, touchedSessionId = touched, profile = profile, searchTiers = tiers),
        items, now
    ) { list -> list.sortedByDescending { it.eventTimestampMillis } }

    private fun many(count: Int, prefix: String = "p", ageHours: Long = 5) =
        List(count) { promo("$prefix$it", title = "Diskon barang $prefix nomor $it", ageHours = ageHours + it) }

    // ------------------------------------------------------------------ kembaran

    @Test
    fun kontenKembarHanyaMunculSekali() {
        val official = promo("resmi", title = "Diskon akhir tahun 50 persen semua koleksi sepatu dan tas", sourceId = "resmi_pik_kabar", mallId = "pik-avenue")
        val repost = promo("ulang", title = "Diskon akhir tahun 50 persen semua koleksi sepatu dan tas", mallId = "pik-avenue", likes = 500)
        val sameUrl = promo("tautan", url = "https://www.threads.com/@x/post/1?utm_source=a")
        val sameUrlAgain = promo("tautan2", url = "https://www.threads.com/@x/post/1")
        val signature = promo("sidik1", signature = "abc", likes = 9)
        val signatureAgain = promo("sidik2", signature = "abc")
        val merged = assembler.merge(listOf(repost, official, sameUrl, sameUrlAgain, signature, signatureAgain), emptyList(), emptySet()).map { it.id }
        assertTrue("sumber resmi yang dipertahankan: $merged", "resmi" in merged && "ulang" !in merged)
        assertEquals(1, merged.count { it.startsWith("tautan") })
        assertEquals(listOf("sidik1"), merged.filter { it.startsWith("sidik") })
    }

    @Test
    fun promoMiripDiMallBerbedaTetapDua() {
        val text = "Diskon akhir tahun 50 persen semua koleksi sepatu dan tas"
        val a = promo("a", title = text, mallId = "pik-avenue", regions = listOf("jakarta-utara"))
        val b = promo("b", title = text, mallId = "beachwalk", regions = listOf("kuta"))
        assertEquals(2, assembler.merge(listOf(a, b), emptyList(), emptySet()).size)
    }

    @Test
    fun beritaTersimpanIkutDitandai() {
        val merged = assembler.merge(listOf(promo("p")), listOf(news("n")), setOf("n"))
        assertEquals(setOf("p", "n"), merged.map { it.id }.toSet())
        assertTrue(merged.first { it.id == "n" }.isSaved)
    }

    // ------------------------------------------------------------------ saringan

    private fun eligible(items: List<PromoItem>, region: String, prefs: SmartFeedPrefs = SmartFeedPrefs(), history: Map<String, ItemHistory> = emptyMap()) =
        assembler.eligible(items, region, null, prefs, history, NOW).map { it.id }

    @Test
    fun wilayahMenyaringPromoTetapiBukanYangNasional() {
        val items = listOf(
            promo("jkt", regions = listOf("jakarta-pusat")), promo("kuta", regions = listOf("kuta")),
            promo("dps", regions = listOf("denpasar")), promo("nasional", regions = listOf("nasional")), promo("tanpa")
        )
        assertEquals(listOf("jkt", "nasional", "tanpa"), eligible(items, "jakarta"))
        assertEquals(listOf("kuta", "nasional", "tanpa"), eligible(items, "badung", SmartFeedPrefs(radius = LocationRadius.REGION_ONLY)))
        assertTrue("dps" !in eligible(items, "badung", SmartFeedPrefs(radius = LocationRadius.REGION_ONLY)))
        assertTrue("Denpasar 25 km dari Badung", "dps" in eligible(items, "kuta", SmartFeedPrefs(radius = LocationRadius.KM_25)))
        assertEquals(listOf("kuta", "nasional"), eligible(items, "kuta", SmartFeedPrefs(radius = LocationRadius.REGION_ONLY, showUnknownLocation = false)))
        assertEquals(items.map { it.id }, eligible(items, ""))
        assertEquals(items.map { it.id }, eligible(items, "kuta", SmartFeedPrefs(radius = LocationRadius.ALL)))
    }

    @Test
    fun yangBerakhirDanDisembunyikanHilang() {
        val items = listOf(
            promo("aktif", end = "2026-12-31"), promo("lewat", end = "2026-12-23"), promo("hariini", end = "2026-12-24"),
            promo("sembunyi"), promo("ditutup").copy(validityStatus = PromoValidityStatus.KEDALUWARSA)
        )
        assertEquals(listOf("aktif", "hariini"), eligible(items, "", history = mapOf("sembunyi" to ItemHistory(hidden = true))))
    }

    @Test
    fun kategoriYangDibisukanHilangDariUntukmuSaja() {
        val items = listOf(news("n"), promo("p", text = "Diskon sepatu"))
        assertEquals(listOf("p"), assembler.inCategory(items, FeedCategory.FOR_YOU, setOf(FeedCategory.NEWS)).map { it.id })
        assertEquals(listOf("n"), assembler.inCategory(items, FeedCategory.NEWS, setOf(FeedCategory.NEWS)).map { it.id })
    }

    // ------------------------------------------------------------------ pagination

    @Test
    fun halamanDibukaBertahapTanpaPengulangan() {
        val items = many(55)
        val first = page(items)
        assertEquals(assembler.pageSize, first.visible.size)
        assertEquals(55, first.items.size)
        val second = page(items, revealed = RevealedPage(first.sessionId, 40), touched = first.sessionId)
        assertEquals("halaman pertama tidak berubah", first.visible, second.visible.take(first.visible.size))
        val all = page(items, revealed = RevealedPage(first.sessionId, 60), touched = first.sessionId)
        assertEquals(55, all.visible.map { it.id }.toSet().size)
        val otherSession = page(items, identity = "b", revealed = RevealedPage(first.sessionId, 60))
        assertEquals("saringan baru mulai lagi dari satu halaman", assembler.pageSize, otherSession.visible.size)
    }

    @Test
    fun kontenBaruTidakMenggeserYangSedangDibaca() {
        val items = many(30)
        val first = page(items)
        val touched = first.sessionId
        val fresh = promo("barusekali", title = "Diskon kilat hari ini saja", ageHours = 0)
        val after = page(items + fresh, touched = touched)
        assertEquals(first.sessionId, after.sessionId)
        assertEquals("yang terlihat tetap", first.visible.map { it.id }, after.visible.map { it.id })
        assertEquals(1, after.freshCount)
        assertTrue("tetap bisa ditemukan di bawah", after.items.any { it.id == "barusekali" })

        val restarted = page(items + fresh, identity = "disegarkan", touched = touched)
        assertNotEquals(first.sessionId, restarted.sessionId)
        assertEquals("barusekali", restarted.visible.first().id)
        assertEquals(0, restarted.freshCount)
    }

    @Test
    fun sebelumDigulirKontenBaruLangsungMasuk() {
        val items = many(30)
        page(items)
        val fresh = promo("barusekali", title = "Diskon kilat hari ini saja", ageHours = 0)
        assertEquals("barusekali", page(items + fresh).visible.first().id)
        // Setelah masa tenang lewat, urutannya dikunci walau belum disentuh.
        val later = page(items + fresh + promo("lebihbaru", title = "Obral terbaru", ageHours = 0), now = NOW + 120_000)
        assertEquals("barusekali", later.visible.first().id)
        assertEquals(1, later.freshCount)
    }

    @Test
    fun yangHilangTidakMeninggalkanLubang() {
        val items = many(30)
        val first = page(items)
        val removed = first.visible[3].id
        val after = page(items.filterNot { it.id == removed }, touched = first.sessionId)
        assertEquals(assembler.pageSize, after.visible.size)
        assertEquals(first.visible.map { it.id } - removed, after.visible.map { it.id }.take(assembler.pageSize - 1))
    }

    @Test
    fun riwayatBaruTidakMengacakFeedYangTerbuka() {
        val items = many(30)
        val first = page(items)
        val seen = first.visible.associate { it.id to ItemHistory(seenCount = 5) }
        assertEquals(first.visible.map { it.id }, page(items, history = seen, touched = first.sessionId).visible.map { it.id })
        val nextVisit = page(items, identity = "kunjungan berikutnya", history = seen)
        assertTrue("yang sudah dilihat turun", nextVisit.visible.take(10).none { it.id in seen })
    }

    @Test
    fun yangHabisSelaluPalingBawah() {
        val soldOut = promo("habis", ageHours = 0, stock = StockStatus.HABIS)
        assertEquals("habis", page(many(5) + soldOut).items.last().id)
    }

    @Test
    fun urutanPilihanPenggunaDihormati() {
        val newest = page(many(10), sort = SortMode.NEWEST)
        assertEquals(newest.items.sortedByDescending { it.eventTimestampMillis }, newest.items)
        assertTrue("alasan hanya untuk peringkat Untukmu", newest.reasons.isEmpty())
    }

    @Test
    fun yangPersisDicariDiAtasYangCumaMirip() {
        val items = many(10)
        val ranked = page(items).items.map { it.id }
        val tiers = ranked.mapIndexed { i, id -> id to if (i >= 7) 0 else 1 }.toMap()
        val found = page(items, identity = "cari", tiers = tiers).items.map { it.id }
        assertEquals("urutan Relevan tetap dipakai di tiap tingkat", ranked.drop(7) + ranked.take(7), found)
    }

    @Test
    fun alasanHanyaUntukYangTampil() {
        val page = page(many(40, ageHours = 0))
        assertTrue(page.reasons.isNotEmpty())
        assertTrue(page.reasons.keys.all { id -> page.visible.any { it.id == id } })
    }
}
