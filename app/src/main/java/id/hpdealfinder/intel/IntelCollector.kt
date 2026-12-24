package id.hpdealfinder.intel

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.discovery.SmartCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "IntelCollector"
const val INTEL_USER_AGENT = "MallHuntAI/1.1 (Android; +https://github.com/richgamerpro1-web/Newst)"
private const val ROBOTS_TOKEN = "MallHuntAI"
private const val MAX_CONCURRENT_SOURCES = 3
private const val MIN_GAP_PER_HOST_MS = 1_000L
private const val ROBOTS_TTL_MS = 24L * 3_600_000L
private const val EVENT_LOOKBACK_MS = 72L * 3_600_000L
private const val MAX_BACKOFF_MS = 24L * 3_600_000L
private const val BASE_BACKOFF_MS = 15L * 60_000L
private const val REDDIT_MAX_PAGES = 2
private const val LOCAL_DEAL_KEEP_DAYS = 60L

data class SyncSummary(
    val checked: Int,
    val newArticles: Int,
    val updatedArticles: Int,
    val notModified: Int,
    val errors: Int,
    val skipped: Int
) {
    val message: String
        get() = "$checked sumber dicek · $newArticles baru · $updatedArticles diperbarui · " +
            "$notModified tidak berubah · $errors gagal"
}

private sealed interface FetchResult {
    data class Items(val items: List<ParsedItem>, val etag: String?, val lastModified: String?) : FetchResult
    data object NotModified : FetchResult
    data class Failed(val message: String, val permanent: Boolean = false, val retryAtMillis: Long? = null) : FetchResult
    data class Skipped(val outcome: SyncOutcome, val message: String) : FetchResult
}

/**
 * Mesin koleksi Radar Global yang berjalan di HP:
 *  - hanya mengambil sumber yang sudah jatuh tempo (jadwal per sumber), maksimal 3 bersamaan,
 *    minimal 1 detik antar request ke host yang sama;
 *  - request kondisional ETag / Last-Modified (304 = tidak diunduh ulang);
 *  - menghormati robots.txt untuk feed situs web;
 *  - backoff eksponensial saat gagal / kena batas;
 *  - dedup URL kanonik + pengelompokan event lintas sumber;
 *  - mencatat log setiap sumber.
 */
