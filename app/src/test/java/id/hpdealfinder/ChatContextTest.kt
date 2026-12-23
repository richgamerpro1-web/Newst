package id.hpdealfinder

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.ai.AiAnswerCache
import id.hpdealfinder.data.ai.AiChatbotRepository
import id.hpdealfinder.data.ai.AiHeadlines
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.ApkChatMessage
import id.hpdealfinder.data.ai.ChatContext
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiHttp
import id.hpdealfinder.data.ai.FreeGateway
import id.hpdealfinder.data.ai.GatewayState
import id.hpdealfinder.data.ai.InMemoryFreeAiGuardStore
import id.hpdealfinder.data.ai.OfflineDigest
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.scraper.PromoCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cara chatbot memahami pertanyaan, memilih bahan, dan memeriksa jawaban AI sebelum ditampilkan. */
class ChatContextTest {

    private val now = TUESDAY_NOON

    private val coffeeJakarta = card("kopijkt", "Promo kopi 10rb di Kota Kasablanka", benefit = "Kopi 10rb", mall = "Kota Kasablanka", city = "Jakarta Selatan", ends = "2026-12-24")
    private val coffeeAnywhere = card("kopi", "Kopi Kenangan beli 1 gratis 1", benefit = "Beli 1 gratis 1", ends = "2026-12-31", ageHours = 2, steps = listOf("Bayar pakai QRIS BCA"))
    private val coffeeEnded = card("kopilama", "Promo kopi 5rb di Solo", city = "Solo", ends = "2026-12-20", ageHours = 60)
    private val shoes = card("sepatu", "Promo sepatu Nike diskon 30%", benefit = "Diskon 30%", ageHours = 3)
    private val aiNews = card("ai", "OpenAI merilis fitur baru di ChatGPT", kategori = KategoriPromo.AI, ageHours = 4, likes = 900)
    private val feed = listOf(coffeeJakarta, coffeeAnywhere, coffeeEnded, shoes, aiNews)

    private fun user(text: String) = ApkChatMessage("u${text.hashCode()}", true, text)
    private fun bot(text: String, model: String = "AI") = ApkChatMessage("a${text.hashCode()}", false, text, modelUsed = model)

    private fun select(prompt: String, history: List<ApkChatMessage> = emptyList(), items: List<PromoItem> = feed, shareOutside: Boolean = true) =
        ChatContext.select(prompt, history, items, emptyList(), now, maxItems = 12, shareOutside = shareOutside)

    private fun finish(answer: String, material: ChatContext.Material) = ChatContext.finish(answer, material, now)

    // ------------------------------------------------------------------ memahami pertanyaan

    @Test
    fun followUpKeepsWhatWasNotReplaced() {
        val history = listOf(user("ada promo kopi gak?"), bot("Ada."))
        assertEquals("promo kopi jakarta", select("yang di Jakarta ada?", history).topic)
        assertEquals("promo sepatu", select("kalau sepatu?", history).topic)
        assertEquals("promo sepatu jakarta", select("kalau sepatu?", history + user("yang di Jakarta ada?")).topic)
        // Pertanyaan utuh memulai topik baru.
        assertEquals("diskon tas", select("diskon tas", history).topic)
        assertEquals(ChatContext.Kind.OVERVIEW, select("Ringkas yang terbaru hari ini", history).kind)
    }

    @Test
    fun aListOfKindsIsAMix() {
        val free = card("gratis", "Es krim gratis", kategori = KategoriPromo.FREEBIES, section = "GRATISAN", ageHours = 90)
        val chatter = card("curhat", "Libur tahun ini di rumah saja", kategori = KategoriPromo.SOSIAL, section = "SOSIAL", likes = 9_000)
        val all = feed + events + free + chatter
        val month = select(OfflineDigest.LAST30_PROMPT, items = all)
        assertEquals("bukan satu postingan yang sekaligus promo, gratisan, event, dan AI", ChatContext.Kind.OVERVIEW, month.kind)
        assertEquals(setOf("PROMO", "GRATISAN", "MALL", "AI"), month.items.map { it.cachedSection }.toSet())
        val many = (1..6).map { card("p$it", "Promo toko$it", ageHours = 1) } + (1..6).map { card("a$it", "Kabar AI nomor $it", kategori = KategoriPromo.AI, ageHours = it.toLong(), likes = it) }
        val mix = select(OfflineDigest.LAST30_PROMPT, items = all + many).items
        assertEquals("cukup delapan, supaya berita AI kebagian", 8, mix.size)
        assertEquals("yang ramai dibahas dulu, bukan obrolan semenit lalu", listOf("ai", "a6"), mix.filter { it.cachedSection == "AI" }.map { it.id })
        val train = listOf(card("rp1", "Promo Transjakarta tarif Rp1", ageHours = 1), card("rp1lagi", "Naik MRT dan Transjakarta cuma Rp1", ageHours = 2), card("lain", "Promo sepatu Nike", ageHours = 3))
        assertEquals("satu kabar cukup sekali", listOf("rp1", "lain"), select("ringkas promo dan berita AI", items = train).items.map { it.id })
        assertEquals(setOf("MALL", "AI"), select("ringkas event dan berita AI", items = all).items.map { it.cachedSection }.toSet())
        val headline = card("judul", "OpenAI merilis fitur baru", kategori = KategoriPromo.AI, channel = NewsFeed.CHANNEL)
        assertNull("campuran, bukan daftar judul berita", ChatContext.selectNews(OfflineDigest.LAST30_PROMPT, emptyList(), all + headline, emptyList(), now, maxItems = 5))
        assertNotNull(ChatContext.selectNews("berita AI hari ini", emptyList(), all + headline, emptyList(), now, maxItems = 5))

        val inJakarta = select("promo dan event di jakarta", items = all)
        assertEquals("jakarta", inJakarta.topic)
        assertTrue(inJakarta.items.map { it.id }.containsAll(listOf("kopijkt", "lampu", "bazar")))
        assertTrue(inJakarta.missing.isEmpty())
        assertEquals("promo kopi atau sepatu", select("promo kopi dan sepatu", items = all).topic)
    }

