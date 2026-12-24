package id.hpdealfinder

import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.CharacterAnimState
import id.hpdealfinder.ui.components.desktop.ActKind
import id.hpdealfinder.ui.components.desktop.BodyPhase
import id.hpdealfinder.ui.components.desktop.DesktopHeroWorld
import id.hpdealfinder.ui.components.desktop.HeroMoveData
import id.hpdealfinder.ui.components.desktop.Ledge
import id.hpdealfinder.ui.components.desktop.LedgeKind
import id.hpdealfinder.ui.components.desktop.Move

/** Dunia hero di HP 360x800 dp, 3 px per dp, dengan posisi tombol seperti di aplikasi. */
abstract class HeroWorldTestBase {
    protected val u = 3f
    protected val w = 1080f
    protected val h = 2400f

    protected fun dp(v: Float) = v * u

    protected val bar = Ledge("floor", LedgeKind.FLOOR, dp(10f), dp(350f), dp(726f), dp(32f))
    protected val player = Ledge("floor", LedgeKind.FLOOR, dp(12f), dp(278f), dp(658f), dp(20f))
    protected val add = Ledge("add", LedgeKind.BUTTON, dp(290f), dp(344f), dp(660f), dp(27f))
    protected val chat = Ledge("chat", LedgeKind.BUTTON, dp(291f), dp(343f), dp(596f), dp(26f))
    protected val tools = Ledge("tools", LedgeKind.BUTTON, dp(12f), dp(56f), dp(670f), dp(22f))
    protected val card = Ledge("card:a", LedgeKind.CARD, dp(12f), dp(348f), dp(300f))
    protected val normal = listOf(bar, add, chat, tools)

    /** Aksi yang dimulai, dan hantaman yang terjadi (hero, x, kekuatan). */
    protected val acts = mutableListOf<Pair<Int, AnimType>>()
    protected val thumps = mutableListOf<Triple<Int, Float, Int>>()

    protected fun world(crowd: Int = 13, seed: Int = 7, heroOfDay: Int = 7): DesktopHeroWorld {
        val states = CharacterCatalog.characters.map { CharacterAnimState(it) }
        return DesktopHeroWorld(
            states, heroOfDay, seed,
            onAct = { i, t -> acts += i to t },
            onThump = { i, x, p -> thumps += Triple(i, x, p) },
        ).also {
            it.setRoster(crowd)
            it.updateWorld(w, h, u, dp(120f), normal)
        }
    }

    /** Memajukan waktu seperti SceneClock: animasi dulu, lalu dunia. */
    protected fun DesktopHeroWorld.run(ms: Int, ledges: List<Ledge>? = null, step: Int = 33, each: () -> Unit = {}) {
        var t = 0
        while (t < ms) {
            states.forEach { it.advance(step.toFloat()) }
            if (ledges != null) updateWorld(w, h, u, dp(120f), ledges)
            tick(step.toFloat())
            each()
            t += step
        }
    }

    /** Sampai [done], paling lama [ms]. Mengembalikan lamanya, atau -1 bila tidak terjadi. */
    protected fun DesktopHeroWorld.runUntil(ms: Int, step: Int = 33, done: () -> Boolean): Int {
        var t = 0
        while (t < ms) {
            run(step, step = step)
            t += step
            if (done()) return t
        }
        return -1
    }

    protected fun idx(id: Int) = id - 1
    protected fun DesktopHeroWorld.kind(i: Int): ActKind? = bodies[i].act?.kind
    protected fun DesktopHeroWorld.name(i: Int): String = states[i].def.name

    /** Hero [i] berdiri tenang di lantai pada [x], dan tidak memutuskan apa pun sendiri untuk waktu yang lama. */
    protected fun DesktopHeroWorld.stand(i: Int, x: Float, facingLeft: Boolean = false) {
        val b = bodies[i]
        states[i].resetToIdle()
        b.halt()
        b.phase = BodyPhase.STAND
        b.ledge = floor.id
        b.x = x
        b.y = floor.topAt(x)
        b.facingLeft = facingLeft
        b.waitMs = 600_000f
        b.play(Move.STAND)
    }

    protected val flyers = CharacterCatalog.characters.indices.filter { Move.HOVER in HeroMoveData.of(CharacterCatalog.characters[it].id) }
    protected val walkers = CharacterCatalog.characters.indices - flyers.toSet()
}
