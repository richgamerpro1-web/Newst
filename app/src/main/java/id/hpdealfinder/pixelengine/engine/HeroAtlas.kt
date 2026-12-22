package id.hpdealfinder.pixelengine.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import id.hpdealfinder.pixelengine.data.AtlasLayout
import java.io.IOException
import java.util.Locale
import java.util.zip.CRC32

/**
 * Membaca atlas hero dari assets dengan piksel 1:1.
 *
 * Di file atlas, 83 frame serangan dan spesial badannya terpotong atau melar. Versi utuhnya, disusun dari sprite asli
 * hero yang sama oleh avengers-13/anim/pulihkan_frame.py, ada di atlas/utuh/ dan menggantikan sel itu di memori saja:
 * file atlas tidak diubah. Nama file di atlas/utuh/ memuat CRC atlasnya, jadi begitu sebuah atlas diganti gambar baru,
 * frame utuh yang lama tidak lagi dipakai.
 */
object HeroAtlas {
    private const val WHOLE_DIR = "utuh"

    /** [path] = letak file di assets, mis. "atlas/char_01.png". */
    @Throws(IOException::class)
    fun decode(context: Context, path: String): Bitmap {
        val file = context.assets.open(path).use { it.readBytes() }
        val whole = wholeFrames(context, path, file)
        val atlas = bitmap(file, mutable = whole != null) ?: throw IOException("Gagal decode $path")
        if (whole == null) return atlas
        if (whole.width == atlas.width && whole.height == atlas.height) replaceCells(atlas, whole)
        whole.recycle()
        // Dikunci lagi: bitmap yang masih bisa diubah harus diperiksa ulang oleh GPU setiap kali layar digambar.
        return atlas.copy(Bitmap.Config.ARGB_8888, false).also { atlas.recycle() }
    }

    private fun wholeFrames(context: Context, path: String, atlas: ByteArray): Bitmap? {
        val crc = CRC32().apply { update(atlas) }.value
        val name = path.substringAfterLast('/').removeSuffix(".png")
        val file = String.format(Locale.ROOT, "%s/%s/%s_%08x.png", path.substringBeforeLast('/'), WHOLE_DIR, name, crc)
        return try {
            bitmap(context.assets.open(file).use { it.readBytes() }, mutable = false)
        } catch (_: IOException) {
            null
        }
    }

    /** Sel yang berisi di [whole] menggantikan sel yang sama di [atlas]; sel kosong dibiarkan. */
    private fun replaceCells(atlas: Bitmap, whole: Bitmap) {
        val size = AtlasLayout.CELL
        val cell = IntArray(size * size)
        for (top in 0..atlas.height - size step size) {
            for (left in 0..atlas.width - size step size) {
                whole.getPixels(cell, 0, size, left, top, size, size)
                if (cell.any { it ushr 24 != 0 }) atlas.setPixels(cell, 0, size, left, top, size, size)
            }
        }
    }

    private fun bitmap(file: ByteArray, mutable: Boolean): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = mutable
        }
        return BitmapFactory.decodeByteArray(file, 0, file.size, options)
    }
}