    @Test
    fun nearMissesKeepTheSubject() {
        val anywhere = (1..3).map { card("k$it", "Promo kopi susu $it", ageHours = 30L + it) }
        val otherInTown = card("mal", "Promo akhir tahun di Bandung", text = "27 tenant: salon, sepatu, dan kopi", city = "Bandung", ageHours = 1)
        val material = select("promo kopi bandung", items = anywhere + otherInTown)
        assertTrue(material.isPartial)
        assertEquals("promo kopi tanpa nama kota, bukan promo mal yang menyebut kopi", setOf("k1", "k2", "k3"), material.items.map { it.id }.toSet())
        assertTrue(material.missing.values.all { it == listOf("bandung") })
        // Cuma ada satu promo kopi: yang di Bandung ikut sebagai pelengkap.
        assertEquals(listOf("k1", "mal"), select("promo kopi bandung", items = listOf(otherInTown, anywhere.first())).items.map { it.id })
    }

    // Hari ini Selasa 22 Desember 2026.
    private val xmasLights = card("lampu", "Festival cahaya Bundaran HI", text = "Festival cahaya 22-27 Desember 2026", ends = "2026-12-27", city = "Jakarta Pusat", kategori = KategoriPromo.EVENT, section = "MALL", ageHours = 5)
    private val garden = card("taman", "Festival taman Lapangan Banteng", text = "Berlangsung 22-23 Desember 2026", ends = "2026-12-23", city = "Jakarta Pusat", kategori = KategoriPromo.EVENT, section = "MALL", ageHours = 1)
    private val concert = card("konser", "Konser musik di Senayan", text = "Sabtu, 26 Desember 2026 pukul 19.00", ends = "2026-12-26", city = "Jakarta Pusat", kategori = KategoriPromo.EVENT, section = "MALL", ageHours = 20)
    private val fair = card("bazar", "Bazar buku Jakarta", text = "Bazar buku, tempatnya diumumkan nanti", city = "Jakarta", kategori = KategoriPromo.EVENT, section = "MALL", ageHours = 30)
    private val events = listOf(xmasLights, garden, concert, fair)

    @Test
    fun askedDayDecidesWhatFits() {
        val weekend = select("event akhir pekan ini di jakarta apa aja?", items = events)
        assertEquals("yang cuma Sabtu itu dulu, yang tanggalnya tidak tertulis terakhir, yang selesai besok tidak ikut", listOf("konser", "lampu", "bazar"), weekend.items.map { it.id })
        val prompt = ChatContext.systemPrompt(weekend, events.size, now)
        assertTrue(prompt, "akhir pekan ini, yaitu Sabtu 26 Des 2026 sampai Minggu 27 Des 2026" in prompt)
        assertTrue(prompt, "bisa akhir pekan ini" in prompt && "belum pasti bisa akhir pekan ini" in prompt)

        val history = listOf(user("event akhir pekan ini di jakarta apa aja?"), bot("Ada."))
        assertEquals("harinya diganti, topiknya tetap", listOf("taman", "lampu", "bazar"), select("kalau besok?", history, events).items.map { it.id })
        assertEquals("topiknya diganti, harinya tetap", "akhir pekan ini", select("yang konser?", history, events).window?.words)
        assertFalse(ChatContext.isSelfContained("kalau besok?", history))
        assertTrue("untuk akhir pekan ini (Sabtu 26 Des 2026 sampai Minggu 27 Des 2026)" in OfflineDigest.answer("event akhir pekan ini di jakarta", events, emptyList(), now))
        val tomorrow = OfflineDigest.answer("besok ada apa aja?", events, emptyList(), now)
        assertTrue(tomorrow, tomorrow.startsWith("🔎 3 postingan di HP yang cocok untuk besok (Rabu 23 Des 2026):"))
        assertFalse("konsernya baru Sabtu", "Senayan" in tomorrow)
        // Boleh menyebut tanggal yang ditanyakan walau postingannya hanya menulis rentang.
        val answer = "• Festival cahaya, bisa Sabtu 26 Desember\n${linkOf("lampu")}"
        assertEquals(answer, finish(answer, weekend))
    }

    @Test
    fun nothingOnThatDayIsSaidPlainly() {
        val material = select("event minggu depan di jakarta", items = listOf(xmasLights, garden))
        assertTrue(material.isOffTime && material.items.size == 2)
        assertTrue("Yang seperti itu tidak ada di hari itu" in ChatContext.systemPrompt(material, 2, now))
        val opening = "Belum ada \"event jakarta\" yang tanggalnya pas untuk minggu depan (Senin 28 Des 2026 sampai Minggu 3 Jan 2027). Ini yang ada:"
        assertTrue(finish("Ada, ini event minggu depan:\n\n• Festival cahaya\n${linkOf("lampu")}", material).startsWith(opening))
        assertTrue(opening in OfflineDigest.answer("event minggu depan di jakarta", listOf(xmasLights, garden), emptyList(), now))
        val twice = "Tidak ada event minggu depan di Jakarta.\n\nCoba kata kunci lain di kolom pencarian.\n\n• Festival cahaya\n${linkOf("lampu")}"
        assertEquals("cukup sekali bilang tidak ada", "$opening\n\n• Festival cahaya\n${linkOf("lampu")}", finish(twice, material))
        assertEquals("cari dulu di internet", "event jakarta", ChatContext.missingTopic("event minggu depan di jakarta", emptyList(), listOf(xmasLights, garden), now))
    }

