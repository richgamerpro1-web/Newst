package id.hpdealfinder

import id.hpdealfinder.ui.motion.JankDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JankDetectorTest {
    private fun JankDetector.feed(frames: Int, slowEvery: Int): Boolean =
        (1..frames).map { onFrame(if (slowEvery > 0 && it % slowEvery == 0) 50L else 10L) }.any { it }

    @Test
    fun steadyJankIsDetected() = assertTrue(JankDetector().feed(180, slowEvery = 4))

    @Test
    fun smoothPhoneIsLeftAlone() = assertFalse(JankDetector().feed(5_000, slowEvery = 10))

    @Test
    fun oneBurstIsNotEnough() {
        val detector = JankDetector()
        repeat(5) {
            assertFalse(detector.feed(90, slowEvery = 1))
            assertFalse(detector.feed(90, slowEvery = 0))
        }
    }
}
