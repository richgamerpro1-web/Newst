package id.hpdealfinder.pixelworlds.core.performance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class QualityMode { LOW, MEDIUM, HIGH }

data class QualityProfile(
    val mode: QualityMode,
    val particleScale: Float,
    val ambientLayerCount: Int,
    val decorativeUpdateHz: Int,
    val fullSpeedPreviewCount: Int,
    val lowFpsPreviewCount: Int,
    val screenShakeScale: Float,
    val backgroundDetail: Int,
    val targetFps: Int
)

object QualityProfiles {
    val LOW = QualityProfile(QualityMode.LOW, 0.3f, 1, 10, 1, 1, 0.5f, 0, 30)
    val MEDIUM = QualityProfile(QualityMode.MEDIUM, 0.6f, 2, 20, 1, 2, 0.8f, 1, 60)
    val HIGH = QualityProfile(QualityMode.HIGH, 1f, 3, 30, 1, 2, 1f, 2, 60)
}

class PerformanceGovernor(initial: QualityMode = QualityMode.MEDIUM) {
    private val _profile = MutableStateFlow(profileFor(initial))
    val profile: StateFlow<QualityProfile> = _profile

    private val frameTimes = ArrayDeque<Long>(120)

    fun reportFrameTime(ms: Long) {
        frameTimes.addLast(ms)
        if (frameTimes.size > 120) frameTimes.removeFirst()
        if (frameTimes.size == 120) adapt()
    }

    fun forceMode(mode: QualityMode) {
        _profile.value = profileFor(mode)
        frameTimes.clear()
    }

    private fun adapt() {
        val sorted = frameTimes.sorted()
        val p90 = sorted[(sorted.lastIndex * 0.9f).toInt()]
        val budget = 1_000L / _profile.value.targetFps
        when {
            p90 > budget + 6 -> downgrade()
            p90 < budget - 4 -> upgrade()
        }
        frameTimes.clear()
    }

    private fun downgrade() {
        _profile.value = when (_profile.value.mode) {
            QualityMode.HIGH -> QualityProfiles.MEDIUM
            QualityMode.MEDIUM -> QualityProfiles.LOW
            QualityMode.LOW -> QualityProfiles.LOW
        }
    }

    private fun upgrade() {
        _profile.value = when (_profile.value.mode) {
            QualityMode.LOW -> QualityProfiles.MEDIUM
            QualityMode.MEDIUM -> QualityProfiles.HIGH
            QualityMode.HIGH -> QualityProfiles.HIGH
        }
    }

    private fun profileFor(mode: QualityMode) = when (mode) {
        QualityMode.LOW -> QualityProfiles.LOW
        QualityMode.MEDIUM -> QualityProfiles.MEDIUM
        QualityMode.HIGH -> QualityProfiles.HIGH
    }
}
