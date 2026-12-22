package id.hpdealfinder

import id.hpdealfinder.ui.motion.loopPhase
import id.hpdealfinder.ui.motion.msToNextStep
import id.hpdealfinder.ui.motion.pingPong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SteppedLoopTest {
    @Test
    fun phaseLoops() {
        assertEquals(0f, loopPhase(0L, 1000), 0f)
        assertEquals(0.25f, loopPhase(3_250L, 1000), 1e-6f)
        assertEquals(0f, loopPhase(4_000L, 1000), 0f)
    }

    @Test
    fun waitLandsOnSharedGridAndNeverSpins() {
        for (now in 0L..500L) {
            val wait = msToNextStep(now, 41L)
            assertTrue(wait in 1L..41L)
            assertEquals(0L, (now + wait) % 41L)
        }
    }

    @Test
    fun pingPongGoesUpAndDown() {
        assertEquals(0f, pingPong(0f), 0f)
        assertEquals(1f, pingPong(0.5f), 0f)
        assertEquals(0.5f, pingPong(0.75f), 1e-6f)
    }
}
