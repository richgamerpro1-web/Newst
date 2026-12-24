package id.hpdealfinder.ui.animation.liquid

/** NEXT = jari bergeser ke kiri, halaman berikutnya muncul dari tepi kanan. PREVIOUS kebalikannya. */
enum class SwipeDirection { NEXT, PREVIOUS }

/** Hasil penguncian arah gesture sebelum transisi dimulai. */
enum class GestureAxis { UNDECIDED, HORIZONTAL, VERTICAL }

/**
 * Tentukan arah gesture setelah jari melewati touch slop. Horizontal hanya bila gerak menyamping
 * jelas lebih besar dari gerak vertikal, supaya scroll membaca artikel tidak salah dianggap swipe.
 */
fun decideGestureAxis(totalX: Float, totalY: Float, touchSlop: Float): GestureAxis {
    val ax = kotlin.math.abs(totalX)
    val ay = kotlin.math.abs(totalY)
    if (ax < touchSlop && ay < touchSlop) return GestureAxis.UNDECIDED
    return if (ax > ay * LiquidSwipeConstants.HORIZONTAL_DOMINANCE) GestureAxis.HORIZONTAL else GestureAxis.VERTICAL
}

/** true bila transisi harus diselesaikan saat jari dilepas (jarak cukup jauh atau lemparan cepat). */
fun shouldCommitSwipe(progress: Float, velocityTowardTarget: Float, flingThreshold: Float): Boolean =
    // Jauh tetapi dilempar balik = batal pindah.
    (progress >= LiquidSwipeConstants.COMMIT_PROGRESS && velocityTowardTarget > -flingThreshold) ||
        (progress >= LiquidSwipeConstants.MIN_FLING_PROGRESS && velocityTowardTarget >= flingThreshold)

/** Tarikan karet saat tidak ada artikel di arah itu: makin jauh, makin berat. */
fun rubberBand(distance: Float, limit: Float): Float {
    if (distance <= 0f || limit <= 0f) return 0f
    return limit * (1f - 1f / (distance / limit * 0.55f + 1f))
}
