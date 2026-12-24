package id.hpdealfinder.smartfeed

import android.app.Application
import android.util.Log
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.UserPrefsRepository
import id.hpdealfinder.discovery.CatalogUpdater
import id.hpdealfinder.discovery.SmartCatalog
import id.hpdealfinder.location.LocationController
import id.hpdealfinder.location.LocationDetection
import id.hpdealfinder.location.LocationMode
import id.hpdealfinder.location.ResolvedRegion
import id.hpdealfinder.location.SavedLocation
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.notify.PromoNotifier
import id.hpdealfinder.notify.PushCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Posisi pagination dan sesi tiap daftar. */
data class FeedPaging(
    val revealed: Map<String, RevealedPage> = emptyMap(),
    val touched: Map<String, Int> = emptyMap(),
    /** Naik setiap kali sebuah daftar diminta disusun ulang dari atas. */
    val generation: Map<String, Int> = emptyMap(),
    /** Naik saat semua daftar harus disusun ulang, mis. setelah pengguna menyegarkan. */
    val epoch: Int = 0
)

/** Semua masukan feed pintar untuk layar utama. */
data class SmartInputs(
    val assembler: FeedAssembler,
    val history: Map<String, ItemHistory>,
    val profile: InterestProfile,
    val paging: FeedPaging,
    val detectedThisSession: Boolean
)

/** Item yang baru disembunyikan, supaya bisa diurungkan dari snackbar. */
data class HiddenNotice(val itemId: String, val message: String)

/**
 * Bagian feed pintar dari RadarViewModel: wilayah, pagination, preferensi, dan umpan balik pengguna.
 * Hidupnya mengikuti [scope] ViewModel.
 */
