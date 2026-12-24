package id.hpdealfinder.ui.swipe

import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.HeroAct
import id.hpdealfinder.ui.components.desktop.HeroMoveData
import id.hpdealfinder.ui.components.desktop.Move
import id.hpdealfinder.ui.pixel.PixelSpriteSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Matematika murni reaksi hero di Mode Swipe (dites di JVM). Semua posisi relatif ke TENGAH area dek
 * (x ke kanan, y ke bawah), dalam piksel layar; waktu dalam milidetik sejak reaksi dimulai. Hero ditempatkan menurut
 * titik pijaknya: di lantai (tepi bawah area) ia hanya berpindah mendatar selama kakinya di udara.
 *
 * - Lewati: War Machine terbang masuk dari kanan, menahan tepi kanan kartu, lalu mendorongnya keluar ke kiri.
 * - Simpan: Captain America melompat masuk di kiri bawah, melempar perisai ke arah kartu, dan menangkapnya lagi.
 * - Kembali (undo): Doctor Strange membuka portal; kartu muncul dari tengah portal.
 * - Swipe dibatalkan: Spider-Man mendarat, menempelkan jaring ke kartu, dan menariknya pulang dengan dua sentakan.
 * - Lempar cepat: Thor datang di dalam kilat dan menyambar kartu dari ujung pedangnya.
 * - Tiap 10 simpanan: semua hero berkumpul, melompat bergelombang, lalu pergi ("Assemble").
 * - Saat Mode Swipe dibuka: Iron Man jatuh, mendarat, berdiri, lalu menjadi debu.
 */
object HeroReactionMath {
    private const val FRAME_MS = Move.FRAME_MS

    /** Jarak aman di luar tepi area (px sprite), supaya hero benar-benar tidak terlihat sebelum masuk. */
    private const val HIDE = 26

    // ---- Lewati: War Machine
    const val PUSH_APPROACH_MS = 220
    const val PUSH_EXIT_MS = 480

    // ---- Simpan: perisai Captain America (menurut gambar SwipeActData.CAP_THROW)
    const val SAVE_LAND_MS = 7 * FRAME_MS
    const val THROW_AT_MS = 10 * FRAME_MS
    const val TURN_AT_MS = 750f
    const val CATCH_AT_MS = 35 * FRAME_MS
    const val SAVE_JUMP_MS = 39 * FRAME_MS
    const val SAVE_TOTAL_MS = 1600

    // ---- Kembali: portal Doctor Strange
    const val UNDO_TOTAL_MS = 1500
    const val PORTAL_FRAME_MS = 28f
    const val EMERGE_DELAY_MS = 700f
    const val EMERGE_MS = 520f

    // ---- Batal: jaring Spider-Man (menurut gambar SwipeActData.SPIDER_PULL)
    const val WEB_TOTAL_MS = 1066
    const val WEB_MIN_PULL = 0.12f
    const val WEB_LAND_MS = 5 * FRAME_MS
    const val WEB_SHOOT_MS = 7 * FRAME_MS

    /** Kartu menunggu jaring menempel, lalu ditarik kembali ke tengah. */
    const val WEB_ATTACH_MS = 300
    const val WEB_PULL_MS = 380
    const val WEB_JUMP_MS = 24 * FRAME_MS

    // ---- Lempar cepat: petir Thor (menurut gambar SwipeActData.THOR_STRIKE)
    const val BOLT_TOTAL_MS = 900
    const val FAST_FLING_WIDTHS_PER_S = 3.2f

    // ---- Assemble
    const val ASSEMBLE_TOTAL_MS = 3000
    const val ASSEMBLE_EVERY = 10

    /** Sheet semua hero dimuat beberapa simpanan sebelum dibutuhkan. */
    const val ASSEMBLE_PREPARE = 3

    /** Urutan tampil: separuh pertama di baris belakang (yang terbang dan yang besar), sisanya di depan. */
    val ASSEMBLE: List<Int> = with(HeroStageMath) {
        listOf(
            ID_FALCON, ID_SCARLET_WITCH, ID_VISION, ID_SHANG_CHI, ID_DOCTOR_STRANGE, ID_WAR_MACHINE, ID_HULK,
            ID_HAWKEYE, ID_BLACK_WIDOW, ID_SPIDER_MAN, ID_CAPTAIN_AMERICA, ID_IRON_MAN, ID_THOR, ID_BLACK_PANTHER,
        )
    }

    // ---- Intro Iron Man
    const val INTRO_DROP_MS = 280
    private val INTRO_FRAME_MS = IntArray(41) { i -> if (i < 12) 70 else if (i < 17) 130 else 65 }
    val INTRO_TOTAL_MS: Int = INTRO_DROP_MS + INTRO_FRAME_MS.sum()

