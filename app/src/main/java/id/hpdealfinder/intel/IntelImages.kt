package id.hpdealfinder.intel

import android.content.Context
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Pemuat gambar khusus Radar Global dengan batas cache yang bisa diatur, terpisah dari cache
 * gambar fitur promo. Gambar hanya diunduh saat ditampilkan (lazy) dan dikompresi oleh Coil.
 */
object IntelImages {
    @Volatile private var loader: ImageLoader? = null
    @Volatile private var loaderBytes: Long = 0L

    fun loader(context: Context, settings: IntelSettings): ImageLoader {
        val bytes = settings.imageCacheBytes
        loader?.let { if (loaderBytes == bytes) return it }
        synchronized(this) {
            loader?.let { if (loaderBytes == bytes) return it }
            val created = ImageLoader.Builder(context.applicationContext)
                .memoryCache { MemoryCache.Builder(context.applicationContext).maxSizePercent(0.04).build() }
                .diskCache {
                    DiskCache.Builder()
                        .directory(context.applicationContext.cacheDir.resolve("intel_images"))
                        .maxSizeBytes(bytes)
                        .build()
                }
                .crossfade(true)
                .build()
            loader?.shutdown()
            loader = created
            loaderBytes = bytes
            return created
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clear(context: Context) {
        val current = loader
        if (current != null) {
            current.memoryCache?.clear()
            current.diskCache?.clear()
        } else {
            context.applicationContext.cacheDir.resolve("intel_images").deleteRecursively()
        }
    }
}
