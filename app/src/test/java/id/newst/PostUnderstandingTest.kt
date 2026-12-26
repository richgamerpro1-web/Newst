package id.newst

import id.newst.data.ClaimSteps
import id.newst.data.InstantClassifier
import id.newst.data.Places
import id.newst.data.PlainText
import id.newst.data.PostJudge
import id.newst.data.ai.FreeAiRouter
import id.newst.data.scraper.NewsFeed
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
            "Jangan lupa klaim voucher belanja, kode : SERBUHEMAT23",
            "Yang kayak gini lagi promo di toko sebelah, buruan sebelum besok",
            "Kami lagi ada promo beli 2 gratis 1, bisa buat hampers juga. Info lebih lanjut bisa DM atau WA ya",
            "Harga jual 100rb jadi 50rb sampai 31 Desember di semua gerai",
            "Bayar pakai ShopeePay di gerai kami, cashback 100% sampai 31 Desember",
            "Kasir: diskon 50% khusus hari ini di semua gerai, buruan kak",
            "Voucher Tahun Baru jam 09.00 WIB, diskon 50% s/d 20rb. Klaim di s.shopee.co.id/abc123"
        )
        offers.forEach { assertTrue(it, PostJudge.isRealOffer(it, isOfficial = false)) }

        val chatter = listOf(
            "Besok Senin kopi apa yang promo?",
            "Kak bagi voucher dong",
            "Selamat untuk pemenang giveaway kemarin, makasih semuanya",
            "Dijual voucher makan 100rb nego, minat dm",
            "Rumah subsidi promo dp 0 rupiah free akad, cluster baru",
            "Lowongan kerja barista, promo jabatan cepat",
            "Katanya promo, ternyata zonk. Kapok aku",
            "Nyetok skincare pas promo itu hemat. Please infoin aku toko yang lagi banyak promo di Malang",
            "Butuh yg bisa diskonin hotel buat hari ini, dm ya",
            "Voucher 600k ku jual 250k nih kak",
            "Diskon hotel 40% khusus hari ini, minat dm",
            "Still open ya guys, diskon hotel up to 40% seluruh kota. Sistemnya check in dulu baru tf",
            "Kloter ke 2 yuk. Ready voucher mainan 95k dapat 700 koin",
            "Voucher hotel 4 hari 3 malam, aku beli 1,5jt, jual 1jt aja, dipakai sebelum 10 Januari",
            "Iy bner kak, sampai hari ini ga bisa dipakai padahal ada cashback 10k",
            "Gak semua gate dibuka ya, sudah bagi bagi pintu masuk sesuai kategorinya",
            "https://shp.ee/abc123 klik langsung ya, bisa dapat voucher sampai 40.000",
            "Singa agung kok malah dibikin kayak katalog warna toko cat yang lagi promo cuci gudang akhir tahun",
            "Jawabnya sambil senyum seolah sedang promo serial terbarunya di toko",
            "BAGI-BAGI KADO DI MALL‼️😆",
            "BAGI BAGI BUAT YANG ULTAH BULAN INI, absen!!!",
            "Klaim Voucher 100% milikmu di sini, khusus hari ini!",
            "kakk udah pake shopee vip blm? nih adaa gratiss 3bln. langsung klaim voucher 50rb",
            "Yuk kak yang belum klaim voucher 50rb gercep, bebas buat belanja apa aja",
            "Hari ini aku mau bagi-bagi voucher diskon 40% untuk SEMUA produk di etalaseku",
            "Aku: Bu, sabunnya yang ini lagi promo jadi 17.900\nCust: Emang yang ini berapa?\nAku: 14.900 bu",
            "Kali ini serius! Yuk UMKM silahkan promo jualan sebebas-bebasnya di sini, toko online dimulai hari ini"
        )
        chatter.forEach { assertFalse(it, PostJudge.isRealOffer(it, isOfficial = false)) }
        // Akun bercentang pun tidak menolong bila apa, di mana, dan kapannya cuma ada di foto.
        assertFalse(PostJudge.isRealOffer("BAGI-BAGI KADO DI MALL‼️😆", isOfficial = true))
        listOf("Bagi-bagi tumbler gratis hari ini di semua gerai!", "PROMO WEEKEND, BELI IPHONE GRATIS CASING IPHONE 🥳", "Nikmatin kopinya pakai promo hari ini ya 😉").forEach {
            assertTrue(it, PostJudge.isRealOffer(it, isOfficial = true))
        }
    }

    @Test
    fun offersMeantForSomeoneElseAreNotPromos() {
        val notForVisitors = listOf(
            "Open tenant bazaar Ramadan 26-28 Februari 2027 di Blok M, target 10.000 pengunjung, diskon hingga 90%. Kamu punya brand yang mau berkolaborasi?",
            "Calling for tenants! Bazaar kantor di Kuningan 12-14 Januari 2027, produk campur dan FnB, segera daftarkan ya",
            "Butuh SPG event crew untuk bazaar akhir tahun 26 Desember, fee Rp200.000 per hari",
            "Bansos beras 10 kg gratis untuk warga kurang mampu, ambil di balai desa mulai 23 Desember",
            "Kalau flash sale, harganya aku naikkan dulu 50% baru dikasih diskon",
            "Ada promo B1G1 tanpa aplikasi ga ya?"
        )
        notForVisitors.forEach { assertFalse(it, PostJudge.isRealOffer(it, isOfficial = false)) }
        // Yang mirip, tetapi memang untuk pengunjung.
        listOf(
            "Preloved Market 26-28 Desember di Blok M, masuk gratis mulai jam 10.00",
            "Bakso mercon cuma 10 rebuan, hari ini aja di Tebet",
            "Ada promo lain juga: beli 1 gratis 1 semua roti sampai 31 Desember",
            "Festival kuliner 26-28 Desember di Tebet dengan 48 tenant makanan, masuk gratis"
        ).forEach { assertTrue(it, PostJudge.isRealOffer(it, isOfficial = false)) }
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
        assertEquals("Klaim voucher belanja di sini", PostJudge.headline("Klaim voucher belanja di sini https://shp.ee/abc123"))
        val long = PostJudge.headline("Diskon besar untuk semua pelanggan setia yang belanja minimal seratus ribu rupiah di gerai mana pun")
        assertTrue(long, long.length <= 75 && long.endsWith("...") && "Diskon besar untuk semua pelanggan setia yang belanja minimal seratus ribu rupiah".startsWith(long.removeSuffix("...")))
        assertTrue(long.removeSuffix("...").split(' ').last() in listOf("minimal", "seratus", "ribu"))
    }

    @Test
    fun linksAreNotSentencesButNamesWithASlashAre() {
        fun plain(text: String) = PlainText.withoutLinks(text).replace(Regex(" +"), " ").trim()
        assertEquals("Klaim di sini ya", plain("Klaim di sini https://s.shopee.co.id/AbC12 ya"))
        assertEquals("cek sekarang", plain("cek s.shopee.co.id/AbC12 sekarang"))
        listOf("Diskon di Trip.com/Tiket.com/Traveloka", "Donat J.CO/Dunkin beli 1 gratis 1", "Diskon 20% min.belanja/struk 100rb", "Rp10.000/pcs", "akun@toko.id/promo")
            .forEach { assertEquals(it, PlainText.withoutLinks(it)) }
    }

    @Test
    fun theBenefitLineNeverInventsAnything() {
        assertEquals("Potongan Harga hingga Cashback", PostJudge.headlineBenefit("Promo Alfamart 16-31 Desember: Potongan Harga hingga Cashback"))
        assertEquals("daftarnya tidak terpotong", "Diskon Buku, Tas hingga Alat Tulis", PostJudge.headlineBenefit("Toko Uji Buka Cabang Baru: Diskon Buku, Tas hingga Alat Tulis"))
        assertEquals("Diskon 40 Persen", PostJudge.headlineBenefit("Promo Minimarket 23 Desember 2026 Diskon 40 Persen"))
        assertNull("sudah terbaca di judulnya", PostJudge.headlineBenefit("Diskon 40 Persen di Minimarket Uji"))
        assertNull(PostJudge.headlineBenefit("Festival Uji Kembali Hadir di Bandung"))
        assertEquals("alamat tautan bukan kalimat", "klik langsung, dapat voucher sampai 40.000", PostJudge.offerSentence("https://shp.ee/abc123 klik langsung, dapat voucher sampai 40.000"))
        assertNull("deretan tagar bukan kalimat", PostJudge.offerSentence("Lihat ini\n#promo #gratis #bandung"))
        assertEquals("Gratis 1 lusin donat J.CO tiap beli 2 lusin", PostJudge.offerSentence("Halo semua! Gratis 1 lusin donat J.CO tiap beli 2 lusin. Buruan"))
        assertEquals("Es krim ukuran besar diskon sampai 31 Des", PostJudge.offerSentence("PROMO NATAL GA ADA MIN? Ada dong!\nEs krim ukuran besar diskon sampai 31 Des"))
        val list = "PROMO HARI INI\n- SEPATU DISC 70% (17-19 Des)\n- KOPI DISC 50% (17-31 Des)"
        assertEquals("yang masih berlaku dulu", "KOPI DISC 50% (17-31 Des)", PostJudge.offerSentence(list) { "17-19" in it })
        assertEquals("tidak diganti baris yang tidak jelas", "Voucher 50% hadir 18 Desember", PostJudge.offerSentence("Voucher 50% hadir 18 Desember. Jajan hemat awal bulan") { "18" in it })
        assertEquals("semuanya lewat: tetap ada isinya", "SEPATU DISC 70% (17-19 Des)", PostJudge.offerSentence(list) { true })
        assertEquals("Mau diskon 50%", PostJudge.offerSentence("Mau diskon 50%? Belanja di toko kami, ada promo"))
        // Kalimat panjang: yang terpotong ceritanya, bukan promonya.
        val story = "Nemuin bakso yang baru buka di Surabaya, uratnya melimpah, dan ada promo beli 1 gratis 1 sampai 31 Desember"
        assertEquals("…dan ada promo beli 1 gratis 1 sampai 31 Desember", PostJudge.shortBenefit(story, 60))
        assertEquals(story, PostJudge.shortBenefit(story, 200))
        assertEquals("Diskon 50% untuk semua…", PostJudge.shortBenefit("Diskon 50% untuk semua sepatu, tas, dan jaket", 24))

        fun benefitOf(p: id.newst.data.scraper.RawThreadPost) = FreeAiRouter(clock = { TUESDAY_NOON }).extractOfflineInstant(p, InstantClassifier.classify(p)).freeItem
        val fair = post("Bazaar akhir tahun 26-28 Desember di Kota Kasablanka, mulai jam 10.00, yuk datang")
        val old = post("PROMO MINGGU INI\n- SEPATU DISC 70% (17-19 Des)\n- KOPI DISC 50% (17-31 Des)").copy(takenAtMillis = TUESDAY_NOON - 5L * 86_400_000)
        assertEquals("KOPI DISC 50% (17-31 Des)", benefitOf(old))
        assertEquals("acara mall belum tentu gratis", "Cek jadwal dan tempatnya di sumber", benefitOf(fair))
        assertEquals("AI Muncul 12:00:00 WIB · ChatGPT", benefitOf(post("OpenAI merilis fitur baru di ChatGPT, kini tersedia untuk semua pengguna").copy(text = "ChatGPT kini tersedia dengan fitur baru untuk semua pengguna")))
        assertEquals("AI Muncul 12:00:00 WIB", benefitOf(post("Cara memakai AI untuk merangkum rapat: 3 langkah dan contoh promptnya")))
    }

    @Test
    fun excerptKeepsNumbersWhole() {
        assertEquals("Es kopi cuma…", PlainText.excerpt("Es kopi cuma 10K sampai besok", 14))
        assertEquals("pendek", PlainText.excerpt("pendek", 14))
        assertEquals("tanpaspasi…", PlainText.excerpt("tanpaspasisamasekali", 10))
        // "…setiap Selasa dan…" menyesatkan.
        assertEquals("Kopi mulai Rp12.000 untuk member…", PlainText.excerptAtClause("Kopi mulai Rp12.000 untuk member, setiap Selasa dan Kamis", 50))
        assertEquals("Kopi, teh, dan roti mulai…", PlainText.excerptAtClause("Kopi, teh, dan roti mulai Rp12.000 untuk member", 30))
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
        // Yang ditulis penulisnya sebagai daftar dipakai apa adanya, ditambah kode promonya.
        assertEquals(
            listOf("Beli dua minuman ukuran besar", "Tunjukkan postingan ini ke kasir", "Pakai kode NGOPI26"),
            ClaimSteps.from("Promo ngopi!\nCaranya:\n1. beli dua minuman ukuran besar\n2. tunjukkan postingan ini ke kasir\n\nKode promo: NGOPI26")
        )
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
        assertEquals("yang dikecualikan bukan tempatnya", Places.NATIONWIDE, Places.mallAndCity("Berlaku di semua gerai kecuali Ancol dan bandara").second)
        assertEquals("sepulau bukan satu kota", Places.NATIONWIDE, Places.mallAndCity("Berlaku di Jawa, Bali & Lombok").second)
        assertEquals("daerah harga bukan tempatnya", Places.NATIONWIDE, Places.mallAndCity("Harga Pulau Jawa & Batam, wilayah lain bisa berbeda").second)
        assertEquals("asalnya bukan tempatnya", "Jakarta Selatan", Places.cityIn("Toko kue dari Bandung buka cabang di Tebet"))
        assertEquals("Jakarta Selatan", Places.cityIn("Christmas Market di Urban Forest Cipete"))
        assertEquals("Lamongan", Places.cityIn("Buka cabang baru di Lamongan"))
        listOf("Soto lamongan diskon 20%", "Paduan suara Malam Kudus", "Dodol garut beli 2 gratis 1").forEach { assertNull(it, Places.cityIn(it)) }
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

        fun belongs(p: id.newst.data.scraper.RawThreadPost, searched: Boolean = false) = InstantClassifier.belongsInFeed(p, InstantClassifier.classify(p), searched)
        assertTrue(belongs(offer))
        assertFalse(belongs(english))
        assertFalse(belongs(chatter))
        assertFalse("orang yang bertanya bukan jawaban pencarian", belongs(chatter, searched = true))
        val tip = post("Tiap hari Jumat dapat promo kopi di Point, tinggal scan aja di kasir")
        assertFalse(belongs(tip))
        assertTrue("yang dicari pengguna tetap tampil", belongs(tip, searched = true))
        // Akun pantauan dan milik sendiri selalu masuk; berita hanya bila memang soal promo, acara, atau AI.
        listOf("CURATED", "PERSONAL_FEED").forEach { assertTrue(it, belongs(post("Halo semua, apa kabar hari ini?", channel = it))) }
        assertEquals("SOSIAL", InstantClassifier.classify(post("Claude gratis! Aku bagi-bagi skill gratis buat bikin video, dapat 5 paket gratis hari ini. Mau ikut?")).category)
        assertTrue(belongs(post("Promo Alfamart 16-31 Desember 2026: Potongan Harga hingga Cashback", channel = NewsFeed.CHANNEL)))
        assertFalse(belongs(post("Pelayanan adminduk 100 persen gratis untuk warga kabupaten", channel = NewsFeed.CHANNEL)))
    }
}
