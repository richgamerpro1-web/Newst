package id.newst

import android.app.Application
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.DesktopHeroLooks
import id.newst.ui.components.desktop.HeroMoveData
import id.newst.ui.components.desktop.Move
import id.newst.ui.reader.ArticlePush
import id.newst.ui.swipe.SwipeDeckMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/** Ke-14 hero mendorong artikel: letak telapak, giliran, ucapan, dan gambarnya. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ArticlePushTest {
    private val half = 540f
    private val k = ArticlePush.scale(half * 2f)

    @Test
    fun everyHeroTakesATurnAndLoopsWithoutASeam() {
        assertEquals("semua hero, masing-masing sekali", HeroStageMath.HERO_IDS, ArticlePush.heroIds.sorted())
        assertEquals("masing-masing punya kalimatnya sendiri", ArticlePush.turns.size, ArticlePush.turns.map { it.line }.toSet().size)
        assertTrue("kalimatnya muat di balon dua baris", ArticlePush.turns.all { it.line.length in 5..36 })
        assertEquals("Mode Swipe: lima hero sudah punya peran", 9, ArticlePush.deck.size)
        for (move in ArticlePush.turns) {
            val shown = (0 until move.size * 2).map { move.frameAt((it + 0.5f) * Move.FRAME_MS) }
            assertEquals("tiap gambar satu kali per putaran", (0 until move.size).toList() + (0 until move.size), shown)
            assertTrue("gambarnya ada di sheet", move.cells.all { it in 0 until HeroMoveData.of(move.heroId).cells })
        }
    }

    /** Titik telapak diukur dari gambarnya: di situ memang ujung tangannya. */
    @Test
    fun thePalmIsWhereTheHandIsDrawn() {
        val res = ApplicationProvider.getApplicationContext<Application>().resources
        for (move in ArticlePush.turns.filter { !it.onFoot }) {
            val m = HeroMoveData.of(move.heroId)
            val sheet = BitmapFactory.decodeResource(res, DesktopHeroLooks.of(move.heroId).sheet, BitmapFactory.Options().apply { inScaled = false })
            for ((i, cell) in move.cells.withIndex()) {
                val left = cell % m.columns * m.frameWidth
                val top = cell / m.columns * m.frameHeight
                val reach = (-1..1).maxOf { dy ->
                    (0 until m.frameWidth).lastOrNull { sheet.getPixel(left + it, top + m.footY + move.palmY[i] + dy) ushr 24 != 0 } ?: -1
                } + 1 - m.footX
                assertTrue("hero ${move.heroId} gambar $i: ujung tangan di $reach, dicatat ${move.palmX[i]}", abs(reach - move.palmX[i]) <= 1)
            }
        }
    }

    /** Yang berjalan memegang kartu di jarak tetap: tangannya sampai di sana, dan badannya tidak menembus ke dalam kartu. */
    @Test
    fun walkersReachTheCardWithoutWalkingThroughIt() {
        val res = ApplicationProvider.getApplicationContext<Application>().resources
        for (move in ArticlePush.turns.filter { it.onFoot }) {
            val m = HeroMoveData.of(move.heroId)
            val sheet = BitmapFactory.decodeResource(res, DesktopHeroLooks.of(move.heroId).sheet, BitmapFactory.Options().apply { inScaled = false })
            val front = move.cells.map { cell ->
                val left = cell % m.columns * m.frameWidth
                val top = cell / m.columns * m.frameHeight
                (0 until m.frameWidth).last { x -> (0 until m.footY - 10).count { y -> sheet.getPixel(left + x, top + y) ushr 24 > 128 } >= 2 } + 1 - m.footX
            }
            assertEquals("jarak tetap, badannya tidak bergetar", 1, move.palmX.toSet().size)
            val reach = move.palmX[0]
            assertTrue("hero ${move.heroId}: menyentuh kartu di sebagian langkahnya, $front", front.count { it >= reach - 1 } >= front.size / 4)
            assertTrue("hero ${move.heroId}: paling jauh ${front.max() - reach} px di atas kartu", front.max() - reach <= 13)
        }
    }

    @Test
    fun theHeroStartsOffScreenAndHisPalmEndsOnTheCardEdge() {
        assertEquals(0f, ArticlePush.approach(0f), 0f)
        assertEquals("menempel sebelum artikelnya pindah", 1f, ArticlePush.approach(-0.7f), 0.001f)
        for (move in ArticlePush.turns) for (frame in 0 until move.size) {
            val (hidden, _) = ArticlePush.foot(0f, frame, 500f, 30f, half, k, move)
            assertTrue("belum terlihat", hidden - move.palmX[frame] * k > half)
            for (edge in listOf(500f, 100f, -900f)) {
                val (x, y) = ArticlePush.foot(1f, frame, edge, 30f, half, k, move)
                // Ia menghadap kiri, jadi telapaknya di kiri titik pijaknya.
                assertEquals(edge, x - move.palmX[frame] * k, 0.01f)
                assertEquals(30f, y + move.palmY[frame] * k, 0.01f)
            }
            // Saat kartunya berhenti di luar layar, heronya juga sudah keluar seluruhnya.
            val (gone, _) = ArticlePush.foot(1f, frame, -ArticlePush.EXIT_WIDTHS * half * 2f + half, 0f, half, k, move)
            assertTrue("sudah keluar", gone + 34 * k < -half)
        }
    }

    /** Angka pembandingnya diukur dari piksel kartu 600 px yang miring 22 derajat (kamera 28): 263 px di kanan, 295 px di kiri. */
    @Test
    fun theTiltedCardEdgeMatchesTheDrawnPixels() {
        assertEquals(263f, SwipeDeckMath.tiltedEdge(300f, 22f, 0f, 28f).first, 1f)
        assertEquals(-295f, SwipeDeckMath.tiltedEdge(-300f, 22f, 0f, 28f).first, 1f)
        val flat = SwipeDeckMath.tiltedEdge(300f, 0f, 0f, 28f)
        assertEquals(300f, flat.first, 0f)
        assertEquals(0f, flat.second, 0f)
    }
}
