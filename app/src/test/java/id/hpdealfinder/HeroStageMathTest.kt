package id.hpdealfinder

import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.ui.AppTab
import id.hpdealfinder.ui.components.HeroStageMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    }
}
