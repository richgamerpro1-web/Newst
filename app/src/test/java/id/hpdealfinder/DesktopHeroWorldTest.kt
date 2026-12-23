package id.hpdealfinder

import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.CharacterAnimState
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.BodyPhase
import id.hpdealfinder.ui.components.desktop.DesktopHeroWorld
import id.hpdealfinder.ui.components.desktop.DesktopMode
import id.hpdealfinder.ui.components.desktop.Ledge
import id.hpdealfinder.ui.components.desktop.LedgeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Perilaku hero "desktop pet" di HP 360x800 dp, 3 px per dp, dengan posisi tombol seperti di aplikasi. */
class DesktopHeroWorldTest {
    private val u = 3f
    private val w = 1080f
    private val h = 2400f

    private fun dp(v: Float) = v * u

    private val bar = Ledge("floor", LedgeKind.FLOOR, dp(10f), dp(350f), dp(726f), dp(32f))
    private val player = Ledge("floor", LedgeKind.FLOOR, dp(12f), dp(278f), dp(658f), dp(20f))
    private val add = Ledge("add", LedgeKind.BUTTON, dp(290f), dp(344f), dp(660f), dp(27f))
    private val chat = Ledge("chat", LedgeKind.BUTTON, dp(291f), dp(343f), dp(596f), dp(26f))
    private val tools = Ledge("tools", LedgeKind.BUTTON, dp(12f), dp(56f), dp(670f), dp(22f))
    private val card = Ledge("card:a", LedgeKind.CARD, dp(12f), dp(348f), dp(300f))
    private val normal = listOf(bar, add, chat, tools)

    private val acts = mutableListOf<Pair<Int, AnimType>>()

    private fun world(crowd: Int = 13): DesktopHeroWorld {
        val states = CharacterCatalog.characters.map { CharacterAnimState(it) }
        return DesktopHeroWorld(states, heroOfDay = 7, seed = 7, onAct = { i, t -> acts += i to t }).also {
            it.setRoster(crowd)
            it.updateWorld(w, h, u, dp(120f), normal)
        }
    }

    /** Memajukan waktu seperti SceneClock: animasi dulu, lalu dunia. */
    private fun DesktopHeroWorld.run(ms: Int, ledges: List<Ledge>? = null, step: Int = 33, each: () -> Unit = {}) {
        var t = 0
        while (t < ms) {
            states.forEach { it.advance(step.toFloat()) }
            if (ledges != null) updateWorld(w, h, u, dp(120f), ledges)
            tick(step.toFloat())
            each()
            t += step
        }
    }

    private fun idx(id: Int) = id - 1
    private val walkers = CharacterCatalog.characters.indices.filter { CharacterCatalog.characters[it].idle.pivot.y > 0.7f }
    private val flyers = CharacterCatalog.characters.indices - walkers.toSet()

    @Test
    fun everyHeroReallyTravelsInsteadOfWalkingInPlace() {
        val world = world()
        val minX = FloatArray(13) { world.bodies[it].x }
        val maxX = minX.copyOf()
        world.run(60_000) {
            for (i in world.roster) {
                minX[i] = minOf(minX[i], world.bodies[i].x)
                maxX[i] = maxOf(maxX[i], world.bodies[i].x)
            }
        }
        for (i in world.roster) {
            val name = world.states[i].def.name
            assertTrue("$name hanya bergeser ${(maxX[i] - minX[i]) / u} px", maxX[i] - minX[i] > 90f * u)
            assertTrue("$name menempuh ${world.bodies[i].walked}", world.bodies[i].walked > 150f)
        }
    }

    @Test
    fun walkingHeroesStayOnTheRealEdgeAndFaceWhereTheyGo() {
        val world = world()
        val lastX = FloatArray(13) { world.bodies[it].x }
        var steps = 0
        world.run(60_000) {
            for (i in walkers) {
                val b = world.bodies[i]
                if (b.phase == BodyPhase.WALK || b.phase == BodyPhase.STAND) {
                    assertEquals("kaki menempel di pijakan", world.ledge(b.ledge)!!.topAt(b.x), b.y, 0.6f)
                }
                val dx = b.x - lastX[i]
                if (b.phase == BodyPhase.WALK && abs(dx) > 1f) {
                    steps++
                    assertEquals("menghadap arah jalan", dx < 0f, b.facingLeft)
                }
                lastX[i] = b.x
            }
        }
        assertTrue("langkah terukur: $steps", steps > 2_000)
    }

