package id.hpdealfinder

import id.hpdealfinder.data.InstantClassifier
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.scraper.PromoCatalog
import id.hpdealfinder.data.scraper.RawThreadPost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

/** Katalog promo: yang diambil judul, pembuka, waktu, tempat, dan syaratnya, bukan seluruh artikelnya. */
class PromoCatalogTest {

    private fun item(
        title: String,
        article: String,
        category: String = "Kuliner",
        date: String = "Tue, 22 Dec 2026 02:00:00 +0000",
        link: String = "https://katalogpromosi.com/artikel-${title.hashCode()}/"
    ) = "<item><title>$title</title><link>$link</link><pubDate>$date</pubDate><category><![CDATA[$category]]></category>" +
        "<content:encoded><![CDATA[$article]]></content:encoded></item>"

    private fun parse(vararg items: String): List<RawThreadPost> = PromoCatalog.parse(
        "<?xml version=\"1.0\"?><rss xmlns:content=\"http://purl.org/rss/1.0/modules/content/\"><channel>${items.joinToString("")}</channel></rss>", TUESDAY_NOON
    ) { text -> runCatching { SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).parse(text)!!.time }.getOrDefault(0L) }

    private fun cardOf(post: RawThreadPost) = FreeAiRouter(clock = { TUESDAY_NOON }).extractOfflineInstant(post, InstantClassifier.classify(post))

    private val coffee = item(
        "Promo Kedai Uji Beli 1 Gratis 1",
        "<p>Promo Kedai Uji Beli 1 Gratis 1 berlaku 22-24 Desember 2026 untuk semua minuman ukuran besar.</p>" +
            "<p><img src=\"https://katalogpromosi.com/wp-content/uploads/2026/12/poster.jpg\"/></p>" +
            "<p>Kapan promo ini berlaku?<br/>Promo berlaku 22-24 Desember 2026.</p>" +
            "<h3>Di mana promo ini berlaku?</h3><p>Promo berlaku di outlet berikut:</p><ul><li>Kota Kasablanka</li><li>Tunjungan Plaza</li></ul>" +
            "<h3>Syarat &amp; Ketentuan</h3><ul><li>Berlaku 22-24 Desember 2026</li><li>Minimal belanja Rp50.000.</li>" +
            "<li>Promo berlaku selama periode promo berlangsung.</li><li>Tidak bisa digabung promo lain</li></ul><p>Siapa yang bisa ikut?</p><p>Semua orang.</p>"
    )

    @Test
    fun onlyTheUsefulLinesAreKept() {
        val post = parse(coffee).single()
        assertEquals(
            """
            Promo Kedai Uji Beli 1 Gratis 1
            Berlaku 22-24 Desember 2026 untuk semua minuman ukuran besar.
            Periode: Promo berlaku 22-24 Desember 2026.
            Lokasi: Kota Kasablanka, Tunjungan Plaza
            Syarat:
            - Minimal belanja Rp50.000
            - Tidak bisa digabung promo lain
            """.trimIndent(),
            post.text
        )
        assertEquals(listOf("https://katalogpromosi.com/wp-content/uploads/2026/12/poster.jpg"), post.imageUrls)
        assertEquals(PromoCatalog.CHANNEL, post.sourceChannel)
        assertEquals("2026-12-22", post.publishedAtIso)
    }

    @Test
    fun cardShowsBenefitPeriodAndTerms() {
        val card = cardOf(parse(coffee).single())
        assertEquals("Promo Kedai Uji Beli 1 Gratis 1", card.namaEvent)
        assertEquals("Berlaku 22-24 Desember 2026 untuk semua minuman ukuran besar.", card.freeItem)
        assertEquals("Periode: Promo berlaku 22-24 Desember 2026.\nLokasi: Kota Kasablanka, Tunjungan Plaza", card.ringkasan)
        assertEquals(listOf("Minimal belanja Rp50.000", "Tidak bisa digabung promo lain"), card.syaratKlaim)
        assertEquals("2026-12-24", card.tanggalBerakhir)
        assertEquals("Kota Kasablanka", card.namaMall)
        assertEquals(KategoriPromo.PROMO, card.kategori)
        assertTrue(InstantClassifier.belongsInFeed(parse(coffee).single(), InstantClassifier.classify(parse(coffee).single()), matchesSearch = false))
    }

    @Test
    fun eventsAreToldApartAndTermsDoNotDecideTheKind() {
        val fair = parse(item("Pasar Seni Uji di Bandung", "<p>Pasar Seni Uji di Bandung menghadirkan 40 seniman pada 26 Desember 2026.</p>", category = "Event")).single()
        assertEquals(PromoCatalog.EVENT, fair.sourceMethod)
        assertEquals(KategoriPromo.EVENT, cardOf(fair).kategori)
        assertEquals("MALL", cardOf(fair).cachedSection)

        val shoes = parse(
            item(
                "Promo Sepatu Uji Diskon 30%",
                "<p>Promo Sepatu Uji Diskon 30% untuk semua model lari sampai 31 Desember 2026.</p>" +
                    "<p>Syarat &amp; Ketentuan</p><p>Tidak berlaku di toko yang sedang grand opening</p>"
            )
        ).single()
        assertEquals("syaratnya menyebut grand opening, promonya bukan acara", KategoriPromo.PROMO, cardOf(shoes).kategori)
    }

    @Test
    fun howToClaimIsUsedWhenThereAreNoTerms() {
        val post = parse(
            item(
                "Promo Roti Uji Hemat 20%",
                "<p>Promo Roti Uji Hemat 20% untuk pembelian lewat aplikasi selama akhir pekan.</p>" +
                    "<p>Q: Bagaimana cara mendapatkan promo ini?</p><p>A: Tunjukkan aplikasinya ke kasir sebelum membayar.</p>"
            )
        ).single()
        assertTrue(post.text, post.text.endsWith("Syarat:\n- Tunjukkan aplikasinya ke kasir sebelum membayar."))
    }

    @Test
    fun openingThatContinuesThePriceKeepsTheWholeSentence() {
        val post = parse(item("Promo Taman Uji Rp166.000", "<p>Promo Taman Uji Rp166.000/orang untuk pembelian minimal tiga tiket.</p>")).single()
        assertEquals("Promo Taman Uji Rp166.000/orang untuk pembelian minimal tiga tiket.", PromoCatalog.benefitOf(post.text))
    }

    @Test
    fun articlesWithoutAReliableDateOrFromElsewhereAreSkipped() {
        val body = "<p>Kalimat pembuka yang cukup panjang untuk dianggap paragraf.</p>"
        assertTrue(
            parse(
                item("Promo tanpa tanggal", body, date = ""),
                item("Promo dari masa depan", body, date = "Fri, 25 Dec 2026 02:00:00 +0000"),
                item("Promo dari situs lain", body, link = "https://contoh.com/promo/"),
                item("Pendek", body)
            ).isEmpty()
        )
        // Pertanyaan yang jawabannya tidak memberi tahu apa-apa tidak menambah baris.
        val vague = parse(item("Promo Kedai Uji Kopi 10rb", "$body<p>Kapan promonya?</p><p>Promo berlaku selama periode promo berlangsung.</p>")).single()
        assertFalse(vague.text, "Periode:" in vague.text)
    }
}
