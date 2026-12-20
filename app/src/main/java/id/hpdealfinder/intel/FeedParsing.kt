package id.hpdealfinder.intel

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.net.URI
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Satu item mentah dari sumber mana pun, sebelum dedup & klasifikasi. */
data class ParsedItem(
    val title: String,
    val link: String,
    val summary: String,
    val publishedMillis: Long?,
    val author: String? = null,
    val imageUrl: String? = null,
    /** Kunci entitas tambahan dari sumber terstruktur (mis. cve:..., rel:owner/repo@v1). */
    val extraKeys: Set<String> = emptySet()
)

const val SUMMARY_MAX_CHARS = 600

/** Teks bersih tanpa HTML, dipotong rapi. Konten dari luar selalu diperlakukan sebagai data. */
internal fun cleanText(raw: String?, max: Int = SUMMARY_MAX_CHARS): String {
    if (raw.isNullOrBlank()) return ""
    val text = if (raw.contains('<') || raw.contains('&')) Jsoup.parse(raw).text() else raw
    val collapsed = text.replace(Regex("\\s+"), " ").trim()
    return if (collapsed.length <= max) collapsed else collapsed.take(max - 1).trimEnd() + "…"
}

/** Parser tanggal RSS (RFC 822) dan Atom/API (ISO 8601). Null jika tidak bisa dibaca. */
object IntelDates {
    private val rfcPatterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, d MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss zzz",
        "dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm Z",
        "EEE, dd MMM yyyy HH:mm zzz"
    )
    private val isoPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mmZ",
        "yyyy-MM-dd HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd"
    )

    fun parse(raw: String?): Long? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        value.toLongOrNull()?.let { num ->
            return when {
                num > 100_000_000_000L -> num
                num > 1_000_000_000L -> num * 1000L
                else -> null
            }
        }
        for (pattern in rfcPatterns) {
            parseWith(pattern, value)?.let { return it }
        }
        val iso = value
            .replace(Regex("\\.\\d+"), "")
            .replace(Regex("Z$"), "+0000")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
        for (pattern in isoPatterns) {
            parseWith(pattern, iso)?.let { return it }
        }
        return null
    }

    private fun parseWith(pattern: String, value: String): Long? = runCatching {
        SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            // Lenient: banyak feed menulis nama hari yang tidak cocok dengan tanggalnya.
            isLenient = true
        }.parse(value)?.time
    }.getOrNull()?.takeIf { it > 0L }
}

/** Normalisasi URL supaya artikel yang sama dari tautan berbeda dikenali sebagai satu. */
object UrlCanon {
    private val trackingParams = setOf(
        "fbclid", "gclid", "dclid", "msclkid", "igshid", "mc_cid", "mc_eid", "ref", "ref_src",
        "ref_url", "cmpid", "cmp", "ncid", "ocid", "src", "source", "feature", "spm", "share", "rss",
        "via", "_hsenc", "_hsmi", "oly_enc_id", "oly_anon_id", "vero_id", "wt.mc_id"
    )

    fun canonical(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed.lowercase(Locale.ROOT)
        val host = (uri.host ?: return trimmed.lowercase(Locale.ROOT))
            .lowercase(Locale.ROOT)
            .removePrefix("www.")
            .removePrefix("m.")
            .let { h -> if (h == "old.reddit.com" || h == "new.reddit.com") "reddit.com" else h }
        var path = (uri.rawPath ?: "").ifEmpty { "/" }
        path = path.replace(Regex("/amp/?$"), "/")
        if (path.length > 1) path = path.trimEnd('/')
        val query = uri.rawQuery
            ?.split('&')
            ?.filter { it.isNotBlank() }
            ?.filterNot { param ->
                val key = param.substringBefore('=').lowercase(Locale.ROOT)
                key.startsWith("utm_") || key in trackingParams
            }
            ?.sorted()
            ?.joinToString("&")
            .orEmpty()
        return buildString {
            append("https://").append(host)
            if (uri.port != -1 && uri.port != 80 && uri.port != 443) append(':').append(uri.port)
            append(path)
            if (query.isNotEmpty()) append('?').append(query)
        }
    }

    fun articleId(canonicalUrl: String): String = "a_" + sha1(canonicalUrl).take(24)

    fun host(url: String): String? = runCatching { URI(url.trim()).host?.lowercase(Locale.ROOT) }.getOrNull()

    fun resolve(base: String, link: String): String {
        val trimmed = link.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        return runCatching { URI(base).resolve(trimmed).toString() }.getOrDefault(trimmed)
    }

