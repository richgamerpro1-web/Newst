package id.hpdealfinder

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.swipe.DeckFilter
import id.hpdealfinder.ui.swipe.PromoSwipeDeckScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Kartu Mode Swipe disentuh sungguhan: mengikuti jari, meneruskan kecepatannya, dan tidak pernah macet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class SwipeDeckMotionTest {
    @get:Rule val compose = createComposeRule()
    private val saved = mutableListOf<String>()

    private fun promo(i: Int) = PromoItem(
        id = "p$i", namaEvent = "Promo $i", freeItem = "Hadiah $i", ringkasan = "Isi promo nomor $i", syaratKlaim = emptyList(),
        namaMall = "Mall Uji", kotaLokasi = "Jakarta", kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.GRATIS_MURNI,
        tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "", statusStok = StockStatus.TERSEDIA,
        sourceLinks = emptyList(), tags = emptyList(), likeCount = i, dedupSignature = "s$i", eventTimestampMillis = 1_797_700_000_000L,
        isInFeed = true, isSaved = false, savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = 1_797_700_000_000L
    )

    @Before fun open() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            PromoSwipeDeckScreen(items = (1..5).map(::promo), onClose = {}, onSave = { saved += it.id }, onOpen = {}, initialFilter = DeckFilter.ALL)
        }
        run(500)
    }

    private fun run(ms: Long) = compose.mainClock.advanceTimeBy(ms)
    private fun touch(block: TouchInjectionScope.() -> Unit) = compose.onNodeWithTag("swipe_deck_screen").performTouchInput(block)
    private fun counter(n: Int) = compose.onAllNodesWithText("$n/5").fetchSemanticsNodes().size == 1
    private fun cardX() = compose.onNodeWithTag("deck_top_card").fetchSemanticsNode().let { it.positionInRoot.x + it.size.width / 2f }

    /** Jari menempuh [widths] lebar layar dalam [ms] milidetik, satu kejadian sentuh tiap gambar, tanpa dilepas. */
    private fun drag(widths: Float, ms: Int) {
        val steps = ms / 16
        touch { down(Offset(width * 0.5f, height * 0.45f)) }
        repeat(steps) { touch { moveBy(Offset(width * widths / steps, 0f), delayMillis = 16) }; run(0) }
    }

    @Test fun aQuickFlickIsEnoughEvenWhenTheFingerBarelyTravels() {
        drag(widths = 0.24f, ms = 96)
        touch { up() }
        run(2_000)
        assertEquals(listOf("p1"), saved)
        assertTrue("kartu berikutnya tampil", counter(2))
    }

    @Test fun theCardKeepsTheSpeedOfTheFingerAfterItIsReleased() {
        drag(widths = 0.45f, ms = 240)
        val speed = compose.onNodeWithTag("swipe_deck_screen").fetchSemanticsNode().size.width * 0.45f / 240f
        val released = cardX()
        touch { up() }
        run(48)
        val moved = cardX() - released
        assertTrue("maju $moved px dalam 48 ms, jarinya ${speed * 48} px", moved > speed * 48 * 0.6f)
    }

    @Test fun theNextCardIsReadyAsSoonAsTheOldOneHasLeftTheScreen() {
        val screen = compose.onNodeWithTag("swipe_deck_screen").fetchSemanticsNode().size.width
        drag(widths = 0.45f, ms = 240)
        touch { up() }
        var waited = 0
        repeat(60) {
            if (counter(2)) return@repeat
            if (cardX() - screen / 2f > screen * 1.1f) waited += 16
            run(16)
        }
        assertTrue("kartu berikutnya tampil", counter(2))
        assertTrue("menunggu $waited ms", waited <= 64)
    }

    @Test fun touchingACardThatIsBeingPushedAwayDoesNotFreezeTheDeck() {
        compose.onNodeWithTag("btn_deck_skip").performClick()
        run(300)
        drag(widths = 0.1f, ms = 64)
        touch { up() }
        run(2_000)
        assertTrue("kartu pertama selesai dilewati", counter(2))
        compose.onNodeWithTag("btn_deck_skip").performClick()
        run(2_000)
        assertTrue("kartu kedua masih bisa dilewati", counter(3))
    }

    @Test fun aCardCaughtOnItsWayHomeStaysInTheHand() {
        drag(widths = 0.25f, ms = 640)
        run(200)
        touch { up() }
        run(100)
        drag(widths = -0.1f, ms = 64)
        val held = cardX()
        run(900)
        assertEquals("kartu tidak direbut dari jari", held, cardX(), 1f)
        touch { up() }
    }
}
