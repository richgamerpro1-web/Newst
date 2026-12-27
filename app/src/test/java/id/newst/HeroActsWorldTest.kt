package id.newst

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.HeroStageMath.TapMove
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActLibrary
import id.newst.ui.components.desktop.ActOrder
import id.newst.ui.components.desktop.ActState
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroWorld
import id.newst.ui.components.desktop.DesktopMode
import id.newst.ui.components.desktop.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Jurus, gaya santai, dan adegan di dunia hero: kapan mulai, di mana, dan apa akibatnya bagi hero lain. */
class HeroActsWorldTest : HeroWorldTestBase() {
    private val strange = idx(HeroStageMath.ID_DOCTOR_STRANGE)
    private val iron = idx(HeroStageMath.ID_IRON_MAN)
    private val spider = idx(HeroStageMath.ID_SPIDER_MAN)
    private val thor = idx(HeroStageMath.ID_THOR)
    private val shang = idx(HeroStageMath.ID_SHANG_CHI)
    private val hulk = idx(HeroStageMath.ID_HULK)
    private val cap = idx(HeroStageMath.ID_CAPTAIN_AMERICA)
    private val vision = idx(HeroStageMath.ID_VISION)

    /** Tanpa keputusan sendiri, supaya hanya perintah tes yang terjadi. */
    private fun calm(crowd: Int = everyone) = world(crowd).apply { mode = DesktopMode.REST }

    private fun DesktopHeroWorld.order(i: Int, kind: ActKind) = perform(i, ActOrder(AnimType.SPECIAL, asked = true, kind = kind))

    // ------------------------------------------------------------------ memulai dan mengakhiri

    @Test
    fun everyActStartsAndEndsInTheIdlePoseOnTheSameSpot() {
        val world = calm()
        for (i in world.roster) for (act in world.bodies[i].acts.values) {
            if (act.kind.partner != null) continue // selalu berdua: HeroMindTest
            val b = world.bodies[i]
            val name = "${world.name(i)} ${act.kind}"
            if (act.kind != ActKind.SCENE || !b.flyer) world.stand(i, w / 2)
            world.order(i, act.kind)
            var frame = b.frame
            val took = world.runUntil(12_000) {
                if (b.act == null) frame = b.frame
                b.act != null
            }
            assertTrue("$name dimulai", took > 0)
            assertEquals("$name yang benar", act, b.act)
            assertEquals("$name mulai dari gambar pertamanya", 0, b.actFrame)
            assertTrue("$name menyambung dari napasnya (gambar $frame)", frame == 0 || frame >= b.clip.size - 6)
            val (x, y) = b.x to b.y
            val ms = world.runUntil(45_000) { b.act == null }
            // Tanpa Iron Man yang gugur tidak ada yang ditunggu: bagian berlututnya langsung dilewati.
            val ticks = act.ticks - (act.loop?.sumOf { act.hold[it] } ?: 0)
            // Iron Man tetap jadi partikel sampai yang lain selesai mendoakannya (lamanya di HeroVigilTest).
            if (i == iron && act.kind == ActKind.SCENE) assertTrue("$name: $ms ms", ms > ticks * 1000f / 30f)
            else assertEquals("$name lamanya", ticks * 1000f / 30f, ms.toFloat(), 120f)
            if (!b.aloft) {
                assertEquals("$name tetap di tempat", x, b.x, 0.01f)
                assertEquals("$name tetap di tempat", y, b.y, 0.6f)
            }
            assertEquals("$name kembali bernapas", if (b.aloft) Move.HOVER else Move.STAND, b.move)
            world.run(500)
        }
    }

    @Test
    fun flyersComeDownForTheirSkillAndStrangeRisesForHisScene() {
        val world = calm()
        world.run(1_000)
        for (i in flyers) {
            val b = world.bodies[i]
            assertTrue(b.aloft)
            world.tapped(i, TapMove.SKILL)
            val phases = mutableListOf<BodyPhase>()
            val wait = world.runUntil(9_000) {
                if (phases.lastOrNull() != b.phase) phases += b.phase
                b.act != null
            }
            assertTrue("${world.name(i)} beraksi", wait > 0)
            assertTrue("${world.name(i)} segera turun: $wait ms", wait < 3_600)
            assertEquals("${world.name(i)} lewat gambar turunnya", listOf(BodyPhase.FLY, BodyPhase.DESCEND, BodyPhase.STAND), phases)
            assertEquals(ActKind.SKILL, world.kind(i))
            assertEquals("di lantai", bar.topAt(b.x), b.y, 0.6f)
            assertTrue("terbang lagi", world.runUntil(16_000) { b.phase == BodyPhase.FLY } > 0)
        }
        world.stand(strange, w / 2)
        world.act(strange, AnimType.ULTIMATE)
        assertTrue(world.runUntil(5_000) { world.kind(strange) == ActKind.SCENE } > 0)
        assertTrue("melayang selama adegannya", world.bodies[strange].aloft)
    }