    /** Telapak di sheet jalan tidak pernah maju-mundur, jadi gambarnya harus diam total selama telapak menapak. */
    @Test
    fun feetNeverSlideBecauseTheBodyOnlyMovesWhileAFootIsUp() {
        val world = world()
        world.mode = DesktopMode.WALK
        val drawn = FloatArray(13)
        val steps = IntArray(13)
        val planted = BooleanArray(13)
        val walking = BooleanArray(13)
        val frames = walkers.associateWith { mutableSetOf<Int>() }
        var still = 0
        var moved = 0
        // 16 ms = satu sub-langkah dunia, jadi tidak ada pendaratan yang terlewat di antara dua pemeriksaan.
        world.run(120_000, step = 16) {
            for (i in walkers) {
                val b = world.bodies[i]
                val name = world.states[i].def.name
                val walks = b.phase == BodyPhase.WALK
                val down = walks && b.lift == 0f
                if (down && planted[i] && b.steps == steps[i]) {
                    still++
                    assertEquals("$name meluncur saat menapak", drawn[i], b.footX, 0f)
                }
                if (walks && b.footX != drawn[i] && walking[i] && b.steps == steps[i]) {
                    moved++
                    assertTrue("$name pindah tanpa mengangkat kaki", b.lift > 0f)
                }
                if (walks) {
                    frames.getValue(i) += world.walkFrame(i, 8)
                    assertTrue("$name tertinggal dari posisinya", abs(b.footX - b.x) <= b.gait.cycle * u)
                }
                if (walking[i] && b.phase == BodyPhase.STAND) assertEquals("$name berhenti tepat di tujuan", b.x, b.footX, 2f * u)
                drawn[i] = b.footX
                steps[i] = b.steps
                planted[i] = down
                walking[i] = walks
            }
        }
        assertTrue("menapak: $still, melangkah: $moved", still > 2_000 && moved > 2_000)
        for ((i, seen) in frames) assertEquals("${world.states[i].def.name}: semua frame jalan terpakai", 8, seen.size)
    }

    @Test
    fun heroesClimbTheButtonsAndComeBackDown() {
        val world = world()
        val visited = mutableSetOf<String>()
        var backDown = 0
        val was = Array(13) { "floor" }
        world.run(180_000) {
            for (i in walkers) {
                val now = world.bodies[i].ledge
                visited += now
                if (was[i] != "floor" && now == "floor") backDown++
                was[i] = now
            }
        }
        assertTrue("tombol + dinaiki", "add" in visited)
        assertTrue("tombol chatbot dinaiki dari tombol +", "chat" in visited)
        assertTrue("tombol hero dinaiki", "tools" in visited)
        assertTrue("turun lagi: $backDown kali", backDown >= 3)
        for (l in listOf("add", "chat", "tools")) assertTrue(walkers.count { world.bodies[it].ledge == l } <= 1)
    }

    @Test
    fun heroesDoNotRestInFrontOfTheButtons() {
        val world = world()
        world.run(120_000) {
            for (i in walkers) {
                val b = world.bodies[i]
                if (b.phase == BodyPhase.STAND && b.ledge == "floor" && b.waitMs > 0f && b.hopNext == null) {
                    assertTrue("istirahat di ${b.x / u}", b.x > tools.right - 1f && b.x < add.left + 1f)
                }
            }
        }
    }

    @Test
    fun flyersLapTheScreenBelowTheHeader() {
        val world = world()
        var highest = h
        var left = w
        var right = 0f
        world.run(90_000) {
            for (i in flyers) {
                val b = world.bodies[i]
                highest = minOf(highest, b.y)
                left = minOf(left, b.x)
                right = maxOf(right, b.x)
            }
        }
        assertTrue("naik sampai bawah header: ${highest / u}", highest < dp(230f))
        assertTrue("tidak masuk header: ${highest / u}", highest > dp(120f))
        assertTrue(left < dp(60f) && right > dp(300f))
    }

