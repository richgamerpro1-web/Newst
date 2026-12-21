package id.hpdealfinder.ui.music

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.hpdealfinder.music.AlbumInfo
import id.hpdealfinder.music.ArtistDetail
import id.hpdealfinder.music.GenreInfo
import id.hpdealfinder.music.MusicConnectivity
import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.MusicLibraryData
import id.hpdealfinder.music.MusicLibraryOps
import id.hpdealfinder.music.MusicRepository
import id.hpdealfinder.music.MusicResult
import id.hpdealfinder.music.MusicServices
import id.hpdealfinder.music.MusicStore
import id.hpdealfinder.music.Track
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Status satu bagian yang dimuat dari jaringan. */
data class LoadState<T>(
    val loading: Boolean = false,
    val data: T? = null,
    val error: MusicErrorKind? = null,
    val message: String? = null,
    /** Data lama dari cache karena sumber tidak bisa dihubungi. */
    val stale: Boolean = false,
    val provider: String? = null,
    val fetchedAt: Long = 0L
)

data class SearchState(
    val query: String = "",
    val items: List<Track> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: MusicErrorKind? = null,
    val message: String? = null,
    val nextOffset: Int? = null,
    val provider: String? = null,
    val stale: Boolean = false
)

fun <T> MusicResult<T>.toLoadState(previous: T? = null): LoadState<T> = when (this) {
    is MusicResult.Ok -> LoadState(data = data, stale = stale, provider = provider, fetchedAt = fetchedAt)
    is MusicResult.Err -> LoadState(data = previous, error = kind, message = message)
}

