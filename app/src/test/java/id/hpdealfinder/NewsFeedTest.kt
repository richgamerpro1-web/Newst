package id.hpdealfinder

import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.search.PromoSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

/** Berita: hanya yang benar soal promo, acara yang bisa didatangi, atau AI, dengan tanggal terbit aslinya. */
class NewsFeedTest {

    private var publishers = 0

    private fun item(title: String, date: String = "Tue, 22 Dec 2026 04:00:00 GMT", publisher: String = "Media ${++publishers}", suffix: String = " - $publisher") =
        "<item><title>$title$suffix</title><link>https://news.google.com/rss/articles/${title.hashCode()}</link><guid>${title.hashCode()}</guid>" +
            "<pubDate>$date</pubDate><source url=\"https://contoh.id\">$publisher</source></item>"

    private fun read(query: String?, vararg items: String) = NewsFeed.parse(
        "<?xml version=\"1.0\"?><rss><channel>${items.joinToString("")}</channel></rss>", query?.let(PromoSearch::parse), TUESDAY_NOON
    ) { text -> runCatching { SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).parse(text)!!.time }.getOrDefault(0L) }

    private fun kept(query: String?, vararg titles: String) = read(query, *titles.map { item(it) }.toTypedArray()).map { it.text }.toSet()

    @Test
    fun newsKeepsItsRealDateAndPublisher() {
        val news = read(
            null,
            item("Promo Alfamart 22 Desember, minyak goreng jadi Rp 30.000", date = "Tue, 22 Dec 2026 02:00:00 GMT", publisher = "Media Contoh"),
            item("Diskon kopi akhir tahun di 200 gerai Jakarta", publisher = "Media Contoh"),
            item("Kode redeem Free Fire hari ini gratis skin langka"),
            item("Harga emas naik tajam pada perdagangan hari ini"),
            item("Promo tanpa tanggal terbit yang tidak bisa dipercaya", date = ""),
            item("Promo dari masa depan yang tanggalnya pasti salah", date = "Fri, 25 Dec 2026 04:00:00 GMT")
        )
        assertEquals(listOf("Diskon kopi akhir tahun di 200 gerai Jakarta", "Promo Alfamart 22 Desember, minyak goreng jadi Rp 30.000"), news.map { it.text })
        assertTrue(news.all { it.author == "Media Contoh" && it.sourceChannel == NewsFeed.CHANNEL && it.takenAtMillis in 1..TUESDAY_NOON })
        assertEquals(
            setOf("Diskon kopi akhir tahun di 200 gerai Jakarta"),
            kept("promo kopi", "Diskon kopi akhir tahun di 200 gerai Jakarta", "Diskon sepatu akhir tahun di 200 gerai Jakarta")
        )
    }

    @Test
    fun publisherNameIsRemovedHoweverItIsWritten() {
        assertEquals("Promo kopi akhir tahun", NewsFeed.withoutPublisher("Promo kopi akhir tahun - Kabar Uji", "Kabar Uji"))
        assertEquals("Promo kopi akhir tahun", NewsFeed.withoutPublisher("Promo kopi akhir tahun - kabaruji - Kabaruji.com", "Kabaruji"))
        assertEquals("Promo kopi - khusus member", NewsFeed.withoutPublisher("Promo kopi - khusus member", "Kabar Uji"))
        val byAddress = read(null, item("Promo kopi akhir tahun di gerai Jakarta", publisher = "https://www.contoh.co.id/", suffix = " - contoh.co.id")).single()
        assertEquals("contoh.co.id" to "Promo kopi akhir tahun di gerai Jakarta", byAddress.author to byAddress.text)
        assertEquals("Kabaruji", read(null, item("Promo kopi akhir tahun di gerai Bandung", publisher = "| Kabaruji", suffix = " - | Kabaruji")).single().author)
        val caption = read(null, item("Promo kopi akhir tahun di gerai Jakarta. " + "Yuk ajak teman kalian mampir. ".repeat(10))).single().text
        assertTrue("keterangan foto bukan judul: $caption", caption.length <= 141 && caption.startsWith("Promo kopi akhir tahun di gerai Jakarta") && caption.endsWith("…"))
    }

    @Test
    fun onePublisherCannotFillTheList() {
        val same = (1..5).map { item("Promo kopi nomor $it di gerai Jakarta Selatan", publisher = "Media Rajin") }
        val news = read(null, *same.toTypedArray(), item("Diskon sepatu lari di mall Surabaya", publisher = "Media Lain"))
        assertEquals(2, news.count { it.author == "Media Rajin" })
        assertEquals(1, news.count { it.author == "Media Lain" })
    }

    @Test
    fun oldArticlesWithANewDateAreRecognisedByTheirYear() {
        assertEquals(
            setOf("Promo akhir tahun 2026 di seluruh gerai kopi", "Diskon tiket masuk taman bermain 2026/2027"),
            kept(null, "Promo Ramadan 2025 di seluruh gerai kopi", "Promo akhir tahun 2026 di seluruh gerai kopi", "Diskon tiket masuk taman bermain 2026/2027")
        )
    }

    @Test
    fun eventSearchShowsInvitationsNotStoriesAboutThem() {
        assertEquals(
            setOf("Band Uji Gelar Konser di Bandung 27 Desember 2026", "7 Konser Akhir Tahun di Jakarta dan Harga Tiketnya"),
            kept(
                "konser",
                "Band Uji Gelar Konser di Bandung 27 Desember 2026",
                "7 Konser Akhir Tahun di Jakarta dan Harga Tiketnya",
                "Menonton Konser Itu Ternyata Urusan yang Serius",
                "Konser Band Uji Dibatalkan, Penonton Minta Refund Tiket",
                "Ramai Jasa Antre Tiket Konser Band Uji di Jakarta",
                "Polisi Tangkap Pencuri Ponsel di Konser Akhir Tahun",
                "Personel Band Uji Kembali ke Rumah Jelang Konser Jakarta",
                "Deretan Barang yang Dilarang Saat Konser Band Uji di Jakarta"
            )
        )
        // Mencari bazar juga membaca kabar pameran atau festival di kota itu, asal memang di kota itu.
        assertEquals(
            setOf("Pameran Seni Uji Dibuka di Bandung hingga 3 Januari 2027"),
            kept("event bandung", "Pameran Seni Uji Dibuka di Bandung hingga 3 Januari 2027", "Pameran Seni Uji Dibuka di Medan hingga 3 Januari 2027")
        )
    }

    @Test
    fun freeCommunityServicesAreNotPromos() {
        val clinic = "Cek kesehatan gratis di puskesmas untuk semua warga"
        val coffee = "Kopi gratis untuk 500 pengunjung pertama akhir pekan ini"
        assertEquals(setOf(coffee), kept(null, clinic, coffee, "Masjid Raya bagikan makan siang gratis tiap Jumat"))
        assertEquals("kecuali memang itu yang dicari", setOf(clinic), kept("puskesmas gratis", clinic))
    }

    @Test
    fun freeMustBeAboutTheThingThatWasSearched() {
        assertEquals(
            setOf("Kopi gratis untuk 500 pengunjung pertama akhir pekan ini"),
            kept(
                "promo kopi",
                "Kopi gratis untuk 500 pengunjung pertama akhir pekan ini",
                "Berawal dari kedai kopi, warga dirikan perpustakaan anak gratis",
                "Gim Uji terjual 4 juta kopi, pemain dapat skin gratis"
            )
        )
    }

    @Test
    fun aiNewsNeedsNoPromo() {
        val ai = "OpenAI rilis model baru untuk ChatGPT versi gratis"
        assertEquals(setOf(ai), kept(null, ai, "3 Berita Terpopuler Tekno: HP Lipat hingga AI"))
        assertEquals(setOf(ai), kept("berita chatgpt", ai, "Google perbarui Gemini di ponsel Android"))
    }
}
