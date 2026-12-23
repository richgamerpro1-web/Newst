package id.hpdealfinder

import id.hpdealfinder.music.AlbumInfo
import id.hpdealfinder.music.ArtistDetail
import id.hpdealfinder.music.GenreInfo
import id.hpdealfinder.music.LyricsQuery
import id.hpdealfinder.music.LyricsRepository
import id.hpdealfinder.music.MusicCache
import id.hpdealfinder.music.MusicCatalog
import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.MusicHttp
import id.hpdealfinder.music.MusicRepository
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.TrackPage
import id.hpdealfinder.ui.music.MusicSearch
import id.hpdealfinder.ui.music.SearchState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Pencarian lagu saat mengetik, dan aturan bahwa jawaban server tidak diurai di thread tampilan. */
class MusicSearchTest {
    /** Penyedia palsu: "[id]:kata:halaman". Kata yang ada di [gates] menunggu sampai gerbangnya dibuka. */
    private class FakeCatalog(override val id: String) : MusicCatalog {
        override val label = id
        val calls = CopyOnWriteArrayList<String>()
        val gates = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
        @Volatile var broken = false
        @Volatile var thread: Thread? = null

        override suspend fun search(query: String, offset: Int, limit: Int): TrackPage {
            thread = Thread.currentThread()
            val key = "$query@$offset"
            calls += key
            gates[key]?.await()
            if (broken) throw IOException("mati")
            // Baris pertama halaman kedua sama dengan baris terakhir halaman pertama.
            val songs = (offset until offset + 3).map { Track(id = "$id:$query:$it", title = "$query $it", artist = "Artis") }
            return TrackPage(songs, nextOffset = if (offset == 0) 2 else null)
        }
        override suspend fun trending(limit: Int): List<Track> = emptyList()
        override suspend fun genres(): List<GenreInfo> = emptyList()
        override suspend fun genreTracks(genreId: String, limit: Int): List<Track> = emptyList()
        override suspend fun artist(id: String): ArtistDetail = error("tidak dipakai")
        override suspend fun album(id: String): AlbumInfo = error("tidak dipakai")
        override suspend fun track(id: String): Track? = null
    }

    private val all = FakeCatalog("dz")
    private val full = FakeCatalog("au")

    private fun withFinder(body: suspend CoroutineScope.(MusicSearch) -> Unit) = runBlocking {
        val repos = mapOf(false to MusicRepository(listOf(all), MusicCache(null)), true to MusicRepository(listOf(full), MusicCache(null)))
        body(MusicSearch(this, typingPauseMs = PAUSE) { repos.getValue(it) })
        coroutineContext.cancelChildren()
    }

    private suspend fun MusicSearch.await(what: (SearchState) -> Boolean): SearchState = withTimeout(5_000) { state.first(what) }
    private suspend fun MusicSearch.search(text: String): SearchState { onQueryChange(text); return await { !it.loading && it.items.isNotEmpty() } }

    /** Keyboard HP menambah spasi sendiri setelah kata dipilih dari saran. Dulu daftarnya jadi "memuat" selamanya. */
    @Test fun aSpaceAfterTheWordKeepsTheResults() = withFinder { finder ->
        val before = finder.search("tulus")
        finder.onQueryChange("tulus ")
        assertFalse(finder.state.value.loading)
        assertEquals("tulus ", finder.state.value.query)
        delay(PAUSE * 4)
        assertFalse(finder.state.value.loading)
        assertEquals(before.items, finder.state.value.items)
        assertEquals("tidak mencari ulang", listOf("tulus@0"), all.calls)
        // Halaman berikutnya tetap bisa dimuat.
        finder.loadMore()
        assertEquals(5, finder.await { !it.loadingMore && it.items.size > 3 }.items.size)
    }

    @Test fun aSpaceWhileWaitingKeepsTheSameRequest() = withFinder { finder ->
        val gate = CompletableDeferred<Unit>().also { all.gates["tulus@0"] = it }
        finder.onQueryChange("tulus")
        withTimeout(5_000) { while (all.calls.isEmpty()) delay(5) }
        finder.onQueryChange("tulus ")
        assertTrue("masih menunggu jawaban", finder.state.value.loading)
        gate.complete(Unit)
        assertEquals("dz:tulus:0", finder.await { !it.loading }.items.first().id)
        assertEquals(1, all.calls.size)
    }

