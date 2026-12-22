package id.hpdealfinder.data

import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.ClassifiedPost
import id.hpdealfinder.data.ai.FreeAiConfig
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.LocalClassificationResult
import id.hpdealfinder.data.ai.LocalModelOption
import id.hpdealfinder.data.ai.LocalModelStatus
import id.hpdealfinder.data.ai.LocalTransformersEngine
import id.hpdealfinder.data.ai.MAX_BATCH
import id.hpdealfinder.data.local.PromoDao
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.ThreadsAccountProfile
import id.hpdealfinder.data.local.UserPrefs
import id.hpdealfinder.data.local.UserPrefsRepository
import id.hpdealfinder.data.local.toDomain
import id.hpdealfinder.data.local.toEntity
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.data.scraper.SocialPostClock
import id.hpdealfinder.data.scraper.SyncDepth
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.data.search.SearchQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

data class SyncOutcome(
    val fetchedPosts: Int,
    val detectedPromos: Int,
    val diagnostic: String,
    /** Item yang benar-benar baru masuk database pada sinkronisasi ini (untuk notifikasi). */
    val newItems: List<PromoItem> = emptyList()
)

/** Model lokal lambat (satu per satu), jadi hanya untuk yang teratas. */
private const val MAX_LOCAL_MODEL_POSTS = 16

/** Jeda antar pemakaian AI cloud saat sinkronisasi ringan yang berjalan terus selama aplikasi terbuka. */
private const val LIGHT_AI_INTERVAL_MS = 3L * 60 * 1000

/** Obrolan umum cepat basi dan paling banyak jumlahnya, jadi tidak disimpan berhari-hari. */
private const val CHATTER_MAX_AGE_MS = 24L * 60 * 60 * 1000

/** Hanya postingan publik yang boleh dibaca AI cloud. */
private val AI_READABLE_CHANNELS = setOf("PUBLIC", "CURATED", "AI_FEED")