    internal fun sha1(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/** Parser RSS 2.0, RSS 1.0 (RDF), dan Atom memakai Jsoup (sudah ada di proyek, tanpa dependensi baru). */
object FeedParser {

    fun parse(xml: String, baseUrl: String): List<ParsedItem> {
        val doc = Jsoup.parse(xml, baseUrl, Parser.xmlParser())
        val atomEntries = doc.getElementsByTag("entry")
        if (atomEntries.isNotEmpty()) {
            return atomEntries.mapNotNull { parseAtomEntry(it, baseUrl) }
        }
        return doc.getElementsByTag("item").mapNotNull { parseRssItem(it, baseUrl) }
    }

    private fun Element.childNamed(vararg names: String): Element? =
        children().firstOrNull { child -> names.any { child.tagName().equals(it, ignoreCase = true) } }

    private fun Element.childText(vararg names: String): String? =
        childNamed(*names)?.let { el -> el.text().ifBlank { el.wholeText() }.trim() }?.takeIf { it.isNotEmpty() }

    private fun parseRssItem(item: Element, baseUrl: String): ParsedItem? {
        val title = cleanText(item.childText("title"), 300)
        val linkRaw = item.childText("link")
            ?: item.childNamed("link")?.attr("href")?.takeIf { it.isNotBlank() }
            ?: item.childNamed("guid")?.takeIf { it.attr("isPermaLink") != "false" }?.text()
            ?: item.attr("rdf:about").takeIf { it.isNotBlank() }
            ?: return null
        val description = item.childText("description", "content:encoded", "summary")
        val image = item.childNamed("media:thumbnail", "media:content")?.attr("url")?.takeIf { it.startsWith("http") }
            ?: item.childNamed("enclosure")?.takeIf { it.attr("type").startsWith("image") }?.attr("url")
                ?.takeIf { it.startsWith("http") }
        return buildItem(
            title = title,
            link = UrlCanon.resolve(baseUrl, linkRaw),
            summary = cleanText(description),
            published = IntelDates.parse(item.childText("pubDate", "dc:date", "published", "updated")),
            author = item.childText("dc:creator", "author"),
            image = image
        )
    }

    private fun parseAtomEntry(entry: Element, baseUrl: String): ParsedItem? {
        val title = cleanText(entry.childText("title"), 300)
        val links = entry.children().filter { it.tagName().equals("link", ignoreCase = true) }
        val href = (
            links.firstOrNull { it.attr("rel").isBlank() || it.attr("rel") == "alternate" }
                ?: links.firstOrNull()
            )?.attr("href")?.takeIf { it.isNotBlank() }
            ?: entry.childText("id")?.takeIf { it.startsWith("http") }
            ?: return null
        val summary = entry.childText("summary", "content", "media:group")
        val author = entry.childNamed("author")?.childText("name")
        val image = entry.childNamed("media:thumbnail")?.attr("url")?.takeIf { it.startsWith("http") }
            ?: entry.childNamed("media:group")?.childNamed("media:thumbnail")?.attr("url")?.takeIf { it.startsWith("http") }
        return buildItem(
            title = title,
            link = UrlCanon.resolve(baseUrl, href),
            summary = cleanText(summary),
            published = IntelDates.parse(entry.childText("published", "updated", "issued")),
            author = author,
            image = image
        )
    }

    private fun buildItem(
        title: String,
        link: String,
        summary: String,
        published: Long?,
        author: String?,
        image: String?
    ): ParsedItem? {
        if (!link.startsWith("http://") && !link.startsWith("https://")) return null
        val safeTitle = title.ifBlank { summary.take(120) }.ifBlank { return null }
        return ParsedItem(
            title = safeTitle,
            link = link,
            summary = if (summary.equals(safeTitle, ignoreCase = true)) "" else summary,
            publishedMillis = published,
            author = author?.take(120),
            imageUrl = image
        )
    }
}

/** Parser JSON API resmi (GitHub & Reddit). */
object ApiParsers {

    fun githubReleases(json: String, repo: String): List<ParsedItem> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            if (o.optBoolean("draft", false)) return@mapNotNull null
            val tag = o.optString("tag_name").trim()
            val name = o.optString("name").trim()
            val url = o.optString("html_url").trim()
            if (url.isEmpty() || tag.isEmpty()) return@mapNotNull null
            val pre = if (o.optBoolean("prerelease", false)) " (pra-rilis)" else ""
            val title = if (name.isNotEmpty() && name != tag) "$repo $tag: $name$pre" else "$repo $tag$pre"
            ParsedItem(
                title = title.take(300),
                link = url,
                summary = cleanText(markdownToText(o.optString("body"))),
                publishedMillis = IntelDates.parse(o.optString("published_at").ifBlank { o.optString("created_at") }),
                author = o.optJSONObject("author")?.optString("login"),
                extraKeys = setOf("repo:${repo.lowercase(Locale.ROOT)}", "rel:${repo.lowercase(Locale.ROOT)}@${tag.lowercase(Locale.ROOT)}")
            )
        }
    }

