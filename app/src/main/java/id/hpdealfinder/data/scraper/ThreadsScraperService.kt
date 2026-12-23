package id.hpdealfinder.data.scraper

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import id.hpdealfinder.core.NewstCore
import id.hpdealfinder.core.TextCore
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.DEFAULT_THREADS_HANDLES_CSV
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.SyncFocus
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

private const val TAG = "ThreadsScraper"

/** Batas total satu kali sinkronisasi agar tombol Sync tidak menggantung lama. */
private const val SYNC_DEADLINE_MS = 45_000L
private const val PER_SOURCE_MAX_WAIT_MS = 12_000L
private const val HTTP_MAX_ATTEMPTS = 2
private const val MAX_BRIDGE_BYTES = 2L * 1024 * 1024
private const val THREADS_GRAPH_BASE = "https://graph.threads.net/v1.0"
private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

data class RawThreadPost(
    val postId: String,
    val author: String,
    val text: String,
    val postUrl: String,
    val publishedAtIso: String,
    val sourceMethod: String,
    val takenAtMillis: Long = 0L,
    val likeCount: Int = 0,
    val replyCount: Int = 0,
    val repostCount: Int = 0,
    val imageUrls: List<String> = emptyList(),
    val videoUrl: String? = null,
    val authorAvatarUrl: String? = null,
    val isAuthorVerified: Boolean = false,
    val sourceChannel: String = "PUBLIC",
    val authorReplyNote: String? = null
)

data class ScrapeResult(
    val posts: List<RawThreadPost>,
    val diagnosticMessage: String
)

data class ScraperConfig(
    val monitoredHandles: List<String> = emptyList(),
    val externalScraperBridgeUrl: String = "",
    val officialThreadsToken: String = "",
    val activeAccountHandle: String? = null,
    val activeCookieHeader: String? = null
)

/**
 * Penjaga cookie login Threads: cookie hanya boleh sampai ke situs Threads lewat https.
 * Alamat dinilai dari host-nya, bukan dari tulisannya, supaya tautan seperti
 * `https://situs-lain.example/?r=threads.com` tidak dianggap Threads.
 */
internal object ThreadsSessionGuard : Interceptor {
    private val THREADS_HOSTS = setOf("www.threads.com", "threads.com", "www.threads.net", "threads.net")

    fun isThreadsUrl(raw: String): Boolean = raw.trim().toHttpUrlOrNull()?.host in THREADS_HOSTS

    private fun maySendCookieTo(url: HttpUrl): Boolean = url.isHttps && url.host in THREADS_HOSTS

    /** Dipasang sebagai network interceptor, jadi setiap pengalihan (redirect) ikut diperiksa. */
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header("Cookie") == null || maySendCookieTo(request.url)) return chain.proceed(request)
        return chain.proceed(request.newBuilder().removeHeader("Cookie").build())
    }
}

/**
 * Genuine automatic public + logged-in Threads scraper (NO fake or hardcoded sample posts).
 * Uses verified Chrome Sec-Fetch headers against threads.com (fast parallel pool),
 * active account cookies (Home / Following / My Profile), optional external scraper bridge, and Bing RSS.
 */
class ThreadsScraperService(private val context: Context? = null) {

    internal val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .followRedirects(true)
        .addNetworkInterceptor(ThreadsSessionGuard)
        .build()

    /**
     * Jalankan request dengan 1x percobaan ulang untuk gangguan sementara
     * (timeout, koneksi putus, HTTP 429/5xx). Menghormati header Retry-After (maks 3 detik).
     */
    private fun executeWithRetry(request: Request): Response {
        var lastError: java.io.IOException? = null
        for (attempt in 1..HTTP_MAX_ATTEMPTS) {
            try {
                val resp = client.newCall(request).execute()
                val transient = resp.code == 429 || resp.code in 500..599
                if (!transient || attempt == HTTP_MAX_ATTEMPTS) return resp
                val retryAfterMs = resp.header("Retry-After")?.trim()?.toLongOrNull()
                    ?.times(1000L)
                    ?.coerceIn(300L, 3_000L)
                    ?: (700L * attempt)
                resp.close()
                Thread.sleep(retryAfterMs)
            } catch (e: java.io.IOException) {
                lastError = e
                if (attempt == HTTP_MAX_ATTEMPTS) throw e
                Thread.sleep(500L * attempt)
            }
        }
        throw lastError ?: java.io.IOException("Permintaan gagal")
    }

    private fun <T> Future<T>.awaitWithin(deadlineMillis: Long): T? {
        val remaining = (deadlineMillis - System.currentTimeMillis())
            .coerceAtMost(PER_SOURCE_MAX_WAIT_MS)
        if (remaining <= 0L) {
            cancel(true)
            return null
        }
        return runCatching { get(remaining, TimeUnit.MILLISECONDS) }
            .onFailure { cancel(true) }
            .getOrNull()
    }

