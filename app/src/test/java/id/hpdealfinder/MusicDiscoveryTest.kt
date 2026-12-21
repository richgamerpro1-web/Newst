package id.hpdealfinder

import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.DeezerCatalog
import id.hpdealfinder.music.ItunesCatalog
import id.hpdealfinder.music.MusicApiException
import id.hpdealfinder.music.MusicCache
import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.MusicHttp
import id.hpdealfinder.music.MusicHttpException
import id.hpdealfinder.music.MusicLibraryData
import id.hpdealfinder.music.MusicLibraryOps
import id.hpdealfinder.music.MusicRepository
import id.hpdealfinder.music.MusicResult
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.interleave
import id.hpdealfinder.music.parseYear
import id.hpdealfinder.music.trackSubtitle
import id.hpdealfinder.music.waveformLevels
import id.hpdealfinder.ui.music.accentFromPixels
import id.hpdealfinder.ui.music.greetingFor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.nio.file.Files

/** Logika Music Discovery tanpa jaringan: parser API, fallback, cache, offline, pagination, data pribadi. */
class MusicDiscoveryTest {

    // ---- contoh jawaban sesuai format dokumentasi resmi ----
    private val deezerSearch = """
        {"data":[
          {"id":3135556,"readable":true,"title":"Harder, Better, Faster, Stronger","title_short":"Harder, Better, Faster, Stronger",
           "link":"https://www.deezer.com/track/3135556","duration":224,"rank":956167,"explicit_lyrics":false,
           "preview":"https://cdnt-preview.dzcdn.net/api/1/1/a/b/c/0/abc.mp3?hdnea=exp=1",
           "artist":{"id":27,"name":"Daft Punk","picture_medium":"https://e-cdns-images.dzcdn.net/images/artist/x/250x250.jpg","type":"artist"},
           "album":{"id":302127,"title":"Discovery","cover_medium":"https://e-cdns-images.dzcdn.net/images/cover/y/250x250.jpg",
                    "cover_xl":"https://e-cdns-images.dzcdn.net/images/cover/y/1000x1000.jpg","type":"album"},
           "type":"track"},
          {"id":3135553,"title":"One More Time","duration":320,"preview":"","link":"https://www.deezer.com/track/3135553",
           "artist":{"id":27,"name":"Daft Punk"},"album":{"id":302127,"title":"Discovery"},"type":"track"}
        ],"total":120,"next":"https://api.deezer.com/search?q=daft%20punk&index=25"}
    """.trimIndent()

    private val deezerAlbum = """
        {"id":302127,"title":"Discovery","link":"https://www.deezer.com/album/302127","cover_big":"https://img/500.jpg",
         "release_date":"2001-03-07","nb_tracks":14,"genres":{"data":[{"id":113,"name":"Dance"}]},
         "artist":{"id":27,"name":"Daft Punk"},
         "tracks":{"data":[{"id":3135553,"title":"One More Time","duration":320,"preview":"https://p/1.mp3",
                            "artist":{"id":27,"name":"Daft Punk"},"type":"track"}]}}
    """.trimIndent()

    private val itunesSearch = """
        {"resultCount":3,"results":[
          {"wrapperType":"track","kind":"song","artistId":1419227,"collectionId":1440857781,"trackId":1440858236,
           "artistName":"Hindia","collectionName":"Menari dengan Bayangan","trackName":"Evaluasi",
           "artworkUrl100":"https://is1-ssl.mzstatic.com/image/thumb/Music/v4/aa/100x100bb.jpg",
           "previewUrl":"https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview/x.m4a",
           "trackTimeMillis":213000,"primaryGenreName":"Indonesian Pop","releaseDate":"2019-11-29T12:00:00Z",
           "trackViewUrl":"https://music.apple.com/id/album/evaluasi/1440857781?i=1440858236"},
          {"wrapperType":"track","kind":"music-video","trackId":1,"trackName":"Video"},
          {"wrapperType":"collection","collectionId":5,"collectionName":"Album"}
        ]}
    """.trimIndent()

    /** HTTP palsu: jawaban dipilih dari potongan URL; menghitung panggilan. */
    private class FakeHttp(val routes: Map<String, () -> String>) : MusicHttp {
        val calls = ArrayList<String>()
        override suspend fun get(url: String): String {
            calls += url
            val route = routes.entries.firstOrNull { url.contains(it.key) } ?: throw IOException("tidak ada rute: $url")
            return route.value()
        }
    }

    private fun tempCache() = MusicCache(Files.createTempDirectory("music-cache").toFile())