    @Test
    fun droppedHeroLandsOnTheButtonUnderIt() {
        for (target in listOf(add, chat)) {
            val world = world()
            val i = idx(HeroStageMath.ID_HULK)
            assertTrue(world.pickUp(i))
            world.dragTo(target.center + 12f, target.top - 100f)
            world.release(0f, 0f)
            world.run(1_500)
            assertEquals(target.id, world.bodies[i].ledge)
            assertEquals(target.topAt(world.bodies[i].x), world.bodies[i].y, 0.6f)
            world.run(20_000)
            assertNotEquals("turun lagi setelah beberapa saat", BodyPhase.HELD, world.bodies[i].phase)
        }
    }

    @Test
    fun droppedHeroStandsOnTheCardThenFallsWhenTheFeedMoves() {
        val world = world()
        val i = idx(HeroStageMath.ID_CAPTAIN_AMERICA)
        world.pickUp(i)
        assertTrue("posisi kartu diminta saat ada hero dipegang", world.needsCards)
        world.dragTo(w / 2, card.top - 150f)
        world.release(0f, 0f)
        world.run(1_200, normal + card)
        assertEquals("card:a", world.bodies[i].ledge)
        assertEquals(card.top, world.bodies[i].y, 0.6f)
        // Feed digulir 30 dp: hero kehilangan pijakan lalu mendarat di lantai.
        world.run(2_500, normal + card.copy(top = card.top - dp(30f)))
        assertEquals("floor", world.bodies[i].ledge)
        assertEquals(bar.topAt(world.bodies[i].x), world.bodies[i].y, 0.6f)
    }

    @Test
    fun heroOnACardJumpsDownByItselfWithoutStoppingOnTheNextCard() {
        val world = world()
        val i = idx(HeroStageMath.ID_THOR)
        val second = Ledge("card:b", LedgeKind.CARD, dp(12f), dp(348f), dp(480f))
        val feed = normal + card + second
        world.pickUp(i)
        world.dragTo(w / 2, card.top - 60f)
        world.release(0f, 0f)
        world.run(900, feed)
        assertEquals("card:a", world.bodies[i].ledge)
        world.run(8_000, feed)
        assertNotEquals("card:a", world.bodies[i].ledge)
        assertNotEquals("card:b", world.bodies[i].ledge)
    }

    @Test
    fun heroesFollowTheFloorWhenTheMusicPlayerAppearsAndLeaves() {
        val world = world()
        world.run(4_000)
        val withPlayer = listOf(player, add, chat, tools.copy(top = dp(602f)))
        world.run(2_500, withPlayer)
        for (i in walkers) {
            val b = world.bodies[i]
            if (b.phase == BodyPhase.HOP || b.phase == BodyPhase.AIR) continue
            assertEquals("${world.states[i].def.name} di atas pemutar musik", world.ledge(b.ledge)!!.topAt(b.x), b.y, 0.6f)
            if (b.ledge == "floor") assertTrue(b.x in player.left..player.right)
        }
        world.run(3_000, normal)
        for (i in walkers) {
            val b = world.bodies[i]
            if (b.phase == BodyPhase.STAND) assertEquals(world.ledge(b.ledge)!!.topAt(b.x), b.y, 0.6f)
        }
    }

    @Test
    fun tabGuardianRunsToItsIconAndActsThere() {
        for (id in listOf(HeroStageMath.ID_BLACK_PANTHER, HeroStageMath.ID_HULK, HeroStageMath.ID_VISION)) {
            acts.clear()
            val world = world()
            world.run(2_000)
            acts.clear()
            val icon = dp(180f)
            world.sendTo(idx(id), icon, AnimType.SPECIAL)
            var at = -1f
            world.run(9_000) {
                if (at < 0f && acts.any { it == idx(id) to AnimType.SPECIAL }) at = world.bodies[idx(id)].x
            }
            assertTrue("hero $id beraksi", at >= 0f)
            assertEquals("hero $id tepat di ikon", icon, at, 10f * u)
        }
    }

    @Test
    fun hiddenGuardianIsReplacedByTheNearestWalker() {
        val world = world()
        world.setRoster(3)
        world.run(3_000)
        acts.clear()
        world.sendTo(idx(HeroStageMath.ID_HULK), dp(150f), AnimType.SPECIAL)
        world.run(8_000)
        assertTrue(acts.any { it.second == AnimType.SPECIAL && it.first in world.roster && it.first in walkers })
    }

