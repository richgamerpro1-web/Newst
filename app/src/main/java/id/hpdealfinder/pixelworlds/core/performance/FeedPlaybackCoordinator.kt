package id.hpdealfinder.pixelworlds.core.performance

class FeedPlaybackCoordinator(private val governor: PerformanceGovernor) {
    enum class PlaybackLevel { FULL, LOW_FPS, POSTER }

    fun classify(
        postIndex: Int,
        centreIndex: Int,
        visibleRange: IntRange
    ): PlaybackLevel {
        if (postIndex !in visibleRange) return PlaybackLevel.POSTER
        if (postIndex == centreIndex) return PlaybackLevel.FULL
        val distance = kotlin.math.abs(postIndex - centreIndex)
        return if (distance <= governor.profile.value.lowFpsPreviewCount) {
            PlaybackLevel.LOW_FPS
        } else {
            PlaybackLevel.POSTER
        }
    }
}
