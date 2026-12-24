package id.hpdealfinder

import id.hpdealfinder.data.SyncFocus
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.scraper.PromoCatalog
import id.hpdealfinder.data.scraper.ScraperConfig
import id.hpdealfinder.data.scraper.SourcePlan
import id.hpdealfinder.data.scraper.SyncDepth
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.data.search.PromoSearch
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dari mana data diambil, dan apa yang dibaca dari halamannya. */
class FreshSourcesTest {

    // ------------------------------------------------------------------ kata yang dicari di internet

    @Test
    fun searchOpensTheSpecificWordsTheBrandAndTheNews() {
        val plan = SourcePlan.forKeyword(PromoSearch.parse("ada promo mcd terbaru gak?"), SyncDepth.FULL)
        assertEquals(listOf("promo mcd", "mcd", "diskon mcd"), plan.searches)
        assertEquals(listOf("mcdonaldsid"), plan.handles)
        assertTrue(plan.news.single().startsWith("mcd "))

        val light = SourcePlan.forKeyword(PromoSearch.parse("promo mcd"), SyncDepth.LIGHT)
        assertEquals(1, light.searches.size)
        assertTrue(light.news.isEmpty())
    }

    @Test
    fun aiTopicsAreNotSearchedAsPromos() {
        val plan = SourcePlan.forKeyword(PromoSearch.parse("berita chatgpt terbaru"), SyncDepth.FULL)
        assertTrue(plan.searches.toString(), plan.searches.none { it.startsWith("promo") })
        assertTrue("openai" in plan.handles)
        val allNews = SourcePlan.forKeyword(PromoSearch.parse("berita terbaru"), SyncDepth.FULL)
        assertTrue(allNews.searches.isEmpty() && allNews.handles.isEmpty() && allNews.catalogs.isEmpty())
        assertEquals("promo dan AI", 2, allNews.news.size)
    }

    @Test
    fun eachChoiceAfterAtauIsSearchedOnItsOwn() {
        val plan = SourcePlan.forKeyword(PromoSearch.parse("promo sepatu atau skincare"), SyncDepth.FULL)
        assertEquals(listOf("promo sepatu", "sepatu", "promo skincare", "skincare"), plan.searches)
        assertTrue("sociolla" in plan.handles)
    }

    @Test
    fun eventsAreSearchedByNameAndByCity() {
        val plan = SourcePlan.forKeyword(PromoSearch.parse("bazaar jakarta"), SyncDepth.FULL)
        assertEquals(listOf("bazaar jakarta", "event jakarta", "weekend jakarta"), plan.searches)
        assertEquals(listOf(PromoCatalog.search("bazaar jakarta"), PromoCatalog.search("event jakarta")), plan.catalogs)
        assertEquals(2, plan.news.size)
    }

    @Test
    fun theCatalogIsAskedWithoutTheCityUnlessOnlyTheCityIsWanted() {
        fun catalogs(asked: String) = SourcePlan.forKeyword(PromoSearch.parse(asked), SyncDepth.FULL).catalogs
        assertEquals(listOf(PromoCatalog.search("kopi")), catalogs("promo kopi bandung"))
        assertEquals(listOf(PromoCatalog.search("bandung")), catalogs("bandung"))
        assertEquals("kata promo saja: isi terbarunya", listOf(PromoCatalog.latest(), PromoCatalog.latest(page = 2)), catalogs("diskon"))
        assertTrue("berita AI tidak ada di katalog promo", catalogs("berita chatgpt").isEmpty())
        assertTrue(SourcePlan.general(null, SyncDepth.LIGHT, listOf("a"), 0, TUESDAY_NOON).catalogs.isEmpty())
    }

    @Test
    fun regularSyncTakesTurnsWithoutMissingAnyone() {
        val handles = List(16) { "akun$it" }
        val plans = (0L until 40L).map { SourcePlan.general(null, SyncDepth.FULL, handles, it, TUESDAY_NOON) }
        assertEquals(handles.toSet(), plans.flatMap { it.handles }.toSet())
        assertTrue("bulan berjalan ikut dicari", plans.any { "promo desember" in it.searches })
        assertTrue("berita AI selalu ada", plans.all { plan -> plan.searches.any { it in setOf("ai", "chatgpt", "gemini", "claude", "openai") } })
        plans.forEach { assertEquals(it.searches.distinct(), it.searches) }

        val light = SourcePlan.general(null, SyncDepth.LIGHT, handles, 3, TUESDAY_NOON)
        assertTrue(light.searches.size <= 2 && light.handles.size <= 1 && light.news.isEmpty())
        assertTrue(SourcePlan.general(SyncFocus.CLAUDE_REFERRAL, SyncDepth.FULL, handles, 0, TUESDAY_NOON).handles.isEmpty())
        assertEquals(listOf("c", "a"), SourcePlan.rotate(listOf("a", "b", "c"), round = 1, count = 2))
    }

    // ------------------------------------------------------------------ postingan bersambung

    private val startedAt = TUESDAY_NOON / 1000