    @Test
    fun duetHeroesMeetFaceToFace() {
        val world = world()
        val gap = HeroStageMath.DUETS.first().gap
        var met = false
        world.run(16_000) {
            val cap = world.bodies[idx(HeroStageMath.ID_CAPTAIN_AMERICA)]
            val thor = world.bodies[idx(HeroStageMath.ID_THOR)]
            if (world.states[idx(HeroStageMath.ID_CAPTAIN_AMERICA)].current.type == AnimType.ATTACK &&
                world.states[idx(HeroStageMath.ID_THOR)].current.type == AnimType.SPECIAL &&
                abs(abs(cap.x - thor.x) - 2 * gap * u) < 6f * u
            ) {
                met = true
                assertEquals(thor.x < cap.x, cap.facingLeft)
                assertEquals(cap.x < thor.x, thor.facingLeft)
            }
        }
        assertTrue("duet Cap & Thor berhadapan", met)
    }

    /** Lemparan perisai menjangkau 82 px sprite ke depan: di dekat tepi layar Cap berbalik supaya tetap terlihat. */
    @Test
    fun farReachingAttacksFaceTheOpenSideOfTheScreen() {
        val world = world()
        val cap = idx(HeroStageMath.ID_CAPTAIN_AMERICA)
        val hulk = idx(HeroStageMath.ID_HULK)
        fun attackFrom(i: Int, x: Float, facingLeft: Boolean): Boolean {
            val b = world.bodies[i]
            b.halt()
            b.phase = BodyPhase.STAND
            b.x = x
            b.facingLeft = facingLeft
            world.act(i, AnimType.ATTACK)
            return b.facingLeft
        }
        assertTrue("dekat tepi kanan: berbalik ke kiri", attackFrom(cap, w - dp(30f), facingLeft = false))
        assertFalse("dekat tepi kiri: berbalik ke kanan", attackFrom(cap, dp(30f), facingLeft = true))
        assertFalse("cukup ruang: arah tetap", attackFrom(cap, w / 2f, facingLeft = false))
        assertTrue("cukup ruang: arah tetap", attackFrom(cap, w / 2f, facingLeft = true))
        assertFalse("serangan pendek tidak perlu berbalik", attackFrom(hulk, w - dp(30f), facingLeft = false))
    }

    @Test
    fun assembleGathersEveryoneThenAllActTogether() {
        val world = world()
        world.run(6_000)
        acts.clear()
        world.assemble()
        world.run(6_500)
        assertEquals("semua hero beraksi", 13, acts.map { it.first }.toSet().size)
        assertTrue("hero hari ini mengeluarkan ultimate", acts.any { it == 7 to AnimType.ULTIMATE })
    }

    @Test
    fun doctorStrangeTakesTurnsBetweenHisSceneAndHisUltimate() {
        val world = world().apply { mode = DesktopMode.REST }
        val i = idx(HeroStageMath.ID_DOCTOR_STRANGE)
        val state = world.states[i]
        repeat(2) {
            world.act(i, AnimType.ULTIMATE)
            assertEquals(state.def.scene, state.current)
            val x = world.bodies[i].x
            world.run(5_500)
            assertEquals("adegannya tidak terpotong", state.def.scene, state.current)
            assertEquals("diam di tempat selama adegan", x, world.bodies[i].x, u)
            world.run(1_500)
            assertEquals(AnimType.IDLE, state.current.type)
            world.act(i, AnimType.ULTIMATE)
            assertEquals(state.def.animations[AnimType.ULTIMATE], state.current)
            world.run(3_000)
        }
        // Hero lain tidak berubah.
        world.act(idx(HeroStageMath.ID_THOR), AnimType.ULTIMATE)
        assertEquals(AnimType.ULTIMATE, world.states[idx(HeroStageMath.ID_THOR)].current.type)
    }

