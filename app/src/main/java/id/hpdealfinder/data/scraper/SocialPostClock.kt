package id.hpdealfinder.data.scraper

/**
 * Waktu unggah ASLI sebuah postingan, dihitung dari kode di tautannya.
 *
 * Threads, Instagram, X, dan TikTok menyimpan waktu pembuatan di dalam ID postingan. Jadi saat sebuah sumber
 * tidak menyebut tanggal, tanggalnya tetap bisa diketahui dan tidak perlu ditebak sebagai "sekarang".
 * (Tebakan itulah yang dulu membuat postingan lama tampil seolah baru.)
 */
object SocialPostClock {
    const val UNKNOWN = 0L

    private const val CODE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    /** ID 64 bit dalam basis 64 = 11 huruf. Kode postingan privat lebih panjang, tetapi 11 huruf awalnya sama. */
    private const val CODE_LENGTH = 11
    private const val META_EPOCH_MILLIS = 1_314_220_021_721L
    private const val X_EPOCH_MILLIS = 1_288_834_974_657L
    private const val EARLIEST_MILLIS = 1_420_070_400_000L // 1 Januari 2015

    /** Jam HP bisa meleset; lebih jauh dari ini di masa depan berarti kodenya bukan kode postingan. */
    private const val CLOCK_SLACK_MILLIS = 86_400_000L

    private val META_LINK = Regex(
        "(?:threads\\.(?:com|net)/(?:@[^/?#]+/post|t)|instagram\\.com/(?:[^/?#]+/)?(?:p|reel|reels|tv))/([A-Za-z0-9_-]{11,})"
    )
    private val X_LINK = Regex("(?<![A-Za-z0-9-])(?:x|twitter)\\.com/[^/?#]+/status(?:es)?/(\\d{15,20})")
    private val TIKTOK_LINK = Regex("tiktok\\.com/@[^/?#]+/(?:video|photo)/(\\d{15,20})")

    /** Waktu unggah dalam milidetik, atau [UNKNOWN] bila tautannya bukan tautan postingan. */
    fun millisFromUrl(url: String, nowMillis: Long = System.currentTimeMillis()): Long {
        META_LINK.find(url)?.let { return millisFromCode(it.groupValues[1], nowMillis) }
        X_LINK.find(url)?.let { m ->
            val id = m.groupValues[1].toLongOrNull() ?: return UNKNOWN
            return plausible((id shr 22) + X_EPOCH_MILLIS, nowMillis)
        }
        TIKTOK_LINK.find(url)?.let { m ->
            val id = m.groupValues[1].toLongOrNull() ?: return UNKNOWN
            return plausible((id shr 32) * 1_000L, nowMillis)
        }
        return UNKNOWN
    }

    /** Waktu unggah dari kode postingan Threads/Instagram (mis. "DhNoHbGE-ge"). */
    fun millisFromCode(code: String, nowMillis: Long = System.currentTimeMillis()): Long {
        if (code.length < CODE_LENGTH) return UNKNOWN
        var id = 0L
        for (i in 0 until CODE_LENGTH) {
            val digit = CODE_ALPHABET.indexOf(code[i])
            // 11 huruf memuat 66 bit; huruf pertama di atas 15 berarti lebih dari 64 bit, jadi bukan ID.
            if (digit < 0 || (i == 0 && digit > 15)) return UNKNOWN
            id = (id shl 6) or digit.toLong()
        }
        return plausible((id ushr 23) + META_EPOCH_MILLIS, nowMillis)
    }

    private fun plausible(millis: Long, nowMillis: Long): Long =
        if (millis in EARLIEST_MILLIS..(nowMillis + CLOCK_SLACK_MILLIS)) millis else UNKNOWN
}