    @Test
    fun theRealThingOnAnotherDayBeatsSomethingElseThatDay() {
        val material = select("konser besok di jakarta", items = events)
        assertTrue("konsernya Sabtu; besok cuma ada festival", material.isOffTime)
        assertEquals("konser", material.items.first().id)
        assertTrue(material.items.map { it.id }.containsAll(listOf("lampu", "taman")))
        val answer = finish("Besok ada:\n\n• Konser musik di Senayan, Sabtu 26 Desember 2026\n${linkOf("konser")}", material)
        assertTrue(answer, answer.startsWith("Belum ada \"konser jakarta\" yang tanggalnya pas untuk besok (Rabu 23 Des 2026). Ini yang ada:"))
        assertFalse("ada konser di hari itu", select("konser hari sabtu di jakarta", items = events).isOffTime)
    }

    @Test
    fun thePhoneMarksWhatIsMissing() {
        val freeEntry = card("masukgratis", "Festival film, masuk gratis", text = "Sabtu 26 Desember 2026", ends = "2026-12-26", city = "Jakarta Pusat", kategori = KategoriPromo.EVENT, section = "MALL", ageHours = 50)
        val material = select("event gratis akhir pekan ini di jakarta", items = events + freeEntry)
        assertEquals("masukgratis", material.items.first().id)
        assertEquals(mapOf("konser" to listOf("gratis"), "lampu" to listOf("gratis"), "bazar" to listOf("gratis")), material.missing)
        val prompt = ChatContext.systemPrompt(material, 5, now)
        assertEquals(3, prompt.lines().count { it.trim() == "Tidak disebut: \"gratis\"" })
        assertFalse("Tidak disebut" in ChatContext.systemPrompt(select("event jakarta", items = events), 5, now))

        // Lima yang persis sudah cukup, jadi yang cuma mirip tidak ikut dikirim.
        val coffees = (1..5).map { card("k$it", "Promo kopi susu $it", ageHours = 30L + it) }
        assertEquals(coffees.map { it.id }.toSet(), select("promo kopi", items = coffees + card("cerita", "Kopi pagi di rumah", ageHours = 1, section = "SOSIAL", kategori = KategoriPromo.SOSIAL)).items.map { it.id }.toSet())
    }

    @Test
    fun endingOnTheAskedDayOnly() {
        val today = card("hariini", "Diskon roti", ends = "2026-12-22")
        val all = listOf(today, garden, coffeeJakarta, xmasLights)
        assertEquals(listOf("taman"), select("yang berakhir besok apa aja?", items = all).items.map { it.id })
        assertEquals(listOf("hariini", "taman", "kopijkt"), select("yang segera berakhir apa aja?", items = all).items.map { it.id })
        assertEquals(listOf("taman"), select("event yang habis tanggal 23", items = all).items.map { it.id })
        assertEquals("lebih dari tiga hari pun, bila itu yang ditanya", listOf("hariini", "taman", "kopijkt", "lampu"), select("yang berakhir minggu ini", items = all).items.map { it.id })
    }

    @Test
    fun todayMeansPostedTodayForNews() {
        val loud = card("ramai", "Claude ramai dibahas kemarin", kategori = KategoriPromo.AI, ageHours = 20, likes = 9_000)
        val fresh = card("segar", "Claude dapat fitur baru pagi ini", kategori = KategoriPromo.AI, ageHours = 3, likes = 5)
        assertEquals(listOf("segar", "ramai"), select("kabar claude hari ini", items = listOf(loud, fresh)).items.map { it.id })
        assertEquals("tanpa menyebut hari: yang paling ramai dua hari ini", listOf("ramai", "segar"), select("claude", items = listOf(loud, fresh)).items.map { it.id })
        val summary = ChatContext.systemPrompt(select("Ringkas yang terbaru hari ini"), feed.size, now)
        assertFalse("tidak perlu diingatkan soal hari ini di tiap promo", "bisa hari ini" in summary)
    }

    @Test
    fun aiChatterIsNotAPromo() {
        val aiFree = card("aigratis", "Claude versi gratis cukup kok", kategori = KategoriPromo.AI, ageHours = 0)
        assertEquals("sepatu", select("promo besok", items = listOf(aiFree, shoes)).items.first().id)
        assertEquals("aigratis", select("claude gratis", items = listOf(aiFree, shoes)).items.first().id)
    }

    @Test
    fun numberPointsAtThePreviousAnswer() {
        val answer = "Ada dua:\n\n• Kopi di Kokas\n${linkOf("kopijkt")}\n\n• Kopi Kenangan\n${linkOf("kopi")}"
        val history = listOf(user("promo kopi"), bot(answer))
        listOf("nomor 2 syaratnya apa?", "yang kedua syaratnya apa?", "syarat no 2 dong").forEach { prompt ->
            val material = select(prompt, history)
            assertEquals(prompt, ChatContext.Kind.DETAIL, material.kind)
            assertEquals(prompt, listOf("kopi"), material.items.map { it.id })
        }
        assertNull("tidak perlu mencari lagi", ChatContext.missingTopic("nomor 2 syaratnya apa?", history, feed, now))
        assertTrue("QRIS BCA" in OfflineDigest.answer("nomor 2 syaratnya apa?", feed, emptyList(), now, history))
        // Hanya satu poin: "itu sampai kapan?" sudah jelas. Mencari yang lain bukan menanyakan poin itu.
        val single = listOf(user("promo sepatu"), bot("• Sepatu Nike\n${linkOf("sepatu")}"))
        assertEquals(listOf("sepatu"), select("itu sampai kapan?", single).items.map { it.id })
        assertFalse(select("yang lain ada?", single).kind == ChatContext.Kind.DETAIL)
        assertEquals("harga, bukan nomor poin", ChatContext.Kind.SEARCH, select("kopi no 10rb", history).kind)
    }