    fun isNetworkAvailable(): Boolean {
        val ctx = context ?: return true
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getThreadsSessionCookie(overrideCookie: String? = null): String? {
        if (!overrideCookie.isNullOrBlank()) return overrideCookie.trim()
        if (context == null) return null
        return runCatching {
            val cm = android.webkit.CookieManager.getInstance()
            val cookie = cm.getCookie("https://www.threads.com")
                ?: cm.getCookie("https://www.threads.net")
            cookie?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun isThreadsLoggedIn(overrideCookie: String? = null): Boolean {
        val cookie = getThreadsSessionCookie(overrideCookie).orEmpty()
        return cookie.contains("sessionid=") || cookie.contains("ds_user_id=")
    }

    fun fetchPublicPosts(
        config: ScraperConfig,
        searchKeyword: String? = null,
        focus: SyncFocus? = null
    ): Result<ScrapeResult> {
        if (!isNetworkAvailable()) {
            return Result.failure(
                IllegalStateException("Koneksi internet tidak tersedia. Gagal mengambil postingan Threads.")
            )
        }

        val collected = linkedMapOf<String, RawThreadPost>()
        val notes = mutableListOf<String>()

        // 1. External threads-scraper bridge (optional user-hosted scraper)
        val bridgeUrl = config.externalScraperBridgeUrl.trim()
        if (bridgeUrl.isNotEmpty() && !bridgeUrl.startsWith("https://") && !isLocalBridge(bridgeUrl)) {
            notes.add("Scraper Bridge dilewati: URL harus diawali https://")
        } else if (bridgeUrl.isNotEmpty()) {
            fetchFromScraperBridge(bridgeUrl, searchKeyword).onSuccess { list ->
                list.forEach { collected[it.postId] = it }
                notes.add("Scraper Bridge: ${list.size}")
            }.onFailure { err ->
                notes.add("Scraper Bridge gagal: ${err.localizedMessage}")
            }
        }

        // 2. Threads Graph API resmi (paling stabil; dipakai jika token diisi di Pengaturan)
        val token = config.officialThreadsToken.trim()
        if (token.isNotEmpty()) {
            val keywords = if (!searchKeyword.isNullOrBlank()) {
                listOf(searchKeyword.trim())
            } else {
                listOf("promo mall", "gratis", "diskon")
            }
            var apiCount = 0
            var apiError: String? = null
            val apiStartedAt = System.currentTimeMillis()
            for (kw in keywords) {
                if (System.currentTimeMillis() - apiStartedAt > 15_000L) break
                for (searchType in listOf("RECENT", "TOP")) {
                    fetchFromOfficialThreadsApi(token, kw, searchType).onSuccess { list ->
                        list.forEach { collected[it.postId] = it }
                        apiCount += list.size
                    }.onFailure { err ->
                        apiError = err.localizedMessage
                    }
                    if (apiError != null) break
                }
                if (apiError != null) break
            }
            if (apiCount > 0) notes.add("Threads API resmi: $apiCount")
            apiError?.let { notes.add("Threads API gagal: $it") }
        }

        val sessionCookie = getThreadsSessionCookie(config.activeCookieHeader)
        val hasPersonalSession = isThreadsLoggedIn(sessionCookie)
        val activeHandle = config.activeAccountHandle?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }

        // Rotate through curated handles across refreshes (up to 10 per cycle) to avoid OOM on mobile heaps
        val rawNormalizedHandles = config.monitoredHandles
            .ifEmpty { DEFAULT_THREADS_HANDLES_CSV.split(",") }
            .mapNotNull { normalizeHandleInput(it) }
            .distinct()
        val normalizedHandles = if (rawNormalizedHandles.size > 10) {
            val offset = ((System.currentTimeMillis() / 60_000L) % rawNormalizedHandles.size).toInt()
            (rawNormalizedHandles.drop(offset) + rawNormalizedHandles.take(offset)).take(10)
        } else {
            rawNormalizedHandles
        }

        val searchTags = buildList {
            if (!searchKeyword.isNullOrBlank()) {
                add(searchKeyword.trim())
            }
            addAll(
                listOf(
                    "promo", "gratis", "diskon", "mall",
                    "ai", "gemini", "chatgpt", "viral", "indonesia"
                )
            )
        }.distinct().take(8)

        val deadline = System.currentTimeMillis() + SYNC_DEADLINE_MS
        val pool = Executors.newFixedThreadPool(4)
        try {
            // Topik khusus (Makan, Referral Claude) antre paling depan supaya tidak terpotong batas waktu.
            val topicQueries = if (searchKeyword.isNullOrBlank()) {
                SyncFocus.queriesFor(focus, System.currentTimeMillis())
            } else {
                emptyList()
            }
            val topicFutures = topicQueries.map { q ->
                pool.submit(Callable {
                    q to fetchFromPublicThreadsUrl(
                        url = "https://www.threads.com/search?q=${URLEncoder.encode(q, "UTF-8")}&serp_type=default&filter=recent",
                        fallbackAuthor = "@threads",
                        overrideCookie = sessionCookie,
                        sourceChannel = "PUBLIC"
                    )
                })
            }

            val personalFutures = if (hasPersonalSession) {
                buildList {
                    add(
                        pool.submit(Callable {
                            "PERSONAL_FEED" to fetchFromPublicThreadsUrl(
                                url = "https://www.threads.com/",
                                fallbackAuthor = activeHandle?.let { "@$it" } ?: "@threads",
                                overrideCookie = sessionCookie,
                                sourceChannel = "PERSONAL_FEED"
                            )
                        })
                    )
                    add(
                        pool.submit(Callable {
                            "FOLLOWING" to fetchFromPublicThreadsUrl(
                                url = "https://www.threads.com/following",
                                fallbackAuthor = "@following",
                                overrideCookie = sessionCookie,
                                sourceChannel = "FOLLOWING"
                            )
                        })
                    )
                    if (activeHandle != null) {
                        add(
                            pool.submit(Callable {
                                "MY_PROFILE" to fetchFromPublicThreadsUrl(
                                    url = "https://www.threads.com/@$activeHandle",
                                    fallbackAuthor = "@$activeHandle",
                                    overrideCookie = sessionCookie,
                                    sourceChannel = "MY_PROFILE"
                                )
                            })
                        )
                    }
                }
            } else {
                emptyList()
            }

            val profileFutures = normalizedHandles.map { handle ->
                pool.submit(Callable {
                    val url = "https://www.threads.com/@$handle"
                    val channel = if (activeHandle != null && handle.equals(activeHandle, ignoreCase = true)) {
                        "MY_PROFILE"
                    } else {
                        "CURATED"
                    }
                    handle to fetchFromPublicThreadsUrl(
                        url = url,
                        fallbackAuthor = "@$handle",
                        overrideCookie = sessionCookie,
                        sourceChannel = channel
                    )
                })
            }
            val recentKeywords = if (!searchKeyword.isNullOrBlank()) {
                listOf(searchKeyword.trim(), "promo", "ai", "indonesia")
            } else {
                listOf("promo", "gratis", "ai", "indonesia")
            }.distinct()

            val tagFutures = (
                recentKeywords.map { tag ->
                    val encoded = URLEncoder.encode(tag, "UTF-8")
                    Triple(tag, "https://www.threads.com/search?q=$encoded&serp_type=default&filter=recent", tag == "ai")
                } + searchTags.map { tag ->
                    val encoded = URLEncoder.encode(tag, "UTF-8")
                    Triple(tag, "https://www.threads.com/search?q=$encoded&serp_type=tags", tag in setOf("ai", "gemini", "chatgpt"))
                }
            ).distinctBy { it.second }.map { (tag, url, isAiTag) ->
                pool.submit(Callable {
                    tag to fetchFromPublicThreadsUrl(
                        url = url,
                        fallbackAuthor = "@threads",
                        overrideCookie = sessionCookie,
                        sourceChannel = if (isAiTag) "AI_FEED" else "PUBLIC"
                    )
                })
            }

            val bingSocialQueries = if (!searchKeyword.isNullOrBlank()) {
                listOf(
                    Triple("site:threads.com OR site:x.com OR site:instagram.com $searchKeyword", false, "Sosial Web"),
                    Triple("site:threads.com OR site:x.com (AI OR Gemini OR ChatGPT OR Claude OR DeepSeek) $searchKeyword", true, "AI Sosial")
                )
            } else {
                listOf(
                    Triple("site:threads.com OR site:x.com OR site:instagram.com OR site:tiktok.com indonesia viral terbaru", false, "Sosial Web"),
                    Triple("site:threads.com OR site:x.com (AI OR Gemini OR ChatGPT OR Claude OR DeepSeek OR OpenAI) terbaru", true, "AI Sosial"),
                    Triple("site:threads.com promo gratis mall indonesia", false, "Indeks Threads")
                ) + when (focus) {
                    SyncFocus.FOOD -> listOf(Triple("site:threads.com OR site:instagram.com promo diskon makanan minuman indonesia", false, "Promo Makan"))
                    SyncFocus.CLAUDE_REFERRAL -> listOf(Triple("site:threads.com OR site:x.com \"claude.ai/referral\"", true, "Referral Claude"))
                    null -> emptyList()
                }
            }
            val bingFutures = bingSocialQueries.map { (q, forceAi, label) ->
                pool.submit(Callable {
                    label to fetchBingRssSocialPosts(q, forceAiChannel = forceAi)
                })
            }

            var personalCount = 0
            for (future in personalFutures) {
                val (_, res) = future.awaitWithin(deadline) ?: continue
                res.onSuccess { list ->
                    if (list.isNotEmpty()) {
                        list.forEach { collected[it.postId] = it }
                        personalCount += list.size
                    }
                }
            }

            var activeAccounts = 0
            var profilePostCount = 0
            for (future in profileFutures) {
                val (_, res) = future.awaitWithin(deadline) ?: continue
                res.onSuccess { list ->
                    if (list.isNotEmpty()) {
                        activeAccounts++
                        list.forEach { collected.putIfAbsent(it.postId, it) }
                        profilePostCount += list.size
                    }
                }
            }

            var tagPostCount = 0
            for (future in topicFutures) {
                val (_, res) = future.awaitWithin(deadline) ?: continue
                res.onSuccess { list ->
                    list.forEach { collected.putIfAbsent(it.postId, it) }
                    tagPostCount += list.size
                }
            }
            for (future in tagFutures) {
                val (_, res) = future.awaitWithin(deadline) ?: continue
                res.onSuccess { list ->
                    if (list.isNotEmpty()) {
                        list.forEach { collected.putIfAbsent(it.postId, it) }
                        tagPostCount += list.size
                    }
                }
            }

            var socialBingCount = 0
            for (future in bingFutures) {
                val (_, posts) = future.awaitWithin(deadline) ?: continue
                if (posts.isNotEmpty()) {
                    posts.forEach { collected.putIfAbsent(it.postId, it) }
                    socialBingCount += posts.size
                }
            }

            if (personalCount > 0) {
                notes.add("Threads-ku ($personalCount post)")
            }
            if (profilePostCount > 0) {
                notes.add("$activeAccounts akun ($profilePostCount post)")
            }
            if (tagPostCount > 0) {
                notes.add("Tag publik ($tagPostCount post)")
            }
            if (socialBingCount > 0) {
                notes.add("Sosial & AI Web ($socialBingCount post)")
            }
            if (personalCount == 0 && profilePostCount == 0 && tagPostCount == 0 && socialBingCount == 0) {
                notes.add("Threads & media sosial belum merespons postingan")
            }
        } finally {
            pool.shutdownNow()
        }

        if (collected.isEmpty()) {
            val reason = if (notes.isNotEmpty()) {
                "Belum ada postingan Threads publik yang berhasil diambil (${notes.joinToString("; ")}). Pastikan koneksi lancar atau tempel link Threads di + Ringkas."
            } else {
                "Tidak ada postingan Threads publik yang ditemukan saat ini."
            }
            return Result.failure(IllegalStateException(reason))
        }

        val deduplicated = deduplicatePosts(collected.values.toList())

        return Result.success(
            ScrapeResult(
                posts = deduplicated,
                diagnosticMessage = notes.joinToString(" · ").ifEmpty { "${deduplicated.size} postingan Threads" }
            )
        )
    }

    fun fetchSinglePublicPostUrl(url: String): Result<List<RawThreadPost>> {
        if (!ThreadsSessionGuard.isThreadsUrl(url)) {
            return Result.failure(IllegalArgumentException("Tautan ini bukan dari Threads."))
        }
        if (!isNetworkAvailable()) {
            return Result.failure(
                IllegalStateException("Koneksi internet tidak tersedia untuk mengambil tautan Threads.")
            )
        }
        val normalized = normalizeThreadsUrl(url)
        return fetchFromPublicThreadsUrl(normalized, fallbackAuthor = extractAuthorFromThreadsUrl(normalized))
    }

    private fun normalizeHandleInput(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.contains("threads.net/") || trimmed.contains("threads.com/")) {
            val match = Regex("threads\\.(?:net|com)/@([A-Za-z0-9._]+)").find(trimmed)
            return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        }
        return trimmed.removePrefix("@").trim().takeIf { it.isNotBlank() }
    }

    private fun fetchBingRssSocialPosts(query: String, forceAiChannel: Boolean = false): List<RawThreadPost> {
        return try {
            val url = "https://www.bing.com/search?q=${URLEncoder.encode(query, "UTF-8")}&format=rss"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val xml = resp.body?.string().orEmpty()
                if (xml.isBlank()) return emptyList()

                val doc = Jsoup.parse(xml, "", Parser.xmlParser())
                val items = doc.select("item")
                buildList {
                    for (el in items) {
                        val link = el.selectFirst("link")?.text()?.trim().orEmpty()
                        if (!isSocialMediaUrl(link)) continue
                        val title = Jsoup.parse(el.selectFirst("title")?.text().orEmpty()).text().trim()
                        val desc = Jsoup.parse(el.selectFirst("description")?.text().orEmpty()).text().trim()
                        val pubDateRaw = el.selectFirst("pubDate")?.text()?.trim().orEmpty()
                        val combined = listOf(title, desc)
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString(" — ")
                            .trim()
                        if (combined.length < 18) continue

                        val millis = parseRfcDateToMillis(pubDateRaw).takeIf { it > 0L } ?: System.currentTimeMillis()
                        val platformLabel = detectSocialPlatformName(link)
                        val isAiPost = forceAiChannel || MallHuntConstants.isAiTopicText(combined)
                        add(
                            RawThreadPost(
                                postId = "soc_${link.substringBefore('?').hashCode().toUInt()}",
                                author = extractAuthorFromSocialUrl(link),
                                text = combined,
                                postUrl = link,
                                publishedAtIso = MallHuntConstants.currentWibDateIso(millis),
                                sourceMethod = "$platformLabel (Media Sosial)",
                                takenAtMillis = millis,
                                sourceChannel = if (isAiPost) "AI_FEED" else "SOCIAL_FEED"
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Bing RSS social query failed: ${e.message}")
            emptyList()
        }
    }

    private fun isSocialMediaUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        if (!lower.startsWith("http")) return false
        return lower.contains("threads.net/") ||
            lower.contains("threads.com/") ||
            lower.contains("x.com/") ||
            lower.contains("twitter.com/") ||
            lower.contains("instagram.com/") ||
            lower.contains("tiktok.com/")
    }

    private fun detectSocialPlatformName(url: String): String {
        val lower = url.lowercase(Locale.ROOT)
        return when {
            lower.contains("threads.net/") || lower.contains("threads.com/") -> "Threads"
            lower.contains("x.com/") || lower.contains("twitter.com/") -> "X (Twitter)"
            lower.contains("instagram.com/") -> "Instagram"
            lower.contains("tiktok.com/") -> "TikTok"
            else -> "Media Sosial"
        }
    }

    private fun extractAuthorFromSocialUrl(url: String): String {
        Regex("threads\\.(?:net|com)/@([A-Za-z0-9._]+)").find(url)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }?.let { return "@$it" }
        Regex("(?:x|twitter)\\.com/([A-Za-z0-9_]+)").find(url)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() && it !in setOf("search", "hashtag", "i", "explore") }
            ?.let { return "@$it" }
        Regex("tiktok\\.com/@([A-Za-z0-9._]+)").find(url)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }?.let { return "@$it" }
        Regex("instagram\\.com/([A-Za-z0-9._]+)").find(url)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() && it !in setOf("p", "reel", "reels", "explore", "stories") }
            ?.let { return "@$it" }
        return "@${detectSocialPlatformName(url).lowercase(Locale.ROOT).replace(" ", "")}"
    }

