package id.hpdealfinder

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.GenreInfo
import id.hpdealfinder.music.LyricLine
import id.hpdealfinder.music.Lyrics
import id.hpdealfinder.music.LyricsResult
import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.MusicLibraryData
import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.music.QueueItem
import id.hpdealfinder.music.RadioGroup
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.UserPlaylist
import id.hpdealfinder.music.audio.AmbientScene
import id.hpdealfinder.music.audio.AudioTap
import id.hpdealfinder.music.audio.EqPreset
import id.hpdealfinder.music.audio.MusicAudio
import id.hpdealfinder.music.audio.SoundSettings
import id.hpdealfinder.ui.music.HomeExtras
import id.hpdealfinder.ui.music.LoadState
import id.hpdealfinder.ui.music.MusicActions
import id.hpdealfinder.ui.music.MusicCalmPage
import id.hpdealfinder.ui.music.MusicDiscoverPage
import id.hpdealfinder.ui.music.MusicFreePage
import id.hpdealfinder.ui.music.MusicHomePage
import id.hpdealfinder.ui.music.MusicHubScaffold
import id.hpdealfinder.ui.music.MusicLibraryPage
import id.hpdealfinder.ui.music.MusicRadioPage
import id.hpdealfinder.ui.music.MusicSearchPage
import id.hpdealfinder.ui.music.MusicTab
import id.hpdealfinder.ui.music.NowInfo
import id.hpdealfinder.ui.music.NowPanel
import id.hpdealfinder.ui.music.NowPlayingScreen
import id.hpdealfinder.ui.music.QueueScreen
import id.hpdealfinder.ui.music.RadioUi
import id.hpdealfinder.ui.music.SearchState
import id.hpdealfinder.ui.theme.AppThemeMode
import id.hpdealfinder.ui.theme.MallHuntTheme
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot bagian Musik di JVM (Robolectric). Sampul tidak diambil dari internet: alamat `https://art/...`
 * dilukis sendiri oleh [FakeArt], dan visualizer diberi suara buatan. Tidak pernah menggagalkan build.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class MusicScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val outDir = File("build/ui-shots").apply { mkdirs() }

    private fun shoot(name: String, height: Int = 860, act: () -> Unit = {}, content: @Composable () -> Unit) {
        runCatching {
            Coil.setImageLoader(ImageLoader.Builder(RuntimeEnvironment.getApplication()).components { add(FakeArt) }.build())
            feedVisualizer()
            compose.mainClock.autoAdvance = false
            compose.setContent {
                MallHuntTheme(themeMode = AppThemeMode.DARK) {
                    Box(Modifier.fillMaxWidth().height(height.dp)) { content() }
                }
            }
            compose.mainClock.advanceTimeBy(1_500)
            act()
            compose.mainClock.advanceTimeBy(1_200)
            compose.onRoot().captureRoboImage(
                filePath = File(outDir, "$name.png").path,
                roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)
            )
            println("UI-SHOT saved $name")
        }.onFailure { println("UI-SHOT gagal $name: " + it.stackTraceToString().lines().take(40).joinToString(" | ")) }
    }

    /** Suara buatan 3 detik (bas drum, akor, desis) supaya visualizer punya bahan nyata. */
    private fun feedVisualizer() {
        val rate = 44_100
        val noise = java.util.Random(7)
        val pcm = ByteBuffer.allocateDirect(rate * 3 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until rate * 3) {
            val t = i / rate.toFloat()
            val beat = t % 0.5f
            val kick = sin(2 * PI.toFloat() * (55f + 60f * exp(-beat * 30f)) * beat) * exp(-beat * 9f)
            val chord = listOf(220f, 277f, 330f, 440f, 880f, 1_760f).sumOf { sin(2 * PI * it * t) }.toFloat() * 0.07f
            pcm.putFloat(0.6f * kick + chord + 0.10f * noise.nextGaussian().toFloat() * exp(-(t % 0.25f) * 14f))
        }
        pcm.flip()
        MusicAudio.tap.run { acquire(); onFormat(rate, 1, AudioTap.Pcm.FLOAT); onPcm(pcm, 0L); onAudible(2_040_000L) }
    }

    private val tracks = listOf(
        Track("dz:1", "Evaluasi", "Hindia", "dz:10", "Menari dengan Bayangan", "dz:100", "https://art/1", 213_000, "Pop", 2019, "https://x/1.mp3", AudioKind.PREVIEW, "Deezer", "https://d/1", 1),
        Track("dz:2", "Rumpang", "Nadin Amizah", "dz:11", "Kalah Bertaruh", "dz:101", "https://art/2", 245_000, "Indie", 2023, "https://x/2.mp3", AudioKind.PREVIEW, "Deezer", null, 2),
        Track("dz:3", "Tak Segampang Itu", "Anggi Marito", "dz:12", "Tak Segampang Itu", "dz:102", "https://art/3", 228_000, "Pop", 2022, "https://x/3.mp3", AudioKind.PREVIEW, "Deezer", null, 3),
        Track("it:4", "Komang", "Raim Laode", "it:13", "Komang", "it:103", "https://art/4", 203_000, "Pop", 2022, null, AudioKind.PREVIEW, "iTunes", null, 4),
        Track("local:5", "Rekaman Gitar", "Artis tidak diketahui", null, "", null, null, 180_000, null, null, "content://x", AudioKind.FULL, "HP")
    )
    private val playing = MusicUiState(
        connected = true, hasMedia = true, isPlaying = true, title = "Evaluasi", artist = "Hindia", artworkUri = Uri.parse("https://art/1"),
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

    private fun station(i: Int, name: String, city: String, genre: String) =
        Track("rb:$i", name, "$city, Indonesia", genre = genre, artworkUrl = "https://art/r$i".takeIf { i % 3 != 0 }, audioUrl = "https://x/$i", audioKind = AudioKind.RADIO, source = "Radio Browser", sourceUrl = "https://s/$i")

    private val stations = listOf(
        station(1, "Prambors FM", "Jakarta", "pop, hits"), station(2, "Radio Dangdut Indonesia", "Bandung", "dangdut, koplo"),
        station(3, "Gen FM 98.7", "Jakarta", "top 40"), station(4, "Radio Rodja 756 AM", "Bogor", "islam"), station(5, "Suara Surabaya", "Surabaya", "news, talk"),
        station(6, "Swaragama FM", "Yogyakarta", "pop"), station(7, "Delta FM", "Jakarta", "80s, 90s"), station(8, "Mustang 88 FM", "Jakarta", "hits")
    )
    private val free = listOf("Senja di Kota" to "Lintang Malam", "Night Drive" to "Kaito Blue", "Rindu Pulang" to "Arka", "Ocean Tape" to "Mellow Fox").mapIndexed { i, (t, a) ->
        Track("au:$i", t, a, "au:u$i", artworkUrl = "https://art/a$i", durationMs = 190_000L + i * 9_000, genre = "Lo-Fi", audioUrl = "https://x/a$i", audioKind = AudioKind.STREAM, source = "Audius", sourceUrl = "https://audius.co/$i", rank = i + 1)
    }
    private fun playingOf(list: List<Track>, i: Int) = MusicUiState(
        connected = true, hasMedia = true, isPlaying = true, title = list[i].title, artist = list[i].artist, currentMediaId = list[i].id,
        positionMs = 74_000, durationMs = list[i].durationMs, currentTrack = list[i], currentIndex = i,
        queue = list.mapIndexed { k, t -> QueueItem(k, t.id, t.title, t.artist, null, false, t.audioKind) }
    )
    private val extras = HomeExtras(radio = LoadState(data = stations, provider = "rb"), free = LoadState(data = free, provider = "au"))
    private val lyrics = Lyrics(
        synced = listOf("Lampu jalan mulai redup", "Kota ini masih menyimpan namamu", "Kususuri malam sendiri", "Bersama lagu yang dulu kau putar", "Pulanglah, meski sebentar", "Hujan pun sudah reda", "Dan aku masih di sini", "")
            .mapIndexed { i, t -> LyricLine(58_000L + i * 6_000L, t) },
        plain = listOf("Lampu jalan mulai redup", "Kota ini masih menyimpan namamu", "", "Kususuri malam sendiri"), instrumental = false
    )

    @Test fun musicHome() = shoot("music-home") {
        MusicHubScaffold(MusicTab.HOME, {}, playing, {}, null) { pad ->
            MusicHomePage(
                library, LoadState(data = tracks.take(4), provider = "dz"), LoadState(data = tracks.drop(1)), LoadState(data = genres),
                true, now, MusicActions.None, {}, {}, {}, {}, {}, {}, pad, hourOfDay = 20, extras = extras
            )
        }
    }

    @Test fun musicHomeScrolled() = shoot("music-home-2", act = { compose.onNodeWithTag("music_home").performTouchInput { swipeUp(durationMillis = 300) } }) {
        MusicHubScaffold(MusicTab.HOME, {}, playing, {}, null) { pad ->
            MusicHomePage(
                library, LoadState(data = tracks.take(4), provider = "dz"), LoadState(data = tracks.drop(1)), LoadState(data = genres),
                true, now, MusicActions.None, {}, {}, {}, {}, {}, {}, pad, hourOfDay = 20, extras = extras
            )
        }
    }

    @Test fun musicRadio() = shoot("music-radio") {
        MusicHubScaffold(MusicTab.RADIO, {}, playingOf(stations, 3), {}, null) { pad ->
            MusicRadioPage(RadioUi(stations = LoadState(data = stations)), NowInfo("rb:4", true), false, MusicActions.None, {}, {}, {}, pad)
        }
    }

    @Test fun musicRadioConnecting() = shoot("music-radio-connecting") {
        MusicHubScaffold(MusicTab.RADIO, {}, playingOf(stations, 1).copy(isBuffering = true), {}, null) { pad ->
            MusicRadioPage(RadioUi(group = RadioGroup.DANGDUT, stations = LoadState(data = stations.take(2))), NowInfo("rb:2", true), true, MusicActions.None, {}, {}, {}, pad)
        }
    }

    @Test fun musicRadioLoading() = shoot("music-radio-loading") {
        MusicHubScaffold(MusicTab.RADIO, {}, MusicUiState(), {}, null) { pad -> MusicRadioPage(RadioUi(), NowInfo(), false, MusicActions.None, {}, {}, {}, pad) }
    }

    @Test fun musicFree() = shoot("music-free") {
        MusicHubScaffold(MusicTab.HOME, {}, playingOf(free, 1), {}, null) { pad ->
            MusicFreePage(null, LoadState(data = free, provider = "au"), NowInfo("au:1", true, setOf("au:0")), MusicActions.None, {}, {}, {}, {}, pad)
        }
    }

    private fun calm(name: String, sound: SoundSettings) = shoot(name) {
        MusicHubScaffold(MusicTab.HOME, {}, MusicUiState(), {}, null) { pad -> MusicCalmPage(sound, true, {}, {}, pad) {} }
    }

    @Test fun calmRain() = calm("music-calm-hujan", SoundSettings())
    @Test fun calmBeach() = calm("music-calm-pantai", SoundSettings().withScene(AmbientScene.PANTAI))
    @Test fun calmCamp() = calm("music-calm-kemah", SoundSettings().withScene(AmbientScene.KEMAH))
    @Test fun calmField() = calm("music-calm-sawah", SoundSettings().withScene(AmbientScene.SAWAH))
    @Test fun calmSleep() = calm("music-calm-tidur", SoundSettings().withScene(AmbientScene.TIDUR))

    private fun nowPlaying(name: String, state: MusicUiState, panel: NowPanel? = null, height: Int = 860, sound: SoundSettings = SoundSettings(), found: LyricsResult = LyricsResult.Found(lyrics)) {
        MusicAudio.update { sound }
        shoot(name, height) { NowPlayingScreen(state, true, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}, loadLyrics = { found }, startPanel = panel) }
        MusicAudio.update { SoundSettings() }
    }

    @Test fun nowPlayingDisc() = nowPlaying("music-np-disc", playingOf(free, 0), sound = SoundSettings(disc = true, visual = 1))
    @Test fun nowPlayingWave() = nowPlaying("music-np-wave", playingOf(tracks, 1), sound = SoundSettings(visual = 2))
    @Test fun nowPlayingLed() = nowPlaying("music-np-led", playingOf(tracks, 2), sound = SoundSettings(visual = 3))
    @Test fun nowPlayingHeroes() = nowPlaying("music-np-heroes", playingOf(tracks, 3), sound = SoundSettings(visual = 4))
    @Test fun nowPlayingRadio() = nowPlaying("music-np-radio", playingOf(stations, 0))
    @Test fun nowPlayingCalm() = nowPlaying("music-np-calm", playingOf(listOf(Track("amb:x", "Suara tenang", "Suara alam dari HP kamu", audioUrl = "ambient://x", audioKind = AudioKind.AMBIENT)), 0))
    @Test @Config(sdk = [35], qualifiers = "w860dp-h400dp-land-xxhdpi")
    fun nowPlayingLandscape() = nowPlaying("music-np-landscape", playingOf(tracks, 0), height = 400)
    @Test @Config(sdk = [35], qualifiers = "w900dp-h1200dp-xhdpi")
    fun nowPlayingTablet() = nowPlaying("music-np-tablet", playingOf(free, 3), height = 1200, sound = SoundSettings(disc = true))
    @Test fun nowPlayingSmall() = nowPlaying("music-np-small", playingOf(tracks, 0), height = 600)
    @Test fun panelSound() = nowPlaying("music-panel-sound", playingOf(tracks, 0), NowPanel.SOUND, sound = SoundSettings(eqOn = true, gains = EqPreset.entries[2].gains, bass = 4f, speed = 1.25f))
    @Test fun panelTimer() = nowPlaying("music-panel-timer", playingOf(tracks, 0), NowPanel.TIMER)
    @Test fun panelLyrics() = nowPlaying("music-panel-lyrics", playingOf(free, 2), NowPanel.LYRICS)
    @Test fun panelLyricsPreview() = nowPlaying("music-panel-lyrics-preview", playingOf(tracks, 0), NowPanel.LYRICS)
    @Test fun panelLyricsMissing() = nowPlaying("music-panel-lyrics-missing", playingOf(tracks, 1), NowPanel.LYRICS, found = LyricsResult.NotFound)

    @Test fun musicSearchResults() = shoot("music-search") {
        MusicHubScaffold(MusicTab.SEARCH, {}, playing, {}, "Ditambahkan ke antrean") { pad ->
            MusicSearchPage(SearchState(query = "hindia", items = tracks, provider = "dz", nextOffset = null),
                listOf("Hindia"), now, MusicActions.None, {}, {}, {}, pad, onFull = {})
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

/** Sampul lukisan sendiri untuk `https://art/<benih>`: dua warna dan beberapa lingkaran, berbeda tiap benih. */
private object FakeArt : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data.toString()
        if (!url.startsWith("https://art/")) return ErrorResult(null, chain.request, IllegalStateException("tidak ada internet di tes"))
        val seed = java.util.Random(url.hashCode() * 31L)
        val n = 300
        val bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val hue = seed.nextFloat() * 360f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, n.toFloat(), n.toFloat(), hsv(hue, 0.75f, 0.95f), hsv(hue + 70f, 0.8f, 0.45f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, n.toFloat(), n.toFloat(), paint)
        paint.shader = null
        repeat(4) {
            paint.color = hsv(hue + 40f * it, 0.6f, 1f) and 0x66FFFFFF
            canvas.drawCircle(seed.nextInt(n).toFloat(), seed.nextInt(n).toFloat(), 40f + seed.nextInt(80), paint)
        }
        return SuccessResult(BitmapDrawable(chain.request.context.resources, bitmap), chain.request, DataSource.MEMORY)
    }

    private fun hsv(h: Float, s: Float, v: Float) = android.graphics.Color.HSVToColor(floatArrayOf((h % 360f + 360f) % 360f, s, v))
}
