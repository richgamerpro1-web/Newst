package id.newst

import android.os.Looper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import id.newst.ui.components.HeroSpot
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroStage
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.HeroStageEngine
import id.newst.ui.components.desktop.SPOTS
import id.newst.ui.components.heroSpot
import id.newst.ui.components.heroStageTouch
import id.newst.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sentuhan yang mengenai hero milik hero; sentuhan lain tetap milik feed dan tombol. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
class HeroStageTouchTest {
    @get:Rule
    val compose = createComposeRule()

    private val controller = HeroStageController()
    private val list = LazyListState()
    private var cardClicks = 0
    private var barClicks = 0
    private var addClicks = 0
    private val engine get() = controller.touch as HeroStageEngine
    private val cap = HeroStageMath.ID_CAPTAIN_AMERICA - 1

    private fun step(ms: Long) = repeat((ms / 25).toInt()) {
        compose.mainClock.advanceTimeBy(25)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun scrolled() = list.firstVisibleItemIndex * 10_000 + list.firstVisibleItemScrollOffset

    @Before
    fun showStage() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().heroStageTouch(controller)) {
                    LazyColumn(Modifier.fillMaxSize(), state = list) {
                        items(40) { Box(Modifier.fillMaxWidth().height(120.dp).clickable { cardClicks++ }) }
                    }
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().height(64.dp)
                            .heroSpot(controller, HeroSpot.BAR).clickable { barClicks++ }
                    )
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 86.dp).size(54.dp)
                            .heroSpot(controller, HeroSpot.ADD).clickable { addClicks++ }
                    )
                    DesktopHeroStage(controller, hasBottomBar = true, dockPadding = PaddingValues(start = 12.dp, bottom = 86.dp), onOpenPixelWorlds = {})
                }
            }
        }
        // Gambar hero dibaca di utas lain: di mesin yang sibuk bisa lebih dari beberapa detik, jadi yang dibatasi waktu nyatanya.
        val limit = System.nanoTime() + 60_000_000_000
        while (!(controller.touch != null && engine.world.placed && engine.world.roster.isNotEmpty()) && System.nanoTime() < limit) {
            step(25)
            Thread.sleep(10)
        }
        assertTrue("panggung siap", engine.world.placed)
    }

    /** Captain America sendirian, berdiri diam di tempat yang lapang. */
    private fun aloneAt(x: Float) {
        val w = engine.world
        w.setRoster(3)
        for (i in w.roster) if (i != cap) w.bodies[i].x = 60f
        val b = w.bodies[cap]
        b.halt()
        b.phase = BodyPhase.STAND
        b.ledge = w.floor.id
        b.x = x
        b.y = w.floor.topAt(x)
        b.waitMs = 60_000f
    }

    /** Aksi panjang yang sedang dimainkan Captain America atau tinggal menunggu gambarnya. */
    private fun planned(): ActKind? = engine.world.bodies[cap].let { it.act ?: it.next }?.kind

    private fun chest() = Offset(engine.world.bodies[cap].x, engine.world.bodies[cap].y - 24f * engine.world.unit)

    /** Kartu mall kecil dan rapat, jadi ketukannya tidak boleh jatuh ke hero yang kebetulan lewat. */
    @Test
    fun aHeroInFrontOfTheMallRowDoesNotStealItsTap() {
        aloneAt(400f)
        val at = chest()
        compose.onRoot().performTouchInput { click(at) }
        step(50)
        assertEquals("tanpa pendaftaran, hero yang kena", 0, cardClicks)

        controller.spots[HeroSpot.MALL_ROW] = Rect(0f, at.y - 60f, 800f, at.y + 60f)
        aloneAt(400f)
        compose.onRoot().performTouchInput { click(chest()) }
        step(50)
        assertEquals("yang di belakang hero terbuka", 1, cardClicks)
    }

    @Test
    fun tappingAHeroPlaysAnActionInsteadOfOpeningTheCardBehind() {
        aloneAt(400f)
        compose.onRoot().performTouchInput { click(chest()) }
        step(50)
        assertEquals("jurusnya disiapkan", ActKind.SKILL, planned())
        assertEquals("kartu di belakang hero tidak terbuka", 0, cardClicks)
        // Gambarnya dimuat dari file, lalu jurusnya benar-benar dimainkan.
        repeat(100) {
            if (engine.world.bodies[cap].act != null) return@repeat
            step(25)
            Thread.sleep(10)
        }
        assertEquals("jurusnya dimainkan", ActKind.SKILL, engine.world.bodies[cap].act?.kind)
        compose.onRoot().performTouchInput { click(Offset(400f, 500f)) }
        step(50)
        assertEquals("kartu tanpa hero tetap terbuka", 1, cardClicks)
    }

    @Test
    fun holdingAHeroLiftsItAndTheFeedStaysStill() {
        aloneAt(400f)
        val start = scrolled()
        compose.onRoot().performTouchInput { down(chest()) }
        step(400)
        assertEquals("terangkat tanpa menggeser jari", cap, engine.world.held)
        compose.onRoot().performTouchInput { repeat(10) { moveBy(Offset(-20f, -40f)) } }
        step(50)
        val b = engine.world.bodies[cap]
        assertEquals(BodyPhase.HELD, b.phase)
        assertTrue("ikut jari: ${b.x}", b.x < 260f)
        assertEquals("feed tidak ikut tergulir", start, scrolled())
        compose.onRoot().performTouchInput { advanceEventTime(200); up() }
        step(3_000)
        assertEquals(-1, engine.world.held)
        assertEquals("jatuh dan berdiri lagi di bar", engine.world.floor.topAt(b.x), b.y, 1f)
        assertEquals("tidak ada kartu yang terbuka", 0, cardClicks)
    }

    @Test
    fun aHeroThatMovesAwayWhileBeingHeldIsStillCaught() {
        aloneAt(400f)
        val start = scrolled()
        val at = chest()
        compose.onRoot().performTouchInput { down(at) }
        step(100)
        engine.world.bodies[cap].x -= 160f // sempat berjalan atau meloncat pergi sebelum tahanannya cukup lama
        step(300)
        assertEquals("tetap terpegang", cap, engine.world.held)
        assertEquals("berada di jari", at.x, engine.world.bodies[cap].x, 1f)
        compose.onRoot().performTouchInput { repeat(5) { moveBy(Offset(0f, -40f)) } }
        step(50)
        assertEquals("feed tidak ikut tergulir", start, scrolled())
        compose.onRoot().performTouchInput { advanceEventTime(200); up() }
        step(50)
        assertEquals(-1, engine.world.held)
    }

    @Test
    fun aHeroThatWalksUnderTheFingerDoesNotStealTheTap() {
        aloneAt(400f)
        val at = chest()
        engine.world.bodies[cap].x = 700f
        compose.onRoot().performTouchInput { down(at) }
        step(25)
        engine.world.bodies[cap].x = 400f
        compose.onRoot().performTouchInput { up() }
        step(50)
        assertEquals("kartu yang disentuh tetap terbuka", 1, cardClicks)
        assertNull(engine.world.bodies[cap].act)
        assertNull(planned())
    }

    @Test
    fun swipingAcrossAHeroScrollsTheFeed() {
        aloneAt(400f)
        val start = scrolled()
        compose.onRoot().performTouchInput {
            down(chest())
            repeat(10) { moveBy(Offset(0f, -30f)) }
            up()
        }
        step(400)
        assertTrue("feed tergulir", scrolled() > start)
        assertEquals(-1, engine.world.held)
        assertEquals(0, cardClicks)
    }

    @Test
    fun realButtonsWinOverHeroesInFrontOfThem() {
        val add = controller.spots.getValue(HeroSpot.ADD)
        aloneAt(400f)
        val b = engine.world.bodies[cap]
        b.x = add.center.x
        b.y = add.bottom
        b.phase = BodyPhase.HELD // diam tepat di depan tombol
        compose.onRoot().performTouchInput { click(add.center) }
        step(50)
        assertEquals(1, addClicks)
        compose.onRoot().performTouchInput { click(controller.spots.getValue(HeroSpot.BAR).center) }
        step(50)
        assertEquals(1, barClicks)
        assertNull(planned())
    }

    @Test
    fun hidingTheHeroesGivesEveryTouchBackToTheFeed() {
        aloneAt(400f)
        val at = chest()
        engine.world.setRoster(0)
        compose.onRoot().performTouchInput { click(at) }
        step(50)
        assertEquals(1, cardClicks)
    }

    // ------------------------------------------------------------------ main bareng

    @Test
    fun theBallIsGrabbedAtOnceWhileTheRestOfTheScreenStillScrolls() {
        aloneAt(400f)
        engine.play(HeroGame.BALL)
        step(200)
        val play = engine.world.play
        val start = scrolled()
        val clicks = cardClicks
        compose.onRoot().performTouchInput {
            down(Offset(play.ballX, play.ballY))
            repeat(8) { moveBy(Offset(-10f, 20f)) }
        }
        step(25)
        assertTrue("bolanya di jari", play.grabbed)
        assertEquals("feed tidak ikut tergulir", start, scrolled())
        compose.onRoot().performTouchInput { up() }
        step(25)
        assertFalse(play.grabbed)
        assertEquals(clicks, cardClicks)

        // Di mana pun selain bolanya, feed tetap milik jari.
        val y = if (play.ballY < 700f) 1_000f else 600f
        compose.onRoot().performTouchInput {
            down(Offset(120f, y))
            repeat(10) { moveBy(Offset(0f, -30f)) }
            up()
        }
        step(400)
        assertTrue("feed tergulir selama bermain", scrolled() > start)
        engine.stopGame()
        assertNull(engine.game)
    }

    @Test
    fun rubbingAHeroSidewaysTicklesItButSwipingPastDoesNot() {
        aloneAt(400f)
        compose.onRoot().performTouchInput {
            down(chest())
            repeat(8) { moveBy(Offset(12f, 0f)) }
            up()
        }
        step(50)
        assertNull("sekali geser bukan usapan", planned())
        aloneAt(400f)
        val clicks = cardClicks
        compose.onRoot().performTouchInput {
            down(chest())
            for (side in listOf(1, -1, 1, -1)) repeat(4) { moveBy(Offset(side * 10f, 0f)) }
        }
        step(25)
        assertEquals(ActKind.TICKLE, planned())
        assertEquals("tidak terangkat", -1, engine.world.held)
        val start = scrolled()
        compose.onRoot().performTouchInput {
            repeat(6) { moveBy(Offset(0f, -30f)) }
            up()
        }
        step(200)
        assertEquals("sisa usapannya tidak menggulir feed", start, scrolled())
        assertEquals("dan tidak membuka kartu", clicks, cardClicks)
    }

    // ------------------------------------------------------------------ kipas aksi

    private fun there(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun aGameStartsFromTheFanAndStopsFromIt() {
        compose.onNodeWithTag("hero_dock_toggle").performTouchInput { click() }
        step(900)
        for (game in HeroGame.entries) assertTrue("$game ada di kipas", there("hero_game_${game.name.lowercase()}"))
        for (tag in listOf("hero_dock_mode", "hero_dock_crowd", "btn_open_pixel_worlds", "hero_dock_assemble")) assertTrue(tag, there(tag))
        compose.onNodeWithTag("hero_game_moon").performTouchInput { click() }
        step(500)
        assertEquals(HeroGame.MOON, engine.game)
        assertFalse("kipasnya tertutup", there("hero_dock_menu"))
        assertTrue("ajakannya tampil", there("hero_game_hint"))
        step(6_000)
        assertFalse("ajakannya hilang sendiri", there("hero_game_hint"))
        assertTrue("cincinnya berkurang", engine.gameLeft in 1 until HeroStageEngine.GAME_STEPS)
        compose.onNodeWithTag("hero_dock_toggle").performTouchInput { click() }
        step(900)
        compose.onNodeWithTag("hero_game_moon").performTouchInput { click() }
        step(300)
        assertNull("diketuk lagi = berhenti", engine.game)
    }

    @Test
    fun slidingFromTheButtonToABubbleStartsIt() {
        val button = controller.spots.getValue(HeroSpot.TOOLS).center
        val ball = SPOTS[3] // gelembung pertama setelah tiga setelan
        compose.onRoot().performTouchInput {
            down(button)
            repeat(10) { moveBy(Offset(ball.x.toPx() / 10f, ball.y.toPx() / 10f)) }
        }
        step(400)
        assertTrue("kipasnya terbuka selama digeser", there("hero_dock_menu"))
        assertNull(engine.game)
        compose.onRoot().performTouchInput { up() }
        step(300)
        assertEquals(HeroGame.BALL, engine.game)
    }

    @Test
    fun theBubblesNeverOverlapEachOther() {
        for ((n, a) in SPOTS.withIndex()) for (b in SPOTS.drop(n + 1)) {
            val apart = kotlin.math.hypot((a.x - b.x).value, (a.y - b.y).value)
            assertTrue("jarak $apart", apart >= 56f)
        }
        assertEquals("setelan, permainan, dan Kumpul!", 3 + HeroGame.entries.size + 1, SPOTS.size)
    }
}