    private fun extractAuthorFromThreadsUrl(url: String): String = extractAuthorFromSocialUrl(url)

    private fun parseRfcDateToMillis(raw: String): Long {
        if (raw.isBlank()) return 0L
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss z"
        )
        for (pattern in formats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(raw)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    private fun isLocalBridge(url: String): Boolean =
        Regex("^http://(localhost|127\\.0\\.0\\.1|10\\.0\\.2\\.2)(:\\d+)?(/.*)?$").matches(url)

    private fun fetchFromScraperBridge(bridgeUrl: String, query: String?): Result<List<RawThreadPost>> {
        return try {
            val targetUrl = if (!query.isNullOrBlank() && !bridgeUrl.contains("q=")) {
                val sep = if (bridgeUrl.contains("?")) "&" else "?"
                "$bridgeUrl${sep}q=${URLEncoder.encode(query, "UTF-8")}"
            } else {
                bridgeUrl
            }

            val req = Request.Builder()
                .url(targetUrl)
                .header("Accept", "application/json")
                .build()

            executeWithRetry(req).use { resp ->
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("HTTP ${resp.code}"))
                }
                // Batasi 2 MB: bridge milik orang lain tidak boleh membuat aplikasi kehabisan memori.
                val raw = resp.peekBody(MAX_BRIDGE_BYTES).string().trim()
                if (raw.isEmpty()) return Result.success(emptyList())

                val jsonArray = when {
                    raw.startsWith("[") -> JSONArray(raw)
                    raw.startsWith("{") -> {
                        val obj = JSONObject(raw)
                        obj.optJSONArray("items")
                            ?: obj.optJSONArray("data")
                            ?: obj.optJSONArray("posts")
                            ?: JSONArray()
                    }
                    else -> JSONArray()
                }

                val parsed = buildList {
                    for (i in 0 until jsonArray.length()) {
                        val item = jsonArray.optJSONObject(i) ?: continue
                        val text = item.optString("text")
                            .ifBlank { item.optString("caption") }
                            .ifBlank { item.optString("content") }
                            .trim()
                        if (text.isEmpty()) continue
                        val postUrl = item.optString("post_url")
                            .ifBlank { item.optString("permalink") }
                            .ifBlank { item.optString("url") }
                        val author = item.optString("author")
                            .ifBlank { item.optString("username") }
                            .ifBlank { "threads_user" }
                            .let { if (it.startsWith("@")) it else "@$it" }
                        val id = item.optString("post_id")
                            .ifBlank { item.optString("id") }
                            .ifBlank { postUrl.ifBlank { "bridge_${text.hashCode()}" } }
                        val publishedRaw = item.optString("published_at")
                            .ifBlank { item.optString("timestamp") }
                            .ifBlank { item.optString("taken_at") }
                        val takenAt = parseIso8601ToMillis(publishedRaw)
                        val images = buildList {
                            item.optJSONArray("images")?.let { arr ->
                                for (j in 0 until arr.length()) {
                                    arr.optString(j).trim().takeIf { it.startsWith("http") }?.let { add(it) }
                                }
                            }
                            item.optString("image_url").trim().takeIf { it.startsWith("http") }?.let { add(it) }
                        }.distinct()

                        add(
                            RawThreadPost(
                                postId = id,
                                author = author,
                                text = text,
                                postUrl = if (postUrl.isNotBlank()) normalizeThreadsUrl(postUrl) else postUrl,
                                publishedAtIso = if (takenAt > 0L) {
                                    MallHuntConstants.currentWibDateIso(takenAt)
                                } else {
                                    MallHuntConstants.currentWibDateIso()
                                },
                                sourceMethod = "threads-scraper",
                                takenAtMillis = takenAt,
                                likeCount = item.optInt("like_count", item.optInt("likes", 0)).coerceAtLeast(0),
                                replyCount = item.optInt("reply_count", item.optInt("replies", 0)).coerceAtLeast(0),
                                repostCount = item.optInt("repost_count", item.optInt("reposts", 0)).coerceAtLeast(0),
                                imageUrls = images,
                                videoUrl = item.optString("video_url").trim().takeIf { it.startsWith("http") },
                                sourceChannel = if (MallHuntConstants.isAiTopicText(text)) "AI_FEED" else "PUBLIC"
                            )
                        )
                    }
                }
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Scraper bridge error", e)
            Result.failure(e)
        }
    }