    @Test
    fun doctorStrangeShowsHisSceneByHimselfNowAndThen() {
        val world = world()
        val state = world.states[idx(HeroStageMath.ID_DOCTOR_STRANGE)]
        var started = 0
        var finished = 0
        var playing = false
        world.run(180_000) {
            val now = state.current == state.def.scene
            if (now && !playing) started++
            if (!now && playing && state.current.type == AnimType.IDLE) finished++
            playing = now
        }
        assertTrue("tampil $started kali dalam 3 menit", started in 3..5)
        assertTrue("$finished dari $started selesai", finished >= started - 1)
        world.quiet = true
        world.run(60_000) { if (world.nowMs > 190_000f) assertNotEquals(state.def.scene, state.current) }
    }

    @Test
    fun refreshingTheFeedMakesDoctorStrangeLookAheadThenSaysWhatHeSaw() {
        for (mode in listOf(DesktopMode.AUTO, DesktopMode.REST)) {
            val world = world().apply { this.mode = mode }
            val i = idx(HeroStageMath.ID_DOCTOR_STRANGE)
            val state = world.states[i]
            val b = world.bodies[i]
            world.run(3_000)
            world.foresee()
            assertEquals("langsung mulai", state.def.scene, state.current)
            assertEquals("tidak tertutup hero lain", i, world.drawOrder().last())
            val (x, y) = b.x to b.y
            var t = 0
            var from = -1
            var until = -1
            var sceneEnd = -1
            world.run(12_000) {
                t += 33
                if (world.speaker == i) {
                    if (from < 0) from = t
                    until = t
                    assertEquals("$mode diam selama bicara", x, b.x, u)
                    assertEquals("$mode diam selama bicara", y, b.y, u)
                }
                if (sceneEnd < 0 && state.current != state.def.scene) sceneEnd = t
            }
            assertTrue("$mode mulai bicara di $from ms", from in 3_800..4_400)
            assertTrue("$mode adegan selesai di $sceneEnd ms", sceneEnd in 6_000..6_600)
            assertTrue("$mode bicara sampai $until ms", until - sceneEnd in 2_500..3_100)
            assertEquals(-1, world.speaker)
        }
    }

    @Test
    fun touchingDoctorStrangeWhileHeLooksAheadStopsHisSpeech() {
        val i = idx(HeroStageMath.ID_DOCTOR_STRANGE)
        val tapped = world()
        tapped.run(2_000)
        tapped.foresee()
        tapped.run(1_500)
        tapped.act(i, AnimType.ATTACK)
        tapped.run(6_000) { assertEquals(-1, tapped.speaker) }

        val carried = world()
        carried.run(2_000)
        carried.foresee()
        carried.run(5_000)
        assertEquals(i, carried.speaker)
        assertTrue(carried.pickUp(i))
        carried.run(100)
        assertEquals("diangkat saat bicara", -1, carried.speaker)
        carried.release(0f, 0f)
        carried.run(20_000)
        assertTrue(i in carried.roster)
    }

