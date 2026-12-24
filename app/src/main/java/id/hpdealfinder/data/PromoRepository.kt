package id.hpdealfinder.data

import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.ClassifiedPost
import id.hpdealfinder.data.ai.FreeAiConfig
import id.hpdealfinder.data.ai.FreeAiRouter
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
import id.hpdealfinder.data.scraper.PromoCatalog
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.data.scraper.SocialPostClock
import id.hpdealfinder.data.scraper.SyncDepth
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.data.scraper.ThreadsSessionGuard
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.data.search.SearchQuery
import id.hpdealfinder.discovery.AnnotatedPromo
import id.hpdealfinder.smartfeed.SmartFeedRepository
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
    private val scraper: ThreadsScraperService,
    private val smartFeed: SmartFeedRepository
) {
    val userPrefsFlow: Flow<UserPrefs> = prefs.prefsFlow
    val modelStatusFlow: StateFlow<LocalModelStatus> = localTransformers.modelStatus

    fun isThreadsLoggedIn(overrideCookie: String? = null): Boolean = scraper.isThreadsLoggedIn(overrideCookie)

    suspend fun saveThreadsAccount(account: ThreadsAccountProfile, makeActive: Boolean = true) =
        prefs.saveOrUpdateAccount(account, makeActive)

    suspend fun switchThreadsAccount(accountId: String?) = prefs.setActiveAccount(accountId)

    suspend fun removeThreadsAccount(accountId: String) = prefs.removeAccount(accountId)

    fun observeActiveFeed(): Flow<List<PromoItem>> {
        val now = System.currentTimeMillis()
        return dao.observeActiveFeed(
            feedCutoffMillis = now - MallHuntConstants.FEED_MAX_AGE_MILLIS,
            validCutoffMillis = now - FeedPicker.VALID_MAX_AGE_MILLIS,
            todayIso = MallHuntConstants.currentWibDateIso(now)
        ).map { list -> list.map { it.toDomain() } }
    }

    fun observeSavedPromos(): Flow<List<PromoItem>> {
        val now = System.currentTimeMillis()
        return dao.observeSavedPromos(now).map { list -> list.map { it.toDomain() } }
    }

    suspend fun purgeExpiredRecords(): Int {
        val now = System.currentTimeMillis()
        dao.expireOldFeedItems(
            feedCutoffMillis = now - MallHuntConstants.FEED_MAX_AGE_MILLIS,
            validCutoffMillis = now - FeedPicker.VALID_MAX_AGE_MILLIS,
            todayIso = MallHuntConstants.currentWibDateIso(now)
        )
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

        onProgress(if (query != null) "Mencari \"${query.raw}\" di Threads, katalog promo, dan berita..." else "Mengambil yang terbaru...")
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
        upsertWithMerge(
            incoming = items,
            sourceTexts = refined.associate { it.item.id to it.post.text },
            undatedIds = refined.filter { it.post.takenAtMillis <= 0L }.mapTo(HashSet()) { it.item.id }
        )

        if (useCloudAi) enrichWithCloudAi(refined, snap.toFreeAiConfig(), depth, isSearch = query != null, onProgress = onProgress)
        purgeExpiredRecords()

        // Item yang digabung ke postingan lama (repost) memakai ID lama, jadi tidak ikut dihitung baru.
        val newItems = withContext(Dispatchers.IO) {
            items.map { it.id }.filterNot { it in knownIds }.chunked(400).flatMap { dao.getByIds(it) }.map { it.toDomain() }
        }
        return Result.success(
            SyncOutcome(
                fetchedPosts = scraped.posts.size,
                detectedPromos = if (query != null) PromoSearch.find(items, query, now).tiers.size else items.count { it.kategori != KategoriPromo.SOSIAL },
                diagnostic = scraped.diagnosticMessage,
                newItems = newItems
            )
        )
    }

    private fun selectCandidates(posts: List<RawThreadPost>, query: SearchQuery?, nowMillis: Long): List<FeedCandidate> {
        val cutoff = nowMillis - FeedPicker.VALID_MAX_AGE_MILLIS
        val classified = posts
            .filter { it.text.isNotBlank() && (it.takenAtMillis <= 0L || it.takenAtMillis >= cutoff) }
            .map { post ->
                val local = InstantClassifier.classify(post)
                FeedCandidate(post, local, freeAiRouter.extractOfflineInstant(post, local))
            }
        return FeedPicker.pick(classified, query, nowMillis)
    }

    /** Model Transformers.js di HP, hanya bila pengguna sudah memuatnya. */
    private suspend fun refineWithLocalModel(candidates: List<FeedCandidate>, option: LocalModelOption): List<FeedCandidate> {
        if (localTransformers.modelStatus.value !is LocalModelStatus.Ready) return candidates
        return candidates.mapIndexed { index, candidate ->
            // Obrolan yang sudah disaring tidak dinilai ulang: model lokal hanya mengenali topik, bukan niat penulisnya.
            if (index >= MAX_LOCAL_MODEL_POSTS || !candidate.local.isPromo || candidate.post.sourceChannel == PromoCatalog.CHANNEL) return@mapIndexed candidate
            val local = localTransformers.classifyPost(candidate.post.text, option).getOrNull() ?: return@mapIndexed candidate
            FeedCandidate(candidate.post, local, freeAiRouter.extractOfflineInstant(candidate.post, local))
        }
    }

    /** Kapan terakhir sinkronisasi ringan memakai AI cloud, supaya jatah gratisnya cukup sepanjang hari. */
    private var lastLightAiMillis = 0L

    /**
     * AI cloud membaca beberapa postingan sekaligus: yang dicari dan yang terbaru dulu, lalu yang diragukan, lalu
     * berita AI. Berhenti begitu tidak ada penyedia gratis yang siap; sisanya menyusul di sinkronisasi berikutnya.
     */
    private suspend fun enrichWithCloudAi(
        candidates: List<FeedCandidate>,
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
            upsertWithMerge(outcomes.map { it.item }, batch.associate { it.item.id to it.post.text })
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
        val threadsUrl = urls.firstOrNull { ThreadsSessionGuard.isThreadsUrl(it) }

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

        val stored = upsertWithMerge(listOf(finalItem), mapOf(finalItem.id to targetPost.text))
        return Result.success(stored.firstOrNull() ?: finalItem)
    }

    /**
     * [sourceTexts]: teks postingan aslinya per id, dipakai memeriksa promo dan wilayahnya.
     * [undatedIds]: item yang waktu unggahnya tidak diketahui (bridge), jadi waktu pertama terlihat yang dipakai.
     */
    private suspend fun upsertWithMerge(
        incoming: List<PromoItem>,
        sourceTexts: Map<String, String> = emptyMap(),
        undatedIds: Set<String> = emptySet()
    ): List<PromoItem> {
        val textsByFinalId = HashMap<String, String>()
        val merged = incoming.map { item ->
            val existing = dao.getById(item.id)?.toDomain()
                ?: item.dedupSignature.takeIf { it.isNotBlank() }?.let { dao.getByDedupSignature(it)?.toDomain() }
            val final = if (existing == null) item else merge(existing, item, isUndated = item.id in undatedIds)
            sourceTexts[item.id]?.let { textsByFinalId[final.id] = it }
            final
        }.distinctBy { it.id }
        return smartFeed.store.save(merged, textsByFinalId)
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
            expiresAtMillis = existing.expiresAtMillis ?: item.expiresAtMillis,
            regionIds = item.regionIds.ifEmpty { existing.regionIds },
            mallId = item.mallId ?: existing.mallId,
            sourceId = item.sourceId ?: existing.sourceId,
            verification = existing.verification,
            lastCheckedAtMillis = existing.lastCheckedAtMillis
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

    /** Baca ulang postingan aslinya lalu verifikasi lagi. Dipakai tombol "Cek ulang" di detail promo. */
    suspend fun recheck(item: PromoItem): Result<AnnotatedPromo> {
        if (item.sourceId != null) {
            if (!smartFeed.refreshSource(item.sourceId)) {
                return Result.failure(IllegalStateException("Situs resminya belum bisa dihubungi. Status terakhir tidak diubah."))
            }
            val current = dao.getById(item.id)?.toDomain() ?: item
            return Result.success(smartFeed.store.recheck(current, null))
        }
        val postUrl = item.sourceLinks.map { it.url }.firstOrNull { ThreadsSessionGuard.isThreadsUrl(it) }
            ?: return Result.failure(IllegalStateException("Promo ini tidak punya postingan asli yang bisa diperiksa ulang."))
        val post = withContext(Dispatchers.IO) { scraper.fetchSinglePublicPostUrl(postUrl) }
            .getOrElse { return Result.failure(it) }.firstOrNull()
            ?: return Result.failure(IllegalStateException("Postingan aslinya tidak bisa dibuka lagi."))
        val current = dao.getById(item.id)?.toDomain() ?: item
        val soldOut = MallHuntConstants.looksSoldOutOrEnded(post.text)
        val refreshed = current.copy(
            statusStok = if (soldOut) StockStatus.HABIS else current.statusStok,
            likeCount = maxOf(current.likeCount, post.likeCount),
            replyCount = maxOf(current.replyCount, post.replyCount),
            updatedAtMillis = System.currentTimeMillis()
        )
        return Result.success(smartFeed.store.recheck(refreshed, post.text))
    }

    suspend fun updateStockStatus(id: String, status: StockStatus) {
        dao.updateStockStatus(id, status.code, System.currentTimeMillis())
    }

    suspend fun toggleSave(item: PromoItem): Boolean {
        val now = System.currentTimeMillis()
        val nextSaved = !item.isSaved
        smartFeed.ensureStored(item)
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
        if (existing.isInFeed && FeedPicker.isCurrent(existing.toDomain(), System.currentTimeMillis())) {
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
