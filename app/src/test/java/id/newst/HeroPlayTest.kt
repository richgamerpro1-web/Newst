package id.newst

import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroWorld
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.HeroPlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Main bareng: tiap permainan benar-benar dimainkan heronya, menanggapi jari, dan selesai sendiri. */
class HeroPlayTest : HeroWorldTestBase() {
    private fun started(game: HeroGame, crowd: Int = everyone, seed: Int = 7): DesktopHeroWorld = world(crowd, seed).also {
        it.run(1_500)
        assertTrue(it.play.start(game))
        assertEquals(game, it.play.game)
    }

    /** Semuanya kembali seperti biasa: tidak ada mainan, balon, atau tujuan permainan yang tertinggal. */
    private fun DesktopHeroWorld.assertBackToNormal(what: String) {
        assertNull(what, play.game)
        assertEquals(what, 0f, play.left)
        assertTrue("$what: percikannya habis", runUntil(3_000) { !play.visible } > 0)
        run(6_000)
        for (i in roster) {
            val b = bodies[i]
            assertTrue("$what: ${name(i)} ${b.phase}", b.phase != BodyPhase.FLOAT && b.pace == 0f)
        }
        val before = roster.map { bodies[it].walked }
        run(9_000)
        assertTrue("$what: hero kembali jalan-jalan sendiri", roster.indices.count { bodies[roster[it]].walked > before[it] } >= roster.size / 2)
    }

    @Test
    fun everyGameEndsByItselfAndTheHeroesGoBackToTheirOwnBusiness() {
        for (game in HeroGame.entries) for (seed in 1..4) {
            val world = started(game, seed = seed)
            val took = world.runUntil(game.seconds * 1000 + 1_000) { world.play.game == null }
            assertTrue("$game selesai sendiri", took > 0)
            world.assertBackToNormal("$game putaran $seed")
        }
    }

    @Test
    fun anyGameCanBeStoppedOrReplacedAtAnyMoment() {
        for (game in HeroGame.entries) for (after in listOf(100, 1_700, 5_300)) {
            val world = started(game)
            world.run(after)
            val next = HeroGame.entries[(game.ordinal + 1) % HeroGame.entries.size]
            assertTrue(world.play.start(next))
            assertEquals(next, world.play.game)
            world.run(900)
            world.play.stop()
            world.assertBackToNormal("$game lalu $next setelah $after")
        }
    }

    @Test
    fun withoutHeroesThereIsNothingToPlayWith() {
        val world = world(crowd = 0)
        assertFalse(world.play.start(HeroGame.BALL))
        assertNull(world.play.game)
        // Hero disembunyikan di tengah permainan: permainannya ikut selesai.
        val other = started(HeroGame.BALLOON)
        other.run(4_000)
        other.setRoster(0)
        assertNull(other.play.game)
    }

    @Test
    fun heroesChaseTheBallKickItAndHeadIt() {
        val world = started(HeroGame.BALL)
        var kicks = 0
        var highest = Float.MAX_VALUE
        val kickers = HashSet<Int>()
        var was = emptySet<Int>()
        world.run(30_000) {
            val now = world.roster.filter { world.kind(it) == ActKind.KICK }.toSet()
            kicks += (now - was).size
            kickers += now
            was = now
            if (kicks > 0) highest = minOf(highest, world.play.ballY)
        }
        assertTrue("$kicks tendangan", kicks >= 4)
        assertTrue("bergantian: $kickers", kickers.size >= 2)
        assertTrue("bolanya melambung", highest < world.floor.top - 90f * u)
    }

    @Test
    fun everyBallGameHasKicksAndTheFlyersComeDownToPlay() {
        val flyers = HashSet<Int>()
        for (seed in 1..20) {
            val world = world(seed = seed, heroOfDay = 1 + seed % everyone)
            world.run(2_000)
            world.play.start(HeroGame.BALL)
            var kicks = 0
            var was = emptySet<Int>()
            world.run(30_000) {
                val now = world.roster.filter { world.kind(it) == ActKind.KICK }.toSet()
                assertTrue("menendang bergantian, tidak saling menutupi", now.size <= 1)
                kicks += (now - was).size
                was = now
                now.filter { world.bodies[it].flyer }.forEach { flyers += world.heroes[it] }
            }
            // Bolanya tidak disundul terus-menerus: selalu ada yang turun sampai bisa ditendang.
            assertTrue("permainan $seed hanya $kicks tendangan", kicks >= 2)
        }
        assertEquals("semua yang terbang pernah ikut menendang", setOf(1, 2, 3, 5), flyers)
    }

