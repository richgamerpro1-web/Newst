package id.hpdealfinder

import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.ui.AppTab
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import id.hpdealfinder.ui.components.FeedCardRegistry
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.swipe.HeroSwipeAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroStageMathTest {
    private val scene = CharacterCatalog.SCENE
    private val heroes = CharacterCatalog.characters

    private fun centers(): Pair<FloatArray, FloatArray> {
        val cx = FloatArray(heroes.size) { heroes[it].anchor.x.toFloat() }
        val cy = FloatArray(heroes.size) {
            HeroStageMath.bodyCenterY(heroes[it].anchor.y, 0, heroes[it].idle.pivot.y < 0.7f)
        }
        return cx to cy
    }

    @Test
    fun transformMatchesSpriteSceneLayout() {
        // Panggung 170dp di HP 2.75x: 1080 x 467 px.
        val t = HeroStageMath.transform(1080f, 467f, scene.width, scene.height)
        assertEquals(3, t.scale)
        assertEquals(6, t.originX)
        assertEquals(12, t.originY)
        val small = HeroStageMath.transform(200f, 100f, scene.width, scene.height)
        assertEquals("skala minimal 1", 1, small.scale)
    }

    @Test
    fun everyHeroIsTappableAtItsOwnBody() {
        val (cx, cy) = centers()
        val t = HeroStageMath.transform(1080f, 467f, scene.width, scene.height)
        for (i in heroes.indices) {
            // Tap di layar tepat di pusat badan hero i -> kembali ke koordinat scene -> hero i.
            val px = t.originX + cx[i] * t.scale
            val py = t.originY + cy[i] * t.scale
            val picked = HeroStageMath.pickHero(HeroStageMath.toSceneX(px, t), HeroStageMath.toSceneY(py, t), cx, cy)
            assertEquals("hero ${heroes[i].name}", i, picked)
        }
    }

    @Test
    fun tapOnEmptySkyHitsNobody() {
        val (cx, cy) = centers()
        assertEquals(-1, HeroStageMath.pickHero(150f, 2f, cx, cy))
        assertEquals(-1, HeroStageMath.pickHero(-40f, 60f, cx, cy))
    }

    @Test
    fun bodyCenterSitsAboveFeetOrOnFloatingAnchor() {
        assertEquals(108f, HeroStageMath.bodyCenterY(138, 0, floating = false), 0f)
        assertEquals(55f, HeroStageMath.bodyCenterY(55, 0, floating = true), 0f)
        assertEquals(50f, HeroStageMath.bodyCenterY(55, -5, floating = true), 0f)
    }

    @Test
    fun tapComboAttackSpecialThenUltimate() {
        assertEquals(AnimType.ATTACK, HeroStageMath.tapAction(1))
        assertEquals(AnimType.SPECIAL, HeroStageMath.tapAction(2))
        assertEquals(AnimType.ATTACK, HeroStageMath.tapAction(3))
        assertEquals(AnimType.SPECIAL, HeroStageMath.tapAction(4))
        assertEquals(AnimType.ULTIMATE, HeroStageMath.tapAction(HeroStageMath.ULTIMATE_TAPS))
    }

    @Test
    fun heroOfTheDayVisitsEveryHeroIn13Days() {
        val n = heroes.size
        val seen = (0L until n.toLong()).map { HeroStageMath.heroOfDay(20_000L + it, n) }
        assertEquals(n, seen.toSet().size)
        assertTrue(seen.all { it in 0 until n })
        assertEquals(HeroStageMath.heroOfDay(20_441L, n), HeroStageMath.heroOfDay(20_441L, n))
        // Hari lokal: WIB (+7 jam) berganti tengah malam waktu Indonesia, bukan UTC.
        val sevenHours = 7 * 3_600_000
        assertEquals(0L, HeroStageMath.localEpochDay(0L, sevenHours))
        assertEquals(1L, HeroStageMath.localEpochDay(86_400_000L - 3_600_000L * 6, sevenHours))
        assertEquals(-1L, HeroStageMath.localEpochDay(0L, -5 * 3_600_000))
    }

    @Test
    fun everyTabHasAGuardianHero() {
        val ids = heroes.map { it.id }.toSet()
        for (tab in AppTab.entries) {
            assertTrue("tab ${tab.name}", HeroStageMath.tabHeroId(tab.name) in ids)
        }
        assertEquals(HeroStageMath.ID_VISION, HeroStageMath.tabHeroId(AppTab.AI.name))
        assertEquals(HeroStageMath.ID_CAPTAIN_AMERICA, HeroStageMath.tabHeroId(AppTab.SAVED.name))
    }

    @Test
    fun fastScrollThresholdIsInDp() {
        assertTrue(HeroStageMath.isFastScroll(1700f * 2.75f, 2.75f))
        assertTrue(HeroStageMath.isFastScroll(-1700f * 2.75f, 2.75f))
        assertFalse(HeroStageMath.isFastScroll(900f * 2.75f, 2.75f))
    }

    @Test
    fun heroIdsMatchTheCatalog() {
        val byName = heroes.associate { it.name to it.id }
        assertEquals(byName["Captain America"], HeroStageMath.ID_CAPTAIN_AMERICA)
        assertEquals(byName["Vision"], HeroStageMath.ID_VISION)
        assertEquals(byName["Thor"], HeroStageMath.ID_THOR)
        assertEquals(byName["Hulk"], HeroStageMath.ID_HULK)
        assertEquals(byName["Spider-Man"], HeroStageMath.ID_SPIDER_MAN)
        assertEquals(byName["Iron Man"], HeroStageMath.ID_IRON_MAN)
        assertEquals(byName["Black Widow"], HeroStageMath.ID_BLACK_WIDOW)
        assertEquals(byName["Black Panther"], HeroStageMath.ID_BLACK_PANTHER)
        assertEquals(byName["Falcon"], HeroStageMath.ID_FALCON)
        assertEquals(byName["War Machine"], HeroStageMath.ID_WAR_MACHINE)
        assertEquals(byName["Doctor Strange"], HeroStageMath.ID_DOCTOR_STRANGE)
        assertEquals(byName["Hawkeye"], HeroStageMath.ID_HAWKEYE)
        assertEquals(byName["Scarlet Witch"], HeroStageMath.ID_SCARLET_WITCH)
    }

    @Test
    fun thrownGroundHeroBouncesLandsOnceAndWalksHome() {
        // Captain America (117, 138) dilempar ke kanan atas.
        var s = HeroStageMath.Throw(x = 40f, y = -60f, vx = 0.3f, vy = -0.5f, phase = HeroStageMath.ThrowPhase.AIR)
        var landed = 0
        var t = 0
        while (s.phase != HeroStageMath.ThrowPhase.HOME && t < 20_000) {
            val step = HeroStageMath.stepThrow(s, 16f, false, 117, 138, scene.width, scene.height)
            if (step.landed) landed++
            s = step.state
            assertTrue("tidak menembus tanah", s.y <= 0.001f)
            assertTrue("tetap di panggung", 117 + s.x in 8f..(scene.width - 8f))
            t += 16
        }
        assertEquals(HeroStageMath.ThrowPhase.HOME, s.phase)
        assertEquals("hentakan mendarat tepat sekali", 1, landed)
        assertTrue(s.bounces in 1..3)
        assertEquals(0f, s.x, 0f)
        assertEquals(0f, s.y, 0f)
    }

    @Test
    fun thrownFloatingHeroSpringsBackToItsSpot() {
        // Doctor Strange (186, 55) melayang, dilempar ke kiri bawah.
        var s = HeroStageMath.Throw(x = -50f, y = 40f, vx = -1f, vy = 0.5f, phase = HeroStageMath.ThrowPhase.AIR)
        var t = 0
        while (s.phase != HeroStageMath.ThrowPhase.HOME && t < 10_000) {
            val step = HeroStageMath.stepThrow(s, 16f, true, 186, 55, scene.width, scene.height)
            assertFalse("hero melayang tidak 'mendarat'", step.landed)
            s = step.state
            assertTrue(186 + s.x in 8f..(scene.width - 8f))
            assertTrue(55 + s.y in 10f..(scene.height - 10f))
            t += 16
        }
        assertEquals(HeroStageMath.ThrowPhase.HOME, s.phase)
        assertTrue("kembali dalam beberapa detik", t < 5_000)
    }

    @Test
    fun heldHeroStaysOnStageAndAboveGround() {
        assertEquals(-109f to 0f, HeroStageMath.clampHeld(-500f, 300f, 117, 138, false, scene.width, scene.height))
        assertEquals(231f to -128f, HeroStageMath.clampHeld(500f, -500f, 117, 138, false, scene.width, scene.height))
        assertEquals(0f to 83f, HeroStageMath.clampHeld(0f, 500f, 186, 55, true, scene.width, scene.height))
        // Fase HOME / HELD tidak digerakkan fisika.
        val held = HeroStageMath.Throw(x = 5f, y = -5f, phase = HeroStageMath.ThrowPhase.HELD)
        assertEquals(held, HeroStageMath.stepThrow(held, 16f, false, 117, 138, scene.width, scene.height).state)
    }

    @Test
    fun releaseVelocityIsInScenePixelsAndCapped() {
        assertEquals(1f, HeroStageMath.releaseVelocity(3f, 3), 0.0001f)
        assertEquals(HeroStageMath.MAX_THROW_SPEED, HeroStageMath.releaseVelocity(30f, 3), 0f)
        assertEquals(-HeroStageMath.MAX_THROW_SPEED, HeroStageMath.releaseVelocity(-30f, 3), 0f)
    }

    @Test
    fun duetsPairTwoDifferentRealHeroesAndTakeTurns() {
        val ids = heroes.map { it.id }.toSet()
        assertTrue(HeroStageMath.DUETS.size >= 5)
        for (d in HeroStageMath.DUETS) {
            assertTrue(d.label, d.leadId in ids && d.partnerId in ids)
            assertTrue(d.label, d.leadId != d.partnerId)
            assertTrue(d.label, d.delayMs in 1..1000)
        }
        assertEquals(HeroStageMath.DUETS[0], HeroStageMath.duetAt(0))
        assertEquals(HeroStageMath.DUETS[0], HeroStageMath.duetAt(HeroStageMath.DUETS.size))
        for (n in 0..60) assertTrue(HeroStageMath.duetGapMs(n) in 13_000L..20_000L)
    }

    @Test
    fun nightAndBatterySaverRules() {
        assertTrue(HeroStageMath.isNight(22))
        assertTrue(HeroStageMath.isNight(0))
        assertTrue(HeroStageMath.isNight(4))
        assertFalse(HeroStageMath.isNight(5))
        assertFalse(HeroStageMath.isNight(12))
        assertFalse(HeroStageMath.isNight(21))
        assertTrue(HeroStageMath.batterySaver(15, charging = false, powerSaveMode = false))
        assertFalse(HeroStageMath.batterySaver(15, charging = true, powerSaveMode = false))
        assertFalse(HeroStageMath.batterySaver(16, charging = false, powerSaveMode = false))
        assertTrue(HeroStageMath.batterySaver(90, charging = true, powerSaveMode = true))
        assertFalse("nilai baterai tak terbaca", HeroStageMath.batterySaver(Int.MIN_VALUE, charging = false, powerSaveMode = false))
        assertEquals(2f, HeroStageMath.cooldownFactor(night = true, saver = false), 0f)
        assertEquals(1f, HeroStageMath.cooldownFactor(night = false, saver = false), 0f)
    }

    @Test
    fun onlyBlackWidowCanBeCarriedToTheFeed() {
        assertTrue(HeroStageMath.canLeaveStage(HeroStageMath.ID_BLACK_WIDOW))
        for (h in heroes) {
            if (h.id != HeroStageMath.ID_BLACK_WIDOW) assertFalse(h.name, HeroStageMath.canLeaveStage(h.id))
        }
        assertTrue(HeroStageMath.isCarriedOut(-1f))
        assertFalse(HeroStageMath.isCarriedOut(0f))
        assertFalse(HeroStageMath.isCarriedOut(30f))
    }

    @Test
    fun feedCardRegistryFindsTheCardUnderTheFinger() {
        val reg = FeedCardRegistry()
        reg.update("a", Rect(0f, 100f, 1080f, 400f))
        reg.update("b", Rect(0f, 400f, 1080f, 700f))
        assertEquals("a", reg.hit(Offset(500f, 250f))?.first)
        assertEquals("b", reg.hit(Offset(10f, 699f))?.first)
        assertNull("di atas kartu pertama", reg.hit(Offset(500f, 50f)))
        reg.remove("a")
        assertNull(reg.hit(Offset(500f, 250f)))
        // Posisi diperbarui saat feed digulir.
        reg.update("b", Rect(0f, 100f, 1080f, 400f))
        assertEquals("b", reg.hit(Offset(500f, 250f))?.first)
    }

    @Test
    fun pingPongLoopsWithoutJumps() {
        val seq = (0 until 12).map { HeroStageMath.pingPongFrame(it * 60L, 60, 4) }
        assertEquals(listOf(0, 1, 2, 3, 2, 1, 0, 1, 2, 3, 2, 1), seq)
        val n = HeroSwipeAssets.STRANGE_AURA.frameCount
        val frames = (0 until 400).map { HeroStageMath.pingPongFrame(it * 60L, 60, n) }
        assertTrue(frames.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) <= 1 })
        assertEquals(n - 1, frames.max())
        assertEquals(0, HeroStageMath.pingPongFrame(5_000L, 60, 1))
    }

    @Test
    fun stageYieldsToEmptyFeedButtons() {
        assertTrue(HeroStageMath.stageFits(feedEmpty = false, freeHeightDp = 0f, fontScale = 1f))
        assertTrue(HeroStageMath.stageFits(feedEmpty = true, freeHeightDp = 320f, fontScale = 1f))
        assertTrue(!HeroStageMath.stageFits(feedEmpty = true, freeHeightDp = 140f, fontScale = 1f))
        // Huruf besar butuh ruang lebih.
        assertTrue(!HeroStageMath.stageFits(feedEmpty = true, freeHeightDp = 320f, fontScale = 1.5f))
    }
}
