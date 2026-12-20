package id.hpdealfinder

import id.hpdealfinder.music.cleanArtist
import id.hpdealfinder.music.formatDuration
import id.hpdealfinder.ui.animation.liquid.GestureAxis
import id.hpdealfinder.ui.animation.liquid.decideGestureAxis
import id.hpdealfinder.ui.animation.liquid.liquidWaveGeometry
import id.hpdealfinder.ui.animation.liquid.rubberBand
import id.hpdealfinder.ui.animation.liquid.shouldCommitSwipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidSwipeAndMusicTest {

    private val w = 1080f
    private val h = 2000f

    @Test fun waveStartsAtRightEdgeAndCoversScreenAtEnd() {
        val start = liquidWaveGeometry(0f, w, h, touchY = 500f, minBulgePx = 60f)
        assertEquals(w, start.edgeX, 0.01f)
        assertEquals(w - 60f, start.bulgeX, 0.01f)
        assertEquals(500f, start.centerY, 0.01f)
        val end = liquidWaveGeometry(1f, w, h, touchY = 500f, minBulgePx = 60f)
        assertEquals(0f, end.edgeX, 0.01f)
        assertEquals(h / 2f, end.centerY, 0.01f)
        assertTrue("gelombang harus menutup seluruh tinggi layar", end.vertRadius >= h / 2f)
    }

    @Test fun waveEdgeMovesMonotonicallyAndBulgeFollowsFinger() {
        var last = Float.MAX_VALUE
        for (i in 0..20) {
            val g = liquidWaveGeometry(i / 20f, w, h, touchY = 300f, minBulgePx = 60f)
            assertTrue(g.edgeX <= last + 0.001f)
            assertTrue("tonjolan selalu di depan lempengan", g.bulgeX <= g.edgeX)
            last = g.edgeX
        }
        val nearTop = liquidWaveGeometry(0.1f, w, h, touchY = 100f, minBulgePx = 60f)
        val nearBottom = liquidWaveGeometry(0.1f, w, h, touchY = 1900f, minBulgePx = 60f)
        assertTrue(nearTop.centerY < nearBottom.centerY)
    }

    @Test fun verticalScrollIsNeverMistakenForSwipe() {
        assertEquals(GestureAxis.UNDECIDED, decideGestureAxis(4f, 3f, touchSlop = 18f))
        assertEquals(GestureAxis.VERTICAL, decideGestureAxis(10f, 40f, 18f))
        assertEquals(GestureAxis.VERTICAL, decideGestureAxis(30f, 28f, 18f))
        assertEquals(GestureAxis.HORIZONTAL, decideGestureAxis(-40f, 10f, 18f))
        assertEquals(GestureAxis.HORIZONTAL, decideGestureAxis(40f, -12f, 18f))
    }

    @Test fun commitNeedsDistanceOrFastFling() {
        assertFalse(shouldCommitSwipe(0.2f, velocityTowardTarget = 100f, flingThreshold = 2000f))
        assertTrue(shouldCommitSwipe(0.4f, 0f, 2000f))
        assertTrue(shouldCommitSwipe(0.1f, 2500f, 2000f))
        assertFalse("lemparan ke arah sebaliknya tidak boleh pindah", shouldCommitSwipe(0.1f, -2500f, 2000f))
        assertFalse(shouldCommitSwipe(0.01f, 9000f, 2000f))
    }

    @Test fun rubberBandIsBoundedAndIncreasing() {
        assertEquals(0f, rubberBand(0f, 100f), 0f)
        var last = 0f
        for (d in listOf(10f, 50f, 200f, 1000f, 10000f)) {
            val r = rubberBand(d, 100f)
            assertTrue(r > last)
            assertTrue(r < 100f)
            last = r
        }
    }

    @Test fun durationAndArtistFormatting() {
        assertEquals("0:00", formatDuration(-5))
        assertEquals("3:07", formatDuration(187_400))
        assertEquals("1:02:05", formatDuration(3_725_000))
        assertEquals("Artis tidak diketahui", cleanArtist("<unknown>"))
        assertEquals("Artis tidak diketahui", cleanArtist(null))
        assertEquals("Hindia", cleanArtist("  Hindia "))
    }
}
