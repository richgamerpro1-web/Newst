package id.newst.ui.components.desktop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Gambar satu sheet yang sudah dimuat, dengan letak potongan-potongannya. [film] = cuplikan di kartu-kartunya ([ActKind.MIND]). */
class ActSheet internal constructor(val image: ImageBitmap, val cells: ActCells, internal val film: MindFilm? = null)

/**
 * Menggambar potongan [cell] dengan titik pijak di ([footX], [footY]) px layar. Diperbesar dengan kelipatan bulat tanpa
 * penghalusan, sehingga pikselnya persis seperti file aslinya. [flip] = menghadap kiri.
 */
internal fun DrawScope.drawCel(sheet: ActSheet, cell: Int, footX: Int, footY: Int, scale: Int, flip: Boolean = false, alpha: Float = 1f) {
    val cells = sheet.cells
    val size = IntSize(cells.width(cell), cells.height(cell))
    withTransform({ if (flip) scale(-1f, 1f, Offset(footX.toFloat(), 0f)) }) {
        drawImage(
            image = sheet.image,
            srcOffset = IntOffset(cells.x(cell), cells.y(cell)),
            srcSize = size,
            dstOffset = IntOffset(footX + cells.left(cell) * scale, footY + cells.top(cell) * scale),
            dstSize = IntSize(size.width * scale, size.height * scale),
            alpha = alpha,
            filterQuality = FilterQuality.None,
        )
    }
}

/**
 * Gambar aksi dimuat saat dibutuhkan, dan yang paling lama tidak dipakai dilepas lagi. Semua sheet bersama-sama
 * terlalu besar untuk disimpan sekaligus, padahal yang besar jarang diputar bersamaan lebih dari tiga.
 *
 * Semua fungsinya dipanggil dari main thread; hanya [load] yang bekerja di latar.
 * [inUse] = sheet yang sedang (atau sebentar lagi) digambar, tidak boleh dilepas.
 */
internal class HeroActSheets(
    private val scope: CoroutineScope,
    private val budget: Int = BUDGET,
    private val inUse: () -> Set<String> = { emptySet() },
    private val load: suspend (HeroAct) -> ActSheet?,
) : ActLibrary {
    private val ready = LinkedHashMap<String, Loaded>(16, 0.75f, true)
    private val loading = HashSet<String>()
    private val missing = HashSet<String>()

    private class Loaded(val sheet: ActSheet, val bytes: Int)

    /** Memori semua sheet yang sedang disimpan. */
    val bytes: Int get() = ready.values.sumOf { it.bytes }

    override fun request(act: HeroAct): ActState {
        val key = act.sheet
        if (ready[key] != null) return ActState.READY
        if (key in missing) return ActState.MISSING
        if (loading.add(key)) {
            scope.launch {
                val sheet = load(act)
                // Scope pemanggil belum tentu melanjutkan di main thread, padahal daftar ini dibaca di sana setiap kali menggambar.
                withContext(Dispatchers.Main.immediate) {
                    loading -= key
                    if (sheet == null) missing += key else ready[key] = Loaded(sheet, act.bytes + (sheet.film?.bytes ?: 0))
                    trim(budget, keep = key)
                }
            }
        }
        return ActState.LOADING
    }

    operator fun get(act: HeroAct): ActSheet? = ready[act.sheet]?.sheet

    /** Melepas sheet terlama sampai muat di [limit]; yang sedang dipakai dan [keep] tetap disimpan. */
    fun trim(limit: Int, keep: String? = null) {
        var total = bytes
        if (total <= limit) return
        val busy = inUse()
        val oldest = ready.entries.iterator()
        while (total > limit && oldest.hasNext()) {
            val (key, loaded) = oldest.next()
            if (key == keep || key in busy) continue
            total -= loaded.bytes
            oldest.remove()
        }
    }

    companion object {
        /** Cukup untuk adegan terbesar (12 MB) bersama beberapa jurus. */
        const val BUDGET = 24 * 1024 * 1024

        /** Gambar di assets dengan piksel 1:1, tanpa diskalakan menurut kerapatan layar. */
        private fun decode(context: Context, path: String, config: Bitmap.Config = Bitmap.Config.ARGB_8888): Bitmap {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = config
            }
            return context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Gagal decode $path")
        }

        /** Cuplikan di kartu-kartu kenangan: satu lembar per babak, buatan hero-13/anim/gerak/kartu_batin.py. */
        private fun film(context: Context): MindFilm {
            val lines = context.assets.open("atlas/batin/film.txt").bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }
            return MindFilm(
                lines.mapIndexed { n, line ->
                    val word = line.split(' ', limit = 4)
                    val image = decode(context, "atlas/batin/${n + 1}.webp", Bitmap.Config.RGB_565).asImageBitmap()
                    image.prepareToDraw()
                    MindClip(image, word[0].toInt(), word[1].toInt(), word[2].toInt(), MoveScript.runs(word[3]))
                },
            ).also { check(it.clips.size == MindCards.COUNT) { "${it.clips.size} babak" } }
        }

        suspend fun load(context: Context, act: HeroAct): ActSheet? = withContext(Dispatchers.IO) {
            runCatching {
                val cells = ActCells(context.assets.open("atlas/${act.sheet}.txt").bufferedReader().use { it.readText() })
                val image = decode(context, "atlas/${act.sheet}.png").asImageBitmap()
                check(image.width == act.width && image.height == act.height) { "ukurannya ${image.width}x${image.height}" }
                check(cells.size == act.cells.max() + 1) { "${cells.size} potongan" }
                image.prepareToDraw()
                ActSheet(image, cells, if (act.kind == ActKind.MIND) film(context) else null)
            }.onFailure { Log.e("HeroActSheets", "Gambar aksi ${act.sheet} gagal dimuat", it) }.getOrNull()
        }
    }
}
