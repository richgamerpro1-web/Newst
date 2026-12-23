package id.hpdealfinder.music

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.random.Random

/** Kelompok stasiun di halaman Radio. [words] dicocokkan dengan nama & tag; [world] = tag untuk mencari di seluruh dunia. */
enum class RadioGroup(val label: String, private val words: List<String> = emptyList(), val world: String? = null) {
    ALL("Semua"),
    DANGDUT("Dangdut & koplo", listOf("dangdut", "koplo", "campursari", "tarling", "orkes melayu")),
    POP("Pop & hits", listOf("pop", "hits", "top 40", "top40")),
    KENANGAN("Kenangan", listOf("80s", "80's", "90s", "90's", "kenangan", "classic hits", "oldies", "nostalgia", "retro")),
    ROCK("Rock & metal", listOf("rock", "metal", "punk")),
    JAZZ("Jazz & santai", listOf("jazz", "lounge", "chill", "blues", "easy listening")),
    ISLAMI("Islami", listOf("islam", "sholawat", "shalawat", "quran", "qur'an", "muslim", "dakwah", "rodja", "religious")),
    ROHANI("Rohani", listOf("christian", "kristen", "rohani", "gospel", "katolik", "catholic")),
    BERITA("Berita", listOf("news", "berita", "talk", "informasi")),
    LOFI("Lo-fi", world = "lofi"),
    KPOP("K-Pop", world = "k-pop"),
    ANIME("Anime", world = "anime"),
    KLASIK("Klasik", world = "classical"),
    EDM("EDM", world = "edm"),
    CHILL("Chillout", world = "chillout");

    fun matches(station: Track): Boolean {
        if (words.isEmpty()) return true
        val text = "${station.title} ${station.genre.orEmpty()}".lowercase()
        return words.any { it in text }
    }
}

