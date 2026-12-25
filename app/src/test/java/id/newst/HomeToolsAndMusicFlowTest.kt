package id.newst

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioTrack
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentDialog
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.media3.session.MediaSessionService
import id.newst.data.EffortLevel
import id.newst.data.KategoriPromo
import id.newst.data.StockStatus
import id.newst.data.local.AppDatabase
import id.newst.data.local.PromoItem
import id.newst.data.local.toEntity
import id.newst.music.AudioKind
import id.newst.music.MusicPlayer
import id.newst.music.PlaybackService
import id.newst.ui.AppTab
import id.newst.ui.RadarViewModel
import id.newst.ui.tools.WheelMenu
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAudioTrack
import org.robolectric.shadows.ShadowDialog
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit

/**
 * AudioTrack tiruan yang, seperti di HP, penuh lalu menahan: data baru diterima hanya secepat suara diputar.
 * Bawaan Robolectric menelan semuanya seketika, jadi aliran suara alam 24 jam tidak akan pernah selesai diisi.
 */
@Implements(AudioTrack::class)
class PacedAudioTrack : ShadowAudioTrack() {
    private var startedAt = -1L
    private var accepted = 0L

    @Implementation
    public override fun native_write_native_bytes(audioData: ByteBuffer, offset: Int, size: Int, format: Int, blocking: Boolean): Int {
        val now = SystemClock.uptimeMillis()
        if (startedAt < 0) startedAt = now
        val room = 96_000 + (now - startedAt) * 192 - accepted
        val n = size.toLong().coerceAtMost(room).toInt() / 4 * 4
        if (n <= 0) return 0
        return super.native_write_native_bytes(audioData, offset, n, format, blocking).also { if (it > 0) accepted += it }
    }
}