class IntelCollector(
    context: Context,
    private val db: IntelDatabase = IntelDatabase.getInstance(context),
    private val settingsRepo: IntelSettingsRepository = IntelSettingsRepository(context.applicationContext),
    /** RSS resmi mall dan berita Indonesia untuk feed utama, dari `assets/smartfeed/sources.json`. */
    private val localSources: suspend () -> List<IntelSource> = { LocalSources.of(SmartCatalog.get(context)) }
) {
    private val dao = db.dao()

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val hostLocks = ConcurrentHashMap<String, Mutex>()
    private val hostLastRequest = ConcurrentHashMap<String, Long>()
    private val ingestLock = Mutex()
    private var redditToken: Pair<String, Long>? = null
    @Volatile private var githubBlockedUntil = 0L

    suspend fun ensureBuiltInSources() {
        dao.insertSourcesIgnore(BuiltInSources.ALL)
        syncLocalSources()
        syncRedditAvailability(settingsRepo.snapshot().redditClientId.isNotBlank(), allowEnable = false)
    }

    /** Katalog adalah acuan untuk alamat feed; aktif/nonaktif dan jadwal tetap milik pengguna. */
    private suspend fun syncLocalSources() {
        val wanted = localSources()
        dao.insertSourcesIgnore(wanted)
        dao.deleteRetiredLocalSources(wanted.map { it.id })
        val stored = dao.allSources().associateBy { it.id }
        wanted.forEach { source ->
            val current = stored[source.id] ?: return@forEach
            if (current.url != source.url || current.category != source.category) {
                dao.updateSource(
                    current.copy(url = source.url, name = source.name, category = source.category, etag = null, lastModified = null, nextAllowedMillis = 0L)
                )
            }
        }
    }

    /**
     * Reddit hanya bisa lewat Data API resmi dengan Client ID. Tanpa itu, sumber Reddit bawaan
     * dimatikan otomatis (bukan dianggap error); begitu Client ID diisi, otomatis dinyalakan lagi.
     */
    suspend fun syncRedditAvailability(hasClientId: Boolean, allowEnable: Boolean) {
        dao.allSources()
            .filter { it.isBuiltIn && it.type == SourceType.REDDIT.name }
            .forEach { source ->
                if (!hasClientId && (source.enabled || source.status == SourceStatus.NEEDS_CREDENTIAL.name)) {
                    dao.updateSource(source.copy(enabled = false, status = SourceStatus.DISABLED.name, lastError = null))
                } else if (allowEnable && hasClientId && !source.enabled && source.status == SourceStatus.DISABLED.name && source.lastSuccessMillis == 0L) {
                    dao.updateSource(source.copy(enabled = true, status = SourceStatus.PENDING.name, nextAllowedMillis = 0L))
                }
            }
    }

    /**
     * Sinkronkan sumber yang jatuh tempo (atau semua bila [force]). Radar Global dan feed utama ([localOnly]) berjalan
     * terpisah, supaya sumber yang sama tidak diambil dua kali saat aplikasi dibuka. [maxAgeMinutes] memperpendek jadwalnya.
     */
    suspend fun syncDue(
        trigger: String,
        force: Boolean = false,
        localOnly: Boolean = false,
        maxAgeMinutes: Int? = null
    ): SyncSummary = withContext(Dispatchers.IO) {
        ensureBuiltInSources()
        val settings = settingsRepo.snapshot()
        val now = System.currentTimeMillis()
        val sources = dao.enabledSources().filter { IntelCategory.fromName(it.category).isLocal == localOnly }.filter { source ->
            force || (now >= source.nextAllowedMillis &&
                now - source.lastAttemptMillis >= minOf(source.intervalMinutes, maxAgeMinutes ?: Int.MAX_VALUE) * 60_000L)
        }
        syncSources(sources, settings, trigger)
    }

    /** Uji/segarkan satu sumber (tombol "Tes" di menu Sumber). */
    suspend fun syncOne(sourceId: String, trigger: String = "TEST"): SyncSummary = withContext(Dispatchers.IO) {
        val source = dao.getSource(sourceId) ?: return@withContext SyncSummary(0, 0, 0, 0, 1, 0)
        syncSources(listOf(source.copy(etag = null, lastModified = null)), settingsRepo.snapshot(), trigger)
    }

    private suspend fun syncSources(sources: List<IntelSource>, settings: IntelSettings, trigger: String): SyncSummary {
        if (sources.isEmpty()) return SyncSummary(0, 0, 0, 0, 0, 0)
        val clusterConfig = ClusterConfig(titleThreshold = settings.dedupThreshold.toDouble())
        val now = System.currentTimeMillis()
        val recent = dao.recentEvents(now - EVENT_LOOKBACK_MS, 1_500).map { event -> event to eventSignature(event) }
        val semaphore = Semaphore(MAX_CONCURRENT_SOURCES)

        // coroutineScope menunggu semua sumber selesai (juga saat dibatalkan) sebelum matcher ditutup.
        val results = EventMatcher(recent).use { candidates ->
            coroutineScope {
                sources.map { source ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit { syncSingle(source, settings, trigger, clusterConfig, candidates) }
                    }
                }.awaitAll()
            }
        }
        return SyncSummary(
            checked = results.size,
            newArticles = results.sumOf { it.newCount },
            updatedArticles = results.sumOf { it.updatedCount },
            notModified = results.count { it.outcome == SyncOutcome.NOT_MODIFIED.name },
            errors = results.count { it.outcome == SyncOutcome.ERROR.name },
            skipped = results.count {
                it.outcome == SyncOutcome.SKIPPED_ROBOTS.name || it.outcome == SyncOutcome.NEEDS_CREDENTIAL.name
            }
        )
    }

    private suspend fun syncSingle(
        source: IntelSource,
        settings: IntelSettings,
        trigger: String,
        clusterConfig: ClusterConfig,
        candidates: EventMatcher
    ): IntelSyncLog {
        val started = System.currentTimeMillis()
        val result = try {
            fetch(source, settings)
        } catch (e: Exception) {
            FetchResult.Failed(e.message ?: e.javaClass.simpleName)
        }

        var newCount = 0
        var updatedCount = 0
        var duplicateCount = 0
        val finished: Long
        val updatedSource: IntelSource
        val outcome: SyncOutcome
        var message: String? = null

        when (result) {
            is FetchResult.Items -> {
                val counts = ingestLock.withLock { ingest(source, result.items, settings, clusterConfig, candidates) }
                newCount = counts.first
                updatedCount = counts.second
                duplicateCount = counts.third
                finished = System.currentTimeMillis()
                outcome = SyncOutcome.OK
                message = "${result.items.size} item di sumber"
                updatedSource = source.copy(
                    status = SourceStatus.VERIFIED.name,
                    etag = result.etag,
                    lastModified = result.lastModified,
                    lastAttemptMillis = started,
                    lastSuccessMillis = finished,
                    lastError = null,
                    consecutiveFailures = 0,
                    nextAllowedMillis = 0L,
                    totalCollected = source.totalCollected + newCount
                )
            }
            FetchResult.NotModified -> {
                finished = System.currentTimeMillis()
                outcome = SyncOutcome.NOT_MODIFIED
                updatedSource = source.copy(
                    status = SourceStatus.VERIFIED.name,
                    lastAttemptMillis = started,
                    lastSuccessMillis = finished,
                    lastError = null,
                    consecutiveFailures = 0,
                    nextAllowedMillis = 0L
                )
            }
            is FetchResult.Skipped -> {
                finished = System.currentTimeMillis()
                outcome = result.outcome
                message = result.message
                updatedSource = source.copy(
                    status = if (result.outcome == SyncOutcome.NEEDS_CREDENTIAL) SourceStatus.NEEDS_CREDENTIAL.name else source.status,
                    lastAttemptMillis = started,
                    lastError = result.message
                )
            }
            is FetchResult.Failed -> {
                finished = System.currentTimeMillis()
                outcome = SyncOutcome.ERROR
                message = result.message
                val failures = source.consecutiveFailures + 1
                val backoff = (BASE_BACKOFF_MS shl (failures - 1).coerceAtMost(7)).coerceAtMost(MAX_BACKOFF_MS)
                updatedSource = source.copy(
                    status = if (result.permanent || failures >= 3) SourceStatus.FAILED.name else source.status,
                    lastAttemptMillis = started,
                    lastError = result.message.take(300),
                    consecutiveFailures = failures,
                    nextAllowedMillis = result.retryAtMillis ?: (finished + backoff)
                )
            }
        }

        // Simpan status sumber terbaru tanpa menimpa perubahan pengguna (aktif/nonaktif) di tengah sinkronisasi.
        val latest = dao.getSource(source.id)
        if (latest != null) {
            dao.updateSource(
                updatedSource.copy(
                    enabled = latest.enabled,
                    intervalMinutes = latest.intervalMinutes,
                    name = latest.name,
                    category = latest.category
                )
            )
        }
        val log = IntelSyncLog(
            sourceId = source.id,
            sourceName = source.name,
            trigger = trigger,
            startedMillis = started,
            finishedMillis = finished,
            outcome = outcome.name,
            newCount = newCount,
            updatedCount = updatedCount,
            duplicateCount = duplicateCount,
            message = message
        )
        // Sumber yang memang butuh kredensial tidak memenuhi log setiap kali.
        if (outcome != SyncOutcome.NEEDS_CREDENTIAL || source.status != SourceStatus.NEEDS_CREDENTIAL.name) {
            dao.insertLog(log)
        }
        return log
    }

    // ------------------------------------------------------------------ pengambilan

    private suspend fun fetch(source: IntelSource, settings: IntelSettings): FetchResult {
        return when (SourceType.fromName(source.type)) {
            SourceType.RSS -> fetchFeed(source)
            SourceType.GITHUB_RELEASES -> fetchGithubReleases(source, settings)
            SourceType.GITHUB_NEW_REPOS -> {
                val since = MallHuntConstants.wibDateIsoOffsetDays(-7)
                val q = URLEncoder.encode("created:>=$since ${source.url.trim()}", "UTF-8")
                fetchGithub(
                    source.copy(etag = null, lastModified = null),
                    settings,
                    "https://api.github.com/search/repositories?q=$q&sort=stars&order=desc&per_page=50"
                ) { ApiParsers.githubNewRepos(it) }
            }
            SourceType.GITHUB_ADVISORIES -> fetchGithub(
                source,
                settings,
                "https://api.github.com/advisories?per_page=50&type=${source.url.trim().ifBlank { "reviewed" }}"
            ) { ApiParsers.githubAdvisories(it) }
            SourceType.REDDIT -> fetchReddit(source, settings)
        }
    }

    private suspend fun fetchFeed(source: IntelSource): FetchResult {
        val url = source.url.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return FetchResult.Failed("URL harus diawali https://", permanent = true)
        }
        if (!isAllowedByRobots(url)) {
            return FetchResult.Skipped(SyncOutcome.SKIPPED_ROBOTS, "Dilarang oleh robots.txt situs ini")
        }
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", INTEL_USER_AGENT)
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5")
            .conditional(source)
            .build()
        return execute(request) { response, body ->
            val items = FeedParser.parse(body, response.request.url.toString())
            if (items.isEmpty() && !body.contains("<rss", true) && !body.contains("<feed", true) && !body.contains("<rdf", true)) {
                FetchResult.Failed("Respons bukan feed RSS/Atom", permanent = true)
            } else {
                FetchResult.Items(items, response.header("ETag"), response.header("Last-Modified"))
            }
        }
    }

    /**
     * Rilis GitHub lewat feed Atom publik resmi (github.com/pemilik/repo/releases.atom):
     * tanpa token dan tidak memakai kuota API. REST API hanya dipakai sebagai cadangan.
     */
    private suspend fun fetchGithubReleases(source: IntelSource, settings: IntelSettings): FetchResult {
        val repo = source.url.trim()
        val atomUrl = "https://github.com/$repo/releases.atom"
        if (settings.githubToken.isBlank() && isAllowedByRobots(atomUrl)) {
            val request = Request.Builder()
                .url(atomUrl)
                .header("User-Agent", INTEL_USER_AGENT)
                .header("Accept", "application/atom+xml, application/xml;q=0.9, */*;q=0.5")
                .conditional(source)
                .build()
            val result = execute(request) { response, body ->
                val items = FeedParser.parse(body, atomUrl).map { ApiParsers.githubAtomRelease(it, repo) }
                FetchResult.Items(items, response.header("ETag"), response.header("Last-Modified"))
            }
            if (result !is FetchResult.Failed) return result
        }
        return fetchGithub(
            source.copy(etag = null, lastModified = null),
            settings,
            "https://api.github.com/repos/$repo/releases?per_page=15"
        ) { ApiParsers.githubReleases(it, repo) }
    }

    private suspend fun fetchGithub(
        source: IntelSource,
        settings: IntelSettings,
        url: String,
        parse: (String) -> List<ParsedItem>
    ): FetchResult {
        val now = System.currentTimeMillis()
        if (now < githubBlockedUntil) {
            return FetchResult.Failed("Batas GitHub API tercapai", retryAtMillis = githubBlockedUntil)
        }
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", INTEL_USER_AGENT)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .conditional(source)
        if (settings.githubToken.isNotBlank()) builder.header("Authorization", "Bearer ${settings.githubToken}")
        return execute(builder.build()) { response, body ->
            FetchResult.Items(parse(body), response.header("ETag"), response.header("Last-Modified"))
        }
    }

    private suspend fun fetchReddit(source: IntelSource, settings: IntelSettings): FetchResult {
        if (settings.redditClientId.isBlank()) {
            return FetchResult.Skipped(
                SyncOutcome.NEEDS_CREDENTIAL,
                "Isi Client ID aplikasi Reddit (Data API) di Pengaturan Radar Global"
            )
        }
        val token = redditAccessToken(settings) ?: return FetchResult.Failed("Gagal login Reddit API (cek Client ID)")
        val sub = source.url.trim().removePrefix("r/").removePrefix("/r/")
        val all = mutableListOf<ParsedItem>()
        var after: String? = null
        for (page in 0 until REDDIT_MAX_PAGES) {
            val pageUrl = buildString {
                append("https://oauth.reddit.com/r/").append(sub).append("/top?t=day&limit=100&raw_json=1")
                if (after != null) append("&after=").append(after)
            }
            val request = Request.Builder()
                .url(pageUrl)
                .header("User-Agent", "android:id.hpdealfinder:1.1 (MallHunt AI)")
                .header("Authorization", "Bearer $token")
                .build()
            val result = execute(request) { response, body ->
                val (items, next) = ApiParsers.redditListing(body)
                after = next
                val remaining = response.header("X-Ratelimit-Remaining")?.toDoubleOrNull()
                if (remaining != null && remaining < 5) after = null
                FetchResult.Items(items, null, null)
            }
            when (result) {
                is FetchResult.Items -> all.addAll(result.items)
                else -> return if (all.isEmpty()) result else FetchResult.Items(all, null, null)
            }
            if (after == null) break
        }
        return FetchResult.Items(all, null, null)
    }

    private suspend fun redditAccessToken(settings: IntelSettings): String? {
        redditToken?.let { (token, expiry) -> if (System.currentTimeMillis() < expiry - 60_000L) return token }
        val request = Request.Builder()
            .url("https://www.reddit.com/api/v1/access_token")
            .header("User-Agent", "android:id.hpdealfinder:1.1 (MallHunt AI)")
            .header("Authorization", Credentials.basic(settings.redditClientId, ""))
            .post(
                FormBody.Builder()
                    .add("grant_type", "https://oauth.reddit.com/grants/installed_client")
                    .add("device_id", settings.redditDeviceId.ifBlank { "DO_NOT_TRACK_THIS_DEVICE" })
                    .build()
            )
            .build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                val token = json.optString("access_token").takeIf { it.isNotBlank() } ?: return@use null
                val expiresIn = json.optLong("expires_in", 3_600L)
                redditToken = token to (System.currentTimeMillis() + expiresIn * 1000L)
                token
            }
        }.getOrNull()
    }

    private fun Request.Builder.conditional(source: IntelSource): Request.Builder {
        source.etag?.takeIf { it.isNotBlank() }?.let { header("If-None-Match", it) }
        source.lastModified?.takeIf { it.isNotBlank() }?.let { header("If-Modified-Since", it) }
        return this
    }

    /** Request dengan jeda per host, penanganan 304/429/5xx, dan batas GitHub API. */
    private suspend fun execute(request: Request, onBody: (Response, String) -> FetchResult): FetchResult {
        val host = request.url.host
        val lock = hostLocks.getOrPut(host) { Mutex() }
        return lock.withLock {
            val wait = MIN_GAP_PER_HOST_MS - (System.currentTimeMillis() - (hostLastRequest[host] ?: 0L))
            if (wait > 0) delay(wait)
            hostLastRequest[host] = System.currentTimeMillis()
            http.newCall(request).execute().use { response ->
                val code = response.code
                when {
                    code == 304 -> FetchResult.NotModified
                    code == 404 || code == 410 -> FetchResult.Failed("Sumber tidak ditemukan (HTTP $code)", permanent = true)
                    code == 401 -> FetchResult.Failed("Butuh otorisasi (HTTP 401)", permanent = true)
                    (code == 403 || code == 429) && host == "api.github.com" &&
                        response.header("X-RateLimit-Remaining") == "0" -> {
                        val reset = response.header("X-RateLimit-Reset")?.toLongOrNull()?.times(1000L)
                            ?: (System.currentTimeMillis() + 3_600_000L)
                        githubBlockedUntil = reset
                        FetchResult.Failed("Batas GitHub API tercapai (isi token GitHub agar lebih longgar)", retryAtMillis = reset)
                    }
                    code == 429 -> {
                        val retryAfter = response.header("Retry-After")?.toLongOrNull()?.times(1000L) ?: 3_600_000L
                        FetchResult.Failed("Terlalu banyak permintaan (HTTP 429)", retryAtMillis = System.currentTimeMillis() + retryAfter)
                    }
                    !response.isSuccessful -> FetchResult.Failed("HTTP $code")
                    else -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) FetchResult.Failed("Respons kosong") else onBody(response, body)
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ robots.txt

    private suspend fun isAllowedByRobots(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        val path = (uri.rawPath ?: "/").ifEmpty { "/" } + (uri.rawQuery?.let { "?$it" } ?: "")
        val now = System.currentTimeMillis()
        var record = dao.getRobots(host)
        if (record == null || now - record.fetchedMillis > ROBOTS_TTL_MS) {
            val request = Request.Builder()
                .url("${uri.scheme ?: "https"}://$host/robots.txt")
                .header("User-Agent", INTEL_USER_AGENT)
                .build()
            record = runCatching {
                http.newCall(request).execute().use { response ->
                    val body = if (response.isSuccessful) response.body?.string().orEmpty().take(64_000) else ""
                    RobotsRecord(host = host, body = body, httpStatus = response.code, fetchedMillis = now)
                }
            }.getOrElse {
                // Jaringan gagal: jangan simpan, anggap diizinkan sekali ini (feed tetap diuji normal).
                return true
            }
            dao.upsertRobots(record)
        }
        return when {
            record.httpStatus in 200..299 -> RobotsParser.parse(record.body, ROBOTS_TOKEN).isAllowed(path)
            record.httpStatus in 500..599 -> false // RFC 9309: server error = anggap dilarang sementara
            else -> true // 4xx = tidak ada robots.txt
        }
    }

    // ------------------------------------------------------------------ penyimpanan & event

    private fun eventSignature(event: IntelEvent): EventSignature = EventClusterer.signatureOf(
        tokens = EventClusterer.splitKeys(event.titleTokens),
        entities = EventClusterer.splitKeys(event.entityKeys),
        publishedMillis = event.lastUpdatedMillis
    )

    /** @return (baru, diperbarui, duplikat URL) */
    private suspend fun ingest(
        source: IntelSource,
        items: List<ParsedItem>,
        settings: IntelSettings,
        config: ClusterConfig,
        candidates: EventMatcher
    ): Triple<Int, Int, Int> {
        val now = System.currentTimeMillis()
        val sourceCategory = IntelCategory.fromName(source.category)
        val keepDays = if (sourceCategory == IntelCategory.LOCAL_DEALS) LOCAL_DEAL_KEEP_DAYS else settings.retentionDays.toLong()
        val oldest = now - keepDays * MallHuntConstants.MILLIS_PER_DAY
        val reliability = Reliability.fromName(source.reliability)
        val isReddit = source.type == SourceType.REDDIT.name
        var newCount = 0
        var updatedCount = 0
        var duplicates = 0

        db.withTransaction {
            for (item in items) {
                val published = item.publishedMillis?.coerceAtMost(now) ?: now
                if (published < oldest) continue
                val canonical = UrlCanon.canonical(item.link)
                val id = UrlCanon.articleId(canonical)
                val existing = dao.getArticle(id)
                if (existing != null) {
                    val changed = existing.titleOriginal != item.title ||
                        (item.summary.isNotBlank() && existing.summaryOriginal != item.summary)
                    if (sourceCategory.isLocal) {
                        // updatedMillis = terakhir kali terlihat di feed resminya. Voucher yang diterbitkan ulang ikut maju tanggalnya.
                        dao.updateArticle(
                            existing.copy(
                                titleOriginal = item.title,
                                summaryOriginal = item.summary.ifBlank { existing.summaryOriginal },
                                imageUrl = item.imageUrl ?: existing.imageUrl,
                                publishedMillis = maxOf(existing.publishedMillis, item.publishedMillis?.coerceAtMost(now) ?: 0L),
                                updatedMillis = now
                            )
                        )
                        if (changed) updatedCount++ else duplicates++
                    } else if (changed) {
                        dao.updateArticle(
                            existing.copy(
                                titleOriginal = item.title,
                                summaryOriginal = item.summary.ifBlank { existing.summaryOriginal },
                                translationState = TranslationState.PENDING.name,
                                titleId = null,
                                summaryId = null,
                                updatedMillis = now
                            )
                        )
                        updatedCount++
                    } else {
                        duplicates++
                    }
                    continue
                }

                val category = if (isReddit) sourceCategory else TopicClassifier.refine(sourceCategory, item.title, item.summary)
                val signature = EventClusterer.signature(item.title, item.link, published, item.extraKeys)
                val match = candidates.find(signature, config)
                val eventId: String
                if (match >= 0) {
                    val (event, sig) = candidates[match]
                    val primary = dao.getArticle(event.primaryArticleId)
                    val becomesPrimary = primary == null || EventClusterer.isBetterPrimary(
                        reliability, item.summary.length, published,
                        Reliability.fromName(primary.reliability), primary.summaryOriginal.length, primary.publishedMillis
                    )
                    val mergedEntities = (sig.entities + signature.entities).take(60).toSet()
                    val updatedEvent = event.copy(
                        primaryArticleId = if (becomesPrimary) id else event.primaryArticleId,
                        category = if (becomesPrimary) category.name else event.category,
                        lastUpdatedMillis = maxOf(event.lastUpdatedMillis, published),
                        sourceCount = event.sourceCount + 1,
                        titleTokens = if (becomesPrimary) signature.tokens.joinToString(" ") else event.titleTokens,
                        entityKeys = mergedEntities.joinToString(" ")
                    )
                    eventId = event.id
                    dao.upsertEvent(updatedEvent)
                    candidates.replace(match, updatedEvent, eventSignature(updatedEvent))
                } else {
                    val newEvent = IntelEvent(
                        id = "e_" + id.removePrefix("a_"),
                        category = category.name,
                        primaryArticleId = id,
                        firstSeenMillis = published,
                        lastUpdatedMillis = published,
                        sourceCount = 1,
                        titleTokens = signature.tokens.joinToString(" "),
                        entityKeys = signature.entities.joinToString(" ")
                    )
                    eventId = newEvent.id
                    dao.upsertEvent(newEvent)
                    candidates.addFirst(newEvent, eventSignature(newEvent))
                }

                val isIndonesian = sourceCategory.isLocal || looksIndonesian("${item.title} ${item.summary}")
                val inserted = dao.insertArticle(
                    IntelArticle(
                        id = id,
                        sourceId = source.id,
                        sourceName = source.name,
                        category = category.name,
                        reliability = reliability.name,
                        url = item.link,
                        canonicalUrl = canonical,
                        titleOriginal = item.title,
                        summaryOriginal = item.summary,
                        language = if (isIndonesian) "id" else null,
                        translationState = if (isIndonesian) {
                            TranslationState.NOT_NEEDED.name
                        } else {
                            TranslationState.PENDING.name
                        },
                        publishedMillis = published,
                        hasRealDate = item.publishedMillis != null,
                        fetchedMillis = now,
                        updatedMillis = now,
                        author = item.author,
                        imageUrl = item.imageUrl,
                        eventId = eventId,
                        entityKeys = signature.entities.joinToString(" "),
                        titleTokens = signature.tokens.joinToString(" ")
                    )
                )
                if (inserted != -1L) newCount++ else duplicates++
            }
        }
        return Triple(newCount, updatedCount, duplicates)
    }

    // ------------------------------------------------------------------ terjemahan & pembersihan

    /**
     * Terjemahkan artikel yang menunggu (maks [maxItems] per putaran untuk hemat baterai).
     * @return jumlah artikel yang berhasil diterjemahkan
     */
    suspend fun translatePending(translator: IntelTranslator, maxItems: Int, allowDownload: Boolean, wifiOnly: Boolean): Int =
        withContext(Dispatchers.IO) {
            val pending = dao.pendingTranslation(maxItems)
            translateArticles(translator, pending, allowDownload, wifiOnly)
        }

    suspend fun translateEvent(translator: IntelTranslator, eventId: String, allowDownload: Boolean, wifiOnly: Boolean): Int =
        withContext(Dispatchers.IO) {
            val articles = dao.eventArticles(eventId).filter {
                it.translationState == TranslationState.PENDING.name || it.translationState == TranslationState.FAILED.name ||
                    it.translationState == TranslationState.SKIPPED.name
            }
            translateArticles(translator, articles, allowDownload, wifiOnly)
        }

    private suspend fun translateArticles(
        translator: IntelTranslator,
        articles: List<IntelArticle>,
        allowDownload: Boolean,
        wifiOnly: Boolean
    ): Int {
        var done = 0
        val readyLanguages = mutableMapOf<String, Boolean>()
        for (article in articles) {
            val sample = "${article.titleOriginal}. ${article.summaryOriginal.take(200)}"
            val lang = article.language ?: if (looksIndonesian(sample)) "id" else translator.identify(sample)
            if (lang == "id") {
                dao.updateArticle(article.copy(language = "id", translationState = TranslationState.NOT_NEEDED.name))
                continue
            }
            if (lang == "und" || !translator.isSupported(lang)) {
                dao.updateArticle(article.copy(language = lang, translationState = TranslationState.SKIPPED.name))
                continue
            }
            val ready = readyLanguages.getOrPut(lang) {
                translator.isModelDownloaded(lang) || (allowDownload && translator.ensureModel(lang, wifiOnly))
            }
            if (!ready) {
                // Model belum ada & belum boleh diunduh: biarkan PENDING untuk putaran berikutnya.
                if (article.language == null) dao.updateArticle(article.copy(language = lang))
                continue
            }
            val title = translator.translate(article.titleOriginal, lang)
            val summary = if (article.summaryOriginal.isBlank()) "" else translator.translate(article.summaryOriginal, lang)
            if (title == null || summary == null) {
                dao.updateArticle(article.copy(language = lang, translationState = TranslationState.FAILED.name))
            } else {
                dao.updateArticle(
                    article.copy(
                        language = lang,
                        titleId = title,
                        summaryId = summary,
                        translationState = TranslationState.DONE.name
                    )
                )
                done++
            }
        }
        return done
    }

    /** Hapus data sementara lama. Bookmark & pengaturan tidak pernah dihapus. */
    suspend fun cleanup(settings: IntelSettings): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var removed = dao.deleteOldArticles(now - settings.retentionDays * MallHuntConstants.MILLIS_PER_DAY)
        removed += dao.deleteOldLocalDeals(now - LOCAL_DEAL_KEEP_DAYS * MallHuntConstants.MILLIS_PER_DAY)
        removed += dao.trimArticles(settings.maxArticles)
        dao.deleteOrphanEvents()
        dao.deleteOldLogs(now - 7L * MallHuntConstants.MILLIS_PER_DAY)
        Log.i(TAG, "Pembersihan: $removed artikel lama dihapus")
        removed
    }
}