    /** Lembar ke-[sheet] sedang menampilkan gambar ke-[frame]. */
    class SheetTurn(val sheet: Int, val frame: Int)

    /** Beberapa lembar bergantian: tiap lembar maju sampai gambar terakhir lalu mundur ke gambar pertama, baru lembar berikutnya. */
    fun sheetTurn(clockMs: Long, sheets: List<PixelSpriteSpec>): SheetTurn {
        fun round(s: PixelSpriteSpec) = (2L * s.frameCount - 1) * s.durationsMs[0]
        var t = clockMs % sheets.sumOf { round(it) }
        for ((i, s) in sheets.withIndex()) {
            if (t < round(s)) {
                val step = (t / s.durationsMs[0]).toInt()
                return SheetTurn(i, if (step < s.frameCount) step else 2 * s.frameCount - 2 - step)
            }
            t -= round(s)
        }
        error("waktu di luar putaran")
    }

    /** Skala piksel bulat (tanpa piksel belang) agar sprite selebar kira-kira [fraction] area. */
    fun pixelScale(areaWidthPx: Float, frameWidth: Int, fraction: Float): Int =
        (areaWidthPx * fraction / frameWidth).roundToInt().coerceAtLeast(1)

    /** Gambar ke berapa pada milidetik ke-[tMs]; sesudah habis tetap di gambar terakhir. */
    fun frameAt(act: HeroAct, tMs: Float): Int = (tMs / FRAME_MS + 0.001f).toInt().coerceIn(0, act.size - 1)

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun easeOut(t: Float): Float { val u = 1f - t.coerceIn(0f, 1f); return 1f - u * u * u }
    private fun easeIn(t: Float): Float { val u = t.coerceIn(0f, 1f); return u * u * u }

    fun easeOutBack(t: Float): Float {
        val x = t.coerceIn(0f, 1f) - 1f
        val c1 = 1.70158f
        return 1f + (c1 + 1f) * x * x * x + c1 * x * x
    }

    data class Pos(val x: Float, val y: Float)

    /** Titik pijak hero yang melompat masuk dari tepi kiri, berdiri selama [land]..[jump], lalu melompat keluar lagi. */
    private fun visitX(tMs: Float, areaW: Float, k: Int, act: HeroAct, land: Float, jump: Float, total: Int): Float {
        val hidden = -areaW / 2f - (act.front + HIDE) * k
        val shown = -areaW / 2f + (act.back + 1) * k
        return if (tMs < jump) lerp(hidden, shown, tMs / land) else lerp(shown, hidden, (tMs - jump) / (total - jump))
    }

    // ------------------------------------------------------------------ Lewati
    /**
     * Titik pijak War Machine (menghadap kiri): dari luar layar kanan sampai telapaknya menyentuh tepi kanan kartu,
     * lalu ikut kartu. [approach] = 0..1, [cardX], [cardY] = tengah kartu.
     */
    fun pushPos(approach: Float, frame: Int, cardX: Float, cardY: Float, areaW: Float, k: Int, act: HeroAct = SwipeActData.WAR_PUSH): Pos {
        val contact = cardX + areaW / 2f + act.bodyX[frame] * k
        val start = areaW / 2f + (act.front + HIDE) * k
        return Pos(lerp(start, contact, approach), cardY - act.bodyY[frame] * k)
    }

    // ------------------------------------------------------------------ Simpan
    /** [shield] = pusat perisai yang sedang terbang; null selama ada di tangan Captain America. */
    data class SavePose(val cap: Pos, val frame: Int, val shield: Pos?, val shieldFrame: Int)

    private fun bezier(a: Float, c: Float, b: Float, t: Float): Float {
        val u = t.coerceIn(0f, 1f)
        val v = 1f - u
        return v * v * a + 2f * v * u * c + u * u * b
    }

    fun savePose(tMs: Float, areaW: Float, areaH: Float, k: Int, act: HeroAct = SwipeActData.CAP_THROW): SavePose {
        val floor = areaH / 2f
        fun capX(t: Float) = visitX(t, areaW, k, act, SAVE_LAND_MS, SAVE_JUMP_MS, SAVE_TOTAL_MS)
        val frame = frameAt(act, tMs)
        val cap = Pos(capX(tMs), floor)
        if (tMs < THROW_AT_MS || tMs >= CATCH_AT_MS) return SavePose(cap, frame, null, 0)
        val thrown = frameAt(act, THROW_AT_MS)
        val caught = frameAt(act, CATCH_AT_MS)
        val fromX = capX(THROW_AT_MS) + act.bodyX[thrown] * k
        val fromY = floor + act.bodyY[thrown] * k
        val toX = capX(CATCH_AT_MS) + act.bodyX[caught] * k
        val toY = floor + act.bodyY[caught] * k
        val targetX = areaW / 2f - 12 * k
        val targetY = -areaH * 0.30f
        val shield = if (tMs < TURN_AT_MS) {
            val p = (tMs - THROW_AT_MS) / (TURN_AT_MS - THROW_AT_MS)
            Pos(bezier(fromX, 0f, targetX, p), bezier(fromY, -areaH * 0.55f, targetY, p))
        } else {
            val p = (tMs - TURN_AT_MS) / (CATCH_AT_MS - TURN_AT_MS)
            Pos(bezier(targetX, 0f, toX, p), bezier(targetY, areaH * 0.15f, toY, p))
        }
        return SavePose(cap, frame, shield, shieldFrame(tMs))
    }