    /**
     * Threads Graph API resmi: keyword_search. Butuh token akses Threads (izin threads_keyword_search).
     * Token dikirim lewat header Authorization, bukan di URL, agar tidak ikut tercatat di log.
     */
    private fun fetchFromOfficialThreadsApi(
        token: String,
        query: String,
        searchType: String
    ): Result<List<RawThreadPost>> {
        return try {
            val encodedQ = URLEncoder.encode(query, "UTF-8")
            val fields = "id,text,username,permalink,timestamp,media_type,media_url,thumbnail_url,shortcode"
            val url = "$THREADS_GRAPH_BASE/keyword_search?q=$encodedQ&search_type=$searchType&fields=$fields&limit=25"

            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
            executeWithRetry(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException(describeGraphError(resp.code, body)))
                }
                Result.success(parseOfficialApiPosts(body))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Official Threads API error: ${e.message}")
            Result.failure(e)
        }
    }

    internal fun parseOfficialApiPosts(body: String): List<RawThreadPost> {
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: JSONArray()
        return buildList {
            for (i in 0 until data.length()) {
                val d = data.optJSONObject(i) ?: continue
                val text = d.optString("text").trim()
                if (text.isEmpty()) continue
                val username = d.optString("username").trim()
                val shortcode = d.optString("shortcode").trim()
                val permalink = d.optString("permalink").trim().let { link ->
                    when {
                        link.isNotBlank() -> normalizeThreadsUrl(link)
                        username.isNotBlank() && shortcode.isNotBlank() -> "https://www.threads.com/@$username/post/$shortcode"
                        else -> ""
                    }
                }
                val takenAt = parseIso8601ToMillis(d.optString("timestamp"))
                val mediaType = d.optString("media_type").uppercase(Locale.ROOT)
                val mediaUrl = d.optString("media_url").trim().takeIf { it.startsWith("http") }
                val thumbUrl = d.optString("thumbnail_url").trim().takeIf { it.startsWith("http") }
                val images = when {
                    mediaType == "IMAGE" && mediaUrl != null -> listOf(mediaUrl)
                    thumbUrl != null -> listOf(thumbUrl)
                    else -> emptyList()
                }
                add(
                    RawThreadPost(
                        postId = d.optString("id").ifBlank { "api_${permalink.hashCode().toUInt()}" },
                        author = if (username.isNotEmpty()) "@$username" else "@threads",
                        text = text,
                        postUrl = permalink,
                        publishedAtIso = if (takenAt > 0L) {
                            MallHuntConstants.currentWibDateIso(takenAt)
                        } else {
                            d.optString("timestamp").take(10)
                        },
                        sourceMethod = "Threads Graph API",
                        takenAtMillis = takenAt,
                        imageUrls = images,
                        videoUrl = if (mediaType == "VIDEO") mediaUrl else null,
                        sourceChannel = if (MallHuntConstants.isAiTopicText(text)) "AI_FEED" else "PUBLIC"
                    )
                )
            }
        }
    }

    private fun describeGraphError(httpCode: Int, body: String): String {
        val err = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
        val code = err?.optInt("code", 0) ?: 0
        val message = err?.optString("message").orEmpty()
        return when {
            code == 190 || httpCode == 401 -> "token Threads API tidak valid atau kedaluwarsa, perbarui di Pengaturan"
            code == 10 || code == 200 || httpCode == 403 -> "token belum punya izin threads_keyword_search"
            code == 4 || code == 17 || code == 613 || httpCode == 429 -> "batas pemakaian Threads API tercapai, coba lagi nanti"
            message.isNotBlank() -> message.take(120)
            else -> "HTTP $httpCode"
        }
    }

    internal fun normalizeThreadsUrl(url: String): String {
        return url.trim()
            .replace("https://www.threads.net/", "https://www.threads.com/")
            .replace("https://threads.net/", "https://www.threads.com/")
            .replace("https://threads.com/", "https://www.threads.com/")
            .replace("http://", "https://")
    }

    /** Parse "2026-12-19T10:15:30+0000", "...Z", "...+07:00", atau detik/milidetik Unix. */
    internal fun parseIso8601ToMillis(raw: String?): Long {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return 0L
        value.toLongOrNull()?.let { num ->
            return when {
                num > 100_000_000_000L -> num // milidetik
                num > 1_000_000_000L -> num * 1000L // detik
                else -> 0L
            }
        }
        val normalized = value
            .replace(Regex("\\.\\d+"), "")
            .replace(Regex("Z$"), "+0000")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mmZ", "yyyy-MM-dd HH:mm:ssZ")
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(normalized)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return MallHuntConstants.parseIsoDateToWibStartMillis(value) ?: 0L
    }

    private fun fetchFromPublicThreadsUrl(
        url: String,
        fallbackAuthor: String,
        overrideCookie: String? = null,
        sourceChannel: String = "PUBLIC"
    ): Result<List<RawThreadPost>> {
        return try {
            val sessionCookie = getThreadsSessionCookie(overrideCookie)
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8")
                .header("Cache-Control", "no-cache, no-store, must-revalidate")
                .header("Pragma", "no-cache")
                .header("Sec-Fetch-Dest", "document")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-Site", "none")

            if (!sessionCookie.isNullOrBlank()) {
                reqBuilder.header("Cookie", sessionCookie)
            }

            executeWithRetry(reqBuilder.build()).use { resp ->
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("Threads HTTP ${resp.code}"))
                }
                if (resp.request.url.encodedPath.contains("/login")) {
                    return Result.failure(IllegalStateException("Halaman meminta login"))
                }
                val html = resp.body?.string().orEmpty()
                if (html.isBlank()) {
                    return Result.failure(IllegalStateException("Respons halaman Threads kosong"))
                }

                val extracted = mutableListOf<RawThreadPost>()

                // 1. Lightweight scan of <script type="application/json"> blocks without full DOM heap overhead
                val scriptOpenMarker = "<script type=\"application/json\""
                var searchFrom = 0
                while (true) {
                    val tagStart = html.indexOf(scriptOpenMarker, startIndex = searchFrom)
                    if (tagStart < 0) break
                    val contentStart = html.indexOf('>', startIndex = tagStart)
                    if (contentStart < 0) break
                    val tagEnd = html.indexOf("</script>", startIndex = contentStart + 1)
                    if (tagEnd < 0) break
                    searchFrom = tagEnd + 9
                    val data = html.substring(contentStart + 1, tagEnd)
                    if (data.contains("text_post_app_info") || data.contains("\"caption\"")) {
                        extractThreadsNodesFromJsonString(data, fallbackAuthor, url, sourceChannel, extracted)
                    }
                }

                // 2. Fallback to OpenGraph meta tags on single public post pages (parse only <head> when possible)
                if (extracted.isEmpty()) {
                    val headSlice = html.substringBefore("</head>", missingDelimiterValue = html.take(32_768))
                    val doc = Jsoup.parse(headSlice)
                    val ogDesc = doc.select("meta[property=og:description]").attr("content").trim()
                    val ogTitle = doc.select("meta[property=og:title]").attr("content").trim()
                    val ogImages = doc.select("meta[property=og:image]")
                        .mapNotNull { it.attr("content").trim().takeIf { u -> u.startsWith("http") } }
                        .distinct()
                    val ogVideo = doc.select("meta[property=og:video:secure_url], meta[property=og:video]")
                        .firstOrNull()?.attr("content")?.trim()?.takeIf { it.startsWith("http") }

                    if (ogDesc.length >= 15 &&
                        !ogDesc.contains("Join Threads", ignoreCase = true) &&
                        !ogDesc.contains("Log in", ignoreCase = true)
                    ) {
                        val author = ogTitle.substringBefore(" (").trim()
                            .let { if (it.startsWith("@")) it else fallbackAuthor.ifBlank { "@threads" } }
                        extracted.add(
                            RawThreadPost(
                                postId = "og_${url.substringBefore('?').hashCode()}",
                                author = author,
                                text = ogDesc,
                                postUrl = url,
                                publishedAtIso = MallHuntConstants.currentWibDateIso(),
                                sourceMethod = "Threads Public Web",
                                takenAtMillis = System.currentTimeMillis(),
                                imageUrls = ogImages,
                                videoUrl = ogVideo,
                                sourceChannel = sourceChannel
                            )
                        )
                    }
                }

                if (extracted.isEmpty()) {
                    Result.failure(
                        IllegalStateException("Halaman Threads tidak memuat postingan publik tanpa login.")
                    )
                } else {
                    Result.success(deduplicatePosts(extracted))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Public Threads fetch failed for $url", e)
            Result.failure(e)
        }
    }

    private fun extractThreadsNodesFromJsonString(
        rawJson: String,
        fallbackAuthor: String,
        pageUrl: String,
        sourceChannel: String,
        out: MutableList<RawThreadPost>
    ) {
        try {
            val root = JSONObject(rawJson)
            walkJson(root, fallbackAuthor, pageUrl, sourceChannel, out, depth = 0)
        } catch (_: Throwable) {
            // Ignore malformed or oversized chunk
        }
    }

    private fun walkJson(
        node: Any?,
        fallbackAuthor: String,
        pageUrl: String,
        sourceChannel: String,
        out: MutableList<RawThreadPost>,
        depth: Int
    ) {
        if (depth > 48) return
        when (node) {
            is JSONObject -> {
                // Capture thread chain replies when thread_items[] exists
                val threadItems = node.optJSONArray("thread_items")
                if (threadItems != null && threadItems.length() > 1) {
                    val firstPostObj = threadItems.optJSONObject(0)?.optJSONObject("post")
                    val secondPostObj = threadItems.optJSONObject(1)?.optJSONObject("post")
                    val replyCaption = secondPostObj?.optJSONObject("caption")?.optString("text")?.trim()
                    if (firstPostObj != null && !replyCaption.isNullOrBlank()) {
                        firstPostObj.put("_attached_reply_note", replyCaption.take(180))
                        // Banyak orang menaruh link referral di balasan pertama, bukan di postingan utamanya.
                        val replyLinks = ClaudeReferral.links(secondPostObj.toString())
                        if (replyLinks.isNotEmpty()) firstPostObj.put("_attached_reply_links", replyLinks.joinToString(" "))
                    }
                }

                val captionText = node.optJSONObject("caption")?.optString("text")?.trim().orEmpty()
                if (captionText.length >= 12) {
                    val code = node.optString("code").trim()
                    val pk = node.optString("pk").ifBlank { node.optString("id") }.trim()
                    val userObj = node.optJSONObject("user")
                    val username = userObj?.optString("username")?.trim()
                        .orEmpty()
                        .ifEmpty { fallbackAuthor.removePrefix("@") }
                    val avatarUrl = userObj?.optString("profile_pic_url")?.trim()?.takeIf { it.startsWith("http") }
                    val verified = userObj?.optBoolean("is_verified", false) ?: false
                    val takenAtSec = node.optLong("taken_at", 0L)
                    val takenAtMs = if (takenAtSec > 0L) takenAtSec * 1000L else 0L
                    val dateIso = if (takenAtMs > 0L) {
                        MallHuntConstants.currentWibDateIso(takenAtMs)
                    } else {
                        MallHuntConstants.currentWibDateIso()
                    }
                    val permalink = if (username.isNotEmpty() && code.isNotEmpty()) {
                        "https://www.threads.com/@$username/post/$code"
                    } else {
                        pageUrl
                    }

                    val likeCount = node.optInt("like_count", 0).coerceAtLeast(0)
                    val infoObj = node.optJSONObject("text_post_app_info")
                    val replyCount = infoObj?.optInt("direct_reply_count", 0)?.coerceAtLeast(0) ?: 0
                    val repostCount = infoObj?.optInt("repost_count", 0)?.coerceAtLeast(0) ?: 0
                    val attachedReply = node.optString("_attached_reply_note").trim().takeIf { it.isNotBlank() }

                    val (images, video) = extractMediaFromPostNode(node)

                    // Teks postingan sering memotong link; alamat utuhnya ada di bagian lain node ini.
                    val missingReferrals = if (ClaudeReferral.mentionsClaude("$captionText ${attachedReply.orEmpty()}")) {
                        ClaudeReferral.links(node.toString()) - ClaudeReferral.links(captionText).toSet()
                    } else {
                        emptyList()
                    }
                    val fullText = (listOf(captionText) + missingReferrals).joinToString("\n")

                    out.add(
                        RawThreadPost(
                            postId = pk.ifEmpty { code.ifEmpty { "th_${captionText.hashCode()}" } },
                            author = if (username.isNotEmpty()) "@$username" else "@threads",
                            text = fullText,
                            postUrl = permalink,
                            publishedAtIso = dateIso,
                            sourceMethod = if (sourceChannel == "PERSONAL_FEED" || sourceChannel == "MY_PROFILE" || sourceChannel == "FOLLOWING") {
                                "Threads-ku ($sourceChannel)"
                            } else {
                                "Threads Public JSON"
                            },
                            takenAtMillis = takenAtMs,
                            likeCount = likeCount,
                            replyCount = replyCount,
                            repostCount = repostCount,
                            imageUrls = images,
                            videoUrl = video,
                            authorAvatarUrl = avatarUrl,
                            isAuthorVerified = verified,
                            sourceChannel = sourceChannel,
                            authorReplyNote = attachedReply
                        )
                    )
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    walkJson(node.opt(keys.next()), fallbackAuthor, pageUrl, sourceChannel, out, depth + 1)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    walkJson(node.opt(i), fallbackAuthor, pageUrl, sourceChannel, out, depth + 1)
                }
            }
        }
    }

    /**
     * Multi-layer deduplication:
     * 1) Canonical postUrl without query params
     * 2) Normalized caption fingerprint (ignoring @mentions, #hashtags, emojis, punctuation)
     * 3) Cross-account repost similarity (Jaccard >= 0.72) or identical first image filename
     */
    internal fun deduplicatePosts(posts: List<RawThreadPost>): List<RawThreadPost> {
        if (posts.isEmpty()) return emptyList()

        fun qualityScore(p: RawThreadPost): Int {
            val channelBonus = if (p.sourceChannel in setOf("PERSONAL_FEED", "MY_PROFILE", "FOLLOWING")) 500 else 0
            return channelBonus + p.likeCount + p.imageUrls.size * 15 + (if (p.videoUrl != null) 25 else 0) + (if (p.authorAvatarUrl != null) 5 else 0)
        }

        fun imageKey(p: RawThreadPost): String? {
            val first = p.imageUrls.firstOrNull() ?: return null
            return first.substringBefore('?').substringAfterLast('/').takeIf { it.length >= 8 }
        }

        val uniqueByUrl = posts
            .groupBy { it.postUrl.substringBefore('?').ifBlank { it.postId } }
            .values
            .map { grp -> grp.maxByOrNull(::qualityScore) ?: grp.first() }
            .sortedByDescending(::qualityScore)

        return NewstCore.viaRust(
            native = { rustDropReposts(uniqueByUrl, uniqueByUrl.map(::imageKey)) },
            kotlin = { kotlinDropReposts(uniqueByUrl, uniqueByUrl.map(::imageKey)) }
        )
    }

    internal fun rustDropReposts(posts: List<RawThreadPost>, imageKeys: List<String?>): List<RawThreadPost> {
        val authors = mutableListOf<String>()
        val authorIds = IntArray(posts.size) { i ->
            val author = posts[i].author
            val known = authors.indexOfFirst { it.equals(author, ignoreCase = true) }
            if (known >= 0) known else authors.size.also { authors.add(author) }
        }
        val images = HashMap<String, Int>()
        val imageIds = IntArray(posts.size) { i -> imageKeys[i]?.let { key -> images.getOrPut(key) { images.size } } ?: -1 }
        // Sama dengan ClaudeReferral.sameReferral: nomor sama = kumpulan kode sama, -1 = bukan referral.
        val referrals = HashMap<Set<String>, Int>()
        val referralIds = IntArray(posts.size) { i ->
            val links = ClaudeReferral.links(posts[i].text).toSet()
            if (links.isEmpty()) -1 else referrals.getOrPut(links) { referrals.size }
        }
        val texts = Array(posts.size) { posts[it].text }
        val kept = NewstCore.nativeDedupPosts(texts, authorIds, imageIds, referralIds) ?: error("null")
        return kept.map { posts[it] }
    }

    /** Implementasi Kotlin (cadangan & acuan uji kesetaraan untuk versi Rust). */
    internal fun kotlinDropReposts(posts: List<RawThreadPost>, imageKeys: List<String?>): List<RawThreadPost> {
        val accepted = mutableListOf<Triple<RawThreadPost, Set<String>, String?>>()

        for ((index, candidate) in posts.withIndex()) {
            val imgKey = imageKeys[index]
            val tokens = TextCore.normalizeTokens(candidate.text)
            val isDuplicate = accepted.any { (existing, existingTokens, existingImgKey) ->
                val sameReferral = ClaudeReferral.sameReferral(existing.text, candidate.text)
                if (sameReferral != null) {
                    sameReferral
                } else if (tokens.isEmpty() || existingTokens.isEmpty()) {
                    imgKey != null && imgKey == existingImgKey
                } else {
                    val intersection = tokens.intersect(existingTokens).size
                    val union = tokens.union(existingTokens).size
                    val jaccard = if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
                    val sameAuthor = existing.author.equals(candidate.author, ignoreCase = true)
                    val threshold = if (sameAuthor) 0.72 else 0.82
                    val sameImageAndRelated = imgKey != null && imgKey == existingImgKey &&
                        (sameAuthor && jaccard >= 0.50 || jaccard >= 0.72)
                    jaccard >= threshold || sameImageAndRelated
                }
            }
            if (!isDuplicate) {
                accepted.add(Triple(candidate, tokens, imgKey))
            }
        }
        return accepted.map { it.first }
    }

    private fun extractMediaFromPostNode(node: JSONObject): Pair<List<String>, String?> {
        val images = linkedSetOf<String>()
        var videoUrl: String? = null

        fun addBestCandidateImage(obj: JSONObject?) {
            val candidates = obj?.optJSONObject("image_versions2")?.optJSONArray("candidates") ?: return
            var bestUrl: String? = null
            var bestWidth = -1
            for (i in 0 until candidates.length()) {
                val c = candidates.optJSONObject(i) ?: continue
                val url = c.optString("url").trim()
                if (!url.startsWith("http")) continue
                val w = c.optInt("width", 0)
                if (bestUrl == null || w > bestWidth) {
                    bestUrl = url
                    bestWidth = w
                }
            }
            if (bestUrl != null) images.add(bestUrl)
        }

        fun pickVideoUrl(obj: JSONObject?): String? {
            val videos = obj?.optJSONArray("video_versions") ?: return null
            var bestUrl: String? = null
            var bestWidth = -1
            for (i in 0 until videos.length()) {
                val v = videos.optJSONObject(i) ?: continue
                val url = v.optString("url").trim()
                if (!url.startsWith("http")) continue
                val w = v.optInt("width", 0)
                if (bestUrl == null || w > bestWidth) {
                    bestUrl = url
                    bestWidth = w
                }
            }
            return bestUrl
        }

        addBestCandidateImage(node)
        videoUrl = pickVideoUrl(node)

        val carousel = node.optJSONArray("carousel_media")
        if (carousel != null) {
            for (i in 0 until carousel.length()) {
                val item = carousel.optJSONObject(i) ?: continue
                addBestCandidateImage(item)
                if (videoUrl == null) {
                    videoUrl = pickVideoUrl(item)
                }
            }
        }

        return images.toList() to videoUrl
    }
}
