package id.hpdealfinder

import id.hpdealfinder.pixelengine.data.AtlasLayout
import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.data.HeroActionSheets
import id.hpdealfinder.pixelengine.engine.AnimType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tempo aksi hero: jeda harus jatuh di frame kunci, dan aksi tetap singkat. */
class HeroTimingTest {
    /** Hero yang serangannya masih dari atlas 80x80; hero dengan sheet sendiri dites di HeroActionSheetsTest. */
    private val atlasHeroes = CharacterCatalog.characters.filter { HeroActionSheets.of(it.id).isEmpty() }

    private fun holds(id: Int, type: AnimType) =
        CharacterCatalog.characters.first { it.id == id }.animations.getValue(type).frames.map { it.holdTicks }

    @Test
    fun attackHoldsWindupAndImpact() {
        atlasHeroes.forEach { hero ->
            val h = holds(hero.id, AnimType.ATTACK)
            assertTrue(hero.name, h[AtlasLayout.ATTACK_WINDUP] >= 2 && h[AtlasLayout.ATTACK_IMPACT] == 2)
            assertTrue(hero.name, hero.animations.getValue(AnimType.ATTACK).cycleMs in 400..850)
        }
    }

    @Test
    fun heavyHeroesWindUpLonger() {
        assertEquals(3, holds(10, AnimType.ATTACK)[AtlasLayout.ATTACK_WINDUP])
        assertEquals(2, holds(12, AnimType.ATTACK)[AtlasLayout.ATTACK_WINDUP])
    }

    @Test
    fun ultimateHoldsChargeThenFlash() {
        atlasHeroes.forEach { hero ->
            val h = holds(hero.id, AnimType.ULTIMATE)
            assertEquals(hero.name, h.max(), h[AtlasLayout.ULTIMATE_CHARGED])
            assertEquals(hero.name, 2, h[AtlasLayout.ULTIMATE_FLASH])
        }
    }
}
