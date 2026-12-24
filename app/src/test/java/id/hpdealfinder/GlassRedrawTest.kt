package id.hpdealfinder

import android.graphics.RenderNode
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.glasmio.GlassAppearance
import id.hpdealfinder.ui.glasmio.GlassPanelContent
import id.hpdealfinder.ui.glasmio.GlasmioBackdropHost
import id.hpdealfinder.ui.glasmio.GlasmioBackdropState
import id.hpdealfinder.ui.glasmio.LocalGlasmioBackdrop
import id.hpdealfinder.ui.glasmio.glasmioGlassSurface
import id.hpdealfinder.ui.theme.MallHuntTheme
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.TimeUnit

/** Layar diam tidak boleh terus menggambar ulang feed dan blur kaca (penyebab lag & boros baterai). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlassRedrawTest {
    private lateinit var composeOwner: View
    private val frame = RenderNode("frame")
    private var feedDraws = 0
    private var glassDraws = 0
    private val feedVersion = mutableIntStateOf(0)
    private lateinit var screen: ActivityController<ComponentActivity>

    private fun openScreen(): ComponentActivity {
        screen = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        return screen.get()
    }

    /**
     * Semua kelas tes di CI berbagi satu proses. Layar yang ditinggal terbuka membuat Compose berhenti mengabarkan
     * perubahan state di tes berikutnya, sehingga waitForIdle() di sana tidak pernah selesai.
     */
    @After
    fun closeScreen() {
        screen.close()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun start(appearance: GlassAppearance = GlassAppearance()) {
        val activity = openScreen()
        activity.setContent {
            MallHuntTheme(glassAppearance = appearance) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = {
                        Box(Modifier.fillMaxSize().drawBehind { feedVersion.intValue; feedDraws++ })
                    },
                    overlayContent = {
                        Box(
                            Modifier
                                .size(120.dp)
                                .drawBehind { glassDraws++ }
                                .glasmioGlassSurface(shape = CircleShape)
                        )
                    }
                )
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        composeOwner = (content.getChildAt(0) as ViewGroup).getChildAt(0)
        composeOwner.invalidate()
        run(1_000)
    }

    private fun run(ms: Long) {
        // 16 ms per langkah = layar 60 Hz.
        repeat((ms / 16).toInt()) {
            Thread.sleep(16) // delay() coroutine memakai waktu nyata, frame memakai waktu Robolectric.
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS)
            // Robolectric tidak menggambar sendiri: gambar (lewat canvas perekam, seperti di HP) hanya bila diminta.
            if (composeOwner.isDirty) {
                val canvas = frame.beginRecording(composeOwner.width, composeOwner.height)
                composeOwner.draw(canvas)
                frame.endRecording()
            }
        }
    }

    @Test
    fun idleScreenStopsRedrawing() {
        start()
        assertTrue("layar harus sempat digambar", feedDraws > 0 && glassDraws > 0)
        feedDraws = 0
        glassDraws = 0
        run(2_000)
        println("REDRAW idle 2 dtk: feed=$feedDraws kaca=$glassDraws")
        assertTrue("feed digambar ulang $feedDraws kali saat diam", feedDraws <= 1)
        // Hanya penyegaran berkala (2x per detik), bukan 60x.
        assertTrue("kaca digambar ulang $glassDraws kali saat diam", glassDraws in 1..6)
    }

    @Test
    fun glassFollowsFeedChange() {
        start()
        glassDraws = 0
        feedVersion.intValue++
        run(64)
        println("REDRAW setelah feed berubah: kaca=$glassDraws")
        assertTrue("kaca tidak menyusul perubahan feed", glassDraws >= 1)
    }

    /** Tombol di dalam header kaca tidak boleh merender & memburamkan feed untuk kedua kalinya. */
    @Test
    fun controlsInsideGlassPanelDoNotResampleFeed() {
        var inPanel: GlasmioBackdropState? = null
        var outside: GlasmioBackdropState? = null
        val activity = openScreen()
        activity.setContent {
            MallHuntTheme {
                GlasmioBackdropHost(
                    sampledContent = {},
                    overlayContent = {
                        outside = LocalGlasmioBackdrop.current
                        GlassPanelContent { inPanel = LocalGlasmioBackdrop.current }
                    }
                )
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertNotNull("panel utama harus tetap memburamkan feed", outside)
        assertNull("kontrol di dalam panel masih mengambil ulang feed", inPanel)
    }

    /** Mode ringan: feed tetap tampil dan kaca tidak disegarkan berkala sama sekali. */
    @Test
    fun liteModeStopsGlassRefresh() {
        start(GlassAppearance(liteMode = true))
        assertTrue("feed harus tetap digambar", feedDraws > 0)
        glassDraws = 0
        run(1_500)
        assertTrue("kaca masih digambar ulang $glassDraws kali", glassDraws == 0)
    }
}
