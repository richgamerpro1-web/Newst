package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.SourceLink
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.scraper.PromoCatalog
import id.hpdealfinder.discovery.OfficialFeedMapper
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.intel.IntelArticle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dari sumber mentah menjadi promo dengan wilayah, kategori, dan status verifikasi yang jujur. */
class PromoPipelineTest {
    private fun annotate(item: id.hpdealfinder.data.local.PromoItem, text: String? = null) = testCatalog.annotator.annotate(item, NOW, text)

    private fun article(sourceId: String, title: String, summary: String = "", ageHours: Long = 2) = IntelArticle(
        id = "a_${title.hashCode()}", sourceId = sourceId, sourceName = sourceId, category = "LOCAL_DEALS", reliability = "OFFICIAL",
        url = "https://contoh.example/$sourceId/${title.hashCode()}", canonicalUrl = "https://contoh.example/$sourceId/${title.hashCode()}",
        titleOriginal = title, summaryOriginal = summary, publishedMillis = NOW - ageHours * HOUR, hasRealDate = true,
        fetchedMillis = NOW, updatedMillis = NOW, eventId = "e"
    )

    private fun mapped(sourceId: String, title: String, summary: String = "", ageHours: Long = 2) = testCatalog.sources.feed(sourceId)!!.let { feed ->
        OfficialFeedMapper.toItem(article(sourceId, title, summary, ageHours), feed, testCatalog.malls[feed.mallId], feed.mallId?.let(testCatalog::tenantsOf), NOW)
    }

    // ------------------------------------------------------------------ verifikasi

    @Test
    fun hanyaSumberResmiDenganTautanYangTerverifikasi() {
        val official = annotate(promo("1", handle = "@grandindo"))
        assertEquals(VerificationStatus.VERIFIED, official.verification.status)
        assertEquals("Diumumkan Grand Indonesia", official.verification.reason)
        assertEquals("grand-indonesia", official.item.mallId)

        val stranger = annotate(promo("2", text = "Gratis iPhone di Grand Indonesia"))
        assertEquals(VerificationStatus.UNVERIFIED, stranger.verification.status)
        assertEquals("mall yang disebut tetap dikenali", "grand-indonesia", stranger.item.mallId)

        val curator = annotate(promo("3", handle = "@katalogpromosi", verified = true))
        assertEquals("pengumpul promo bukan pemilik promonya", VerificationStatus.UNVERIFIED, curator.verification.status)

        val noLink = annotate(promo("4", handle = "@grandindo").copy(sourceLinks = emptyList()))
        assertEquals(VerificationStatus.UNVERIFIED, noLink.verification.status)
    }

    @Test
    fun tautanResmiYangDitempelOrangLainBukanBukti() {
        val post = promo("1").let { it.copy(sourceLinks = it.sourceLinks + SourceLink("Situs", "https://www.grand-indonesia.com/promo")) }
        assertEquals(VerificationStatus.UNVERIFIED, annotate(post).verification.status)
        val lookalike = promo("2", url = "https://grand-indonesia.com.penipu.example/promo")
        assertEquals(VerificationStatus.UNVERIFIED, annotate(lookalike).verification.status)
        val real = promo("3", url = "https://www.grand-indonesia.com/promo")
        assertEquals(VerificationStatus.VERIFIED, annotate(real).verification.status)
    }

    @Test
    fun katalogDanBeritaTidakPernahDianggapSumberResmi() {
        // Nama medianya kebetulan sama dengan nama akun resmi.
        val catalog = annotate(promo("k", handle = "@grandindo", url = "https://katalogpromosi.com/promo-a/", channel = PromoCatalog.CHANNEL))
        assertEquals(VerificationStatus.UNVERIFIED, catalog.verification.status)
        assertEquals("situs:katalogpromosi.com", catalog.verification.sourceId)

        val headline = promo("b", title = "Diskon tiket di Grand Indonesia", handle = "grandindo", url = "https://news.google.com/a", channel = NewsFeed.CHANNEL)
        assertTrue("judul berita bukan penawaran", !PromoVerifier.isDeal(headline))
        assertEquals(VerificationStatus.UNVERIFIED, annotate(headline).verification.status)
        val categories = ContentClassifier.classify(headline).categories
        assertTrue("$categories", categories.containsAll(setOf(FeedCategory.NEWS, FeedCategory.PROMOTIONS)))
    }

