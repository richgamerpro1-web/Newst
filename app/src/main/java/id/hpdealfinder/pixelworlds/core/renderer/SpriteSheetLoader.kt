package id.hpdealfinder.pixelworlds.core.renderer

import android.content.Context
import android.graphics.Bitmap
import androidx.collection.LruCache
import androidx.compose.runtime.compositionLocalOf
import id.hpdealfinder.pixelengine.engine.HeroAtlas
import java.io.IOException

/** One shared LRU sprite-sheet loader across feeds and scenes. */
val LocalSpriteLoader = compositionLocalOf<SpriteSheetLoader?> { null }

class SpriteSheetLoader(
    private val context: Context,
    cacheSizeBytes: Int = 32 * 1024 * 1024
) {
    private val cache = object : LruCache<String, Bitmap>(cacheSizeBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun loadOrPlaceholder(key: String, placeholderBuilder: () -> Bitmap): Bitmap {
        cache.get(key)?.let { return it }
        val bmp = try {
            if (!key.startsWith("asset://")) throw IOException("not an asset key: $key")
            HeroAtlas.decode(context, key.removePrefix("asset://"))
        } catch (_: IOException) {
            placeholderBuilder()
        }
        cache.put(key, bmp)
        return bmp
    }

    fun clear() = cache.evictAll()
}
