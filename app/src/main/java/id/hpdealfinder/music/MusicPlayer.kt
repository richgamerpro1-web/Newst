package id.hpdealfinder.music

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Satu lagu di antrean pemutar. */
data class QueueItem(
    val index: Int,
    val mediaId: String,
    val title: String,
    val artist: String,
    val artworkUri: Uri?,
    val isPreview: Boolean,
    val kind: AudioKind = if (isPreview) AudioKind.PREVIEW else AudioKind.FULL
)

/** Posisi lagu. Dipisah dari [MusicUiState] karena berubah terus: hanya bagian kecil layar yang membacanya. */
data class PlaybackPosition(val mediaId: String? = null, val positionMs: Long = 0L, val durationMs: Long = 0L) {
    val fraction: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/** Keadaan pemutar yang dibaca UI. */
data class MusicUiState(
    val connected: Boolean = false,
    val hasMedia: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val artworkUri: Uri? = null,
    val currentMediaId: String? = null,
    /** Posisi saat keadaan ini dibuat (tidak berjalan); posisi yang berjalan ada di [MusicPlayer.position]. */
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val album: String = "",
    val currentTrack: Track? = null,
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val isBuffering: Boolean = false,
    /** Pesan galat pemutaran terakhir (null = tidak ada). */
    val errorMessage: String? = null
) {
    /** Radio & suara alam: tidak punya durasi. */
    val endless: Boolean get() = currentTrack?.endless == true
}

private const val RADIO_NEIGHBORS = 25

/** Antrean radio cukup stasiun di sekitar pilihan: ratusan stasiun berat dan tidak ada gunanya. */
internal fun radioWindow(chosen: Int, size: Int): IntRange =
    (chosen - RADIO_NEIGHBORS).coerceAtLeast(0)..(chosen + RADIO_NEIGHBORS).coerceAtMost(size - 1)

/**
 * Jembatan UI ↔ [PlaybackService] lewat MediaController. Tidak membuat ExoPlayer sendiri; perintah yang
 * dikirim sebelum koneksi siap disimpan lalu dijalankan begitu terhubung.
 */
object MusicPlayer {
    private const val PREFS = "music_player"
    private const val KEY_USED = "used"
    internal const val EXTRA_TRACK = "id.hpdealfinder.music.TRACK"

    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val pending = ArrayList<(MediaController) -> Unit>()
    private var appContext: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Lagu yang pernah dimasukkan ke pemutar (untuk metadata lengkap: favorit, artis, album). */
    private val known = HashMap<String, Track>()
    /** Lagu yang alamat audionya sudah dicoba diperbarui (cegah ulang tanpa henti). */
    private val refreshed = HashSet<String>()
    /** Stasiun yang sudah dilaporkan didengar pada sesi ini. */
    private val reported = HashSet<String>()

    private val _state = MutableStateFlow(MusicUiState())
    val state: StateFlow<MusicUiState> = _state.asStateFlow()

    private val _position = MutableStateFlow(PlaybackPosition())
    val position: StateFlow<PlaybackPosition> = _position.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(queueChanged = events.contains(Player.EVENT_TIMELINE_CHANGED))

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val track = mediaItem?.let { trackOf(it) } ?: return
            if (track.audioKind != AudioKind.AMBIENT) appContext?.let { MusicStore.get(it).recordPlayed(track) }
            if (track.audioKind == AudioKind.RADIO && reported.add(track.id)) scope.launch { MusicServices.reportRadio(track.id) }
            _state.value = _state.value.copy(errorMessage = null)
        }

