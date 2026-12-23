package id.hpdealfinder

import id.hpdealfinder.data.ClaimSteps
import id.hpdealfinder.data.InstantClassifier
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.PlainText
import id.hpdealfinder.data.PostJudge
import id.hpdealfinder.data.scraper.NewsFeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Penawaran sungguhan atau obrolan, untuk orang Indonesia atau bukan, dan apa syaratnya. */
class PostUnderstandingTest {

    @Test
    fun realOffersAreToldApartFromChatter() {
        val offers = listOf(
            "Beli 1 gratis 1 semua varian kopi, khusus hari ini di semua gerai!",
            "Diskon 50% untuk pembelian kedua, periode 20-31 Desember 2026",
            "GIVEAWAY! Follow, like, dan tag 2 teman. Hadiah voucher belanja 100rb",
            "Bazaar kuliner akhir pekan ini di lantai 1, masuk gratis mulai jam 10.00",
            "Jangan lupa klaim voucher belanja, kode : SERBUHEMAT23"
        )
        offers.forEach { assertTrue(it, PostJudge.isRealOffer(it, isOfficial = false)) }

        val chatter = listOf(
            "Besok Senin kopi apa yang promo?",
            "Kak bagi voucher dong",
            "Selamat untuk pemenang giveaway kemarin, makasih semuanya",
            "Dijual voucher makan 100rb nego, minat dm",
            "Rumah subsidi promo dp 0 rupiah free akad, cluster baru",
            "Lowongan kerja barista, promo jabatan cepat",
            "Katanya promo, ternyata zonk. Kapok aku"
        )
        chatter.forEach { assertFalse(it, PostJudge.isRealOffer(it, isOfficial = false)) }
    }

    @Test
    fun soldOutIsAStatementNotACondition() {
        assertTrue(PostJudge.saysItIsOver("Maaf ya, promonya sudah berakhir."))
        assertFalse(PostJudge.saysItIsOver("Kalau nggak bisa diredeem berarti kuotanya sudah habis."))
    }

    @Test
    fun postsForOtherCountriesAreRecognised() {
        listOf(
            "Promo kopi 10rb buat kamu yang lagi di Jakarta", "Flash Sale Rp 99.000 only today at all stores nationwide",
            "Buy 1 get 1 matcha"
        ).forEach { assertTrue(it, PostJudge.isForIndonesia(it)) }
        listOf(
            "Baucar percuma untuk korang, jom tebus dekat kedai esok", "Christmas sale up to 50% off, starts at PHP 499 only this week in all branches",
            "今日のプロモーションはコーヒー半額です", "Khuyến mãi đặc biệt dành cho các bạn"
        ).forEach { assertFalse(it, PostJudge.isForIndonesia(it)) }
    }

    @Test
    fun aiNewsIsNotEveryMentionOfAi() {
        listOf("OpenAI merilis fitur baru di ChatGPT", "Google rilis Gemini Pro versi baru", "Tips memakai AI buat kerja").forEach { assertTrue(it, PostJudge.isAboutAi(it)) }
        listOf(
            "@meta.ai carikan resep nasi goreng", "Ramalan zodiak Gemini hari ini", "HP baru kamera 50MP AI baterai 5000 mAh promo",
            "Ai là người bạn yêu quý nhất ở đây"
        ).forEach { assertFalse(it, PostJudge.isAboutAi(it)) }
    }

    @Test
    fun titleSkipsGreetingsAndNeverCutsAWord() {
        assertEquals("Promo kopi 10rb di semua gerai", PostJudge.headline("Malam warga!\n✨✨\nPromo kopi 10rb di semua gerai\nBuruan"))
        assertEquals("CEK KODE PROMO TERBARU", PostJudge.headline("DORRR 💥\nCEK KODE PROMO TERBARU"))
        val long = PostJudge.headline("Diskon besar untuk semua pelanggan setia yang belanja minimal seratus ribu rupiah di gerai mana pun")
        assertTrue(long, long.length <= 75 && long.endsWith("...") && "Diskon besar untuk semua pelanggan setia yang belanja minimal seratus ribu rupiah".startsWith(long.removeSuffix("...")))
        assertTrue(long.removeSuffix("...").split(' ').last() in listOf("minimal", "seratus", "ribu"))
    }

    @Test
    fun excerptKeepsNumbersWhole() {
        assertEquals("Es kopi cuma…", PlainText.excerpt("Es kopi cuma 10K sampai besok", 14))
        assertEquals("pendek", PlainText.excerpt("pendek", 14))
        assertEquals("tanpaspasi…", PlainText.excerpt("tanpaspasisamasekali", 10))
    }

