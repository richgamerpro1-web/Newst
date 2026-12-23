package id.hpdealfinder.music

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlin.math.abs

/** Satu baris lirik yang muncul pada [timeMs]. */
data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(val synced: List<LyricLine>, val plain: List<String>, val instrumental: Boolean = false) {
    val isEmpty: Boolean get() = synced.isEmpty() && plain.isEmpty() && !instrumental
}

sealed interface LyricsResult {
    data class Found(val lyrics: Lyrics) : LyricsResult
    data object NotFound : LyricsResult
    data class Failed(val offline: Boolean, val waitSeconds: Long? = null) : LyricsResult
}

/** Yang dicari: judul & artis wajib; durasi membantu memilih versi yang tepat. */
data class LyricsQuery(val title: String, val artist: String, val durationMs: Long = 0L) {
    companion object {
        /** null = tidak ada gunanya mencari (radio tanpa judul lagu, suara alam). */
        fun of(track: Track?, shownArtist: String = ""): LyricsQuery? = when {
            track == null || track.audioKind == AudioKind.AMBIENT || track.isPointer -> null
            track.audioKind == AudioKind.RADIO -> parseStreamTitle(shownArtist, track.title)?.let { (a, t) -> LyricsQuery(cleanTitle(t), a) }
            else -> {
                // Nama file sering "Artis - Judul" dengan artis kosong.
                val unknown = track.artist.isBlank() || track.artist == "Artis tidak diketahui"
                val split = if (unknown) parseStreamTitle(track.title, "") else null
                if (split != null) LyricsQuery(cleanTitle(split.second), split.first, track.durationMs)
                else LyricsQuery(cleanTitle(track.title), if (unknown) "" else track.artist, track.durationMs)
            }
        }
    }
}

private val TITLE_NOISE = Regex(
    "[(\\[][^)\\]]*\\b(official|video|lyrics?|lirik|audio|visualizer|remaster(ed)?|hd|hq|4k|mv|live|feat\\.?|ft\\.?|with)\\b[^)\\]]*[)\\]]",
    RegexOption.IGNORE_CASE
)

/** "Rumpang (Official Lyric Video)" → "Rumpang". */
internal fun cleanTitle(raw: String): String =
    raw.replace(TITLE_NOISE, " ").replace(Regex("\\.(mp3|m4a|flac|ogg|wav)$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+"), " ").trim(' ', '-', '|').ifEmpty { raw.trim() }

private val LRC_TIME = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")
private val LRC_WORD_TIME = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")
private val LRC_OFFSET = Regex("\\[offset:\\s*([+-]?\\d+)\\s*]", RegexOption.IGNORE_CASE)

/** Baca format LRC: "[01:23.45] teks". Satu baris boleh punya beberapa waktu; tag lain diabaikan. */
fun parseLrc(raw: String?): List<LyricLine> {
    if (raw.isNullOrBlank()) return emptyList()
    val offset = LRC_OFFSET.find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    val out = ArrayList<LyricLine>()
    for (line in raw.lineSequence()) {
        var end = 0
        val times = ArrayList<Long>(1)
        while (true) {
            val m = LRC_TIME.find(line, end)?.takeIf { it.range.first == end || line.substring(end, it.range.first).isBlank() } ?: break
            val (min, sec, frac) = m.destructured
            val ms = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').toLong()
            times += min.toLong() * 60_000 + sec.toLong() * 1000 + ms
            end = m.range.last + 1
        }
        if (times.isEmpty()) continue
        val text = line.substring(end).replace(LRC_WORD_TIME, "").trim()
        // Offset positif = lirik muncul lebih cepat.
        times.forEach { out += LyricLine((it - offset).coerceAtLeast(0L), text) }
    }
    return out.sortedBy { it.timeMs }
}

/** Baris yang sedang dinyanyikan pada [positionMs]; -1 = belum mulai. */
fun lyricIndexAt(lines: List<LyricLine>, positionMs: Long): Int {
    var lo = 0
    var hi = lines.size - 1
    var found = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (lines[mid].timeMs <= positionMs) { found = mid; lo = mid + 1 } else hi = mid - 1
    }
    return found
}

/**
 * Lirik dari LRCLIB (lrclib.net): basis data terbuka buatan komunitas, tanpa key. Hanya dipanggil saat pengguna
 * membuka panel lirik; hasilnya disimpan di memori saja.
 */
