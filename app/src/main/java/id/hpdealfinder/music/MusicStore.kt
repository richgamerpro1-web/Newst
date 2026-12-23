package id.hpdealfinder.music

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID

/** Operasi murni pada data musik pribadi (mudah diuji tanpa Android). */
object MusicLibraryOps {
    const val MAX_RECENT = 60

    fun isFavorite(data: MusicLibraryData, trackId: String): Boolean = data.favorites.any { it.id == trackId }

    fun toggleFavorite(data: MusicLibraryData, track: Track): MusicLibraryData =
        if (isFavorite(data, track.id)) data.copy(favorites = data.favorites.filterNot { it.id == track.id })
        else data.copy(favorites = listOf(track.copy(rank = null)) + data.favorites)

    /** Lagu terbaru di depan, tanpa duplikat, maksimal [max]. Peringkat tangga lagu tidak ikut disimpan karena cepat basi. */
    fun addRecent(data: MusicLibraryData, track: Track, max: Int = MAX_RECENT): MusicLibraryData =
        data.copy(recent = (listOf(track.copy(rank = null)) + data.recent.filterNot { it.id == track.id }).take(max))

    fun clearRecent(data: MusicLibraryData): MusicLibraryData = data.copy(recent = emptyList())

    fun createPlaylist(data: MusicLibraryData, name: String, now: Long, id: String, first: Track? = null): MusicLibraryData {
        val clean = name.trim().ifEmpty { "Playlist baru" }.take(60)
        val pl = UserPlaylist(id, clean, listOfNotNull(first), now, now)
        return data.copy(playlists = listOf(pl) + data.playlists)
    }

    fun renamePlaylist(data: MusicLibraryData, id: String, name: String, now: Long): MusicLibraryData =
        data.copy(playlists = data.playlists.map {
            if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }.take(60), updatedAt = now) else it
        })

    fun deletePlaylist(data: MusicLibraryData, id: String): MusicLibraryData =
        data.copy(playlists = data.playlists.filterNot { it.id == id })

    /** Lagu yang sudah ada tidak ditambahkan dua kali. */
    fun addToPlaylist(data: MusicLibraryData, id: String, track: Track, now: Long): MusicLibraryData =
        data.copy(playlists = data.playlists.map {
            if (it.id == id && it.tracks.none { t -> t.id == track.id }) it.copy(tracks = it.tracks + track, updatedAt = now) else it
        })

    fun removeFromPlaylist(data: MusicLibraryData, id: String, trackId: String, now: Long): MusicLibraryData =
        data.copy(playlists = data.playlists.map {
            if (it.id == id) it.copy(tracks = it.tracks.filterNot { t -> t.id == trackId }, updatedAt = now) else it
        })

    fun movePlaylistTrack(data: MusicLibraryData, id: String, from: Int, to: Int, now: Long): MusicLibraryData =
        data.copy(playlists = data.playlists.map { pl ->
            if (pl.id != id || from !in pl.tracks.indices || to !in pl.tracks.indices || from == to) pl
            else pl.copy(tracks = pl.tracks.toMutableList().apply { add(to, removeAt(from)) }, updatedAt = now)
        })

    private inline fun MusicLibraryData.mapTracks(change: (Track) -> Track): MusicLibraryData = copy(
        favorites = favorites.map(change),
        recent = recent.map(change),
        playlists = playlists.map { it.copy(tracks = it.tracks.map(change)) }
    )

    /**
     * Data yang boleh ditulis ke penyimpanan HP. Syarat API Audius: isi (judul, artis, gambar) hanya boleh
     * disimpan selama sesi, jadi untuk lagu Audius yang ditulis cukup penunjuknya; isinya diambil lagi nanti.
     */
    fun forDisk(data: MusicLibraryData): MusicLibraryData = data.mapTracks {
        if (it.provider == "au") Track(id = it.id, title = "", artist = "", audioKind = AudioKind.STREAM, source = "Audius") else it
    }

    /** Id lagu yang judulnya belum diambil lagi (lihat [forDisk]). */
    fun pointers(data: MusicLibraryData): List<String> =
        (data.favorites + data.recent + data.playlists.flatMap { it.tracks }).filter { it.isPointer }.map { it.id }.distinct()

    fun fill(data: MusicLibraryData, fresh: List<Track>): MusicLibraryData {
        val byId = fresh.associateBy { it.id }
        return data.mapTracks { if (it.isPointer) byId[it.id] ?: it else it }
    }

    /** Artis yang paling sering muncul di favorit + riwayat (bahan rekomendasi). Stasiun radio & Audius tidak dihitung. */
    fun topArtists(data: MusicLibraryData, max: Int = 3): List<String> =
        (data.favorites + data.recent)
            .filter { it.audioKind == AudioKind.PREVIEW || it.audioKind == AudioKind.FULL }
            .map { it.artist.trim() }
            .filter { it.isNotEmpty() && it != "Artis tidak diketahui" }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key }
            .take(max)
}

/** Data musik pribadi, disimpan sebagai JSON di penyimpanan internal aplikasi (tulis atomik). */
class MusicStore internal constructor(private val file: File) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _data = MutableStateFlow(load())
    val data: StateFlow<MusicLibraryData> = _data.asStateFlow()

    private fun load(): MusicLibraryData =
        runCatching { musicJson.decodeFromString(MusicLibraryData.serializer(), file.readText()) }.getOrNull()
            ?: MusicLibraryData()

    fun update(transform: (MusicLibraryData) -> MusicLibraryData) {
        val next = transform(_data.value)
        if (next == _data.value) return
        _data.value = next
        scope.launch {
            mutex.withLock {
                runCatching {
                    file.parentFile?.mkdirs()
                    val tmp = File(file.parentFile, file.name + ".tmp")
                    tmp.writeText(musicJson.encodeToString(MusicLibraryData.serializer(), MusicLibraryOps.forDisk(_data.value)))
                    if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
                }
            }
        }
    }

    fun toggleFavorite(track: Track) = update { MusicLibraryOps.toggleFavorite(it, track) }
    fun recordPlayed(track: Track) = update { MusicLibraryOps.addRecent(it, track) }
    fun clearRecent() = update(MusicLibraryOps::clearRecent)

    /** Buat playlist baru dan kembalikan id-nya. */
    fun createPlaylist(name: String, first: Track? = null): String {
        val id = UUID.randomUUID().toString()
        update { MusicLibraryOps.createPlaylist(it, name, System.currentTimeMillis(), id, first) }
        return id
    }

    fun renamePlaylist(id: String, name: String) = update { MusicLibraryOps.renamePlaylist(it, id, name, System.currentTimeMillis()) }
    fun deletePlaylist(id: String) = update { MusicLibraryOps.deletePlaylist(it, id) }
    fun addToPlaylist(id: String, track: Track) = update { MusicLibraryOps.addToPlaylist(it, id, track, System.currentTimeMillis()) }
    fun removeFromPlaylist(id: String, trackId: String) =
        update { MusicLibraryOps.removeFromPlaylist(it, id, trackId, System.currentTimeMillis()) }
    fun movePlaylistTrack(id: String, from: Int, to: Int) =
        update { MusicLibraryOps.movePlaylistTrack(it, id, from, to, System.currentTimeMillis()) }

    companion object {
        @Volatile private var instance: MusicStore? = null

        fun get(context: Context): MusicStore = instance ?: synchronized(this) {
            instance ?: MusicStore(File(context.applicationContext.filesDir, "music/library.json")).also { instance = it }
        }
    }
}
