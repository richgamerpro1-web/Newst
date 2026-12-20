package id.hpdealfinder

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PromoDateParserTest {

    // 20 Desember 2026, 10:00 WIB
    private val ref = 1_797_735_600_000L

    @Test
    fun referenceIsTwentiethDecember() {
        assertEquals("2026-12-20", MallHuntConstants.currentWibDateIso(ref))
    }

    @Test
    fun endDateAfterCueWithMonthName() {
        assertEquals("2026-12-31", PromoDateParser.extractEndDateIso("Promo berlaku s/d 31 Desember 2026 ya!", ref))
        assertEquals("2026-12-25", PromoDateParser.extractEndDateIso("Gratis kopi, sampai tanggal 25 Des", ref))
    }

    @Test
    fun dayRangeUsesLastDay() {
        assertEquals("2026-12-27", PromoDateParser.extractEndDateIso("Bazaar 20-27 Des di Kokas", ref))
    }

    @Test
    fun crossYearRangeRollsToNextYear() {
        assertEquals("2027-01-05", PromoDateParser.extractEndDateIso("Periode 20 Des - 5 Jan", ref))
    }

    @Test
    fun numericDateAfterCueWithoutYear() {
        assertEquals("2026-12-25", PromoDateParser.extractEndDateIso("Berlaku hingga 25/12", ref))
    }

    @Test
    fun numericDateWithYear() {
        assertEquals("2026-12-31", PromoDateParser.extractEndDateIso("jam 10.00-22.00 tgl 31/12/2026", ref))
    }

    @Test
    fun halfPriceAndQuantitiesAreNotDates() {
        assertNull(PromoDateParser.extractEndDateIso("Diskon 1/2 harga untuk 2 orang", ref))
        assertNull(PromoDateParser.extractEndDateIso("12.12 sale besar-besaran", ref))
    }

    @Test
    fun normalizeHandlesIsoAndIndonesianFormats() {
        assertEquals("2026-12-31", PromoDateParser.normalizeToIso("2026-12-31", ref))
        assertEquals("2027-01-02", PromoDateParser.normalizeToIso("2 Januari 2027", ref))
        assertNull(PromoDateParser.normalizeToIso("Belum disebutkan", ref))
        assertNull(PromoDateParser.normalizeToIso("", ref))
    }

    @Test
    fun pastAndDaysUntil() {
        assertTrue(PromoDateParser.isPast("2026-12-19", ref))
        assertFalse(PromoDateParser.isPast("2026-12-20", ref))
        assertFalse(PromoDateParser.isPast(PromoDateParser.NOT_MENTIONED, ref))
        assertEquals(0, PromoDateParser.daysUntil("2026-12-20", ref))
        assertEquals(1, PromoDateParser.daysUntil("2026-12-21", ref))
        assertEquals(-1, PromoDateParser.daysUntil("2026-12-19", ref))
        assertNull(PromoDateParser.daysUntil("Belum disebutkan", ref))
    }

    @Test
    fun soldOutDetectionIgnoresWhileStocksLastPhrases() {
        assertFalse(MallHuntConstants.looksSoldOutOrEnded("Berlaku sampai stok habis!"))
        assertFalse(MallHuntConstants.looksSoldOutOrEnded("Promo berakhir 31 Des, jangan sampai kehabisan"))
        assertTrue(MallHuntConstants.looksSoldOutOrEnded("Udah habis guys, makasih"))
        assertTrue(MallHuntConstants.looksSoldOutOrEnded("SOLD OUT"))
        assertTrue(MallHuntConstants.looksSoldOutOrEnded("Kuota habis ya"))
        assertTrue(MallHuntConstants.looksSoldOutOrEnded("promo sudah berakhir"))
    }
}