// =====================================================================================================
// Radio Browser — direktori stasiun radio milik komunitas, datanya domain publik (api.radio-browser.info).
// Aplikasi hanya membaca daftar; suaranya langsung dari server stasiun masing-masing.
// =====================================================================================================
class RadioCatalog(
    private val http: MusicHttp,
    private val country: String = "ID",
    private val random: Random = Random.Default,
    private val directory: String = "https://all.api.radio-browser.info/json/servers"
) : MusicCatalog {
    override val id = "rb"
    override val label = "Radio Browser"

    /** Server yang dikenal; yang terakhir menjawab ada di depan. */
    @Volatile private var servers: List<String> = emptyList()

    private suspend fun getArray(path: String): JsonArray = ask(path) { it.arr() }

    /** Tanya satu server; bila gagal atau jawabannya tidak terbaca ([read] = null), pindah ke server berikutnya. */
    private suspend fun <T : Any> ask(path: String, read: (JsonElement) -> T?): T {
        if (servers.isEmpty()) servers = findServers()
        var last: Exception? = null
        for (server in servers) {
            try {
                val answer = read(musicJson.parseToJsonElement(http.get("https://$server$path")))
                    ?: throw MusicApiException("Jawaban Radio Browser tidak terbaca")
                servers = listOf(server) + (servers - server)
                return answer
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
            }
        }
        servers = emptyList()
        throw last ?: MusicApiException("Radio Browser tidak menjawab")
    }

    /** Diminta panduan API: ambil daftar server, acak, lalu pindah ke berikutnya bila gagal. */
    private suspend fun findServers(): List<String> {
        val listed = try {
            musicJson.parseToJsonElement(http.get(directory)).arr().orEmpty().mapNotNull { it.obj().str("name") }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        return listed.filter { SERVER_NAME.matches(it) }.distinct().ifEmpty { FALLBACK_SERVERS }.shuffled(random)
    }

    /** Stasiun negara pengguna, dari yang paling sering didengar. */
    override suspend fun trending(limit: Int): List<Track> =
        parseStations(getArray("/json/stations/search?countrycode=$country&$FILTER&limit=$limit"))

    override suspend fun search(query: String, offset: Int, limit: Int): TrackPage {
        val raw = getArray("/json/stations/search?name=${enc(query)}&$FILTER&offset=$offset&limit=$limit")
        return TrackPage(parseStations(raw), if (raw.size >= limit) offset + raw.size else null)
    }

    override suspend fun genres(): List<GenreInfo> = RadioGroup.entries.map { GenreInfo("rb:${it.name}", it.label) }

    /** Kelompok sedunia, mis. `rb:anime`. */
    override suspend fun genreTracks(genreId: String, limit: Int): List<Track> =
        parseStations(getArray("/json/stations/search?tag=${enc(rawId(genreId))}&$FILTER&limit=$limit"))

    override suspend fun track(id: String): Track? =
        parseStations(getArray("/json/stations/byuuid/${enc(rawId(id))}")).firstOrNull()

    /** Beri tahu direktori bahwa stasiun ini didengar (diminta panduan API; dipakai untuk urutan populer). */
    suspend fun reportPlayed(stationId: String) { ask("/json/url/${enc(rawId(stationId))}") { it.obj() } }

    override suspend fun artist(id: String): ArtistDetail = throw MusicApiException("Stasiun radio tidak punya halaman artis")
    override suspend fun album(id: String): AlbumInfo = throw MusicApiException("Stasiun radio tidak punya album")

    private companion object {
        /** Hanya stasiun yang hidup dan memakai https (aplikasi memblokir koneksi tanpa enkripsi). */
        const val FILTER = "hidebroken=true&is_https=true&order=clickcount&reverse=true"
        val SERVER_NAME = Regex("[a-z0-9-]+\\.api\\.radio-browser\\.info")
        val FALLBACK_SERVERS = listOf("de1.api.radio-browser.info", "fi1.api.radio-browser.info")
    }
}

/** Daftar stasiun dari Radio Browser; yang tidak bisa diputar aplikasi dan yang kembar dibuang. */
internal fun parseStations(items: JsonArray): List<Track> {
    val names = HashSet<String>()
    val urls = HashSet<String>()
    return items.mapNotNull { el ->
        val station = parseStation(el.obj() ?: return@mapNotNull null) ?: return@mapNotNull null
        station.takeIf { names.add(it.title.lowercase().filter(Char::isLetterOrDigit)) && urls.add(it.audioUrl.orEmpty()) }
    }
}

private val PLAYABLE_CODECS = setOf("MP3", "AAC", "AAC+", "OGG", "OPUS", "FLAC", "UNKNOWN")

internal fun parseStation(s: JsonObject): Track? {
    val uuid = s.str("stationuuid") ?: return null
    val url = s.str("url_resolved") ?: s.str("url") ?: return null
    if (!url.startsWith("https://") || s.long("hls") == 1L || s.long("lastcheckok") == 0L) return null
    if ((s.str("codec") ?: "UNKNOWN").uppercase() !in PLAYABLE_CODECS) return null
    val name = s.str("name")?.replace(Regex("\\s+"), " ")?.trim()?.take(80)?.ifEmpty { null } ?: return null
    val tags = s.str("tags").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() && it.length <= 24 }.distinct().take(8)
    return Track(
        id = "rb:$uuid",
        title = name,
        artist = listOfNotNull(s.str("state")?.trim()?.take(40), countryName(s.str("countrycode"), s.str("country"))).joinToString(", ").ifEmpty { "Radio" },
        artworkUrl = s.str("favicon")?.takeIf { it.startsWith("https://") },
        genre = tags.joinToString(", ").ifEmpty { null },
        audioUrl = url,
        audioKind = AudioKind.RADIO,
        source = "Radio Browser",
        sourceUrl = s.str("homepage")?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    )
}

private fun countryName(code: String?, fallback: String?): String? =
    code?.takeIf { it.length == 2 }?.let { java.util.Locale("", it).getDisplayCountry(java.util.Locale("id")) }?.takeIf { it.length > 2 } ?: fallback

/** Judul yang dikirim stasiun ("Artis - Judul"). null = bukan nama lagu (kosong, nama stasiun, atau tautan). */
fun parseStreamTitle(raw: String?, station: String): Pair<String, String>? {
    val clean = raw?.replace(Regex("\\s+"), " ")?.trim(' ', '-', '|')?.take(160).orEmpty()
    if (clean.length < 3 || clean.equals(station.trim(), ignoreCase = true) || clean.contains("http", ignoreCase = true)) return null
    val cut = clean.indexOf(" - ")
    if (cut <= 0) return null
    val artist = clean.substring(0, cut).trim()
    val title = clean.substring(cut + 3).trim()
    return if (artist.isEmpty() || title.isEmpty()) null else artist to title
}