    @Test
    fun theBallFollowsTheFingerAndFliesWhereItIsThrown() {
        val world = started(HeroGame.BALL)
        val play = world.play
        assertFalse("sentuhan jauh dari bola bukan urusan permainan", play.grab(play.ballX + dp(60f), play.ballY))
        assertTrue(play.grab(play.ballX, play.ballY))
        play.drag(dp(180f), dp(400f))
        world.run(500)
        assertEquals("diam di jari", dp(180f) to dp(400f), play.ballX to play.ballY)
        play.release(dp(600f), -dp(200f))
        world.run(200)
        assertTrue("terlempar ke kanan", play.ballX > dp(230f))
        // Diketuk saja: melambung.
        assertTrue(play.grab(play.ballX, play.ballY))
        val from = play.ballY
        play.release(0f, 0f)
        world.run(200)
        assertTrue("diketuk = melambung", play.ballY < from - dp(20f))
    }

    @Test
    fun everyoneRunsAfterTheLight() {
        val world = started(HeroGame.LIGHT)
        val play = world.play
        for (x in listOf(dp(90f), dp(260f))) {
            play.grab(play.lightX, play.lightY)
            play.drag(x, world.floor.top - dp(30f))
            var jumped = 0
            world.run(6_000) { jumped += walkers.count { world.bodies[it].phase == BodyPhase.HOP && world.bodies[it].hopArc > 8f } }
            assertTrue("cahayanya di jari", abs(play.lightX - x) < dp(3f))
            val far = world.roster.map { abs(world.bodies[it].x - x) }.average()
            assertTrue("berkumpul di sekitarnya: $far", far < dp(75f))
            assertTrue("meloncat menangkapnya", jumped > 0)
        }
        play.release(0f, 0f)
    }

    @Test
    fun heroesCatchTheStarsAndSoCanTheFinger() {
        val world = started(HeroGame.STARS)
        val play = world.play
        assertTrue(world.runUntil(3_000) { play.stars.isNotEmpty() } > 0)
        val star = play.stars.first()
        assertTrue(play.grab(star.x, star.y))
        assertFalse("bintangnya pecah", star in play.stars)
        assertFalse("tidak ada yang dipegang", play.grabbed)
        var caught = 0
        var known = emptySet<Any>()
        world.run(18_000) {
            val now = play.stars.toSet<Any>()
            caught += (known - now).count { (it as id.newst.ui.components.desktop.FallingStar).y < world.floor.top - dp(6f) }
            known = now
        }
        assertTrue("$caught bintang tertangkap", caught >= 8)
    }

    @Test
    fun balloonsLiftTheHeroesUntilTheyArePopped() {
        val world = started(HeroGame.BALLOON)
        val play = world.play
        world.run(7_000)
        val up = world.roster.filter { world.bodies[it].phase == BodyPhase.FLOAT }
        assertTrue("$up terangkat", up.size in 3..HeroPlay.MAX_BALLOONS)
        assertTrue("hanya yang tidak bisa terbang", up.none { it in flyers })
        val balloon = play.balloons.minBy { it.y }
        val i = balloon.hero
        assertTrue("sudah tinggi", world.bodies[i].y < world.floor.top - dp(80f))
        assertTrue(play.grab(balloon.x, balloon.y))
        world.run(66)
        assertEquals(BodyPhase.AIR, world.bodies[i].phase)
        assertTrue("mendarat", world.runUntil(3_000) { world.bodies[i].phase == BodyPhase.STAND } > 0)
        // Heronya sendiri diketuk: balonnya juga meletus.
        val other = world.roster.first { world.bodies[it].phase == BodyPhase.FLOAT }
        world.tapped(other, HeroStageMath.TapMove.SKILL)
        assertEquals(BodyPhase.AIR, world.bodies[other].phase)
        // Diangkat jari: balonnya lepas dan terbang sendiri.
        assertTrue(world.runUntil(6_000) { world.roster.any { world.bodies[it].phase == BodyPhase.FLOAT } } > 0)
        val third = world.roster.first { world.bodies[it].phase == BodyPhase.FLOAT }
        assertTrue(world.pickUp(third))
        world.run(66)
        assertTrue(play.balloons.none { it.hero == third })
        assertTrue(play.balloons.any { it.hero < 0 })
        world.release(0f, 0f)
    }

