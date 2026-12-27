package id.newst

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import id.newst.ui.components.desktop.Cameo
import id.newst.ui.components.desktop.CameoCue
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroCameo
import id.newst.ui.components.desktop.HeroCameoMath
import id.newst.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/** Hero yang mampir ke layar penuh untuk menanggapi satu tombol. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class HeroCameoTest {
    @get:Rule
    val compose = createComposeRule()

    private val everyone: List<Cameo> get() = HeroCameoMath.CAST.values.flatten()

    @Test
    fun everyButtonHasAHeroWhoReallyHasThatMove() {
        assertEquals(CameoCue.entries.toSet(), HeroCameoMath.CAST.keys)
        for (c in everyone) {
            assertTrue("hero ${c.heroId} ${c.kind}", c.kind in HeroActData.of(c.heroId))
            assertTrue("\"${c.line}\" pendek", c.line.length in 5..28)
        }
        for (cue in CameoCue.entries) assertTrue("bergantian", HeroCameoMath.pick(cue, 0) !== HeroCameoMath.pick(cue, 1))
    }

    /** Dari luar layar, mendarat, beraksi di tempat, lalu keluar lagi, tanpa pernah meloncat atau tenggelam di bawah lantai. */
    @Test
    fun theVisitIsOneSmoothTrip() {
        val k = 3
        for (c in everyone) {
            val total = HeroCameoMath.totalMs(c)
            val poses = generateSequence(0f) { it + 16f }.takeWhile { it <= total }.map { HeroCameoMath.pose(c, it, 2_000f, k) }.toList()
            assertTrue("mulai di luar layar", poses.first().x + c.moves.frameWidth * k <= 4f * k)
            assertTrue("berakhir di luar layar", poses.last().x < 0f)
            assertTrue("paling lama ${total}ms", total in 1_800f..5_000f)
            assertTrue("tidak di bawah lantai", poses.all { it.y <= 2_000.01f })
            val steps = poses.zipWithNext { a, b -> maxOf(abs(a.x - b.x), abs(a.y - b.y)) / k }
            assertTrue("hero ${c.heroId}: langkah terbesar ${steps.max()} px", steps.max() < 9f)
            assertEquals("seluruh aksinya terlihat", c.act.cells.toSet(), poses.filter { it.inAct }.map { it.cell }.toSet())
            assertTrue("sempat dibaca", (0..total.toInt()).count { HeroCameoMath.talks(c, it.toFloat()) } >= 1_250)
        }
    }

    @Test
    fun aHeroComesSpeaksAndLeavesWithoutBlockingTheScreen() {
        var turn by mutableIntStateOf(0)
        var cue by mutableStateOf<CameoCue?>(null)
        var clicks = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().clickable { clicks++ })
                HeroCameo(cue, turn)
            }
        }
        fun here() = everyone.map { it.heroId }.toSet().sumOf { compose.onAllNodesWithTag("hero_cameo_$it").fetchSemanticsNodes().size }
        fun talking(lines: List<Cameo>) = lines.any { compose.onAllNodesWithText(it.line, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        fun until(done: () -> Boolean): Boolean {
            val limit = System.nanoTime() + 30_000_000_000
            while (System.nanoTime() < limit) {
                if (done()) return true
                compose.mainClock.advanceTimeBy(32)
                Thread.sleep(5)
            }
            return false
        }
        compose.mainClock.advanceTimeBy(200)
        assertEquals("tidak ada yang datang sendiri", 0, here())
        for (next in listOf(CameoCue.SAVED, CameoCue.SHARED, CameoCue.WON)) {
            compose.runOnUiThread { cue = next; turn++ }
            assertTrue("$next datang", until { here() == 1 })
            assertTrue("$next bicara", until { talking(HeroCameoMath.CAST.getValue(next)) })
            compose.onRoot().performTouchInput { click(bottomLeft.copy(x = 60f, y = bottomLeft.y - 60f)) }
            assertTrue("$next pergi", until { here() == 0 })
        }
        compose.mainClock.advanceTimeBy(500)
        assertEquals("sentuhan sampai ke layar di belakangnya", 3, clicks)
    }
}
