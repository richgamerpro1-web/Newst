package id.hpdealfinder.ui.swipe

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Matematika murni reaksi hero di Mode Swipe (dites di JVM). Semua posisi relatif ke TENGAH area dek
 * (x ke kanan, y ke bawah), dalam piksel layar; waktu dalam milidetik sejak reaksi dimulai.
 *
 * - Lewati: War Machine masuk dari kanan, menempel di tepi kanan kartu, lalu mendorongnya keluar ke kiri.
 * - Simpan: Captain America muncul di kiri bawah, melempar perisai ke arah kartu yang disimpan, perisai kembali.
 * - Kembali (undo): Doctor Strange membuka portal; kartu muncul dari tengah portal.
 * - Swipe dibatalkan: Spider-Man turun dari atas dan menarik kartu kembali dengan jaring.
 * - Lempar cepat: Thor di sudut atas menyambar kartu dengan petir.
 * - Tiap 10 simpanan: semua hero muncul dari bawah dan melompat bergelombang ("Assemble").
 * - Saat Mode Swipe dibuka: Iron Man jatuh, mendarat, berdiri, lalu menjadi debu.
 */
object HeroReactionMath {
    // ---- Lewati: War Machine
    const val PUSH_APPROACH_MS = 220
    const val PUSH_EXIT_MS = 480
    const val PUSH_FRAME_MS = 70

    // ---- Simpan: perisai Captain America
    const val SAVE_IN_MS = 260f
    const val THROW_AT_MS = 320f
    const val TURN_AT_MS = 760f
    const val CATCH_AT_MS = 1180f
    const val SAVE_OUT_AT_MS = 1250f
    const val SAVE_TOTAL_MS = 1550

    // ---- Kembali: portal Doctor Strange
    const val UNDO_TOTAL_MS = 1500
    const val PORTAL_FRAME_MS = 28f
    const val EMERGE_DELAY_MS = 700f
    const val EMERGE_MS = 520f

    // ---- Batal: jaring Spider-Man
    const val WEB_TOTAL_MS = 950
    const val WEB_MIN_PULL = 0.12f
    /** Kartu menunggu jaring menempel, lalu ditarik kembali ke tengah. */
    const val WEB_ATTACH_MS = 180
    const val WEB_PULL_MS = 420

    // ---- Lempar cepat: petir Thor
    const val BOLT_TOTAL_MS = 650
    const val FAST_FLING_WIDTHS_PER_S = 3.2f

    // ---- Assemble
    const val ASSEMBLE_TOTAL_MS = 2300
    const val ASSEMBLE_EVERY = 10

    // ---- Intro Iron Man
    const val INTRO_DROP_MS = 280
    private val INTRO_FRAME_MS = IntArray(41) { i -> if (i < 12) 70 else if (i < 17) 130 else 65 }
    val INTRO_TOTAL_MS: Int = INTRO_DROP_MS + INTRO_FRAME_MS.sum()

    /** Skala piksel bulat (tanpa piksel belang) agar sprite selebar kira-kira [fraction] area. */
    fun pixelScale(areaWidthPx: Float, frameWidth: Int, fraction: Float): Int =
        (areaWidthPx * fraction / frameWidth).roundToInt().coerceAtLeast(1)

    fun loopFrame(elapsedMs: Long, frameMs: Int, count: Int): Int =
        ((elapsedMs.coerceAtLeast(0L) / frameMs.coerceAtLeast(1)) % count.coerceAtLeast(1)).toInt()

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun easeOut(t: Float): Float { val u = 1f - t.coerceIn(0f, 1f); return 1f - u * u * u }
    private fun easeIn(t: Float): Float { val u = t.coerceIn(0f, 1f); return u * u * u }

    fun easeOutBack(t: Float): Float {
        val x = t.coerceIn(0f, 1f) - 1f
        val c1 = 1.70158f
        return 1f + (c1 + 1f) * x * x * x + c1 * x * x
    }

    data class Pos(val x: Float, val y: Float)

    // ------------------------------------------------------------------ Lewati
    /** Tengah War Machine: dari luar layar kanan menuju tepi kanan kartu, lalu ikut kartu. */
    fun pushX(approach: Float, cardRightX: Float, areaWidthPx: Float, spriteWidthPx: Float): Float {
        val start = areaWidthPx / 2f + spriteWidthPx
        val contact = cardRightX + spriteWidthPx * 0.38f
        return lerp(start, contact, approach)
    }

