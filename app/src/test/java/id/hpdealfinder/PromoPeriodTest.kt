package id.hpdealfinder

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PlainText
import id.hpdealfinder.data.PromoPeriod
import id.hpdealfinder.data.scraper.SocialPostClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Tanggal yang jujur: kapan postingan diunggah, dan kapan promonya berakhir dilihat dari hari itu. */
class PromoPeriodTest {

    /** Rabu 16 Desember 2026, 12.00 WIB. */
    private val wednesday = MallHuntConstants.parseIsoDateToWibStartMillis("2026-12-16")!! + 12 * 3_600_000L

    private fun end(text: String, posted: Long = wednesday) = PromoPeriod.endDateIso(text, posted)

    // ------------------------------------------------------------------ waktu unggah dari kode postingan

    @Test
    fun postCodeTellsTheRealUploadTime() {
        val now = 1_797_950_000_000L
        // Pasangan kode dan taken_at asli dari halaman Threads (22 Desember 2026).
        val samples = mapOf(
            "DhMfMLTI81f" to 1_797_822_848L, "DhPwri8gAWz" to 1_797_932_681L, "DhFtFa3EQ4X" to 1_797_595_252L,
            "Dg6-ZWjATk-" to 1_797_235_230L, "DcxsRb9CVum" to 1_788_333_802L, "DhNoHbGE-ge" to 1_797_861_091L
        )
        samples.forEach { (code, takenAt) ->
            val decoded = SocialPostClock.millisFromUrl("https://www.threads.com/@akun/post/$code?xmt=abc", now)
            assertTrue("$code: $decoded", abs(decoded / 1000 - takenAt) <= 10)
        }
        assertEquals(
            SocialPostClock.millisFromCode("DhMfMLTI81f", now),
            SocialPostClock.millisFromUrl("https://www.instagram.com/reel/DhMfMLTI81f/", now)
        )
    }

    @Test
    fun xAndTikTokIdsAreDatedAndNonPostLinksStayUnknown() {
        val now = 1_797_950_000_000L
        val x = 1_797_900_000_000L
        assertEquals(x, SocialPostClock.millisFromUrl("https://x.com/akun/status/${(x - 1_288_834_974_657L) shl 22}", now))
        assertEquals(x, SocialPostClock.millisFromUrl("https://www.tiktok.com/@akun/video/${(x / 1000) shl 32}", now))
        listOf(
            "https://www.threads.com/@akun", "https://www.threads.com/search?q=promo", "https://x.com/akun",
            "https://www.threads.com/@akun/post/DAbc123", "https://contoh.com/post/DhMfMLTI81f", ""
        ).forEach { assertEquals(it, SocialPostClock.UNKNOWN, SocialPostClock.millisFromUrl(it, now)) }
        // Kode asal yang jatuh jauh di masa depan bukan kode postingan.
        assertEquals(SocialPostClock.UNKNOWN, SocialPostClock.millisFromCode("P__________", now))
    }

    @Test
    fun decorativeLettersBecomePlainText() {
        assertEquals("PROMO 50% s/d 22 Des ✨", PlainText.unstyle("𝗣𝗥𝗢𝗠𝗢 𝟱𝟬% s/d 𝟮𝟮 𝗗𝗲𝘀 ✨"))
        assertEquals("GRATIS", PlainText.unstyle("ＧＲＡＴＩＳ"))
        assertEquals("Kopi biasa ☕", PlainText.unstyle("Kopi biasa ☕"))
        assertEquals("2026-12-22", end("𝗣𝗥𝗢𝗠𝗢 s/d 𝟮𝟮 𝗗𝗲𝘀"))
    }

    // ------------------------------------------------------------------ masa berlaku

