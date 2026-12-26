package id.newst

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActLibrary
import id.newst.ui.components.desktop.ActState
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroWorld
import id.newst.ui.components.desktop.DesktopMode
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.Ledge
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Semua yang bisa dilakukan pengguna dan HP-nya, dalam urutan acak dan di saat yang tidak terduga: ditap, dilempar,
 * digoyang, pemutar musik muncul, layar diputar, jumlah hero diganti, gambar jurus belum dimuat. Panggung tidak boleh
 * macet, hero tidak boleh hilang dari layar, dan tidak boleh ada yang membuat aplikasi tertutup.
 */
class HeroWorldChaosTest : HeroWorldTestBase() {
    private class Screen(val width: Float, val height: Float, val ledges: List<Ledge>)

    /** Layar tegak (dengan dan tanpa pemutar musik, tombol, atau kartu), keyboard terbuka, dan layar mendatar. */
    private val screens = listOf(
        Screen(w, h, normal),
        Screen(w, h, listOf(player, add, chat, tools.copy(top = dp(602f)))),
        Screen(w, h, listOf(bar)),
        Screen(w, h, normal + card),
        Screen(w, h, normal + card.copy(top = dp(420f))),
        Screen(w, dp(520f), listOf(bar.copy(top = dp(446f)), add.copy(top = dp(380f)), chat.copy(top = dp(316f)), tools.copy(top = dp(390f)))),
        Screen(h, w, listOf(bar.copy(right = dp(790f), top = dp(286f)), add.copy(left = dp(730f), right = dp(784f), top = dp(220f)))),
    )

    private class Wait(var what: Any? = null, var ms: Int = 0)

    @Test
    fun nothingTheUserOrThePhoneDoesBreaksTheStage() {
        val broken = (1..48).mapNotNull { seed ->
            val log = ArrayDeque<String>()
            runCatching { play(seed, log) }.exceptionOrNull()?.let { e ->
                "seed $seed: ${e.message ?: e} (${e.stackTrace.firstOrNull { "desktop" in it.className }})\n${log.takeLast(10).joinToString("\n")}"
            }
        }
        assertTrue("${broken.size} putaran rusak:\n${broken.take(6).joinToString("\n\n")}", broken.isEmpty())
    }

    private fun play(seed: Int, log: ArrayDeque<String>) {
        val rnd = Random(seed)
        val world = world(crowd = everyone, seed = seed, heroOfDay = seed % everyone)
        var screen = screens[0]
        var loadedAt = 0
        var turnedAt = 0
        var now = 0
        var nextEvent = 1_500
        world.library = ActLibrary { act ->
            if ((act.sheet.hashCode() + seed) % 17 == 0) ActState.MISSING else if (now < loadedAt) ActState.LOADING else ActState.READY
        }
        val waiting = Array(world.bodies.size) { Wait() }
        while (now < 45_000) {
            val step = if (rnd.nextInt(40) == 0) 95 else 33
            now += step
            world.updateWorld(screen.width, screen.height, u, dp(if (screen.height < dp(400f)) 60f else 120f), screen.ledges)
            world.tick(step.toFloat())
            check(world, screen, waiting, step, settled = now - turnedAt > 2_500)
            if (world.held >= 0) world.dragTo(rnd.nextFloat() * screen.width, rnd.nextFloat() * screen.height)
            if (now < nextEvent) continue
            nextEvent = now + 60 + rnd.nextInt(if (rnd.nextBoolean()) 500 else 2_600)
            val i = rnd.nextInt(world.bodies.size)
            val event = rnd.nextInt(32)
            log += "$now ms: kejadian $event, ${world.name(i)} ${world.bodies[i].phase} ${world.bodies[i].move}"
            when (event) {
                0, 1, 2, 3, 4 -> {
                    world.touched()
                    world.getReady(i)
                    world.tapped(i, HeroStageMath.TapMove.entries.random(rnd))
                }
                5, 6, 7 -> if (world.held < 0) world.pickUp(i) else world.release((rnd.nextFloat() - 0.5f) * 5_000f, (rnd.nextFloat() - 0.5f) * 5_000f)
                8 -> if (world.held >= 0) world.release(0f, 0f)
                9 -> world.shake()
                10 -> world.charge()
                11, 12 -> world.foresee()
                13 -> world.swoop()
                14 -> world.assemble()
                15, 16 -> world.sendTo(i, rnd.nextFloat() * screen.width, AnimType.SPECIAL)
                17 -> world.act(i, AnimType.entries.random(rnd))
                18 -> world.setRoster(DesktopHeroWorld.CROWDS.random(rnd))
                19 -> world.setRoster(everyone)
                20 -> world.mode = DesktopMode.entries.random(rnd)
                21 -> {
                    world.quiet = rnd.nextInt(3) == 0
                    world.music = rnd.nextBoolean()
                }
                22 -> {
                    screen = screens.random(rnd)
                    turnedAt = now
                }
                23 -> loadedAt = now + rnd.nextInt(3_000)
                24, 25, 26 -> world.play.start(HeroGame.entries.random(rnd))
                27 -> world.play.stop()
                28, 29 -> {
                    // Mainannya disentuh tepat di tempatnya, digeser, lalu dilempar.
                    val p = world.play
                    val at = p.balloons.randomOrNull(rnd)?.let { it.x to it.y } ?: p.stars.randomOrNull(rnd)?.let { it.x to it.y }
                        ?: when (p.game) {
                            HeroGame.BALL -> p.ballX to p.ballY
                            HeroGame.LIGHT -> p.lightX to p.lightY
                            else -> p.moonX to p.moonY
                        }
                    p.grab(at.first, at.second)
                    p.drag(rnd.nextFloat() * screen.width, rnd.nextFloat() * screen.height)
                    p.release((rnd.nextFloat() - 0.5f) * 6_000f, (rnd.nextFloat() - 0.5f) * 6_000f)
                }
                30, 31 -> world.tickle(i)
            }
        }
    }

