package id.newst.ui.components.desktop.scene

import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.HeroAct
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroMoveData
import id.newst.ui.components.desktop.HeroMoves
import id.newst.ui.components.desktop.Move
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Hantaman pada tick ke-[tick]; [power] 1 (biasa) sampai 4 (dahsyat). */
internal class SceneHit(val tick: Int, val power: Int)

/**
 * Jalannya adegan jurus satu hero, dalam tick 1/30 detik: aksi yang dimainkan berurutan, saat hantamannya, dan saat
 * langit meledak ([peak]) = hantaman terkuat yang terakhir. Gambar dan waktunya dari [HeroActData], jadi adegan ini
 * selalu cocok dengan sheet-nya.
 */
internal class HeroSceneScript(val heroId: Int) {
    val moves: HeroMoves = HeroMoveData.of(heroId)
    val acts: List<HeroAct> = (ORDER[heroId] ?: DEFAULT).map { HeroActData.of(heroId).getValue(it) }

    /** Tick pertama tiap aksi, ditambah tick sesudah aksi terakhir. */
    private val starts: IntArray = IntArray(acts.size + 1).also {
        it[0] = LEAD
        for (k in acts.indices) it[k + 1] = it[k] + acts[k].ticks
    }
    val hits: List<SceneHit> = acts.flatMapIndexed { k, act ->
        act.marks.filterNot { it.talks }.map { mark ->
            SceneHit(starts[k] + act.hold.take(mark.frame).sum(), mark.quake + 1)
        }
    }
    val peak: Int = hits.maxWith(compareBy({ it.power }, { it.tick })).tick

    /** Cincin-cincin di langit mulai menyatu. */
    val gather: Int = max(starts[0] + 34, min(starts[acts.size - 1], peak - 62))
    val firstAct: Int get() = starts[0]
    val ticks: Int = max(starts.last() + 10, peak + 58)
    val durationMs: Float get() = ticks * TICK_MS

    private val idle = moves[if (Move.STAND in moves) Move.STAND else Move.HOVER]

    /** Aksi pada tick [t], atau null saat berdiri diam. */
    fun actAt(t: Int): HeroAct? = actIndex(t).let { if (it < 0) null else acts[it] }

    private fun actIndex(t: Int): Int {
        if (t < starts[0] || t >= starts.last()) return -1
        var k = 0
        while (t >= starts[k + 1]) k++
        return k
    }

    /** Potongan gambar pada tick [t]: di sheet aksinya, atau di sheet geraknya bila [actAt] null. */
    fun cellAt(t: Int): Int {
        val k = actIndex(t)
        if (k < 0) {
            // Diam sesudah aksi mulai dari gambar pertama lagi, sama dengan gambar terakhir aksinya.
            val rest = if (t < starts[0]) idle.ticks - (starts[0] - t) % idle.ticks else t - starts.last()
            return idle.cellAt((rest % idle.ticks) * TICK_MS)
        }
        val act = acts[k]
        var left = t - starts[k]
        for (f in act.cells.indices) {
            if (left < act.hold[f]) return act.cells[f]
            left -= act.hold[f]
        }
        return act.cells.last()
    }

    /** Guncangan lantai (px sprite) pada tick [t]. */
    fun shakeX(t: Int): Int = shake(t) { cos(it * 2.3f) }
    fun shakeY(t: Int): Int = shake(t) { sin(it * 2.9f + 1f) }

    private inline fun shake(t: Int, wave: (Float) -> Float): Int {
        var sum = 0f
        for (hit in hits) {
            val u = (t - hit.tick).toFloat()
            if (u in 0f..13f && hit.power > 1) sum += (hit.power - 0.6f) * exp(-u / 4f) * wave(u)
        }
        return sum.roundToInt().coerceIn(-HeroSceneLayout.MARGIN, HeroSceneLayout.MARGIN)
    }