    @Test
    fun doctorStrangeVisitsForTheRefreshWhenHeWasNotChosen() {
        val i = idx(HeroStageMath.ID_DOCTOR_STRANGE)
        for (count in listOf(3, 6)) {
            val world = world(count)
            val chosen = world.roster
            assertFalse(i in chosen)
            world.run(3_000)
            world.foresee()
            var spoke = false
            world.run(8_000) {
                world.setRoster(count) // dipanggil lagi setiap kali layar disusun ulang
                assertTrue("tampil selama adegannya", i in world.roster)
                val b = world.bodies[i]
                assertTrue("di layar: ${b.x},${b.y}", b.x in 0f..w && b.y in dp(120f)..bar.top)
                spoke = spoke || world.speaker == i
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

    @Test
    fun restModeKeepsHeroesInPlaceAndWalkModeNeverAttacks() {
        val world = world()
        world.mode = DesktopMode.REST
        world.run(3_000)
        val x = world.bodies.map { it.x }
        acts.clear()
        world.run(30_000)
        for (i in walkers) assertEquals(x[i], world.bodies[i].x, 0.5f)
        assertTrue("santai: tanpa serangan", acts.isEmpty())
        val walked = world.bodies.map { it.walked }
        world.mode = DesktopMode.WALK
        world.run(30_000)
        assertTrue("jalan terus: tanpa serangan", acts.isEmpty())
        for (i in walkers) assertTrue("${world.states[i].def.name} berjalan jauh", world.bodies[i].walked - walked[i] > 150f)
    }

    @Test
    fun quietNightHasNoUltimateAndLessWalking() {
        fun distance(quiet: Boolean): Float {
            acts.clear()
            val world = world()
            world.quiet = quiet
            world.run(60_000)
            if (quiet) assertFalse(acts.any { it.second == AnimType.ULTIMATE })
            return walkers.sumOf { world.bodies[it].walked.toDouble() }.toFloat()
        }
        assertTrue(distance(quiet = true) < distance(quiet = false) * 0.75f)
    }

    @Test
    fun crowdSizesAndTouchOnlySeeVisibleHeroes() {
        val world = world(crowd = 3)
        val cap = world.bodies[idx(HeroStageMath.ID_CAPTAIN_AMERICA)]
        assertTrue(world.heroAt(cap.x, cap.y - 20f * u) >= 0)
        world.setRoster(0)
        assertEquals("hero yang disembunyikan tidak menangkap sentuhan", -1, world.heroAt(cap.x, cap.y - 20f * u))
        for (n in DesktopHeroWorld.CROWDS) {
            world.setRoster(n)
            assertEquals(n, world.roster.size)
        }
        world.setRoster(13)
        world.run(4_000)
        for (i in walkers) assertNotEquals("hero yang dipanggil sudah mendarat", BodyPhase.AIR, world.bodies[i].phase)
    }

    @Test
    fun tapHitsTheHeroBodyButNotTheAirAroundIt() {
        val world = world(crowd = 3)
        val i = idx(HeroStageMath.ID_CAPTAIN_AMERICA)
        val b = world.bodies[i]
        assertEquals(i, world.heroAt(b.x, b.y - 25f * u))
        assertEquals("di bawah kaki = ikon bar, bukan hero", -1, world.heroAt(b.x, b.y + 4f * u))
        assertEquals("di atas kepala = feed", -1, world.heroAt(b.x, b.y - 58f * u))
        assertEquals("di sampingnya = feed", -1, world.heroAt(b.x + 24f * u, b.y - 25f * u))
    }

    @Test
    fun tenMinutesOfThrowingNeverLosesAHero() {
        val world = world()
        val rnd = Random(3)
        repeat(300) { n ->
            val i = rnd.nextInt(13)
            if (world.pickUp(i)) {
                world.dragTo(rnd.nextFloat() * w, rnd.nextFloat() * h)
                world.run(200, normal + card)
                world.release((rnd.nextFloat() - 0.5f) * 12_000f, (rnd.nextFloat() - 0.5f) * 12_000f)
            }
            if (n % 40 == 0) world.assemble()
            if (n % 25 == 0) world.swoop()
            world.run(1_800, if (n % 3 == 0) normal else normal + card)
            for (j in world.roster) {
                val b = world.bodies[j]
                assertTrue("${world.states[j].def.name} x=${b.x}", b.x in 0f..w && b.x.isFinite())
                assertTrue("${world.states[j].def.name} y=${b.y}", b.y in -h..h && b.y.isFinite())
            }
        }
        world.run(8_000)
        for (i in walkers) assertNotEquals(BodyPhase.AIR, world.bodies[i].phase)
        for (i in flyers) assertTrue(world.bodies[i].y < bar.top)
    }

    @Test
    fun thrownHeroTumblesInQuarterTurnsAndLandsUpright() {
        val world = world()
        val i = idx(HeroStageMath.ID_BLACK_PANTHER)
        world.pickUp(i)
        world.dragTo(w / 2, dp(500f))
        world.release(1_800f, -2_400f)
        val turns = mutableSetOf<Int>()
        world.run(3_000) { turns += world.tumble(i) }
        assertTrue("berputar: $turns", turns.size >= 3 && turns.all { it in 0..3 })
        assertEquals("mendarat tegak", 0, world.tumble(i))
    }

    @Test
    fun ledgeEndsCurveDownLikeThePill() {
        assertEquals(bar.top, bar.topAt(bar.center), 0f)
        val end = bar.topAt(bar.left + dp(14f)) - bar.top
        assertTrue("ujung turun ${end / u}", end in dp(4f)..dp(7f))
        assertEquals(card.top, card.topAt(card.left), 0f)
    }
}
