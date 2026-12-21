package id.hpdealfinder

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.GenreInfo
import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.MusicLibraryData
import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.music.QueueItem
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.UserPlaylist
import id.hpdealfinder.ui.music.LoadState
import id.hpdealfinder.ui.music.MusicActions
import id.hpdealfinder.ui.music.MusicDiscoverPage
import id.hpdealfinder.ui.music.MusicHomePage
import id.hpdealfinder.ui.music.MusicHubScaffold
import id.hpdealfinder.ui.music.MusicLibraryPage
import id.hpdealfinder.ui.music.MusicSearchPage
import id.hpdealfinder.ui.music.MusicTab
import id.hpdealfinder.ui.music.NowInfo
import id.hpdealfinder.ui.music.NowPlayingScreen
import id.hpdealfinder.ui.music.QueueScreen
import id.hpdealfinder.ui.music.SearchState
import id.hpdealfinder.ui.theme.AppThemeMode
import id.hpdealfinder.ui.theme.MallHuntTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Screenshot bagian Musik di JVM (Robolectric). Gambar sampul dari internet tidak dimuat di sini, jadi
 * yang tampil adalah cadangan ikon disk. Tidak pernah menggagalkan build.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class MusicScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val outDir = File("build/ui-shots").apply { mkdirs() }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        runCatching {
            compose.mainClock.autoAdvance = false
            compose.setContent {
                MallHuntTheme(themeMode = AppThemeMode.DARK) {
                    Box(Modifier.fillMaxWidth().height(860.dp)) { content() }
                }
            }
            compose.mainClock.advanceTimeBy(1_500)
            compose.onRoot().captureRoboImage(
                filePath = File(outDir, "$name.png").path,
                roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)
            )
            println("UI-SHOT saved $name")
        }.onFailure { println("UI-SHOT gagal $name: " + it.stackTraceToString().lines().take(40).joinToString(" | ")) }
    }

    private val tracks = listOf(
        Track("dz:1", "Evaluasi", "Hindia", "dz:10", "Menari dengan Bayangan", "dz:100", null, 213_000, "Pop", 2019, "https://x/1.mp3", AudioKind.PREVIEW, "Deezer", "https://d/1", 1),
        Track("dz:2", "Rumpang", "Nadin Amizah", "dz:11", "Kalah Bertaruh", "dz:101", null, 245_000, "Indie", 2023, "https://x/2.mp3", AudioKind.PREVIEW, "Deezer", null, 2),
        Track("dz:3", "Tak Segampang Itu", "Anggi Marito", "dz:12", "Tak Segampang Itu", "dz:102", null, 228_000, "Pop", 2022, "https://x/3.mp3", AudioKind.PREVIEW, "Deezer", null, 3),
        Track("it:4", "Komang", "Raim Laode", "it:13", "Komang", "it:103", null, 203_000, "Pop", 2022, null, AudioKind.PREVIEW, "iTunes", null, 4),
        Track("local:5", "Rekaman Gitar", "Artis tidak diketahui", null, "", null, null, 180_000, null, null, "content://x", AudioKind.FULL, "HP")
    )
    private val playing = MusicUiState(
        connected = true, hasMedia = true, isPlaying = true, title = "Evaluasi", artist = "Hindia",
        currentMediaId = "dz:1", positionMs = 74_000, durationMs = 213_000, album = "Menari dengan Bayangan",
        currentTrack = tracks[0], currentIndex = 0,
        queue = tracks.mapIndexed { i, t -> QueueItem(i, t.id, t.title, t.artist, null, t.audioKind == AudioKind.PREVIEW) }
    )
    private val now = NowInfo("dz:1", true, setOf("dz:2"))
    private val library = MusicLibraryData(
        favorites = listOf(tracks[1]), recent = tracks.take(3),
        playlists = listOf(UserPlaylist("p1", "Santai Sore", tracks.take(3)), UserPlaylist("p2", "Fokus Kerja", emptyList()))
    )
    private val genres = listOf("Pop", "Rap/Hip Hop", "Rock", "Dance", "R&B", "Jazz").mapIndexed { i, n -> GenreInfo("dz:$i", n) }

    @Test fun musicHome() = shoot("music-home") {
        MusicHubScaffold(MusicTab.HOME, {}, playing, {}, null) { pad ->
            MusicHomePage(
                library, LoadState(data = tracks.take(4), provider = "dz"), LoadState(data = tracks.drop(1)), LoadState(data = genres),
                true, now, MusicActions.None, {}, {}, {}, {}, {}, {}, pad, hourOfDay = 20
            )
        }
    }

    @Test fun musicSearchResults() = shoot("music-search") {
        MusicHubScaffold(MusicTab.SEARCH, {}, playing, {}, "Ditambahkan ke antrean") { pad ->
            MusicSearchPage(SearchState(query = "hindia", items = tracks, provider = "dz", nextOffset = null),
                listOf("Hindia"), now, MusicActions.None, {}, {}, {}, pad)
        }
    }

    @Test fun musicSearchOffline() = shoot("music-search-offline") {
        MusicHubScaffold(MusicTab.SEARCH, {}, MusicUiState(), {}, null) { pad ->
            MusicSearchPage(SearchState(query = "hindia", error = MusicErrorKind.OFFLINE), emptyList(), NowInfo(), MusicActions.None, {}, {}, {}, pad)
        }
    }

    @Test fun musicDiscover() = shoot("music-discover") {
        MusicHubScaffold(MusicTab.DISCOVER, {}, playing, {}, null) { pad ->
            MusicDiscoverPage(LoadState(data = genres), null, LoadState(), LoadState(data = tracks), now, MusicActions.None, {}, {}, {}, pad)
        }
    }

    @Test fun musicLibrary() = shoot("music-library") {
        MusicHubScaffold(MusicTab.LIBRARY, {}, playing, {}, null) { pad ->
            MusicLibraryPage(library, {}, {}, {}, {}, {}, pad)
        }
    }

    @Test fun musicNowPlaying() = shoot("music-now-playing") {
        NowPlayingScreen(playing, true, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {})
    }

    @Test fun musicQueue() = shoot("music-queue") {
        QueueScreen(playing, onClose = {})
    }
}