    @Test
    fun theRaceHasACountdownAWinnerAndListensToTheFinger() {
        var cheered = 0
        for (seed in 1..6) {
            val world = started(HeroGame.RACE, seed = seed)
            val play = world.play
            val seen = LinkedHashSet<Int>()
            assertTrue(world.runUntil(9_000) { seen += play.countdown; play.countdown == 0 } > 0)
            assertEquals("hitungan mundur", listOf(3, 2, 1, 0), seen.filter { it >= 0 })
            val favourite = play.racers.first() // garis mulainya paling belakang
            var first = -1
            val mark = play.finishX
            var champion = false
            for (n in 0 until 400) {
                if (n % 6 == 0) world.tapped(favourite, HeroStageMath.TapMove.SKILL)
                world.run(33)
                if (first < 0) first = play.racers.firstOrNull { world.bodies[it].x >= mark } ?: -1
                if (first >= 0 && world.kind(first) == ActKind.JOY) champion = true
                if (play.game == null) break
            }
            assertEquals("yang diketuk terus menang (putaran $seed)", favourite, first)
            if (champion) cheered++
        }
        assertEquals("juaranya bersorak", 6, cheered)
    }

    @Test
    fun everyoneDancesToTheSameBeat() {
        val world = started(HeroGame.DANCE)
        var most = 0
        world.run(9_000) {
            val dancers = world.roster.filter { world.kind(it) == ActKind.DANCE }
            most = maxOf(most, dancers.size)
            assertTrue("seketukan", dancers.map { world.bodies[it].actAge % HeroPlay.BEAT }.toSet().size <= 1)
        }
        assertEquals("semua ikut", everyone, most)
    }

    @Test
    fun theWaveTravelsFromTheHeroThatIsTapped() {
        val world = started(HeroGame.WAVE)
        world.run(5_000)
        world.runUntil(6_000) { walkers.all { world.bodies[it].act == null && world.bodies[it].next == null } }
        val from = walkers.minBy { abs(world.bodies[it].x - dp(180f)) }
        world.tapped(from, HeroStageMath.TapMove.SKILL)
        val x = world.bodies[from].x
        val at = HashMap<Int, Int>()
        var t = 0
        world.run(3_500) {
            t += 33
            for (i in walkers) if (world.kind(i) == ActKind.JOY) at.putIfAbsent(i, t)
        }
        assertTrue("${at.size} ikut", at.size >= walkers.size - 2)
        val near = at.entries.sortedBy { abs(world.bodies[it.key].x - x) }
        assertTrue("yang dekat lebih dulu", near.take(3).map { it.value }.average() < near.takeLast(3).map { it.value }.average() - 150)
    }

    @Test
    fun onTheMoonEverythingFallsSlowly() {
        fun airTime(moon: Boolean): Int {
            val world = world(crowd = everyone)
            world.run(500)
            if (moon) world.play.start(HeroGame.MOON)
            val i = idx(HeroStageMath.ID_CAPTAIN_AMERICA)
            world.stand(i, dp(180f))
            assertTrue(world.pickUp(i))
            world.dragTo(dp(180f), dp(500f))
            world.release(0f, 0f)
            return world.runUntil(8_000) { world.bodies[i].phase == BodyPhase.STAND }
        }
        val earth = airTime(false)
        val moon = airTime(true)
        assertTrue("bumi $earth ms, bulan $moon ms", earth > 0 && moon > earth * 1.8)
    }

    @Test
    fun rubbingAHeroTicklesIt() {
        val world = world()
        world.run(1_000)
        for (i in world.roster) {
            assertTrue(world.tickle(i))
            assertTrue("hati beterbangan", world.play.visible)
            if (i in walkers) assertTrue(world.name(i), world.runUntil(4_000) { world.kind(i) == ActKind.TICKLE } > 0)
            world.run(1_600)
            if (!world.bodies[i].aloft) assertTrue("selesai kegelian", world.kind(i) != ActKind.TICKLE)
        }
    }
}
