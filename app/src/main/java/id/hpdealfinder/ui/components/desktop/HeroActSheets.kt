package id.hpdealfinder.ui.components.desktop

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import id.hpdealfinder.pixelengine.engine.HeroAtlas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gambar satu aksi yang sudah dimuat. */
internal class ActSheet(val image: ImageBitmap, val cells: ActCells)

/**
 * Gambar aksi dimuat saat dibutuhkan, dan yang paling lama tidak dipakai dilepas lagi. Ke-28 sheet bersama-sama
 * terlalu besar untuk disimpan sekaligus, padahal jarang lebih dari tiga yang diputar bersamaan.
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
                loading -= key
                if (sheet == null) missing += key else ready[key] = Loaded(sheet, act.bytes)
                trim(budget, keep = key)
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
        /** Cukup untuk adegan terbesar (8 MB) bersama beberapa jurus. */
        const val BUDGET = 24 * 1024 * 1024

        suspend fun load(context: Context, act: HeroAct): ActSheet? = withContext(Dispatchers.IO) {
            runCatching {
                val cells = ActCells(context.assets.open("atlas/${act.sheet}.txt").bufferedReader().use { it.readText() })
                val image = HeroAtlas.decode(context, "atlas/${act.sheet}.png").asImageBitmap()
                check(image.width == act.width && image.height == act.height) { "ukurannya ${image.width}x${image.height}" }
                check(cells.size == act.cells.max() + 1) { "${cells.size} potongan" }
                image.prepareToDraw()
                ActSheet(image, cells)
            }.onFailure { Log.e("HeroActSheets", "Gambar aksi ${act.sheet} gagal dimuat", it) }.getOrNull()
        }
    }
}
