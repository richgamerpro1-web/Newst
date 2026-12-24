package id.hpdealfinder.ui.music

import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.HeroMoves

/**
 * Tarian hero di visualizer musik (murni, dites di JVM). Tiap ketukan separuh hero melompat dan separuh lagi menekuk
 * lutut, lalu bergantian. Telapaknya tidak pernah bergeser di lantai, dan hero yang masih di udara selalu mendarat dulu
 * sebelum mengikuti ketukan berikutnya.
 */
internal class HeroDance {
    private val leapAt = LongArray(CAST.size) { NEVER }
    private val bendAt = LongArray(CAST.size) { NEVER }
    private var beat = -1

    /** Dipanggil tiap gambar dengan jam milidetik dan jumlah ketukan sejauh ini. */
    fun update(ms: Long, beats: Int) {
        if (beats == beat) return
        val first = beat < 0
        beat = beats
        if (first) return
        for (i in CAST.indices) {
            if (ms - leapAt[i] < LEAP_MS) continue
            if ((beats + i) % 2 == 0) leapAt[i] = ms else bendAt[i] = ms
        }
    }

    /** Tinggi loncatan hero ke-[i] sekarang, 0..1. */
    fun lift(i: Int, ms: Long): Float {
        val p = (ms - leapAt[i]) / LEAP_MS
        return if (p < 1f) 4f * p * (1f - p) else 0f
    }

    /** Sel sheet gerak hero ke-[i] sekarang. */
    fun cell(i: Int, moves: HeroMoves, ms: Long): Int {
        val since = ms - leapAt[i]
        if (since < LEAP_MS) return moves.leapCell(since / LEAP_MS)
        // Napas tiap hero tidak serempak: selisihnya hanya dipakai selama belum ada ketukan.
        val down = maxOf(leapAt[i] + LEAP_MS.toLong(), bendAt[i])
        return moves.landedCell(if (down < 0) (ms % 100_000L) + 700f + i * 310f else (ms - down).toFloat())
    }

    companion object {
        const val LEAP_MS = 330f
        private const val NEVER = -1_000_000L

        /** Dari kiri; yang tidak muat di layar sempit adalah yang di belakang daftar. */
        val CAST: List<Int> = with(HeroStageMath) {
            listOf(ID_SPIDER_MAN, ID_CAPTAIN_AMERICA, ID_IRON_MAN, ID_SHANG_CHI, ID_HULK, ID_THOR, ID_BLACK_PANTHER, ID_BLACK_WIDOW, ID_SCARLET_WITCH)
        }
    }
}
