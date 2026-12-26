package id.newst

import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActOrder
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroLooks
import id.newst.ui.components.desktop.DesktopHeroStage
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.HeroStageEngine
import id.newst.ui.components.desktop.scene.HeroSceneHost
import id.newst.ui.components.desktop.scene.HeroSceneScript
import id.newst.ui.components.heroStageTouch
import id.newst.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/** Mengetuk hero membuka adegan jurusnya, untuk ke-14 hero, lalu aplikasi kembali seperti semula. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
class HeroSceneTapTest {
    @get:Rule
    val compose = createComposeRule()

    private val controller = HeroStageController()
    private var feedClicks = 0
    private lateinit var engine: HeroStageEngine

    private fun step(ms: Long) = repeat((ms / 25).toInt()) {
        compose.mainClock.advanceTimeBy(25)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun until(what: String, ready: () -> Boolean) {
        for (k in 0 until 400) {
            if (ready()) return
            step(25)
            Thread.sleep(5)
        }
        assertTrue(what, ready())
    }

    @Before
    fun showStage() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFFF4F1EA)).heroStageTouch(controller)) {
                    Box(Modifier.fillMaxSize().clickable { feedClicks++ })
                    DesktopHeroStage(
                        controller, hasBottomBar = false, dockPadding = PaddingValues(), onOpenPixelWorlds = {}, active = controller.scene == null,
                    )
                }
                HeroSceneHost(controller)
            }
        }
        until("panggung siap") { (controller.touch as? HeroStageEngine)?.world?.let { it.placed && it.roster.isNotEmpty() } == true }
        engine = controller.touch as HeroStageEngine
    }

    /** Hero ke-[i] berdiri diam sendirian, lalu letak dadanya di layar. */
    private fun place(i: Int): Offset {
        val w = engine.world
        w.setRoster(HeroStageMath.HERO_IDS.size)
        for (k in w.bodies.indices) {
            val b = w.bodies[k]
            b.halt()
            b.phase = BodyPhase.STAND
            b.ledge = w.floor.id
            b.x = if (k == i) 420f else 60f
            b.y = w.floor.topAt(b.x)
            b.waitMs = 60_000f
        }
        return Offset(420f, w.floor.topAt(420f) - 24f * w.unit)
    }

    private fun tap(at: Offset) {
        compose.onRoot().performTouchInput { click(at) }
        step(25)
    }

    @Test
    fun tapsBelongToTheGameWhileOneIsRunning() {
        until("mode hemat dan animasi sudah diketahui") { engine.scenes }
        engine.play(HeroGame.WAVE)
        tap(place(HeroStageMath.HERO_IDS.indexOf(HeroStageMath.ID_CAPTAIN_AMERICA)))
        step(300)
        assertNull("adegan layar penuh tidak menutupi permainannya", controller.scene)
        assertEquals(0, feedClicks)

        engine.stopGame()
        step(1_000)
        // Hero lain: ketukan cepat berikutnya ke hero yang sama dihitung beruntun, bukan ketukan pertama.
        tap(place(HeroStageMath.HERO_IDS.indexOf(HeroStageMath.ID_THOR)))
        until("sesudahnya ketukan membuka adegan lagi") { controller.scene != null }
    }

    private fun shot(name: String) {
        val dir = System.getenv("SCENE_SHOTS")?.let { File(it).apply { mkdirs() } } ?: return
        compose.onRoot().captureRoboImage(File(dir, "tap_$name.png").path, RoborazziOptions(taskType = RoborazziTaskType.Record))
    }

    private fun playing() = compose.onAllNodesWithTag("hero_scene").fetchSemanticsNodes().isNotEmpty()

    @Test
    fun oneTapOpensTheSceneOfEachHeroAndATapClosesIt() {
        assertEquals(14, HeroStageMath.HERO_IDS.size)
        for ((i, id) in HeroStageMath.HERO_IDS.withIndex()) {
            val name = DesktopHeroLooks.of(id).name
            tap(place(i))
            assertEquals(name, id, controller.scene?.heroId)
            assertTrue("$name tampil", playing())
            // Muat gambar berlangsung di thread lain; adegan sudah terbuka penuh sebelum ditutup.
            repeat(60) { step(25); Thread.sleep(5) }
            if (i == 13) shot("terbuka")
            tap(Offset(300f, 300f))
            step(50)
            assertNull("$name tertutup", controller.scene)
            assertTrue(name, !playing())
        }
        assertEquals("sentuhan tidak tembus ke feed", 0, feedClicks)
        until("panggung hidup lagi") { controller.touch != null }
        tap(Offset(200f, 300f))
        assertEquals("feed kembali bisa disentuh", 1, feedClicks)
    }

    @Test
    fun theSceneEndsByItself() {
        val id = HeroStageMath.ID_SHANG_CHI
        tap(place(id - 1))
        assertNotNull(controller.scene)
        val script = HeroSceneScript(id)
        // Ditutup dari thread lain, layarnya kadang tidak ikut hilang.
        val closedOn = AtomicReference<Thread>()
        val writes = Snapshot.registerGlobalWriteObserver { if (controller.scene == null) closedOn.compareAndSet(null, Thread.currentThread()) }
        repeat(20) { step(25); Thread.sleep(20) }
        until("selesai sendiri") { controller.scene == null }
        writes.dispose()
        assertSame(Looper.getMainLooper().thread, closedOn.get())
        assertTrue(script.durationMs < 11_500f)
        step(50)
        assertTrue(!playing())
    }

    @Test
    fun aLongStoryOnTheStageIsNotCutShort() {
        val iron = HeroStageMath.ID_IRON_MAN - 1
        val cap = HeroStageMath.ID_CAPTAIN_AMERICA - 1
        place(cap)
        engine.world.perform(iron, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
        until("adegan Iron Man berjalan") { engine.world.bodies[iron].act?.kind == ActKind.SCENE }
        val b = engine.world.bodies[cap]
        tap(Offset(b.x, if (b.aloft) b.y else b.y - 24f * engine.world.unit))
        assertEquals("ketukannya kena hero, bukan feed", 0, feedClicks)
        assertNull(controller.scene)
        assertEquals(ActKind.SCENE, engine.world.bodies[iron].act?.kind)
    }

    @Test
    fun fastTapsStillPlayTheMovesOnTheStage() {
        val i = HeroStageMath.ID_CAPTAIN_AMERICA - 1
        val at = place(i)
        tap(at)
        assertNotNull(controller.scene)
        tap(at)
        step(50)
        assertNull("ketukan kedua yang cepat menutup adegannya", controller.scene)
        val b = engine.world.bodies[i]
        until("dan memainkan gerakan di panggung") { b.act != null || b.next != null }
    }
}