class LyricsRepository(
    private val http: MusicHttp,
    private val isOnline: () -> Boolean = { true },
    private val now: () -> Long = System::currentTimeMillis,
    private val base: String = "https://lrclib.net/api"
) {
    private val memory = object : LinkedHashMap<LyricsQuery, LyricsResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LyricsQuery, LyricsResult>?) = size > 40
    }
    @Volatile private var waitUntil = 0L

    /** Jawaban pencarian bisa ratusan KB, jadi diurai di luar thread tampilan. */
    suspend fun find(query: LyricsQuery): LyricsResult = withContext(Dispatchers.Default) { look(query) }

    private suspend fun look(query: LyricsQuery): LyricsResult {
        if (query.title.isBlank()) return LyricsResult.NotFound
        synchronized(memory) { memory[query] }?.let { return it }
        val left = waitUntil - now()
        if (left > 0) return LyricsResult.Failed(offline = false, waitSeconds = left / 1000 + 1)
        if (!isOnline()) return LyricsResult.Failed(offline = true)
        val result = try {
            exact(query) ?: search(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: MusicHttpException) {
            if (e.code == 429 || e.code == 503) {
                val wait = (e.retryAfterS ?: 60L).coerceIn(5L, 3600L)
                waitUntil = now() + wait * 1000
                return LyricsResult.Failed(offline = false, waitSeconds = wait)
            }
            return LyricsResult.Failed(offline = false)
        } catch (e: java.net.UnknownHostException) {
            return LyricsResult.Failed(offline = true)
        } catch (_: Exception) {
            return LyricsResult.Failed(offline = false)
        }
        synchronized(memory) { memory[query] = result }
        return result
    }

    /** Pencarian tepat (judul + artis + durasi ±2 detik). null = tidak ada, lanjut ke pencarian biasa. */
    private suspend fun exact(q: LyricsQuery): LyricsResult? {
        if (q.artist.isBlank() || q.durationMs <= 0) return null
        val raw = try {
            http.get("$base/get?track_name=${enc(q.title)}&artist_name=${enc(q.artist)}&duration=${(q.durationMs + 500) / 1000}")
        } catch (e: MusicHttpException) {
            if (e.code == 404) return null
            throw e
        }
        return musicJson.parseToJsonElement(raw).obj()?.let(::parseLyrics)?.takeUnless { it.isEmpty }?.let { LyricsResult.Found(it) }
    }

    private suspend fun search(q: LyricsQuery): LyricsResult {
        val path = if (q.artist.isBlank()) "q=${enc(q.title)}" else "track_name=${enc(q.title)}&artist_name=${enc(q.artist)}"
        val items = musicJson.parseToJsonElement(http.get("$base/search?$path")).arr().orEmpty().mapNotNull { it.obj() }
        val best = bestLyrics(items, q) ?: return LyricsResult.NotFound
        return LyricsResult.Found(best)
    }
}

internal fun parseLyrics(o: JsonObject): Lyrics {
    val synced = parseLrc(o.str("syncedLyrics"))
    val plain = o.str("plainLyrics")?.lines()?.map { it.trim() }?.dropWhile { it.isEmpty() }?.dropLastWhile { it.isEmpty() }.orEmpty()
    val instrumental = (o["instrumental"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
    return Lyrics(synced, plain.ifEmpty { synced.map { it.text } }, instrumental)
}

/** Pilih hasil yang judulnya sama dan durasinya paling dekat; hasil lagu lain ditolak daripada menampilkan lirik yang salah. */
internal fun bestLyrics(items: List<JsonObject>, q: LyricsQuery): Lyrics? {
    fun norm(s: String?) = s.orEmpty().lowercase().filter { it.isLetterOrDigit() }
    val title = norm(q.title)
    val artist = norm(q.artist)
    return items
        .filter { o ->
            val t = norm(cleanTitle(o.str("trackName").orEmpty()))
            val a = norm(o.str("artistName"))
            t.isNotEmpty() && (t == title || t.startsWith(title) || title.startsWith(t)) &&
                (artist.isEmpty() || a.contains(artist) || (a.isNotEmpty() && artist.contains(a)))
        }
        .map { o ->
            val gap = if (q.durationMs > 0) abs((o.long("duration") ?: 0L) - q.durationMs / 1000) else 0L
            val l = parseLyrics(o)
            // Versi lain yang panjangnya berbeda: teksnya benar tetapi waktunya meleset, jadi waktunya tidak dipakai.
            val timed = if (gap > 3) l.copy(synced = emptyList()) else l
            timed to gap + (if (timed.synced.isEmpty()) 6 else 0) + (if (norm(o.str("trackName")) == title) 0 else 3)
        }
        .filter { !it.first.isEmpty }
        .minByOrNull { it.second }?.first
}