    @Test
    fun aHeroOnAButtonJumpsDownBeforeHisSkillButPosesRightThere() {
        val world = calm()
        val b = world.bodies[hulk]
        fun onButton() {
            world.stand(hulk, add.center)
            b.ledge = add.id
            b.y = add.topAt(b.x)
        }
        onButton()
        world.order(hulk, ActKind.STYLE)
        assertTrue(world.runUntil(3_000) { world.kind(hulk) == ActKind.STYLE } > 0)
        assertEquals(add.id, b.ledge)
        onButton()
        world.order(hulk, ActKind.SKILL)
        assertTrue(world.runUntil(4_000) { world.kind(hulk) == ActKind.SKILL } > 0)
        assertEquals("floor", b.ledge)
    }

    /** Perintah baru di tengah jurus tidak memotongnya: sisanya dipercepat, lalu perintah itu dijalankan. */
    @Test
    fun aNewOrderHurriesTheRunningActInsteadOfCuttingIt() {
        val world = calm()
        world.stand(hulk, w / 2)
        val b = world.bodies[hulk]
        world.order(hulk, ActKind.SKILL)
        world.runUntil(2_000) { b.act != null }
        val skill = b.act!!
        world.run(400)
        world.order(hulk, ActKind.STYLE)
        val seen = mutableListOf<Int>()
        val rest = world.runUntil(5_000) {
            if (b.act == skill) seen += b.actFrame
            b.act != skill
        }
        assertTrue("sisanya dipercepat: $rest ms", rest < (skill.ticks * 33 - 400) / 2)
        assertTrue("tidak dipotong", seen.last() >= skill.size - 4 && seen.zipWithNext().all { (a, c) -> c - a in 0..3 })
        assertTrue(world.runUntil(2_000) { world.kind(hulk) == ActKind.STYLE } > 0)
        // Dipanggil ke ikon tab di tengah aksi: selesai dulu, lalu berlari ke sana.
        world.mode = DesktopMode.AUTO
        world.sendTo(hulk, dp(120f), AnimType.SPECIAL)
        assertTrue(world.runUntil(9_000) { world.kind(hulk) == ActKind.SKILL } > 0)
        assertEquals(dp(120f), b.x, 10f * u)
    }

    @Test
    fun tapsAlternateSkillQuickMoveAndPoseAndEndWithTheFinale() {
        val world = calm()
        for (i in walkers) {
            val b = world.bodies[i]
            val name = world.name(i)
            world.stand(i, w / 2)
            world.tapped(i, TapMove.SKILL)
            assertTrue(name, world.runUntil(3_000) { b.act != null } > 0)
            assertEquals(name, if (i == thor) ActKind.ARMS else ActKind.SKILL, world.kind(i))
            world.stand(i, w / 2)
            world.tapped(i, TapMove.QUICK)
            val quick = world.runUntil(500) { b.act != null }
            assertTrue("$name menyerang tanpa menunggu: $quick ms", quick in 0..200)
            assertEquals(name, ActKind.QUICK, world.kind(i))
            world.run(3_000)
            // Tap cepat berikutnya: spesial dari lembar gerakannya, berayun, atau meloncat.
            world.stand(i, w / 2)
            world.tapped(i, TapMove.QUICK)
            assertTrue("$name bergerak cepat", world.runUntil(500) { b.act != null || b.phase == BodyPhase.HOP || b.phase == BodyPhase.SWING } > 0)
            assertEquals(name, ActKind.SPECIAL.takeIf { it in b.acts }, world.kind(i))
            world.run(3_000)
            world.stand(i, w / 2)
            world.tapped(i, TapMove.STYLE)
            assertTrue(name, world.runUntil(3_000) { b.act != null } > 0)
            assertEquals(name, ActKind.STYLE, world.kind(i))
            world.stand(i, w / 2)
        }
        // Tap kedua yang cepat pada hero terbang yang sedang turun tidak menyuruhnya terbang lagi.
        val b = world.bodies[vision]
        world.tapped(vision, TapMove.SKILL)
        world.run(300)
        world.tapped(vision, TapMove.QUICK)
        assertTrue(world.runUntil(4_000) { world.kind(vision) == ActKind.SKILL } > 0)
        assertFalse(b.aloft)
    }