    @Test fun onlyTheLastWordIsSearchedAndShown() = withFinder { finder ->
        // Ketikan cepat: hanya kata terakhir yang dikirim.
        for (t in listOf("t", "tu", "tul")) finder.onQueryChange(t)
        val gate = CompletableDeferred<Unit>().also { all.gates["tul@0"] = it }
        withTimeout(5_000) { while (all.calls.isEmpty()) delay(5) }
        assertEquals(listOf("tul@0"), all.calls)
        // Mengetik lagi selagi menunggu: jawaban lama yang datang terlambat tidak boleh tampil.
        finder.onQueryChange("tulus")
        gate.complete(Unit)
        delay(PAUSE / 2)
        assertTrue(finder.state.value.items.isEmpty())
        assertEquals("dz:tulus:0", finder.await { !it.loading }.items.first().id)
        assertEquals(listOf("tul@0", "tulus@0"), all.calls)
    }

    @Test fun goingBackToTheShownWordNeedsNoNewSearch() = withFinder { finder ->
        val before = finder.search("hindia")
        finder.onQueryChange("hindiaa")
        assertTrue(finder.state.value.loading)
        finder.onQueryChange("hindia")
        assertFalse(finder.state.value.loading)
        delay(PAUSE * 4)
        assertEquals(before, finder.state.value)
        assertEquals(1, all.calls.size)
    }

    @Test fun theNextPageOfAnOldWordNeverMixesIn() = withFinder { finder ->
        finder.search("hindia")
        val gate = CompletableDeferred<Unit>().also { all.gates["hindia@2"] = it }
        finder.loadMore()
        finder.loadMore()
        withTimeout(5_000) { while ("hindia@2" !in all.calls) delay(5) }
        assertEquals("sekali geser, satu permintaan", 1, all.calls.count { it == "hindia@2" })
        finder.onQueryChange("tulus")
        gate.complete(Unit)
        val shown = finder.await { !it.loading }
        assertEquals(listOf("dz:tulus:0", "dz:tulus:1", "dz:tulus:2"), shown.items.map { it.id })
        assertFalse(shown.loadingMore)
        // Baris yang sama di dua halaman hanya tampil sekali, dan daftar berhenti di halaman terakhir.
        finder.loadMore()
        val more = finder.await { !it.loadingMore && it.items.size > 3 }
        assertEquals((0..4).map { "dz:tulus:$it" }, more.items.map { it.id })
        assertNull(more.nextOffset)
    }

    @Test fun switchingTheSourceSearchesTheSameWordThere() = withFinder { finder ->
        finder.search("tulus")
        finder.setFull(true)
        assertTrue(finder.state.value.loading && finder.state.value.items.isEmpty())
        assertEquals("au:tulus:0", finder.await { !it.loading }.items.first().id)
        // Mengosongkan kotak pencarian tidak mengubah sumber yang dipilih.
        finder.onQueryChange("")
        assertEquals(SearchState(full = true), finder.state.value)
        assertEquals("au:hindia:0", finder.search("hindia").items.first().id)
        assertEquals(listOf("tulus@0"), all.calls)
    }

    @Test fun aFailedSearchCanBeRetried() = withFinder { finder ->
        all.broken = true
        finder.onQueryChange("tulus ")
        assertEquals(MusicErrorKind.SERVER, finder.await { it.error != null }.error)
        assertFalse(finder.state.value.loading)
        all.broken = false
        finder.retry()
        val ok = finder.await { !it.loading }
        assertNull(ok.error)
        assertEquals("dz:tulus:0", ok.items.first().id)
    }

    /** Daftar radio hampir 600 KB dan pencarian lirik bisa ratusan KB: menguraikannya di thread tampilan membuat layar tersendat. */
    @Test fun answersAreParsedAwayFromTheCallingThread() = runBlocking {
        val caller = Thread.currentThread()
        MusicRepository(listOf(all), MusicCache(null)).search("tulus")
        assertNotSame(caller, all.thread)
        var lyrics: Thread? = null
        val http = object : MusicHttp {
            override suspend fun get(url: String): String { lyrics = Thread.currentThread(); return "[]" }
        }
        LyricsRepository(http).find(LyricsQuery(title = "Hati-Hati di Jalan", artist = "Tulus"))
        assertTrue("lirik harus sempat dicari", lyrics != null)
        assertNotSame(caller, lyrics)
    }

    private companion object { const val PAUSE = 40L }
}