    @Test
    fun writtenEndDatesWin() {
        assertEquals("2026-12-31", end("Berlaku s/d 31 Desember 2026"))
        assertEquals("2026-12-28", end("Bagi tumbler tiap hari, periode 20-28 Des"))
        assertEquals("2027-01-05", end("Cashback 30% s/d 5 Jan"))
        assertEquals("2026-12-31", end("Promo 20/12 - 31/12 di semua outlet"))
        assertEquals("2026-12-31", end("Mulai hari ini sampai 31 Desember"))
        assertEquals("2026-12-31", end("Launching besok! Promo opening sampai akhir bulan"))
        assertEquals("2026-12-15", end("Diskon s/d 15 Desember")) // postingan ulang promo lama: memang sudah berakhir
        // "25-27 Desember" bukan tanggal 25 bulan 27, walau didahului "dari tgl" atau "mulai".
        val christmas = PromoPeriod.read("Beli 1 gratis 1 dari tgl 25-27 Desember 2026", wednesday)
        assertEquals("2026-12-25" to "2026-12-27", christmas.startIso to christmas.endIso)
        assertEquals("2026-12-20", end("Berlaku mulai 18-20 Des di semua outlet"))
        assertEquals("tanggal 3 berlaku lagi", "2027-01-03", end("Masuk gratis 24-25 Desember 2026 dan 3 Januari 2027 (reservasi H-1)"))
        assertEquals("2027-01-03", end("Masuk gratis 24-25 Des, 31 Des, dan Minggu 3 Jan"))
        assertEquals("pengumuman bukan masa berlaku", "2026-12-25", end("Diskon 24-25 Desember 2026. Pemenang diumumkan 3 Januari 2027"))
        assertNull("jam buka toko bukan masa promonya", end("Beli 1 gratis 1 selama 3 minggu!\nJam buka:\n17-23 Des 15.00-24.00\nMulai 24 Des 08.00-24.00"))
    }

    @Test
    fun startDatesAndPastStoriesAreNotEndDates() {
        assertNull(end("Promo mulai 14 Desember!"))
        assertNull(end("Diskon 50% sejak 1 Desember"))
        assertNull(end("Pemenang giveaway 10 Desember sudah kami umumkan"))
        assertNull(end("Promo mulai hari ini"))
        assertNull(end("Berlaku mulai besok"))
        assertEquals("2026-12-31", end("Mulai 20 Desember sampai 31 Desember"))
        val period = PromoPeriod.read("Promo mulai 20 Desember sampai 31 Desember", wednesday)
        assertEquals("2026-12-20", period.startIso)
        assertEquals("2026-12-31", period.endIso)
        assertEquals("2026-12-17", PromoPeriod.read("Gratis kopi mulai besok", wednesday).startIso)
    }

    @Test
    fun relativeWordsCountFromThePostingDay() {
        assertEquals("2026-12-17", end("Diskon 50% sepatu, terakhir besok! Mall Kelapa Gading lantai 2"))
        assertEquals("2026-12-17", end("Beli 1 gratis 1 cuma sampe besok ya guys"))
        assertEquals("2026-12-16", end("Gratis es kopi hari ini di Kokas"))
        assertEquals("2026-12-16", end("Flash sale malam ini jam 8"))
        assertEquals("2026-12-16", end("HARI TERAKHIR! Diskon 70%"))
        assertEquals("2026-12-17", end("Besok hari terakhir promo ini"))
        assertEquals("2026-12-20", end("Promo akhir pekan ini di semua gerai"))
        assertEquals("2026-12-20", end("Diskon minggu ini doang"))
        assertEquals("2026-12-27", end("Voucher berlaku sampai minggu depan"))
        assertEquals("2026-12-18", end("Berlaku sampai Jumat"))
        assertEquals("2026-12-31", end("Promo Desember: beli 2 gratis 1"))
        assertEquals("2026-12-31", end("Cashback sepanjang bulan ini"))
        assertEquals("2027-01-31", end("Diskon sampai akhir Januari"))
        assertEquals("2026-12-18", end("Tinggal 2 hari lagi, buruan klaim"))
    }

    @Test
    fun nothingIsInventedWhenThePeriodIsUnclear() {
        listOf(
            "Promo kopi beli 1 gratis 1",
            "Setiap Jumat gratis donat, hari ini rame banget",
            "Dalam 3 hari terakhir harga naik terus",
            "Gratis ongkir, besok aku kirim ya",
            "Tinggal 3 hari lagi menuju grand opening",
            "Hujan terus ya Jakarta, enaknya makan mie"
        ).forEach { assertNull(it, end(it)) }
        assertNull(PromoPeriod.endDateIso("", wednesday))
        assertNull(PromoPeriod.endDateIso(null, wednesday))
    }
}
