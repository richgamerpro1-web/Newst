package id.hpdealfinder

import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.AudiusCatalog
import id.hpdealfinder.music.LyricLine
import id.hpdealfinder.music.LyricsQuery
import id.hpdealfinder.music.LyricsRepository
import id.hpdealfinder.music.LyricsResult
import id.hpdealfinder.music.MusicCache
import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.MusicHttp
import id.hpdealfinder.music.MusicHttpException
import id.hpdealfinder.music.MusicLibraryData
import id.hpdealfinder.music.MusicLibraryOps
import id.hpdealfinder.music.MusicRepository
import id.hpdealfinder.music.MusicResult
import id.hpdealfinder.music.MusicStore
import id.hpdealfinder.music.RadioCatalog
import id.hpdealfinder.music.RadioGroup
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.UserPlaylist
import id.hpdealfinder.music.cleanTitle
import id.hpdealfinder.music.lyricIndexAt
import id.hpdealfinder.music.parseLrc
import id.hpdealfinder.music.parseStreamTitle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.nio.file.Files
import kotlin.random.Random

/** Sumber musik baru (radio, lagu penuh Audius, lirik LRCLIB) tanpa jaringan: jawaban palsu sesuai format aslinya. */
class MusicSourcesTest {
    private class FakeHttp(val answer: (String) -> String) : MusicHttp {
        val calls = ArrayList<String>()
        override suspend fun get(url: String): String { calls += url; return answer(url) }
    }

    // ---- Radio ----
    private fun station(
        id: String, name: String, url: String = "https://siar.example/$id", tags: String = "", codec: String = "MP3",
        hls: Int = 0, ok: Int = 1, icon: String = "https://siar.example/$id.png"
    ) = """{"stationuuid":"$id","name":"$name","url":"$url","url_resolved":"$url","homepage":"https://radio.example","favicon":"$icon",
        "tags":"$tags","country":"Indonesia","countrycode":"ID","state":"Jakarta","codec":"$codec","bitrate":128,"hls":$hls,"lastcheckok":$ok,"clickcount":9}"""

    @Test fun radioKeepsOnlyStationsTheAppCanPlay() = runBlocking {
        val http = FakeHttp { url ->
            if (url.contains("/json/servers")) """[{"ip":"1.1.1.1","name":"de1.api.radio-browser.info"},{"name":"jahat.example.com"}]"""
            else "[" + listOf(
                station("a", "  Mettaswara   Dangdut ", icon = "http://tidak-aman.example/x.png"),
                station("b", "Prambors", tags = "pop,top 40, hits"),
                station("c", "Tanpa enkripsi", url = "http://siar.example/c"),
                station("d", "Siaran HLS", hls = 1),
                station("e", "Codec aneh", codec = "WMA"),
                station("f", "Mati", ok = 0),
                station("g", "PRAMBORS!"),
                station("h", "Alamat sama", url = "https://siar.example/b")
            ).joinToString(",") + "]"
        }
        val list = RadioCatalog(http, directory = "https://all/json/servers").trending(600)
        assertEquals(listOf("rb:a", "rb:b"), list.map { it.id })
        val first = list[0]
        assertEquals("Mettaswara Dangdut", first.title)
        assertEquals("Jakarta, Indonesia", first.artist)
        assertEquals(AudioKind.RADIO, first.audioKind)
        assertTrue(first.playable && first.endless)
        assertNull("gambar tanpa enkripsi diblokir aplikasi", first.artworkUrl)
        assertEquals("pop, top 40, hits", list[1].genre)
        // Alamat server dari internet disaring: hanya *.api.radio-browser.info yang dihubungi.
        assertTrue(http.calls[1].startsWith("https://de1.api.radio-browser.info/json/stations/search?countrycode=ID"))
        assertTrue(http.calls.none { "jahat" in it })
        // Banyak stasiun Indonesia hanya menyebut jenisnya di nama.
        assertTrue(RadioGroup.DANGDUT.matches(first) && !RadioGroup.DANGDUT.matches(list[1]))
        assertTrue(RadioGroup.POP.matches(list[1]) && RadioGroup.ALL.matches(list[1]))
    }

    @Test fun radioMovesToAnotherServerAndRemembersIt() = runBlocking {
        val http = FakeHttp { url ->
            when {
                url.contains("/json/servers") -> throw IOException("direktori mati")
                url.startsWith("https://de1.") -> throw MusicHttpException(502, "HTTP 502")
                else -> "[${station("a", "Radio A")}]"
            }
        }
        // Benih acak apa pun: hasilnya harus tetap ketemu lewat server yang hidup.
        for (seed in 0..5) {
            val radio = RadioCatalog(http, random = Random(seed), directory = "https://all/json/servers")
            assertEquals("Radio A", radio.trending(10).single().title)
            http.calls.clear()
            radio.genreTracks("rb:k-pop", 10)
            assertEquals(1, http.calls.size)
            assertTrue(http.calls[0].startsWith("https://fi1.") && "tag=k-pop" in http.calls[0])
        }
    }