    companion object {
        const val TICK_MS = 1000f / 30f

        /** Jeda sebelum aksi pertama, selama adegan membuka. */
        const val LEAD = 20
        private val DEFAULT = listOf(ActKind.QUICK, ActKind.SKILL)
        private val ORDER = mapOf(
            HeroStageMath.ID_SHANG_CHI to listOf(ActKind.SKILL, ActKind.FINALE),
            HeroStageMath.ID_THOR to listOf(ActKind.SPECIAL, ActKind.ARMS),
            HeroStageMath.ID_CAPTAIN_AMERICA to listOf(ActKind.QUICK, ActKind.SPECIAL, ActKind.FINALE, ActKind.SKILL),
            HeroStageMath.ID_IRON_MAN to listOf(ActKind.QUICK, ActKind.FINALE, ActKind.SKILL),
        )
    }
}

/**
 * Pembagian layar dalam px sprite. [scale] = besar satu px sprite di layar (bilangan bulat, supaya pikselnya persegi).
 * Kisi ([width] x [height]) lebih lebar [MARGIN] px di setiap sisi daripada layarnya, untuk guncangan.
 */
internal class HeroSceneLayout(screenWidth: Int, screenHeight: Int) {
    val scale: Int
    val width: Int
    val height: Int

    /** Garis cakrawala, titik pijak hero, dan pusat serta jari-jari bola cincin. */
    val horizon: Int
    val footX: Int
    val footY: Int
    val centerX: Float
    val centerY: Float
    val radius: Float

    init {
        var s = max(1, min(screenWidth / MIN_WIDTH, screenHeight / MIN_HEIGHT))
        while ((screenWidth / s) * (screenHeight / s) > MAX_CELLS) s++
        scale = s
        val w = (screenWidth + s - 1) / s
        val h = (screenHeight + s - 1) / s
        width = w + 2 * MARGIN
        height = h + 2 * MARGIN
        val upright = h > w * 1.15f
        // Semua aksi menjangkau paling jauh 64 px ke belakang dan 138 px ke depan titik pijak.
        val reach = w - 202
        footX = MARGIN + (65 + reach * (if (upright) 0.12f else 0.32f)).roundToInt().coerceIn(1, w - 1)
        footY = MARGIN + (h * (if (upright) 0.845f else 0.833f)).roundToInt()
        horizon = footY - (if (upright) 60 else 38)
        centerX = MARGIN + w * (if (upright) 0.546f else 0.656f)
        centerY = MARGIN + (horizon - MARGIN) * (if (upright) 0.48f else 0.50f)
        radius = min(w * 0.36f, (horizon - MARGIN) * (if (upright) 0.25f else 0.375f))
    }

    companion object {
        const val MARGIN = 4
        const val MIN_WIDTH = 210
        const val MIN_HEIGHT = 170
        const val MAX_CELLS = 135_000
    }
}

internal fun smooth(x: Float, a: Float, b: Float): Float {
    val v = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return v * v * (3f - 2f * v)
}

/** Keadaan langit pada satu tick; dihitung [HeroSceneSky.stateAt] dan digambar [HeroSceneSky.paint]. */
internal class SkyState {
    /** Tiap cincin [RING] angka: x, y, a, b, miring, sudut kepala, panjang ekor, tebal, terang. */
    val rings = FloatArray(HeroSceneSky.RINGS * RING)
    var ringCount = 0

    /** Dorongan gelombang hantaman pada awan, menurut jarak (px) dari pusat. */
    var push = FloatArray(0)
    var swirl = 0f
    var hole = 0f
    var flash = 0f
    var glow = 0f
    var cool = 0f
    var glint = 0f
    var lampX = 0f
    var lamp = 0f
    var time = 0f

    fun ring(x: Float, y: Float, a: Float, b: Float, tilt: Float, head: Float, tail: Float, thick: Float, light: Float) {
        if (light <= 0.004f || a < 0.6f || ringCount == HeroSceneSky.RINGS) return
        val at = ringCount++ * RING
        rings[at] = x
        rings[at + 1] = y
        rings[at + 2] = a
        rings[at + 3] = b
        rings[at + 4] = tilt
        rings[at + 5] = head
        rings[at + 6] = tail
        rings[at + 7] = thick
        rings[at + 8] = light
    }