    @Test
    fun heroesWithTheirOwnSheetsStillUseThem() {
        val world = calm()
        fun ultimates(i: Int) = List(4) {
            world.stand(i, w / 2)
            world.act(i, AnimType.ULTIMATE)
            world.runUntil(3_000) { world.kind(i) != null }
            world.kind(i)
        }
        assertEquals(listOf(ActKind.SCENE, ActKind.FINALE, ActKind.SUIT, ActKind.FINALE), ultimates(iron))
        assertEquals(listOf(ActKind.ARMS, ActKind.FINALE, ActKind.ARMS, ActKind.FINALE), ultimates(thor))
        assertEquals(listOf(ActKind.RINGS, ActKind.FINALE, ActKind.RINGS, ActKind.FINALE), ultimates(shang))
        assertEquals(listOf(ActKind.STORY, ActKind.FINALE, ActKind.STORY, ActKind.FINALE), ultimates(cap))
        // Yang tidak punya pamungkas sendiri bergantian dengan jurusnya.
        assertEquals(listOf(ActKind.STORY, ActKind.SKILL, ActKind.STORY, ActKind.SKILL), ultimates(hulk))
    }

    /** Empat adegan Doctor Strange bergiliran, diselingi jurusnya; adegan lamanya tetap yang pertama. */
    @Test
    fun strangePlaysHisFourShowsInTurn() {
        val world = calm()
        val b = world.bodies[strange]
        fun shows(count: Int) = List(count) {
            world.stand(strange, w / 2)
            world.act(strange, AnimType.ULTIMATE)
            assertTrue(world.runUntil(12_000) { b.act != null } > 0) // Spider-Man dijemput dulu
            world.kind(strange).also { world.runUntil(25_000) { b.act == null } }
        }
        world.stand(spider, w / 2 + 80 * u)
        assertEquals(
            listOf(
                ActKind.SCENE, ActKind.SKILL, ActKind.MIND, ActKind.SKILL, ActKind.GATE, ActKind.SKILL,
                ActKind.CLOAK, ActKind.SKILL, ActKind.SCENE, ActKind.SKILL,
            ),
            shows(10),
        )
        // Spider-Man sedang dipegang pengguna: adegan berdua dilewati.
        world.pickUp(spider)
        assertEquals(listOf(ActKind.GATE, ActKind.SKILL), shows(2))
    }

    /** Gerbang dan jubahnya dimainkan di lantai, dan seluruh gambarnya tetap di dalam layar dari mana pun ia berdiri. */
    @Test
    fun strangesFloorShowsStayOnTheScreen() {
        val world = calm()
        val b = world.bodies[strange]
        for (kind in listOf(ActKind.GATE, ActKind.CLOAK)) for (left in listOf(true, false)) for (step in 1..9) {
            world.stand(strange, w * step / 10, facingLeft = left)
            world.perform(strange, ActOrder(AnimType.ULTIMATE, asked = true, kind = kind))
            assertTrue(world.runUntil(4_000) { world.kind(strange) == kind } > 0)
            val act = b.act!!
            val name = "$kind di $step/10, hadap ${if (left) "kiri" else "kanan"}"
            assertFalse("$name di lantai", b.aloft)
            val behind = (if (b.facingLeft) w - b.x else b.x) / world.unit
            val ahead = w / world.unit - behind
            if (kind == ActKind.CLOAK) assertTrue("$name: $behind di belakangnya", behind >= act.back)
            assertTrue("$name: $ahead di depannya", ahead >= minOf(act.front.toFloat(), w / world.unit / 2f))
        }
    }