    /** Jawaban laporan "stasiun didengar" berupa satu objek, bukan daftar seperti panggilan lain. */
    @Test fun radioPlayIsReportedToOneServerOnly() = runBlocking {
        val http = FakeHttp { url ->
            when {
                "/json/servers" in url -> """[{"name":"de1.api.radio-browser.info"},{"name":"fi1.api.radio-browser.info"},{"name":"nl1.api.radio-browser.info"}]"""
                "/json/url/" in url -> """{"ok":"true","message":"retrieved station url","stationuuid":"a","name":"Radio A","url":"https://siar.example/a"}"""
                else -> "[${station("a", "Radio A")}]"
            }
        }
        val radio = RadioCatalog(http, directory = "https://all/json/servers")
        radio.trending(10)
        http.calls.clear()
        radio.reportPlayed("rb:a")
        assertEquals("cukup satu server", 1, http.calls.size)
        assertTrue(http.calls[0].endsWith("/json/url/a"))
        // Daftar servernya tetap diingat.
        radio.trending(10)
        assertEquals(2, http.calls.size)
        assertTrue(http.calls.none { "/json/servers" in it })
    }

    @Test fun radioRepositoryKeepsStationsForOffline() = runBlocking {
        var online = true
        var clock = 0L
        val http = FakeHttp { url -> if ("/json/servers" in url) "[]" else "[${station("a", "Radio A")}]" }
        val cache = MusicCache(Files.createTempDirectory("radio").toFile())
        val repo = MusicRepository(listOf(RadioCatalog(http)), cache, { online }, { clock }, chartTtlMs = 12 * 3_600_000L)
        assertTrue(repo.trending(600) is MusicResult.Ok)
        val before = http.calls.size
        clock = 11 * 3_600_000L
        assertTrue((repo.trending(600) as MusicResult.Ok).fromCache)
        assertEquals("belum 12 jam: tidak menghubungi server lagi", before, http.calls.size)
        online = false
        clock = 99 * 3_600_000L
        assertTrue((repo.trending(600) as MusicResult.Ok).stale)
    }

    @Test fun streamTitlesAreSplitOnlyWhenTheyAreSongs() {
        assertEquals("Hindia" to "Evaluasi", parseStreamTitle("  Hindia - Evaluasi ", "Prambors"))
        assertEquals("Tulus" to "Hati-Hati di Jalan - Live", parseStreamTitle("Tulus - Hati-Hati di Jalan - Live", "X"))
        for (raw in listOf(null, "", " - ", "Prambors", "PRAMBORS ", "Iklan", "https://situs - promo", "- Judul saja"))
            assertNull("$raw", parseStreamTitle(raw, "Prambors"))
    }

    // ---- Audius ----
    private fun audius(id: String, extra: String = "", genre: String = "Lo-Fi") =
        """{"id":"$id","title":"Lagu $id","duration":183,"genre":"$genre","release_date":"2024-05-01T00:00:00Z","permalink":"/nadi/lagu-$id",
        "artwork":{"150x150":"https://cdn/150.jpg","480x480":"https://cdn/480.jpg"},"user":{"id":"u1","name":"Nadi","handle":"nadi"},
        "is_streamable":true,"access":{"stream":true}$extra}"""

    @Test fun audiusShowsOnlyFreeOpenMusic() = runBlocking {
        val http = FakeHttp {
            """{"data":[${audius("ok")},${audius("gated", ""","is_stream_gated":true""")},${audius("del", ""","is_delete":true""")},
            ${audius("hid", ""","is_unlisted":true""")},${audius("pod", genre = "Podcasts")},{"id":"rusak"}]}"""
        }
        val t = AudiusCatalog(http).genreTracks("au:Hip-Hop/Rap", 50).single()
        assertEquals("au:ok", t.id)
        assertEquals("Nadi", t.artist)
        assertEquals("au:u1", t.artistId)
        assertEquals(183_000L, t.durationMs)
        assertEquals(2024, t.year)
        assertEquals("https://cdn/480.jpg", t.artworkUrl)
        assertEquals("https://audius.co/nadi/lagu-ok", t.sourceUrl)
        assertEquals(AudioKind.STREAM, t.audioKind)
        assertFalse(t.endless)
        assertEquals(1, t.rank)
        assertEquals("https://api.audius.co/v1/tracks/ok/stream?app_name=MallHuntMusic", t.audioUrl)
        assertTrue("genre=Hip-Hop%2FRap" in http.calls.single() && "app_name=MallHuntMusic" in http.calls.single())
    }