    // ------------------------------------------------------------------ Simpan
    data class SavePose(
        val capX: Float,
        val capY: Float,
        val holdingShield: Boolean,
        val shieldVisible: Boolean,
        val shieldX: Float,
        val shieldY: Float,
        val shieldFrame: Int,
    )

    private fun bezier(a: Float, c: Float, b: Float, t: Float): Float {
        val u = t.coerceIn(0f, 1f)
        val v = 1f - u
        return v * v * a + 2f * v * u * c + u * u * b
    }

    fun savePose(tMs: Float, areaW: Float, areaH: Float, capW: Float, capH: Float, shieldW: Float): SavePose {
        val hidden = -areaW / 2f - capW
        val shown = -areaW / 2f + capW * 0.45f
        val capX = when {
            tMs < SAVE_IN_MS -> lerp(hidden, shown, easeOut(tMs / SAVE_IN_MS))
            tMs < SAVE_OUT_AT_MS -> shown
            else -> lerp(shown, hidden, easeIn((tMs - SAVE_OUT_AT_MS) / (SAVE_TOTAL_MS - SAVE_OUT_AT_MS)))
        }
        val capY = areaH / 2f - capH / 2f
        val handX = capX + capW * 0.30f
        val handY = capY - capH * 0.05f
        val targetX = areaW / 2f - shieldW
        val targetY = -areaH * 0.30f
        val holding = tMs < THROW_AT_MS || tMs >= CATCH_AT_MS
        var sx = handX
        var sy = handY
        if (!holding) {
            if (tMs < TURN_AT_MS) {
                val p = (tMs - THROW_AT_MS) / (TURN_AT_MS - THROW_AT_MS)
                sx = bezier(handX, 0f, targetX, p)
                sy = bezier(handY, -areaH * 0.55f, targetY, p)
            } else {
                val p = (tMs - TURN_AT_MS) / (CATCH_AT_MS - TURN_AT_MS)
                sx = bezier(targetX, 0f, handX, p)
                sy = bezier(targetY, areaH * 0.15f, handY, p)
            }
        }
        return SavePose(
            capX = capX, capY = capY, holdingShield = holding, shieldVisible = !holding,
            shieldX = sx, shieldY = sy, shieldFrame = loopFrame(tMs.toLong(), 45, 8)
        )
    }

    // ------------------------------------------------------------------ Kembali
    fun portalFrame(tMs: Float, count: Int): Int = (tMs / PORTAL_FRAME_MS).toInt().coerceIn(0, count - 1)

    fun strangeAlpha(tMs: Float): Float = when {
        tMs < 0f -> 0f
        tMs < 120f -> tMs / 120f
        tMs < 1150f -> 1f
        tMs < 1450f -> 1f - (tMs - 1150f) / 300f
        else -> 0f
    }

    /** Skala kartu yang keluar dari portal: kecil di tengah portal, membesar dengan pantulan kecil. */
    fun emergeScale(tMs: Float): Float = 0.12f + 0.88f * easeOutBack((tMs - EMERGE_DELAY_MS) / EMERGE_MS)

    fun emergeAlpha(tMs: Float): Float = ((tMs - EMERGE_DELAY_MS) / 200f).coerceIn(0f, 1f)

    // ------------------------------------------------------------------ Batal (jaring)
    /**
     * Spider-Man masuk dari sisi yang berlawanan dengan arah tarikan ([fromLeft] = kartu ditarik ke kanan),
     * menembakkan jaring ke kartu, lalu keluar lagi. Sprite dicerminkan bila masuk dari kanan.
     */
    fun spideyPos(tMs: Float, areaW: Float, areaH: Float, spriteW: Float, fromLeft: Boolean): Pos {
        val hidden = -areaW / 2f - spriteW / 2f
        val shown = -areaW / 2f + spriteW * 0.30f
        val x = when {
            tMs < 200f -> lerp(hidden, shown, easeOut(tMs / 200f))
            tMs < 650f -> shown
            else -> lerp(shown, hidden, easeIn((tMs - 650f) / (WEB_TOTAL_MS - 650f)))
        }
        return Pos(if (fromLeft) x else -x, -areaH * 0.08f)
    }

    /** Tangan Spider-Man (pangkal jaring). */
    fun webHand(pos: Pos, spriteW: Float, spriteH: Float, fromLeft: Boolean): Pos =
        Pos(pos.x + spriteW * 0.22f * (if (fromLeft) 1f else -1f), pos.y - spriteH * 0.05f)