    @Test
    fun promoLewatTanggalLangsungKedaluwarsa() {
        val item = annotate(promo("1", handle = "@grandindo", end = "2026-12-25")).item
        assertEquals(VerificationStatus.VERIFIED, PromoVerifier.currentStatus(item, NOW))
        assertEquals("tanpa menunggu sinkron", VerificationStatus.EXPIRED, PromoVerifier.currentStatus(item, NOW + 2 * DAY))
        assertEquals(VerificationStatus.UNAVAILABLE, PromoVerifier.currentStatus(item.copy(statusStok = StockStatus.HABIS), NOW))
    }

    @Test
    fun setiapPromoTerverifikasiPunyaSumberYangBisaDilacak() {
        val items = listOf(
            promo("1", handle = "@grandindo"), promo("2", handle = "@plazaindonesia"),
            mapped("resmi_moi_voucher", "H&M"), mapped("resmi_pik_kabar", "Diskon 30% Koleksi Natal")
        ).map { annotate(it) }
        items.forEach {
            assertEquals(it.item.id, VerificationStatus.VERIFIED, it.verification.status)
            assertTrue(it.item.sourceLinks.first().url.startsWith("https://"))
            assertTrue(!it.verification.sourceId.isNullOrBlank())
        }
    }

    // ------------------------------------------------------------------ wilayah

    @Test
    fun wilayahDariIsiPromoBukanTebakan() {
        val unknown = annotate(promo("1", text = "Promo kembali hadir! Gratis kopi", city = "Bali", mall = "Cek Sumber")).item
        assertEquals("kota dari ekstraksi offline yang salah tidak dipercaya", emptyList<String>(), unknown.regionIds)

        val seminyak = annotate(promo("2"), "Gratis gelato di Seminyak khusus hari ini").item
        assertEquals(listOf("seminyak"), seminyak.regionIds)
        assertEquals("Seminyak", seminyak.kotaLokasi)

        val mall = annotate(promo("3", text = "Gratis tote bag di Beachwalk")).item
        assertEquals(listOf("kuta"), mall.regionIds)
        assertEquals("beachwalk", mall.mallId)
    }

    @Test
    fun beritaNasionalTidakDiberiLabelKotaDariIsinya() {
        val interview = annotate(mapped("berita_antara", "Harga beras stabil", "Kata menteri di Jakarta, Kamis")).item
        assertEquals(listOf("nasional"), interview.regionIds)
        val local = annotate(mapped("berita_antara", "Banjir di Jakarta Utara surut")).item
        assertEquals(listOf("jakarta-utara"), local.regionIds)
        val bogor = annotate(mapped("berita_antara_megapolitan", "Wali Kota Bogor resmikan taman")).item
        assertEquals("kanal Megapolitan bukan berarti Jakarta", listOf("bogor"), bogor.regionIds)
        val bali = annotate(mapped("berita_antara_bali", "Festival seni dibuka")).item
        assertEquals(listOf("bali"), bali.regionIds)
    }

    // ------------------------------------------------------------------ RSS resmi

    @Test
    fun voucherResmiTidakMengarangBesaran() {
        val voucher = mapped("resmi_moi_voucher", "H&M")
        assertEquals("Voucher H&M", voucher.namaEvent)
        assertEquals("besaran tidak ditulis di feed", "", voucher.freeItem)
        assertEquals(PromoDateParser.NOT_MENTIONED, voucher.tanggalBerakhir)
        assertEquals(OfficialFeedMapper.NO_AI_LABEL, voucher.aiSourceLabel)
        assertTrue("besaran promo" in PromoVerifier.missingInfo(voucher))
        assertTrue("tanggal berakhir" in PromoVerifier.missingInfo(voucher))
    }

