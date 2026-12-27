package id.newst

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.HeroStageMath.TapMove
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActOrder
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Cerita sepuluh hero ([ActKind.STORY]): selalu di lantai, seluruhnya terlihat, dan masing-masing dengan kalimatnya sendiri. */
class HeroStoryTest : HeroWorldTestBase() {
    private val tellers = HeroStageMath.STORY_IDS.map(::idx)
    private val spider = idx(HeroStageMath.ID_SPIDER_MAN)

    private fun story(asked: Boolean = true) = ActOrder(AnimType.ULTIMATE, asked = asked, kind = ActKind.STORY)

    /** Dari mana pun ia berdiri dan ke mana pun ia menghadap, tidak ada bagian ceritanya yang terpotong tepi layar. */
    @Test
    fun theWholeStoryStaysOnTheScreen() {
        val world = world()
        world.mode = DesktopMode.AUTO
        world.quiet = true
        for (i in tellers) for (left in listOf(true, false)) for (step in 1..9 step 2) {
            val b = world.bodies[i]
            world.stand(i, w * step / 10, facingLeft = left)
            world.perform(i, story())
            val name = "${world.name(i)} di $step/10, hadap ${if (left) "kiri" else "kanan"}"
            assertTrue("$name mulai", world.runUntil(9_000) { world.kind(i) == ActKind.STORY } > 0)
            assertFalse("$name di lantai", b.aloft)
            assertEquals(name, bar.topAt(b.x), b.y, 0.6f)
            val act = b.act!!
            val behind = (if (b.facingLeft) w - b.x else b.x) / world.unit
            val ahead = w / world.unit - behind
            assertTrue("$name: $behind di belakang, butuh ${act.back}", behind >= act.back)
            assertTrue("$name: $ahead di depan, butuh ${act.front}", ahead >= act.front)
        }
    }

    /** Yang sedang terbang mendarat dulu, dan sesudah ceritanya kembali ke langit. */
    @Test
    fun flyersLandToTellTheirStory() {
        val world = world(crowd = everyone).apply { mode = DesktopMode.REST }
        world.run(1_000)
        for (i in tellers.filter { it in flyers }) {
            val b = world.bodies[i]
            assertTrue(world.name(i), b.aloft)
            world.tapped(i, TapMove.FINALE)
            assertTrue("${world.name(i)} mendarat", world.runUntil(5_000) { world.kind(i) == ActKind.STORY } > 0)
            assertEquals(BodyPhase.STAND, b.phase)
            assertTrue("${world.name(i)} terbang lagi", world.runUntil(20_000) { b.phase == BodyPhase.FLY } > 0)
        }
    }

    @Test
    fun eachOfThemSaysHisOwnLineOnce() {
        val world = world().apply { mode = DesktopMode.REST }
        world.run(500)
        for (i in tellers) {
            world.stand(i, w / 2)
            world.perform(i, story(asked = false))
            assertTrue(world.runUntil(4_000) { world.kind(i) == ActKind.STORY } > 0)
            val mark = world.bodies[i].act!!.marks.single { it.talks }
            var spoken = 0
            var turns = 0
            var before = -1
            world.runUntil(12_000) {
                if (world.speaker == i) {
                    assertEquals(HeroStageMath.lineOf(world.heroes[i]), world.saying)
                    if (before != i) {
                        turns++
                        assertEquals("${world.name(i)} bicara tepat waktunya", mark.frame.toFloat(), world.bodies[i].actFrame.toFloat(), 2f)
                    }
                    spoken += 33
                }
                before = world.speaker
                world.kind(i) == null && world.speaker != i // kalimat penutup boleh selesai sesudah gerakannya
            }
            assertEquals("${world.name(i)} bicara sekali", 1, turns)
            assertTrue("${world.name(i)}: $spoken ms", spoken in 1_300..2_300)
            world.run(2_500)
            assertEquals(-1, world.speaker)
        }
    }

    /** Hero lain menyingkir dari sasaran, dron, dan laser di kanan kirinya. Panggungnya penuh, jadi satu boleh terjepit. */
    @Test
    fun theOthersLeaveRoomForTheStory() {
        for (i in tellers) {
            val world = world(seed = 3)
            world.quiet = true
            world.run(4_000)
            world.stand(i, w / 2)
            world.perform(i, story())
            assertTrue(world.runUntil(4_000) { world.kind(i) == ActKind.STORY } > 0)
            world.run(3_000)
            val near = world.roster.filter { it != i && !world.bodies[it].aloft && abs(world.bodies[it].x - world.bodies[i].x) < 60 * u }
            assertTrue("${world.name(i)}: terlalu dekat ${near.map { world.name(it) }}", near.size <= 1)
        }
    }

    /** Lima ketukan: ceritanya, lalu pamungkas atau gerakannya yang biasa, lalu ceritanya lagi. */
    @Test
    fun fiveTapsAlternateTheStoryWithTheUsualFinale() {
        val world = world().apply { mode = DesktopMode.REST }
        for (i in tellers) {
            val b = world.bodies[i]
            val played = List(4) {
                world.stand(i, w / 2)
                world.tapped(i, TapMove.FINALE)
                world.runUntil(5_000) { world.kind(i) != null || b.moving }
                world.kind(i).also { world.runUntil(20_000) { b.act == null && !b.moving && b.queued == null } }
            }
            val usual = if (i == spider) null else if (ActKind.FINALE in b.acts) ActKind.FINALE else ActKind.SKILL
            assertEquals(world.name(i), listOf(ActKind.STORY, usual, ActKind.STORY, usual), played)
        }
    }

    /** Dengan sendirinya setiap hero mendapat gilirannya, berselang-seling dengan Doctor Strange dan kawan-kawan. */
    @Test
    fun everyHeroGetsHisTurn() {
        val world = world()
        val shows = mutableListOf<Int>()
        var last = false
        world.run(900_000) {
            val now = world.roster.firstOrNull { world.bodies[it].act?.isShow == true }
            if (now != null && !last) shows += world.heroes[now]
            last = now != null
        }
        assertEquals("$shows", HeroStageMath.STORY_IDS.toSet(), shows.filter { it in HeroStageMath.STORY_IDS }.toSet())
        assertTrue("$shows", shows.zipWithNext().none { (a, b) -> (a in HeroStageMath.STAR_IDS) == (b in HeroStageMath.STAR_IDS) })
    }
}