    /** Perisai memipih begitu lepas, berputar selama terbang, dan tegak lagi tepat sebelum ditangkap. */
    fun shieldFrame(tMs: Float): Int {
        val since = ((tMs - THROW_AT_MS) / FRAME_MS + 0.001f).toInt()
        val left = ((CATCH_AT_MS - tMs) / FRAME_MS - 0.001f).toInt()
        return minOf(since, left).coerceAtLeast(0).let { if (it < SHIELD_TURN) it else SHIELD_TURN + since % SHIELD_SPIN }
    }

    private const val SHIELD_TURN = 3
    private val SHIELD_SPIN = SwipeActData.SHIELD.size - SHIELD_TURN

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
     * Titik pijak Spider-Man. Ia datang dari sisi yang berlawanan dengan arah tarikan ([fromLeft] = kartu ditarik ke
     * kanan) dan menghadap kartu.
     */
    fun spideyPos(tMs: Float, areaW: Float, areaH: Float, k: Int, fromLeft: Boolean, act: HeroAct = SwipeActData.SPIDER_PULL): Pos {
        val x = visitX(tMs, areaW, k, act, WEB_LAND_MS, WEB_JUMP_MS, WEB_TOTAL_MS)
        return Pos(if (fromLeft) x else -x, areaH / 2f)
    }

    /** Tangan yang memegang jaring pada gambar [frame]. */
    fun webHand(foot: Pos, frame: Int, k: Int, fromLeft: Boolean, act: HeroAct = SwipeActData.SPIDER_PULL): Pos =
        Pos(foot.x + act.bodyX[frame] * k * (if (fromLeft) 1 else -1), foot.y + act.bodyY[frame] * k)

    /** Titik jaring di kartu: bagian kartu yang paling dekat ke Spider-Man; jaring memendek saat kartu kembali. */
    fun webTarget(cardX: Float, cardY: Float, areaW: Float, areaH: Float, fromLeft: Boolean): Pos =
        Pos(cardX - areaW * 0.30f * (if (fromLeft) 1f else -1f), cardY - areaH * 0.08f)

    /** Panjang jaring yang sudah terulur, 0..1; 0 = tidak ada jaring (sebelum ditembakkan dan sesudah kartu sampai). */
    fun webReach(tMs: Float): Float = when {
        tMs < WEB_SHOOT_MS || tMs >= WEB_ATTACH_MS + WEB_PULL_MS -> 0f
        else -> ((tMs - WEB_SHOOT_MS + 16f) / (WEB_ATTACH_MS - WEB_SHOOT_MS)).coerceAtMost(1f)
    }

    /** Kemajuan kartu selama ditarik: dua sentakan mengikuti badannya, dengan jeda saat ia memegang jaring lebih jauh. */
    fun webPull(t: Float): Float = when {
        t <= 0f -> 0f
        t < 0.36f -> 0.52f * easeOut(t / 0.36f)
        t < 0.52f -> 0.52f + 0.04f * (t - 0.36f) / 0.16f
        t < 1f -> 0.56f + 0.44f * easeOut((t - 0.52f) / 0.48f)
        else -> 1f
    }

    // ------------------------------------------------------------------ Lempar cepat (petir)
    fun isFastFling(vxPxPerS: Float, areaWidthPx: Float): Boolean = abs(vxPxPerS) > areaWidthPx * FAST_FLING_WIDTHS_PER_S

    /** Titik pijak Thor di pojok bawah; di pojok kanan ia menghadap kiri. */
    fun thorPos(areaW: Float, areaH: Float, k: Int, onRight: Boolean, act: HeroAct = SwipeActData.THOR_STRIKE): Pos {
        val x = areaW / 2f - (act.back - 4) * k
        return Pos(if (onRight) x else -x, areaH / 2f)
    }

    fun boltFrom(foot: Pos, frame: Int, k: Int, onRight: Boolean, act: HeroAct = SwipeActData.THOR_STRIKE): Pos =
        Pos(foot.x + act.bodyX[frame] * k * (if (onRight) -1 else 1), foot.y + act.bodyY[frame] * k)