    @Test
    fun answersThatDependOnTheConversationAreNotReused() {
        val history = listOf(user("promo kopi"), bot("• Kopi\n${linkOf("kopi")}"))
        assertTrue(ChatContext.isSelfContained("promo sepatu di Bandung", history))
        assertTrue(ChatContext.isSelfContained("Ringkas yang terbaru hari ini", history))
        listOf("yang di Jakarta ada?", "nomor 1 sampai kapan?", "itu masih berlaku?", "makasih ya").forEach { assertFalse(it, ChatContext.isSelfContained(it, history)) }
    }

    // ------------------------------------------------------------------ memilih bahan

    @Test
    fun stillValidOffersComeBeforeEndedOnes() {
        val items = select("promo kopi").items
        assertEquals(listOf("kopijkt", "kopi", "kopilama"), items.map { it.id })
        val soldOut = card("habis", "Promo kopi 1rb", stock = StockStatus.HABIS, ageHours = 0)
        assertEquals("habis", select("promo kopi", items = feed + soldOut).items.last { it.id != "kopilama" }.id)

        val prompt = ChatContext.systemPrompt(select("promo kopi"), feed.size, now)
        assertTrue("SUDAH LEWAT (berakhir Minggu 20 Des 2026)" in prompt)
        assertTrue("masih berlaku sampai Kamis 24 Des 2026 (2 hari lagi)" in prompt)
        assertTrue("Sekarang: Selasa 22 Des 2026 pukul 12:00:00 WIB" in prompt)
    }

    @Test
    fun endingSoonIsReadFromTheDates() {
        val material = select("promo apa yang segera berakhir?")
        assertEquals(ChatContext.Kind.ENDING_SOON, material.kind)
        assertEquals(listOf("kopijkt"), material.items.map { it.id })
    }

    @Test
    fun missingThingsAreSearchedOnlineFirst() {
        assertEquals("promo tas bandung", ChatContext.missingTopic("ada promo tas di bandung?", emptyList(), feed, now))
        assertNull("ringkasan memakai data di HP", ChatContext.missingTopic("Ringkas yang terbaru", emptyList(), feed, now))
        val coffees = (1..5).map { card("k$it", "Promo kopi susu $it", ageHours = it.toLong()) }
        assertNull(ChatContext.missingTopic("promo kopi", emptyList(), coffees, now))
        assertEquals("datanya sudah lama: cari lagi walaupun di HP ada", "promo kopi", ChatContext.missingTopic("promo kopi", emptyList(), coffees, now, isStale = true))
        assertTrue(ChatContext.needsWholeFeed("Ringkas yang terbaru hari ini", emptyList(), feed, now))
        assertFalse("tentang satu postingan yang sudah ada", ChatContext.needsWholeFeed("nomor 1 sampai kapan?", listOf(user("promo kopi"), bot("• Kopi\n${linkOf("kopi")}")), feed, now))
        val plenty = (1..4).map { card("k$it", "Promo kopi ${it}0rb", ageHours = it.toLong()) }
        assertNull("sudah cukup banyak yang baru", ChatContext.missingTopic("promo kopi", emptyList(), plenty, now))
    }

    // ------------------------------------------------------------------ yang boleh keluar dari HP

    private val private = card("rahasia", "Promo kopi khusus teman dekat", author = "@temanku", channel = "PERSONAL_FEED")
    private val news = card("berita", "Diskon kopi di 200 gerai", author = "Media Contoh", channel = NewsFeed.CHANNEL)

    @Test
    fun privatePostsAndNewsNeverReachTheCloud() {
        listOf("PERSONAL_FEED", "FOLLOWING", "MY_PROFILE", NewsFeed.CHANNEL).forEach { assertFalse(it, ChatContext.isShareable(card("x", "X", channel = it))) }
        val all = feed + private + news
        listOf("promo kopi", "Ringkas yang terbaru hari ini", "yang segera berakhir?", "@temanku").forEach { prompt ->
            val material = select(prompt, items = all)
            assertTrue(prompt, material.items.none { it.id in setOf("rahasia", "berita") })
            assertFalse(prompt, "teman dekat" in ChatContext.systemPrompt(material, all.size, now))
        }
        assertEquals(2, select("promo kopi", items = all).withheld)
        // Jawaban offline tidak keluar dari HP, jadi boleh memakai semuanya.
        assertTrue(select("promo kopi", items = all, shareOutside = false).items.map { it.id }.containsAll(listOf("rahasia", "berita")))
    }

    private val server = RecordingServer { path, _ ->
        200 to if (path.endsWith("/models")) {
            """{"data":[{"id":"maker/satu:free","isFree":true,"pricing":{"prompt":"0","completion":"0"},"supported_parameters":["temperature"]}]}"""
        } else {
            """{"choices":[{"message":{"content":"• Kopi Kenangan beli 1 gratis 1\n${linkOf("kopi")}"}}]}"""
        }
    }
    private val store = InMemoryFreeAiGuardStore(FreeAiGuardState(gateway = GatewayState(accepted = true)))

    private suspend fun chat(): AiChatbotRepository {
        val client = FreeAiHttp.keylessClient(testResponder = server)
        return AiChatbotRepository(store, { now }, client, FreeGateway(store, { now }, client).apply { refreshCatalogIfDue() })
    }

    private val article = card(
        "artikel", "Promo Kedai Uji Beli 1 Gratis 1", text = "Periode: berlaku 22-24 Desember 2026.\nLokasi: semua gerai kecuali bandara", benefit = "Semua kopi susu ukuran besar",
        ends = "2026-12-24", author = PromoCatalog.HOST, channel = PromoCatalog.CHANNEL, steps = listOf("Minimal belanja Rp50.000", "Khusus member")
    )