    @Test fun deezerSearchParsesMetadataPreviewAndPaging() = runBlocking {
        val http = FakeHttp(mapOf("/search" to { deezerSearch }))
        val page = DeezerCatalog(http, "https://api").search("daft punk", 0, 25)
        assertEquals(2, page.items.size)
        val t = page.items[0]
        assertEquals("dz:3135556", t.id)
        assertEquals("Harder, Better, Faster, Stronger", t.title)
        assertEquals("Daft Punk", t.artist)
        assertEquals("dz:27", t.artistId)
        assertEquals("Discovery", t.album)
        assertEquals("dz:302127", t.albumId)
        assertEquals(224_000L, t.durationMs)
        assertTrue(t.artworkUrl!!.contains("1000x1000"))
        assertEquals(AudioKind.PREVIEW, t.audioKind)
        assertTrue(t.playable)
        assertEquals("Deezer", t.source)
        // Pratinjau kosong = tidak boleh diputar (metadata tetap ditampilkan).
        assertFalse(page.items[1].playable)
        assertEquals(2, page.nextOffset)
        assertTrue(http.calls.single().contains("q=daft+punk") && http.calls.single().contains("index=0"))
    }

    @Test fun deezerAlbumGivesGenreAndYearToTracks() = runBlocking {
        val album = DeezerCatalog(FakeHttp(mapOf("/album/302127" to { deezerAlbum })), "https://api").album("dz:302127")
        assertEquals("Dance", album.genre)
        assertEquals(2001, album.year)
        val t = album.tracks.single()
        assertEquals("Dance", t.genre)
        assertEquals(2001, t.year)
        assertEquals("Discovery", t.album)
        assertEquals("https://img/500.jpg", t.artworkUrl)
    }

    @Test fun deezerErrorBodyBecomesException() = runBlocking {
        val http = FakeHttp(mapOf("/chart" to { """{"error":{"type":"Exception","message":"Quota limit exceeded","code":4}}""" }))
        val e = runCatching { DeezerCatalog(http, "https://api").trending(10) }.exceptionOrNull()
        assertTrue(e is MusicApiException && e.message!!.contains("Quota"))
    }

    @Test fun itunesParsesSongsOnlyWithGenreYearAndBigArtwork() = runBlocking {
        val page = ItunesCatalog(FakeHttp(mapOf("/search" to { itunesSearch })), "ID", "https://it", "https://rss").search("hindia", 0, 25)
        val t = page.items.single()
        assertEquals("it:1440858236", t.id)
        assertEquals("Evaluasi", t.title)
        assertEquals("Hindia", t.artist)
        assertEquals("Indonesian Pop", t.genre)
        assertEquals(2019, t.year)
        assertEquals(213_000L, t.durationMs)
        assertTrue(t.artworkUrl!!.endsWith("/600x600bb.jpg"))
        assertEquals("iTunes", t.source)
        assertNull(page.nextOffset)
    }

    @Test fun itunesTrendingMergesRssWithLookupPreviews() = runBlocking {
        val rss = """{"feed":{"results":[
            {"id":"1440858236","name":"Evaluasi","artistName":"Hindia","artworkUrl100":"https://a/100x100bb.jpg","genres":[{"name":"Pop"}]},
            {"id":"999","name":"Tanpa Lookup","artistName":"X","releaseDate":"2024-01-02"}]}}"""
        val http = FakeHttp(mapOf("/most-played/" to { rss }, "/lookup" to { itunesSearch }))
        val list = ItunesCatalog(http, "ID", "https://it", "https://rss").trending(50)
        assertEquals(listOf("it:1440858236", "it:999"), list.map { it.id })
        assertEquals(1, list[0].rank)
        assertTrue(list[0].playable)
        assertFalse(list[1].playable)
        assertEquals(2024, list[1].year)
        assertTrue(http.calls.any { it.contains("/api/v2/id/music/most-played/50/songs.json") })
    }

    @Test fun repositoryFallsBackToSecondProviderAndCaches() = runBlocking {
        val dz = FakeHttp(mapOf("/search" to { throw MusicHttpException(503, "HTTP 503") }))
        val it = FakeHttp(mapOf("/search" to { itunesSearch }))
        val repo = MusicRepository(listOf(DeezerCatalog(dz, "https://api"), ItunesCatalog(it, "ID", "https://it", "https://rss")), tempCache())
        val first = repo.search("hindia")
        assertTrue(first is MusicResult.Ok && first.provider == "it" && !first.fromCache)
        val second = repo.search("Hindia ")
        assertTrue(second is MusicResult.Ok && second.fromCache)
        assertEquals(1, it.calls.size)
    }

    @Test fun repositoryUsesStaleCacheWhenOfflineAndReportsOfflineWithoutCache() = runBlocking {
        var online = true
        var clock = 0L
        val http = FakeHttp(mapOf("/search" to { deezerSearch }))
        val repo = MusicRepository(listOf(DeezerCatalog(http, "https://api")), tempCache(), { online }, { clock })
        assertTrue(repo.search("daft punk") is MusicResult.Ok)
        online = false
        clock = MusicRepository.SEARCH_TTL + 1
        val stale = repo.search("daft punk")
        assertTrue(stale is MusicResult.Ok && stale.stale && stale.fromCache)
        val none = repo.search("lagu lain")
        assertTrue(none is MusicResult.Err && none.kind == MusicErrorKind.OFFLINE)
        assertEquals(1, http.calls.size)
    }

