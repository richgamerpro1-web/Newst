package id.hpdealfinder

import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.HeroMoveData
import id.hpdealfinder.ui.components.desktop.Move
import id.hpdealfinder.ui.swipe.HeroReactionMath
import id.hpdealfinder.ui.swipe.HeroReactionMath.Pos
import id.hpdealfinder.ui.swipe.HeroSwipeAssets
import id.hpdealfinder.ui.swipe.SwipeActData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class HeroReactionMathTest {
    private val areaW = 960f
    private val areaH = 1300f
    private val k = 5
    private val floor = areaH / 2f
    private val left = -areaW / 2f

    private fun gap(a: Pos, b: Pos) = hypot(a.x - b.x, a.y - b.y)

    @Test
    fun pixelScaleIsWholeAndAtLeastOne() {
        assertEquals(6, HeroReactionMath.pixelScale(areaW, 57, 0.34f))
        assertEquals(1, HeroReactionMath.pixelScale(10f, 80, 0.15f))
    }

    @Test
    fun everyPictureGetsItsTurnAndTheLastOneStays() {
        for (act in SwipeActData.all) {
            val seen = (0..act.size * 34).map { HeroReactionMath.frameAt(act, it.toFloat()) }
            assertEquals(act.sheet, (0 until act.size).toList(), seen.distinct())
            assertEquals(act.size - 1, HeroReactionMath.frameAt(act, 60_000f))
        }
    }

    @Test
    fun warMachineFliesInAndHisPalmStaysOnTheCardEdge() {
        val act = SwipeActData.WAR_PUSH
        val start = HeroReactionMath.pushPos(0f, 0, 0f, 40f, areaW, k)
        assertTrue("mulai di luar layar kanan", start.x - act.front * k > areaW / 2f)
        for (frame in 0 until act.size) for (cardX in listOf(0f, -200f, -areaW * 1.4f)) {
            val p = HeroReactionMath.pushPos(1f, frame, cardX, 40f, areaW, k)
            // Ia menghadap kiri, jadi telapaknya di kiri titik pijaknya.
            assertEquals("telapak menempel di tepi kanan kartu", cardX + areaW / 2f, p.x - act.bodyX[frame] * k, 0.01f)
            assertEquals("setinggi tengah kartu", 40f, p.y + act.bodyY[frame] * k, 0.01f)
        }
    }

    @Test
    fun captainThrowsHisShieldAndCatchesItWithTheSameHand() {
        val act = SwipeActData.CAP_THROW
        fun pose(t: Float) = HeroReactionMath.savePose(t, areaW, areaH, k)
        fun hand(t: Float) = pose(t).let { Pos(it.cap.x + act.bodyX[it.frame] * k, it.cap.y + act.bodyY[it.frame] * k) }
        assertTrue("mulai di luar layar kiri", pose(0f).cap.x + act.front * k < left)
        assertNull("perisai masih di tangannya", pose(HeroReactionMath.THROW_AT_MS - 1f).shield)
        val lepas = HeroReactionMath.THROW_AT_MS + 0.5f
        assertTrue("lepas dari tangan", gap(pose(lepas).shield!!, hand(lepas)) < 3 * k)
        val turn = pose(HeroReactionMath.TURN_AT_MS).shield!!
        assertEquals("berbalik di dekat tepi kanan", areaW / 2f - 12 * k, turn.x, 1f)
        val tangkap = HeroReactionMath.CATCH_AT_MS - 0.5f
        assertTrue("kembali ke tangan", gap(pose(tangkap).shield!!, hand(HeroReactionMath.CATCH_AT_MS)) < 3 * k)
        assertNull(pose(HeroReactionMath.CATCH_AT_MS).shield)
        assertTrue("keluar lagi", pose(HeroReactionMath.SAVE_TOTAL_MS.toFloat()).cap.x + act.front * k < left)
        // Selama kakinya di lantai ia tidak bergeser sepiksel pun.
        val standing = (HeroReactionMath.SAVE_LAND_MS.toInt() + 1 until HeroReactionMath.SAVE_JUMP_MS.toInt()).map { pose(it.toFloat()).cap }
        assertEquals(1, standing.toSet().size)
        assertTrue("terlihat utuh", standing[0].x - act.back * k >= left)
        assertEquals(floor, standing[0].y, 0f)
        val frames = (0..HeroReactionMath.SAVE_TOTAL_MS).mapNotNull { t -> pose(t.toFloat()).takeIf { it.shield != null }?.shieldFrame }
        assertEquals("perisai memakai semua gambarnya", (0 until SwipeActData.SHIELD.size).toSet(), frames.toSet())
        assertEquals("tegak saat dilepas dan ditangkap", 0 to 0, frames.first() to frames.last())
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
    fun spiderManShowsHisWebOnlyWhilePullingTheCardHome() {
        val act = SwipeActData.SPIDER_PULL
        fun pos(t: Float, fromLeft: Boolean = true) = HeroReactionMath.spideyPos(t, areaW, areaH, k, fromLeft)
        // Kartu ditarik ke kanan -> Spider-Man dari kiri, dan sebaliknya.
        assertTrue(pos(0f).x + act.front * k < left)
        assertTrue(pos(HeroReactionMath.WEB_TOTAL_MS.toFloat()).x + act.front * k < left)
        val standing = (HeroReactionMath.WEB_LAND_MS.toInt() + 1 until HeroReactionMath.WEB_JUMP_MS.toInt()).map { pos(it.toFloat()) }
        assertEquals("kakinya diam di lantai", 1, standing.toSet().size)
        assertTrue("terlihat utuh", standing[0].x - act.back * k >= left)
        assertEquals(-standing[0].x, pos(400f, fromLeft = false).x, 0.001f)
        // Jaring: terulur ke kartu, menempel sebelum kartu bergerak, dan hilang begitu kartu sampai.
        val end = (HeroReactionMath.WEB_ATTACH_MS + HeroReactionMath.WEB_PULL_MS).toFloat()
        assertEquals(0f, HeroReactionMath.webReach(HeroReactionMath.WEB_SHOOT_MS - 1f), 0f)
        assertEquals(1f, HeroReactionMath.webReach(HeroReactionMath.WEB_ATTACH_MS.toFloat()), 0f)
        assertEquals(1f, HeroReactionMath.webReach(end - 1f), 0f)
        assertEquals(0f, HeroReactionMath.webReach(end), 0f)
        val reach = (0..HeroReactionMath.WEB_ATTACH_MS).map { HeroReactionMath.webReach(it.toFloat()) }
        assertTrue("terulur, tidak pernah surut", reach.zipWithNext().all { (a, b) -> b >= a })
        val hand = HeroReactionMath.webHand(standing[0], 12, k, true)
        val far = HeroReactionMath.webTarget(areaW * 0.25f, 0f, areaW, areaH, true)
        val home = HeroReactionMath.webTarget(0f, 0f, areaW, areaH, true)
        assertTrue("memendek saat kartu pulang", gap(far, hand) > gap(home, hand))
        // Kartu tidak pernah mundur selama ditarik, dan berhenti tepat di tengah.
        val pull = (0..100).map { HeroReactionMath.webPull(it / 100f) }
        assertEquals(0f, pull.first(), 0f)
        assertEquals(1f, pull.last(), 0f)
        assertTrue(pull.zipWithNext().all { (a, b) -> b >= a - 1e-5f && b - a < 0.08f })
    }

    @Test
    fun thorBoltRunsFromHisBladeAndFlickers() {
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
        val act = SwipeActData.THOR_STRIKE
        for (onRight in listOf(false, true)) {
            val foot = HeroReactionMath.thorPos(areaW, areaH, k, onRight)
            val side = if (onRight) -1 else 1
            assertTrue("di pojoknya", foot.x * side < 0f && abs(foot.x) < areaW / 2f)
            val tip = HeroReactionMath.boltFrom(foot, 8, k, onRight)
            assertTrue("ujung pedang menunjuk ke kartu", (tip.x - foot.x) * side > 0f && tip.y < foot.y - 30 * k)
        }
        assertTrue("petir padam sebelum Thor pergi", !HeroReactionMath.boltVisible(act.size * Move.FRAME_MS))
    }

    @Test
    fun everyHeroGathersOnTheTenthSave() {
        assertEquals(listOf(10, 20, 30), (0..30).filter(HeroReactionMath::shouldAssemble))
        for (saved in 0..30) if (HeroReactionMath.shouldAssemble(saved + 1)) assertTrue("gambarnya disiapkan dulu", HeroReactionMath.nearAssemble(saved))
        val heroes = HeroReactionMath.ASSEMBLE
        assertEquals("semua hero datang", HeroStageMath.HERO_IDS, heroes.sorted())
        val scale = 2
        for (i in heroes.indices) {
            val name = "hero ${heroes[i]}"
            val m = HeroMoveData.of(heroes[i])
            fun pose(t: Int) = HeroReactionMath.assemblePose(t.toFloat(), i, heroes, areaW, areaH, scale)
            assertTrue("$name datang dari luar layar", abs(pose(0).foot.x) > areaW / 2f + 20)
            assertTrue("$name pergi", pose(HeroReactionMath.ASSEMBLE_TOTAL_MS).foot.y.let { it > areaH / 2f + 60 * scale || it < -areaH / 2f })
            for (t in 0..HeroReactionMath.ASSEMBLE_TOTAL_MS step 10) {
                val p = pose(t)
                assertTrue("$name sel ${p.cell}", p.cell in 0 until m.cells)
                if (t in 900..2100) {
                    assertTrue("$name di layar", abs(p.foot.x) < areaW / 2f)
                    assertTrue("$name di atas lantai", p.foot.y <= floor + 0.5f)
                    assertEquals("$name menghadap ke tengah", p.foot.x > 1f, p.left)
                }
            }
            if (Move.HOVER in m) continue
            // Yang berpijak hanya berpindah selama kakinya di udara.
            val air = m[Move.LEAP].cells.toSet() + (0..99).map { m.leapCell(it / 100f) }
            for (t in 0 until HeroReactionMath.ASSEMBLE_TOTAL_MS step 10) {
                val a = pose(t)
                val b = pose(t + 10)
                if (a.cell !in air && b.cell !in air) assertEquals("$name bergeser pada $t ms", a.foot, b.foot)
            }
        }
    }

    @Test
    fun theLastPageShowsEveryPictureOfEverySheetWithoutAJump() {
        val sheets = HeroSwipeAssets.END_TURNS
        val total = sheets.sumOf { (2L * it.frameCount - 1) * it.durationsMs[0] }
        val turns = (0L until total step 10).map { HeroReactionMath.sheetTurn(it, sheets) }
        for ((i, s) in sheets.withIndex()) {
            assertEquals((0 until s.frameCount).toSet(), turns.filter { it.sheet == i }.map { it.frame }.toSet())
        }
        for ((a, b) in turns.zipWithNext()) {
            if (a.sheet == b.sheet) assertTrue(kotlin.math.abs(a.frame - b.frame) <= 1) else assertEquals(0 to 0, a.frame to b.frame)
        }
        assertEquals("putaran berikutnya mulai dari awal", 0 to 0, HeroReactionMath.sheetTurn(total, sheets).let { it.sheet to it.frame })
        assertEquals(100, HeroSwipeAssets.STRANGE_MANDALA.frameCount)
        assertEquals(100, HeroSwipeAssets.STRANGE_GATE.frameCount)
        assertEquals("frame 101 sampai 172", 72, HeroSwipeAssets.IRON_MAN_STONES.frameCount)
    }

    @Test
    fun ironManIntroPlaysEveryFrameInOrder() {
        val frames = (0..HeroReactionMath.INTRO_TOTAL_MS step 5).map { HeroReactionMath.introFrame(it.toFloat()) }
        assertEquals(0, frames.first())
        assertEquals(HeroSwipeAssets.IRON_MAN_LAND.frameCount - 1, frames.last())
        assertTrue("frame tidak pernah mundur", frames.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(HeroSwipeAssets.IRON_MAN_LAND.frameCount, frames.toSet().size)
        assertTrue("tidak ada gambar yang tertahan lebih dari 50 ms", frames.drop(HeroReactionMath.INTRO_DROP_MS / 5 + 1).dropLast(1).groupBy { it }.values.all { it.size * 5 <= 55 })
        val h = 39f * 7
        assertTrue(HeroReactionMath.introPos(0f, areaW, areaH, 42f * 7, h).y + h / 2f <= -areaH / 2f)
        assertEquals(areaH / 2f - h / 2f, HeroReactionMath.introPos(1000f, areaW, areaH, 42f * 7, h).y, 0.01f)
    }

    @Test
    fun reactionsNameTheHeroTheyShow() {
        for ((act, id) in listOf(
            SwipeActData.CAP_THROW to HeroStageMath.ID_CAPTAIN_AMERICA, SwipeActData.SPIDER_PULL to HeroStageMath.ID_SPIDER_MAN,
            SwipeActData.THOR_STRIKE to HeroStageMath.ID_THOR, SwipeActData.WAR_PUSH to HeroStageMath.ID_WAR_MACHINE,
        )) {
            assertEquals(act.sheet, id, act.heroId)
            assertNotNull(HeroMoveData.all[act.heroId])
        }
    }
}