/** ViewModel bagian Musik (Discovery). Pemutaran tetap lewat [id.hpdealfinder.music.MusicPlayer]. */
@OptIn(FlowPreview::class)
class MusicViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: MusicRepository = MusicServices.repository(app)
    private val store: MusicStore = MusicStore.get(app)

    val online: StateFlow<Boolean> = MusicConnectivity.get(app).online
    val library: StateFlow<MusicLibraryData> = store.data
    val providerLabels: Map<String, String> = repo.providerLabels

    private val _trending = MutableStateFlow(LoadState<List<Track>>(loading = true))
    val trending: StateFlow<LoadState<List<Track>>> = _trending.asStateFlow()

    private val _recommended = MutableStateFlow(LoadState<List<Track>>(loading = true))
    val recommended: StateFlow<LoadState<List<Track>>> = _recommended.asStateFlow()

    private val _genres = MutableStateFlow(LoadState<List<GenreInfo>>(loading = true))
    val genres: StateFlow<LoadState<List<GenreInfo>>> = _genres.asStateFlow()

    private val _selectedGenre = MutableStateFlow<GenreInfo?>(null)
    val selectedGenre: StateFlow<GenreInfo?> = _selectedGenre.asStateFlow()

    private val _genreTracks = MutableStateFlow(LoadState<List<Track>>())
    val genreTracks: StateFlow<LoadState<List<Track>>> = _genreTracks.asStateFlow()

    private val query = MutableStateFlow("")
    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private var searchJob: Job? = null
    private var moreJob: Job? = null

    init {
        refreshHome()
        // Pencarian otomatis saat mengetik (tanpa tombol), dengan jeda 350 ms agar hemat request.
        viewModelScope.launch {
            query.debounce(350).map { it.trim() }.distinctUntilChanged().collectLatest { q -> runSearch(q) }
        }
        // Rekomendasi ikut berubah saat artis favorit/riwayat berubah.
        viewModelScope.launch {
            library.map { MusicLibraryOps.topArtists(it) }.distinctUntilChanged().drop(1).collectLatest { loadRecommendations() }
        }
        // Koneksi kembali → muat ulang bagian yang tadi gagal.
        viewModelScope.launch {
            online.drop(1).filter { it }.collectLatest { retryFailed() }
        }
    }

    /** Dipanggil saat layar Musik dibuka: data yang sudah kedaluwarsa diperbarui otomatis. */
    fun onOpen() {
        val age = System.currentTimeMillis() - _trending.value.fetchedAt
        if (_trending.value.data == null || age > MusicRepository.TRENDING_TTL) refreshHome()
    }

    fun refreshHome(force: Boolean = false) {
        viewModelScope.launch {
            _trending.value = _trending.value.copy(loading = true, error = null)
            _trending.value = repo.trending(50, force).toLoadState(_trending.value.data)
        }
        viewModelScope.launch { loadRecommendations() }
        viewModelScope.launch { loadGenres() }
    }

    private suspend fun loadRecommendations() {
        _recommended.value = _recommended.value.copy(loading = true, error = null)
        val lib = library.value
        val exclude = (lib.recent.take(30) + lib.favorites).map { it.id }.toSet()
        _recommended.value = repo.recommendations(MusicLibraryOps.topArtists(lib), exclude).toLoadState(_recommended.value.data)
    }

    private suspend fun loadGenres() {
        _genres.value = _genres.value.copy(loading = true, error = null)
        _genres.value = repo.genres().toLoadState(_genres.value.data)
    }

    fun selectGenre(genre: GenreInfo?, force: Boolean = false) {
        _selectedGenre.value = genre
        if (genre == null) {
            _genreTracks.value = LoadState()
            return
        }
        viewModelScope.launch {
            _genreTracks.value = LoadState(loading = true)
            val r = repo.genreTracks(genre.id, force = force)
            // Genre penyedia tidak punya tangga lagu: cari lewat nama genre sebagai cadangan.
            val result = if (r is MusicResult.Err && r.kind != MusicErrorKind.OFFLINE) {
                when (val s = repo.search(genre.name)) {
                    is MusicResult.Ok -> MusicResult.Ok(s.data.items, s.provider, s.fromCache, s.stale, s.fetchedAt)
                    is MusicResult.Err -> r
                }
            } else r
            if (_selectedGenre.value?.id == genre.id) _genreTracks.value = result.toLoadState()
        }
    }

    fun onQueryChange(q: String) {
        query.value = q
        _search.value = _search.value.copy(query = q, loading = q.isNotBlank())
        if (q.isBlank()) _search.value = SearchState()
    }

    fun retrySearch() {
        val q = query.value.trim()
        searchJob?.cancel()
        searchJob = viewModelScope.launch { runSearch(q) }
    }

    private suspend fun runSearch(q: String) {
        moreJob?.cancel()
        if (q.isEmpty()) {
            _search.value = SearchState()
            return
        }
        _search.value = _search.value.copy(query = query.value, loading = true, error = null, message = null)
        when (val r = repo.search(q, 0)) {
            is MusicResult.Ok -> _search.value = _search.value.copy(
                items = r.data.items, loading = false, nextOffset = r.data.nextOffset, provider = r.provider, stale = r.stale
            )
            is MusicResult.Err -> _search.value = _search.value.copy(
                items = emptyList(), loading = false, error = r.kind, message = r.message, nextOffset = null
            )
        }
    }

    /** Pagination: muat halaman berikutnya dari penyedia yang sama. */
    fun loadMore() {
        val s = _search.value
        val offset = s.nextOffset ?: return
        if (s.loading || s.loadingMore || moreJob?.isActive == true) return
        val q = s.query.trim()
        moreJob = viewModelScope.launch {
            _search.value = s.copy(loadingMore = true)
            when (val r = repo.search(q, offset, s.provider)) {
                is MusicResult.Ok -> _search.value = _search.value.copy(
                    items = (_search.value.items + r.data.items).distinctBy { it.id },
                    loadingMore = false,
                    nextOffset = r.data.nextOffset
                )
                is MusicResult.Err -> _search.value = _search.value.copy(loadingMore = false, nextOffset = null)
            }
        }
    }

    private fun retryFailed() {
        if (_trending.value.error != null || _trending.value.stale) refreshHome()
        if (_search.value.error != null) retrySearch()
        _selectedGenre.value?.let { if (_genreTracks.value.error != null) selectGenre(it) }
    }

    suspend fun artist(id: String): MusicResult<ArtistDetail> = repo.artist(id)
    suspend fun album(id: String): MusicResult<AlbumInfo> = repo.album(id)

    // ---- data pribadi ----
    fun toggleFavorite(track: Track) = store.toggleFavorite(track)
    fun createPlaylist(name: String, first: Track? = null): String = store.createPlaylist(name, first)
    fun renamePlaylist(id: String, name: String) = store.renamePlaylist(id, name)
    fun deletePlaylist(id: String) = store.deletePlaylist(id)
    fun addToPlaylist(id: String, track: Track) = store.addToPlaylist(id, track)
    fun removeFromPlaylist(id: String, trackId: String) = store.removeFromPlaylist(id, trackId)
    fun movePlaylistTrack(id: String, from: Int, to: Int) = store.movePlaylistTrack(id, from, to)
    fun clearRecent() = store.clearRecent()
}
