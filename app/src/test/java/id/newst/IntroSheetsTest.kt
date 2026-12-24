package id.newst

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import id.newst.ui.intro.IntroMath
import id.newst.ui.intro.IntroSheets
import id.newst.ui.intro.NewstIntro
import id.newst.ui.theme.MallHuntTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sheet intro 14 hero di assets/intro dan pemutarnya. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
class IntroSheetsTest {
    @get:Rule
    val compose = createComposeRule()

    private val assets = RuntimeEnvironment.getApplication().assets
    private fun open(name: String): Bitmap = assets.open("intro/$name.webp").use { BitmapFactory.decodeStream(it)!! }

    @Test
    fun sheetsMatchTheNumbersInCode() {
        assertEquals(IntroMath.SHEETS, assets.list("intro")!!.count { it.startsWith("gerbang_") })
        repeat(IntroMath.SHEETS) {
            val sheet = open("gerbang_$it")
            assertEquals(IntroMath.CELL_W * IntroMath.SHEET_COLUMNS, sheet.width)
            assertEquals(IntroMath.CELL_H * IntroMath.FRAMES_PER_SHEET / IntroMath.SHEET_COLUMNS, sheet.height)
        }
        for (name in listOf("panggung_malam", "panggung_fajar")) {
            val stage = open(name)
            assertEquals(IntroMath.STAGE_W, stage.width)
            assertEquals(IntroMath.STAGE_H, stage.height)
        }
        // Gambar pertama kosong, pose akhir penuh hero.
        fun filled(frame: Int): Int {
            val pixels = IntArray(IntroMath.CELL_W * IntroMath.CELL_H)
            open("gerbang_${IntroMath.sheetOf(frame)}")
                .getPixels(pixels, 0, IntroMath.CELL_W, IntroMath.cellX(frame), IntroMath.cellY(frame), IntroMath.CELL_W, IntroMath.CELL_H)
            return pixels.count { it ushr 24 > 0 }
        }
        assertEquals(0, filled(0))
        assertTrue("pose akhir terisi 14 hero", filled(IntroMath.FRAMES - 1) > 14 * 1_000)
    }

    @Test
    fun lateSheetHoldsTheLastPictureInsteadOfBlanking() = runBlocking {
        val sheets = IntroSheets(RuntimeEnvironment.getApplication())
        assertNull(sheets.ready(0))
        sheets.load(0)
        assertEquals(4, sheets.ready(4)!!.second)
        assertEquals("sheet 1 belum siap", 9, sheets.ready(13)!!.second)
        sheets.dropBefore(1)
        assertEquals("sheet lama belum boleh dibuang", 9, sheets.ready(13)!!.second)
        sheets.load(1)
        sheets.dropBefore(1)
        assertEquals(13, sheets.ready(13)!!.second)
        assertNull("sheet yang sudah lewat dilepas", sheets.ready(9))
        sheets.load(IntroMath.SHEETS) // di luar jangkauan: diabaikan
    }

    @Test
    fun introPlaysToTheEndOnItsOwn() {
        var done by mutableStateOf(false)
        compose.setContent { MallHuntTheme { Box(Modifier.fillMaxSize()) { if (!done) NewstIntro(onFinished = { done = true }) } } }
        compose.waitUntil(30_000) { done }
        compose.onNodeWithTag("newst_intro").assertDoesNotExist()
    }

    @Test
    fun tapSkipsTheIntro() {
        compose.mainClock.autoAdvance = false
        var done by mutableStateOf(false)
        compose.setContent { MallHuntTheme { NewstIntro(onFinished = { done = true }) } }
        compose.mainClock.advanceTimeBy(300)
        assertFalse(done)
        compose.onNodeWithTag("newst_intro").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(100)
        assertTrue(done)
    }
}
