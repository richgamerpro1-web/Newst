package id.hpdealfinder

import id.hpdealfinder.intel.ApiParsers
import id.hpdealfinder.intel.ClusterConfig
import id.hpdealfinder.intel.EventClusterer
import id.hpdealfinder.intel.FeedParser
import id.hpdealfinder.intel.IntelCategory
import id.hpdealfinder.intel.IntelDates
import id.hpdealfinder.intel.IntelSettings
import id.hpdealfinder.intel.Reliability
import id.hpdealfinder.intel.RobotsParser
import id.hpdealfinder.intel.TopicClassifier
import id.hpdealfinder.intel.UrlCanon
import id.hpdealfinder.intel.BuiltInSources
import id.hpdealfinder.intel.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntelEngineTest {

    private val rss = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:media="http://search.yahoo.com/mrss/">
          <channel>
            <title>Contoh</title>
            <item>
              <title>Linux 6.20 released with &lt;b&gt;new&lt;/b&gt; scheduler</title>
              <link>https://example.com/news/linux-6-20/?utm_source=rss&amp;id=7</link>
              <description><![CDATA[<p>The <b>Linux</b> kernel 6.20 is out.</p>]]></description>
              <pubDate>Fri, 18 Dec 2026 19:36:24 +0000</pubDate>
              <dc:creator>Jane</dc:creator>
              <media:thumbnail url="https://example.com/img.jpg"/>
            </item>
            <item>
              <title>Tanpa tanggal</title>
              <link>/relative/path</link>
            </item>
            <item>
              <title></title>
              <description>Hanya deskripsi tanpa judul yang cukup panjang</description>
              <link>https://example.com/x</link>
            </item>
          </channel>
        </rss>
    """.trimIndent()

    private val atom = """
        <?xml version="1.0" encoding="utf-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom">
          <title>Releases</title>
          <entry>
            <id>tag:github.com,2008:Repository/1/v1.2.0</id>
            <title type="html">v1.2.0</title>
            <link rel="alternate" type="text/html" href="https://github.com/o/r/releases/tag/v1.2.0"/>
            <updated>2026-12-19T10:15:30Z</updated>
            <content type="html">&lt;p&gt;Fixes &amp;amp; features&lt;/p&gt;</content>
            <author><name>bot</name></author>
          </entry>
        </feed>
    """.trimIndent()

    @Test
    fun parsesRssItemsWithHtmlDatesAndRelativeLinks() {
        val items = FeedParser.parse(rss, "https://example.com/feed.xml")
        assertEquals(3, items.size)
        val first = items[0]
        assertEquals("Linux 6.20 released with new scheduler", first.title)
        assertEquals("The Linux kernel 6.20 is out.", first.summary)
        assertEquals(1_797_622_584_000L, first.publishedMillis)
        assertEquals("Jane", first.author)
        assertEquals("https://example.com/img.jpg", first.imageUrl)
        assertNull("item tanpa tanggal tidak boleh diberi tanggal palsu", items[1].publishedMillis)
        assertEquals("https://example.com/relative/path", items[1].link)
        assertEquals("Judul kosong diganti awal deskripsi", "Hanya deskripsi tanpa judul yang cukup panjang", items[2].title)
    }

    @Test
    fun parsesAtomEntries() {
        val items = FeedParser.parse(atom, "https://github.com/o/r/releases.atom")
        assertEquals(1, items.size)
        assertEquals("v1.2.0", items[0].title)
        assertEquals("https://github.com/o/r/releases/tag/v1.2.0", items[0].link)
        assertEquals("Fixes & features", items[0].summary)
        assertEquals(1_797_675_330_000L, items[0].publishedMillis)
        assertEquals("bot", items[0].author)
    }

    @Test
    fun parsesRfcAndIsoDates() {
        assertEquals(1_797_622_584_000L, IntelDates.parse("Fri, 18 Dec 2026 19:36:24 +0000"))
        assertEquals(1_797_622_584_000L, IntelDates.parse("Fri, 18 Dec 2026 19:36:24 GMT"))
        assertEquals("nama hari salah tetap terbaca", 1_797_622_584_000L, IntelDates.parse("Mon, 18 Dec 2026 19:36:24 +0000"))
        assertEquals(1_797_675_330_000L, IntelDates.parse("2026-12-19T17:15:30+07:00"))
        assertNull(IntelDates.parse("kemarin sore"))
    }

    @Test
    fun canonicalUrlRemovesTrackingAndNormalizesHost() {
        val a = UrlCanon.canonical("http://www.Example.com/news/linux-6-20/?utm_source=rss&id=7#comments")
        val b = UrlCanon.canonical("https://example.com/news/linux-6-20?id=7&fbclid=abc")
        assertEquals("https://example.com/news/linux-6-20?id=7", a)
        assertEquals(a, b)
        assertEquals(UrlCanon.articleId(a), UrlCanon.articleId(b))
        assertEquals(
            UrlCanon.canonical("https://www.reddit.com/r/linux/comments/abc/x/"),
            UrlCanon.canonical("https://old.reddit.com/r/linux/comments/abc/x")
        )
        assertNotEquals(UrlCanon.canonical("https://example.com/a?id=1"), UrlCanon.canonical("https://example.com/a?id=2"))
    }

    @Test
    fun robotsTxtRules() {
        val robots = """
            User-agent: *
            Disallow: /private/
            Allow: /private/feed.xml
            Disallow: /*.json$

            User-agent: BadBot
            Disallow: /
        """.trimIndent()
        val rules = RobotsParser.parse(robots, "MallHuntAI")
        assertTrue(rules.isAllowed("/feed.xml"))
        assertFalse(rules.isAllowed("/private/data"))
        assertTrue("aturan Allow yang lebih panjang menang", rules.isAllowed("/private/feed.xml"))
        assertFalse(rules.isAllowed("/api/data.json"))
        assertTrue(rules.isAllowed("/api/data.json?x=1"))

        val specific = RobotsParser.parse("User-agent: mallhuntai\nDisallow: /feeds/\n\nUser-agent: *\nDisallow:", "MallHuntAI")
        assertFalse(specific.isAllowed("/feeds/all.xml"))
        assertTrue(RobotsParser.parse("", "MallHuntAI").isAllowed("/anything"))
    }

    @Test
    fun sameEventAcrossSourcesIsMerged() {
        val now = 1_797_735_600_000L
        val a = EventClusterer.signature("OpenAI releases GPT-6 with new reasoning mode", "https://openai.com/news/gpt-6", now)
        val b = EventClusterer.signature("OpenAI releases GPT-6, new reasoning mode explained", "https://theverge.com/x", now + 3_600_000L)
        assertTrue(EventClusterer.isSameEvent(b, a, ClusterConfig(titleThreshold = 0.6)))
    }

    @Test
    fun differentEventsAboutSameCompanyStaySeparate() {
        val now = 1_797_735_600_000L
        val a = EventClusterer.signature("OpenAI releases GPT-6 with new reasoning mode", "https://openai.com/a", now)
        val b = EventClusterer.signature("OpenAI hires new chief financial officer", "https://techcrunch.com/b", now)
        assertFalse(EventClusterer.isSameEvent(b, a))
    }

    @Test
    fun cveAndReleaseKeysAreStrongAndVersionMismatchSplits() {
        val now = 1_797_735_600_000L
        val cveA = EventClusterer.signature("Critical flaw CVE-2026-12345 in OpenSSH", "https://cisa.gov/a", now)
        val cveB = EventClusterer.signature("Patch now: OpenSSH bug (CVE-2026-12345) exploited", "https://bleepingcomputer.com/b", now + 86_400_000L * 2)
        assertTrue("CVE sama digabung walau di luar jendela waktu", EventClusterer.isSameEvent(cveB, cveA))

        val relA = EventClusterer.signature("ollama/ollama v0.9.0", "https://github.com/ollama/ollama/releases/tag/v0.9.0", now, setOf("rel:ollama/ollama@v0.9.0"))
        val relB = EventClusterer.signature("ollama/ollama v0.9.1", "https://github.com/ollama/ollama/releases/tag/v0.9.1", now, setOf("rel:ollama/ollama@v0.9.1"))
        assertFalse("rilis berbeda tidak digabung", EventClusterer.isSameEvent(relB, relA))

        val k1 = EventClusterer.signature("Linux 6.19 released", "https://a.com/1", now)
        val k2 = EventClusterer.signature("Linux 6.20 released", "https://b.com/2", now)
        assertFalse("versi berbeda tidak digabung", EventClusterer.isSameEvent(k2, k1))
    }

    @Test
    fun officialSourceIsPreferredAsPrimary() {
        assertTrue(EventClusterer.isBetterPrimary(Reliability.OFFICIAL, 50, 2L, Reliability.COMMUNITY, 600, 1L))
        assertFalse(EventClusterer.isBetterPrimary(Reliability.COMMUNITY, 600, 1L, Reliability.OFFICIAL, 50, 2L))
    }

    @Test
    fun generalNewsIsReclassifiedByTopic() {
        assertEquals(IntelCategory.SECURITY, TopicClassifier.refine(IntelCategory.TECH, "Hackers exploit zero-day in Chrome", ""))
        assertEquals(IntelCategory.AI, TopicClassifier.refine(IntelCategory.TECH, "Gemini gets a new coding agent", ""))
        assertEquals(IntelCategory.LINUX, TopicClassifier.refine(IntelCategory.TECH, "Ubuntu 26.04 beta is here", ""))
        assertEquals("sumber spesifik tidak diubah", IntelCategory.LINUX, TopicClassifier.refine(IntelCategory.LINUX, "Gemini on Linux", ""))
    }

    @Test
    fun githubAndRedditJsonParsers() {
        val releases = ApiParsers.githubReleases(
            """[{"tag_name":"v1.0","name":"First","html_url":"https://github.com/o/r/releases/tag/v1.0","body":"## Notes\n- [link](https://x)","published_at":"2026-12-19T10:15:30Z","author":{"login":"me"}},
               {"tag_name":"v0.9","draft":true,"html_url":"https://github.com/o/r/releases/tag/v0.9"}]""",
            "o/r"
        )
        assertEquals(1, releases.size)
        assertEquals("o/r v1.0: First", releases[0].title)
        assertTrue(releases[0].extraKeys.contains("rel:o/r@v1.0"))

        val (posts, after) = ApiParsers.redditListing(
            """{"data":{"after":"t3_next","children":[
                {"data":{"title":"Llama 5 is out","permalink":"/r/LocalLLaMA/comments/1/x/","subreddit":"LocalLLaMA","score":900,"num_comments":120,"created_utc":1797675330,"author":"u1","selftext":""}},
                {"data":{"title":"NSFW","permalink":"/r/x/2","over_18":true}}
            ]}}"""
        )
        assertEquals("t3_next", after)
        assertEquals(1, posts.size)
        assertEquals("[r/LocalLLaMA] Llama 5 is out", posts[0].title)
        assertEquals("https://www.reddit.com/r/LocalLLaMA/comments/1/x/", posts[0].link)
        assertEquals(1_797_675_330_000L, posts[0].publishedMillis)
    }

    @Test
    fun githubAtomReleaseGetsRepoNameAndReleaseKey() {
        val item = FeedParser.parse(atom, "https://github.com/o/r/releases.atom").single()
        val release = ApiParsers.githubAtomRelease(item, "o/r")
        assertEquals("o/r v1.2.0", release.title)
        assertTrue(release.extraKeys.contains("rel:o/r@v1.2.0"))
        assertTrue(release.extraKeys.contains("repo:o/r"))
    }

    @Test
    fun redditSourcesAreOffUntilClientIdExists() {
        val reddit = BuiltInSources.ALL.filter { it.type == SourceType.REDDIT.name }
        assertTrue(reddit.isNotEmpty())
        assertTrue("Reddit tidak boleh aktif tanpa Client ID", reddit.none { it.enabled })
    }

    @Test
    fun builtInSourcesAreUniqueAndValid() {
        val ids = BuiltInSources.ALL.map { it.id }
        assertEquals("ID sumber harus unik", ids.size, ids.toSet().size)
        BuiltInSources.ALL.filter { it.type == SourceType.RSS.name }.forEach {
            assertTrue("${it.id} harus https", it.url.startsWith("https://"))
        }
    }

    @Test
    fun cacheSettingsGiveRealisticLimits() {
        val s = IntelSettings(maxCacheMb = 60)
        assertEquals(18_432, s.maxArticles)
        assertTrue(IntelSettings(dataSaver = true).effectiveIntervalHours >= 6)
        assertFalse(IntelSettings(dataSaver = true).effectiveLoadImages)
    }
}
