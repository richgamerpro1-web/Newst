package id.hpdealfinder.ui.music

import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.MusicRepository
import id.hpdealfinder.music.MusicResult
import id.hpdealfinder.music.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchState(
    val query: String = "",
    val items: List<Track> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: MusicErrorKind? = null,
    val message: String? = null,
    val nextOffset: Int? = null,
    val provider: String? = null,
    val stale: Boolean = false,
    /** true = cari di lagu penuh gratis (Audius), false = katalog besar dengan pratinjau 30 detik. */
    val full: Boolean = false
)

/** Pencarian lagu: jalan sendiri saat mengetik, halaman berikutnya, dan ganti sumber. Dipakai dari satu thread. */
internal class MusicSearch(
    private val scope: CoroutineScope,
    /** Jeda setelah ketikan terakhir, supaya tidak ada permintaan untuk setiap huruf. */
    private val typingPauseMs: Long = 350,
    private val source: (full: Boolean) -> MusicRepository
) {
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    /** Kata kunci yang sedang dicari atau yang hasilnya sedang tampil; null = belum ada yang berlaku. */
    private var asked: String? = null
    private var typing: Job? = null
    private var searchJob: Job? = null
    private var moreJob: Job? = null

    fun onQueryChange(raw: String) {
        typing?.cancel()
        val text = raw.trim()
        when {
            text.isEmpty() -> {
                stop()
                _state.value = SearchState(full = _state.value.full)
            }
            // Kata kuncinya sama, mis. keyboard menambah spasi di akhir kata: pencarian atau hasil yang ada masih berlaku.
            text == asked -> _state.update { it.copy(query = raw, loading = searchJob?.isActive == true) }
            else -> {
                if (searchJob?.isActive == true) stop()
                moreJob?.cancel()
                _state.update { it.copy(query = raw, loading = true, loadingMore = false) }
                typing = scope.launch {
                    delay(typingPauseMs)
                    start(text)
                }
            }
        }
    }

    fun setFull(full: Boolean) {
        if (_state.value.full == full) return
        typing?.cancel()
        stop()
        _state.value = SearchState(query = _state.value.query, full = full)
        retry()
    }

    fun retry() {
        val text = _state.value.query.trim()
        if (text.isEmpty()) return
        typing?.cancel()
        start(text)
    }

    private fun stop() {
        searchJob?.cancel()
        moreJob?.cancel()
        asked = null
    }

    private fun start(text: String) {
        stop()
        asked = text
        _state.update { it.copy(loading = true, loadingMore = false, error = null, message = null) }
        searchJob = scope.launch {
            when (val r = source(_state.value.full).search(text, 0)) {
                is MusicResult.Ok -> _state.update {
                    it.copy(items = r.data.items, loading = false, nextOffset = r.data.nextOffset, provider = r.provider, stale = r.stale)
                }
                is MusicResult.Err -> _state.update {
                    it.copy(items = emptyList(), loading = false, error = r.kind, message = r.message, nextOffset = null)
                }
            }
        }
    }

    /** Muat halaman berikutnya dari penyedia yang sama. */
    fun loadMore() {
        val s = _state.value
        val offset = s.nextOffset ?: return
        val text = asked ?: return
        if (s.loading || s.loadingMore) return
        _state.update { it.copy(loadingMore = true) }
        moreJob = scope.launch {
            when (val r = source(s.full).search(text, offset, s.provider)) {
                is MusicResult.Ok -> _state.update {
                    it.copy(items = (it.items + r.data.items).distinctBy(Track::id), loadingMore = false, nextOffset = r.data.nextOffset)
                }
                is MusicResult.Err -> _state.update { it.copy(loadingMore = false, nextOffset = null) }
            }
        }
    }
}
