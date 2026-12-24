package id.hpdealfinder

import id.hpdealfinder.data.DayFit
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDays
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.search.PromoSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "Event akhir pekan ini": hari apa yang dimaksud, dan promo mana yang memang bisa dipakai di hari itu. */
class PromoDaysTest {

    private fun noon(iso: String) = MallHuntConstants.parseIsoDateToWibStartMillis(iso)!! + 12 * 3_600_000L

    private fun days(question: String, today: String = "2026-12-23"): String? =
        PromoDays.split(question).first?.let { PromoDays.window(it, noon(today)) }?.let { "${it.startIso}..${it.endIso}" }

    private fun fit(item: PromoItem, question: String, today: String = "2026-12-23") =
        PromoDays.fit(item, PromoDays.window(PromoDays.split(question).first!!, noon(today))!!)

    /** null: belum pasti. */
    private fun isOn(item: PromoItem, question: String, today: String = "2026-12-23"): Boolean? = when (fit(item, question, today)) {
        DayFit.MADE_FOR_IT, DayFit.YES -> true
        DayFit.UNKNOWN -> null
        DayFit.NO -> false
    }

    // ------------------------------------------------------------------ hari yang ditanyakan

    @Test
    fun wordsBecomeTheRightDates() {
        // Rabu 23 Desember 2026.
        mapOf(
            "promo hari ini" to "2026-12-23..2026-12-23",
            "ada apa malam ini?" to "2026-12-23..2026-12-23",
            "promo besok" to "2026-12-24..2026-12-24",
            "event akhir pekan ini di jakarta" to "2026-12-26..2026-12-27",
            "event sabtu minggu" to "2026-12-26..2026-12-27",
            "weekend depan ngapain" to "2027-01-02..2027-01-03",
            "promo minggu ini" to "2026-12-23..2026-12-27",
            "promo minggu depan" to "2026-12-28..2027-01-03",
            "event bulan ini" to "2026-12-23..2026-12-31",
            "event bulan depan" to "2027-01-01..2027-01-31",
            "event hari sabtu" to "2026-12-26..2026-12-26",
            "event hari minggu" to "2026-12-27..2026-12-27",
            "promo hari rabu" to "2026-12-23..2026-12-23",
            "event sabtu depan" to "2027-01-02..2027-01-02",
            "ada promo apa tanggal 25?" to "2026-12-25..2026-12-25",
            "promo tgl 5" to "2027-01-05..2027-01-05",
            "event 31 desember" to "2026-12-31..2026-12-31",
            "event 25-27 Des 2026" to "2026-12-25..2026-12-27",
            "event 2 januari" to "2027-01-02..2027-01-02",
            "besok sabtu 26 desember ada apa" to "2026-12-26..2026-12-26",
            "promo hari ini dan besok" to "2026-12-23..2026-12-24",
            "event besok atau lusa" to "2026-12-24..2026-12-25",
            "event jumat sampai minggu di jakarta" to "2026-12-25..2026-12-27",
            "event sabtu dan minggu" to "2026-12-26..2026-12-27",
            "promo makan siang senin-jumat" to "2026-12-28..2027-01-01",
            "event tanggal 24 dan 25" to "2026-12-24..2026-12-25",
            "event tgl 24 sama 25" to "2026-12-24..2026-12-25",
            "promo tanggal 24, 3 orang" to "2026-12-24..2026-12-24",
            "event 24, 25, dan 26 desember" to "2026-12-24..2026-12-26"
        ).forEach { (question, expected) -> assertEquals(question, expected, days(question)) }
        assertEquals("hari Sabtu: akhir pekannya mulai hari ini", "2026-12-26..2026-12-27", days("weekend ini", today = "2026-12-26"))
        assertEquals("hari Minggu: tinggal hari ini", "2026-12-27..2026-12-27", days("akhir pekan ini", today = "2026-12-27"))
    }

    @Test
    fun questionsWithoutADayStayWhole() {
        listOf("promo kopi terbaru", "gratisan jumat berkah", "promo akhir tahun", "30 hari terakhir", "promo mingguan", "beli 1 gratis 1", "nomor 2 syaratnya apa?").forEach {
            assertEquals(it, null to it, PromoDays.split(it))
        }
        assertEquals("akhir pekan ini", PromoDays.split("event Akhir Pekan ini di Jakarta").first)
        assertEquals("event di Jakarta", PromoDays.split("event Akhir Pekan ini di Jakarta").second.replace(Regex("\\s+"), " "))
        assertEquals("promo kopi", PromoDays.split("promo kopi hari ini dan besok").second.trim())
    }

    // ------------------------------------------------------------------ bisa dipakai di hari itu?