    /** [settled] = layarnya sudah beberapa saat tidak berubah, jadi yang tadi sedang di udara mestinya sudah mendarat. */
    private fun check(world: DesktopHeroWorld, screen: Screen, waiting: Array<Wait>, step: Int, settled: Boolean) {
        assertTrue("yang bicara ada di layar", world.speaker < 0 || world.speaker in world.roster)
        assertTrue("yang dipegang ada di layar", world.held < 0 || world.held in world.roster)
        val play = world.play
        assertTrue("sisa waktu ${play.left}", play.left in 0f..1f && (play.game != null || play.left == 0f))
        if (settled && play.game == HeroGame.BALL) {
            assertTrue("bola di ${play.ballX}, ${play.ballY}", play.ballX in 0f..screen.width && play.ballY in 0f..world.floor.top + 40f * u)
        }
        for (i in world.bodies.indices) {
            val b = world.bodies[i]
            val w = waiting[i]
            if (i !in world.roster) {
                w.what = null
                continue
            }
            val who = "${world.name(i)} ${b.phase} ${b.move} ${b.act?.sheet}"
            // Spider-Man yang dibawa jari terayun pada jaringnya, jadi badannya bisa lewat sedikit dari tepi layar.
            val out = if (i == world.held) 60f * u else 1f
            if (settled) {
                assertTrue("$who di ${b.x}, ${b.y}", b.x in -out..screen.width + out && b.y > -screen.height && b.y <= screen.height + out)
            }
            assertTrue("$who gambar ${b.frame}", b.frame in 0 until b.clip.size)
            b.act?.let { assertTrue("$who gambar aksi ${b.actFrame}", b.actFrame in 0 until it.size) }
            if (b.phase == BodyPhase.STAND || b.phase == BodyPhase.WALK) {
                val top = world.ledge(b.ledge)?.topAt(b.x)
                assertTrue("$who tidak berpijak: ${b.y} di atas $top", top == null || abs(b.y - top) < 8f * u)
            }
            // Perintah, aksi, dan tujuan harus selesai pada waktunya.
            val task: Any? = b.act ?: b.next ?: b.queued ?: b.hopNext ?: if (b.hasGoal) b.goalX else null
            if (task != w.what || i == world.held) {
                w.what = task
                w.ms = 0
            } else if (task != null) {
                w.ms += step
                // Berjalan ke tombol di seberang layar mendatar memang lama.
                if (w.ms > (if (task == b.hopNext) 40_000 else 14_000)) fail("$who macet: $task")
            }
        }
    }
}
