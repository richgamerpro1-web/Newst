package id.hpdealfinder

import id.hpdealfinder.ui.components.desktop.HeroMoveData
import id.hpdealfinder.ui.music.HeroDance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hero yang menari mengikuti ketukan lagu. */
class HeroDanceTest {
    private val cast = HeroDance.CAST.map(HeroMoveData::of)

    /** Lagu [bpm] ketukan per menit; [each] dipanggil tiap gambar (60 per detik). */
    private fun dance(bpm: Int, seconds: Int = 20, each: (HeroDance, Long, Int) -> Unit) {
        val dance = HeroDance()
        for (n in 0 until seconds * 60) {
            val ms = 1_000_000L + n * 1000L / 60
            val beats = n * bpm / 3600
            dance.update(ms, beats)
            each(dance, ms, beats)
        }
    }

    @Test
    fun everyoneTakesTurnsLeapingOnTheBeat() {
        val leaps = IntArray(cast.size)
        val high = FloatArray(cast.size)
        val was = FloatArray(cast.size)
        dance(bpm = 110) { dance, ms, _ ->
            for (i in cast.indices) {
                val lift = dance.lift(i, ms)
                assertTrue("$lift", lift in 0f..1f)
                if (was[i] == 0f && lift > 0f) leaps[i]++
                high[i] = maxOf(high[i], lift)
                was[i] = lift
            }
        }
        // 36 ketukan dalam 20 detik: masing-masing melompat pada separuhnya.
        for (i in cast.indices) {
            assertTrue("hero $i melompat ${leaps[i]} kali", leaps[i] in 16..19)
            assertTrue("hero $i mencapai puncak", high[i] > 0.97f)
        }
    }

    @Test
    fun aLeapIsNeverCutShortHoweverFastTheSong() {
        for (bpm in listOf(60, 128, 200, 300)) {
            val was = FloatArray(cast.size)
            dance(bpm) { dance, ms, _ ->
                for (i in cast.indices) {
                    val lift = dance.lift(i, ms)
                    // Naik dan turun berurutan: tidak pernah meloncat dari tengah lompatan ke lantai, atau sebaliknya.
                    assertTrue("$bpm bpm hero $i: ${was[i]} -> $lift", kotlin.math.abs(lift - was[i]) < 0.22f)
                    was[i] = lift
                }
            }
        }
    }

    @Test
    fun picturesStayInsideTheSheetAndTheDanceNeverFreezes() {
        val seen = cast.map { mutableSetOf<Int>() }
        dance(bpm = 96) { dance, ms, _ ->
            for ((i, m) in cast.withIndex()) {
                val cell = dance.cell(i, m, ms)
                assertTrue("hero $i sel $cell", cell in 0 until m.cells)
                seen[i] += cell
            }
        }
        for (i in cast.indices) assertTrue("hero $i memakai ${seen[i].size} gambar", seen[i].size >= 8)
    }

    @Test
    fun withoutABeatTheyKeepBreathingOnTheGround() {
        val dance = HeroDance()
        val cells = mutableSetOf<Int>()
        for (n in 0 until 600) {
            val ms = 5_000_000L + n * 16L
            dance.update(ms, 0)
            for (i in cast.indices) assertEquals(0f, dance.lift(i, ms), 0f)
            cells += dance.cell(0, cast[0], ms)
        }
        assertTrue("bernapas dengan ${cells.size} gambar", cells.size > 5)
    }
}
