package id.newst

import android.location.LocationManager
import android.os.Looper
import androidx.activity.ComponentDialog
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import id.newst.data.KategoriPromo
import id.newst.data.local.AppDatabase
import id.newst.data.local.PromoItem
import id.newst.data.local.toEntity
import id.newst.location.RegionOrigin
import id.newst.smartfeed.FeedCategory
import id.newst.smartfeed.promo
import id.newst.ui.AppTab
import id.newst.ui.RadarViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/**
 * Aplikasi asli: filter kategori, halaman berikutnya, posisi gulir, wilayah, dan menu kartu, semuanya dengan sentuhan.
 * (Satu skenario saja karena database aplikasi adalah singleton. instrumentedPackages memberi tes ini proses kelas sendiri.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi", instrumentedPackages = ["id.newst.feedflow"])
class FeedFlowTest {
    @get:Rule(order = 0)
    val offline = OfflineRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val viewModel get() = ViewModelProvider(compose.activity)[RadarViewModel::class.java]
    private val state get() = viewModel.screenState.value

    private fun step(ms: Long) = repeat((ms / 50).toInt()) {
        compose.mainClock.advanceTimeBy(50)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun until(what: String, condition: () -> Boolean) {
        repeat(200) {
            if (condition()) return
            step(50)
            Thread.sleep(10)
        }
        assertTrue(what, condition())
    }

    private fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun placed(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().layoutInfo.isPlaced

    private fun tap(tag: String) {
        val b = bounds(tag)
        compose.onRoot().performTouchInput { click(b.center) }
        step(700)
    }

    /** Tombol di sheet atau menu, yang berada di jendela lain. */
    private fun press(tag: String) {
        until("$tag tidak muncul") { exists(tag) }
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        step(400)
    }

    private fun swipe(dy: Float) {
        compose.onRoot().performTouchInput {
            down(Offset(width * 0.4f, if (dy < 0) height * 0.7f else height * 0.35f))
            repeat(10) { moveBy(Offset(0f, dy / 10)) }
            up()
        }
        step(500)
    }

    /** Kartu teratas yang tampil dan letaknya: dipakai untuk membuktikan posisi gulir tidak berubah. */
    private fun topCard(): Pair<String, Float> = state.visibleFeed
        // Daftar juga menyimpan kartu yang belum atau tidak lagi dipasang di layar; yang dihitung hanya yang benar-benar tampak.
        .first { exists("promo_card_${it.id}") && placed("promo_card_${it.id}") && bounds("promo_card_${it.id}").height > 40f }
        .let { it.id to compose.onNodeWithTag("promo_card_${it.id}", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y }

    private fun items(): List<PromoItem> {
        val now = System.currentTimeMillis()
        fun PromoItem.fresh(i: Int) = copy(eventTimestampMillis = now - i * 60_000L, updatedAtMillis = now, lastCheckedAtMillis = now)
        return (0 until 40).map { i ->
            val (region, city) = if (i % 2 == 0) "jakarta-pusat" to "Jakarta Pusat" else "kuta" to "Kuta & Legian"
            promo("p$i", "Diskon sepatu nomor $i", text = "Potongan 20% nomor $i", regions = listOf(region), city = city, signature = "s$i").fresh(i)
        } + (0 until 6).map { i ->
            promo("g$i", "Giveaway tiket nomor $i", kategori = KategoriPromo.GIVEAWAY, section = "GRATISAN", regions = listOf("kuta"), city = "Kuta & Legian", signature = "g$i").fresh(50 + i)
        }
    }

    @Test
    fun filtersPagingRegionAndCardMenu() {
        compose.mainClock.autoAdvance = false
        runBlocking { AppDatabase.getInstance(compose.activity).promoDao().upsertAll(items().map { it.toEntity() }) }
        compose.onNodeWithTag("newst_intro").performTouchInput { click() }     // lewati intro pembuka
        until("feed tidak terisi") { state.filteredFeed.size == 46 }
        until("kartu tidak tampil") { exists("category_strip") && exists("promo_card_${state.visibleFeed.first().id}") }

        // Halaman pertama saja yang dibuka, dan sisanya menyusul sambil digulir, tanpa kembaran.
        assertEquals(RadarViewModel.FEED_PAGE_SIZE, state.visibleFeed.size)
        repeat(60) { if (state.visibleFeed.size < 46) swipe(-1_100f) }
        assertEquals(46, state.visibleFeed.size)
        assertEquals(46, state.visibleFeed.distinctBy { it.id }.size)
        repeat(20) { if (!exists("feed_tail_idle") && !exists("feed_tail_loading") && !exists("feed_tail_end") && !exists("feed_tail_error")) swipe(-1_100f) }
        assertTrue("ada baris penutup", listOf("idle", "loading", "end", "error").any { exists("feed_tail_$it") })

        // Mundur ke tengah daftar: di ujung bawah, posisinya ikut berubah bila baris penutupnya berubah tinggi.
        swipe(900f)
        swipe(-400f)
        until("guliran berhenti") {
            val position = topCard()
            step(300)
            position == topCard()
        }

        // Header menyingkir, tetapi filternya tetap menempel di atas.
        val chip = bounds("chip_category_FOR_YOU")
        assertTrue("filter terlihat di $chip", chip.top >= 0f && chip.bottom < 240f && chip.height > 60f)

        // Pindah filter dari baris itu: isinya berganti, bar bawah ikut, header tetap tertutup, dan tidak ada celah.
        val before = topCard()
        val stripTop = bounds("category_strip").top
        viewModelCategory(FeedCategory.GIVEAWAYS)
        assertEquals(AppTab.GRATISAN, state.activeTab)
        assertTrue(state.filteredFeed.all { it.kategori == KategoriPromo.GIVEAWAY } && state.filteredFeed.size == 6)
        assertEquals("header tidak ikut turun", stripTop, bounds("category_strip").top, 1f)
        // Baris pertama di filter ini adalah korsel "Paling panas".
        until("korsel tidak tampil") { compose.onAllNodesWithText("Paling panas", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val first = compose.onNodeWithText("Paling panas", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        val gap = first - bounds("category_strip").bottom
        assertTrue("isi mulai di bawah filter, celah $gap px", gap in 0f..80f)

        // Kembali ke For You: posisi bacanya masih di tempat yang sama.
        viewModelCategory(FeedCategory.FOR_YOU)
        assertEquals(before.first, topCard().first)
        assertEquals(before.second, topCard().second, 2f)

        // Menekan filter yang sedang aktif kembali ke atas dan membuka header lagi.
        tap("chip_category_FOR_YOU")
        until("kembali ke atas") { exists("quick_swipe") }
        until("header terbuka") { bounds("btn_city_picker").top > 0f }

        // Pilih wilayah tanpa GPS: isinya mengikuti wilayah itu dan asalnya tertulis jelas.
        tap("btn_city_picker")
        until("sheet wilayah") { exists("location_sheet") }
        compose.onNodeWithTag("region_kuta").performScrollTo()
        press("region_kuta")
        until("wilayah dipakai") { state.region.regionId == "kuta" }
        assertEquals(RegionOrigin.MANUAL, state.region.origin)
        until("hanya wilayah itu") { state.filteredFeed.size == 26 }
        assertTrue(state.filteredFeed.none { "jakarta-pusat" in it.regionIds })
        val gps = compose.activity.getSystemService(LocationManager::class.java)
        assertTrue("GPS tidak dipakai", shadowOf(gps).requestLocationUpdateListeners.isEmpty())

        // Menyebut kota di kotak cari berarti ingin kota itu, tanpa mengubah wilayah yang tersimpan.
        closeSheet()
        viewModel.updateSearchQuery("sepatu jakarta")
        until("hasil dari kota yang dicari") { state.filteredFeed.isNotEmpty() && state.filteredFeed.all { "jakarta-pusat" in it.regionIds } }
        viewModel.updateSearchQuery("sepatu")
        until("tanpa nama kota, wilayah tersimpan berlaku lagi") { state.filteredFeed.isNotEmpty() && state.filteredFeed.all { "kuta" in it.regionIds } }
        assertEquals("kuta", state.region.regionId)
        viewModel.updateSearchQuery("")
        until("daftar lengkap kembali") { state.filteredFeed.size == 26 }
        step(800)

        // Sembunyikan dari menu kartu, lalu urungkan.
        val hidden = topCard().first
        press("btn_card_menu_$hidden")
        press("menu_hide")
        until("kartu disembunyikan") { state.filteredFeed.none { it.id == hidden } }
        until("tombol urungkan") { compose.onAllNodesWithText("Urungkan").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Urungkan").performSemanticsAction(SemanticsActions.OnClick)
        until("kartu kembali") { state.filteredFeed.any { it.id == hidden } }

        // Filter Mall: baris mall mengikuti wilayah, dan halamannya bisa dibuka lalu ditutup.
        viewModelCategory(FeedCategory.MALL)
        until("baris mall") { exists("mall_beachwalk") }
        assertTrue("mall Jakarta tidak ikut", !exists("mall_grand-indonesia"))
        val rowModifiers = compose.onNodeWithTag("mall_row", useUnmergedTree = true).fetchSemanticsNode().layoutInfo.getModifierInfo()
        assertTrue("hero yang lewat tidak merebut ketukan", rowModifiers.any { "MALL_ROW" in it.modifier.toString() })
        tap("mall_beachwalk")
        until("halaman mall") { exists("mall_page") }
        press("btn_mall_list")
        until("daftar mall") { exists("mall_list") }
        press("mall_item_discovery-mall-bali")
        until("halaman mall lain") { exists("mall_page") }
        pressBackInSheet()
        until("kembali ke daftar, bukan menutup sheet") { exists("mall_list") }
        pressBackInSheet()
        until("sheet mall tertutup") { !exists("mall_list") }

        // Wilayah yang dipilih tetap dipakai setelah aplikasi ditutup dan dibuka lagi.
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        step(500)
        assertEquals("kuta", state.region.regionId)
    }

    private fun pressBackInSheet() {
        (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        step(400)
    }

    private fun closeSheet() {
        pressBackInSheet()
        until("sheet tertutup") { !exists("location_sheet") }
    }

    /** Tekan filter; baris filternya digeser dulu bila filternya di luar layar. */
    private fun viewModelCategory(category: FeedCategory) {
        val tag = "chip_category_${category.name}"
        repeat(8) {
            if (exists(tag) && bounds(tag).let { it.left >= 0f && it.right <= 822f && it.width > 60f }) return@repeat
            val strip = bounds("category_strip")
            val dx = if (category.ordinal > state.category.ordinal) -300f else 300f
            compose.onRoot().performTouchInput {
                down(strip.center)
                repeat(6) { moveBy(Offset(dx / 6, 0f)) }
                up()
            }
            step(500)
        }
        tap(tag)
        until("$category tidak terbuka") { state.category == category && state.isFeedReady }
        step(800)
    }
}
