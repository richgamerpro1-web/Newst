package id.hpdealfinder.pixelworlds.core.renderer

import android.content.Context
import android.util.Log
import androidx.collection.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.model.SpriteSource
import id.hpdealfinder.ui.components.desktop.ActSheet
import id.hpdealfinder.ui.components.desktop.HeroActSheets
import id.hpdealfinder.ui.components.desktop.HeroMoveSheets

/** One shared LRU sprite-sheet loader across feeds and scenes. */
val LocalSpriteLoader = compositionLocalOf<SpriteSheetLoader?> { null }

/** Sheet hero untuk semua layar Pixel Worlds: gerak dan aksinya sama dengan yang dipakai hero di layar utama. */
class SpriteSheetLoader(
    private val context: Context,
    cacheSizeBytes: Int = 32 * 1024 * 1024
) {
    private val cache = object : LruCache<SpriteSource, ActSheet>(cacheSizeBytes) {
        override fun sizeOf(key: SpriteSource, value: ActSheet): Int = value.image.width * value.image.height * 4
    }

    /** null = gambarnya tidak bisa dibuka. */
    suspend fun load(source: SpriteSource): ActSheet? {
        cache.get(source)?.let { return it }
        val act = source.act
        val sheet = if (act != null) {
            HeroActSheets.load(context, act)
        } else {
            runCatching { HeroMoveSheets.load(context, source.moves.heroId) }
                .onFailure { Log.e("SpriteSheetLoader", "Sheet gerak hero ${source.moves.heroId} gagal dimuat", it) }
                .getOrNull()
        }
        if (sheet != null) cache.put(source, sheet)
        return sheet
    }
}

/** Sheet hero ini, dimuat di latar; yang belum siap tidak ada di dalamnya. [all] = false: cukup pose diamnya. */
@Composable
fun rememberHeroSheets(character: CharacterDefinition, all: Boolean = true): Map<SpriteSource, ActSheet> {
    val context = LocalContext.current
    val loader = LocalSpriteLoader.current ?: remember(context) { SpriteSheetLoader(context.applicationContext) }
    val sheets = remember(character, loader) { mutableStateMapOf<SpriteSource, ActSheet>() }
    LaunchedEffect(sheets, all) {
        val wanted = if (all) character.sheets else setOf(character.poster.sheet)
        (sheets.keys - wanted).forEach { sheets.remove(it) }
        for (source in wanted) if (source !in sheets) loader.load(source)?.let { sheets[source] = it }
    }
    return sheets
}
