package id.newst

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import id.newst.data.EffortLevel
import id.newst.data.KategoriPromo
import id.newst.data.StockStatus
import id.newst.data.local.PromoItem
import id.newst.ui.animation.liquid.LiquidSwipeTransition
import id.newst.ui.reader.ArticlePush
import id.newst.ui.reader.PushSheets
import id.newst.ui.reader.ArticleReader
import id.newst.ui.theme.MallHuntTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Rasa geser antar artikel: layar baca promo dan halaman Radar Berita. Sentuhan dikirim ke lapisan yang diam. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ArticleSwipeMotionTest {
    @get:Rule val compose = createComposeRule()

    private fun promo(i: Int) = PromoItem(
        id = "p$i", namaEvent = "Artikel $i", freeItem = "Hadiah $i", ringkasan = "Isi $i", syaratKlaim = emptyList(),
        namaMall = "Mall Uji", kotaLokasi = "Jakarta", kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.GRATIS_MURNI,
        tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "", statusStok = StockStatus.TERSEDIA,
        sourceLinks = emptyList(), tags = emptyList(), eventTimestampMillis = 1_797_700_000_000L - i, isInFeed = true, isSaved = false,
        savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = 0L
    )

    private var root = "article_reader"
    private fun run(ms: Long) = compose.mainClock.advanceTimeBy(ms)
    private fun touch(block: TouchInjectionScope.() -> Unit) = compose.onNodeWithTag(root).performTouchInput(block)
    private fun position(text: String) = compose.onNodeWithTag("reader_position").assertTextEquals(text)
    /** Titik tengah kartu: pojoknya ikut bergeser saat kartu miring. */
    private fun centerX(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().run { layoutInfo.coordinates.localToRoot(Offset(size.width / 2f, size.height / 2f)).x }
    private fun cardX() = centerX("reader_card")

    /** Jari turun lalu bergerak [widths] lebar layar dalam [ms]; jari belum diangkat. Tiap gerakan sudah memajukan jam 16 ms. */
    private fun drag(widths: Float, ms: Int) {
        touch { down(Offset(width * (if (widths < 0f) 0.8f else 0.2f), height * 0.4f)) }
        val steps = ms / 16
        repeat(steps) { touch { moveBy(Offset(width * widths / steps, 0f), delayMillis = 16) } }
    }

    private fun openReader(start: Int) {
        compose.mainClock.autoAdvance = false
        val items = (0 until 20).map(::promo)
        compose.setContent {
            MallHuntTheme {
                ArticleReader(items[start], items, {}, {}, {}, {}, {}, { _, _ -> }, {}, { _, _ -> })
            }
        }
        run(1_000)
    }

    @Test fun twoQuickSwipesMoveTwoArticles() {
        openReader(4)
        repeat(2) { drag(widths = -0.4f, ms = 96); touch { up() }; run(96) }
        run(1_000)
        position("7 / 20")
    }

    @Test fun theArticleKeepsTheSpeedOfTheFingerAfterItIsReleased() {
        openReader(4)
        drag(widths = -0.45f, ms = 240)
        val speed = compose.onNodeWithTag(root).fetchSemanticsNode().size.width * 0.45f / 240f
        val before = cardX()
        touch { up() }
        val x = listOf(before) + List(6) { run(16); leavingX() }
        val steps = x.zipWithNext { a, b -> a - b }.dropWhile { it < 0.5f }
        assertTrue("kartu langsung jalan: $x", steps.size >= 4)
        assertTrue("jari ${speed * 16f} px per gambar, kartu $steps", steps.take(3).all { it >= speed * 16f * 0.8f })
    }

    private fun leavingX() = runCatching { centerX("reader_card_leaving") }.getOrElse { cardX() }

    @Test fun bothNeighboursAreReadyBeforeTheFingerTouches() {
        openReader(4)
        compose.onNodeWithTag("reader_card_previous").assertExists()
        compose.onNodeWithTag("reader_card_next").assertExists()
    }

    /** Dari jari menyentuh sampai kartu berikutnya diam: kartu yang naik tidak pernah meloncat. */
    @Test fun theNextArticleRisesWithoutAJump() {
        openReader(4)
        fun top(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().run { layoutInfo.coordinates.localToRoot(Offset(size.width / 2f, 0f)).y }
        val heights = mutableListOf(top("reader_card_next"))
        touch { down(Offset(width * 0.8f, height * 0.4f)) }
        // Lemparan pendek: kartu dilepas selagi kartu di belakangnya baru naik separuh jalan.
        repeat(6) { touch { moveBy(Offset(-width * 0.035f, 0f), delayMillis = 16) }; heights += top("reader_card_next") }
        touch { up() }
        repeat(30) { run(16); heights += top("reader_card") }
        position("6 / 20")
        val steps = heights.zipWithNext { a, b -> a - b }
        assertTrue("selalu naik: $heights", steps.all { it > -0.5f })
        assertTrue("tidak ada loncatan: $steps", steps.max() < heights.first().minus(heights.last()) * 0.35f)
    }

    @Test fun anArticleCaughtOnItsWayHomeStaysInTheHand() {
        openReader(4)
        drag(widths = -0.2f, ms = 320)
        run(200)
        touch { up() }
        run(32)
        // Jari menahan kartu yang sedang pulang, tanpa bergerak: kartunya harus berhenti di tangan.
        touch { down(Offset(width * 0.5f, height * 0.4f)) }
        run(32)
        val held = cardX()
        run(160)
        assertEquals("kartu ditarik dari tangan", held, cardX(), 1f)
        touch { up() }
        run(1_000)
        position("5 / 20")
    }

    // ---- hero mendorong artikelnya

    private fun pushers() = ArticlePush.heroIds.filter { id -> compose.onAllNodesWithTag("reader_push_$id").fetchSemanticsNodes().isNotEmpty() }
    private fun says(n: Int) = compose.onAllNodesWithText(ArticlePush.turn(n).line, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Sheet dimuat lebih dulu dan dipegang, supaya tes tidak menunggu pemuatan di latar. */
    private val sheets = runBlocking { (0..5).map { PushSheets.load(ApplicationProvider.getApplicationContext(), ArticlePush.turn(it)) } }

    @Before fun fromTheFirstTurn() {
        ArticlePush.next = 0
    }

    @Test fun theHeroesTakeTurnsPushingAndTheySaySomething() {
        assertEquals(6, sheets.size)
        openReader(4)
        assertEquals("diam: tidak ada hero", emptyList<Int>(), pushers())
        for (n in 0 until 4) {
            drag(widths = if (n % 2 == 0) -0.4f else 0.4f, ms = 160)
            assertEquals("giliran ke-$n", listOf(ArticlePush.turn(n).heroId), pushers())
            run(150)
            assertTrue("mengatakan \"${ArticlePush.turn(n).line}\"", says(n))
            touch { up() }; run(450)
            compose.onNodeWithTag("reader_card_leaving").assertDoesNotExist()
            assertEquals("kartunya sudah terlempar, ia masih menyelesaikan jurusnya", listOf(ArticlePush.turn(n).heroId), pushers())
            run(850)
            assertEquals("lalu pergi", emptyList<Int>(), pushers())
            assertTrue("kalimatnya masih sempat dibaca", says(n))
            run(1_500)
            assertFalse("lalu diam", says(n))
        }
        position("5 / 20")
        assertEquals("giliran berikutnya diteruskan di artikel lain", 4, ArticlePush.next)
    }

    @Test fun theHeroLeavesWhenTheSwipeIsCancelledAndNeverComesWithoutAnArticle() {
        openReader(0)
        drag(widths = -0.15f, ms = 320); run(200)
        assertEquals(1, pushers().size)
        touch { up() }; run(1_500)
        assertEquals("batal: hero mundur", emptyList<Int>(), pushers())
        drag(widths = 0.4f, ms = 160)
        assertEquals("tidak ada artikel sebelumnya", emptyList<Int>(), pushers())
        touch { up() }; run(1_500)
        position("1 / 20")
    }

    @Test fun theButtonsBringTheHeroToo() {
        openReader(4)
        compose.onNodeWithTag("btn_reader_next").performClick(); run(48)
        assertEquals(1, pushers().size)
        position("6 / 20")
        val before = leavingX()
        run(96)
        assertTrue("ia menggeser kartunya dulu, seperti jari", leavingX() < before)
        run(1_600)
        assertEquals(emptyList<Int>(), pushers())
    }

    /** Membaca cepat: hero sebelumnya tidak menumpuk di atas artikel yang sedang digeser. */
    @Test fun aNewSwipeClearsTheHeroBefore() {
        openReader(4)
        repeat(3) { n ->
            drag(widths = -0.4f, ms = 96)
            touch { up() }; run(48)
            assertTrue("giliran ke-$n", ArticlePush.turn(n).heroId in pushers())
        }
        drag(widths = -0.4f, ms = 192)
        assertEquals("tinggal yang sedang mendorong", listOf(ArticlePush.turn(3).heroId), pushers())
        touch { up() }; run(1_600)
        assertEquals(emptyList<Int>(), pushers())
        position("9 / 20")
    }

    // ---- Radar Berita (gelombang cair)

    private var page by mutableIntStateOf(3)
    private val built = mutableMapOf<Int, Int>()

    private fun openNews() {
        root = "news"
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(Modifier.fillMaxSize().testTag("news")) {
                LiquidSwipeTransition(
                    current = page, previous = (page - 1).takeIf { it >= 0 }, next = page + 1, pageKey = { it },
                    onCommit = { page = it }, pageBackground = Color.White, waveTint = Color.Blue, modifier = Modifier.fillMaxSize()
                ) { n ->
                    remember { built[n] = (built[n] ?: 0) + 1 }
                    Box(Modifier.fillMaxSize()) { Text("Berita $n") }
                }
            }
        }
        run(1_000)
    }

    @Test fun newsNextDoorIsReadyBeforeTheFingerTouches() {
        openNews()
        assertEquals("halaman yang sudah disusun", setOf(2, 3, 4), built.keys)
    }

    @Test fun aNewsPageIsNotBuiltAgainWhenItTakesOver() {
        openNews()
        drag(widths = -0.5f, ms = 240); touch { up() }; run(1_500)
        assertEquals(4, page)
        assertEquals("halaman 4 disusun", 1, built[4])
        assertEquals("halaman 3 disusun", 1, built[3])
    }

    @Test fun twoQuickSwipesMoveTwoNews() {
        openNews()
        repeat(2) { drag(widths = -0.45f, ms = 96); touch { up() }; run(96) }
        run(1_500)
        assertEquals(5, page)
    }

    @Test fun newsCaughtWhileTheWaveIsEbbingStillFollowsTheFinger() {
        openNews()
        drag(widths = -0.2f, ms = 320); run(200); touch { up() }; run(48)
        drag(widths = -0.5f, ms = 160); touch { up() }; run(1_500)
        assertEquals(4, page)
    }
}
