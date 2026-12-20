package id.hpdealfinder.ui.animation.liquid

object LiquidSwipeConstants {
    /** Gerak horizontal harus 1,3x gerak vertikal agar dianggap swipe antarartikel. */
    const val HORIZONTAL_DOMINANCE = 1.3f
    /** Jarak tarik (relatif lebar layar) untuk progres penuh. */
    const val FULL_DRAG_FRACTION = 0.75f
    /** Dilepas di atas progres ini → pindah artikel. */
    const val COMMIT_PROGRESS = 0.33f
    /** Lemparan cepat tetap pindah walau baru sedikit ditarik. */
    const val MIN_FLING_PROGRESS = 0.06f
    /** Kecepatan lemparan minimum (dp/detik). */
    const val FLING_VELOCITY_DP = 900f
    /** Batas tarikan karet bila tidak ada artikel tujuan (dp). */
    const val RUBBER_LIMIT_DP = 44f
    /** Tonjolan gelombang minimum di bawah jari (dp). */
    const val MIN_BULGE_DP = 26f
    /** Jarak gelombang riak di depan gelombang utama (dalam progres). */
    val RIPPLE_LEADS = floatArrayOf(0.05f, 0.11f)
    val RIPPLE_ALPHAS = floatArrayOf(0.20f, 0.09f)
}
