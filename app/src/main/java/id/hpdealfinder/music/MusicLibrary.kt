package id.hpdealfinder.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lagu dari penyimpanan HP. */
data class Song(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: Uri?
)

object MusicLibrary {

    /** Izin baca lagu sesuai versi Android. */
    val requiredPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, requiredPermission) == PackageManager.PERMISSION_GRANTED

    private val albumArtBase: Uri = Uri.parse("content://media/external/audio/albumart")

    /** Pindai MediaStore. Klip di bawah 30 detik (pesan suara, nada dering) dilewati. */
    suspend fun load(context: Context): List<Song> = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) return@withContext emptyList()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val songs = ArrayList<Song>()
        runCatching {
            context.contentResolver.query(
                collection, projection, selection, arrayOf(MIN_DURATION_MS.toString()),
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val albumId = c.getLong(albumIdCol)
                    songs += Song(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        title = c.getString(titleCol).orEmpty().ifBlank { "Tanpa judul" },
                        artist = cleanArtist(c.getString(artistCol)),
                        album = c.getString(albumCol).orEmpty(),
                        durationMs = c.getLong(durCol),
                        artworkUri = if (albumId > 0) ContentUris.withAppendedId(albumArtBase, albumId) else null
                    )
                }
            }
        }
        songs
    }

    private const val MIN_DURATION_MS = 30_000L
}

/** "<unknown>" dari MediaStore ditampilkan sebagai "Artis tidak diketahui". */
fun cleanArtist(raw: String?): String {
    val v = raw?.trim().orEmpty()
    return if (v.isEmpty() || v.equals("<unknown>", ignoreCase = true)) "Artis tidak diketahui" else v
}

/** 3:07, 1:02:05. */
fun formatDuration(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Cari lagu berdasarkan judul, artis, atau album (tanpa peduli huruf besar). */
fun filterSongs(songs: List<Song>, query: String): List<Song> {
    val q = query.trim()
    if (q.isEmpty()) return songs
    return songs.filter {
        it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) ||
            it.album.contains(q, ignoreCase = true)
    }
}

/** Lagu dari HP sebagai [Track] (audio penuh milik pengguna). */
fun Song.toTrack(): Track = Track(
    id = "local:$id",
    title = title,
    artist = artist,
    album = album,
    artworkUrl = artworkUri?.toString(),
    durationMs = durationMs,
    audioUrl = uri.toString(),
    audioKind = AudioKind.FULL,
    source = "HP"
)
