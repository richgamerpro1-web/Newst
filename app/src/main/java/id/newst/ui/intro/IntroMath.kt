package id.newst.ui.intro

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Waktu, sel sheet, dan tata letak intro pembuka (murni, dites di JVM). Total ±3,9 detik, bisa dilewati dengan ketuk.
 * Angka sheet harus sama dengan susunan "hp" di intro-14-gerbang/buat_intro.py; IntroSheetsTest memeriksanya.
 */
object IntroMath {
    const val FRAME_MS = 1000f / 30f

    /** Gambar terakhir = pose akhir; ditahan sampai intro selesai. */
    const val FRAMES = 93
    const val SHEET_COLUMNS = 5
    const val FRAMES_PER_SHEET = 10
    const val SHEETS = (FRAMES + FRAMES_PER_SHEET - 1) / FRAMES_PER_SHEET
    const val CELL_W = 216
    const val CELL_H = 440
    const val STAGE_W = 960
    const val STAGE_H = 480

    /** Semua hero ada di antara baris 48 dan 432 panggung, jadi 384 baris inilah yang tidak boleh terpotong. */
    const val SAFE_H = 384

    const val TITLE_MS = 2_250L
    const val REVEAL_MS = 3_450L
    const val TOTAL_MS = 3_950L
    const val REDUCED_MOTION_MS = 450L

    /** Progres 0..1 di dalam jendela [startMs, endMs]. */
    fun window(elapsedMs: Long, startMs: Long, endMs: Long): Float =
        ((elapsedMs - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)

    fun easeOutCubic(t: Float): Float {
        val x = 1f - t.coerceIn(0f, 1f)
        return 1f - x * x * x
    }

    /** Gambar yang tampil pada [elapsedMs]; sesudah habis tetap di pose akhir. */
    fun frameAt(elapsedMs: Long): Int = (elapsedMs.coerceAtLeast(0L) / FRAME_MS + 0.001f).toInt().coerceAtMost(FRAMES - 1)

    fun sheetOf(frame: Int): Int = frame / FRAMES_PER_SHEET
    fun cellX(frame: Int): Int = frame % FRAMES_PER_SHEET % SHEET_COLUMNS * CELL_W
    fun cellY(frame: Int): Int = frame % FRAMES_PER_SHEET / SHEET_COLUMNS * CELL_H

    /** Letak panggung di layar: [scale] piksel layar per piksel sprite, ([left], [top]) = pojok kiri atas sel. */
    data class Placement(val scale: Float, val left: Int, val top: Int) {
        val cellWidth: Int get() = (CELL_W * scale).roundToInt()
        val cellHeight: Int get() = (CELL_H * scale).roundToInt()
        val stageLeft: Int get() = left - ((STAGE_W - CELL_W) / 2 * scale).roundToInt()
        val stageWidth: Int get() = (STAGE_W * scale).roundToInt()
        val stageHeight: Int get() = (STAGE_H * scale).roundToInt()
    }

    /**
     * HP: sel selebar layar. Layar lebar (lipat, tablet, rebah): setinggi layar, sisanya diisi panggung kosong.
     * Panggung selalu menutup tinggi layar.
     */
    fun place(width: Float, height: Float): Placement {
        val scale = max(min(width / CELL_W, height / SAFE_H), height / STAGE_H)
        return Placement(
            scale = scale,
            left = ((width - CELL_W * scale) / 2f).roundToInt(),
            top = ((height - STAGE_H * scale) / 2f).roundToInt()
        )
    }

    /** Langit menghangat selagi gerbang terbuka: 0 = malam, 1 = fajar. */
    fun dawn(elapsedMs: Long): Float = window(elapsedMs, 0L, 2_350L).let { it * it * (3f - 2f * it) }

    /** Huruf ke-[index] dari [count] muncul bergiliran. */
    fun letterProgress(index: Int, count: Int, elapsedMs: Long): Float {
        val start = TITLE_MS + index * (380L / count.coerceAtLeast(1))
        return easeOutCubic(window(elapsedMs, start, start + 360L))
    }

    fun subtitleAlpha(elapsedMs: Long): Float = window(elapsedMs, TITLE_MS + 500L, TITLE_MS + 800L)

    /** Lubang lingkaran yang membesar menyingkap aplikasi di akhir intro. */
    fun revealRadius(elapsedMs: Long, width: Float, height: Float): Float {
        // Dari tengah layar ke sudut = setengah diagonal (+ sedikit agar tepi benar-benar bersih).
        val maxR = hypot(width, height) / 2f * 1.04f
        return maxR * easeOutCubic(window(elapsedMs, REVEAL_MS, TOTAL_MS))
    }

    fun isFinished(elapsedMs: Long, reducedMotion: Boolean): Boolean =
        elapsedMs >= if (reducedMotion) REDUCED_MOTION_MS else TOTAL_MS
}