    /** Petir berkedip: tampil 2 dari tiap 3 ketukan 45 ms selama pedangnya teracung. */
    fun boltVisible(tMs: Float): Boolean = tMs >= 90f && tMs < 480f && (tMs / 45f).toInt() % 3 != 1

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

    /** Sudah waktunya menyiapkan gambar semua hero. */
    fun nearAssemble(savedCount: Int): Boolean = savedCount % ASSEMBLE_EVERY >= ASSEMBLE_EVERY - ASSEMBLE_PREPARE

    /** [foot] = titik pijak di layar, [cell] = sel di sheet geraknya, [left] = menghadap kiri. */
    data class AssemblePose(val foot: Pos, val cell: Int, val left: Boolean)

    private const val ENTER_MS = 430f
    private const val WAVE_AT_MS = 1250f
    private const val HOP_MS = 400f
    private const val LEAVE_AT_MS = 2150f
    private const val LEAVE_MS = 460f

    /**
     * Hero ke-[i] dari [heroes]. Yang di kiri melompat masuk dari kiri, yang di kanan dari kanan; mereka mendarat, melompat
     * bergelombang satu kali, lalu melompat turun lewat tepi bawah. Yang terbang meluncur dari atas dan melayang di tempatnya.
     */
    fun assemblePose(tMs: Float, i: Int, heroes: List<Int>, areaW: Float, areaH: Float, k: Int): AssemblePose {
        val moves = HeroMoveData.of(heroes[i])
        val back = heroes.size / 2
        val inBack = i < back
        val count = if (inBack) back else heroes.size - back
        val col = if (inBack) i else i - back
        val slot = -areaW / 2f + areaW * (col + 0.5f) / count
        val left = slot > 1f // yang di kanan menghadap ke tengah
        val side = if (left) 1f else -1f
        val floor = areaH / 2f - if (inBack) areaH * 0.13f else 0f
        val delay = abs(slot) / (areaW / 2f) * 150f + if (inBack) 0f else 120f
        val outside = side * (areaW / 2f + (moves.frameWidth + HIDE) * k)
        val t = tMs - delay
        if (Move.HOVER in moves) {
            val clip = moves[Move.HOVER]
            val leave = easeIn((tMs - LEAVE_AT_MS - delay * 0.5f) / LEAVE_MS)
            val swoop = 1f - easeOut(t / (ENTER_MS * 1.5f))
            val bob = 2.2f * k * sin(2f * PI.toFloat() * tMs / 1500f + i)
            val y = floor - areaH * 0.05f + bob - areaH * 0.45f * swoop - (areaH * 1.2f) * leave
            return AssemblePose(Pos(lerp(slot, outside, swoop), y), clip.cellAt(tMs % clip.durationMs), left)
        }
        // Masuk: satu loncatan dari luar layar, lalu mendarat dan berdiri.
        if (t < ENTER_MS) {
            val p = (t / ENTER_MS).coerceIn(0f, 1f)
            return AssemblePose(Pos(lerp(outside, slot, p), floor - areaH * 0.20f * arc(p)), moves.leapCell(p), left)
        }
        val wave = WAVE_AT_MS + (slot / areaW + 0.5f) * 330f
        val leave = LEAVE_AT_MS + delay * 0.5f
        val crouch = moves[Move.CROUCH].durationMs
        return when {
            tMs < wave -> AssemblePose(Pos(slot, floor), moves.landedCell(t - ENTER_MS), left)
            tMs < wave + crouch -> AssemblePose(Pos(slot, floor), moves[Move.CROUCH].cellAt(tMs - wave), left)
            tMs < wave + crouch + HOP_MS -> {
                val p = (tMs - wave - crouch) / HOP_MS
                AssemblePose(Pos(slot, floor - areaH * 0.09f * arc(p)), moves.leapCell(p), left)
            }
            tMs < leave -> AssemblePose(Pos(slot, floor), moves.landedCell(tMs - wave - crouch - HOP_MS), left)
            tMs < leave + crouch -> AssemblePose(Pos(slot, floor), moves[Move.CROUCH].cellAt(tMs - leave), left)
            else -> {
                // Naik sedikit, lalu jatuh melewati tepi bawah.
                val p = (tMs - leave - crouch) / LEAVE_MS
                val y = floor + areaH * (0.75f * p * p - 0.34f * p) + if (p >= 1f) areaH else 0f
                AssemblePose(Pos(slot, y), moves.leapCell(p), left)
            }
        }
    }

    /** Tinggi loncatan: 0 di kedua ujung, 1 di tengah. */
    private fun arc(p: Float): Float = 4f * p * (1f - p)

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
