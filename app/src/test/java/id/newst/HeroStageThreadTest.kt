package id.newst

import android.os.Looper
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createComposeRule
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.desktop.DesktopHeroStage
import id.newst.ui.components.desktop.HeroMoveSheets
import id.newst.ui.components.desktop.HeroStageEngine
import id.newst.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.ConcurrentHashMap

/** Gambar dan pengaturan dimuat di latar, tetapi keadaan layar hanya diubah dari main thread; kalau tidak, panggungnya kadang tidak pernah muncul. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
class HeroStageThreadTest {
    @get:Rule
    val compose = createComposeRule()

    /** Gambar gerak yang masih tersimpan dilupakan, supaya benar-benar dimuat lagi. */
    private fun forgetSheets() {
        val field = HeroMoveSheets::class.java.getDeclaredField("sheets").apply { isAccessible = true }
        (field.get(null) as MutableMap<*, *>).clear()
    }

    @Test
    fun theStageAlwaysAppearsAndIsOnlyChangedFromTheMainThread() {
        compose.mainClock.autoAdvance = false
        val controllers = List(ROUNDS) { HeroStageController() }
        var round by mutableIntStateOf(0)
        val elsewhere = ConcurrentHashMap.newKeySet<String>()
        val main = Looper.getMainLooper().thread
        val writes = Snapshot.registerGlobalWriteObserver {
            if (Thread.currentThread() !== main) elsewhere += Throwable().stackTrace.filter { f -> f.className.startsWith("id.newst.") && "ThreadTest" !in f.className }.joinToString(" < ") { f -> "${f.fileName}:${f.lineNumber}" }
        }
        val missing = mutableListOf<Int>()
        try {
            forgetSheets()
            compose.setContent {
                MallHuntTheme { key(round) { DesktopHeroStage(controllers[round], hasBottomBar = false, dockPadding = PaddingValues(), onOpenPixelWorlds = {}) } }
            }
            for (n in 0 until ROUNDS) {
                if (n > 0) { forgetSheets(); round = n }
                var ready = false
                for (k in 0 until 400) {
                    ready = (controllers[n].touch as? HeroStageEngine)?.world?.let { it.placed && it.roster.isNotEmpty() } == true
                    if (ready) break
                    compose.mainClock.advanceTimeBy(25)
                    shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(5)
                }
                if (!ready) missing += n
            }
        } finally {
            writes.dispose()
        }
        assertTrue("panggung tidak muncul pada putaran $missing; ditulis dari $elsewhere", missing.isEmpty())
        assertEquals("ditulis dari thread lain", emptySet<String>(), elsewhere)
    }

    private companion object {
        const val ROUNDS = 12
    }
}
