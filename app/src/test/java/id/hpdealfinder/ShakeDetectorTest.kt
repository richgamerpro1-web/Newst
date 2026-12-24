package id.hpdealfinder

import id.hpdealfinder.ui.components.desktop.ShakeDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Goyangan HP dikenali dari akselerometer, dan gerakan sehari-hari tidak ikut dihitung. Datanya simulasi: posisi HP dan
 * arah goyangannya acak, jarak antarbacaannya tidak rata, dan ada derau.
 */
class ShakeDetectorTest {

    /** SENSOR_DELAY_UI meminta satu bacaan tiap kira-kira 60 ms, tetapi HP boleh mengirim lebih sering. */
    private val readingsEveryMs = listOf(20, 67)

    @Test
    fun aShakenPhoneIsNoticed() {
        for (every in readingsEveryMs) for (perSecond in 2..7) for (strength in listOf(16, 22, 30)) {
            val rnd = Random(perSecond * 100 + strength)
            val delays = List(100) { detections(shake(perSecond.toDouble(), strength.toDouble(), 1.5, rnd), 4.0, every, rnd).firstOrNull() }
            val label = "$perSecond kali per detik, $strength m/s2, bacaan tiap $every ms"
            // Goyangan 7 kali per detik hampir secepat bacaan sensornya, jadi sesekali boleh terlewat.
            assertTrue("$label: ${delays.count { it == null }} dari 100 terlewat", delays.count { it == null } <= if (strength < 20) 8 else 2)
            assertTrue("$label: baru terbaca setelah ${delays.filterNotNull().average() - START} dtk", delays.filterNotNull().average() - START < 0.9)
        }
    }

    @Test
    fun everydayMovementsAreNotAShake() {
        val movements: Map<String, (Random) -> (Double) -> DoubleArray> = mapOf(
            "berjalan" to { rnd -> steps(2.0, 4.0, rnd) },
            "berjalan cepat" to { rnd -> steps(2.3, 7.0, rnd) },
            "naik motor" to { rnd -> steps(8.0, 5.0, rnd) },
            "diangkat dari meja" to { rnd ->
                val axis = direction(rnd)
                val move = { t: Double -> axis.times(if (t in START..START + 0.7) 8 * sin(2 * PI * (t - START) / 0.7) else 0.0) }
                move
            },
            "terbentur sekali" to { rnd -> knocks(1, 40.0, rnd) },
            "diketuk lima kali" to { rnd -> knocks(5, 15.0, rnd) },
        )
        for ((name, movement) in movements) for (every in readingsEveryMs) {
            val rnd = Random(name.length)
            val wrong = (1..200).count { detections(movement(rnd), 8.0, every, rnd).isNotEmpty() }
            assertEquals("$name, bacaan tiap $every ms", 0, wrong)
        }
    }

    @Test
    fun oneShakeCountsOnce() {
        for (every in readingsEveryMs) {
            val rnd = Random(every)
            repeat(100) { assertEquals(1, detections(shake(4.0, 22.0, 1.5, rnd), 6.0, every, rnd).size) }
            // Digoyang terus: heronya sempat mendarat dulu sebelum terlempar lagi.
            val times = detections(shake(4.0, 22.0, 12.0, rnd), 14.0, every, rnd)
            assertTrue("hanya ${times.size} kali", times.size >= 5)
            times.zipWithNext { a, b -> assertTrue("jedanya ${b - a} dtk", b - a >= ShakeDetector.PAUSE_MS / 1000.0 - 0.01) }
        }
    }

    // ------------------------------------------------------------------ gerakan tiruan (percepatan di luar gravitasi, m/s2)
    private fun shake(perSecond: Double, strength: Double, seconds: Double, rnd: Random): (Double) -> DoubleArray {
        val axis = direction(rnd)
        val wobble = direction(rnd)
        val phase = rnd.nextDouble(2 * PI)
        return { t ->
            if (t < START || t > START + seconds) DoubleArray(3)
            else {
                val main = strength * sin(2 * PI * perSecond * (t - START) + phase)
                val side = strength * 0.15 * sin(4 * PI * perSecond * t)
                DoubleArray(3) { main * axis[it] + side * wobble[it] }
            }
        }
    }

    private fun steps(perSecond: Double, strength: Double, rnd: Random): (Double) -> DoubleArray {
        val axis = direction(rnd)
        val phase = rnd.nextDouble(2 * PI)
        return { t -> axis.times(strength * (0.7 * sin(2 * PI * perSecond * t + phase) + 0.3 * sin(4 * PI * perSecond * t))) }
    }

    private fun knocks(count: Int, strength: Double, rnd: Random): (Double) -> DoubleArray {
        val axis = direction(rnd)
        return { t ->
            val since = (0 until count).map { t - START - it * 0.25 }.firstOrNull { it in 0.0..0.25 }
            axis.times(if (since == null) 0.0 else strength * exp(-14 * since) * cos(2 * PI * 9 * since))
        }
    }

    /** Detik saat goyangan terbaca, selama [seconds] detik. */
    private fun detections(movement: (Double) -> DoubleArray, seconds: Double, everyMs: Int, rnd: Random): List<Double> {
        val detector = ShakeDetector()
        val down = direction(rnd)
        val bootMs = rnd.nextLong(1_000, 900_000_000)
        val found = mutableListOf<Double>()
        var t = 0.0
        while (t < seconds) {
            val a = movement(t)
            val (x, y, z) = List(3) { (9.81 * down[it] + a[it] + rnd.nextDouble(-0.4, 0.4)).toFloat() }
            if (detector.feed(x, y, z, bootMs + (t * 1000).toLong())) found += t
            t += everyMs / 1000.0 * rnd.nextDouble(0.85, 1.15)
        }
        return found
    }

    private fun direction(rnd: Random): DoubleArray {
        while (true) {
            val v = DoubleArray(3) { rnd.nextDouble(-1.0, 1.0) }
            val length = sqrt(v.sumOf { it * it })
            if (length in 0.1..1.0) return v.times(1 / length)
        }
    }

    private fun DoubleArray.times(k: Double) = DoubleArray(size) { this[it] * k }

    private companion object {
        const val START = 1.5
    }
}
