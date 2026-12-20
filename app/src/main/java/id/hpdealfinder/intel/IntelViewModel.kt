package id.hpdealfinder.intel

import kotlinx.coroutines.flow.Flow
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import id.hpdealfinder.data.MallHuntConstants
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DateWindow(val label: String) {
    TODAY("Hari ini"),
    YESTERDAY("Kemarin"),
    WEEK("7 hari"),
    MONTH("30 hari"),
    SAVED("Tersimpan")
}

data class IntelFilters(
    val window: DateWindow = DateWindow.TODAY,
    val category: IntelCategory? = null,
    val reliability: Reliability? = null,
    val query: String = "",
    val limit: Int = PAGE_SIZE
)

const val PAGE_SIZE = 60

@OptIn(ExperimentalCoroutinesApi::class)
class IntelViewModel(application: Application) : AndroidViewModel(application) {

    private val db = IntelDatabase.getInstance(application)
    private val dao = db.dao()
    private val settingsRepo = IntelSettingsRepository(application)
    private val collector = IntelCollector(application, db, settingsRepo)
    private val translator by lazy { IntelTranslator() }

    private val _filters = MutableStateFlow(IntelFilters())
    val filters: StateFlow<IntelFilters> = _filters.asStateFlow()

    private val _showTranslated = MutableStateFlow(true)
    val showTranslated: StateFlow<Boolean> = _showTranslated.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _testingSourceId = MutableStateFlow<String?>(null)
    val testingSourceId: StateFlow<String?> = _testingSourceId.asStateFlow()

    private val _selectedEventId = MutableStateFlow<String?>(null)
    val selectedEventId: StateFlow<String?> = _selectedEventId.asStateFlow()

    private val _translatingEvent = MutableStateFlow(false)
    val translatingEvent: StateFlow<Boolean> = _translatingEvent.asStateFlow()

