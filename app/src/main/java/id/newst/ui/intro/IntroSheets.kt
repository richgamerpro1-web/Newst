package id.newst.ui.intro

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Sheet intro dari assets/intro. Yang ada di memori hanya sheet yang sedang diputar dan satu sesudahnya
 * (±4 MB per sheet), dibuka di luar thread UI.
 */
class IntroSheets(private val context: Context) {
    private val sheets = mutableStateMapOf<Int, ImageBitmap>()
    var night by mutableStateOf<ImageBitmap?>(null)
        private set
    var dawn by mutableStateOf<ImageBitmap?>(null)
        private set

    suspend fun loadStage() {
        night = open("panggung_malam")
        dawn = open("panggung_fajar")
    }

    suspend fun load(index: Int) {
        if (index !in 0 until IntroMath.SHEETS || index in sheets) return
        sheets[index] = open("gerbang_$index")
    }

    /** Lepas sheet yang sudah lewat, asalkan penggantinya sudah siap. */
    fun dropBefore(index: Int) {
        if (index in sheets) sheets.keys.filter { it < index }.forEach { sheets.remove(it) }
    }

    /** Sheet dan gambar yang bisa digambar sekarang. Kalau sheet-nya belum siap, tahan gambar terakhir yang ada. */
    fun ready(frame: Int): Pair<ImageBitmap, Int>? {
        for (i in IntroMath.sheetOf(frame) downTo 0) {
            val sheet = sheets[i] ?: continue
            return sheet to minOf(frame, (i + 1) * IntroMath.FRAMES_PER_SHEET - 1)
        }
        return null
    }

    private suspend fun open(name: String): ImageBitmap = withContext(Dispatchers.IO) {
        val bitmap = context.assets.open("intro/$name.webp").use { BitmapFactory.decodeStream(it) }
            ?: throw IOException("Gagal membuka intro/$name.webp")
        bitmap.prepareToDraw()
        bitmap.asImageBitmap()
    }
}
