package id.hpdealfinder

import id.hpdealfinder.ui.motion.AiFxMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AiFxMathTest {

    @Test
    fun typingDotsRiseOneAfterAnotherAndRestInBetween() {
        // Titik pertama paling tinggi di tengah jendela aktifnya.
        assertEquals(1f, AiFxMath.typingDotLift(0.21f, 0), 0.01f)
        // Saat itu titik ketiga belum mulai naik.
        assertEquals(0f, AiFxMath.typingDotLift(0.21f, 2), 0.0001f)
        // Titik kedua memuncak belakangan (fase bergeser).
        assertTrue(AiFxMath.typingDotLift(0.37f, 1) > AiFxMath.typingDotLift(0.37f, 0))
        // Di akhir siklus semua titik diam, dan nilainya selalu 0..1.
        repeat(3) { assertEquals(0f, AiFxMath.typingDotLift(0.95f, it), 0.0001f) }
        for (step in 0..100) {
            val t = step / 100f
            repeat(3) { i ->
                val lift = AiFxMath.typingDotLift(t, i)
                assertTrue(lift in 0f..1f)
            }
        }
    }

    @Test
    fun typewriterFinishesWithinMaxDurationEvenForLongReplies() {
        assertEquals(0, AiFxMath.typewriterVisibleChars(0L, 50))
        assertEquals(9, AiFxMath.typewriterVisibleChars(100L, 50))
        assertEquals(50, AiFxMath.typewriterVisibleChars(10_000L, 50))
        // 3.000 huruf tetap selesai dalam 1,6 detik.
        assertEquals(3_000, AiFxMath.typewriterVisibleChars(1_600L, 3_000))
        assertTrue(AiFxMath.typewriterVisibleChars(800L, 3_000) in 1_400..1_600)
        assertEquals(0, AiFxMath.typewriterVisibleChars(500L, 0))
    }

    @Test
    fun countdownShrinksFromFullToEmpty() {
        assertEquals(1f, AiFxMath.countdownFraction(1_000L, 1_000L, 11_000L), 0.0001f)
        assertEquals(0.5f, AiFxMath.countdownFraction(6_000L, 1_000L, 11_000L), 0.0001f)
        assertEquals(0f, AiFxMath.countdownFraction(20_000L, 1_000L, 11_000L), 0.0001f)
        assertEquals(0f, AiFxMath.countdownFraction(5L, 10L, 10L), 0.0001f)
        assertEquals("0:42", AiFxMath.formatCountdown(41_200L))
        assertEquals("2:05", AiFxMath.formatCountdown(125_000L))
        assertEquals("0:00", AiFxMath.formatCountdown(-500L))
    }

    @Test
    fun shakeStartsAndEndsStillAndDecays() {
        assertEquals(0f, AiFxMath.shakeOffset(0f), 0.0001f)
        assertEquals(0f, AiFxMath.shakeOffset(1f), 0.0001f)
        val early = (1..20).maxOf { abs(AiFxMath.shakeOffset(it / 100f)) }
        val late = (70..99).maxOf { abs(AiFxMath.shakeOffset(it / 100f)) }
        assertTrue(early > late)
        assertTrue((0..100).all { abs(AiFxMath.shakeOffset(it / 100f)) <= 1f })
    }

    @Test
    fun tiltFollowsFingerAndStaysWithinLimit() {
        assertEquals(0f, AiFxMath.tiltDegrees(0.5f), 0.0001f)
        assertEquals(-6f, AiFxMath.tiltDegrees(0f), 0.0001f)
        assertEquals(6f, AiFxMath.tiltDegrees(1f), 0.0001f)
        assertEquals(3.5f, AiFxMath.tiltDegrees(2f, maxDegrees = 3.5f), 0.0001f)
    }
}