/**
 * Aplikasi asli dari beranda: tombol "Alat" dan "Musik" ditekan, dipakai, lalu ditutup dengan tombol kembali.
 * (Satu skenario saja, dan versi Android-nya beda dari DesktopHeroStageUiTest: database aplikasi adalah singleton per proses.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi", shadows = [PacedAudioTrack::class])
class HomeToolsAndMusicFlowTest {
    @get:Rule(order = 0)
    val offline = OfflineRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun promo(id: String, title: String) = PromoItem(
        id = id, namaEvent = title, freeItem = "Hadiah $id", ringkasan = "Isi promo $id", syaratKlaim = emptyList(),
        namaMall = "Grand Indonesia", kotaLokasi = "Jakarta", kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.GRATIS_MURNI,
        tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "", statusStok = StockStatus.TERSEDIA,
        sourceLinks = emptyList(), tags = emptyList(), likeCount = 5, dedupSignature = "s$id",
        eventTimestampMillis = System.currentTimeMillis(), isInFeed = true, isSaved = false,
        savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = System.currentTimeMillis()
    )

    private fun step(ms: Long) = repeat((ms / 50).toInt()) {
        compose.forward(50)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(tag: String, shown: Boolean = true) {
        repeat(200) {
            if (exists(tag) == shown) return
            step(50)
            Thread.sleep(10)
        }
        assertEquals("$tag tampil", shown, exists(tag))
    }

    /** Tap sungguhan di tengah elemen, lewat seluruh lapisan yang ada di atasnya. */
    private fun tap(tag: String) {
        val b = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        // Layar musik adalah jendela sendiri, jadi sentuhannya diarahkan ke jendela tempat elemen itu berada.
        compose.onNode(isRoot() and hasAnyDescendant(hasTestTag(tag)), useUnmergedTree = true).performTouchInput { click(b.center) }
        step(700)
    }

    /** Simulator tidak menyalakan layanan dari manifest, jadi layanan musik yang asli dibuat dan disambungkan di sini. */
    private fun startRealPlaybackService() {
        val app = compose.activity.application
        val component = ComponentName(app, PlaybackService::class.java)
        val bind = Intent(MediaSessionService.SERVICE_INTERFACE).setComponent(component)
        val service = Robolectric.buildService(PlaybackService::class.java).create().get()
        shadowOf(app).setComponentNameAndServiceForBindServiceForIntent(bind, component, service.onBind(bind))
    }

    /** Memajukan jam HP (bukan hanya jam animasi) sampai [done]; mesin suara bekerja di thread lain. */
    private fun play(what: String, done: () -> Boolean) {
        val giveUp = System.nanoTime() + 20_000_000_000L
        while (!done() && System.nanoTime() < giveUp) {
            compose.forward(20)
            shadowOf(Looper.getMainLooper()).idleFor(20, TimeUnit.MILLISECONDS)
            Thread.sleep(3)
        }
        assertTrue("$what: ${MusicPlayer.state.value}", done())
    }

    /** Tombol kembali HP: diterima jendela paling depan (layar musik adalah dialog), kalau tidak ada baru aktivitasnya. */
    private fun back() {
        compose.runOnUiThread {
            val front = (ShadowDialog.getLatestDialog() as? ComponentDialog)?.takeIf { it.isShowing }
            (front?.onBackPressedDispatcher ?: compose.activity.onBackPressedDispatcher).onBackPressed()
        }
        step(700)
    }

    @Before
    fun seedFeed() {
        compose.mainClock.autoAdvance = false
        WheelMenu.save(compose.activity, listOf("Soto", "Soto Betawi"))
        runBlocking {
            AppDatabase.getInstance(compose.activity).promoDao().upsertAll(listOf(promo("a", "Soto Betawi Rp15.000"), promo("b", "Diskon Sepatu 70%")).map { it.toEntity() })
        }
        waitFor("quick_tools")
        compose.onNodeWithTag("newst_intro").performTouchInput { click() }     // lewati intro pembuka
        step(2_500)
        startRealPlaybackService()
    }

    @Test
    fun toolsAndMusicOpenFromHomeAndCloseAgain() {
        val viewModel = ViewModelProvider(compose.activity)[RadarViewModel::class.java]
        tap("quick_tools")
        waitFor("tools_screen")
        tap("tool_tab_WHEEL")
        tap("wheel_spin")
        step(6_500)
        waitFor("wheel_winner")

        // Dua menu di roda sama-sama cocok dengan promo soto, jadi tombolnya membuka promo itu di atas layar Alat.
        repeat(100) { if (compose.onNodeWithTag("wheel_action", useUnmergedTree = true).fetchSemanticsNode().size.width == 0) step(50) }
        step(500); Thread.sleep(200); step(500)
        tap("wheel_action")
        waitFor("reader_card")
        assertEquals("a", viewModel.selectedPromo.value?.id)
        back()
        waitFor("article_reader", shown = false)
        assertTrue("kembali ke Alat, bukan ke beranda", exists("tools_screen"))

        back()
        waitFor("tools_screen", shown = false)
        assertEquals(AppTab.ALL, viewModel.screenState.value.activeTab)

        // Musik: dari beranda ke Suara tenang, tekan putar, dan suaranya benar-benar sampai ke pembaca visualizer.
        tap("quick_music")
        waitFor("music_home")
        tap("music_open_calm")
        waitFor("music_calm")
        tap("music_calm_toggle")
        play("suara tenang berbunyi") { MusicPlayer.state.value.isPlaying }
        assertEquals(AudioKind.AMBIENT, MusicPlayer.state.value.currentTrack?.audioKind)

        // Kembali dua kali: halaman musik, lalu beranda. Suaranya tetap jalan dan pemutar kecil muncul di beranda.
        back()
        waitFor("music_home")
        back()
        waitFor("music_hub", shown = false)
        assertFalse(exists("tools_screen"))
        assertTrue(exists("quick_tools"))
        waitFor("music_mini_player")
        assertTrue("tetap berbunyi di beranda", MusicPlayer.state.value.isPlaying)
        tap("music_mini_toggle")
        play("terjeda dari beranda") { !MusicPlayer.state.value.isPlaying }
        assertTrue(compose.activity.getSharedPreferences("tools", Context.MODE_PRIVATE).contains("wheel_menu"))
    }
}
