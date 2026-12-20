package id.hpdealfinder

import id.hpdealfinder.ui.swipe.HeroReactionMath
import id.hpdealfinder.ui.swipe.HeroSwipeAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class HeroReactionMathTest {
    private val areaW = 960f
    private val areaH = 1300f

    @Test
    fun pixelScaleIsWholeAndAtLeastOne() {
        assertEquals(6, HeroReactionMath.pixelScale(areaW, 57, 0.34f))
        assertEquals(1, HeroReactionMath.pixelScale(10f, 80, 0.15f))
    }

    @Test
    fun warMachineEntersFromRightThenTouchesCardEdge() {
        val w = 57f * 6
        val start = HeroReactionMath.pushX(0f, areaW / 2f, areaW, w)
        assertTrue("mulai di luar layar kanan", start - w / 2f > areaW / 2f)
        val contact = HeroReactionMath.pushX(1f, areaW / 2f, areaW, w)
        assertEquals(areaW / 2f + w * 0.38f, contact, 0.01f)
        // Tepi kiri War Machine sedikit menimpa tepi kanan kartu.
        assertTrue(contact - w / 2f < areaW / 2f)
        // Saat kartu keluar ke kiri, War Machine ikut.
        val gone = HeroReactionMath.pushX(1f, -areaW * 1.6f + areaW / 2f, areaW, w)
        assertTrue(gone + w / 2f < -areaW / 2f + w)
    }

    @Test
    fun captainThrowsShieldAndCatchesItBack() {
        val capW = 45f * 6
        val capH = 60f * 6
        val shieldW = 12f * 6
        val start = HeroReactionMath.savePose(0f, areaW, areaH, capW, capH, shieldW)
        assertTrue("Cap mulai di luar layar kiri", start.capX + capW / 2f <= -areaW / 2f)
        assertTrue(start.holdingShield)
        val mid = HeroReactionMath.savePose(500f, areaW, areaH, capW, capH, shieldW)
        assertFalse(mid.holdingShield)
        assertTrue(mid.shieldVisible)
        assertTrue("Cap terlihat di tepi kiri", mid.capX + capW / 2f > -areaW / 2f)
        val turn = HeroReactionMath.savePose(HeroReactionMath.TURN_AT_MS, areaW, areaH, capW, capH, shieldW)
        assertEquals(areaW / 2f - shieldW, turn.shieldX, 1f)
        val beforeCatch = HeroReactionMath.savePose(HeroReactionMath.CATCH_AT_MS - 1f, areaW, areaH, capW, capH, shieldW)
        val handX = beforeCatch.capX + capW * 0.30f
        val handY = beforeCatch.capY - capH * 0.05f
        assertTrue("perisai kembali ke tangan", hypot(beforeCatch.shieldX - handX, beforeCatch.shieldY - handY) < 20f)
        val end = HeroReactionMath.savePose(HeroReactionMath.SAVE_TOTAL_MS.toFloat(), areaW, areaH, capW, capH, shieldW)
        assertTrue(end.holdingShield)
        assertTrue("Cap keluar lagi", end.capX + capW / 2f <= -areaW / 2f + 1f)
        for (t in 0..HeroReactionMath.SAVE_TOTAL_MS step 15) {
            val f = HeroReactionMath.savePose(t.toFloat(), areaW, areaH, capW, capH, shieldW).shieldFrame
            assertTrue(f in 0 until HeroSwipeAssets.SHIELD_SPIN.frameCount)
        }
    }

    @Test
    fun strangePortalPlaysAllFramesThenCardIsFullyBack() {
        val count = HeroSwipeAssets.STRANGE_PORTAL.frameCount
        assertEquals(0, HeroReactionMath.portalFrame(0f, count))
        assertEquals(count - 1, HeroReactionMath.portalFrame(HeroReactionMath.UNDO_TOTAL_MS.toFloat(), count))
        val seen = (0 until HeroReactionMath.UNDO_TOTAL_MS step 4).map { HeroReactionMath.portalFrame(it.toFloat(), count) }.toSet()
        assertEquals("semua frame portal tampil", count, seen.size)
        assertEquals(0f, HeroReactionMath.emergeAlpha(0f), 0f)
        assertEquals(1f, HeroReactionMath.emergeScale(HeroReactionMath.UNDO_TOTAL_MS.toFloat()), 0.0001f)
        assertEquals(1f, HeroReactionMath.emergeAlpha(HeroReactionMath.UNDO_TOTAL_MS.toFloat()), 0f)
        assertEquals(0f, HeroReactionMath.strangeAlpha(HeroReactionMath.UNDO_TOTAL_MS.toFloat()), 0f)
        assertTrue(HeroReactionMath.emergeScale(HeroReactionMath.EMERGE_DELAY_MS) < 0.2f)
    }

    @Test
    fun spiderManEntersFromTheOppositeSideAndReelsTheCardIn() {
        val w = 53f * 5
        val h = 53f * 5
        // Kartu ditarik ke kanan -> Spider-Man dari kiri.
        assertTrue(HeroReactionMath.spideyPos(0f, areaW, areaH, w, true).x + w / 2f <= -areaW / 2f)
        val shown = HeroReactionMath.spideyPos(400f, areaW, areaH, w, true)
        assertTrue(shown.x + w / 2f > -areaW / 2f)
        assertTrue(HeroReactionMath.spideyPos(HeroReactionMath.WEB_TOTAL_MS.toFloat(), areaW, areaH, w, true).x + w / 2f <= -areaW / 2f + 0.5f)
        // Kartu ditarik ke kiri -> cermin di kanan.
        assertEquals(-shown.x, HeroReactionMath.spideyPos(400f, areaW, areaH, w, false).x, 0.001f)
        // Jaring memendek saat kartu kembali ke tengah.
        val hand = HeroReactionMath.webHand(shown, w, h, true)
        val far = HeroReactionMath.webTarget(areaW * 0.25f, 0f, areaW, areaH, true)
        val home = HeroReactionMath.webTarget(0f, 0f, areaW, areaH, true)
        assertTrue(hypot(far.x - hand.x, far.y - hand.y) > hypot(home.x - hand.x, home.y - hand.y))
        assertFalse(HeroReactionMath.webVisible(0f))
        assertTrue(HeroReactionMath.webVisible(300f))
        assertFalse(HeroReactionMath.webVisible(700f))
    }

    @Test
    fun thorBoltEndsExactlyOnItsEndpointsAndFlickers() {
        val pts = HeroReactionMath.boltPoints(7, 10f, 20f, 300f, 600f, 7, 30f)
        assertEquals(16, pts.size)
        assertEquals(10f, pts[0], 0f); assertEquals(20f, pts[1], 0f)
        assertEquals(300f, pts[14], 0f); assertEquals(600f, pts[15], 0f)
        assertTrue("zig-zag, bukan garis lurus", (1..6).any { i ->
            val t = i / 7f
            abs(pts[i * 2] - (10f + 290f * t)) > 0.5f
        })
        val visible = (0 until HeroReactionMath.BOLT_TOTAL_MS step 5).count { HeroReactionMath.boltVisible(it.toFloat()) }
        assertTrue(visible in 1 until HeroReactionMath.BOLT_TOTAL_MS / 5)
        assertTrue(HeroReactionMath.isFastFling(areaW * 4f, areaW))
        assertFalse(HeroReactionMath.isFastFling(areaW * 2f, areaW))
        assertEquals(0f, HeroReactionMath.thorAlpha(HeroReactionMath.BOLT_TOTAL_MS.toFloat()), 0f)
    }

    @Test
    fun assembleEveryTenSavesAndHeroesStayOnScreenWhileJumping() {
        assertFalse(HeroReactionMath.shouldAssemble(0))
        assertFalse(HeroReactionMath.shouldAssemble(9))
        assertTrue(HeroReactionMath.shouldAssemble(10))
        assertTrue(HeroReactionMath.shouldAssemble(20))
        val n = HeroSwipeAssets.ASSEMBLE.size
        assertEquals(14, n)
        for (i in 0 until n) {
            val w = 60f * 2
            val h = 60f * 2
            val start = HeroReactionMath.assemblePose(0f, i, n, areaW, areaH, w, h)
            assertTrue("mulai dari bawah", start.y - h / 2f > areaH / 2f - h)
            for (t in 700..1900 step 50) {
                val p = HeroReactionMath.assemblePose(t.toFloat(), i, n, areaW, areaH, w, h)
                assertTrue(p.x > -areaW / 2f && p.x < areaW / 2f)
                assertTrue(p.y + h / 2f <= areaH / 2f + 0.5f)
            }
        }
    }

    @Test
    fun ironManIntroPlaysEveryFrameInOrder() {
        val frames = (0..HeroReactionMath.INTRO_TOTAL_MS step 5).map { HeroReactionMath.introFrame(it.toFloat()) }
        assertEquals(0, frames.first())
        assertEquals(HeroSwipeAssets.IRON_MAN_LAND.frameCount - 1, frames.last())
        assertTrue("frame tidak pernah mundur", frames.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(HeroSwipeAssets.IRON_MAN_LAND.frameCount, frames.toSet().size)
        val h = 39f * 7
        assertTrue(HeroReactionMath.introPos(0f, areaW, areaH, 42f * 7, h).y + h / 2f <= -areaH / 2f)
        assertEquals(areaH / 2f - h / 2f, HeroReactionMath.introPos(1000f, areaW, areaH, 42f * 7, h).y, 0.01f)
    }
}