    /** Titik jaring di kartu: bagian kartu yang paling dekat ke Spider-Man; jaring memendek saat kartu kembali. */
    fun webTarget(cardX: Float, cardY: Float, areaW: Float, areaH: Float, fromLeft: Boolean): Pos =
        Pos(cardX - areaW * 0.30f * (if (fromLeft) 1f else -1f), cardY - areaH * 0.08f)

    fun webVisible(tMs: Float): Boolean = tMs >= 160f && tMs < WEB_ATTACH_MS + WEB_PULL_MS + 20f

    // ------------------------------------------------------------------ Lempar cepat (petir)
    fun isFastFling(vxPxPerS: Float, areaWidthPx: Float): Boolean = abs(vxPxPerS) > areaWidthPx * FAST_FLING_WIDTHS_PER_S

    fun thorAlpha(tMs: Float): Float = when {
        tMs < 0f -> 0f
        tMs < 100f -> tMs / 100f
        tMs < 450f -> 1f
        tMs < BOLT_TOTAL_MS -> 1f - (tMs - 450f) / (BOLT_TOTAL_MS - 450f)
        else -> 0f
    }

    /** Petir berkedip: tampil 2 dari tiap 3 ketukan 45 ms selama sambaran. */
    fun boltVisible(tMs: Float): Boolean = tMs >= 80f && tMs < 420f && (tMs / 45f).toInt() % 3 != 2

    /** Titik zig-zag petir (x0,y0 ... x1,y1); berganti bentuk tiap [seed]. Ujung selalu tepat di awal dan akhir. */
    fun boltPoints(seed: Int, x0: Float, y0: Float, x1: Float, y1: Float, segments: Int, jitter: Float): FloatArray {
        val n = segments.coerceAtLeast(1)
        val out = FloatArray((n + 1) * 2)
        val dx = x1 - x0
        val dy = y1 - y0
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        var h = seed * 0x2C1B3C6D + 0x297A2D39
        for (i in 0..n) {
            val t = i.toFloat() / n
            h = h xor (h ushr 15); h *= 0x2C1B3C6D; h = h xor (h ushr 12)
            val r = if (i == 0 || i == n) 0f else ((h and 0xFFFF) / 65535f * 2f - 1f) * jitter
            out[i * 2] = x0 + dx * t + nx * r
            out[i * 2 + 1] = y0 + dy * t + ny * r
        }
        return out
    }

    // ------------------------------------------------------------------ Assemble
    fun shouldAssemble(savedCount: Int): Boolean = savedCount > 0 && savedCount % ASSEMBLE_EVERY == 0

    fun assemblePose(tMs: Float, i: Int, count: Int, areaW: Float, areaH: Float, spriteW: Float, spriteH: Float): Pos {
        val perRow = ceil(count / 2f).toInt().coerceAtLeast(1)
        val back = i < perRow
        val col = if (back) i else i - perRow
        val spacing = areaW / (perRow + 0.5f)
        val x = -areaW / 2f + spacing * (col + if (back) 1f else 0.5f)
        val baseY = areaH / 2f - spriteH / 2f - if (back) areaH * 0.10f else 0f
        val delay = i * 25f
        val enter = lerp(areaH * 0.6f, 0f, easeOut((tMs - delay) / 350f))
        val exit = lerp(0f, areaH * 0.6f, easeIn((tMs - 1950f) / 350f))
        val jump = if (tMs in 350f..1950f) {
            areaH * 0.06f * abs(sin(PI.toFloat() * (tMs - 350f) / 450f + i * 0.45f))
        } else 0f
        return Pos(x, baseY + enter + exit - jump)
    }

    // ------------------------------------------------------------------ Intro Iron Man
    fun introFrame(tMs: Float): Int {
        var t = tMs - INTRO_DROP_MS
        if (t < 0f) return 0
        for (i in INTRO_FRAME_MS.indices) {
            if (t < INTRO_FRAME_MS[i]) return i
            t -= INTRO_FRAME_MS[i]
        }
        return INTRO_FRAME_MS.size - 1
    }

    fun introPos(tMs: Float, areaW: Float, areaH: Float, spriteW: Float, spriteH: Float): Pos {
        val x = areaW / 2f - spriteW * 0.6f
        val floor = areaH / 2f - spriteH / 2f
        val y = if (tMs < INTRO_DROP_MS) lerp(-areaH / 2f - spriteH, floor, easeIn(tMs / INTRO_DROP_MS)) else floor
        return Pos(x, y)
    }
}
