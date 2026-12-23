package id.hpdealfinder

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.ai.AiAnswerCache
import id.hpdealfinder.data.ai.AiChatbotRepository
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

        assertNull("menyapa, bukan minta berita", OfflineDigest.answerAboutWithheld("apa kabar?", emptyList(), all, emptyList(), now))
        assertNull("tidak ada beritanya: dijawab AI seperti biasa", OfflineDigest.answerAboutWithheld("berita sepatu", emptyList(), all, emptyList(), now))
        assertEquals("beritanya belum cukup: cari dulu", "gemini", ChatContext.missingTopic("berita gemini terbaru", emptyList(), all, now))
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
    fun inventedLinksAndMarkdownAreRemoved() {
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