    @Test
    fun onlyTheFactsOfACatalogArticleReachTheCloud() = runBlocking {
        val all = feed + article
        val prompt = ChatContext.systemPrompt(select("promo kopi", items = all), all.size, now)
        listOf("Promo Kedai Uji Beli 1 Gratis 1", "Keuntungan: Semua kopi susu ukuran besar", "masih berlaku sampai Kamis 24 Des 2026", linkOf("artikel", PromoCatalog.HOST))
            .forEach { assertTrue(it, it in prompt) }

        // Pertanyaan tentang artikelnya dijawab lengkap dari HP, tanpa request sama sekali.
        val history = listOf(user("promo kopi"), bot("• Promo Kedai Uji\n${linkOf("artikel", PromoCatalog.HOST)}\n\n• Kopi Kenangan\n${linkOf("kopi")}"))
        val (answer, label) = chat().streamApkSummaryReply("nomor 1 syaratnya apa?", history, all, emptyList(), AiProviderId.AI_10) { _, _ -> }
        assertEquals(OfflineDigest.PHONE_BADGE, label)
        listOf("Minimal belanja Rp50.000", "Khusus member", "semua gerai kecuali bandara").forEach { assertTrue(it, it in answer) }
        assertTrue(server.sent.none { it.path.endsWith("/completions") })

        chat().streamApkSummaryReply("nomor 2 syaratnya apa?", history, all, emptyList(), AiProviderId.AI_10) { _, _ -> }
        chat().streamApkSummaryReply(OfflineDigest.LAST30_PROMPT, emptyList(), listOf(article.copy(freeItem = "")), emptyList(), AiProviderId.AI_10) { _, _ -> }
        val bodies = server.sent.filter { it.path.endsWith("/completions") }.map { it.body } + prompt
        assertEquals(3, bodies.size)
        bodies.forEach { body -> listOf("Rp50.000", "Khusus member", "kecuali bandara").forEach { assertFalse(it, it in body) } }
    }

    @Test
    fun newsQuestionsAreAnsweredByThePhone() = runBlocking {
        val voice = card("suara", "ChatGPT bisa dipanggil lewat suara", kategori = KategoriPromo.AI, mall = NewsFeed.LABEL, author = "Media Uji", channel = NewsFeed.CHANNEL, ageHours = 1)
        val car = card("mobil", "Gemini hadir di layar mobil", kategori = KategoriPromo.AI, author = "Media Lain", channel = NewsFeed.CHANNEL, ageHours = 30)
        val all = feed + news + voice + car
        val (answer, label) = chat().streamApkSummaryReply("berita chatgpt terbaru", emptyList(), all, emptyList(), AiProviderId.AI_10) { _, _ -> }
        assertEquals(OfflineDigest.PHONE_BADGE, label)
        assertTrue(answer, "dipanggil lewat suara · hari ini 11:00 · Media Uji" in answer)
        assertFalse("yang ditanyakan ChatGPT", "Gemini" in answer)
        assertFalse("bukan postingan orang", "merilis fitur baru" in answer)

        val everything = OfflineDigest.answerAboutWithheld("berita hari ini apa aja?", emptyList(), all, emptyList(), now).orEmpty()
        listOf("lewat suara", "layar mobil", "Diskon kopi di 200 gerai").forEach { assertTrue(it, it in everything) }
        assertTrue(server.sent.none { it.path.endsWith("/completions") })

        // Judulnya juga tidak ikut terkirim sebagai riwayat di pertanyaan berikutnya.
        chat().streamApkSummaryReply("promo sepatu", listOf(user("berita chatgpt terbaru"), bot(answer, label)), all, emptyList(), AiProviderId.AI_10) { _, _ -> }
        assertFalse("lewat suara" in server.sent.last { it.path.endsWith("/completions") }.body)

        assertNull("mencari promonya, bukan beritanya", OfflineDigest.answerAboutWithheld("ada kabar promo kopi?", emptyList(), all, emptyList(), now))
        assertNull("menyapa, bukan minta berita", OfflineDigest.answerAboutWithheld("apa kabar?", emptyList(), all, emptyList(), now))
        assertNull("tidak ada beritanya: dijawab AI seperti biasa", OfflineDigest.answerAboutWithheld("berita sepatu", emptyList(), all, emptyList(), now))
        assertEquals("beritanya belum cukup: cari dulu", "gemini", ChatContext.missingTopic("berita gemini terbaru", emptyList(), all, now))
    }