    @Test
    fun besaranDanTanggalDisalinApaAdanya() {
        val promo = mapped("resmi_pik_kabar", "Sweet Christmas", "Diskon hingga 50% mulai 27 November 2026 hingga 10 Januari 2027")
        assertEquals("Diskon hingga 50%", promo.freeItem)
        assertEquals("2027-01-10", promo.tanggalBerakhir)
        assertEquals(KategoriPromo.PROMO, promo.kategori)
        val opening = mapped("resmi_pik_kabar", "Toko baru dibuka 15 Desember 2026", "Promo pembukaan menunggu kamu")
        assertEquals("tanggal buka bukan tanggal berakhir", PromoDateParser.NOT_MENTIONED, opening.tanggalBerakhir)
        val blog = mapped("resmi_discovery_kabar", "Tempat melihat matahari terbenam di Kuta")
        assertEquals("artikel tanpa penawaran bukan promo", KategoriPromo.BERITA, blog.kategori)
    }

    @Test
    fun tanggalAkhirHanyaDariBatasYangTertulis() {
        assertEquals("2026-12-31", OfficialFeedMapper.endDateIn("Berlaku s/d 31 Desember 2026", NOW))
        assertEquals("2027-01-10", OfficialFeedMapper.endDateIn("27 November 2026 - 10 Januari 2027", NOW))
        assertNull(OfficialFeedMapper.endDateIn("Hadir 25 Desember 2026", NOW))
        assertNull(OfficialFeedMapper.endDateIn("Hemat sampai 50% setiap hari", NOW))
    }

    // ------------------------------------------------------------------ kategori

    private fun labels(item: id.hpdealfinder.data.local.PromoItem) = ContentClassifier.classify(item)

    @Test
    fun satuPromoBisaMasukBeberapaKategori() {
        val coffee = labels(promo("1", title = "Voucher kopi", text = "Kode promo beli 1 gratis 1 kopi susu"))
        assertTrue(coffee.categories.containsAll(setOf(FeedCategory.VOUCHERS, FeedCategory.FOOD, FeedCategory.PROMOTIONS)))
        val giveaway = labels(promo("2", text = "Giveaway tote bag, follow dan tag teman", section = "GRATISAN"))
        assertEquals(FeedCategory.GIVEAWAYS, giveaway.primary)
        assertTrue(FeedCategory.FREEBIES in giveaway.categories)
        val flash = labels(promo("3", text = "Flash sale sepatu sneakers diskon 70%"))
        assertTrue(flash.categories.containsAll(setOf(FeedCategory.FLASH_SALES, FeedCategory.SHOPPING)))
        assertTrue(DealTopic.FASHION in flash.topics)
        val phone = labels(promo("4", text = "Diskon smartphone Samsung"))
        assertTrue(FeedCategory.SHOPPING in phone.categories && DealTopic.ELECTRONICS in phone.topics)
    }

    @Test
    fun obrolanDanInfoAiBukanPromo() {
        assertEquals(emptySet<FeedCategory>(), labels(promo("1", text = "Diskon apa ya hari ini", section = "SOSIAL", kategori = KategoriPromo.SOSIAL)).categories)
        assertEquals(emptySet<FeedCategory>(), labels(promo("2", section = "AI", kategori = KategoriPromo.AI)).categories)
        assertEquals(setOf(FeedCategory.NEWS), labels(news("3", "Diskon tarif tol saat libur")).categories)
    }

    @Test
    fun jenisVoucherResmiDiambilDariDirektoriMall() {
        val crepes = mapped("resmi_moi_voucher", "D’Crepes")
        assertTrue("tenant makanan harus masuk Makanan: ${crepes.tags}", FeedCategory.FOOD in labels(crepes).categories)
        val fashion = mapped("resmi_moi_voucher", "H&M")
        assertTrue(FeedCategory.SHOPPING in labels(fashion).categories)
        assertTrue(FeedCategory.VOUCHERS in labels(fashion).categories && FeedCategory.MALL in labels(fashion).categories)
    }
}
