package id.newst

import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import id.newst.ui.components.HeroSpot
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.desktop.DesktopHeroStage
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.HeroStageEngine
import id.newst.ui.components.heroSpot
import id.newst.ui.components.heroStageTouch
import id.newst.ui.theme.AppThemeMode
import id.newst.ui.theme.MallHuntTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Foto kipas aksi dan tiap permainan di atas feed tiruan, untuk dilihat mata (UI_SHOTS=true, hasilnya di build/ui-shots). */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h760dp-xhdpi")
class HeroPlayScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val controller = HeroStageController()
    private val engine get() = controller.touch as HeroStageEngine
    private val out = File("build/ui-shots/main").apply { mkdirs() }

    private fun step(ms: Long, by: Long = 33) = repeat((ms / by).toInt()) {
        compose.mainClock.advanceTimeBy(by)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun shoot(name: String) {
        compose.onRoot().captureRoboImage(
            filePath = File(out, "$name.png").path,
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record),
        )
    }

    /** Beberapa foto berturut-turut, untuk dijadikan GIF. */
    private fun film(name: String, seconds: Float) = repeat((seconds * 10).toInt()) {
        step(99)
        shoot("${name}_${it.toString().padStart(3, '0')}")
    }

    private fun show(dark: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme(themeMode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT) {
                val card = MaterialTheme.colorScheme.surfaceVariant
                val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).heroStageTouch(controller)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(card).heroSpot(controller, HeroSpot.HEADER))
                        repeat(5) {
                            Column(
                                Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(20.dp)).background(card).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(Modifier.size(150.dp, 12.dp).background(ink))
                                Box(Modifier.size(270.dp, 8.dp).background(ink))
                                Box(Modifier.size(230.dp, 8.dp).background(ink))
                            }
                        }
                    }
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().height(64.dp).clip(RoundedCornerShape(32.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest).heroSpot(controller, HeroSpot.BAR)
                    )
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 86.dp).size(54.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary).heroSpot(controller, HeroSpot.ADD)
                    )
                    DesktopHeroStage(controller, hasBottomBar = true, dockPadding = PaddingValues(start = 12.dp, bottom = 86.dp), onOpenPixelWorlds = {})
                }
            }
        }
        // Gambar hero dibaca di utas lain: di mesin yang sibuk bisa lebih dari beberapa detik, jadi yang dibatasi waktu nyatanya.
        val limit = System.nanoTime() + 60_000_000_000
        while (!(controller.touch != null && engine.world.placed && engine.world.roster.isNotEmpty()) && System.nanoTime() < limit) {
            step(33)
            Thread.sleep(5)
        }
        step(1_000)
    }

    /** Memulai [game] dan menunggu gambar aksinya selesai dimuat dari file. */
    private fun play(game: HeroGame) {
        engine.play(game)
        repeat(30) {
            step(33)
            Thread.sleep(8)
        }
    }

    @Test
    fun fan() {
        show(dark = true)
        compose.onNodeWithTag("hero_dock_toggle").performTouchInput { click() }
        for (n in 0 until 9) {
            step(66)
            shoot("kipas_buka_$n")
        }
        step(900)
        shoot("kipas_gelap")
    }

    @Test
    fun fanInTheLight() {
        show(dark = false)
        engine.play(HeroGame.DANCE)
        step(400)
        compose.onNodeWithTag("hero_dock_toggle").performTouchInput { click() }
        step(1_200)
        shoot("kipas_terang")
    }

    @Test
    @Config(qualifiers = "w760dp-h360dp-land-xhdpi")
    fun fanOnAShortScreen() {
        show(dark = true)
        compose.onNodeWithTag("hero_dock_toggle").performTouchInput { click() }
        step(1_200)
        shoot("kipas_mendatar")
    }

    @Test
    fun ball() {
        show(dark = false)
        play(HeroGame.BALL)
        film("bola", 6f)
    }

    @Test
    fun light() {
        show(dark = true)
        play(HeroGame.LIGHT)
        film("cahaya", 5f)
    }

    @Test
    fun stars() {
        show(dark = true)
        play(HeroGame.STARS)
        film("bintang", 5f)
    }

    @Test
    fun balloon() {
        show(dark = false)
        play(HeroGame.BALLOON)
        step(3_000)
        film("balon", 4f)
    }

    @Test
    fun race() {
        show(dark = false)
        play(HeroGame.RACE)
        film("balapan", 10f)
    }

    @Test
    fun dance() {
        show(dark = true)
        play(HeroGame.DANCE)
        step(1_500)
        film("joget", 5f)
    }

    @Test
    fun wave() {
        show(dark = false)
        play(HeroGame.WAVE)
        film("ola", 4f)
    }

    @Test
    fun moon() {
        show(dark = true)
        play(HeroGame.MOON)
        step(1_000)
        film("bulan", 4f)
    }
}