    @Test fun audiusContentIsNeverWrittenToThePhone() = runBlocking {
        val song = AudiusCatalog(FakeHttp { """{"data":[${audius("ok")}]}""" }).byIds(listOf("au:ok")).single()
        val own = Track("dz:1", "Evaluasi", "Hindia")
        val dir = Files.createTempDirectory("musik").toFile()
        val file = java.io.File(dir, "library.json")
        val store = MusicStore(file)
        store.toggleFavorite(own)
        store.toggleFavorite(song)
        store.recordPlayed(song)
        store.createPlaylist("Santai", song)
        // Di layar tetap lengkap selama sesi ini.
        assertEquals("Lagu ok", store.data.value.favorites[0].title)
        val end = System.nanoTime() + 5_000_000_000L
        while ((!file.isFile || "Santai" !in file.readText()) && System.nanoTime() < end) Thread.sleep(10)
        val saved = file.readText()
        assertTrue("Evaluasi" in saved && "au:ok" in saved)
        for (secret in listOf("Lagu ok", "Nadi", "cdn", "audius.co")) assertFalse("$secret ikut tersimpan", secret in saved)

        // Dibuka lagi: hanya penunjuk, lalu diisi ulang dari internet.
        val again = MusicStore(file).data.value
        assertEquals(listOf("au:ok"), MusicLibraryOps.pointers(again))
        assertTrue(again.favorites[0].isPointer && !again.favorites[0].playable)
        val filled = MusicLibraryOps.fill(again, listOf(song))
        assertEquals(song, filled.favorites[0])
        assertEquals(song, filled.playlists.single().tracks.single())
        assertEquals(own, filled.favorites[1])
        assertTrue(MusicLibraryOps.pointers(filled).isEmpty())
    }

    @Test fun manyPointersAreFetchedInSmallGroups() = runBlocking {
        val http = FakeHttp { """{"data":[]}""" }
        AudiusCatalog(http).byIds((1..90).map { "au:x$it" })
        assertEquals(3, http.calls.size)
        assertTrue(http.calls.first().startsWith("https://api.audius.co/v1/tracks?id=x1&id=x2&"))
    }

    @Test fun radioAndFreeSongsDoNotSteerRecommendations() {
        val data = MusicLibraryData(
            favorites = listOf(Track("rb:1", "Prambors", "Jakarta", audioKind = AudioKind.RADIO), Track("dz:1", "Evaluasi", "Hindia")),
            recent = listOf(Track("au:1", "x", "Nadi", audioKind = AudioKind.STREAM), Track("rb:1", "Prambors", "Jakarta", audioKind = AudioKind.RADIO)),
            playlists = listOf(UserPlaylist("p", "P"))
        )
        assertEquals(listOf("Hindia"), MusicLibraryOps.topArtists(data))
    }

    // ---- Lirik ----
    @Test fun lrcHandlesOffsetsRepeatsAndWordTags() {
        val lrc = """
            [ar:Contoh]
            [offset:+500]
            [00:12.50]Baris satu
            [00:05.00][01:05.5]Reff
            [02:03]<00:01.00>Kata <00:02.00>demi kata
            [00:20.00]
            bukan baris lirik
        """.trimIndent()
        assertEquals(
            listOf(LyricLine(4_500, "Reff"), LyricLine(12_000, "Baris satu"), LyricLine(19_500, ""), LyricLine(65_000, "Reff"), LyricLine(122_500, "Kata demi kata")),
            parseLrc(lrc)
        )
        assertTrue(parseLrc(null).isEmpty() && parseLrc("tanpa waktu").isEmpty())
        val lines = parseLrc(lrc)
        assertEquals(-1, lyricIndexAt(lines, 0))
        assertEquals(0, lyricIndexAt(lines, 4_500))
        assertEquals(1, lyricIndexAt(lines, 19_499))
        assertEquals(4, lyricIndexAt(lines, 9_999_999))
        assertEquals(-1, lyricIndexAt(emptyList(), 5))
    }

    private fun lyric(track: String, artist: String, seconds: Int, synced: String? = null, plain: String? = null, instrumental: Boolean = false) =
        """{"trackName":"$track","artistName":"$artist","duration":$seconds,"instrumental":$instrumental,
        "plainLyrics":${plain?.let { "\"$it\"" }},"syncedLyrics":${synced?.let { "\"$it\"" }}}"""

    private val song = LyricsQuery("Contoh", "Penyanyi", 200_000)