class PromoRepository(
    private val dao: PromoDao,
    private val prefs: UserPrefsRepository,
    private val localTransformers: LocalTransformersEngine,
    private val freeAiRouter: FreeAiRouter,
    private val scraper: ThreadsScraperService
) {
    val userPrefsFlow: Flow<UserPrefs> = prefs.prefsFlow
    val modelStatusFlow: StateFlow<LocalModelStatus> = localTransformers.modelStatus

    fun isThreadsLoggedIn(overrideCookie: String? = null): Boolean = scraper.isThreadsLoggedIn(overrideCookie)

    suspend fun saveThreadsAccount(account: ThreadsAccountProfile, makeActive: Boolean = true) =
        prefs.saveOrUpdateAccount(account, makeActive)

    suspend fun switchThreadsAccount(accountId: String?) = prefs.setActiveAccount(accountId)

    suspend fun removeThreadsAccount(accountId: String) = prefs.removeAccount(accountId)

    fun observeActiveFeed(): Flow<List<PromoItem>> {
        val cutoff = System.currentTimeMillis() - MallHuntConstants.FEED_MAX_AGE_MILLIS
        return dao.observeActiveFeed(cutoff).map { list -> list.map { it.toDomain() } }
    }

    fun observeSavedPromos(): Flow<List<PromoItem>> {
        val now = System.currentTimeMillis()
        return dao.observeSavedPromos(now).map { list -> list.map { it.toDomain() } }
    }

    suspend fun purgeExpiredRecords(): Int {
        val now = System.currentTimeMillis()
        val feedCutoff = now - MallHuntConstants.FEED_MAX_AGE_MILLIS
        dao.expireOldFeedItems(feedCutoff)
        dao.expireOldChatter(now - CHATTER_MAX_AGE_MS)
        val purgedSaved = dao.deleteExpiredSavedItems(now)
        dao.deleteOrphanItems()
        return purgedSaved
    }

    suspend fun preloadLocalModel(overrideModelId: String? = null): Result<Unit> {
        val targetId = if (!overrideModelId.isNullOrBlank()) {
            prefs.setLocalModelId(overrideModelId)
            overrideModelId
        } else {
            prefs.getSnapshot().localModelId
        }
        return localTransformers.preloadModel(LocalModelOption.fromId(targetId))
    }

    /**
     * Ambil postingan baru, golongkan di HP, tampilkan, lalu rapikan yang paling layak dengan AI cloud gratis.
     * [searchKeyword]: isi kotak cari; hasilnya dicari langsung di internet, bukan hanya di data yang sudah ada.
     */
    suspend fun syncFromThreads(
        searchKeyword: String?,
        focus: SyncFocus? = null,
        depth: SyncDepth = SyncDepth.FULL,
        useCloudAi: Boolean = true,
        onProgress: (String) -> Unit
    ): Result<SyncOutcome> {
        val snap = prefs.getSnapshot()
        val scraperConfig = snap.toScraperConfig()
        val query = searchKeyword?.let(PromoSearch::parse)?.takeUnless { it.isEmpty }

        onProgress(if (query != null) "Mencari \"${query.raw}\" di Threads dan berita..." else "Mengambil postingan terbaru...")
        // Bisa diputus: pencarian baru tidak menunggu sinkronisasi sebelumnya selesai.
        val scraped = runInterruptible(Dispatchers.IO) {
            scraper.fetchPublicPosts(scraperConfig, scraper.planSync(scraperConfig, query, focus, depth), query)
        }.getOrElse { err -> return Result.failure(err) }

        val now = System.currentTimeMillis()
        val candidates = withContext(Dispatchers.Default) { selectCandidates(scraped.posts, query, now) }
        prefs.recordSync(MallHuntConstants.currentWibDateIso(now), now)
        if (candidates.isEmpty()) {
            return Result.success(SyncOutcome(scraped.posts.size, detectedPromos = 0, diagnostic = scraped.diagnosticMessage))
        }

        val refined = refineWithLocalModel(candidates, LocalModelOption.fromId(snap.localModelId))
        val items = refined.map { it.item }
        val knownIds = withContext(Dispatchers.IO) {
            items.map { it.id }.chunked(400).flatMap { dao.getExistingIds(it) }.toHashSet()
        }
        upsertWithMerge(items, undatedIds = refined.filter { it.post.takenAtMillis <= 0L }.mapTo(HashSet()) { it.item.id })

        if (useCloudAi) enrichWithCloudAi(refined, snap.toFreeAiConfig(), depth, isSearch = query != null, onProgress = onProgress)
        purgeExpiredRecords()

        // Item yang digabung ke postingan lama (repost) memakai ID lama, jadi tidak ikut dihitung baru.
        val newItems = withContext(Dispatchers.IO) {
            items.map { it.id }.filterNot { it in knownIds }.chunked(400).flatMap { dao.getByIds(it) }.map { it.toDomain() }
        }
        return Result.success(
            SyncOutcome(
                fetchedPosts = scraped.posts.size,
                detectedPromos = if (query != null) PromoSearch.find(items, query).tiers.size else items.count { it.kategori != KategoriPromo.SOSIAL },
                diagnostic = scraped.diagnosticMessage,
                newItems = newItems
            )
        )
    }

    /** Postingan yang sudah digolongkan di HP dan siap tampil. */
    private class Candidate(val post: RawThreadPost, val local: LocalClassificationResult, val item: PromoItem)

    /** Buang yang basi, asing, atau di luar topik; urutkan dari yang paling dicari lalu paling baru. */
    private fun selectCandidates(posts: List<RawThreadPost>, query: SearchQuery?, nowMillis: Long): List<Candidate> {
        val cutoff = nowMillis - MallHuntConstants.FEED_MAX_AGE_MILLIS
        val all = posts
            .filter { it.text.isNotBlank() && (it.takenAtMillis <= 0L || it.takenAtMillis >= cutoff) }
            .map { post ->
                val local = InstantClassifier.classify(post)
                Candidate(post, local, freeAiRouter.extractOfflineInstant(post, local))
            }
        val tiers = query?.let { PromoSearch.find(all.map(Candidate::item), it).tiers }.orEmpty()
        return all
            .filter { InstantClassifier.belongsInFeed(it.post, it.local, matchesSearch = it.item.id in tiers) }
            .sortedWith(
                compareBy<Candidate> { if (query == null) 0 else tiers[it.item.id] ?: Int.MAX_VALUE }
                    .thenByDescending { it.item.eventTimestampMillis }
                    .thenByDescending { it.post.likeCount + it.post.replyCount * 3 }
            )
            .distinctBy { it.item.id }
            .distinctBy { it.item.dedupSignature.ifBlank { it.item.id } }
    }

    /** Model Transformers.js di HP, hanya bila pengguna sudah memuatnya. */
    private suspend fun refineWithLocalModel(candidates: List<Candidate>, option: LocalModelOption): List<Candidate> {
        if (localTransformers.modelStatus.value !is LocalModelStatus.Ready) return candidates
        return candidates.mapIndexed { index, candidate ->
            // Obrolan yang sudah disaring tidak dinilai ulang: model lokal hanya mengenali topik, bukan niat penulisnya.
            if (index >= MAX_LOCAL_MODEL_POSTS || !candidate.local.isPromo) return@mapIndexed candidate
            val local = localTransformers.classifyPost(candidate.post.text, option).getOrNull() ?: return@mapIndexed candidate
            Candidate(candidate.post, local, freeAiRouter.extractOfflineInstant(candidate.post, local))
        }
    }

    /** Kapan terakhir sinkronisasi ringan memakai AI cloud, supaya jatah gratisnya cukup sepanjang hari. */
    private var lastLightAiMillis = 0L

    /**
     * AI cloud membaca beberapa postingan sekaligus: yang dicari dan yang terbaru dulu, lalu yang diragukan, lalu
     * berita AI. Berhenti begitu tidak ada penyedia gratis yang siap; sisanya menyusul di sinkronisasi berikutnya.
     */
    private suspend fun enrichWithCloudAi(
        candidates: List<Candidate>,
        config: FreeAiConfig,
        depth: SyncDepth,
        isSearch: Boolean,
        onProgress: (String) -> Unit
    ) {
        if (config.preferredProvider == AiProviderId.AI_OFFLINE) return
        val now = System.currentTimeMillis()
        val batches = when {
            isSearch -> 2
            depth == SyncDepth.FULL -> 3
            now - lastLightAiMillis >= LIGHT_AI_INTERVAL_MS -> 1
            else -> return
        }
        val alreadyRead = withContext(Dispatchers.IO) { dao.getRemoteAiEnrichedIds().toHashSet() }
        val waiting = candidates.filter { it.item.id !in alreadyRead && it.post.sourceChannel in AI_READABLE_CHANNELS && !ClaudeReferral.isReferral(it.item) }
        val (offers, others) = waiting.partition { it.local.isPromo && it.item.kategori != KategoriPromo.AI }
        val (doubtful, aiNews) = others.partition { it.item.kategori != KategoriPromo.AI }
        val ordered = (offers + doubtful + aiNews).take(batches * MAX_BATCH)
        if (ordered.isEmpty()) return
        if (!isSearch && depth == SyncDepth.LIGHT) lastLightAiMillis = now

        for (batch in ordered.chunked(MAX_BATCH)) {
            onProgress("AI sedang membaca ${batch.size} postingan terbaru...")
            val outcomes = freeAiRouter.extractBatch(batch.map { ClassifiedPost(it.post, it.local) }, config)
            if (outcomes.isEmpty()) return
            upsertWithMerge(outcomes.map { it.item })
        }
    }

    suspend fun analyzeManualOrUrlInput(
        rawInput: String,
        autoSave: Boolean,
        onProgress: (String) -> Unit
    ): Result<PromoItem> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Masukkan teks atau tautan Threads terlebih dahulu."))
        }

        val snap = prefs.getSnapshot()
        val modelOption = LocalModelOption.fromId(snap.localModelId)
        val urls = extractUrls(trimmed)
        val threadsUrl = urls.firstOrNull { it.contains("threads.net") || it.contains("threads.com") }

        val targetPost: RawThreadPost = if (threadsUrl != null && trimmed.length < threadsUrl.length + 30) {
            onProgress("Mengambil postingan dari tautan Threads publik...")
            val fetched = withContext(Dispatchers.IO) {
                scraper.fetchSinglePublicPostUrl(threadsUrl)
            }.getOrElse { err ->
                return Result.failure(err)
            }
            fetched.first()
        } else {
            RawThreadPost(
                postId = "manual_${trimmed.hashCode()}",
                author = "@threads_input",
                text = trimmed,
                postUrl = threadsUrl.orEmpty(),
                publishedAtIso = MallHuntConstants.currentWibDateIso(),
                sourceMethod = "Input / Share Threads",
                takenAtMillis = System.currentTimeMillis()
            )
        }

        onProgress("Menganalisis dengan ${snap.preferredAiProvider.label}...")
        val localClass = if (localTransformers.modelStatus.value is LocalModelStatus.Ready) {
            localTransformers.classifyPost(targetPost.text, modelOption).getOrNull()
                ?: InstantClassifier.classify(targetPost, forcePromo = true)
        } else {
            InstantClassifier.classify(targetPost, forcePromo = true)
        }

        val outcome = freeAiRouter.extractStructuredPromo(
            rawPost = targetPost,
            localClassification = localClass,
            config = snap.toFreeAiConfig(),
            allowRemoteAi = true
        )

        val now = System.currentTimeMillis()
        val finalItem = outcome.item.copy(
            aiSourceLabel = outcome.providerUsed,
            isSaved = autoSave,
            savedAtMillis = if (autoSave) now else null,
            expiresAtMillis = if (autoSave) now + MallHuntConstants.SAVED_TTL_MILLIS else null
        )

        upsertWithMerge(listOf(finalItem))
        return Result.success(finalItem)
    }

    /** [undatedIds]: item yang waktu unggahnya tidak diketahui (bridge), jadi waktu pertama terlihat yang dipakai. */
    private suspend fun upsertWithMerge(incoming: List<PromoItem>, undatedIds: Set<String> = emptySet()) {
        val merged = incoming.map { item ->
            val existing = dao.getById(item.id)?.toDomain()
                ?: item.dedupSignature.takeIf { it.isNotBlank() }?.let { dao.getByDedupSignature(it)?.toDomain() }
            (if (existing == null) item else merge(existing, item, isUndated = item.id in undatedIds)).toEntity()
        }.distinctBy { it.id }
        dao.upsertAll(merged)
    }

    private fun merge(existing: PromoItem, item: PromoItem, isUndated: Boolean): PromoItem {
        // Bacaan AI cloud lebih rapi daripada aturan di HP, jadi tidak ditimpa bacaan offline yang datang belakangan.
        val keepText = item.aiSourceLabel.contains("AI Offline", ignoreCase = true) &&
            !existing.aiSourceLabel.contains("AI Offline", ignoreCase = true)
        val text = if (keepText) existing else item
        val stock = if (existing.statusStok == StockStatus.HABIS) StockStatus.HABIS else item.statusStok
        // Jangan hapus tanggal berakhir yang sudah diketahui hanya karena sumber baru tidak menyebutnya.
        val keepDates = keepText || (item.tanggalBerakhir == PromoDateParser.NOT_MENTIONED && existing.tanggalBerakhir != PromoDateParser.NOT_MENTIONED)
        val dates = if (keepDates) existing else item
        val sources = (existing.sourceLinks + item.sourceLinks).distinctBy { it.url.substringBefore('?') }
        return item.copy(
            id = existing.id,
            namaEvent = text.namaEvent,
            freeItem = text.freeItem,
            ringkasan = text.ringkasan,
            syaratKlaim = text.syaratKlaim,
            namaMall = text.namaMall,
            kotaLokasi = text.kotaLokasi,
            kategori = text.kategori,
            effortLevel = text.effortLevel,
            cachedSection = text.cachedSection,
            detectedCapabilities = text.detectedCapabilities,
            dedupSignature = text.dedupSignature,
            aiSourceLabel = text.aiSourceLabel,
            statusStok = stock,
            tanggalMulai = dates.tanggalMulai,
            tanggalBerakhir = dates.tanggalBerakhir,
            periodeTeks = dates.periodeTeks,
            validityStatus = when {
                stock == StockStatus.HABIS || PromoDateParser.isPast(dates.tanggalBerakhir) -> PromoValidityStatus.KEDALUWARSA
                else -> text.validityStatus
            },
            sourceLinks = sources,
            tags = (existing.tags + item.tags).distinct(),
            likeCount = maxOf(existing.likeCount, item.likeCount),
            replyCount = maxOf(existing.replyCount, item.replyCount),
            repostCount = maxOf(existing.repostCount, item.repostCount),
            imageUrls = (item.imageUrls + existing.imageUrls).distinct(),
            videoUrl = item.videoUrl ?: existing.videoUrl,
            authorAvatarUrl = item.authorAvatarUrl ?: existing.authorAvatarUrl,
            isAuthorVerified = existing.isAuthorVerified || item.isAuthorVerified,
            authorReplyNote = item.authorReplyNote ?: existing.authorReplyNote,
            sourceChannel = if (item.sourceChannel in MallHuntConstants.PERSONAL_CHANNELS) item.sourceChannel else existing.sourceChannel,
            eventTimestampMillis = postedAt(existing, item, isUndated, sources),
            isSaved = existing.isSaved || item.isSaved,
            savedAtMillis = existing.savedAtMillis ?: item.savedAtMillis,
            expiresAtMillis = existing.expiresAtMillis ?: item.expiresAtMillis
        )
    }

    /**
     * Waktu unggah kartu gabungan: postingan TERBARU di antara sumbernya, dibaca dari kode postingannya. Tanpa waktu yang
     * pasti, pakai yang paling awal terlihat, supaya kartu lama tidak naik ke atas tiap kali disinkronkan ulang.
     */
    private fun postedAt(existing: PromoItem, item: PromoItem, isUndated: Boolean, sources: List<SourceLink>): Long {
        val now = System.currentTimeMillis()
        val known = sources.map { SocialPostClock.millisFromUrl(it.url, now) }.filter { it != SocialPostClock.UNKNOWN } +
            listOfNotNull(item.eventTimestampMillis.takeUnless { isUndated })
        return known.maxOrNull() ?: minOf(existing.eventTimestampMillis, item.eventTimestampMillis)
    }

    suspend fun updateStockStatus(id: String, status: StockStatus) {
        dao.updateStockStatus(id, status.code, System.currentTimeMillis())
    }

    suspend fun toggleSave(item: PromoItem): Boolean {
        val now = System.currentTimeMillis()
        val nextSaved = !item.isSaved
        dao.updateSavedState(
            id = item.id,
            isSaved = nextSaved,
            savedAtMillis = if (nextSaved) now else null,
            expiresAtMillis = if (nextSaved) now + MallHuntConstants.SAVED_TTL_MILLIS else null,
            updatedAtMillis = now
        )
        return nextSaved
    }

    suspend fun deleteSaved(id: String) {
        val existing = dao.getById(id) ?: return
        val cutoff = System.currentTimeMillis() - MallHuntConstants.FEED_MAX_AGE_MILLIS
        if (existing.isInFeed && existing.eventTimestampMillis >= cutoff) {
            dao.updateSavedState(
                id = id,
                isSaved = false,
                savedAtMillis = null,
                expiresAtMillis = null,
                updatedAtMillis = System.currentTimeMillis()
            )
        } else {
            dao.deleteById(id)
        }
    }

    suspend fun setSelectedCity(city: String) = prefs.setSelectedCity(city)
    suspend fun setHideSoldOut(hide: Boolean) = prefs.setHideSoldOut(hide)
    suspend fun setPreferredAiProvider(provider: AiProviderId) = prefs.setPreferredAiProvider(provider)
    suspend fun setCategorySortMode(section: String, mode: SortMode) = prefs.setCategorySortMode(section, mode)
    suspend fun saveSettings(updated: UserPrefs) = prefs.saveAiAndScraperSettings(updated)

    private fun extractUrls(text: String): List<String> {
        val regex = Regex("https?://\\S+")
        return regex.findAll(text).map { it.value.trimEnd('.', ',', ')', ']') }.toList()
    }
}
