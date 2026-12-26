package id.newst

import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import id.newst.data.EffortLevel
import id.newst.data.KategoriPromo
import id.newst.data.StockStatus
import id.newst.data.local.AppDatabase
import id.newst.data.local.PromoItem
import id.newst.data.local.toEntity
import id.newst.ui.RadarViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Panggung hero adalah lapisan bening selebar layar di aplikasi asli. Tes ini memastikan feed, tab, dan tombol di
 * bawahnya tetap bisa disentuh. (Satu skenario saja: database dan setelan aplikasi adalah singleton per proses.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class DesktopHeroStageUiTest {
    @get:Rule(order = 0)
    val offline = OfflineRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun promo(i: Int) = PromoItem(
        id = "p$i", namaEvent = "Promo $i", freeItem = "Hadiah $i", ringkasan = "Isi promo nomor $i", syaratKlaim = emptyList(),
        namaMall = "Grand Indonesia", kotaLokasi = "Jakarta", kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.GRATIS_MURNI,
        tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "", statusStok = StockStatus.TERSEDIA,
        sourceLinks = emptyList(), tags = emptyList(), likeCount = 100 - i, dedupSignature = "s$i",
        eventTimestampMillis = System.currentTimeMillis() - i * 60_000L, isInFeed = true, isSaved = false,
        savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = System.currentTimeMillis()
    )

    private fun step(ms: Long) = repeat((ms / 50).toInt()) {
        compose.mainClock.advanceTimeBy(50)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(tag: String) {
        repeat(200) {
            if (exists(tag)) return
            step(50)
            Thread.sleep(10)
        }
        assertTrue("$tag tidak muncul", exists(tag))
    }

    /** Seberapa jauh feed sudah digulir, dilihat dari kartu teratas yang tampil. */
    private fun scrolled(): Float {
        val i = (0 until 12).first { exists("promo_card_p$it") }
        return i * 5_000f - compose.onNodeWithTag("promo_card_p$i", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
    }

    @Before
    fun seedFeed() {
        compose.mainClock.autoAdvance = false
        runBlocking { AppDatabase.getInstance(compose.activity).promoDao().upsertAll((0 until 12).map { promo(it).toEntity() }) }
        waitFor("promo_card_p0")
        waitFor("hero_lane")
        compose.onNodeWithTag("newst_intro").performTouchInput { click() }     // lewati intro pembuka
        step(2_000)
    }

    private fun title(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Tap sungguhan di tengah elemen, lewat seluruh lapisan yang ada di atasnya. */
    private fun tap(tag: String) {
        val b = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput { click(b.center) }
        step(700)
    }

    @Test
    fun feedTabsAndButtonsStillWorkUnderTheHeroes() {
        // Kartu terbuka, lalu ditutup lagi. Ditekan di baris judulnya: lebih ke bawah sudah jalur hero, dan sentuhan pada
        // badan hero memang milik hero.
        val card = compose.onNodeWithTag("promo_card_p0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput { click(Offset(card.center.x, card.top + 88.dp.toPx())) }
        step(700)
        waitFor("reader_card")
        tap("btn_reader_close")
        repeat(60) { if (exists("article_reader")) step(50) }
        assertFalse("layar baca tertutup", exists("article_reader"))

        // Feed tergulir, termasuk bila jari mulai dari jalur hero di atas bar.
        for (startY in listOf(0.62f, 0.80f)) {
            val before = scrolled()
            compose.onRoot().performTouchInput {
                down(Offset(width * 0.4f, height * startY))
                repeat(10) { moveBy(Offset(0f, -12f)) }
                up()
            }
            step(600)
            assertTrue("mulai dari $startY: $before -> ${scrolled()}", scrolled() > before + 60f)
        }

        // Tab dan tombol asli di bawah kaki hero.
        assertTrue(title("Media Sosial"))
        tap("nav_tab_promo")
        assertFalse(title("Media Sosial"))
        tap("nav_tab_all")
        assertTrue(title("Media Sosial"))

        // Toolbar hero: buka, pilih, tertutup saat menyentuh tempat lain.
        assertFalse(exists("hero_dock_menu"))
        tap("hero_dock_toggle")
        assertTrue(exists("hero_dock_menu"))
        assertTrue(title("Otomatis"))
        tap("hero_dock_mode")
        waitForText("Jalan terus")
        tap("hero_dock_crowd")
        waitForText("6 hero")
        compose.onRoot().performTouchInput { click(Offset(width * 0.5f, height * 0.4f)) }
        repeat(40) { if (exists("hero_dock_menu")) step(50) }
        assertFalse("menu tertutup saat menyentuh tempat lain", exists("hero_dock_menu"))
        assertFalse("sentuhan itu tidak ikut membuka kartu", exists("article_reader"))

        val viewModel = ViewModelProvider(compose.activity)[RadarViewModel::class.java]
        assertFalse(viewModel.showAddSheet.value)
        tap("fab_add_manual")
        assertTrue("tombol + bekerja", viewModel.showAddSheet.value)
    }

    private fun waitForText(text: String) {
        repeat(200) {
            if (title(text)) return
            step(50)
            Thread.sleep(10)
        }
        assertTrue("$text tidak muncul", title(text))
    }
}
