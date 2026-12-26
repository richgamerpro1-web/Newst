package id.newst

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.HeroSpeech
import id.newst.ui.components.desktop.HeroSpeechBubble
import id.newst.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Balon ucapan: Doctor Strange setelah feed di-refresh, Iron Man sebelum menjentikkan jarinya. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi")
class HeroSpeechBubbleTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun bubbleStaysOnScreenAboveTheHeroAndLetsTouchesThrough() {
        assertEquals("Aku sudah melihat 19 juta kemungkinan", HeroStageMath.FORESEE_LINE.replace('\u00A0', ' '))
        var speech by mutableStateOf<HeroSpeech?>(null)
        var clicks = 0
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().clickable { clicks++ })
                HeroSpeechBubble(speech)
            }
        }
        fun say(next: HeroSpeech?) {
            speech = next
            Snapshot.sendApplyNotifications() // langsung dikabarkan, tidak bergantung pada tes yang jalan sebelumnya
            compose.waitForIdle()
        }
        fun shown() = compose.onAllNodesWithTag("hero_speech", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        assertTrue("belum bicara", !shown())

        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        // Tepi kiri, tengah, dan tepi kanan jalur terbang.
        for (x in listOf(68, 360, 528, 700)) {
            say(HeroSpeech(x, 900, HeroStageMath.FORESEE_LINE))
            compose.onNodeWithText(HeroStageMath.FORESEE_LINE, useUnmergedTree = true).assertExists()
            val b = compose.onNodeWithTag("hero_speech", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue("$b di dalam $screen", b.left >= screen.left && b.right <= screen.right && b.top >= screen.top)
            assertTrue("di atas kepala hero: ${b.bottom}", b.bottom in 780f..850f)
            assertTrue("ekornya masih di bawah balon", x.toFloat() in b.left..b.right)
            val before = clicks
            compose.onRoot().performTouchInput { click(b.center) }
            compose.waitForIdle()
            assertEquals("sentuhan sampai ke feed di bawahnya", before + 1, clicks)
        }
        // Hero lain, kalimat lain, di balon yang sama.
        say(HeroSpeech(360, 900, HeroStageMath.SNAP_LINE))
        compose.onNodeWithText("I am Iron Man.", useUnmergedTree = true).assertExists()
        say(HeroSpeech(360, 700, HeroStageMath.FLEET_LINE))
        compose.onNodeWithText("Jarvis always with you", useUnmergedTree = true).assertExists()
        say(null)
        assertTrue("balonnya hilang", !shown())
    }
}