    @Test
    fun summariesEndWithAiNewsWrittenByThePhone() = runBlocking {
        val voice = card("suara", "ChatGPT bisa dipanggil lewat suara", kategori = KategoriPromo.AI, mall = NewsFeed.LABEL, author = "Media Uji", channel = NewsFeed.CHANNEL, ageHours = 1)
        val old = card("lama", "Gemini hadir di layar mobil", kategori = KategoriPromo.AI, author = "Media Lain", channel = NewsFeed.CHANNEL, ageHours = 60)
        val law = card("uu", "DPR bahas aturan AI", kategori = KategoriPromo.AI, author = "Media Ketiga", channel = NewsFeed.CHANNEL, ageHours = 0)
        val all = feed + news + law + voice + old
        suspend fun ask(prompt: String, history: List<ApkChatMessage> = emptyList()) =
            chat().streamApkSummaryReply(prompt, history, all, emptyList(), AiProviderId.AI_10) { _, _ -> }.first

        val prompt = "Ringkas yang terbaru hari ini"
        val summary = ask(prompt)
        assertTrue(summary, "📰 Berita AI terbaru (langsung dari HP):" in summary && "dipanggil lewat suara" in summary)
        assertFalse("beritanya sudah lewat dua hari", "layar mobil" in summary)
        assertTrue("yang menyebut produknya dulu", summary.indexOf("lewat suara") < summary.indexOf("aturan AI"))
        assertTrue("lewat suara" in ask(OfflineDigest.LAST30_PROMPT))
        listOf("halo", "ringkas promo dan event", "besok ada apa aja?").forEach { assertFalse(it, "lewat suara" in ask(it)) }

        // Yang disimpan jawaban AI-nya saja; beritanya ditambahkan lagi waktu dipakai ulang, jadi selalu yang terbaru.
        val cached = AiAnswerCache.lookup(store.readGuard(), prompt, now)!!.answer
        assertFalse(cached, "lewat suara" in cached)
        val later = card("baru", "Anthropic merilis Claude versi baru", kategori = KategoriPromo.AI, author = "Media Keempat", channel = NewsFeed.CHANNEL, ageHours = 0)
        assertTrue("versi baru" in OfflineDigest.withPhoneNews(cached, prompt, all + later, now))
        assertEquals("bukan ringkasan: tidak ditambah apa-apa", "Ini.", OfflineDigest.withPhoneNews("Ini.", "promo kopi", all, now))

        // Judulnya tidak pernah ikut terkirim, juga tidak sebagai riwayat jawaban sebelumnya.
        ask("promo sepatu", listOf(user(prompt), bot(summary)))
        val bodies = server.sent.filter { it.path.endsWith("/completions") }.map { it.body }
        assertEquals(6, bodies.size)
        bodies.forEach { assertFalse(it, "lewat suara" in it || "Berita AI terbaru" in it) }
    }

    private fun headline(id: String, title: String, ageHours: Long, author: String = "Media $id") =
        card(id, title, kategori = KategoriPromo.AI, mall = NewsFeed.LABEL, author = author, channel = NewsFeed.CHANNEL, ageHours = ageHours)

    @Test
    fun aiHeadlinesPutLaunchesFirst() {
        val law = headline("uu", "DPR bahas aturan AI untuk sekolah", 1)
        val howTo = headline("cara", "5 cara pakai ChatGPT untuk belajar", 2)
        val gemini = headline("gemini", "Gemini dipakai di layar mobil listrik", 3)
        val launch = headline("rilis", "Anthropic meluncurkan Claude Sonnet versi baru", 5)
        val again = headline("ulang", "Claude Sonnet resmi hadir di Indonesia", 6)
        val old = headline("lama", "OpenAI meluncurkan ChatGPT versi suara", 60)
        val news = listOf(law, howTo, gemini, launch, again, old)
        assertEquals("satu peluncuran cukup dari satu media, dan yang lewat dua hari tidak ikut", listOf("rilis", "gemini", "uu"), AiHeadlines.forSummary(news, now).map { it.id })

        val answer = OfflineDigest.answerAboutWithheld("apa berita AI terbaru?", emptyList(), news + feed, emptyList(), now).orEmpty()
        val order = news.sortedBy { answer.indexOf(it.namaEvent) }.map { it.id }
        assertEquals("peluncuran hari ini dulu, yang tiga hari lalu terakhir", listOf("rilis", "ulang", "gemini", "uu", "cara", "lama"), order)
        assertTrue(answer, answer.startsWith("📰 6 berita terbaru"))
    }

    @Test
    fun theOpeningQuestionIsAboutToday() {
        val viral = card("viral", "Promo tanggal muda yang viral", text = "Setiap tanggal 1-31 Desember", ends = "2026-12-31", likes = 9_000, ageHours = 360)
        val tuesday = card("selasa", "Nasi goreng 10rb", text = "Khusus setiap Selasa selama Desember 2026", ends = "2026-12-31", ageHours = 9)
        val fresh = card("baru", "Diskon tas 20%", benefit = "Diskon 20%", ageHours = 1)
        val prompts = card("prompt", "Prompt foto keren", text = "Prompt foto keren untuk Gemini", kategori = KategoriPromo.AI, likes = 5_000, ageHours = 2)
        val all = listOf(viral, tuesday, fresh, prompts, aiNews, headline("rilis", "Anthropic meluncurkan Claude Sonnet versi baru", 1))
        val prompt = "Ringkas yang terbaru hari ini"

        val forAi = select(prompt, items = all)
        assertEquals("yang memang untuk Selasa dulu, lalu yang terbaru", listOf("selasa", "baru", "viral"), forAi.items.filter { it.cachedSection == "PROMO" }.map { it.id })
        assertEquals("beritanya sudah ditulis HP, jadi contoh prompt tidak perlu mewakili berita AI", listOf("ai"), forAi.items.filter { it.cachedSection == "AI" }.map { it.id })
        val instructions = ChatContext.systemPrompt(forAi, all.size, now)
        assertTrue("jangan bilang berita AI tidak ada" in instructions)
        assertFalse("Claude Sonnet" in instructions)
        val point = "• Nasi goreng 10rb setiap Selasa\n${linkOf("selasa")}"
        listOf("Berita AI: belum ada berita AI di aplikasi.", "Untuk berita AI, detailnya tidak muncul jadi tidak bisa dirangkum.", "Saat ini belum ada kabar AI terbaru.").forEach { remark ->
            assertEquals("HP menulis beritanya tepat di bawah", point, finish("$point\n\n$remark", forAi))
        }
        assertEquals("kalimat lainnya tetap", "Masih banyak yang berlaku.\n\n$point", finish("Masih banyak yang berlaku. Berita AI: belum ada.\n\n$point", forAi))
        assertTrue("tanpa berita, contoh prompt masih lebih baik daripada kosong", "prompt" in select(prompt, items = all.filter { it.sourceChannel != NewsFeed.CHANNEL }).items.map { it.id })

        val offline = OfflineDigest.answer(prompt, all, emptyList(), now)
        assertTrue(offline, offline.startsWith("📰 Yang terbaru untuk hari ini (Selasa 22 Des 2026):\n\n• Nasi goreng 10rb"))
        assertTrue(offline, offline.indexOf("Diskon tas") < offline.indexOf("yang viral") && "Claude Sonnet versi baru" in offline.substringAfter("Berita AI terbaru"))
        assertFalse("bukan hitungan sebulan", "30 hari" in offline)
        assertTrue(OfflineDigest.answer("halo", all, emptyList(), now).startsWith("📰 Yang terbaru di HP:"))
        assertTrue("diminta sebulan", "Ringkasan 30 hari terakhir" in OfflineDigest.answer(OfflineDigest.LAST30_PROMPT, all, emptyList(), now))
        assertTrue("Claude Sonnet versi baru" in OfflineDigest.answer(OfflineDigest.LAST30_PROMPT, all, emptyList(), now))
    }

