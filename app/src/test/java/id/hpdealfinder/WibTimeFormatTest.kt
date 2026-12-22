package id.hpdealfinder

import id.hpdealfinder.data.MallHuntConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random

/** Format jam yang lebih ringan harus menghasilkan teks yang persis sama dengan SimpleDateFormat. */
class WibTimeFormatTest {
    private fun reference(pattern: String, millis: Long, locale: Locale = Locale("id", "ID")): String =
        SimpleDateFormat(pattern, locale).apply { timeZone = MallHuntConstants.WIB_TIME_ZONE }.format(Date(millis))

    private val year2026 = 1_767_225_600_000L
    private val samples: List<Long> = buildList {
        val random = Random(7)
        repeat(5_000) { add(random.nextLong(0L, 4_102_444_800_000L)) }
        // Tepat di sekitar tengah malam WIB (17.00 UTC) dan pergantian bulan sepanjang satu tahun.
        for (day in 0L..366L) {
            val midnightWib = year2026 + day * MallHuntConstants.MILLIS_PER_DAY + 17 * MallHuntConstants.MILLIS_PER_HOUR
            addAll(listOf(midnightWib - 1, midnightWib, midnightWib + 1))
        }
    }

    @Test
    fun clockAndDateMatchSimpleDateFormat() = samples.forEach { t ->
        assertEquals(reference("HH:mm:ss", t), MallHuntConstants.formatClockWib(t))
        assertEquals(reference("yyyy-MM-dd", t, Locale.US), MallHuntConstants.currentWibDateIso(t))
        assertEquals(
            "Muncul ${reference("dd MMM · HH:mm:ss", t)} WIB (2 jam lalu)",
            MallHuntConstants.formatExactAppearanceWib(t, t + 2 * MallHuntConstants.MILLIS_PER_HOUR)
        )
    }

    @Test
    fun relativeTimeMatchesSimpleDateFormat() = samples.forEach { t ->
        fun after(millis: Long) = MallHuntConstants.formatRelativeTimeWib(t, t + millis)
        assertEquals("Baru saja · ${reference("HH:mm:ss", t)} WIB", after(4_000L))
        assertEquals("30 detik lalu · ${reference("HH:mm:ss", t)} WIB", after(30_000L))
        assertEquals("5 menit lalu · ${reference("HH:mm", t)} WIB", after(5 * MallHuntConstants.MILLIS_PER_MINUTE))
        assertEquals("3 jam lalu · ${reference("HH:mm", t)} WIB", after(3 * MallHuntConstants.MILLIS_PER_HOUR))
        assertEquals("2 hari lalu · ${reference("dd MMM HH:mm", t)}", after(2 * MallHuntConstants.MILLIS_PER_DAY))
    }

    @Test
    fun isoParserStaysStrictAfterBadInput() {
        val expected = year2026 - 7 * MallHuntConstants.MILLIS_PER_HOUR
        assertNull(MallHuntConstants.parseIsoDateToWibStartMillis("2026-13-45"))
        assertNull(MallHuntConstants.parseIsoDateToWibStartMillis("bukan tanggal"))
        assertEquals(expected, MallHuntConstants.parseIsoDateToWibStartMillis("2026-01-01"))
        assertEquals(expected, MallHuntConstants.parseIsoDateToWibStartMillis("2026-01-01T09:30:00Z"))
    }

    /** Formatter disimpan ulang, sedangkan sync dan UI memanggilnya dari thread berbeda secara bersamaan. */
    @Test
    fun safeAcrossThreads() {
        val expected = samples.map { reference("yyyy-MM-dd", it, Locale.US) }
        val pool = Executors.newFixedThreadPool(8)
        try {
            val jobs = List(8) { pool.submit(Callable { samples.map(MallHuntConstants::currentWibDateIso) }) }
            jobs.forEach { assertEquals(expected, it.get()) }
        } finally {
            pool.shutdownNow()
        }
    }
}