    @Test fun repositoryReportsServerAndEmptyErrors() = runBlocking {
        val failing = MusicRepository(listOf(DeezerCatalog(FakeHttp(emptyMap()), "https://api")), tempCache())
        val err = failing.search("x")
        assertTrue(err is MusicResult.Err && err.kind == MusicErrorKind.SERVER)
        val empty = MusicRepository(listOf(DeezerCatalog(FakeHttp(mapOf("/search" to { """{"data":[],"total":0}""" })), "https://api")), tempCache())
        val e2 = empty.search("zzzz")
        assertTrue(e2 is MusicResult.Err && e2.kind == MusicErrorKind.EMPTY)
        assertTrue(empty.search("   ") is MusicResult.Err)
    }

    @Test fun nextPageStaysOnSameProvider() = runBlocking {
        val dz = FakeHttp(mapOf("/search" to { deezerSearch }))
        val it = FakeHttp(mapOf("/search" to { itunesSearch }))
        val repo = MusicRepository(listOf(DeezerCatalog(dz, "https://api"), ItunesCatalog(it, "ID", "https://it", "https://rss")), tempCache())
        val page2 = repo.search("hindia", offset = 0, provider = "it")
        assertTrue(page2 is MusicResult.Ok && page2.provider == "it")
        assertTrue(dz.calls.isEmpty())
    }

    @Test fun libraryFavoritesRecentAndPlaylists() {
        val a = Track("dz:1", "A", "Hindia")
        val b = Track("dz:2", "B", "Hindia")
        val c = Track("it:3", "C", "Nadin")
        var d = MusicLibraryData()
        d = MusicLibraryOps.toggleFavorite(d, a)
        assertTrue(MusicLibraryOps.isFavorite(d, "dz:1"))
        d = MusicLibraryOps.toggleFavorite(d, a)
        assertFalse(MusicLibraryOps.isFavorite(d, "dz:1"))

        d = MusicLibraryOps.addRecent(d, a)
        d = MusicLibraryOps.addRecent(d, b)
        d = MusicLibraryOps.addRecent(d, a)
        assertEquals(listOf("dz:1", "dz:2"), d.recent.map { it.id })
        var big = MusicLibraryData()
        repeat(80) { big = MusicLibraryOps.addRecent(big, Track("x:$it", "t$it", "z")) }
        assertEquals(MusicLibraryOps.MAX_RECENT, big.recent.size)

        d = MusicLibraryOps.createPlaylist(d, "  Santai  ", 1L, "p1", first = c)
        d = MusicLibraryOps.addToPlaylist(d, "p1", a, 2L)
        d = MusicLibraryOps.addToPlaylist(d, "p1", a, 3L)
        assertEquals("Santai", d.playlists.single().name)
        assertEquals(listOf("it:3", "dz:1"), d.playlists.single().tracks.map { it.id })
        d = MusicLibraryOps.movePlaylistTrack(d, "p1", 1, 0, 4L)
        assertEquals(listOf("dz:1", "it:3"), d.playlists.single().tracks.map { it.id })
        d = MusicLibraryOps.removeFromPlaylist(d, "p1", "dz:1", 5L)
        assertEquals(listOf("it:3"), d.playlists.single().tracks.map { it.id })
        d = MusicLibraryOps.renamePlaylist(d, "p1", "Fokus", 6L)
        assertEquals("Fokus", d.playlists.single().name)
        assertEquals(listOf("Hindia", "Nadin"), MusicLibraryOps.topArtists(MusicLibraryOps.toggleFavorite(d, c)).take(2).sorted())
        d = MusicLibraryOps.deletePlaylist(d, "p1")
        assertTrue(d.playlists.isEmpty())
    }

    @Test fun helpers() {
        assertEquals(listOf(1, 10, 2, 20, 3), interleave(listOf(listOf(1, 2, 3), listOf(10, 20))))
        assertEquals(2019, parseYear("2019-11-29T12:00:00Z"))
        assertNull(parseYear("abcd"))
        assertNull(parseYear(null))
        assertEquals("Hindia · Album · 2019", trackSubtitle(Track("x", "t", "Hindia", album = "Album", year = 2019)))
        assertEquals("Selamat pagi", greetingFor(7))
        assertEquals("Selamat malam", greetingFor(23))
        val w1 = waveformLevels("dz:1", 40)
        assertTrue(w1.contentEquals(waveformLevels("dz:1", 40)))
        assertFalse(w1.contentEquals(waveformLevels("dz:2", 40)))
        assertTrue(w1.all { it in 0.15f..1f })
        assertEquals(0, waveformLevels("x", 0).size)
    }

    @Test fun accentIgnoresGrayAndFindsColor() {
        assertNull(accentFromPixels(IntArray(64) { 0xFF808080.toInt() }))
        val red = accentFromPixels(IntArray(64) { if (it % 4 == 0) 0xFFD02030.toInt() else 0xFF202020.toInt() })
        assertNotNull(red)
        assertTrue(red!!.red > red.green && red.red > red.blue)
    }
}