    @Test
    fun oldDataIsNotCalledNew() {
        val old = card("lama", "Promo sepatu diskon 30%", ends = "2026-12-31", ageHours = 72)
        val answer = OfflineDigest.answer("Ringkas yang terbaru hari ini", listOf(old), emptyList(), now)
        assertTrue(answer, "Postingan terakhir di HP dari 19/12. Tekan Sync supaya dapat yang hari ini." in answer && "Promo sepatu" in answer)
        assertTrue("Tekan Sync" in OfflineDigest.answer("Ringkas yang terbaru hari ini", emptyList(), emptyList(), now))
        val vague = card("samar", "Pasar kreatif akhir tahun di Bandung", benefit = "Cek jadwal dan tempatnya di sumber")
        assertFalse("tulisan pengisi di kartu bukan keuntungan", "di sumber" in OfflineDigest.line(vague, "2026-12-22") || "di sumber" in ChatContext.systemPrompt(select("pasar kreatif", items = listOf(vague)), 1, now))
        assertFalse("Tekan Sync" in OfflineDigest.answer("Ringkas yang terbaru hari ini", listOf(old, shoes), emptyList(), now))
    }

    @Test
    fun offlineAnswersAreNotSentAsHistory() = runBlocking {
        val chat = chat()
        val all = feed + private + news
        val offline = bot(OfflineDigest.answer("promo kopi", all, emptyList(), now), OfflineDigest.BADGE)
        assertTrue("jawaban offline memang memuatnya", "teman dekat" in offline.text)

        val (answer, _) = chat.streamApkSummaryReply("yang di Jakarta ada?", listOf(user("promo kopi"), offline), all, emptyList(), AiProviderId.AI_10) { _, _ -> }
        chat.streamApkSummaryReply(OfflineDigest.LAST30_PROMPT, emptyList(), all, emptyList(), AiProviderId.AI_10) { _, _ -> }
        val bodies = server.sent.filter { it.path.endsWith("/completions") }.map { it.body }
        assertEquals(2, bodies.size)
        bodies.forEach { body -> listOf("teman dekat", "temanku", "200 gerai", "Media Contoh").forEach { assertFalse(it, it in body) } }
        assertTrue("tanpa AI" in bodies.first())
        assertTrue(answer.isNotBlank())
        assertNull("jawaban lanjutan tidak disimpan untuk dipakai ulang", AiAnswerCache.lookup(store.readGuard(), "yang di Jakarta ada?", now))
        assertNotNull(AiAnswerCache.lookup(store.readGuard(), OfflineDigest.LAST30_PROMPT, now))
    }

    // ------------------------------------------------------------------ memeriksa jawaban AI

    private val coffee = select("promo kopi")

    @Test
    fun oldAnswersDoNotLeakIntoANewQuestion() = runBlocking {
        val friday = card("jumat", "Semua kopi 5rb", text = "Setiap Senin, Rabu, dan Jumat, 14-31 Desember 2026", ends = "2026-12-31")
        val thursday = card("kamis", "Kopi gula aren 12rb", text = "Berlaku setiap hari Selasa dan Kamis hingga 31 Desember 2026", ends = "2026-12-31")
        val items = listOf(friday, thursday)
        val history = listOf(user("promo kopi"), bot("Ini promonya:\n\n• Semua kopi 5rb\n${linkOf("jumat")}\n\n• Kopi gula aren 12rb\n${linkOf("kamis")}"))
        chat().streamApkSummaryReply("kalau hari jumat?", history, items, emptyList(), AiProviderId.AI_10) { _, _ -> }
        val body = server.sent.last { it.path.endsWith("/completions") }.body
        assertTrue(body, "Semua kopi 5rb" in body && "promo kopi" in body)
        assertFalse("tidak berlaku hari Jumat, jadi AI tidak perlu mengingatnya", "gula aren" in body)

        // Masih membahas hal yang sama: jawaban lamanya tetap utuh.
        val same = select("yang paling murah mana?", history, items)
        assertEquals(history, ChatContext.historyFor(history, same))
        assertEquals(listOf("promo kopi", "(promo di jawaban ini tidak cocok dengan pertanyaan sekarang)"), ChatContext.historyFor(history, select("promo sepatu", history)).map { it.text })
    }

