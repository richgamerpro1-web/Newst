package id.hpdealfinder.core

import android.util.Log

/**
 * Pintu ke library Rust `libnewst.so` (folder `rust/` di repo).
 *
 * - Di APK hasil CI GitHub, library Rust ikut dikemas dan dipakai.
 * - Jika library tidak ada (mis. pratinjau Google AI Studio yang tidak membangun Rust)
 *   atau terjadi error, setiap fungsi otomatis memakai implementasi Kotlin yang identik.
 *   Karena itu tampilan dan perilaku aplikasi selalu sama di kedua lingkungan.
 */
object NewstCore {

    private const val TAG = "NewstCore"
    const val NONE_INT = Int.MIN_VALUE

    val isLoaded: Boolean = runCatching {
        System.loadLibrary("newst")
        true
    }.getOrElse {
        Log.i(TAG, "libnewst tidak tersedia, memakai implementasi Kotlin")
        false
    }

    /** Versi crate Rust, atau null bila library tidak termuat. */
    val rustVersion: String? by lazy {
        if (!isLoaded) null else runCatching { nativeVersion() }.getOrNull()
    }

    /** Jalankan versi Rust bila tersedia; jika gagal apa pun, jalankan versi Kotlin. */
    inline fun <T> viaRust(native: () -> T, kotlin: () -> T): T {
        if (!isLoaded) return kotlin()
        return try {
            native()
        } catch (t: Throwable) {
            kotlin()
        }
    }

    @JvmStatic external fun nativeVersion(): String?
    @JvmStatic external fun nativeLooksSoldOut(text: String): Boolean
    @JvmStatic external fun nativeExtractEndDate(text: String, referenceMillis: Long): String?
    @JvmStatic external fun nativeNormalizeDate(raw: String, referenceMillis: Long): String?
    @JvmStatic external fun nativeDaysUntil(iso: String, nowMillis: Long): Int
    @JvmStatic external fun nativeIsPast(iso: String, nowMillis: Long): Boolean
    @JvmStatic external fun nativeDedupSignature(event: String, item: String, mall: String, rawText: String): String?
    @JvmStatic external fun nativeNormalizeTokens(text: String): String?
    @JvmStatic external fun nativeTitleSignature(title: String, url: String): String?
    @JvmStatic external fun nativeLooksIndonesian(text: String): Boolean
    @JvmStatic external fun nativeIsFoodText(lower: String): Boolean
    @JvmStatic external fun nativeDedupPosts(
        texts: Array<String>, authors: IntArray, images: IntArray, referrals: IntArray
    ): IntArray?

    // Indeks peristiwa Radar Global. Jangan dipanggil langsung: pakai `EventMatcher`, yang mengurus umur handle.
    @JvmStatic external fun nativeEventIndexNew(): Long
    @JvmStatic external fun nativeEventIndexFree(handle: Long)
    @JvmStatic external fun nativeEventIndexPushFront(handle: Long, tokens: String, entities: String, publishedMillis: Long)
    @JvmStatic external fun nativeEventIndexReplace(
        handle: Long, index: Int, tokens: String, entities: String, publishedMillis: Long
    ): Boolean
    @JvmStatic external fun nativeEventIndexFind(
        handle: Long, tokens: String, entities: String, publishedMillis: Long, titleThreshold: Double, windowMillis: Long
    ): Int
}