    private fun threadPost(user: String, text: String, code: String, secondsLater: Long = 0) = JSONObject()
        .put("pk", code).put("code", code).put("taken_at", startedAt + secondsLater).put("user", JSONObject().put("username", user))
        .put("caption", JSONObject().put("text", text)).put("text_post_app_info", JSONObject().put("direct_reply_count", 3))
        .put("like_count", 7)

    private fun page(vararg threads: List<JSONObject>): String {
        val data = JSONArray(threads.map { posts -> JSONObject().put("thread_items", JSONArray(posts.map { JSONObject().put("post", it) })) })
        return "<html><script type=\"application/json\" data-sjs>${JSONObject().put("data", data)}</script></html>"
    }

    private fun read(html: String) = ThreadsScraperService(context = null).parseThreadsHtml(html, "https://www.threads.com/search?q=promo", "@threads", "PUBLIC")

    @Test
    fun oneAnnouncementInSeveralPartsBecomesOnePost() {
        val posts = read(
            page(
                listOf(
                    threadPost("cinemaxxi", "Nonton hemat akhir tahun, cek syaratnya di bawah", "DhNoHbGE-g1"),
                    threadPost("cinemaxxi", "Periode 22-31 Desember 2026, tiket Rp25.000", "DhNoHbGE-g2", secondsLater = 40),
                    threadPost("cinemaxxi", "Berlaku di semua kota", "DhNoHbGE-g3", secondsLater = 80)
                )
            )
        )
        val post = posts.single()
        assertEquals("https://www.threads.com/@cinemaxxi/post/DhNoHbGE-g1", post.postUrl)
        listOf("Nonton hemat", "22-31 Desember", "Rp25.000", "semua kota").forEach { assertTrue(it, it in post.text) }
        assertNull(post.authorReplyNote)
    }

    @Test
    fun aFeedThatFailsOnceIsAskedAgainButARefusalIsRespected() {
        val article = "<item><title>Promo Kedai Uji Kopi 10rb</title><link>https://katalogpromosi.com/kedai-uji/</link>" +
            "<pubDate>Tue, 22 Dec 2026 02:00:00 +0000</pubDate></item>"
        var catalogAsked = 0
        val server = RecordingServer { path, _ ->
            when {
                path.startsWith("/feed") -> if (catalogAsked++ == 0) 503 to "" else 200 to "<rss><channel>$article</channel></rss>"
                path.startsWith("/rss") -> 403 to ""
                else -> 200 to page(listOf(threadPost("tokokue", "Kue gratis untuk 20 orang pertama", "DhNoHbGE-j1")))
            }
        }
        val scraper = ThreadsScraperService(context = null, http = OkHttpClient.Builder().addInterceptor(server).build())
        val plan = SourcePlan(searches = listOf("promo"), handles = emptyList(), news = listOf("promo when:2d"), catalogs = listOf(PromoCatalog.latest()))
        val result = scraper.fetchPublicPosts(ScraperConfig(), plan).getOrThrow()
        assertEquals(2, server.sent.count { it.host == PromoCatalog.HOST })
        assertEquals("ditolak: tidak diulang", 1, server.sent.count { it.host == NewsFeed.HOST })
        assertEquals(setOf("PUBLIC", PromoCatalog.CHANNEL), result.posts.map { it.sourceChannel }.toSet())
        assertTrue(result.diagnosticMessage, "Berita belum bisa dimuat" in result.diagnosticMessage && "Katalog promo (1)" in result.diagnosticMessage)
    }

    @Test
    fun strangersReplyIsNeverTheAuthorsNote() {
        val posts = read(
            page(
                listOf(
                    threadPost("tokokue", "Kue gratis untuk 20 orang pertama", "DhNoHbGE-h1"),
                    threadPost("pembeli", "Udah habis kak, zonk", "DhNoHbGE-h2", secondsLater = 600)
                )
            )
        )
        assertEquals(listOf("@tokokue", "@pembeli"), posts.map { it.author })
        assertNull(posts.first().authorReplyNote)
        assertFalse("habis" in posts.first().text)
    }

    @Test
    fun laterNoteFromTheSameAuthorStaysANote() {
        val posts = read(
            page(
                listOf(
                    threadPost("tokokue", "Kue gratis untuk 20 orang pertama", "DhNoHbGE-i1"),
                    threadPost("tokokue", "Update: kuota ditambah sampai besok ya", "DhNoHbGE-i2", secondsLater = 6 * 3_600)
                )
            )
        )
        assertEquals("Update: kuota ditambah sampai besok ya", posts.first { it.postUrl.endsWith("i1") }.authorReplyNote)
        assertEquals(2, posts.size)
    }

    @Test
    fun theMostCompleteCopyOfAPostWins() {
        val first = threadPost("cinemaxxi", "Nonton hemat akhir tahun, cek syaratnya di bawah", "DhNoHbGE-g1")
        val html = page(
            listOf(JSONObject(first.toString())),
            listOf(first, threadPost("cinemaxxi", "Periode 22-31 Desember 2026, tiket Rp25.000", "DhNoHbGE-g2", secondsLater = 40))
        )
        val kept = ThreadsScraperService(context = null).deduplicatePosts(read(html)).single()
        assertTrue(kept.text, "Rp25.000" in kept.text)
    }
}
