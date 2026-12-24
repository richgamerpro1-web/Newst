package id.hpdealfinder.ui.components.desktop

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference

/**
 * Sheet gerak hero, dipakai bersama oleh panggung, Mode Swipe, pemutar musik, dan Pixel Worlds. Selama masih ada yang
 * memakainya, gambar yang sama tidak dimuat dua kali; setelah itu memorinya bebas dilepas sistem.
 */
object HeroMoveSheets {
    private val sheets = HashMap<Int, WeakReference<ActSheet>>()
    private val lock = Mutex()

    suspend fun load(context: Context, heroId: Int): ActSheet = lock.withLock {
        sheets[heroId]?.get() ?: withContext(Dispatchers.IO) {
            ActSheet(ImageBitmap.imageResource(context.resources, DesktopHeroLooks.of(heroId).sheet), ActCells.grid(HeroMoveData.of(heroId)))
        }.also { sheets[heroId] = WeakReference(it) }
    }
}

/** Sheet gerak hero [ids], dimuat di latar selama [wanted] dan dilepas sesudahnya. Yang belum siap tidak ada di dalamnya. */
@Composable
internal fun rememberMoveSheets(ids: List<Int>, wanted: Boolean = true): Map<Int, ActSheet> {
    val context = LocalContext.current.applicationContext
    val sheets = remember(ids) { mutableStateMapOf<Int, ActSheet>() }
    LaunchedEffect(sheets, wanted) {
        if (!wanted) return@LaunchedEffect sheets.clear()
        for (id in ids) if (id !in sheets) {
            runCatching { HeroMoveSheets.load(context, id) }
                .onSuccess { sheets[id] = it }
                .onFailure { if (it is CancellationException) throw it else Log.e("HeroMoveSheets", "Sheet gerak hero $id gagal dimuat", it) }
        }
    }
    return sheets
}