        override fun onPlayerError(error: PlaybackException) = handleError(error)
    }

    /** Hubungkan ulang saat aplikasi dibuka bila pengguna pernah memutar musik (agar mini player muncul). */
    fun connectIfUsed(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_USED, false)) connect(context)
    }

    fun connect(context: Context) {
        appContext = context.applicationContext
        if (future != null) return
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull()
            if (c == null) {
                future = null
                return@addListener
            }
            controller = c
            c.addListener(listener)
            pending.forEach { it(c) }
            pending.clear()
            refresh()
        }, ContextCompat.getMainExecutor(app))
    }

    private fun withController(context: Context, block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else {
            pending += block
            connect(context)
        }
    }

    private fun markUsed(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_USED, true).apply()
    }

    /** Putar daftar lagu dari HP mulai dari [startIndex] (dipertahankan untuk pemanggil lama). */
    fun playQueue(context: Context, songs: List<Song>, startIndex: Int) =
        playTracks(context, songs.map { it.toTrack() }, startIndex)

    /**
     * Putar daftar lagu mulai dari [startIndex]; antrean = daftar itu. Lagu tanpa audio yang boleh diputar
     * dilewati. [shuffle] = putar acak.
     */
    fun playTracks(context: Context, tracks: List<Track>, startIndex: Int, shuffle: Boolean = false) {
        val start = tracks.getOrNull(startIndex)
        val playable = tracks.filter { it.playable }
        if (playable.isEmpty()) {
            _state.value = _state.value.copy(errorMessage = "Lagu ini tidak punya audio yang boleh diputar")
            return
        }
        markUsed(context)
        val chosen = start?.let { s -> playable.indexOfFirst { it.id == s.id } }?.takeIf { it >= 0 } ?: 0
        val window = if (start?.audioKind == AudioKind.RADIO) radioWindow(chosen, playable.size) else playable.indices
        val index = chosen - window.first
        val items = playable.slice(window).map { it.toMediaItem() }
        _state.value = _state.value.copy(errorMessage = null)
        withController(context) { c ->
            c.shuffleModeEnabled = shuffle
            c.setMediaItems(items, if (shuffle && start == null) items.indices.random() else index, 0L)
            c.prepare()
            c.play()
        }
    }

    /** Tambah ke antrean: [playNext] = tepat setelah lagu yang sedang diputar, selain itu di akhir. */
    fun enqueue(context: Context, track: Track, playNext: Boolean) {
        if (!track.playable) {
            _state.value = _state.value.copy(errorMessage = "Lagu ini tidak punya audio yang boleh diputar")
            return
        }
        markUsed(context)
        val item = track.toMediaItem()
        withController(context) { c ->
            if (c.mediaItemCount == 0) {
                c.setMediaItem(item)
                c.prepare()
                c.play()
            } else {
                val at = if (playNext) (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount) else c.mediaItemCount
                c.addMediaItem(at, item)
            }
        }
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) c.removeMediaItem(index)
    }

    fun moveInQueue(from: Int, to: Int) {
        val c = controller ?: return
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount && from != to) c.moveMediaItem(from, to)
    }

    fun skipToQueueItem(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        c.seekToDefaultPosition(index)
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    /** Hapus semua lagu setelah lagu yang sedang diputar. */
    fun clearUpcoming() {
        val c = controller ?: return
        val from = c.currentMediaItemIndex + 1
        if (from < c.mediaItemCount) c.removeMediaItems(from, c.mediaItemCount)
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0, 0L)
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() { controller?.takeIf { it.hasNextMediaItem() }?.seekToNextMediaItem() }

    /** Lewat 3 detik → ulang dari awal lagu; kalau belum → lagu sebelumnya. */
    fun previous() { controller?.seekToPrevious() }

    /** Langsung ke lagu sebelumnya berapa pun posisinya (geser sampul); lagu pertama diulang dari awal. */
    fun previousItem() { controller?.let { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() else it.seekToPrevious() } }

    fun seekTo(positionMs: Long) { controller?.seekTo(positionMs.coerceAtLeast(0L)) }

    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun dismissError() { _state.value = _state.value.copy(errorMessage = null) }

    /** Metadata lengkap lagu dari item pemutar. */
    fun trackOf(item: MediaItem): Track? =
        known[item.mediaId] ?: item.mediaMetadata.extras?.getString(EXTRA_TRACK)?.let { raw ->
            runCatching { musicJson.decodeFromString(Track.serializer(), raw) }.getOrNull()?.also { known[it.id] = it }
        }

    /**
     * Galat pemutaran. URL pratinjau Deezer punya masa berlaku dan stasiun radio bisa pindah alamat: coba ambil
     * URL baru sekali; bila tetap gagal, lompat ke lagu berikutnya dan tampilkan pesan.
     */
    private fun handleError(error: PlaybackException) {
        val c = controller ?: return
        val item = c.currentMediaItem
        val track = item?.let { trackOf(it) }
        val index = c.currentMediaItemIndex
        val ctx = appContext
        val canRefresh = track?.audioKind == AudioKind.PREVIEW || track?.audioKind == AudioKind.RADIO
        if (track != null && ctx != null && canRefresh && refreshed.add(track.id)) {
            scope.launch {
                val fresh = MusicServices.repositoryFor(ctx, track.id).freshTrack(track.id)
                val cc = controller ?: return@launch
                if (fresh != null && fresh.playable && fresh.audioUrl != track.audioUrl && index < cc.mediaItemCount) {
                    cc.replaceMediaItem(index, fresh.copy(genre = fresh.genre ?: track.genre).toMediaItem())
                    cc.prepare()
                    cc.play()
                } else skipAfterError(error)
            }
        } else skipAfterError(error)
    }

    private fun skipAfterError(error: PlaybackException) {
        val c = controller ?: return
        val offline = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        val radio = c.currentMediaItem?.let { trackOf(it) }?.audioKind == AudioKind.RADIO
        val next = c.hasNextMediaItem()
        _state.value = _state.value.copy(
            errorMessage = when {
                offline && !radio -> "Koneksi terputus. Lagu online tidak bisa diputar sekarang."
                radio -> "Stasiun ini sedang tidak bisa dihubungi." + if (next && !offline) " Pindah ke stasiun berikutnya." else ""
                else -> "Lagu ini tidak bisa diputar (${error.errorCodeName})." + if (next) " Lanjut ke lagu berikutnya." else ""
            }
        )
        if (!offline && next) {
            c.seekToNextMediaItem()
            c.prepare()
            c.play()
        }
    }

    /** Dipanggil berkala oleh layar yang menampilkan posisi. Tidak menyentuh [state], jadi layar lain tidak digambar ulang. */
    fun refreshPosition() {
        val c = controller ?: return
        _position.value = PlaybackPosition(c.currentMediaItem?.mediaId, c.currentPosition.coerceAtLeast(0L), c.duration.takeIf { it > 0 } ?: 0L)
    }

    /** Posisi tepat saat ini (untuk lirik yang mengikuti lagu). Hanya dari thread utama. */
    fun positionNow(): Long = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L

    /** [queueChanged] false = isi antrean sama, jadi tidak perlu disusun ulang (antrean lagu di HP bisa ratusan). */
    private fun refresh(queueChanged: Boolean = true) {
        val c = controller ?: return
        refreshPosition()
        val md = c.mediaMetadata
        val prev = _state.value
        val queue = if (queueChanged || prev.queue.size != c.mediaItemCount) buildQueue(c) else prev.queue
        val current = c.currentMediaItem
        _state.value = MusicUiState(
            connected = true,
            hasMedia = c.mediaItemCount > 0,
            isPlaying = c.isPlaying,
            title = md.title?.toString().orEmpty(),
            artist = md.artist?.toString().orEmpty(),
            artworkUri = md.artworkUri,
            currentMediaId = current?.mediaId,
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.takeIf { it > 0 } ?: 0L,
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            album = md.albumTitle?.toString().orEmpty(),
            currentTrack = current?.let { trackOf(it) },
            queue = queue,
            currentIndex = c.currentMediaItemIndex,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            errorMessage = prev.errorMessage
        )
    }

    private fun buildQueue(c: MediaController): List<QueueItem> = (0 until c.mediaItemCount).map { i ->
        val item = c.getMediaItemAt(i)
        val t = trackOf(item)
        QueueItem(
            index = i,
            mediaId = item.mediaId,
            title = item.mediaMetadata.title?.toString().orEmpty(),
            artist = item.mediaMetadata.artist?.toString().orEmpty(),
            artworkUri = item.mediaMetadata.artworkUri,
            isPreview = t?.audioKind == AudioKind.PREVIEW,
            kind = t?.audioKind ?: AudioKind.FULL
        )
    }

    private fun Track.toMediaItem(): MediaItem {
        known[id] = this
        val extras = Bundle().apply { putString(EXTRA_TRACK, musicJson.encodeToString(Track.serializer(), this@toMediaItem)) }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(audioUrl.orEmpty()))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setGenre(genre)
                    .setReleaseYear(year)
                    .setArtworkUri(artworkUrl?.let(Uri::parse))
                    .setMediaType(if (audioKind == AudioKind.RADIO) MediaMetadata.MEDIA_TYPE_RADIO_STATION else MediaMetadata.MEDIA_TYPE_MUSIC)
                    .setIsPlayable(true)
                    .setIsBrowsable(false)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }
}
