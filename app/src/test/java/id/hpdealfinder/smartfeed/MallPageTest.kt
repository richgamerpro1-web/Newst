package id.hpdealfinder.smartfeed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.activity.ComponentActivity
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.MallBrowser
import id.hpdealfinder.discovery.MallSection
import id.hpdealfinder.discovery.SmartCatalog
import id.hpdealfinder.location.RegionCatalog
import id.hpdealfinder.ui.mall.MallSheetBody
import id.hpdealfinder.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xhdpi")
class MallPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun reach(region: String, prefs: SmartFeedPrefs = SmartFeedPrefs(), counts: Map<String, Int> = emptyMap()) =
        MallBrowser.inReach(testCatalog, region, null, prefs, counts).map { it.mall.id }

    @Test
    fun mallsFollowTheRegionAndTheRadius() {
        val onlyKuta = reach("kuta", SmartFeedPrefs(radius = LocationRadius.REGION_ONLY))
        assertTrue("beachwalk" in onlyKuta && "discovery-mall-bali" in onlyKuta)
        assertTrue("hanya mall di Kuta", onlyKuta.all { testCatalog.malls[it]!!.regionId == "kuta" })

        val aroundKuta = reach("kuta", SmartFeedPrefs(radius = LocationRadius.KM_25))
        assertTrue("mall Denpasar terjangkau", "living-world-denpasar" in aroundKuta)
        assertTrue("tetapi mall Kuta lebih dulu", aroundKuta.indexOf("living-world-denpasar") > aroundKuta.indexOf("beachwalk"))
        assertFalse("grand-indonesia" in aroundKuta)
        assertEquals("denpasar", testCatalog.malls["living-world-denpasar"]!!.regionId)

        val jakarta = reach("jakarta", SmartFeedPrefs(radius = LocationRadius.REGION_ONLY))
        assertTrue(listOf("grand-indonesia", "plaza-indonesia", "central-park", "kota-kasablanka").all { it in jakarta })
        assertTrue(jakarta.none { testCatalog.regions.isWithin(testCatalog.malls[it]!!.regionId, "bali") })

        assertEquals("tanpa wilayah semuanya tampil", testCatalog.malls.malls.size, reach("").size)
        fun listed(region: String) = MallBrowser.search(testCatalog, "", region, emptyMap()).map { it.mall.id }
        assertEquals("semua mall tetap ada di daftar", reach("").toSet(), listed("seminyak").toSet())
        assertEquals("mall Badung ditulis dulu untuk pengguna di Badung", "badung", testCatalog.regions[testCatalog.malls[listed("seminyak").first()]!!.regionId]!!.group)
        assertEquals("yang punya info didahulukan", "kota-kasablanka", reach("jakarta", counts = mapOf("kota-kasablanka" to 2)).first())
    }

    @Test
    fun onlyCurrentOffersAreListed() {
        val items = listOf(
            promo("aktif", mallId = "beachwalk", ageHours = 5),
            promo("baru", mallId = "beachwalk", ageHours = 1),
            promo("lewat", mallId = "beachwalk", end = "2026-12-20"),
            promo("habis", mallId = "beachwalk", stock = StockStatus.HABIS),
            promo("disembunyikan", mallId = "beachwalk"),
            promo("tanpa-mall"),
            news("kabar").copy(mallId = "beachwalk")
        )
        val offers = MallBrowser.offersByMall(items, hidden = setOf("disembunyikan"), nowMillis = NOW)
        assertEquals(setOf("beachwalk"), offers.keys)
        assertEquals(setOf("aktif", "baru", "kabar"), offers.getValue("beachwalk").map { it.id }.toSet())
    }

    @Test
    fun offersAreSortedIntoTheRightSections() {
        fun sections(item: PromoItem) = MallBrowser.sectionsOf(item)
        assertEquals(setOf(MallSection.EVENTS), sections(news("n").copy(mallId = "beachwalk")))
        assertEquals(setOf(MallSection.EVENTS), sections(promo("e", "Konser malam tahun baru", kategori = KategoriPromo.EVENT, section = "MALL")))
        assertTrue(MallSection.GIVEAWAYS in sections(promo("g", "Giveaway tiket", kategori = KategoriPromo.GIVEAWAY, section = "GRATISAN")))
        val coffee = sections(promo("k", "Voucher kopi susu", section = "MALL"))
        assertTrue("$coffee", MallSection.FOOD in coffee && MallSection.PROMOS in coffee)
        assertTrue(MallSection.FREEBIES in sections(promo("s", "Sampel serum gratis", section = "GRATISAN")))
    }

    private var openMall by mutableStateOf<String?>(null)
    private val links = mutableListOf<String>()
    private var opened: Pair<String, List<String>>? = null

    private fun show(offers: Map<String, List<PromoItem>> = emptyMap()) = compose.setContent {
        MallHuntTheme {
            MallSheetBody(testCatalog, offers, openMall, "", NOW, onSelect = { openMall = it }, onOpenOffer = { item, all -> opened = item.id to all.map { it.id } }, onOpenLink = { links += it })
        }
    }

    private fun shown(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun press(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    @Test
    fun searchOpensAMallAndBackReturnsToTheList() {
        show()
        compose.onNodeWithTag("search_bar_input").performTextInput("beach")
        compose.waitForIdle()
        assertFalse(shown("mall_item_grand-indonesia"))
        press("mall_item_beachwalk")
        compose.onNodeWithTag("mall_name").assertTextContains("Beachwalk", substring = true)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertNull("kembali ke daftar", openMall)
        assertTrue(shown("mall_list"))
    }

    @Test
    fun offersOpenWithTheirNeighborsAndKeepTheirStatus() {
        openMall = "beachwalk"
        val offers = listOf(promo("a", "Diskon tas", mallId = "beachwalk"), promo("b", "Diskon topi", mallId = "beachwalk", end = "2026-12-31"))
        show(mapOf("beachwalk" to offers))
        compose.onNodeWithText("Tanggal berakhir tidak disebutkan").assertExists()
        compose.onNodeWithText("Sampai 2026-12-31").assertExists()
        assertEquals("belum terverifikasi tidak disebut resmi", 2, compose.onAllNodesWithTag("verification_UNVERIFIED", useUnmergedTree = true).fetchSemanticsNodes().size)
        press("mall_offer_b")
        assertEquals("b" to listOf("a", "b"), opened)
    }

    @Test
    fun tenantsCanBeFilteredAndMissingDataIsAdmitted() {
        openMall = "mal-bali-galeria"
        show()
        // Tanpa promo, daftar tenant yang langsung terbuka.
        press("tenant_category_FOOD")
        compose.onNodeWithTag("search_bar_input").performTextInput("a")
        compose.waitForIdle()
        assertTrue(shown("tenant"))
        assertFalse("adidas bukan tempat makan", compose.onAllNodesWithTag("tenant").fetchSemanticsNodes().any { "Adidas" in it.config.toString() })

        press("mall_section_PROMOS")
        assertTrue(shown("mall_no_offers"))
        compose.onNodeWithText("Lihat di situs resmi").performClick()
        assertTrue(links.last().startsWith("https://www.malbaligaleria.co.id/"))

        openMall = "grand-indonesia"
        compose.waitForIdle()
        press("mall_section_TENANTS")
        assertTrue("tidak mengarang tenant", shown("mall_no_tenants"))
        compose.onNodeWithTag("mall_address_source").assertTextContains("Alamat dari situs resmi")
    }

    /** Mall baru cukup ditulis di berkas data; kode aplikasi tidak berubah. */
    @Test
    fun aNewMallOnlyNeedsANewLineInTheDataFile() {
        val extended = SmartCatalog.from { name ->
            val text = File("src/main/assets/smartfeed/$name").readText()
            if (name != SmartCatalog.MALLS) text
            else text.replaceFirst(Regex("\"malls\"\\s*:\\s*\\["), "\"malls\": [{\"id\":\"mall-uji\",\"name\":\"Mall Uji\",\"regionId\":\"kuta\",\"lat\":-8.7178,\"lon\":115.1690},")
        }
        assertEquals(emptyList<String>(), extended.problems())
        assertEquals("Mall Uji", extended.malls["mall-uji"]?.name)
        assertTrue(MallBrowser.inReach(extended, "kuta", null, SmartFeedPrefs(), emptyMap()).any { it.mall.id == "mall-uji" })
        assertTrue(RegionCatalog.distanceKm(extended.malls["mall-uji"]!!.point, extended.malls["beachwalk"]!!.point) < 2.0)
    }
}