    @Test
    fun pointsWithoutALinkNeedProof() {
        val real = "• Kopi Kenangan beli 1 gratis 1\n${linkOf("kopi")}"
        listOf(
            "• Kedai Khayalan diskon 70%, cuma Rp33.000",
            "• Kedai Khayalan bagi roti gratis",
            "• Ada juga promo kopi di Surabaya",
            "Kalau mau yang lain, cek juga Kedai Khayalan yang diskon 70%."
        ).forEach { assertEquals(it, real, finish("$real\n\n$it", coffee)) }
        listOf("Berikut promo kopi hari ini, Selasa 22 Des 2026:", "Semuanya masih berlaku.").forEach { assertEquals("$it\n\n$real", finish("$it\n\n$real", coffee)) }

        // Hitungan dari aplikasi ikut diperlihatkan ke AI, jadi boleh diulang.
        val counts = "• Dalam 30 hari ini ada 43 promo dan 12 gratisan"
        assertFalse("43" in finish("$counts\n\n$real", coffee))
        assertTrue(counts in ChatContext.finish("$counts\n\n$real", coffee, now, shown = ChatContext.systemPrompt(coffee, 3, now) + "\n30 hari: 43 promo, 12 gratisan"))

        assertEquals("Biaya masuknya: postingannya tidak menyebutkan.\n\n$real", finish("Biaya masuknya: DATA tidak menyebutkan.\n\n$real", coffee))
        val nothingLeft = finish("• Kedai Khayalan diskon 70%", coffee)
        assertTrue("diganti catatan dari HP: $nothingLeft", linkOf("kopi") in nothingLeft && "Khayalan" !in nothingLeft)
        assertTrue("Belum ada postingan di aplikasi" in finish("• Kedai Khayalan diskon 70%", select("promo payung", items = listOf(shoes))))
    }

    @Test
    fun inventedLinksAndMarkdownAreRemoved() {
        val park = card("taman2", "Masuk gratis ke taman", text = "Masuk gratis 24-25 Desember. Reservasi di https://tiket.contoh.com")
        val withAddress = "• Masuk gratis, reservasi lewat https://tiket.contoh.com atau https://palsu.contoh.com\n${linkOf("taman2")}"
        assertTrue("alamat di postingannya tetap disebut, yang dikarang tidak", "reservasi lewat tiket.contoh.com atau\n" in finish(withAddress, select("taman gratis", items = listOf(park))))
        val answer = finish("## Promo\n1. **Kopi Kenangan** beli 1 gratis 1 [lihat](${linkOf("kopi")})\n2. Kopi lain https://contoh.com/palsu", coffee)
        assertTrue(linkOf("kopi") in answer)
        listOf("contoh.com", "**", "##", "[lihat]").forEach { assertFalse(it, it in answer) }
        assertTrue(answer, "• Kopi Kenangan beli 1 gratis 1" in answer)
    }

    @Test
    fun numbersThatAreNotInTheSourceAreReplaced() {
        val right = "• Promo kopi 10 ribu di Kota Kasablanka, sampai 24 Desember 2026\n${linkOf("kopijkt")}"
        assertEquals(right, finish(right, coffee))
        val mixed = finish("• Promo kopi 5 ribu di Kota Kasablanka, sampai 31 Desember\n${linkOf("kopijkt")}", coffee)
        assertFalse(mixed, "5 ribu" in mixed)
        assertTrue(mixed, "10rb" in mixed && "Kamis 24 Des 2026" in mixed && linkOf("kopijkt") in mixed)
    }

    @Test
    fun placesThatAreNotInTheSourceAreReplaced() {
        val guessed = finish("• Kopi Kenangan beli 1 gratis 1, gerainya ada di Bandung\n${linkOf("kopi")}", coffee)
        assertFalse(guessed, "Bandung" in guessed)
        assertTrue(linkOf("kopi") in guessed)
        val honest = "• Kopi Kenangan beli 1 gratis 1, belum tentu ada di Bandung\n${linkOf("kopi")}"
        assertEquals(honest, finish(honest, coffee))
        // "Kota Kasablanka" di Jakarta Selatan memang di Jakarta.
        val known = "• Promo kopi 10rb di Jakarta\n${linkOf("kopijkt")}"
        assertEquals(known, finish(known, coffee))
    }

    @Test
    fun nearMatchesAreAlwaysCalledNearMatches() {
        val partial = select("promo kopi bandung")
        assertTrue(partial.isPartial)
        val answer = finish("Ada, ini yang di Bandung:\n\n• Kopi Kenangan beli 1 gratis 1\n${linkOf("kopi")}", partial)
        assertTrue(answer, answer.startsWith("Belum ada yang persis untuk \"promo kopi bandung\""))
        assertFalse("ini yang di Bandung" in answer)
        assertTrue("tidak ada yang cocok dengan semua kata" in ChatContext.systemPrompt(partial, feed.size, now))
    }

    @Test
    fun pointsWithoutALinkGetTheirSource() {
        val answer = finish("• OpenAI merilis fitur baru untuk ChatGPT", select("berita ai terbaru"))
        assertTrue(answer, linkOf("ai") in answer)
        val unclear = "• Banyak promo menarik minggu ini"
        assertEquals(unclear, finish(unclear, coffee))
        // Jawaban soal satu postingan selalu membawa tautannya.
        val detail = select("nomor 1 syaratnya apa?", listOf(user("promo kopi"), bot("• Kopi\n${linkOf("kopi")}")))
        assertTrue(finish("Bayarnya pakai QRIS BCA.", detail).endsWith(linkOf("kopi")))
    }

    @Test
    fun answerIsTidyOnAPhoneScreen() {
        val answer = finish(
            "Menurut data yang ada, ini promonya:\n\nKopi Kenangan beli 1 gratis 1\nTautannya\n${linkOf("kopi")}\n\nPromo kopi 10rb di Kota Kasablanka — ${linkOf("kopijkt")}",
            coffee
        )
        assertEquals(
            "Menurut aplikasi, ini promonya:\n\n• Kopi Kenangan beli 1 gratis 1\n${linkOf("kopi")}\n\n• Promo kopi 10rb di Kota Kasablanka\n${linkOf("kopijkt")}",
            answer
        )
        assertEquals("Halo! Mau cari promo apa?", finish("\n\n  Halo! Mau cari promo apa?  \n", coffee))
        assertEquals("Belum ada di aplikasi.", finish("Belum ada di data aplikasi.", coffee))
        assertEquals("Pusatnya di data center Jakarta.", finish("Pusatnya di data center Jakarta.", coffee))
    }
}