    fun githubNewRepos(json: String): List<ParsedItem> {
        val items = runCatching { JSONObject(json).optJSONArray("items") }.getOrNull() ?: return emptyList()
        return (0 until items.length()).mapNotNull { i ->
            val o = items.optJSONObject(i) ?: return@mapNotNull null
            val fullName = o.optString("full_name").trim()
            val url = o.optString("html_url").trim()
            if (fullName.isEmpty() || url.isEmpty()) return@mapNotNull null
            val stars = o.optInt("stargazers_count", 0)
            val lang = o.optString("language").takeIf { it.isNotBlank() && it != "null" }
            val description = o.optString("description").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            ParsedItem(
                title = "Repo baru: $fullName (★$stars${lang?.let { " · $it" } ?: ""})",
                link = url,
                summary = cleanText(description),
                publishedMillis = IntelDates.parse(o.optString("created_at")),
                author = o.optJSONObject("owner")?.optString("login"),
                extraKeys = setOf("repo:${fullName.lowercase(Locale.ROOT)}")
            )
        }
    }

    fun githubAdvisories(json: String): List<ParsedItem> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optString("html_url").trim()
            val summary = o.optString("summary").trim()
            if (url.isEmpty() || summary.isEmpty()) return@mapNotNull null
            val severity = o.optString("severity").takeIf { it.isNotBlank() && it != "null" }?.uppercase(Locale.ROOT)
            val cve = o.optString("cve_id").takeIf { it.startsWith("CVE-") }
            val ghsa = o.optString("ghsa_id").takeIf { it.startsWith("GHSA-") }
            ParsedItem(
                title = listOfNotNull(severity?.let { "[$it]" }, cve, summary).joinToString(" ").take(300),
                link = url,
                summary = cleanText(markdownToText(o.optString("description"))),
                publishedMillis = IntelDates.parse(o.optString("published_at")),
                extraKeys = setOfNotNull(cve?.let { "cve:${it.lowercase(Locale.ROOT)}" }, ghsa?.let { "ghsa:${it.lowercase(Locale.ROOT)}" })
            )
        }
    }

    /** Item feed Atom rilis GitHub → judul dengan nama repo + kunci rilis untuk dedup. */
    fun githubAtomRelease(item: ParsedItem, repo: String): ParsedItem {
        val r = repo.lowercase(Locale.ROOT)
        val tag = item.link.substringAfter("/releases/tag/", "").substringBefore('?').substringBefore('#')
            .let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            .lowercase(Locale.ROOT)
        val title = if (item.title.contains(repo, ignoreCase = true)) item.title else "$repo ${item.title}"
        val keys = buildSet {
            addAll(item.extraKeys)
            add("repo:$r")
            if (tag.isNotBlank()) add("rel:$r@$tag")
        }
        return item.copy(title = title.take(300), extraKeys = keys)
    }

    /** Hasil listing subreddit (Reddit Data API) + token halaman berikutnya. */
    fun redditListing(json: String): Pair<List<ParsedItem>, String?> {
        val data = runCatching { JSONObject(json).optJSONObject("data") }.getOrNull() ?: return emptyList<ParsedItem>() to null
        val children = data.optJSONArray("children") ?: JSONArray()
        val items = (0 until children.length()).mapNotNull { i ->
            val d = children.optJSONObject(i)?.optJSONObject("data") ?: return@mapNotNull null
            if (d.optBoolean("over_18", false) || d.optBoolean("stickied", false)) return@mapNotNull null
            val title = d.optString("title").trim()
            val permalink = d.optString("permalink").trim()
            if (title.isEmpty() || permalink.isEmpty()) return@mapNotNull null
            val sub = d.optString("subreddit").trim()
            val score = d.optInt("score", 0)
            val comments = d.optInt("num_comments", 0)
            val created = d.optLong("created_utc", 0L).takeIf { it > 0 }?.times(1000L)
            val thumb = d.optString("thumbnail").takeIf { it.startsWith("https://") }
            ParsedItem(
                title = "[r/$sub] $title".take(300),
                link = "https://www.reddit.com$permalink",
                summary = cleanText(
                    listOf(d.optString("selftext"), "▲$score · $comments komentar")
                        .filter { it.isNotBlank() }
                        .joinToString(" — ")
                ),
                publishedMillis = created,
                author = d.optString("author").takeIf { it.isNotBlank() }?.let { "u/$it" },
                imageUrl = thumb
            )
        }
        val after = data.optString("after").takeIf { it.isNotBlank() && it != "null" }
        return items to after
    }

    /** Markdown sederhana → teks biasa (cukup untuk ringkasan). */
    internal fun markdownToText(md: String?): String {
        if (md.isNullOrBlank() || md == "null") return ""
        return md
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("!\\[[^\\]]*\\]\\([^)]*\\)"), " ")
            .replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)"), "$1")
            .replace(Regex("[#>*_`~|]+"), " ")
            .replace(Regex("<[^>]+>"), " ")
    }
}
