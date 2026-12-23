package id.hpdealfinder

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asAndroidBitmap
import id.hpdealfinder.pixelengine.data.AtlasLayout
import id.hpdealfinder.pixelengine.engine.AtlasLoader
import id.hpdealfinder.pixelworlds.core.renderer.SpriteSheetLoader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.zip.CRC32

/** Frame serangan yang cacat tampil utuh di semua layar hero; frame lain dan file atlasnya tetap seperti aslinya. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class HeroAtlasTest {
    private val assets = RuntimeEnvironment.getApplication().assets
    private val keys = (1..13).map { "char_%02d".format(it) }

    /** "char_01" -> "char_01_<crc>.png" */
    private val whole = assets.list("atlas/utuh").orEmpty().associateBy { it.substringBeforeLast('_') }

    private fun file(path: String): ByteArray = assets.open(path).use { it.readBytes() }

    private fun raw(path: String): Bitmap {
        val bytes = file(path)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inScaled = false })
    }

    private fun Bitmap.cell(row: Int, col: Int): IntArray {
        val size = AtlasLayout.CELL
        return IntArray(size * size).also { getPixels(it, 0, size, col * size, row * size, size, size) }
    }

    private fun Bitmap.all(): IntArray = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private val stage by lazy {
        runBlocking { AtlasLoader.loadAll(RuntimeEnvironment.getApplication(), keys) }.atlases.mapValues { it.value.asAndroidBitmap() }
    }

    @Test
    fun onlyTheDamagedAttackFramesAreReplaced() {
        assertEquals(keys, stage.keys.toList())
        var replaced = 0
        for ((key, shown) in stage) {
            val original = raw("atlas/$key.png")
            val patch = whole[key]?.let { raw("atlas/utuh/$it") }
            for (row in 0 until original.height / AtlasLayout.CELL) {
                for (col in 0 until original.width / AtlasLayout.CELL) {
                    val fixed = patch?.cell(row, col)?.takeIf { cell -> cell.any { it ushr 24 != 0 } }
                    if (fixed != null) {
                        replaced++
                        assertTrue("$key baris $row", row == AtlasLayout.ROW_ATTACK || row == AtlasLayout.ROW_SPECIAL)
                        assertFalse("$key $row/$col memang berubah", fixed.contentEquals(original.cell(row, col)))
                    }
                    assertArrayEquals("$key baris $row kolom $col", fixed ?: original.cell(row, col), shown.cell(row, col))
                }
            }
            assertFalse("$key terkunci supaya murah digambar", shown.isMutable)
        }
        assertEquals(83, replaced)
    }

    @Test
    fun pixelWorldsShowsTheSameFramesAsTheStage() {
        val loader = SpriteSheetLoader(RuntimeEnvironment.getApplication())
        for ((key, shown) in stage) {
            val bitmap = loader.loadOrPlaceholder("asset://atlas/$key.png") { error("atlas $key gagal dimuat") }
            assertArrayEquals(key, shown.all(), bitmap.all())
        }
    }

    /** Atlas yang diganti gambar baru tidak ditimpa frame lama; tes ini mengingatkan supaya frame utuhnya dibuat ulang. */
    @Test
    fun everyWholeFrameFileBelongsToTheCurrentAtlas() {
        assertEquals(12, whole.size)
        for ((key, name) in whole) {
            val crc = "%08x".format(CRC32().apply { update(file("atlas/$key.png")) }.value)
            assertEquals("$key.png berubah: jalankan ulang avengers-13/anim/pulihkan_frame.py", "${key}_$crc.png", name)
        }
    }
}
