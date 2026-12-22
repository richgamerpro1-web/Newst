package id.hpdealfinder.music

import kotlinx.serialization.Serializable

/**
 * Jenis audio sebuah lagu. Metadata dan audio dipisah: metadata boleh datang dari API publik mana pun,
 * tetapi audio hanya diputar dari sumber yang mengizinkannya.
 * - [PREVIEW]: klip pratinjau resmi (±30 detik) yang disediakan API katalog untuk diputar di aplikasi pihak ketiga.
 * - [FULL]: file lagu milik pengguna sendiri di penyimpanan HP.
 * - [STREAM]: lagu penuh yang diunggah musisinya untuk didengar gratis (Audius, Open Music License).
 * - [RADIO]: siaran langsung stasiun radio (direktori Radio Browser).
 * - [AMBIENT]: suara alam yang dihitung sendiri oleh aplikasi, tanpa internet.
 */
@Serializable
enum class AudioKind {
    PREVIEW, FULL, STREAM, RADIO, AMBIENT;

    /** Aliran tanpa akhir: tidak punya durasi dan posisinya tidak bisa digeser. */
    val endless: Boolean get() = this == RADIO || this == AMBIENT
}

/**
 * Satu lagu atau siaran. [id] selalu berawalan penyedia: `dz:` (Deezer), `it:` (iTunes), `local:` (file di HP),
 * `au:` (Audius), `rb:` (Radio Browser), `amb:` (suara alam).
 */
@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String = "",
    val albumId: String? = null,
    val artworkUrl: String? = null,
    val durationMs: Long = 0L,
    val genre: String? = null,
    val year: Int? = null,
    val audioUrl: String? = null,
    val audioKind: AudioKind = AudioKind.PREVIEW,
    /** Nama sumber yang ditampilkan sebagai atribusi, mis. "Deezer", "iTunes", "HP". */
    val source: String = "",
    /** Halaman resmi lagu di sumbernya (untuk "Buka di sumber"). */
    val sourceUrl: String? = null,
    /** Peringkat di tangga lagu, bila ada. */
    val rank: Int? = null
) {
    val provider: String get() = id.substringBefore(':', "")
    val playable: Boolean get() = !audioUrl.isNullOrBlank()
    val endless: Boolean get() = audioKind.endless

    /** Hanya penunjuk tanpa judul (lihat [MusicLibraryOps.forDisk]); judulnya diambil lagi dari internet. */
    val isPointer: Boolean get() = title.isBlank()
}

@Serializable
data class ArtistInfo(
    val id: String,
    val name: String,
    val pictureUrl: String? = null,
    val genre: String? = null,
    val fans: Long? = null,
    val sourceUrl: String? = null
)

@Serializable
data class AlbumInfo(
    val id: String,
    val title: String,
    val artist: String = "",
    val artistId: String? = null,
    val coverUrl: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val trackCount: Int? = null,
    val sourceUrl: String? = null,
    val tracks: List<Track> = emptyList()
)

@Serializable
data class GenreInfo(val id: String, val name: String, val pictureUrl: String? = null)

@Serializable
data class ArtistDetail(val artist: ArtistInfo, val topTracks: List<Track>, val albums: List<AlbumInfo>)

/** Satu halaman hasil pencarian. [nextOffset] null = tidak ada halaman berikutnya. */
@Serializable
data class TrackPage(val items: List<Track>, val nextOffset: Int?, val total: Int? = null)

/** Playlist buatan pengguna (disimpan di HP). */
@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val tracks: List<Track> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

/** Semua data musik pribadi pengguna. */
@Serializable
data class MusicLibraryData(
    val favorites: List<Track> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val recent: List<Track> = emptyList(),
    val version: Int = 1
)

/** "2019-03-29", "2019-03-29T07:00:00Z" → 2019. */
fun parseYear(raw: String?): Int? {
    val y = raw?.trim()?.take(4)?.toIntOrNull() ?: return null
    return y.takeIf { it in 1800..2200 }
}

/** "Lagu · Album · 2019" tanpa bagian kosong. */
fun trackSubtitle(track: Track, includeAlbum: Boolean = true): String =
    listOfNotNull(
        track.artist.takeIf { it.isNotBlank() },
        track.album.takeIf { includeAlbum && it.isNotBlank() },
        track.year?.toString()
    ).joinToString(" · ")

/**
 * Pola gelombang dekoratif yang stabil per lagu (dari [seed]), nilai 0.15..1. Ini bukan analisis audio:
 * pratinjau streaming tidak diunduh utuh, jadi bentuk gelombang dibuat deterministik dari id lagu.
 */
fun waveformLevels(seed: String, count: Int): FloatArray {
    if (count <= 0) return FloatArray(0)
    var h = 1125899906842597L
    for (ch in seed) h = 31 * h + ch.code
    val out = FloatArray(count)
    var x = h xor 0x5DEECE66DL
    for (i in 0 until count) {
        x = x xor (x shl 13); x = x xor (x ushr 7); x = x xor (x shl 17)
        val noise = ((x ushr 11) and 0xFFFF).toFloat() / 0xFFFF
        // Bentuk lagu: pelan di awal, padat di tengah, menurun di akhir.
        val t = i.toFloat() / count
        val envelope = 0.55f + 0.45f * kotlin.math.sin(Math.PI.toFloat() * t)
        out[i] = (0.15f + 0.85f * noise * envelope).coerceIn(0.15f, 1f)
    }
    return out
}