    /** Armadanya lebar: dari tepi layar Iron Man berjalan dulu ke tempat yang memuat semuanya; di Mode Santai ia tetap di tempatnya. */
    @Test
    fun ironMansFleetFitsTheScreenFromAnywhere() {
        for (step in 1..9) {
            val world = world()
            val b = world.bodies[iron]
            world.stand(iron, w * step / 10, facingLeft = step % 2 == 0)
            world.perform(iron, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
            assertTrue("$step/10", world.runUntil(6_000) { world.kind(iron) == ActKind.SCENE } > 0)
            val act = b.act!!
            val front = if (b.facingLeft) act.back else act.front
            val back = if (b.facingLeft) act.front else act.back
            val slack = (DesktopHeroWorld.GOAL_SLACK + 1f) * u
            assertTrue("$step/10 kiri: ${b.x / u}", b.x - back * u > -slack)
            assertTrue("$step/10 kanan: ${b.x / u}", b.x + front * u < w + slack)
        }
        val still = calm()
        still.stand(iron, w / 10)
        still.perform(iron, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
        assertTrue(still.runUntil(3_000) { still.kind(iron) == ActKind.SCENE } > 0)
        assertEquals(w / 10, still.bodies[iron].x, 1f)
    }

    /** Adegan sepuluh cincin dimainkan di lantai, dan badannya tetap di dalam layar walau ia melangkah dan melompat. */
    @Test
    fun theRingShowStaysOnTheFloorAndOnTheScreen() {
        val world = calm()
        val b = world.bodies[shang]
        for (left in listOf(true, false)) for (step in 1..9) {
            world.stand(shang, w * step / 10, facingLeft = left)
            world.perform(shang, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.RINGS))
            assertTrue(world.runUntil(4_000) { world.kind(shang) == ActKind.RINGS } > 0)
            val act = b.act!!
            val side = if (b.facingLeft) -1 else 1
            assertFalse("di lantai", b.aloft)
            for (x in act.bodyX) assertTrue("$step/10: $x", b.x + side * x * world.unit in 0f..w)
            assertTrue("selesai", world.runUntil(15_000) { b.act == null } > 0)
        }
    }

    /** Hero terbang yang sedang di udara menyerang di udara; di lantai ia menyerang dengan kedua kaki menapak. */
    @Test
    fun flyersAttackWithoutComingDown() {
        val world = calm()
        world.run(1_000)
        for (i in flyers) {
            val b = world.bodies[i]
            val name = world.name(i)
            world.act(i, AnimType.ATTACK)
            assertTrue(name, world.runUntil(1_500) { b.act != null } > 0)
            assertEquals(name, ActKind.AIR, world.kind(i))
            assertTrue("$name tetap melayang", world.runUntil(4_000) { b.act == null || !b.aloft } > 0 && b.aloft)
            assertEquals(name, Move.HOVER, b.move)
            world.stand(i, w / 2)
            world.act(i, AnimType.ATTACK)
            world.runUntil(1_500) { b.act != null }
            assertEquals(name, ActKind.QUICK, world.kind(i))
            assertEquals("$name di lantai", bar.topAt(b.x), b.y, 0.6f)
            world.runUntil(4_000) { b.act == null }
        }
    }

    // ------------------------------------------------------------------ gambar yang belum atau gagal dimuat

    @Test
    fun aHeroKeepsBreathingUntilHisPicturesAreLoaded() {
        val world = calm()
        var state = ActState.LOADING
        world.library = ActLibrary { state }
        world.stand(hulk, w / 2)
        val b = world.bodies[hulk]
        world.order(hulk, ActKind.SKILL)
        val frames = mutableSetOf<Int>()
        world.run(900) { frames += b.frame }
        assertNull(b.act)
        assertTrue("tetap bernapas: $frames", frames.size > 5)
        state = ActState.READY
        assertTrue(world.runUntil(400) { b.act != null } > 0)
    }

    @Test
    fun aHeroWithoutHisPicturesStillMoves() {
        for (state in listOf(ActState.MISSING, ActState.LOADING)) {
            val world = calm()
            world.library = ActLibrary { state }
            world.stand(hulk, w / 2)
            world.act(hulk, AnimType.ATTACK)
            assertTrue("$state: meloncat di tempat", world.runUntil(3_000) { world.bodies[hulk].phase == BodyPhase.HOP } > 0)
            world.run(2_000)
            world.order(hulk, ActKind.STYLE)
            world.run(3_000) {
                assertNull(world.kind(hulk))
                assertEquals("gaya santai dilewati saja", BodyPhase.STAND, world.bodies[hulk].phase)
            }
            world.mode = DesktopMode.AUTO
            world.sendTo(hulk, dp(120f), AnimType.SPECIAL)
            assertTrue("masih bisa diperintah", world.runUntil(9_000) { abs(world.bodies[hulk].x - dp(120f)) < 10f * u } > 0)
        }
    }

    // ------------------------------------------------------------------ akibat bagi hero lain

    @Test
    fun aHeavyBlowBouncesTheHeroesNearby() {
        val world = calm()
        world.run(3_000)
        val near = idx(HeroStageMath.ID_BLACK_WIDOW)
        val far = idx(HeroStageMath.ID_BLACK_PANTHER)
        for (i in walkers) world.stand(i, dp(60f))
        world.stand(hulk, dp(250f), facingLeft = true)
        world.stand(near, dp(296f))
        world.stand(far, dp(20f))
        var nearTop = 0f
        var farTop = 0f
        world.order(hulk, ActKind.SKILL)
        world.runUntil(3_000) { world.bodies[hulk].act != null }
        world.runUntil(6_000) {
            nearTop = maxOf(nearTop, bar.topAt(world.bodies[near].x) - world.bodies[near].y)
            farTop = maxOf(farTop, bar.topAt(world.bodies[far].x) - world.bodies[far].y)
            world.bodies[hulk].act == null
        }
        assertTrue("Hulk menghantam lantai: $thumps", thumps.any { it.first == hulk && it.third == 3 })
        assertTrue("yang dekat terpental ${nearTop / u} px", nearTop in 5f * u..20f * u)
        assertTrue("yang jauh hanya terangkat ${farTop / u} px", farTop < nearTop)
        world.run(1_000)
        assertEquals("mendarat lagi di tempatnya", dp(296f), world.bodies[near].x, 0.01f)
        assertEquals(BodyPhase.STAND, world.bodies[near].phase)
    }

    @Test
    fun hulksFinaleShakesTheWholeScreenAndEveryoneJoinsTheAttack() {
        val world = calm()
        world.run(3_000)
        // Lima ketukan pertama memainkan ceritanya, lima berikutnya jurusnya.
        for (kind in listOf(ActKind.STORY, ActKind.SKILL)) {
            walkers.forEachIndexed { n, i -> world.stand(i, dp(70f) + n * dp(23f)) }
            world.tapped(hulk, TapMove.FINALE)
            assertTrue("$kind", world.runUntil(3_000) { world.kind(hulk) == kind } > 0)
            val bounced = mutableSetOf<Int>()
            acts.clear()
            world.runUntil(10_000) {
                bounced += walkers.filter { world.bodies[it].phase == BodyPhase.HOP }
                world.bodies[hulk].act == null
            }
            assertEquals("$kind: semua yang berpijak terpental", walkers.toSet() - hulk, bounced)
            world.run(900) // yang masih mendarat menyusul
            val attacking = acts.filter { it.second == AnimType.ATTACK }.map { it.first }.toSet()
            assertTrue("$kind, ikut menyerang: $attacking", attacking.size >= world.roster.size - 3 && hulk !in attacking)
            world.run(6_000)
        }
    }

    @Test
    fun theOthersCheerAfterAFinale() {
        val world = calm()
        val panther = idx(HeroStageMath.ID_BLACK_PANTHER)
        world.run(3_000)
        walkers.forEachIndexed { n, i -> world.stand(i, dp(70f) + n * dp(23f)) }
        world.tapped(panther, TapMove.FINALE)
        assertTrue(world.runUntil(3_000) { world.kind(panther) == ActKind.STORY } > 0)
        assertTrue(world.runUntil(10_000) { world.bodies[panther].act == null } > 0)
        val cheering = mutableSetOf<Int>()
        world.run(1_500) {
            for (i in walkers) if (world.bodies[i].phase == BodyPhase.HOP) {
                cheering += i
                if (abs(world.bodies[i].x - world.bodies[panther].x) > u) {
                    assertEquals("menghadap jagoannya", world.bodies[panther].x < world.bodies[i].x, world.bodies[i].facingLeft)
                }
            }
        }
        assertTrue("bersorak: $cheering", cheering.size > walkers.size / 2)
    }

    @Test
    fun flyersNeverLoseTheirFootingWhenTheFloorMoves() {
        val world = calm()
        world.run(1_000)
        for (i in flyers) world.stand(i, dp(100f) + i * dp(12f))
        world.order(vision, ActKind.SKILL)
        world.run(700)
        val withPlayer = listOf(player, add, chat, tools.copy(top = dp(602f)))
        val lastY = FloatArray(everyone) { world.bodies[it].y }
        world.run(4_000, withPlayer) {
            for (i in flyers) {
                val b = world.bodies[i]
                if (!b.aloft) assertTrue("${world.name(i)} menyusul lantai tanpa meloncat", abs(b.y - lastY[i]) < 20f * u)
                lastY[i] = b.y
            }
        }
        for (i in flyers) assertTrue("${world.name(i)} melayang lagi", world.bodies[i].aloft)
        // Lantainya turun lagi selagi mereka berdiri di atasnya.
        for (i in flyers) world.stand(i, dp(100f) + i * dp(12f))
        world.run(4_000, normal)
        for (i in flyers) assertTrue(world.bodies[i].aloft)
    }

    @Test
    fun shakingThePhoneTossesEveryoneAndTheyAllLandAgain() {
        val world = world()
        world.run(12_000)
        world.shake()
        world.run(100)
        for (i in walkers) assertEquals(world.name(i), BodyPhase.AIR, world.bodies[i].phase)
        for (i in world.roster) assertNull(world.kind(i))
        world.mode = DesktopMode.REST
        world.run(6_000)
        for (i in walkers) {
            val b = world.bodies[i]
            assertEquals(world.name(i), "floor", b.ledge)
            assertEquals(world.name(i), bar.topAt(b.x), b.y, 0.6f)
        }
        for (i in flyers) assertTrue(world.name(i), world.bodies[i].x in 0f..w && world.bodies[i].y in 0f..h)
    }

    @Test
    fun droppingAHeroOnAnotherMakesThemActTogether() {
        for ((first, second) in listOf(cap to thor, iron to hulk, vision to hulk)) {
            val world = calm()
            world.run(3_000)
            for (i in walkers) world.stand(i, dp(60f))
            world.stand(second, dp(190f))
            assertTrue(world.pickUp(first))
            world.dragTo(dp(195f), if (world.bodies[first].flyer) dp(700f) else dp(722f))
            world.run(300)
            acts.clear()
            world.release(0f, 0f)
            val names = "${world.name(first)} dan ${world.name(second)}"
            assertTrue("$names beraksi: $acts", world.runUntil(9_000) { acts.map { it.first }.toSet().containsAll(listOf(first, second)) } > 0)
            val (a, b) = world.bodies[first] to world.bodies[second]
            // Pasangan yang punya duet sendiri berhadapan; yang lain beradu punggung supaya jurusnya tidak saling menembus.
            val apart = HeroStageMath.duetOf(world.heroes[first], world.heroes[second]).apart
            assertEquals("$names: arah hadap", (b.x < a.x) != apart, a.facingLeft)
            assertEquals("$names: arah hadap", (a.x < b.x) != apart, b.facingLeft)
        }
        // Dilempar kencang melewati hero lain bukan ajakan.
        val world = calm()
        world.run(3_000)
        world.stand(hulk, dp(190f))
        world.pickUp(cap)
        world.dragTo(dp(195f), dp(722f))
        acts.clear()
        world.release(2_400f, -2_400f)
        world.run(5_000)
        assertFalse(acts.any { it.first == hulk })
    }

    @Test
    fun pluggingInTheChargerCallsThorsLightning() {
        val world = calm()
        world.run(3_000)
        world.charge()
        assertTrue("petir Thor", world.runUntil(1_000) { world.kind(thor) == ActKind.SPECIAL } > 0)
        assertTrue("Iron Man memeriksa dayanya", world.runUntil(2_000) { world.kind(iron) == ActKind.STYLE } > 0)
        world(0).charge() // hero disembunyikan: tidak terjadi apa-apa
    }

    // ------------------------------------------------------------------ adegan

    @Test
    fun theShowsTakeTurnsByThemselves() {
        val world = world()
        val shows = mutableListOf<Int>()
        val last = arrayOfNulls<Any>(everyone)
        world.run(200_000) {
            for (i in world.roster) {
                val act = world.bodies[i].act?.takeIf { it.isShow }
                if (act != null && last[i] == null) shows += i
                last[i] = act
            }
            assertTrue("satu per satu", world.roster.count { world.bodies[it].act?.isShow == true } <= 1)
        }
        val turns = List(5) { HeroStageMath.showAt(it, HeroStageMath.HERO_IDS, first = 7) }
        assertEquals("bergiliran: $shows", turns, shows.take(5).map { world.heroes[it] })
        world.quiet = true
        world.run(20_000)
        world.run(60_000) { assertTrue(world.roster.none { world.bodies[it].act?.isShow == true }) }
    }

    /** Hero lain menyingkir dari depan yang sedang tampil, lalu menonton dari sampingnya. */
    @Test
    fun theOthersMakeRoomForTheShowAndWatchIt() {
        for (mode in listOf(DesktopMode.AUTO, DesktopMode.REST)) for (seed in 7..9) {
            val world = world(seed = seed).apply { this.mode = mode }
            world.stand(iron, dp(180f))
            world.perform(iron, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
            world.runUntil(3_000) { world.kind(iron) == ActKind.SCENE }
            world.run(3_000)
            fun distance(i: Int) = abs(world.bodies[i].x - dp(180f)) / u
            // Yang akan berduka menunggu di luar armadanya; di Mode Santai mereka hanya menyingkir sedikit.
            val reach = if (mode == DesktopMode.REST) 85f else 170f
            fun watching(i: Int) = i != iron && distance(i) < reach &&
                world.bodies[i].let { it.phase == BodyPhase.STAND && it.move == Move.STAND && it.act == null && it.bumpMs < 0f }
            val inTheWay = IntArray(everyone)
            val audience = HashSet<Int>()
            world.run(1_200) {
                assertEquals(ActKind.SCENE, world.kind(iron))
                assertEquals("hanya Spider-Man yang di depannya", listOf(iron, spider), world.drawOrder().takeLast(2))
                for (i in walkers) if (i != iron && world.bodies[i].phase == BodyPhase.STAND && distance(i) < 39f) inTheWay[i] += 33
                audience += walkers.filter(::watching)
            }
            for (i in walkers) assertTrue("$mode $seed: ${world.name(i)} berdiri di depannya ${inTheWay[i]} ms", inTheWay[i] < 1_000)
            if (mode == DesktopMode.AUTO) {
                world.run(1_500)
                for (i in walkers) if (i != iron) assertTrue("$seed: ${world.name(i)} di tengah armadanya: ${distance(i)}", distance(i) > 70f)
            }
            assertTrue("$mode $seed: ada yang menonton: $audience", audience.size >= 3)
            for (i in walkers.filter(::watching)) assertEquals("$mode $seed ${world.name(i)}", world.bodies[iron].x < world.bodies[i].x, world.bodies[i].facingLeft)
            // Sesudah ia hilang mereka mendekat dan berlutut (HeroVigilTest), tetap di belakangnya.
            world.run(8_000) {
                assertEquals(ActKind.SCENE, world.kind(iron))
                assertEquals("hanya Spider-Man yang di depannya", listOf(iron, spider), world.drawOrder().takeLast(2))
            }
        }
    }

    /**
     * Adegan masa depan lebarnya 168 px: di tepi layar Doctor Strange hanyut pelan ke tempat yang memuat semuanya, dan
     * dari dekat lantai ia naik sampai di atas kepala hero lain.
     */
    @Test
    fun theFutureSceneIsNeverCutOffByTheScreenEdge() {
        for ((at, height) in listOf(dp(34f) to dp(140f), dp(326f) to dp(300f), dp(180f) to bar.top - dp(43f))) {
            val world = calm()
            world.run(1_000)
            val b = world.bodies[strange]
            b.halt()
            b.x = at
            b.y = height
            world.foresee()
            assertTrue(world.runUntil(1_000) { b.act != null } > 0)
            val act = b.act!!
            var last = b.x to b.y
            world.run(2_800) {
                assertTrue("hanyut, tidak meloncat", abs(b.x - last.first) < 3f * u && abs(b.y - last.second) < 3f * u)
                last = b.x to b.y
            }
            world.run(4_000) {
                val front = if (b.facingLeft) act.back else act.front
                val back = if (b.facingLeft) act.front else act.back
                assertTrue("kiri", b.x - back * u > -6f * u)
                assertTrue("kanan", b.x + front * u < w + 6f * u)
                assertTrue("atas", b.y + (act.top + DesktopHeroWorld.HOVER_FOOT) * u > dp(120f) - 6f * u)
                assertTrue("di atas kepala yang berjalan", b.y + (act.bottom + DesktopHeroWorld.HOVER_FOOT) * u < bar.top - 44f * u)
            }
        }
    }

    /** Armadanya bicara lebih dulu dari atasnya, kemudian dia sendiri; dua balon yang tidak bertumpuk, keduanya sebelum jentikan. */
    @Test
    fun ironManSaysHisLineBeforeTheSnap() {
        val world = calm()
        world.stand(iron, w / 2)
        world.tapped(iron, TapMove.FINALE)
        assertTrue(world.runUntil(3_000) { world.kind(iron) == ActKind.SCENE } > 0)
        thumps.clear()
        var t = 0
        var from = -1
        var until = -1
        var snap = -1
        var fleet = 0
        world.run(12_000) {
            t += 33
            if (world.speaker == iron) {
                if (world.saying == "Jarvis always with you") {
                    assertTrue("dari atasnya", world.sayingY < -40 && from < 0)
                    fleet += 33
                    return@run
                }
                assertEquals("I am Iron Man.", world.saying)
                assertEquals("dari badannya sendiri", 0 to 0, world.sayingX to world.sayingY)
                if (from < 0) from = t
                until = t
            }
            if (snap < 0 && thumps.any { it.third >= 3 }) snap = t
        }
        assertTrue("armadanya bicara $fleet ms", fleet in 1_900..2_300)
        assertTrue("bicara $from..$until ms, jentikan di $snap ms", from in 1..snap && until in snap - 200..snap + 900)
        assertTrue("sesudah itu giliran yang mendoakannya", world.speaker != iron)
    }

    @Test
    fun refreshingTheFeedMakesDoctorStrangeLookAheadThenSaysWhatHeSaw() {
        for (mode in listOf(DesktopMode.AUTO, DesktopMode.REST)) {
            val world = world().apply { this.mode = mode }
            val b = world.bodies[strange]
            world.run(2_000)
            world.foresee()
            assertTrue("$mode segera mulai", world.runUntil(1_000) { world.kind(strange) == ActKind.SCENE } in 1..500)
            assertEquals("hanya Spider-Man yang di depannya", listOf(strange, spider), world.drawOrder().takeLast(2))
            var t = 0
            var from = -1
            var until = -1
            var sceneEnd = -1
            var x = 0f
            var y = 0f
            world.run(18_000) {
                t += 33
                if (world.speaker == strange) {
                    if (from < 0) {
                        from = t
                        x = b.x
                        y = b.y
                    }
                    until = t
                    assertEquals(HeroStageMath.FORESEE_LINE, world.saying)
                    assertEquals("$mode diam selama bicara", x, b.x, u)
                    assertEquals("$mode diam selama bicara", y, b.y, u)
                }
                if (sceneEnd < 0 && world.kind(strange) != ActKind.SCENE) sceneEnd = t
            }
            assertTrue("$mode mulai bicara di $from ms", from in 9_400..10_200)
            assertTrue("$mode adegan selesai di $sceneEnd ms", sceneEnd in 11_600..12_400)
            assertTrue("$mode bicara sampai $until ms", until - sceneEnd in 2_500..3_100)
            assertEquals(-1, world.speaker)
        }
    }

    @Test
    fun doctorStrangeOnlyReportsWhenAsked() {
        val world = calm()
        world.run(1_000)
        world.perform(strange, ActOrder(AnimType.ULTIMATE, kind = ActKind.SCENE))
        world.run(15_000) { assertEquals(-1, world.speaker) }
        assertTrue("ditap: melaporkan hasilnya", run {
            world.perform(strange, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
            world.runUntil(13_000) { world.speaker == strange } > 0
        })
        world.run(9_000)
        // Feed di-refresh saat ia sudah hampir selesai melihat masa depan: langsung melaporkan.
        world.perform(strange, ActOrder(AnimType.ULTIMATE, kind = ActKind.SCENE))
        world.runUntil(13_000) { world.bodies[strange].let { b -> b.act != null && b.actFrame > 320 } }
        world.foresee()
        assertEquals(strange, world.speaker)
        world.run(9_000)
        assertEquals(-1, world.speaker)
    }

    @Test
    fun touchingDoctorStrangeWhileHeLooksAheadStopsHisSpeech() {
        val tapped = world()
        tapped.run(2_000)
        tapped.foresee()
        tapped.run(1_500)
        tapped.act(strange, AnimType.ATTACK)
        tapped.run(12_000) { assertEquals(-1, tapped.speaker) }

        val carried = world()
        carried.run(2_000)
        carried.foresee()
        assertTrue(carried.runUntil(13_000) { carried.speaker == strange } > 0)
        assertTrue(carried.pickUp(strange))
        carried.run(100)
        assertEquals("diangkat saat bicara", -1, carried.speaker)
        carried.release(0f, 0f)
        carried.run(20_000)
        assertTrue(strange in carried.roster)
    }

    @Test
    fun doctorStrangeVisitsForTheRefreshWhenHeWasNotChosen() {
        for (count in listOf(3, 6)) {
            val world = world(count)
            val chosen = world.roster
            assertFalse(strange in chosen)
            world.run(3_000)
            world.foresee()
            var spoke = false
            world.run(14_000) {
                world.setRoster(count) // dipanggil lagi setiap kali layar disusun ulang
                assertTrue("tampil selama adegannya", strange in world.roster)
                val b = world.bodies[strange]
                assertTrue("di layar: ${b.x},${b.y}", b.x in 0f..w && b.y in dp(120f)..bar.top)
                spoke = spoke || world.speaker == strange
            }
            assertTrue(spoke)
            world.run(3_000)
            assertEquals("pergi lagi", chosen, world.roster)
        }
        // Hero disembunyikan: tidak ada yang datang.
        val hidden = world(0)
        hidden.foresee()
        hidden.run(3_000)
        assertEquals(emptyList<Int>(), hidden.roster)
    }

    // ------------------------------------------------------------------ jaring

    /** Jurus, gaya, dan perintah apa pun: jaring Spider-Man hanya ada selama ia menembakkannya dan berayun. */
    @Test
    fun spiderMansWebNeverShowsDuringHisActs() {
        val world = calm()
        val spider = idx(HeroStageMath.ID_SPIDER_MAN)
        val b = world.bodies[spider]
        var acting = 0
        for (move in listOf(TapMove.SKILL, TapMove.QUICK, TapMove.STYLE, TapMove.FINALE)) {
            world.tapped(spider, move)
            world.run(8_000) {
                if (b.act != null) acting++
                if (b.phase != BodyPhase.SWING) assertFalse("$move: jaring tampak saat ${b.phase}", b.web.visible)
            }
        }
        assertTrue(acting > 100)
    }

    @Test
    fun onlyTheHerosOwnBodyIsTouchableDuringAnAct() {
        val world = calm()
        world.run(3_000)
        val spider = idx(HeroStageMath.ID_SPIDER_MAN)
        for (i in walkers) world.stand(i, dp(60f))
        world.stand(spider, dp(150f))
        world.order(spider, ActKind.SKILL)
        val b = world.bodies[spider]
        var furthest = 0
        world.runUntil(3_000) { b.act != null }
        world.runUntil(6_000) {
            if (b.act != null) {
                val at = b.x + b.actX * u
                assertEquals("badannya di ${b.actX}", spider, world.heroAt(at, b.y + b.actY * u - 20f * u))
                furthest = maxOf(furthest, b.actX)
            }
            b.act == null
        }
        assertTrue("menerjang $furthest px", furthest > 40)
        // Diangkat di tengah terjangan: ia terambil dari tempat ia terlihat, bukan dari titik berangkatnya.
        world.order(spider, ActKind.SKILL)
        world.runUntil(8_000) { b.actX > 40 }
        val seen = b.x + b.actX * u
        assertTrue(world.pickUp(spider))
        assertEquals(seen, b.x, 0.01f)
        assertNotEquals(0f, b.x)
    }
}
