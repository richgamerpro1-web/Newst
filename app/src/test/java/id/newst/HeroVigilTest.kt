package id.newst

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActOrder
import id.newst.ui.components.desktop.DesktopHeroWorld
import id.newst.ui.components.desktop.DesktopMode
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.HeroVoiceMath
import id.newst.ui.components.desktop.MournData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Iron Man mengorbankan diri: yang lain berjalan ke hadapannya, berlutut, terisak, berdoa bergiliran, lalu bangkit bersamanya. */
class HeroVigilTest : HeroWorldTestBase() {
    private val iron = idx(HeroStageMath.ID_IRON_MAN)
    private val prayers = mutableListOf<Pair<Int, Boolean>>()

    private fun stage(crowd: Int = everyone, seed: Int = 7): DesktopHeroWorld =
        DesktopHeroWorld(HeroStageMath.HERO_IDS, 7, seed, onPray = { i, asked -> prayers += i to asked }).also {
            it.setRoster(crowd)
            it.updateWorld(w, h, u, dp(120f), normal)
        }

    private fun DesktopHeroWorld.sacrifice(asked: Boolean = true) {
        run(600)
        perform(iron, ActOrder(AnimType.ULTIMATE, asked = asked, kind = ActKind.SCENE))
        assertTrue(runUntil(4_000) { kind(iron) == ActKind.SCENE } > 0)
    }

    private fun DesktopHeroWorld.others() = roster - iron

    @Test
    fun everyoneWalksUpFacesHimAndKneels() {
        for (crowd in listOf(3, 6, everyone)) for (seed in listOf(7, 21)) {
            val world = stage(crowd, seed)
            world.sacrifice()
            val before = world.others().associateWith { world.bodies[it].walked }
            assertTrue("$crowd hero, benih $seed", world.runUntil(21_000) { world.others().all(world::weeping) } > 0)
            for (i in world.others()) {
                val b = world.bodies[i]
                assertEquals(world.name(i), ActKind.MOURN, world.kind(i))
                assertEquals("${world.name(i)} menghadap Iron Man", world.bodies[iron].x < b.x, b.facingLeft)
                assertTrue("${world.name(i)} tidak menimpanya", abs(b.x - world.bodies[iron].x) > dp(24f))
                assertFalse("${world.name(i)} di lantai", b.aloft)
            }
            assertTrue("ada yang berjalan mendekat", world.others().any { world.bodies[it].walked > before.getValue(it) + 20f })
            assertEquals("Iron Man belum kembali", ActKind.SCENE, world.kind(iron))
            assertTrue(world.bodies[iron].actFrame in DesktopHeroWorld.VANISHES_AT..DesktopHeroWorld.GONE.last)
        }
    }

    @Test
    fun spiderManIsAlwaysInFront() {
        val spider = idx(HeroStageMath.ID_SPIDER_MAN)
        for (crowd in listOf(6, everyone)) for (seed in 1..16) {
            val world = stage(crowd, seed)
            world.sacrifice()
            assertTrue("$crowd hero, benih $seed", world.runUntil(21_000) {
                assertEquals("tidak tertutup siapa pun", spider, world.drawOrder().last())
                world.others().all(world::weeping)
            } > 0)
            fun distance(i: Int) = abs(world.bodies[i].x - world.bodies[iron].x)
            val side = world.others().filter { (world.bodies[it].x < world.bodies[iron].x) == (world.bodies[spider].x < world.bodies[iron].x) }
            assertEquals("$crowd hero, benih $seed: paling dekat di sisinya", spider, side.minByOrNull(::distance))
            assertTrue("$crowd hero, benih $seed: ${distance(spider) / u}", distance(spider) < dp(50f))
        }
    }