    @Test
    fun claimStepsComeFromTheTextOnly() {
        assertEquals(
            listOf("Minimal belanja Rp50.000", "Pakai kode HEMAT50", "Bayar pakai QRIS BCA"),
            ClaimSteps.from("Diskon 20%, minimal belanja Rp50.000. Kode promo: HEMAT50, bayar pakai QRIS BCA.")
        )
        assertEquals(listOf("Follow, like, tag teman sesuai aturan di postingannya"), ClaimSteps.from("Giveaway! Follow akun ini, like, dan tag 2 teman"))
        // "Minuman" bukan "minimal", dan "Kode promo GOPAY" menyebut mereknya.
        assertEquals(listOf(ClaimSteps.SEE_SOURCE), ClaimSteps.from("Semua minuman 10rb. Toy Story hadir lagi! KODE PROMO GOPAY di aplikasi"))
    }

    @Test
    fun placesAreReadNotGuessed() {
        assertEquals("Kota Kasablanka" to "Jakarta Selatan", Places.mallAndCity("Bazaar di Kokas lantai 2"))
        assertEquals("Jakarta Timur", Places.cityIn("Masuk gratis ke TMII"))
        assertEquals("Solo", Places.cityIn("Wargaa Solo buruan cobain"))
        assertEquals("Bandung", Places.cityIn("Ngopi di Braga yuk"))
        listOf("Nasi padang 10rb", "Main solo leveling", "Nasib malang", "Real Madrid lawan Braga nanti malam").forEach { assertNull(it, Places.cityIn(it)) }
        assertNull("banyak kota = promo nasional", Places.cityIn("Berlaku di Bandung, Surabaya, Medan, dan Bali"))
        assertEquals(setOf("Bandung", "Surabaya"), Places.citiesIn("Ada di Bandung dan Tunjungan Plaza"))
    }

    @Test
    fun freeMeansNothingHasToBeBoughtFirst() {
        listOf("1000 cup kopi gratis hari ini, tanpa minimal belanja", "Masuk museum gratis sampai 31 Desember", "Bagi-bagi tumbler untuk 20 orang pertama").forEach {
            assertTrue(it, PostJudge.isTrulyFree(it))
        }
        listOf(
            "Beli 1 gratis 1 semua kopi", "BUY 1 GET 1 FREE", "Gratis tumbler setiap pembelian 2 kopi", "Gratis ongkir ke seluruh Indonesia",
            "Es krim gratis, min. belanja Rp50.000"
        ).forEach { assertFalse(it, PostJudge.isTrulyFree(it)) }
        assertEquals("FREEBIES", InstantClassifier.classify(post("1000 cup kopi gratis hari ini di cabang Merr, buruan datang!")).category)
        assertEquals("GIVEAWAY", InstantClassifier.classify(post("GIVEAWAY! Follow, like, dan tag 2 teman. Hadiah voucher 100rb")).category)
        assertFalse(PostJudge.isGiveaway("Makan di Raffles City lalu nonton konser"))
    }

    @Test
    fun chatterThatMentionsPromoIsSocialNotPromo() {
        val chatter = post("Besok Senin kopi apa yang promo?")
        val offer = post("Beli 1 gratis 1 semua kopi susu, khusus hari ini di gerai Bandung")
        val english = post("Christmas sale up to 50% off, starts at PHP 499 only this week in all branches")
        assertEquals("SOSIAL", InstantClassifier.classify(chatter).category)
        assertEquals("PROMO", InstantClassifier.classify(offer).category)

        fun belongs(p: id.hpdealfinder.data.scraper.RawThreadPost, searched: Boolean = false) = InstantClassifier.belongsInFeed(p, InstantClassifier.classify(p), searched)
        assertTrue(belongs(offer))
        assertFalse(belongs(english))
        assertFalse(belongs(chatter))
        assertFalse("orang yang bertanya bukan jawaban pencarian", belongs(chatter, searched = true))
        val tip = post("Tiap hari Jumat dapat promo kopi di Point, tinggal scan aja di kasir")
        assertFalse(belongs(tip))
        assertTrue("yang dicari pengguna tetap tampil", belongs(tip, searched = true))
        // Akun pantauan dan milik sendiri selalu masuk; berita hanya bila memang soal promo, acara, atau AI.
        listOf("CURATED", "PERSONAL_FEED").forEach { assertTrue(it, belongs(post("Halo semua, apa kabar hari ini?", channel = it))) }
        assertTrue(belongs(post("Promo Alfamart 16-31 Desember 2026: Potongan Harga hingga Cashback", channel = NewsFeed.CHANNEL)))
        assertFalse(belongs(post("Pelayanan adminduk 100 persen gratis untuk warga kabupaten", channel = NewsFeed.CHANNEL)))
    }
}