    val settings: StateFlow<IntelSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IntelSettings())

    val events: StateFlow<List<EventRow>> = _filters.flatMapLatest { f ->
        if (f.window == DateWindow.SAVED) {
            dao.observeBookmarks(f.limit)
        } else {
            val (from, to) = windowRange(f.window)
            dao.observeEvents(from, to, f.category?.name.orEmpty(), f.reliability?.name.orEmpty(), f.query.trim(), f.limit)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Jumlah event unik & artikel pada filter aktif (angka asli dari database). */
    val counts: StateFlow<Pair<Int, Int>> = _filters.flatMapLatest { f ->
        if (f.window == DateWindow.SAVED) {
            flowOf(0 to 0)
        } else {
            val (from, to) = windowRange(f.window)
            combine(
                dao.observeEventCount(from, to, f.category?.name.orEmpty(), f.reliability?.name.orEmpty(), f.query.trim()),
                dao.observeArticleCount(from, to, f.category?.name.orEmpty())
            ) { eventsCount, articles -> eventsCount to articles }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    val stats: StateFlow<IntelStats?> = dao.observeStats(todayStart())
        .map<IntelStats, IntelStats?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val sources: StateFlow<List<IntelSource>> = dao.observeSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val logs: StateFlow<List<IntelSyncLog>> = dao.observeLogs(150)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selectedArticles: StateFlow<List<IntelArticle>> = _selectedEventId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else dao.observeEventArticles(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** true hanya bila pekerjaan sinkronisasi benar-benar sedang berjalan di WorkManager. */
    val isSyncing: StateFlow<Boolean> = WorkManager.getInstance(application)
        .getWorkInfosForUniqueWorkFlow(IntelSyncWorker.UNIQUE_NOW)
        .combine(
            WorkManager.getInstance(application).getWorkInfosForUniqueWorkFlow(IntelSyncWorker.UNIQUE_PERIODIC)
        ) { now, periodic -> (now + periodic).any { it.state == WorkInfo.State.RUNNING } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        viewModelScope.launch {
            collector.ensureBuiltInSources()
        }
    }

    // ------------------------------------------------------------------ filter
    fun setWindow(window: DateWindow) = _filters.update { it.copy(window = window, limit = PAGE_SIZE) }
    fun setCategory(category: IntelCategory?) = _filters.update { it.copy(category = category, limit = PAGE_SIZE) }
    fun setReliability(reliability: Reliability?) = _filters.update { it.copy(reliability = reliability, limit = PAGE_SIZE) }
    fun setQuery(query: String) = _filters.update { it.copy(query = query, limit = PAGE_SIZE) }
    fun loadMore() = _filters.update { it.copy(limit = it.limit + PAGE_SIZE) }
    fun toggleTranslated() { _showTranslated.value = !_showTranslated.value }
    fun clearMessage() { _message.value = null }

    private inline fun MutableStateFlow<IntelFilters>.update(block: (IntelFilters) -> IntelFilters) {
        value = block(value)
    }

    // ------------------------------------------------------------------ aksi
    fun refreshNow() {
        viewModelScope.launch {
            val s = settingsRepo.snapshot()
            IntelSyncWorker.runNow(getApplication(), s, IntelSyncWorker.TRIGGER_MANUAL, force = true)
            _message.value = if (s.effectiveWifiOnly) {
                "Sinkronisasi dijadwalkan (menunggu Wi-Fi karena mode Wi-Fi saja aktif)."
            } else {
                "Sinkronisasi dimulai."
            }
        }
    }

    fun openEvent(eventId: String) {
        _selectedEventId.value = eventId
        viewModelScope.launch {
            val s = settingsRepo.snapshot()
            if (s.translationMode == TranslationMode.OFF) return@launch
            translateEventInternal(eventId, s)
        }
    }

    fun closeEvent() { _selectedEventId.value = null }

    /** Artikel satu peristiwa, dipakai untuk menyiapkan halaman tetangga saat liquid swipe. */
    fun articlesFor(eventId: String): Flow<List<IntelArticle>> = dao.observeEventArticles(eventId)

    fun retranslate(eventId: String) {
        viewModelScope.launch {
            dao.resetTranslationForEvent(eventId)
            translateEventInternal(eventId, settingsRepo.snapshot(), userRequested = true)
        }
    }

    private suspend fun translateEventInternal(eventId: String, s: IntelSettings, userRequested: Boolean = false) {
        _translatingEvent.value = true
        try {
            val done = collector.translateEvent(
                translator = translator,
                eventId = eventId,
                // Saat pengguna membuka berita, model boleh diunduh sesuai aturan Wi-Fi di pengaturan.
                allowDownload = true,
                wifiOnly = s.effectiveModelWifiOnly
            )
            if (userRequested) {
                _message.value = if (done > 0) "$done artikel diterjemahkan ulang." else
                    "Belum bisa menerjemahkan (model bahasa belum terunduh atau bahasa tidak didukung)."
            }
        } finally {
            _translatingEvent.value = false
        }
    }

    fun toggleBookmark(articleId: String, current: Boolean) {
        viewModelScope.launch { dao.setBookmarked(articleId, !current) }
    }

    fun testSource(sourceId: String) {
        if (_testingSourceId.value != null) return
        viewModelScope.launch {
            _testingSourceId.value = sourceId
            try {
                val summary = collector.syncOne(sourceId)
                val source = dao.getSource(sourceId)
                _message.value = when (source?.status) {
                    SourceStatus.VERIFIED.name -> "${source.name}: berhasil (${summary.newArticles} baru)."
                    SourceStatus.NEEDS_CREDENTIAL.name -> "${source.name}: ${source.lastError}"
                    else -> "${source?.name ?: "Sumber"}: ${source?.lastError ?: "gagal"}"
                }
            } finally {
                _testingSourceId.value = null
            }
        }
    }

    fun setSourceEnabled(source: IntelSource, enabled: Boolean) {
        viewModelScope.launch {
            val status = when {
                !enabled -> SourceStatus.DISABLED.name
                source.status == SourceStatus.DISABLED.name -> SourceStatus.PENDING.name
                else -> source.status
            }
            dao.updateSource(source.copy(enabled = enabled, status = status, nextAllowedMillis = 0L))
        }
    }

    fun cycleSourceInterval(source: IntelSource) {
        val options = listOf(60, 180, 360, 720, 1440)
        val next = options.firstOrNull { it > source.intervalMinutes } ?: options.first()
        viewModelScope.launch { dao.updateSource(source.copy(intervalMinutes = next)) }
    }

    fun deleteSource(source: IntelSource) {
        viewModelScope.launch { dao.deleteCustomSource(source.id) }
    }

    /** Tambah sumber; divalidasi dulu (status "Menunggu verifikasi" lalu langsung dites). */
    fun addSource(name: String, url: String, type: SourceType, category: IntelCategory, reliability: Reliability): String? {
        val cleanUrl = url.trim()
        val error = when (type) {
            SourceType.RSS -> if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) "URL feed harus diawali https://" else null
            SourceType.GITHUB_RELEASES -> if (!Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$").matches(cleanUrl)) "Format repo: pemilik/nama-repo" else null
            SourceType.REDDIT -> if (!Regex("^(r/)?[A-Za-z0-9_]{2,21}$").matches(cleanUrl)) "Nama subreddit tidak valid" else null
            else -> "Jenis sumber ini tidak bisa ditambah manual"
        }
        if (error != null) return error
        val id = "custom_" + UrlCanon.sha1("${type.name}|${cleanUrl.lowercase()}").take(12)
        val source = IntelSource(
            id = id,
            name = name.trim().ifBlank { cleanUrl },
            url = cleanUrl.removePrefix("r/"),
            type = type.name,
            category = category.name,
            reliability = reliability.name,
            intervalMinutes = 180,
            isBuiltIn = false
        )
        viewModelScope.launch {
            dao.upsertSource(source)
            testSource(id)
        }
        return null
    }

    fun updateSettings(transform: (IntelSettings) -> IntelSettings) {
        viewModelScope.launch {
            val before = settingsRepo.snapshot()
            settingsRepo.update(transform)
            val latest = settingsRepo.snapshot()
            collector.syncRedditAvailability(
                hasClientId = latest.redditClientId.isNotBlank(),
                allowEnable = before.redditClientId.isBlank() && latest.redditClientId.isNotBlank()
            )
            IntelSyncWorker.schedule(getApplication(), latest)
        }
    }

    fun clearTemporaryCache() {
        viewModelScope.launch {
            IntelImages.clear(getApplication())
            dao.clearRobots()
            dao.deleteOldLogs(System.currentTimeMillis() - MallHuntConstants.MILLIS_PER_DAY)
            _message.value = "Cache gambar & data sementara dibersihkan. Bookmark dan pengaturan tetap aman."
        }
    }

    fun cleanupNow() {
        viewModelScope.launch {
            val removed = collector.cleanup(settingsRepo.snapshot())
            _message.value = "$removed artikel lama dihapus (bookmark tidak ikut dihapus)."
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { translator.close() }
    }

    companion object {
        fun todayStart(now: Long = System.currentTimeMillis()): Long =
            MallHuntConstants.parseIsoDateToWibStartMillis(MallHuntConstants.currentWibDateIso(now))
                ?: (now - now % MallHuntConstants.MILLIS_PER_DAY)

        fun windowRange(window: DateWindow, now: Long = System.currentTimeMillis()): Pair<Long, Long> {
            val today = todayStart(now)
            val day = MallHuntConstants.MILLIS_PER_DAY
            return when (window) {
                DateWindow.TODAY -> today to Long.MAX_VALUE
                DateWindow.YESTERDAY -> (today - day) to today
                DateWindow.WEEK -> (today - 6 * day) to Long.MAX_VALUE
                DateWindow.MONTH -> (today - 29 * day) to Long.MAX_VALUE
                DateWindow.SAVED -> 0L to Long.MAX_VALUE
            }
        }
    }
}

/** Dipanggil saat aplikasi dibuka: jadwalkan latar belakang & sinkron sumber yang jatuh tempo. */
suspend fun startIntelOnAppOpen(application: Application) {
    val settings = IntelSettingsRepository(application).snapshot()
    IntelSyncWorker.schedule(application, settings)
    if (settings.autoSyncOnOpen) {
        IntelSyncWorker.runNow(application, settings, IntelSyncWorker.TRIGGER_APP_OPEN, force = false)
    }
}