    companion object {
        const val RING = 9
    }
}

/** Letak sepuluh cincin sebelum menyatu, dan perjalanannya sampai meledak. */
internal class SceneRings(private val script: HeroSceneScript, private val layout: HeroSceneLayout, rnd: Random) {
    private val n = HeroSceneSky.RINGS
    private val shift = script.heroId
    val x = FloatArray(n) { HeroSceneLayout.MARGIN + (layout.width - 2 * HeroSceneLayout.MARGIN) * (0.10f + 0.80f * ((it * 0.618f + 0.30f + 0.17f * shift) % 1f)) }
    val y = FloatArray(n) { HeroSceneLayout.MARGIN + layout.horizon * (0.10f + 0.50f * ((it * 0.414f + 0.15f + 0.29f * shift) % 1f)) }
    private val size = FloatArray(n) { layout.radius * (0.20f + 0.16f * rnd.nextFloat()) }
    private val squash = FloatArray(n) { 0.35f + 0.5f * rnd.nextFloat() }
    private val tilt = FloatArray(n) { rnd.nextFloat() * 3.14f }

    /** Tick saat cincin ke-i mulai menyala. */
    val opens = IntArray(n) { script.firstAct - 6 + (it * (script.gather - script.firstAct - 12f) / n).roundToInt() }

    fun fill(t: Float, beat: Float, out: SkyState) {
        out.ringCount = 0
        val radius = layout.radius
        val after = t - script.peak
        if (after < 0f) {
            val tight = smooth(t, script.peak - 15f, script.peak - 1f)
            for (i in 0 until n) {
                val age = t - opens[i]
                if (age <= 0f) continue
                val since = max(0f, t - script.gather)
                val m = smooth(t, script.gather + 1.2f * i, script.gather + 24f + 1.2f * i)
                val a0 = size[i] * (1f + 0.12f * beat)
                val a1 = radius * (0.60f + 0.044f * i) * (1f + 0.05f * beat)
                val phase = i * PI.toFloat() / n + since * 0.035f + since * since * 0.00022f
                val b0 = a0 * squash[i]
                val b1 = a1 * max(0.07f, abs(cos(phase)))
                val k = 1f - 0.93f * tight
                val q = m * (1f - 0.10f * sin(m * PI.toFloat()))
                out.ring(
                    x = x[i] + (layout.centerX - x[i]) * q,
                    y = y[i] + (layout.centerY - y[i]) * q,
                    a = (a0 + (a1 - a0) * m) * k,
                    b = max(0.8f, (b0 + (b1 - b0) * m) * k),
                    tilt = tilt[i] * (1f - m) + (i * 0.314f + 0.012f * since) * m,
                    head = 0.10f * age + since * since * 0.0016f,
                    tail = max(0.02f, smooth(age, 0f, 26f) * 1.05f),
                    thick = 1.15f + 0.25f * m,
                    light = min(1.15f, 0.62f + 0.30f * m + 0.25f * beat + 0.3f * tight),
                )
            }
            return
        }
        for (j in 0 until 4) {
            val u = after - WAVE_DELAY[j]
            if (u < 0f) continue
            val a = radius * 0.10f + WAVE_SPEED[j] * radius * 0.317f * (1f - exp(-u / 13f))
            out.ring(
                layout.centerX, layout.centerY, a, a * (0.97f - 0.10f * j), 0.3f * j,
                0.2f * u * (if (j % 2 == 0) 1f else -1f), 1.05f, 1.5f + u * 0.05f, WAVE_LIGHT[j] * exp(-u / 15f),
            )
        }
    }

    private companion object {
        val WAVE_DELAY = floatArrayOf(0f, 3f, 7f, 12f)
        val WAVE_SPEED = floatArrayOf(6.4f, 5.0f, 3.7f, 2.5f)
        val WAVE_LIGHT = floatArrayOf(1.3f, 1.0f, 0.8f, 0.6f)
    }
}