class SmartFeedController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val prefs: UserPrefsRepository,
    val repository: SmartFeedRepository,
    private val showMessage: (String) -> Unit
) {
    private val _assembler = MutableStateFlow<FeedAssembler?>(null)
    private val _catalog = MutableStateFlow<SmartCatalog?>(null)

    /** null hanya sebentar saat aplikasi baru dibuka. */
    val catalog: StateFlow<SmartCatalog?> = _catalog.asStateFlow()

    val assembler: Flow<FeedAssembler> = _assembler.filterNotNull()

    private val _paging = MutableStateFlow(FeedPaging())
    private val _detectedThisSession = MutableStateFlow(false)

    private val _hiddenNotice = MutableStateFlow<HiddenNotice?>(null)
    val hiddenNotice: StateFlow<HiddenNotice?> = _hiddenNotice.asStateFlow()

    private val location = LocationController(
        context = app,
        scope = scope,
        resolver = { SmartCatalog.get(app).resolver },
        onResolved = ::onRegionDetected
    )
    val detection: StateFlow<LocationDetection> = location.state

    /** Minat yang dipelajari dari riwayat di HP. Belum [InterestProfile.isLearned] berarti belum cukup data. */
    val profile: StateFlow<InterestProfile> = combine(
        assembler,
        repository.observeEvents(System.currentTimeMillis() - SmartFeedRepository.EVENTS_KEEP_DAYS * MallHuntConstants.MILLIS_PER_DAY)
    ) { assembler, events -> assembler.profileFrom(events, System.currentTimeMillis()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), InterestProfile.EMPTY)

    val inputs: Flow<SmartInputs> = combine(
        assembler, repository.observeHistory(), profile, _paging, _detectedThisSession, ::SmartInputs
    )

    init {
        scope.launch(Dispatchers.Default) {
            val loaded = SmartCatalog.get(app)
            _catalog.value = loaded
            _assembler.value = FeedAssembler(loaded)
            // Promo dari versi lama belum punya wilayah dan status.
            quietly("Melengkapi promo lama") { repository.store.annotateOldRows() }
            // Untuk yang mematikan sinkron latar belakang. Hasilnya dipakai mulai pembukaan berikutnya.
            quietly("Memperbarui katalog") { CatalogUpdater(app).updateIfDue() }
        }
    }

    /** Ikuti pilihan notifikasi: push hanya aktif selama pengguna memintanya. */
    fun syncPush(wanted: Boolean) = PushCheck.sync(app, wanted && PromoNotifier.canPostNotifications(app))

    suspend fun awaitAssembler(): FeedAssembler = assembler.first()

    // ------------------------------------------------------------------ promo dan berita resmi

    /** RSS resmi yang jatuh tempo. Kegagalannya tidak menghentikan sinkron yang lain. */
    suspend fun syncOfficialFeeds(userAsked: Boolean) = quietly("Feed resmi") {
        if (userAsked) repository.syncOfficialFeeds(maxAgeMinutes = USER_REFRESH_MINUTES)
        else repository.syncOfficialFeeds(minGapMillis = AUTO_GAP_MILLIS)
    }

    // ------------------------------------------------------------------ pagination

    fun reveal(key: String, sessionId: Int, count: Int) =
        _paging.update { it.copy(revealed = it.revealed + (key to RevealedPage(sessionId, count))) }

    /** Pengguna mulai membaca daftar ini: mulai sekarang isinya tidak boleh bergeser. */
    fun touch(key: String, sessionId: Int) =
        _paging.update { if (it.touched[key] == sessionId) it else it.copy(touched = it.touched + (key to sessionId)) }

    /** Susun ulang satu daftar dari atas, mis. saat "konten baru" ditekan. */
    fun restart(key: String) =
        _paging.update { it.copy(generation = it.generation + (key to (it.generation[key] ?: 0) + 1)) }

    fun restartAll() = _paging.update { it.copy(epoch = it.epoch + 1) }

    private val seen = HashSet<String>()

    /** Dipanggil saat guliran berhenti. Tiap item dihitung sekali per sesi. */
    fun markSeen(sessionId: Int, ids: List<String>) {
        if (seen.size > MAX_SEEN_KEYS) seen.clear()
        val fresh = ids.filter { seen.add("$sessionId:$it") }
        if (fresh.isNotEmpty()) scope.launch { quietly("Menandai yang sudah dilihat") { repository.markSeen(fresh) } }
    }

    // ------------------------------------------------------------------ umpan balik

    /** Catat interaksi untuk belajar minat. Tidak dicatat sama sekali bila pengguna mematikan pembelajaran. */
    fun record(item: PromoItem, action: FeedAction) {
        scope.launch {
            quietly("Mencatat interaksi") {
                if (!prefs.getSnapshot().smartFeed.learnFromActivity) return@quietly
                repository.record(item, action, awaitAssembler().featuresOf(item))
            }
        }
    }

    fun hide(item: PromoItem) {
        record(item, FeedAction.DISMISS)
        hide(item, "Disembunyikan dari feed.")
    }

    fun lessLikeThis(item: PromoItem) {
        record(item, FeedAction.LESS_LIKE_THIS)
        hide(item, "Konten serupa akan lebih jarang muncul.")
    }

    /** Tidak ada server Newst yang menerima laporan, jadi jangan bilang laporannya terkirim. */
    fun report(item: PromoItem, reason: String) {
        scope.launch { quietly("Menyimpan laporan") { repository.report(item.id, reason) } }
        record(item, FeedAction.REPORT)
        hide(item, "Ditandai tidak akurat di HP ini dan disembunyikan.")
    }

    private fun hide(item: PromoItem, message: String) {
        scope.launch {
            quietly("Menyembunyikan konten") {
                repository.setHidden(item.id, true)
                _hiddenNotice.value = HiddenNotice(item.id, message)
            }
        }
    }

    fun undoHide(notice: HiddenNotice) {
        scope.launch { quietly("Mengurungkan") { repository.setHidden(notice.itemId, false) } }
    }

    fun clearHiddenNotice() {
        _hiddenNotice.value = null
    }

    fun resetLearning() {
        scope.launch {
            repository.resetLearning()
            restartAll()
            showMessage("Riwayat minat di HP ini sudah dihapus.")
        }
    }

    fun unhideAll() {
        scope.launch {
            val count = repository.unhideAll()
            showMessage(if (count == 0) "Tidak ada konten yang disembunyikan." else "$count konten ditampilkan lagi.")
        }
    }

    // ------------------------------------------------------------------ preferensi

    fun updatePrefs(transform: (SmartFeedPrefs) -> SmartFeedPrefs) {
        scope.launch { prefs.updateSmartFeed(transform) }
    }

    fun updateNotifications(transform: (NotificationPrefs) -> NotificationPrefs) {
        scope.launch { prefs.updateNotifications(transform) }
    }

    // ------------------------------------------------------------------ lokasi

    fun hasLocationPermission(): Boolean = location.hasPermission()

    private var hiddenSinceMillis = 0L

    /** Newst terlihat di layar. Satu-satunya tempat deteksi otomatis dimulai. */
    fun onAppVisible(nowMillis: Long = System.currentTimeMillis()) {
        location.onVisible()
        // Izin notifikasi bisa berubah di pengaturan Android selagi Newst di latar.
        scope.launch { syncPush(prefs.getSnapshot().notifyNewPromos) }
        val away = if (hiddenSinceMillis == 0L) 0L else nowMillis - hiddenSinceMillis
        if (away > NEW_VISIT_MILLIS) restartAll()
        scope.launch {
            val saved = prefs.getSnapshot().location
            if (saved.mode != LocationMode.AUTO) return@launch
            // Kembali sebentar dari aplikasi lain tidak perlu membaca lokasi lagi.
            if (_detectedThisSession.value && nowMillis - saved.detectedAtMillis < REDETECT_MILLIS) return@launch
            _detectedThisSession.value = false
            if (location.hasPermission()) location.detect()
        }
    }

    /** Newst tidak terlihat lagi: GPS dilepas saat itu juga dan tidak menyala lagi sampai Newst dibuka. */
    fun onAppHidden(nowMillis: Long = System.currentTimeMillis()) {
        hiddenSinceMillis = nowMillis
        location.onHidden()
    }

    /** Dipanggil setelah pengguna mengizinkan lokasi, atau menekan "Deteksi ulang". */
    fun useAutomaticLocation() {
        saveLocation { it.copy(mode = LocationMode.AUTO) }
        _detectedThisSession.value = false
        location.detect()
    }

    fun useLastKnownLocation() {
        location.cancel()
        saveLocation { if (it.detectedRegionId.isEmpty()) it else it.copy(mode = LocationMode.LAST_KNOWN) }
    }

    fun selectRegion(regionId: String) {
        location.cancel()
        saveLocation { it.copy(mode = LocationMode.MANUAL, manualRegionId = regionId) }
    }

    fun clearRegion() {
        location.cancel()
        saveLocation { it.copy(mode = LocationMode.OFF) }
    }

    private suspend fun onRegionDetected(region: ResolvedRegion) {
        val catalog = SmartCatalog.get(app)
        prefs.updateLocation({ id -> catalog.regions[id]?.city.orEmpty() }) { it.withDetected(region, System.currentTimeMillis()) }
        _detectedThisSession.value = true
    }

    private fun saveLocation(transform: (SavedLocation) -> SavedLocation) {
        scope.launch {
            val catalog = awaitAssembler().catalog
            prefs.updateLocation({ id -> catalog.regions[id]?.city.orEmpty() }, transform)
        }
    }

    private suspend fun quietly(what: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "$what gagal: ${e.message}")
        }
    }

    private companion object {
        const val TAG = "SmartFeed"
        const val USER_REFRESH_MINUTES = 10
        const val AUTO_GAP_MILLIS = 10 * MallHuntConstants.MILLIS_PER_MINUTE
        const val REDETECT_MILLIS = 5 * MallHuntConstants.MILLIS_PER_MINUTE

        /** Ditinggal lebih lama dari ini dianggap kunjungan baru: feed disusun ulang dari atas. */
        const val NEW_VISIT_MILLIS = 30 * MallHuntConstants.MILLIS_PER_MINUTE
        const val MAX_SEEN_KEYS = 5_000
    }
}
