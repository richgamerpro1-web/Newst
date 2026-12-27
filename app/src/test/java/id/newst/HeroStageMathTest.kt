package id.newst

import id.newst.ui.AppTab
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import id.newst.ui.components.FeedCardRegistry
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.HeroStageMath.TapMove
import id.newst.ui.components.desktop.DesktopHeroLooks
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.swipe.HeroSwipeAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroStageMathTest {
    private val heroes = HeroStageMath.HERO_IDS

    @Test
    fun tapsTakeTurnsAndTheFifthQuickTapIsTheFinale() {
        val turns = (0..5).map { HeroStageMath.tapMove(tapsInCombo = 1, turn = it) }
        assertEquals(listOf(TapMove.SKILL, TapMove.QUICK, TapMove.STYLE, TapMove.SKILL, TapMove.QUICK, TapMove.STYLE), turns)
        for (taps in 1 until HeroStageMath.ULTIMATE_TAPS) assertEquals(TapMove.SKILL, HeroStageMath.tapMove(taps, turn = 0))
        for (turn in 0..5) assertEquals(TapMove.FINALE, HeroStageMath.tapMove(HeroStageMath.ULTIMATE_TAPS, turn))
    }

    @Test
    fun anyTwoHeroesBroughtTogetherHaveADuet() {
        val thorAndCap = HeroStageMath.duetOf(HeroStageMath.ID_THOR, HeroStageMath.ID_CAPTAIN_AMERICA)
        assertEquals("pasangan aslinya, siapa pun yang diangkat", HeroStageMath.DUETS.first(), thorAndCap)
        val strangers = HeroStageMath.duetOf(HeroStageMath.ID_IRON_MAN, HeroStageMath.ID_HULK)
        assertEquals(HeroStageMath.ID_IRON_MAN to HeroStageMath.ID_HULK, strangers.lead.heroId to strangers.partner.heroId)
        assertTrue("jurus mereka tidak saling menembus", strangers.apart)
    }

    @Test
    fun heroOfTheDayVisitsEveryHeroInTurn() {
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
        val ids = heroes.toSet()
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
    fun heroIdsMatchTheirNames() {
        val byName = heroes.associateBy { DesktopHeroLooks.of(it).name }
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
    fun duetsPairTwoDifferentRealHeroesAndTakeTurns() {
        val ids = heroes.toSet()
        assertTrue(HeroStageMath.DUETS.size >= 5)
        for (d in HeroStageMath.DUETS) {
            assertTrue(d.label, d.lead.heroId in ids && d.partner.heroId in ids)
            assertTrue(d.label, d.lead.heroId != d.partner.heroId)
            assertTrue("${d.label}: yang pertama mulai lebih dulu", d.delay >= 0)
            for (part in listOf(d.lead, d.partner)) if (part.kind != null) {
                val act = HeroActData.of(part.heroId).getValue(part.kind!!)
                assertTrue("${d.label}: tick ${part.beat} di dalam aksinya", part.beat in 1 until act.ticks)
            }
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

    /** Adegan panjang: satu bintang, satu cerita, dan seterusnya. Tiap hari hero yang bercerita lebih dulu berganti. */
    @Test
    fun theLongShowsAlternateBetweenStarsAndStories() {
        val all = HeroStageMath.HERO_IDS
        val stars = HeroStageMath.STAR_IDS
        val stories = HeroStageMath.STORY_IDS
        assertEquals(all.toSet(), (stars + stories).toSet())
        assertEquals(10, stories.size)
        val turns = List(20) { HeroStageMath.showAt(it, all) }
        assertEquals(List(10) { stars[it % 4] }, turns.filterIndexed { i, _ -> i % 2 == 0 })
        assertEquals(stories, turns.filterIndexed { i, _ -> i % 2 == 1 })
        assertEquals(stories.toSet(), (0..9).map { HeroStageMath.showAt(1, all, first = it) }.toSet())
        // Hanya yang dipilih di toolbar yang mendapat giliran.
        val few = listOf(HeroStageMath.ID_HULK, HeroStageMath.ID_THOR, HeroStageMath.ID_FALCON)
        for (first in 0..13) {
            val order = List(4) { HeroStageMath.showAt(it, few, first) }
            assertEquals(listOf(HeroStageMath.ID_THOR, HeroStageMath.ID_THOR), listOf(order[0], order[2]))
            assertEquals(setOf(HeroStageMath.ID_HULK, HeroStageMath.ID_FALCON), setOf(order[1], order[3]))
        }
        assertEquals(List(5) { stars[it % 4] }, List(5) { HeroStageMath.showAt(it, stars) })
        assertEquals(stories + stories.first(), List(11) { HeroStageMath.showAt(it, stories) })
        assertNull(HeroStageMath.showAt(3, emptyList()))
    }

    @Test
    fun everyHeroSaysHisOwnLineInHisShow() {
        val lines = HeroStageMath.STORY_IDS.map { HeroStageMath.lineOf(it) }
        assertEquals(lines.size, lines.toSet().size)
        assertTrue("$lines", lines.all { it.length in 12..30 })
        assertTrue(HeroStageMath.FORESEE_LINE !in lines)
        assertEquals(HeroStageMath.FORESEE_LINE, HeroStageMath.lineOf(HeroStageMath.ID_DOCTOR_STRANGE))
        assertEquals(HeroStageMath.FLEET_LINE, HeroStageMath.lineOf(HeroStageMath.ID_IRON_MAN, 0))
        assertEquals(HeroStageMath.SNAP_LINE, HeroStageMath.lineOf(HeroStageMath.ID_IRON_MAN, 1))
    }
}
