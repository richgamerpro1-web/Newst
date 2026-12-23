package id.hpdealfinder

import android.util.Base64
import android.webkit.WebView
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import id.hpdealfinder.ui.theme.AppThemeMode
import id.hpdealfinder.ui.theme.MallHuntTheme
import id.hpdealfinder.ui.tools.PixelDraftStore
import id.hpdealfinder.ui.tools.ToolTab
import id.hpdealfinder.ui.tools.ToolsScreen
import id.hpdealfinder.ui.tools.decodePng
import id.hpdealfinder.ui.tools.pixelFileName
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class PixelEditorTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)

    private fun findWeb(view: View): WebView? = when (view) {
        is WebView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findWeb(view.getChildAt(it)) }
        else -> null
    }

    @Test
    fun `hanya PNG asli yang diterima dari halaman`() {
        assertArrayEquals(png, decodePng(Base64.encodeToString(png, Base64.NO_WRAP)))
        assertNull(decodePng(Base64.encodeToString("bukan gambar sama sekali".toByteArray(), Base64.NO_WRAP)))
        assertNull(decodePng("@@@"))
        assertNull(decodePng(""))
    }

    @Test
    fun `draf bisa disimpan ditimpa dan dihapus`() {
        val root = File(ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir, "draf-tes")
        val store = PixelDraftStore(root)
        val file = File(store.dir, "draft.png")
        assertTrue(store.save(png))
        assertTrue(store.save(png + 9))
        assertArrayEquals(png + 9, file.readBytes())
        store.clear()
        assertFalse(file.exists())
    }

    @Test
    fun `nama berkas aman untuk galeri`() {
        assertTrue(pixelFileName(1_766_000_000_000).matches(Regex("""pixel-\d{8}-\d{6}\.png""")))
    }

    @Test
    fun `berkas editor ikut masuk aplikasi`() {
        val assets = ApplicationProvider.getApplicationContext<android.content.Context>().assets
        val files = assets.list("pixcil").orEmpty().toSet()
        assertTrue(files.containsAll(listOf("index.html", "pixcil.js", "pixcil.wasm", "LICENSE-MIT", "LICENSE-APACHE")))
    }

    @Test
    fun `tab Pixel membuka editor dan kanvas baru minta konfirmasi`() {
        rule.setContent {
            MallHuntTheme(themeMode = AppThemeMode.LIGHT) {
                ToolsScreen(promos = emptyList(), onClose = {}, onOpenPromo = { _, _ -> }, onFindFood = {})
            }
        }
        rule.onNodeWithTag("tool_tab_${ToolTab.PIXEL.name}").performClick()
        rule.waitForIdle()
        val web = findWeb(rule.activity.window.decorView)
        assertNotNull(web)
        assertEquals("https://appassets.androidplatform.net/assets/pixcil/index.html", shadowOf(web).lastLoadedUrl)
        rule.onNodeWithTag("btn_pixel_new").performClick()
        rule.onNodeWithText("Mulai kanvas baru?").assertExists()
        rule.onNodeWithTag("btn_pixel_new_ok").performClick()
        rule.waitForIdle()
        assertEquals("newDrawing()", shadowOf(web).lastEvaluatedJavascript)
    }
}
