package id.hpdealfinder.pixelworlds.feature.challenge

import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

class ChallengeEngine(val id: String, val title: String, val targetHits: Int = 5) {
    var score = 0
        private set
    var attempts = 0
        private set
    var isComplete = false
        private set

    fun targetLogicalPosition(elapsedMs: Long): Offset {
        val x = 160f + sin(elapsedMs / 550.0).toFloat() * 88f
        val y = 90f + sin(elapsedMs / 380.0).toFloat() * 34f
        return Offset(x.roundToInt().toFloat(), y.roundToInt().toFloat())
    }

    fun submit(tapLogical: Offset, elapsedMs: Long): Boolean {
        if (isComplete) return false
        attempts++
        val target = targetLogicalPosition(elapsedMs)
        val hit = hypot(tapLogical.x - target.x, tapLogical.y - target.y) <= 24f
        if (hit) {
            score++
            if (score >= targetHits) isComplete = true
        }
        return hit
    }

    fun reset() {
        score = 0
        attempts = 0
        isComplete = false
    }
}