    @Test
    fun startingAGameEndsTheMourningAndNobodyMournsDuringOne() {
        val world = stage()
        world.sacrifice()
        assertTrue(world.runUntil(21_000) { world.others().all(world::weeping) } > 0)
        assertTrue(world.play.start(HeroGame.BALL))
        assertFalse(world.mourning)
        assertTrue("semua bangkit dan ikut bermain", world.runUntil(8_000) { world.others().none { world.kind(it) == ActKind.MOURN } } > 0)
        assertEquals(HeroGame.BALL, world.play.game)

        world.perform(iron, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
        assertTrue(world.runUntil(6_000) { world.kind(iron) == ActKind.SCENE } > 0)
        assertFalse("permainannya tidak dihentikan duka", world.mourning)
    }

    @Test
    fun nobodyKneelsBeforeHeIsGone() {
        val world = stage()
        world.sacrifice()
        while (world.bodies[iron].actFrame < DesktopHeroWorld.VANISHES_AT) {
            assertTrue(world.others().none { world.kind(it) == ActKind.MOURN })
            world.run(33)
        }
    }

    @Test
    fun eachPraysOnceWithHisOwnWordsThenEveryoneRises() {
        val world = stage()
        world.sacrifice()
        val lines = LinkedHashMap<Int, String>()
        val took = world.runUntil(45_000) {
            val i = world.speaker
            if (i >= 0 && i != iron) {
                lines.putIfAbsent(i, world.saying)
                assertTrue("${world.name(i)} berdoa sambil berlutut", world.kind(i) == ActKind.MOURN)
            }
            world.kind(iron) == null
        }
        assertTrue("adegannya selesai: $took ms", took in 24_000..41_000)
        assertEquals("semua berdoa tepat satu kali", world.others().sorted(), prayers.map { it.first }.sorted())
        assertTrue(prayers.all { it.second })
        assertEquals(world.others().toSet(), lines.keys)
        assertEquals("doanya berbeda-beda", lines.size, lines.values.toSet().size)
        for ((i, line) in lines) assertEquals(HeroStageMath.prayersOf(world.heroes[i]).first(), line)
        assertTrue("semua bangkit lagi", world.runUntil(3_000) { world.others().none { world.kind(it) == ActKind.MOURN } } > 0)
        // Hidup berjalan lagi: ada yang berjalan atau terbang.
        assertTrue(world.runUntil(6_000) { world.others().any { world.bodies[it].moving } } > 0)
    }

    @Test
    fun thorPromisesValhalla() = assertTrue("Valhalla" in HeroStageMath.prayersOf(HeroStageMath.ID_THOR).single())

    /** Sesudah jentikan, Spider-Man bicara paling dulu: dua balon pendek dengan jeda, masing-masing cukup lama untuk dibaca. */
    @Test
    fun spiderManSpeaksFirstAfterTheSnapInTwoShortBubbles() {
        val spider = idx(HeroStageMath.ID_SPIDER_MAN)
        for (crowd in listOf(6, everyone)) for (seed in listOf(7, 21)) {
            val world = stage(crowd, seed)
            world.sacrifice()
            val said = mutableListOf<Triple<Int, String, Int>>()
            world.runUntil(45_000) {
                val now = if (world.speaker in world.others()) world.speaker to world.saying else null
                if (now != null) {
                    assertTrue("sesudah Iron Man hilang", world.bodies[iron].actFrame >= DesktopHeroWorld.VANISHES_AT || world.kind(iron) == null)
                    if (said.lastOrNull()?.let { it.first to it.second } != now) said += Triple(now.first, now.second, 0)
                    said[said.lastIndex] = said.last().copy(third = said.last().third + 33)
                }
                world.kind(iron) == null
            }
            assertEquals("yang pertama bicara", listOf(spider, spider), said.take(2).map { it.first })
            assertEquals(HeroStageMath.prayersOf(HeroStageMath.ID_SPIDER_MAN), said.take(2).map { it.second })
            assertEquals("tidak bicara lagi sesudahnya", 2, said.count { it.first == spider })
            for ((_, line, long) in said.take(2)) {
                assertTrue(line, line.length < 40)
                assertTrue("$line tampil $long ms", long in 1_400..3_500)
            }
        }
    }

    /** Urutannya: kalimat armadanya, kalimatnya sendiri, jentikan, hancur jadi partikel, lalu tersusun lagi; bagian yang diulang seluruhnya di antara hancur dan tersusun. */
    @Test
    fun theSacrificeHappensInOrder() {
        val act = HeroActData.of(HeroStageMath.ID_IRON_MAN).getValue(ActKind.SCENE)
        val (fleet, line, snap, vanish, back) = act.marks
        assertTrue("armadanya bicara dari atasnya", fleet.talks && fleet.y < -40 && fleet.y > act.top)
        assertTrue(line.talks && line.x == 0 && line.y == 0 && snap.quake == 3 && vanish.quake == 0 && !vanish.talks)
        assertEquals(DesktopHeroWorld.VANISHES_AT, vanish.frame)
        assertEquals(DesktopHeroWorld.RETURNS_AT, back.frame)
        assertTrue(listOf(fleet, line, snap, vanish, back).zipWithNext().all { (a, b) -> a.frame < b.frame })
        assertTrue(DesktopHeroWorld.GONE.first > vanish.frame && DesktopHeroWorld.GONE.last < back.frame)
        assertTrue("tiap gambar yang diulang tampil satu tick", DesktopHeroWorld.GONE.all { act.hold[it] == 1 })
    }

    @Test
    fun theyRiseOnlyWhenHeComesBack() {
        val world = stage(6)
        world.sacrifice()
        assertTrue(world.runUntil(21_000) { world.others().all(world::weeping) } > 0)
        assertTrue(world.runUntil(30_000) { world.others().any { !world.weeping(it) } } > 0)
        assertTrue("gambar ${world.bodies[iron].actFrame}", world.bodies[iron].actFrame >= DesktopHeroWorld.RETURNS_AT)
    }

    @Test
    fun touchingAMournerCallsOnlyHimAway() {
        val world = stage(6)
        world.sacrifice()
        assertTrue(world.runUntil(21_000) { world.others().all(world::weeping) } > 0)
        val cap = idx(HeroStageMath.ID_CAPTAIN_AMERICA)
        world.tapped(cap, HeroStageMath.TapMove.QUICK)
        assertTrue(world.runUntil(1_500) { world.kind(cap) == ActKind.QUICK } > 0)
        assertTrue((world.others() - cap).all(world::weeping))
        assertTrue("sisanya tetap selesai", world.runUntil(30_000) { world.kind(iron) == null } > 0)
        assertFalse(cap in prayers.map { it.first } && prayers.count { it.first == cap } > 1)
    }

    @Test
    fun takingIronManAwayFreesEveryone() {
        for (break_ in listOf<(DesktopHeroWorld) -> Unit>({ it.pickUp(iron) }, { it.shake() }, { it.assemble() }, { it.tapped(iron, HeroStageMath.TapMove.STYLE) }, { it.setRoster(3) })) {
            val world = stage(6)
            world.sacrifice()
            assertTrue(world.runUntil(21_000) { world.others().all(world::weeping) } > 0)
            break_(world)
            assertTrue(world.runUntil(3_000) { world.others().none(world::weeping) } > 0)
        }
    }

    @Test
    fun inRestModeTheyKneelWhereTheyStand() {
        for (crowd in listOf(6, everyone)) for (seed in 1..8) {
            val world = stage(crowd, seed)
            world.mode = DesktopMode.REST
            val walkersHere = world.others().filter { it in walkers }
            world.sacrifice()
            val at = walkersHere.associateWith { world.bodies[it].x }
            assertTrue("$crowd hero, benih $seed", world.runUntil(21_000) { world.others().all(world::weeping) } > 0)
            for (i in walkersHere) assertTrue(world.name(i), abs(world.bodies[i].x - at.getValue(i)) < dp(90f))
        }
    }

    @Test
    fun aloneHeVanishesAndReturns() {
        val world = stage(6)
        val solo = DesktopHeroWorld(listOf(HeroStageMath.ID_IRON_MAN), 0, 7).also { it.updateWorld(w, h, u, dp(120f), normal) }
        solo.run(600)
        solo.perform(0, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
        assertTrue(solo.runUntil(3_000) { solo.kind(0) == ActKind.SCENE } > 0)
        assertTrue(solo.runUntil(17_000) { solo.kind(0) == null } in 13_500..15_500)
        assertNull(world.kind(iron))
    }

    @Test
    fun theHeldPosesLoopAndMeetTheRestOfTheAct() {
        assertEquals(HeroStageMath.HERO_IDS.toSet() - HeroStageMath.ID_IRON_MAN, MournData.all.keys)
        for ((id, m) in MournData.all) {
            val loop = m.act.loop!!
            assertTrue("$id", loop.first > 8 && loop.last < m.act.size - 8)
            assertEquals("$id: mulai dan berakhir di pose yang sama", m.act.cells.first(), m.act.cells.last())
            assertTrue("$id: matanya di badan", m.eyeY in m.act.top..-10 && m.eyeX in -m.act.back..m.act.front)
        }
    }

    @Test
    fun everyVoiceIsItsOwnAndNeverClipsOrClicks() {
        val pitches = MournData.all.keys.map { HeroVoiceMath.of(it).pitch }
        assertEquals(pitches.size, pitches.toSet().size)
        val waves = MournData.all.keys.map(HeroVoiceMath::prayer)
        for (wave in waves) {
            val seconds = wave.size / HeroVoiceMath.RATE.toFloat()
            assertTrue("$seconds detik", seconds in 1f..2.1f)
            assertTrue("tidak pecah", wave.maxOf { abs(it.toInt()) } in 12_000..20_000)
            assertTrue("mulai dan berakhir hening", abs(wave.first().toInt()) < 60 && abs(wave.last().toInt()) < 60)
            // Loncatan antarcontoh yang besar terdengar sebagai klik.
            assertTrue((1 until wave.size).maxOf { abs(wave[it] - wave[it - 1]) } < 9_000)
        }
        assertEquals(waves.size, waves.map { it.contentHashCode() }.toSet().size)
        val snap = HeroVoiceMath.snap()
        assertTrue(snap.maxOf { abs(it.toInt()) } in 12_000..20_000 && abs(snap.first().toInt()) < 60 && abs(snap.last().toInt()) < 60)
    }
}