    @Test
    fun onlyTheWrittenDatesCount() {
        // Susunan kalimat seperti di katalog promo dan Threads.
        val train = card("kereta", "Naik kereta kota Rp1", text = "Periode: Kamis, 24 Desember 2026, Jumat, 25 Desember 2026, Kamis, 31 Desember 2026, Jumat, 1 Januari 2027 Lokasi: semua stasiun", ends = "2027-01-01")
        assertEquals("cuma 24, 25, 31, dan 1", false, isOn(train, "akhir pekan ini"))
        assertEquals(true, isOn(train, "besok"))
        assertEquals(true, isOn(train, "31 desember"))

        val park = card("taman", "Masuk gratis ke taman", text = "Periode kunjungan 24-25 Desember 2026 dan 3 Januari 2027", ends = "2026-12-25")
        assertEquals(false, isOn(park, "akhir pekan ini"))
        assertEquals(true, isOn(park, "weekend depan"))

        val lights = card("lampu", "Festival cahaya", text = "Berlangsung enam hari, mulai Selasa, 22 Desember hingga Minggu, 27 Desember 2026", ends = "2026-12-27")
        assertEquals(true, isOn(lights, "akhir pekan ini"))
        assertEquals(false, isOn(lights, "minggu depan"))

        val steak = card("steak", "Kentang goreng 10rb", text = "Berlangsung dua hari, yaitu 24–25 Desember 2026", ends = "2026-12-25")
        assertEquals("belum mulai", false, isOn(steak, "hari ini"))
        assertEquals(true, isOn(card("tiga", "Diskon 25, 26 dan 28 Desember"), "akhir pekan ini"))
        assertEquals(true, isOn(card("lintas", "Bazar 28 Desember - 3 Januari 2027"), "2 januari"))
        assertEquals("s/d hanya menyebut akhirnya", true, isOn(card("sd", "Diskon 30% s/d 31 Desember 2026", ends = "2026-12-31"), "besok"))
    }

    @Test
    fun promosForCertainWeekdaysAreNotForEveryDay() {
        val coffee = card("kopi", "Kopi 12rb", text = "Hanya berlaku pada hari Selasa, Rabu, dan Kamis, 16–31 Desember 2026", ends = "2026-12-31")
        assertEquals(true, isOn(coffee, "hari ini"))
        assertEquals(false, isOn(coffee, "akhir pekan ini"))
        val bean = card("bean", "Semua kopi 5rb", text = "Setiap Senin, Rabu, dan Jumat, 14–31 Desember 2026", ends = "2026-12-31")
        assertEquals(false, isOn(bean, "besok"))
        assertEquals(true, isOn(bean, "tanggal 25"))
        val lunch = card("siang", "Paket siang 25rb Senin-Jumat", ends = "2026-12-31")
        assertEquals(false, isOn(lunch, "akhir pekan ini"))
        assertEquals(true, isOn(lunch, "besok"))
        assertEquals("tanpa tanggal pun harinya jelas", true, isOn(card("kfc", "Ayam 10 potong 99rb setiap Selasa"), "hari selasa"))
        assertEquals("jam buka toko bukan masa promo", true, isOn(card("toko", "Diskon 20% sampai 31 Desember 2026. Jam buka Senin-Jumat 10.00-21.00", ends = "2026-12-31"), "hari sabtu"))
        // Tanggal yang ada nama harinya bukan promo mingguan, dan satu baris di daftar promo tidak berlaku untuk semuanya.
        assertEquals(true, isOn(card("tgl", "Berlaku pada Kamis, 24 Desember 2026"), "besok"))
        assertNull(isOn(card("daftar", "Promo kopi", text = "• Toko A 10rb setiap Senin\n• Toko B beli 2 gratis 1\n• Toko C diskon 50%", ageHours = 30), "hari ini"))
    }

    @Test
    fun madeForThatDayComesFirst() {
        val allMonth = card("sebulan", "Diskon HP", text = "Berlaku 1–31 Desember 2026", ends = "2026-12-31", ageHours = 1)
        val tuesday = card("selasa", "Kopi 12rb", text = "Berlaku setiap hari Selasa dan Kamis hingga 31 Desember 2026", ends = "2026-12-31", ageHours = 30)
        val undated = card("tanpa", "Beli 1 gratis 1 roti", ageHours = 30)
        val night = card("malam", "Konser 26 Desember 2026", ends = "2026-12-26", ageHours = 40)
        assertEquals(DayFit.MADE_FOR_IT, fit(tuesday, "promo selasa"))
        assertEquals(DayFit.YES, fit(allMonth, "promo selasa"))
        assertEquals(DayFit.MADE_FOR_IT, fit(night, "akhir pekan ini"))
        val order = PromoSearch.ranked(listOf(allMonth, undated, night, tuesday), PromoSearch.parse("promo selasa"), noon("2026-12-23")).map { it.id }
        assertEquals("yang tidak berlaku hari itu tetap ada, di paling bawah", listOf("selasa", "sebulan", "tanpa", "malam"), order)
    }

    @Test
    fun unknownStaysUnknown() {
        val undated = card("tanpa", "Beli 1 gratis 1 roti di Tebet", ageHours = 30)
        assertNull(isOn(undated, "akhir pekan ini"))
        assertEquals("diunggah hari itu juga", true, isOn(card("segar", "Beli 1 gratis 1 roti di Tebet", ageHours = 1), "hari ini", today = "2026-12-22"))
        assertNull("sudah buka, tetapi promonya sampai kapan?", isOn(card("buka", "Toko baru resmi dibuka pada Selasa, 22 Desember 2026", ageHours = 30), "akhir pekan ini"))
        assertEquals("baru dibuka lusa", false, isOn(card("nanti", "Grand opening mulai 25 Desember", ageHours = 30), "besok"))
        val news = card("kabar", "Model AI baru dirilis 5 Januari", kategori = KategoriPromo.AI, ageHours = 1)
        assertEquals(true, isOn(news, "hari ini", today = "2026-12-22"))
        assertNull(isOn(news, "hari ini"))
        // Sudah lewat waktu ditulis: cerita, bukan masa berlaku.
        assertNull(isOn(card("cerita", "Kemarin 19 Desember beli roti, hari ini masih diskon lho di Tebet", ageHours = 30), "akhir pekan ini"))
    }
}
