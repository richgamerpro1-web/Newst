package id.hpdealfinder.ui

import android.app.Application
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.SyncFocus
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.PromoPeriod
import id.hpdealfinder.data.PromoRepository
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.SyncOutcome
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.discovery.MallBrowser
import android.util.Log
import id.hpdealfinder.data.ai.AiChatbotRepository
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.ApkChatMessage
import id.hpdealfinder.data.ai.ChatContext
import id.hpdealfinder.data.ai.ChatbotUiState
import id.hpdealfinder.data.ai.GatewayPolicy
import id.hpdealfinder.data.ai.AiAnswerCache
import id.hpdealfinder.data.ai.CloudMode
import id.hpdealfinder.data.ai.CloudStatus
import id.hpdealfinder.data.ai.EnqueueResult
import id.hpdealfinder.data.ai.FreeAiPolicy
import id.hpdealfinder.data.ai.FreeAiRecovery
import id.hpdealfinder.data.ai.KeylessRateGate
import id.hpdealfinder.data.ai.OfflineDigest
import id.hpdealfinder.data.ai.SafeAiQueue
import id.hpdealfinder.data.ai.SafeAiQueueProcessor
import id.hpdealfinder.worker.FreeAiRecoveryWorker
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.NoFreeAiAvailableException
import id.hpdealfinder.data.ai.LocalModelStatus
import id.hpdealfinder.data.ai.LocalTransformersEngine
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.ThreadsAccountProfile
import id.hpdealfinder.data.local.UserPrefs
import id.hpdealfinder.data.local.UserPrefsRepository
import id.hpdealfinder.data.scraper.SyncDepth
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.smartfeed.FeedAction
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.smartfeed.FeedRequest
import id.hpdealfinder.smartfeed.SmartFeedController
import id.hpdealfinder.smartfeed.SmartFeedRepository
import id.hpdealfinder.intel.startIntelOnAppOpen
import id.hpdealfinder.ui.components.RecheckState
import id.hpdealfinder.worker.ExpiryReminderWorker
import id.hpdealfinder.worker.PromoSyncWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ln

enum class AppTab {
    ALL,
    MALL,
    PROMO,
    MAKAN,
    GRATISAN,
    AI,
    SAVED
}

/** Kategori utama sebuah tab, atau null untuk AI dan Tersimpan yang tidak memakai filter kategori. */
val AppTab.category: FeedCategory?
    get() = when (this) {
        AppTab.ALL -> FeedCategory.FOR_YOU
        AppTab.MALL -> FeedCategory.MALL
        AppTab.PROMO -> FeedCategory.PROMOTIONS
        AppTab.MAKAN -> FeedCategory.FOOD
        AppTab.GRATISAN -> FeedCategory.FREEBIES
        AppTab.AI, AppTab.SAVED -> null
    }

/** Tab bawah tempat sebuah kategori berada, supaya bar bawah dan filter di atas selalu sejalan. */
val FeedCategory.tab: AppTab
    get() = when (this) {
        FeedCategory.FOR_YOU, FeedCategory.NEWS, FeedCategory.SHOPPING -> AppTab.ALL
        FeedCategory.MALL -> AppTab.MALL
        FeedCategory.PROMOTIONS, FeedCategory.VOUCHERS, FeedCategory.FLASH_SALES -> AppTab.PROMO
        FeedCategory.FOOD -> AppTab.MAKAN
        FeedCategory.FREEBIES, FeedCategory.GIVEAWAYS -> AppTab.GRATISAN
    }

/** Dua pilihan di dalam tab AI. */
enum class AiMode(val label: String) {
    NEWS("News AI"),
    REFERRAL("Referral Claude")
}

sealed interface OperationUiState {
    data object Idle : OperationUiState
    data class Loading(val stepMessage: String) : OperationUiState
    data class Error(val message: String) : OperationUiState
}

/** Baris terakhir feed: mencari konten lain, sudah habis, atau gagal. [key] = daftar yang dimaksud. */
data class FeedTail(val key: String = "", val status: Status = Status.IDLE, val message: String = "") {
    enum class Status { IDLE, LOADING, END, ERROR }
}

data class ThreadsBrowserRequest(
    val url: String,
    val title: String,
    val isAddingNewAccount: Boolean = false
)

data class RadarScreenState(
    val activeTab: AppTab = AppTab.ALL,
    val aiMode: AiMode = AiMode.NEWS,
    val referralCount: Int = 0,
    val foodCount: Int = 0,
    val sortMode: SortMode = SortMode.NEWEST,
    val searchQuery: String = "",
    val selectedEffort: EffortLevel? = null,
    val onlyAllFree: Boolean = false,
    val onlyMyThreads: Boolean = false,
    val onlyJustUploaded: Boolean = false,
    val prefs: UserPrefs = UserPrefs(),
    val filteredFeed: List<PromoItem> = emptyList(),
    val filteredSaved: List<PromoItem> = emptyList(),
    val mallCount: Int = 0,
    val promoCount: Int = 0,
    val gratisanCount: Int = 0,
    val aiCount: Int = 0,
    val totalFeedCount: Int = 0,
    val totalSavedCount: Int = 0,
    val uploadsLast1mCount: Int = 0,
    val uploadsLast30sCount: Int = 0,
    val isLiveAutoSyncing: Boolean = false,
    val isThreadsLoggedIn: Boolean = false,
    /** Kenapa yang tampil bukan persis yang dicari: cuma mendekati, atau adanya di hari lain. null = sudah persis. */
    val searchNote: String? = null,
    /** Sedang mencari isi kotak cari di internet. */
    val isSearchingOnline: Boolean = false,
    val nowMillis: Long = System.currentTimeMillis(),
    /** Filter aktif di atas feed. Tidak berlaku di tab AI dan Tersimpan. */
    val category: FeedCategory = activeTab.category ?: FeedCategory.FOR_YOU,
    /** Kunci posisi gulir daftar yang sedang tampil. */
    val feedKey: String = category.name,
    /** Berganti setiap kali daftar disusun ulang dari atas. */
    val sessionId: Int = 0,
    /** Potongan awal [filteredFeed] yang sudah dibuka oleh pagination. */
    val visibleFeed: List<PromoItem> = emptyList(),
    /** Konten baru yang menunggu di atas sampai pengguna menekannya, supaya bacaan tidak bergeser. */
    val freshCount: Int = 0,
    val reasons: Map<String, List<String>> = emptyMap(),
    val region: ActiveRegion = ActiveRegion(),
    /** false hanya sampai data pertama selesai dibaca dari database. */
    val isFeedReady: Boolean = false
) {
    /** Tawarkan AI gratis Kilo sekali, selama belum dijawab dan pengguna tidak memilih AI Offline. */
    val offersFreeAi: Boolean
        get() = prefs.freeAiGuard.gateway.let { !it.accepted && !it.offerDismissed } && prefs.preferredAiProvider != AiProviderId.AI_OFFLINE

    /** Tampil di atas daftar promo; tanpa promo yang tampil layar kosong, jadi tawarannya juga tidak ada. */
    val offersFreeAiInFeed: Boolean get() = offersFreeAi && searchQuery.isBlank() && activeTab == AppTab.ALL && filteredFeed.isNotEmpty()
}

class RadarViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PromoRepository

    /** Juga menyimpan pengunci "AI cloud gratis saja" (dibagi router, chatbot, dan worker). */
    private val prefsStore = UserPrefsRepository(application)

    /** Router dipakai bersama agar jeda (cooldown) penyedia gratis konsisten. */
    private val freeAiRouter = FreeAiRouter(guardStore = prefsStore)

    private val smartFeed = SmartFeedRepository(application)

    init {
        val db = AppDatabase.getInstance(application)
        val localEngine = LocalTransformersEngine.getInstance(application)
        val scraper = ThreadsScraperService(application)
        repository = PromoRepository(db.promoDao(), prefsStore, localEngine, freeAiRouter, scraper, smartFeed)
    }

    private val aiChatbotRepository by lazy { AiChatbotRepository(guardStore = prefsStore) }
    private val safeAiQueueProcessor by lazy { SafeAiQueueProcessor(prefsStore, aiChatbotRepository) }
    private var queueJob: Job? = null

    val modelStatus: StateFlow<LocalModelStatus> = repository.modelStatusFlow

    private val _selection = MutableStateFlow(FeedSelection())
    private val _aiMode = MutableStateFlow(AiMode.NEWS)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedEffort = MutableStateFlow<EffortLevel?>(null)
    private val _onlyAllFree = MutableStateFlow(false)
    private val _onlyMyThreads = MutableStateFlow(false)
    private val _onlyJustUploaded = MutableStateFlow(false)
    private val _isThreadsLoggedIn = MutableStateFlow(repository.isThreadsLoggedIn())
    private val _isLiveAutoSyncing = MutableStateFlow(false)
    private val _isSearchingOnline = MutableStateFlow(false)
    private val _clockMillis = MutableStateFlow(System.currentTimeMillis())

    private val _syncState = MutableStateFlow<OperationUiState>(OperationUiState.Idle)
    val syncState: StateFlow<OperationUiState> = _syncState.asStateFlow()

    private var activeSyncJob: Job? = null

    /** Naik tiap sinkronisasi dimulai; yang sudah digantikan tidak boleh lagi mengubah status di layar. */
    private var syncTicket = 0
    private var syncKeyword: String? = null
    private var searchJob: Job? = null
    private var lastFullSyncMillis = 0L

    /** Pencarian internet terakhir dan waktunya, supaya kata yang sama tidak dicari berulang-ulang. */
    private var lastOnlineSearch: Pair<String, Long>? = null
    private var activeChatJob: Job? = null

    private val _manualState = MutableStateFlow<OperationUiState>(OperationUiState.Idle)
    val manualState: StateFlow<OperationUiState> = _manualState.asStateFlow()

    private val _selectedPromo = MutableStateFlow<PromoItem?>(null)
    val selectedPromo: StateFlow<PromoItem?> = _selectedPromo.asStateFlow()

    private val _showAddSheet = MutableStateFlow(false)
    val showAddSheet: StateFlow<Boolean> = _showAddSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showCodeExportDialog = MutableStateFlow(false)
    val showCodeExportDialog: StateFlow<Boolean> = _showCodeExportDialog.asStateFlow()

    private val _showChatbotSheet = MutableStateFlow(false)
    val showChatbotSheet: StateFlow<Boolean> = _showChatbotSheet.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ApkChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ApkChatMessage>> = _chatMessages.asStateFlow()

    private val _chatbotState = MutableStateFlow<ChatbotUiState>(ChatbotUiState.Idle)
    val chatbotState: StateFlow<ChatbotUiState> = _chatbotState.asStateFlow()

    private val _threadsBrowserRequest = MutableStateFlow<ThreadsBrowserRequest?>(null)
    val threadsBrowserRequest: StateFlow<ThreadsBrowserRequest?> = _threadsBrowserRequest.asStateFlow()

    private val _sharedDraftText = MutableStateFlow("")
    val sharedDraftText: StateFlow<String> = _sharedDraftText.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    /** Wilayah, kategori, pagination, dan umpan balik feed pintar. */
    val smart = SmartFeedController(application, viewModelScope, prefsStore, smartFeed) { _snackbarMessage.value = it }

    private val _feedTail = MutableStateFlow(FeedTail())
    val feedTail: StateFlow<FeedTail> = _feedTail.asStateFlow()
    private val lastTailFetchMillis = HashMap<String, Long>()
    private var lastSyncError: String? = null

    private val _recheck = MutableStateFlow(RecheckState())
    val recheck: StateFlow<RecheckState> = _recheck.asStateFlow()

    private val feedFlow = repository.observeActiveFeed()
    private val savedFlow = repository.observeSavedPromos()

    /** Semua promo tanpa filter tab, untuk kalender. Hanya aktif selama kalender terbuka. */
    val calendarPromos: StateFlow<List<PromoItem>> = combine(feedFlow, savedFlow) { feed, saved ->
        (feed + saved.filter { it.kategori != KategoriPromo.BERITA }).distinctBy { it.id }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val prefsFlow = repository.userPrefsFlow

    private val filterBundle = combine(
        _selection,
        _searchQuery,
        _selectedEffort,
        _onlyAllFree,
        _onlyMyThreads
    ) { selection, query, effort, allFree, myThreads ->
        FilterParams(selection, query, effort, allFree, myThreads, false)
    }.combine(_onlyJustUploaded) { base, freshOnly ->
        base.copy(onlyJustUploaded = freshOnly)
    }.combine(_aiMode) { base, mode ->
        base.copy(aiMode = mode)
    }

    private val statusBundle = combine(
        _isThreadsLoggedIn,
        _isLiveAutoSyncing,
        _isSearchingOnline,
        _clockMillis
    ) { loggedIn, autoSyncing, searching, now ->
        StatusParams(loggedIn, autoSyncing, searching, now)
    }

    private val newsFlow = smartFeed.observeNews(System.currentTimeMillis() - SmartFeedRepository.NEWS_WINDOW_MILLIS)

    /** Promo dan kabar yang masih berlaku per mall. Hanya aktif selama halaman mall terbuka. */
    val mallOffers: StateFlow<Map<String, List<PromoItem>>> = combine(feedFlow, newsFlow, smartFeed.observeHistory()) { feed, news, history ->
        MallBrowser.offersByMall(feed + news, history.filterValues { it.hidden }.keys, System.currentTimeMillis())
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Promo dan berita dalam satu daftar tanpa kembaran. Hanya dihitung ulang bila isi database berubah. */
    private val contentFlow = combine(smart.assembler, feedFlow, newsFlow, savedFlow) { assembler, feed, news, saved ->
        ContentParams(assembler.merge(feed, news, saved.mapTo(HashSet()) { it.id }), saved)
    }

    val screenState: StateFlow<RadarScreenState> = combine(
        filterBundle,
        statusBundle,
        prefsFlow,
        contentFlow,
        smart.inputs
    ) { filters, status, prefs, content, inputs ->
        val assembler = inputs.assembler
        val saved = content.saved
        val cookieLoggedIn = status.loggedIn
        val autoSyncing = status.autoSyncing
        val now = status.now

        val query = PromoSearch.parse(filters.query)
        val today = MallHuntConstants.currentWibDateIso(now)
        val freshCutoff = now - (30L * 60_000L)
        val oneMinCutoff = now - 60_000L
        val thirtySecCutoff = now - 30_000L
        val activePersonalHandle = prefs.activeAccount?.handle?.trim()?.lowercase()?.let {
            if (it.startsWith("@")) it else "@$it"
        }

        val tab = filters.selection.tab
        val category = filters.selection.category
        val activeSortMode = prefs.sortModeForSection(filters.selection.sortSection)
        val savedRegion = ActiveRegion.of(prefs.location, assembler.catalog.regions, inputs.detectedThisSession)
        // Mencari "kopi bandung" berarti ingin Bandung, walau wilayahnya masih Jakarta.
        val region = if (Places.cityIn(filters.query) != null) ActiveRegion() else savedRegion
        val reachable = assembler.eligible(content.merged, region.regionId, region.district, prefs.smartFeed, inputs.history, now)

        val filteredFeed = reachable.filter { item ->
            val matchEffort = filters.effort == null || item.effortLevel == filters.effort
            // "Sembunyikan habis" juga menyembunyikan promo yang tanggal berakhirnya sudah lewat.
            val matchStock = !prefs.hideSoldOut || !PromoPeriod.hasEnded(item, today)
            val matchAllFree = !filters.onlyAllFree || isAllFreeMatch(item)
            val matchMyThreads = !filters.onlyMyThreads || isPersonal(item, activePersonalHandle)
            val matchFresh = !filters.onlyJustUploaded || item.eventTimestampMillis >= freshCutoff
            matchEffort && matchStock && matchAllFree && matchMyThreads && matchFresh
        }
        // Pencarian terakhir, karena paling berat: cukup untuk yang lolos saringan lain.
        val hits = PromoSearch.find(filteredFeed, query, now)
        val baseFilteredFeed = if (query.isEmpty) filteredFeed else filteredFeed.filter { it.id in hits.tiers }

        val (referralItems, aiNewsItems) = baseFilteredFeed.filter { it.cachedSection == "AI" }.partition(ClaudeReferral::isReferral)
        val forYouItems = assembler.inCategory(baseFilteredFeed, FeedCategory.FOR_YOU, prefs.smartFeed.mutedCategories)
        fun countOf(wanted: FeedCategory) = baseFilteredFeed.count { wanted in assembler.featuresOf(it).labels.categories }

        val isReferral = tab == AppTab.AI && filters.aiMode == AiMode.REFERRAL
        // "Semua Gratis" menggabungkan semua tab, kecuali yang isinya memang khusus.
        val mergesTabs = filters.onlyAllFree && !isReferral &&
            (tab == AppTab.AI || (category == tab.category && category != FeedCategory.FOOD))
        val tabFeed = when {
            tab == AppTab.SAVED -> emptyList()
            mergesTabs || category == FeedCategory.FOR_YOU && tab == AppTab.ALL -> forYouItems
            isReferral -> referralItems
            tab == AppTab.AI -> aiNewsItems
            else -> assembler.inCategory(baseFilteredFeed, category)
        }

        val searchTiers = if (query.isEmpty && query.time == null) emptyMap() else hits.tiers
        val feedKey = filters.selection.keyFor(filters.aiMode)
        val page = assembler.arrange(
            FeedRequest(
                key = feedKey,
                category = if (tab == AppTab.AI) FeedCategory.FOR_YOU else category,
                sortMode = activeSortMode,
                identity = listOf(
                    filters.copy(selection = FeedSelection()), activeSortMode, prefs.hideSoldOut, prefs.smartFeed,
                    region.regionId, region.district, inputs.paging.epoch, inputs.paging.generation[feedKey]
                ),
                regionId = region.regionId,
                district = region.district,
                prefs = prefs.smartFeed,
                profile = inputs.profile,
                history = inputs.history,
                revealed = inputs.paging.revealed[feedKey],
                touchedSessionId = inputs.paging.touched[feedKey] ?: 0,
                searchTiers = searchTiers
            ),
            tabFeed,
            now
        ) { sortFeedItems(it, activeSortMode, now, activePersonalHandle, searchTiers) }

        val visibleSaved = if (query.isEmpty) saved else PromoSearch.find(saved, query, now).tiers.let { found -> saved.filter { it.id in found } }

        val uploads1m = baseFilteredFeed.count { it.eventTimestampMillis >= oneMinCutoff }
        val uploads30s = baseFilteredFeed.count { it.eventTimestampMillis >= thirtySecCutoff }

        RadarScreenState(
            activeTab = tab,
            aiMode = filters.aiMode,
            referralCount = referralItems.size,
            foodCount = countOf(FeedCategory.FOOD),
            sortMode = activeSortMode,
            searchQuery = filters.query,
            selectedEffort = filters.effort,
            onlyAllFree = filters.onlyAllFree,
            onlyMyThreads = filters.onlyMyThreads,
            onlyJustUploaded = filters.onlyJustUploaded,
            prefs = prefs,
            filteredFeed = page.items,
            filteredSaved = visibleSaved,
            mallCount = countOf(FeedCategory.MALL),
            promoCount = countOf(FeedCategory.PROMOTIONS),
            gratisanCount = countOf(FeedCategory.FREEBIES),
            aiCount = referralItems.size + aiNewsItems.size,
            totalFeedCount = forYouItems.size,
            totalSavedCount = saved.size,
            uploadsLast1mCount = uploads1m,
            uploadsLast30sCount = uploads30s,
            isLiveAutoSyncing = autoSyncing,
            isThreadsLoggedIn = cookieLoggedIn || prefs.activeAccount != null,
            searchNote = when {
                baseFilteredFeed.isEmpty() -> null
                hits.isPartial -> "Tidak ada yang cocok dengan semua katanya. Ini yang paling mendekati."
                hits.isOnlyOtherDays -> "Belum ada yang tanggalnya pas untuk ${query.time}. Yang di hari lain ada di bawah."
                else -> null
            },
            isSearchingOnline = status.searchingOnline,
            nowMillis = now,
            category = category,
            feedKey = feedKey,
            sessionId = page.sessionId,
            visibleFeed = page.visible,
            freshCount = page.freshCount,
            reasons = page.reasons,
            region = savedRegion,
            isFeedReady = true
        )
    }
        .conflate()
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RadarScreenState()
        )

    /**
     * Status AI cloud gratis untuk UI (siap / jeda / Offline Degraded Mode). Dihitung dari cache status
     * penyedia di HP — tanpa jaringan — dan hanya diperbarui saat ada UI yang mengamati.
     */
    val cloudStatus: StateFlow<CloudStatus> = combine(prefsFlow, _clockMillis) { prefs, _ ->
        FreeAiRecovery.cloudStatus(
            prefs.freeAiGuard,
            prefs.preferredAiProvider,
            System.currentTimeMillis(),
            KeylessRateGate.nextAllowedAtMillis()
        )
    }.distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CloudStatus(CloudMode.READY, emptyList(), null, "")
        )

    init {
        // Jawaban antrean (dijawab worker/foreground saat AI gratis pulih) masuk ke chat, lalu dihapus dari antrean.
        viewModelScope.launch {
            prefsFlow.collect { prefs ->
                val done = prefs.freeAiGuard.aiQueue.filter { !it.isPending }
                if (done.isEmpty()) return@collect
                val messages = done.map { req ->
                    val text = if (req.isAnswered) {
                        "📬 Jawaban antrean untuk “${req.prompt.take(80)}”:\n\n${req.answer}"
                    } else {
                        "📭 Pertanyaan antrean “${req.prompt.take(80)}” belum bisa dijawab AI cloud gratis " +
                            "setelah ${SafeAiQueue.MAX_ATTEMPTS} percobaan (${req.failedReason}). Tidak ada biaya yang terpakai."
                    }
                    ApkChatMessage(
                        id = "q_${req.id}",
                        isUser = false,
                        text = text,
                        timestampMillis = req.answeredAtMillis.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        modelUsed = req.answeredBy.ifBlank { null }
                    )
                }
                val known = _chatMessages.value.map { it.id }.toSet()
                _chatMessages.value = _chatMessages.value + messages.filter { it.id !in known }
                prefsStore.updateGuard { SafeAiQueue.remove(it, done.map { req -> req.id }.toSet()) }
                val answeredCount = done.count { it.isAnswered }
                if (answeredCount > 0) {
                    _snackbarMessage.value = "$answeredCount jawaban antrean AI gratis siap di chatbot."
                }
                if (SafeAiQueue.pending(prefsStore.readGuard()).isEmpty()) {
                    runCatching { FreeAiRecoveryWorker.cancel(getApplication()) }
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            val purgedCount = repository.purgeExpiredRecords()
            if (purgedCount > 0) {
                _snackbarMessage.value = "$purgedCount ringkasan tersimpan (>14 hari) otomatis dihapus."
            }
            val currentPrefs = prefsFlow.first()
            runCatching {
                PromoSyncWorker.schedule(
                    context = getApplication(),
                    enabled = currentPrefs.periodicSyncEnabled,
                    intervalHours = currentPrefs.periodicIntervalHours
                )
            }
            runCatching { ExpiryReminderWorker.schedule(getApplication()) }
            // Radar Global: jadwal latar belakang + sinkron sumber yang jatuh tempo saat app dibuka.
            runCatching { startIntelOnAppOpen(getApplication()) }
            // Promo dan berita dari situs resmi berjalan sendiri, tidak menunggu Threads.
            launch { smart.syncOfficialFeeds(userAsked = false) }
            // Restore active saved account cookie to WebView CookieManager seamlessly
            currentPrefs.activeAccount?.cookieHeader?.takeIf { it.isNotBlank() }?.let { cookieStr ->
                applyCookieHeaderToWebView(cookieStr)
                _isThreadsLoggedIn.value = true
            }
            if (feedFlow.first().isEmpty()) {
                triggerSync(customKeyword = null)
            } else if (currentPrefs.periodicSyncEnabled && System.currentTimeMillis() - currentPrefs.lastSyncMillis >= STALE_ON_OPEN_MS) {
                // Baru dibuka dan datanya sudah lama: langsung ambil yang lengkap, jangan menunggu giliran.
                startSync(searchText = null, depth = SyncDepth.FULL, isQuiet = true, isPriority = false)
            }
        }

        // High-frequency real-time clock (15s) + silent live auto-sync (30s / 1m / 5m) while app is open
        viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                val now = System.currentTimeMillis()
                _clockMillis.value = now
                maybeProcessAiQueueInForeground()
                val currentPrefs = prefsFlow.first()
                val keyword = _searchQuery.value.takeUnless { PromoSearch.parse(it).isEmpty }
                val intervalMs = (currentPrefs.liveRefreshSeconds.coerceAtLeast(15) * 1_000L)
                    .coerceAtLeast(if (keyword != null) SEARCH_REPEAT_MS else 0L)
                if (currentPrefs.periodicSyncEnabled && now - currentPrefs.lastSyncMillis >= intervalMs) {
                    // Biasanya ringan (bergiliran topik); yang lengkap tiap beberapa menit.
                    val depth = if (keyword == null && now - lastFullSyncMillis >= FULL_SYNC_INTERVAL_MS) SyncDepth.FULL else SyncDepth.LIGHT
                    startSync(keyword, depth, isQuiet = true, isPriority = false)
                }
            }
        }
    }

    /** Filter kategori di atas feed. Tab bawah ikut berpindah ke tempat kategori itu berada. */
    fun selectCategory(category: FeedCategory) {
        _selection.value = FeedSelection(category.tab, category)
    }

    /** Bagian bawah feed hampir tercapai: buka halaman berikutnya, atau cari konten baru bila semuanya sudah tampil. */
    fun loadMoreFeed() {
        val state = screenState.value
        if (state.visibleFeed.size < state.filteredFeed.size) {
            smart.reveal(state.feedKey, state.sessionId, state.visibleFeed.size + FEED_PAGE_SIZE)
        } else if (state.isFeedReady && state.filteredFeed.isNotEmpty()) {
            fetchMore(state)
        }
    }

    /** Pastikan artikel yang terakhir dibaca ikut terbuka, supaya feed bisa digulir ke sana. */
    fun revealUpTo(itemId: String) {
        val state = screenState.value
        val index = state.filteredFeed.indexOfFirst { it.id == itemId }
        if (index >= state.visibleFeed.size) smart.reveal(state.feedKey, state.sessionId, (index / FEED_PAGE_SIZE + 1) * FEED_PAGE_SIZE)
    }

    /** Satu kali per daftar lalu jeda, supaya ujung feed tidak membanjiri sumber dengan permintaan berulang. */
    private fun fetchMore(state: RadarScreenState, userAsked: Boolean = false) {
        val key = state.feedKey
        val now = System.currentTimeMillis()
        val current = _feedTail.value
        if (current.status == FeedTail.Status.LOADING) return
        if (!userAsked && now - (lastTailFetchMillis[key] ?: 0L) < TAIL_COOLDOWN_MS) {
            if (current.key != key) _feedTail.value = FeedTail(key, FeedTail.Status.END)
            return
        }
        lastTailFetchMillis[key] = now
        viewModelScope.launch {
            _feedTail.value = FeedTail(key, FeedTail.Status.LOADING)
            triggerSync(customKeyword = state.searchQuery.takeIf { it.isNotBlank() }, silentAuto = true)
            activeSyncJob?.join()
            _feedTail.value = lastSyncError?.let { FeedTail(key, FeedTail.Status.ERROR, it) } ?: FeedTail(key, FeedTail.Status.END)
        }
    }

    fun retryFeedTail() = fetchMore(screenState.value, userAsked = true)

    fun selectTab(tab: AppTab) {
        _selection.value = FeedSelection(tab, tab.category ?: _selection.value.category)
        if (tab == AppTab.SAVED) {
            viewModelScope.launch {
                val purged = repository.purgeExpiredRecords()
                if (purged > 0) {
                    _snackbarMessage.value = "$purged ringkasan tersimpan (>14 hari) otomatis dihapus."
                }
            }
        }
    }

    fun selectAiMode(mode: AiMode) {
        _aiMode.value = mode
    }

    fun selectSortMode(mode: SortMode) {
        val selection = _selection.value
        viewModelScope.launch {
            repository.setCategorySortMode(selection.sortSection, mode)
            val sectionLabel = when (selection.sortSection) {
                "FOR_YOU" -> "For You, Berita & Belanja"
                "MALL" -> "Mall"
                "PROMO" -> "Promo, Makan, Voucher & Flash Sale"
                "GRATISAN" -> "Gratisan & Giveaway"
                else -> "AI Terkini"
            }
            _snackbarMessage.value = "Urutan $sectionLabel: ${mode.label}"
        }
    }

    fun toggleAllFreeFilter() {
        _onlyAllFree.value = !_onlyAllFree.value
    }

    fun toggleMyThreadsFilter() {
        _onlyMyThreads.value = !_onlyMyThreads.value
    }

    fun toggleJustUploadedFilter() {
        _onlyJustUploaded.value = !_onlyJustUploaded.value
    }

    /** Data di HP langsung tersaring; setelah berhenti mengetik sebentar, kata itu juga dicari di internet. */
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        val keyword = query.trim()
        if (keyword.length < MIN_ONLINE_SEARCH_CHARS || PromoSearch.parse(keyword).isEmpty) return
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val (last, at) = lastOnlineSearch ?: ("" to 0L)
            if (last.equals(keyword, ignoreCase = true) && System.currentTimeMillis() - at < SEARCH_REPEAT_MS) return@launch
            startSync(keyword, SyncDepth.FULL, isQuiet = true, isPriority = true)
        }
    }

    /** Tombol cari di keyboard. Tanpa kata yang bisa dicari, sama dengan menekan Sync. */
    fun submitSearch() {
        searchJob?.cancel()
        startSync(_searchQuery.value, SyncDepth.FULL, isQuiet = false, isPriority = true)
    }

    fun selectEffort(effort: EffortLevel?) {
        _selectedEffort.value = if (_selectedEffort.value == effort) null else effort
    }

    fun selectAiProvider(provider: AiProviderId) {
        viewModelScope.launch {
            repository.setPreferredAiProvider(provider)
            val guard = prefsStore.readGuard()
            _snackbarMessage.value = when {
                provider.isRemote && guard.isBlocked(provider) ->
                    "${provider.label} sedang dinonaktifkan (terdeteksi berbayar). AI gratis lain dipakai dulu."
                provider == AiProviderId.AI_9 && !guard.firebaseNoBillingConfirmed ->
                    "AI-9 terkunci sampai paket Spark (tanpa billing) dikonfirmasi di Pengaturan. AI gratis lain dipakai dulu."
                provider == AiProviderId.AI_10 && !guard.gateway.accepted ->
                    "AI-10 belum aktif. Nyalakan \"AI gratis Kilo\" di Pengaturan AI; AI gratis lain dipakai dulu."
                else -> "Mode AI aktif: ${provider.label}"
            }
        }
    }

    /** Pengguna menyatakan proyek Firebase di paket Spark (tanpa akun billing). */
    fun setFirebaseNoBillingConfirmed(confirmed: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            prefsStore.updateGuard { FreeAiPolicy.setFirebaseNoBillingConfirmed(it, confirmed, now) }
            _snackbarMessage.value = if (confirmed) {
                "AI-9 dibuka: maks ${FreeAiPolicy.FIREBASE_DAILY_CAP} panggilan/hari, berhenti otomatis bila ada tanda billing."
            } else {
                "AI-9 dikunci lagi. Hanya AI tanpa akun yang dipakai."
            }
        }
    }

    /** Pengguna mengizinkan (atau mencabut izin) teks postingan publik dan pertanyaannya dikirim ke gerbang Kilo. */
    fun setGatewayAccepted(accepted: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            prefsStore.updateGuard { it.copy(gateway = GatewayPolicy.setAccepted(it.gateway, accepted, now)) }
            if (!accepted) {
                _snackbarMessage.value = "AI gratis Kilo dimatikan. Tidak ada teks yang dikirim ke sana lagi."
                return@launch
            }
            _snackbarMessage.value = "Mengecek daftar model gratis Kilo..."
            runCatching { freeAiRouter.refreshCatalogIfDue(force = true) }
            val gateway = prefsStore.readGuard().gateway
            _snackbarMessage.value = when {
                gateway.lastSuccessMillis >= now && gateway.models.isNotEmpty() ->
                    "AI gratis aktif: ${gateway.models.size} model siap merapikan promo dan menjawab chat."
                gateway.lastSuccessMillis >= now -> "Saat ini tidak ada model Kilo yang semua harganya nol. Dicek lagi otomatis."
                else -> "Daftar model belum bisa dibuka. Dicoba lagi otomatis saat internet lancar."
            }
            // Kartu yang sudah tampil ikut dirapikan, tidak menunggu sinkronisasi berikutnya.
            if (gateway.models.isNotEmpty()) startSync(searchText = null, depth = SyncDepth.FULL, isQuiet = true, isPriority = false)
        }
    }

    /** "Nanti": tawarannya tidak muncul lagi, tetapi tetap bisa dinyalakan di Pengaturan AI. */
    fun dismissGatewayOffer() {
        viewModelScope.launch { prefsStore.updateGuard { it.copy(gateway = it.gateway.copy(offerDismissed = true)) } }
    }

    /** Aktifkan lagi penyedia yang dinonaktifkan otomatis (keputusan pengguna sendiri). */
    fun reenableAiProvider(provider: AiProviderId) {
        viewModelScope.launch {
            prefsStore.updateGuard { FreeAiPolicy.reenable(it, provider) }
            _snackbarMessage.value = "${provider.label} diaktifkan lagi. Dinonaktifkan otomatis bila tanda berbayar muncul lagi."
        }
    }

    /** Cek katalog AI gratis sekarang (deteksi model yang berubah jadi berbayar). */
    fun checkFreeAiCatalogNow() {
        viewModelScope.launch {
            val ok = runCatching { freeAiRouter.refreshCatalogIfDue(force = true) }.getOrDefault(false)
            val guard = prefsStore.readGuard()
            _snackbarMessage.value = if (ok) {
                val blocked = guard.blocks.size
                val ready = AiProviderId.entries.count { it.isRemote && guard.isUsable(it) }
                if (blocked == 0) "Katalog dicek: $ready AI cloud gratis bisa dipakai." else "Katalog dicek: $blocked penyedia dinonaktifkan."
            } else {
                guard.lastCatalogResult.ifBlank { "Katalog belum bisa dicek. Status penyedia tidak diubah." }
            }
        }
    }

    fun toggleHideSoldOut() {
        viewModelScope.launch {
            val current = screenState.value.prefs.hideSoldOut
            repository.setHideSoldOut(!current)
        }
    }

    fun openDetail(item: PromoItem) {
        _selectedPromo.value = item
        smart.record(item, FeedAction.OPEN)
    }

    fun closeDetail() {
        _selectedPromo.value = null
        if (!_recheck.value.isRunning) _recheck.value = RecheckState()
    }

    /** Tombol "Cek ulang" di detail: baca lagi sumber aslinya, lalu nilai lagi statusnya. */
    fun recheckPromo(item: PromoItem) {
        if (_recheck.value.isRunning) return
        _recheck.value = RecheckState(item.id, isRunning = true)
        viewModelScope.launch {
            _recheck.value = try {
                repository.recheck(item).fold(
                    onSuccess = { RecheckState(item.id, message = "Sudah diperiksa: ${it.verification.status.label}.", updated = it.item) },
                    onFailure = { RecheckState(item.id, message = it.localizedMessage ?: "Sumbernya belum bisa diperiksa.") }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                RecheckState(item.id, message = "Sumbernya belum bisa diperiksa. Status terakhir tidak diubah.")
            }
        }
    }

    fun openAddSheet(prefillText: String = "") {
        if (prefillText.isNotBlank()) {
            _sharedDraftText.value = prefillText
        }
        _manualState.value = OperationUiState.Idle
        _showAddSheet.value = true
    }

    fun closeAddSheet() {
        _showAddSheet.value = false
        _sharedDraftText.value = ""
        _manualState.value = OperationUiState.Idle
    }

    fun openSettingsSheet() {
        _showSettingsSheet.value = true
    }

    fun closeSettingsSheet() {
        _showSettingsSheet.value = false
    }

    fun openCodeExportDialog() {
        _showCodeExportDialog.value = true
    }

    fun closeCodeExportDialog() {
        _showCodeExportDialog.value = false
    }

    fun openChatbotSheet() {
        _showChatbotSheet.value = true
        if (_chatMessages.value.isEmpty() && _chatbotState.value == ChatbotUiState.Idle) {
            sendChatMessage(OPENING_PROMPT)
        }
    }

    fun closeChatbotSheet() {
        _showChatbotSheet.value = false
    }

    /**
     * Minta jawaban chatbot dari AI cloud GRATIS. Jika belum ada yang siap, MENUNGGU sampai penyedia
     * gratis berikutnya siap (maks [FreeAiPolicy.MAX_CHAT_WAIT_MS]) lalu mencoba lagi; tidak pernah
     * pindah ke jalur berbayar. Melempar [NoFreeAiAvailableException] bila menunggu tidak membantu.
     */
    private suspend fun requestChatReplyWaitingForFree(
        prompt: String,
        history: List<ApkChatMessage>,
        feed: List<PromoItem>,
        saved: List<PromoItem>,
        assistantMsgId: String,
        onChunk: (accumulatedText: String, modelName: String) -> Unit
    ): Pair<String, String> {
        val waitStartedAt = System.currentTimeMillis()
        // Pastikan daftar model gratis tanpa akun masih segar sebelum memilih penyedia.
        runCatching { freeAiRouter.refreshCatalogIfDue() }
        while (true) {
            try {
                return aiChatbotRepository.streamApkSummaryReply(
                    userPrompt = prompt,
                    history = history,
                    allFeedItems = feed,
                    savedItems = saved,
                    preferredProvider = screenState.value.prefs.preferredAiProvider,
                    onChunk = onChunk
                )
            } catch (e: NoFreeAiAvailableException) {
                val retryAt = e.retryAtMillis
                if (retryAt == null || retryAt - waitStartedAt > FreeAiPolicy.MAX_CHAT_WAIT_MS) throw e
                _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantMsgId }
                val waitFrom = System.currentTimeMillis()
                _chatbotState.value = ChatbotUiState.WaitingForFreeAi(
                    startedAtMillis = waitFrom,
                    untilMillis = retryAt.coerceAtLeast(waitFrom + 1_000L),
                    reason = e.reason,
                    lastUserPrompt = prompt
                )
                delay((retryAt - waitFrom).coerceAtLeast(1_000L))
                _chatbotState.value = ChatbotUiState.Loading()
            }
        }
    }

    /**
     * Aplikasi terbuka dan ada AI cloud gratis yang siap: jawab SATU permintaan antrean (jatah 1/45 detik
     * dibagi dengan chat & sinkronisasi). Tidak jalan saat chat sedang dipakai.
     */
    private fun maybeProcessAiQueueInForeground() {
        if (queueJob?.isActive == true || activeChatJob?.isActive == true) return
        val status = cloudStatus.value
        if (status.mode != CloudMode.READY) return
        queueJob = viewModelScope.launch {
            if (SafeAiQueue.pending(prefsStore.readGuard()).isEmpty()) return@launch
            val now = System.currentTimeMillis()
            runCatching {
                safeAiQueueProcessor.process(
                    feed = sortFeedItems(feedFlow.first(), SortMode.NEWEST, now),
                    saved = savedFlow.first(),
                    maxItems = 1,
                    maxWaitMs = 0L
                )
            }
        }
    }

    /**
     * OFFLINE DEGRADED MODE untuk chat: tidak ada AI cloud gratis. Jangan berpura-pura AI generatif bekerja:
     * tampilkan jawaban tersimpan (cache) atau ringkasan/pencarian dari data di HP dengan label jelas,
     * lalu simpan pertanyaan di antrean aman agar dijawab saat AI gratis pulih.
     */
    private suspend fun deliverDegradedChatAnswer(
        prompt: String,
        history: List<ApkChatMessage>,
        assistantMsgId: String,
        cause: NoFreeAiAvailableException
    ) {
        val now = System.currentTimeMillis()
        val prefs = prefsFlow.first()
        val offlineByChoice = prefs.preferredAiProvider == AiProviderId.AI_OFFLINE
        // Jawaban lama soal "terbaru hari ini" sudah basi; data di HP lebih segar.
        val cached = AiAnswerCache.lookup(prefs.freeAiGuard, prompt, now)
            ?.takeIf {
                // "Besok" yang dijawab sebelum tengah malam sudah berarti hari lain.
                val isSameDay = MallHuntConstants.currentWibDateIso(it.atMillis) == MallHuntConstants.currentWibDateIso(now)
                isSameDay && now - it.atMillis <= CACHED_ANSWER_FRESH_MS && ChatContext.isSelfContained(prompt, history)
            }
        val (body, label) = if (cached != null) {
            OfflineDigest.withPhoneNews(cached.answer, prompt, feedFlow.first(), now) to "Jawaban tersimpan · ${cached.provider} · ${MallHuntConstants.formatClockWib(cached.atMillis)} WIB (bukan jawaban baru)"
        } else {
            OfflineDigest.answer(prompt, sortFeedItems(feedFlow.first(), SortMode.NEWEST, now), savedFlow.first(), now, history) to
                OfflineDigest.BADGE
        }
        val note = if (offlineByChoice) {
            "Mode AI Offline dipilih, jadi AI cloud tidak dipakai."
        } else {
            var outcome: EnqueueResult? = null
            prefsStore.updateGuard { state ->
                val result = SafeAiQueue.enqueue(state, prompt, now, id = "${now}_${prompt.hashCode()}")
                outcome = result
                if (result is EnqueueResult.Queued) result.state else state
            }
            val reason = cause.reason.take(140)
            when (val r = outcome) {
                is EnqueueResult.Queued, is EnqueueResult.AlreadyQueued -> {
                    runCatching { FreeAiRecoveryWorker.schedule(getApplication(), cause.retryAtMillis) }
                    "☁️ AI cloud gratis sedang tidak tersedia ($reason). Pertanyaan disimpan di antrean dan dijawab " +
                        "otomatis saat pulih — tanpa biaya."
                }
                is EnqueueResult.Rejected -> "☁️ AI cloud gratis sedang tidak tersedia ($reason). Tidak dimasukkan antrean: ${r.reason}."
                null -> "☁️ AI cloud gratis sedang tidak tersedia ($reason)."
            } + if (prefs.freeAiGuard.gateway.accepted) "" else "\n\nBiar dijawab AI sungguhan, nyalakan AI gratis Kilo di Pengaturan AI."
        }
        val message = ApkChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "$body\n\n$note",
            timestampMillis = now,
            modelUsed = label
        )
        _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantMsgId } + message
        _chatbotState.value = ChatbotUiState.Idle
    }

    /** Ringkasan 30 hari terakhir (gaya skill last30days). */
    fun summarizeLast30Days() = sendChatMessage(OfflineDigest.LAST30_PROMPT)

    /** Batalkan menunggu AI gratis; pertanyaan bisa dikirim ulang kapan saja. */
    fun cancelChatWait() {
        val waiting = _chatbotState.value as? ChatbotUiState.WaitingForFreeAi ?: return
        activeChatJob?.cancel()
        _chatbotState.value = ChatbotUiState.Error(
            message = "Menunggu AI gratis dibatalkan. Tidak ada biaya yang terpakai.",
            lastUserPrompt = waiting.lastUserPrompt
        )
    }

    fun resetChatbot() {
        activeChatJob?.cancel()
        _chatMessages.value = emptyList()
        _chatbotState.value = ChatbotUiState.Idle
        sendChatMessage(OPENING_PROMPT)
    }

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        if (_chatbotState.value is ChatbotUiState.Loading ||
            _chatbotState.value is ChatbotUiState.Streaming ||
            _chatbotState.value is ChatbotUiState.WaitingForFreeAi
        ) {
            return
        }

        val now = System.currentTimeMillis()
        val priorHistory = _chatMessages.value
        val userMsg = ApkChatMessage(
            id = "u_${now}_${priorHistory.size}",
            isUser = true,
            text = prompt,
            timestampMillis = now
        )
        val assistantMsgId = "a_${now + 1}_${priorHistory.size + 1}"
        _chatMessages.value = priorHistory + userMsg
        _chatbotState.value = ChatbotUiState.Loading()

        activeChatJob = viewModelScope.launch {
            try {
                searchBeforeAnswering(prompt, priorHistory)
                val allFeedSnapshot = sortFeedItems(feedFlow.first(), SortMode.NEWEST, now)
                val savedSnapshot = savedFlow.first()

                val (finalText, modelUsed) = requestChatReplyWaitingForFree(
                    prompt = prompt,
                    history = priorHistory,
                    feed = allFeedSnapshot,
                    saved = savedSnapshot,
                    assistantMsgId = assistantMsgId
                ) { accumulated, activeModel ->
                    if (accumulated.isNotEmpty()) {
                        _chatbotState.value = ChatbotUiState.Streaming
                        val updatedBot = ApkChatMessage(
                            id = assistantMsgId,
                            isUser = false,
                            text = accumulated,
                            timestampMillis = System.currentTimeMillis(),
                            modelUsed = activeModel,
                            isStreaming = true
                        )
                        val currentList = _chatMessages.value
                        val existingIdx = currentList.indexOfFirst { it.id == assistantMsgId }
                        _chatMessages.value = if (existingIdx >= 0) {
                            currentList.toMutableList().apply { set(existingIdx, updatedBot) }
                        } else {
                            currentList + updatedBot
                        }
                    }
                }

                val completedBot = ApkChatMessage(
                    id = assistantMsgId,
                    isUser = false,
                    text = finalText,
                    timestampMillis = System.currentTimeMillis(),
                    modelUsed = modelUsed,
                    isStreaming = false
                )
                val currentList = _chatMessages.value
                val existingIdx = currentList.indexOfFirst { it.id == assistantMsgId }
                _chatMessages.value = if (existingIdx >= 0) {
                    currentList.toMutableList().apply { set(existingIdx, completedBot) }
                } else {
                    currentList + completedBot
                }
                _chatbotState.value = ChatbotUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e("RadarViewModel", "Chatbot timeout", e)
                _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantMsgId }
                _chatbotState.value = ChatbotUiState.Error(
                    message = "Permintaan AI melebihi batas waktu. Coba kirim ulang.",
                    lastUserPrompt = prompt
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoFreeAiAvailableException) {
                deliverDegradedChatAnswer(prompt, priorHistory, assistantMsgId, e)
            } catch (e: Exception) {
                Log.e("RadarViewModel", "Chatbot AI failure", e)
                _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantMsgId }
                _chatbotState.value = ChatbotUiState.Error(
                    message = e.localizedMessage ?: "Gagal menghubungi chatbot AI gratis.",
                    lastUserPrompt = prompt
                )
            }
        }
    }

    /** Pertanyaannya soal hal yang belum banyak ada di HP, atau datanya sudah lama: ambil dulu dari internet sebentar, baru dijawab. */
    private suspend fun searchBeforeAnswering(prompt: String, history: List<ApkChatMessage>) {
        val feed = feedFlow.first()
        val now = System.currentTimeMillis()
        val isStale = now - prefsFlow.first().lastSyncMillis >= FULL_SYNC_INTERVAL_MS
        val topic = withContext(Dispatchers.Default) { ChatContext.missingTopic(prompt, history, feed, now, isStale) }
        if (topic == null) {
            if (isStale && withContext(Dispatchers.Default) { ChatContext.needsWholeFeed(prompt, history, feed, now) }) waitForFreshFeed()
            return
        }
        val (last, at) = lastOnlineSearch ?: ("" to 0L)
        // "Promo mcd" lalu "yang paling murah?" masih soal mcd, dan itu baru saja dicari.
        val isSameTopic = PromoSearch.parse(last).specificText == PromoSearch.parse(topic).specificText
        if (isSameTopic && System.currentTimeMillis() - at < SEARCH_REPEAT_MS) return
        _chatbotState.value = ChatbotUiState.Loading("Mencari \"${topic.take(40)}\" yang terbaru di internet...")
        withTimeoutOrNull(CHAT_SEARCH_TIMEOUT_MS) {
            val found = repository.syncFromThreads(searchKeyword = topic, depth = SyncDepth.FULL, useCloudAi = false) {}
            if (found.isSuccess) lastOnlineSearch = topic to System.currentTimeMillis()
        }
        _chatbotState.value = ChatbotUiState.Loading()
    }

    /** Chat dibuka begitu aplikasi dibuka: tunggu sinkronisasinya sebentar, supaya "yang terbaru" bukan data kemarin. */
    private suspend fun waitForFreshFeed() {
        if (prefsFlow.first().periodicSyncEnabled) startSync(searchText = null, depth = SyncDepth.FULL, isQuiet = true, isPriority = false)
        val sync = activeSyncJob?.takeIf { it.isActive } ?: return
        _chatbotState.value = ChatbotUiState.Loading("Mengambil yang terbaru dulu...")
        withTimeoutOrNull(CHAT_SEARCH_TIMEOUT_MS) { sync.join() }
        _chatbotState.value = ChatbotUiState.Loading()
    }

    fun openThreadsLogin() {
        _threadsBrowserRequest.value = ThreadsBrowserRequest(
            url = "https://www.threads.com/login",
            title = "Akun Threads-ku",
            isAddingNewAccount = false
        )
    }

    fun openThreadsAddSecondAccount() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        _threadsBrowserRequest.value = ThreadsBrowserRequest(
            url = "https://www.threads.com/login",
            title = "Tambah Akun Threads",
            isAddingNewAccount = true
        )
    }

    fun openThreadsInApp(url: String, title: String = "Threads") {
        _threadsBrowserRequest.value = ThreadsBrowserRequest(
            url = url,
            title = title,
            isAddingNewAccount = false
        )
    }

    fun closeThreadsBrowser() {
        _threadsBrowserRequest.value = null
        val activeCookie = screenState.value.prefs.activeAccount?.cookieHeader
        _isThreadsLoggedIn.value = repository.isThreadsLoggedIn(activeCookie)
    }

    fun onThreadsLoginDetected(detectedHandle: String, cookieHeader: String) {
        viewModelScope.launch {
            val existingAccounts = screenState.value.prefs.threadsAccounts
            val cleanHandle = detectedHandle.trim().removePrefix("@").ifBlank {
                "akun_${existingAccounts.size + 1}"
            }
            val account = ThreadsAccountProfile(
                id = "th_acc_${cleanHandle.lowercase()}",
                handle = "@$cleanHandle",
                displayName = "@$cleanHandle",
                cookieHeader = cookieHeader
            )
            repository.saveThreadsAccount(account, makeActive = true)
            _isThreadsLoggedIn.value = true
            _threadsBrowserRequest.value = null
            _snackbarMessage.value = "Akun ${account.handle} terhubung ke Threads-ku!"
            val customQuery = _searchQuery.value.takeIf { it.isNotBlank() }
            triggerSync(customKeyword = customQuery)
        }
    }

    fun switchThreadsAccount(accountId: String) {
        viewModelScope.launch {
            val target = screenState.value.prefs.threadsAccounts.firstOrNull { it.id == accountId } ?: return@launch
            if (target.cookieHeader.isNotBlank()) {
                applyCookieHeaderToWebView(target.cookieHeader)
            }
            repository.switchThreadsAccount(target.id)
            _isThreadsLoggedIn.value = true
            _snackbarMessage.value = "Beralih ke akun ${target.handle}. Menyinkronkan Threads-ku..."
            val customQuery = _searchQuery.value.takeIf { it.isNotBlank() }
            triggerSync(customKeyword = customQuery)
        }
    }

    fun removeThreadsAccount(accountId: String) {
        viewModelScope.launch {
            val wasActive = screenState.value.prefs.activeAccount?.id == accountId
            repository.removeThreadsAccount(accountId)
            val nextActive = prefsFlow.first().activeAccount
            if (wasActive) {
                runCatching {
                    val cm = CookieManager.getInstance()
                    cm.removeAllCookies(null)
                    if (nextActive != null && nextActive.cookieHeader.isNotBlank()) {
                        applyCookieHeaderToWebView(nextActive.cookieHeader)
                    } else {
                        cm.flush()
                    }
                }
            }
            _isThreadsLoggedIn.value = nextActive != null || repository.isThreadsLoggedIn()
            _snackbarMessage.value = "Akun Threads dihapus dari daftar."
        }
    }

    fun logoutThreads() {
        viewModelScope.launch {
            val activeId = screenState.value.prefs.activeAccount?.id
            if (activeId != null) {
                repository.removeThreadsAccount(activeId)
            }
            val nextActive = prefsFlow.first().activeAccount
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                if (nextActive != null && nextActive.cookieHeader.isNotBlank()) {
                    applyCookieHeaderToWebView(nextActive.cookieHeader)
                } else {
                    cm.flush()
                }
            }
            _isThreadsLoggedIn.value = nextActive != null || repository.isThreadsLoggedIn()
            _snackbarMessage.value = "Sesi akun Threads aktif telah keluar."
        }
    }

    private fun applyCookieHeaderToWebView(cookieHeader: String) {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cm.removeAllCookies(null)
            cookieHeader.split(";").forEach { rawPair ->
                val pair = rawPair.trim()
                if (pair.contains("=")) {
                    cm.setCookie("https://www.threads.com", "$pair; Path=/; Secure")
                    cm.setCookie("https://www.threads.net", "$pair; Path=/; Secure")
                }
            }
            cm.flush()
        }
    }

    fun handleIncomingShareText(sharedText: String) {
        if (sharedText.isBlank()) return
        // Teks dari aplikasi lain dibatasi supaya tempelan raksasa tidak membekukan form.
        openAddSheet(prefillText = sharedText.trim().take(MAX_SHARED_TEXT_CHARS))
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun preloadLocalModel(modelId: String? = null) {
        viewModelScope.launch {
            val result = repository.preloadLocalModel(modelId)
            result.onSuccess {
                _snackbarMessage.value = "Model AI lokal Transformers.js siap digunakan."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal mengunduh model lokal."
            }
        }
    }

    fun saveAiAndScraperSettings(updated: UserPrefs) {
        viewModelScope.launch {
            repository.saveSettings(updated)
            smart.syncPush(updated.notifyNewPromos)
            PromoSyncWorker.schedule(
                context = getApplication(),
                enabled = updated.periodicSyncEnabled,
                intervalHours = updated.periodicIntervalHours
            )
            _showSettingsSheet.value = false
            val freqStr = if (updated.liveRefreshSeconds >= 60) {
                "${updated.liveRefreshSeconds / 60} menit"
            } else {
                "${updated.liveRefreshSeconds} detik"
            }
            _snackbarMessage.value = if (updated.periodicSyncEnabled) {
                "Pengaturan disimpan. Auto-update live tiap $freqStr aktif."
            } else {
                "Pengaturan tersimpan."
            }
        }
    }

    /** Tarik untuk menyegarkan dan tombol Sync; [silentAuto] = pembaruan diam-diam. */
    fun triggerSync(customKeyword: String? = null, silentAuto: Boolean = false) =
        startSync(customKeyword, SyncDepth.FULL, isQuiet = silentAuto, isPriority = !silentAuto)

    /**
     * [isPriority]: permintaan pengguna (Sync, pencarian) menghentikan sinkronisasi yang sedang jalan; pembaruan otomatis
     * selalu mengalah. [isQuiet]: tanpa bilah kemajuan dan pesan.
     */
    private fun startSync(searchText: String?, depth: SyncDepth, isQuiet: Boolean, isPriority: Boolean) {
        val keyword = searchText?.trim()?.takeUnless { PromoSearch.parse(it).isEmpty }
        val isRunning = activeSyncJob?.isActive == true
        if (isRunning && !isPriority) return
        // Tombol Sync ditekan berkali-kali: yang sedang jalan sudah mengerjakan hal yang sama.
        if (isRunning && _syncState.value is OperationUiState.Loading && keyword == syncKeyword) return
        activeSyncJob?.cancel()
        val ticket = ++syncTicket
        syncKeyword = keyword
        _isLiveAutoSyncing.value = isQuiet
        _isSearchingOnline.value = keyword != null
        _syncState.value = if (isQuiet) OperationUiState.Idle else OperationUiState.Loading("Menyinkronkan Threads & Threads-ku...")

        activeSyncJob = viewModelScope.launch {
            var failure: String? = null
            launch { smart.syncOfficialFeeds(userAsked = !isQuiet) }
            try {
                val result = repository.syncFromThreads(
                    searchKeyword = keyword,
                    focus = when {
                        keyword != null -> null
                        _selection.value.tab == AppTab.MAKAN -> SyncFocus.FOOD
                        _selection.value.tab == AppTab.AI && _aiMode.value == AiMode.REFERRAL -> SyncFocus.CLAUDE_REFERRAL
                        else -> null
                    },
                    depth = depth,
                    onProgress = { msg -> if (!isQuiet && ticket == syncTicket) _syncState.value = OperationUiState.Loading(msg) }
                )
                val now = System.currentTimeMillis()
                result.onSuccess { outcome ->
                    if (keyword != null) lastOnlineSearch = keyword to now else if (depth == SyncDepth.FULL) lastFullSyncMillis = now
                    _clockMillis.value = now
                    if (!isQuiet) {
                        // Pengguna sendiri yang menyegarkan, jadi susun ulang dari atas dengan konten barunya.
                        smart.restartAll()
                        _snackbarMessage.value = syncMessage(outcome, keyword)
                    }
                }.onFailure { err -> failure = err.localizedMessage ?: "Gagal mengambil data Threads." }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                failure = t.localizedMessage ?: "Terjadi kendala saat menyinkronkan Threads."
            } finally {
                // Hanya sinkronisasi terakhir yang boleh membereskan status; yang digantikan sudah tidak berhak.
                if (ticket == syncTicket) {
                    lastSyncError = failure
                    _isLiveAutoSyncing.value = false
                    _isSearchingOnline.value = false
                    _syncState.value = failure?.takeIf { !isQuiet }?.let { OperationUiState.Error(it) } ?: OperationUiState.Idle
                }
            }
        }
    }

    private fun syncMessage(outcome: SyncOutcome, keyword: String?): String = when {
        keyword != null && outcome.detectedPromos > 0 -> "${outcome.detectedPromos} hasil terbaru untuk \"${keyword.take(40)}\"."
        keyword != null -> "Belum ada postingan baru yang cocok dengan \"${keyword.take(40)}\"."
        outcome.newItems.isNotEmpty() -> "${outcome.newItems.size} postingan baru masuk."
        outcome.detectedPromos > 0 -> "Sudah yang terbaru. ${outcome.detectedPromos} promo dicek ulang."
        else -> "Diambil ${outcome.fetchedPosts} postingan (${outcome.diagnostic})."
    }

    fun analyzeManualInput(rawTextOrUrl: String, autoSave: Boolean) {
        if (_manualState.value is OperationUiState.Loading) return
        viewModelScope.launch {
            _manualState.value = OperationUiState.Loading("Menganalisis dengan AI gratis (atau AI Offline)...")
            try {
                val result = repository.analyzeManualOrUrlInput(
                    rawInput = rawTextOrUrl,
                    autoSave = autoSave,
                    onProgress = { msg ->
                        _manualState.value = OperationUiState.Loading(msg)
                    }
                )
                result.onSuccess { analyzed ->
                    _manualState.value = OperationUiState.Idle
                    closeAddSheet()
                    _snackbarMessage.value = "${analyzed.aiSourceLabel}: ${analyzed.namaEvent}"
                    _selectedPromo.value = analyzed
                }.onFailure { err ->
                    _manualState.value = OperationUiState.Error(
                        err.localizedMessage ?: "Gagal menganalisis postingan."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _manualState.value = OperationUiState.Error(
                    e.localizedMessage ?: "Gagal memproses analisis."
                )
            }
        }
    }

    fun updateStockStatus(item: PromoItem, newStatus: StockStatus) {
        viewModelScope.launch {
            repository.updateStockStatus(item.id, newStatus)
            if (_selectedPromo.value?.id == item.id) {
                _selectedPromo.value = item.copy(statusStok = newStatus)
            }
        }
    }

    fun toggleSave(item: PromoItem) {
        viewModelScope.launch {
            val savedNow = repository.toggleSave(item)
            smart.record(item, if (savedNow) FeedAction.SAVE else FeedAction.UNSAVE)
            if (_selectedPromo.value?.id == item.id) {
                val now = System.currentTimeMillis()
                _selectedPromo.value = item.copy(
                    isSaved = savedNow,
                    savedAtMillis = if (savedNow) now else null,
                    expiresAtMillis = if (savedNow) now + MallHuntConstants.SAVED_TTL_MILLIS else null
                )
            }
            _snackbarMessage.value = if (savedNow) {
                "Disimpan ke Tersimpan (auto-hapus dalam 14 hari)."
            } else {
                "Dihapus dari daftar Tersimpan."
            }
        }
    }

    fun deleteSaved(item: PromoItem) {
        viewModelScope.launch {
            repository.deleteSaved(item.id)
            if (_selectedPromo.value?.id == item.id) {
                _selectedPromo.value = null
            }
            _snackbarMessage.value = "Ringkasan dihapus."
        }
    }

    private fun isAllFreeMatch(item: PromoItem): Boolean {
        if (item.kategori == KategoriPromo.FREEBIES || item.kategori == KategoriPromo.GIVEAWAY) return true
        val lower = "${item.namaEvent} ${item.freeItem} ${item.ringkasan}".lowercase()
        return lower.contains("b1g1") || lower.contains("beli 1 gratis 1") ||
            lower.contains("gratis") || lower.contains("free")
    }

    private fun sortFeedItems(
        items: List<PromoItem>,
        mode: SortMode,
        nowMillis: Long,
        activePersonalHandle: String?,
        searchTiers: Map<String, Int> = emptyMap()
    ): List<PromoItem> = Companion.sortFeedItems(items, mode, nowMillis, activePersonalHandle, searchTiers)

    private data class FilterParams(
        val selection: FeedSelection,
        val query: String,
        val effort: EffortLevel?,
        val onlyAllFree: Boolean,
        val onlyMyThreads: Boolean,
        val onlyJustUploaded: Boolean,
        val aiMode: AiMode = AiMode.NEWS
    )

    /** Tab dan kategori dalam satu nilai, supaya layar tidak pernah menampilkan keduanya berselisih. */
    private data class FeedSelection(val tab: AppTab = AppTab.ALL, val category: FeedCategory = FeedCategory.FOR_YOU) {
        /** Bagian preferensi tempat urutannya disimpan. */
        val sortSection: String
            get() = when (tab) {
                AppTab.ALL -> "FOR_YOU"
                AppTab.MALL, AppTab.SAVED -> "MALL"
                AppTab.PROMO, AppTab.MAKAN -> "PROMO"
                AppTab.GRATISAN -> "GRATISAN"
                AppTab.AI -> "AI"
            }

        fun keyFor(aiMode: AiMode): String = when (tab) {
            AppTab.AI -> "AI_${aiMode.name}"
            AppTab.SAVED -> "SAVED"
            else -> category.name
        }
    }

    private data class ContentParams(val merged: List<PromoItem>, val saved: List<PromoItem>)

    private data class StatusParams(
        val loggedIn: Boolean,
        val autoSyncing: Boolean,
        val searchingOnline: Boolean,
        val now: Long
    )

    companion object {
        private const val MAX_SHARED_TEXT_CHARS = 20_000

        /** Banyak kartu yang ditambahkan setiap kali ujung daftar hampir tercapai. */
        const val FEED_PAGE_SIZE = 20
        private const val TAIL_COOLDOWN_MS = 90_000L

        /** Pertanyaan pembuka chatbot: ringkasan yang terbaru dan masih berlaku dari tiap bagian. */
        private const val OPENING_PROMPT = "Ringkas yang terbaru hari ini"

        private const val STALE_ON_OPEN_MS = 60_000L
        private const val FULL_SYNC_INTERVAL_MS = 10L * 60_000
        private const val SEARCH_DEBOUNCE_MS = 1_200L
        private const val CACHED_ANSWER_FRESH_MS = 3L * 60 * 60_000
        private const val SEARCH_REPEAT_MS = 3L * 60_000
        private const val MIN_ONLINE_SEARCH_CHARS = 3
        private const val CHAT_SEARCH_TIMEOUT_MS = 12_000L

        private fun isPersonal(item: PromoItem, activePersonalHandle: String?): Boolean =
            item.sourceChannel in MallHuntConstants.PERSONAL_CHANNELS ||
                (activePersonalHandle != null && item.authorHandle.equals(activePersonalHandle, ignoreCase = true))

        /** Yang masih berlaku dulu, lalu obrolan umum, terakhir yang habis atau tanggalnya sudah lewat. */
        private fun shelf(item: PromoItem, todayWibIso: String, activePersonalHandle: String?): Int = when {
            PromoPeriod.hasEnded(item, todayWibIso) -> 2
            item.cachedSection == "SOSIAL" && !isPersonal(item, activePersonalHandle) -> 1
            else -> 0
        }

        fun engagementScore(item: PromoItem): Int {
            return item.likeCount.coerceAtLeast(0) +
                (item.replyCount.coerceAtLeast(0) * 3) +
                (item.repostCount.coerceAtLeast(0) * 2)
        }

        fun sortFeedItems(
            items: List<PromoItem>,
            mode: SortMode,
            nowMillis: Long = System.currentTimeMillis(),
            activePersonalHandle: String? = null,
            /** Tingkat kecocokan pencarian per id (0 paling cocok); kosong bila tidak sedang mencari. */
            searchTiers: Map<String, Int> = emptyMap()
        ): List<PromoItem> {
            val today = MallHuntConstants.currentWibDateIso(nowMillis)
            val shelves = items.associate { it.id to shelf(it, today, activePersonalHandle) }
            val base = compareBy<PromoItem>({ shelves.getValue(it.id) }, { searchTiers[it.id] ?: 0 })
            val order = when (mode) {
                SortMode.NEWEST -> base.thenByDescending { it.eventTimestampMillis }.thenByDescending { engagementScore(it) }

                SortMode.MOST_ENGAGED -> base.thenByDescending { engagementScore(it) }
                    .thenByDescending { it.likeCount }
                    .thenByDescending { it.replyCount }
                    .thenByDescending { it.eventTimestampMillis }

                // Peringkat "Relevan" dihitung RecommendationEngine; di luar feed (tanpa konteks pengguna) padanannya campuran.
                SortMode.RECOMMENDED, SortMode.POPULAR_AND_NEWEST -> base.thenByDescending { item ->
                    val personalBoost = if (isPersonal(item, activePersonalHandle)) 2.5 else 0.0
                    val ageMinutes = ((nowMillis - item.eventTimestampMillis).coerceAtLeast(0L) / 60_000.0)
                    personalBoost + (ln(1.0 + engagementScore(item)) * 28.0) - (ageMinutes * 0.015)
                }.thenByDescending { engagementScore(it) }
                    .thenByDescending { it.eventTimestampMillis }
            }
            return items.sortedWith(order)
        }
    }
}