    @Test fun lyricsUseExactMatchFirstAndAreFetchedOnce() = runBlocking {
        val http = FakeHttp { lyric("Contoh", "Penyanyi", 200, synced = "[00:01.00]la la") }
        val repo = LyricsRepository(http)
        val found = repo.find(song) as LyricsResult.Found
        assertEquals(listOf(LyricLine(1_000, "la la")), found.lyrics.synced)
        assertEquals(listOf("la la"), found.lyrics.plain)
        repo.find(song)
        assertEquals("https://lrclib.net/api/get?track_name=Contoh&artist_name=Penyanyi&duration=200", http.calls.single())
    }

    @Test fun lyricsSearchRejectsOtherSongsAndDropsWrongTiming() = runBlocking {
        val http = FakeHttp { url ->
            if ("/get?" in url) throw MusicHttpException(404, "HTTP 404")
            "[" + listOf(
                lyric("Lagu Lain", "Penyanyi", 200, synced = "[00:01.00]salah"),
                lyric("Contoh", "Orang Lain", 200, synced = "[00:01.00]salah"),
                lyric("Contoh (Live)", "Penyanyi", 320, synced = "[00:01.00]versi panggung")
            ).joinToString(",") + "]"
        }
        val found = (LyricsRepository(http).find(song) as LyricsResult.Found).lyrics
        assertEquals(listOf("versi panggung"), found.plain)
        assertTrue("durasinya beda 2 menit: waktunya tidak dipakai", found.synced.isEmpty())
        assertEquals(2, http.calls.size)

        val none = LyricsRepository(FakeHttp { url -> if ("/get?" in url) throw MusicHttpException(404, "") else "[]" })
        assertEquals(LyricsResult.NotFound, none.find(song))
    }

    @Test fun lyricsRespectServerLimitAndOffline() = runBlocking {
        var clock = 1_000L
        var online = true
        val http = FakeHttp { throw MusicHttpException(429, "HTTP 429", retryAfterS = 30) }
        val repo = LyricsRepository(http, { online }, { clock })
        assertEquals(LyricsResult.Failed(offline = false, waitSeconds = 30), repo.find(song))
        // Selama disuruh menunggu, server tidak dihubungi lagi sama sekali.
        clock += 10_000
        assertEquals(LyricsResult.Failed(offline = false, waitSeconds = 21), repo.find(LyricsQuery("Lain", "X", 1_000)))
        assertEquals(1, http.calls.size)
        clock += 25_000
        online = false
        assertEquals(LyricsResult.Failed(offline = true), repo.find(song))
        assertEquals(1, http.calls.size)
    }

    @Test fun lyricsQueryIsBuiltFromWhatIsPlaying() {
        assertEquals("Rumpang", cleanTitle("Rumpang (Official Lyric Video)"))
        assertEquals("Kita ke Sana", cleanTitle("Kita ke Sana [Lirik].mp3"))
        assertEquals("(Not) Fine", cleanTitle("(Not) Fine"))
        val file = Track("local:1", "Hindia - Evaluasi (Audio)", "Artis tidak diketahui", durationMs = 9_000, audioKind = AudioKind.FULL)
        assertEquals(LyricsQuery("Evaluasi", "Hindia", 9_000), LyricsQuery.of(file))
        val radio = Track("rb:1", "Prambors", "Jakarta", audioKind = AudioKind.RADIO)
        assertEquals(LyricsQuery("Gajah", "Tulus"), LyricsQuery.of(radio, "Tulus - Gajah"))
        assertNull("radio belum mengirim judul", LyricsQuery.of(radio, "Jakarta"))
        assertNull(LyricsQuery.of(Track("amb:x", "Hujan", "", audioKind = AudioKind.AMBIENT)))
        assertNull(LyricsQuery.of(null))
    }

    @Test fun unknownAudioKindFromNewerVersionDoesNotEraseTheLibrary() {
        val dir = Files.createTempDirectory("musik").toFile()
        val file = java.io.File(dir, "library.json")
        file.writeText("""{"favorites":[{"id":"zz:1","title":"A","artist":"B","audioKind":"HOLOGRAM"},{"id":"dz:1","title":"C","artist":"D"}]}""")
        assertEquals(listOf("zz:1", "dz:1"), MusicStore(file).data.value.favorites.map { it.id })
    }

    @Test fun emptyRadioSearchSaysSo() = runBlocking {
        val repo = MusicRepository(listOf(RadioCatalog(FakeHttp { "[]" })), MusicCache(null))
        val r = repo.search("zzz")
        assertTrue(r is MusicResult.Err && r.kind == MusicErrorKind.EMPTY)
    }
}
