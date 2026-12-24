package id.hpdealfinder.pixelengine.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

/** Satu frame ter-resolve dalam koordinat sheet (piksel). */
data class SheetFrame(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val durationMs: Int,
)

/** Sheet efek pixelfx (JSON Aseprite) yang sudah dimuat. */
data class AvengersFxSheet(
    val id: String,
    val image: ImageBitmap,
    val frames: List<SheetFrame>,
    val fps: Int,
    val loop: Boolean,
    val pivotX: Int,
    val pivotY: Int,
)

/**
 * Loader sheet efek pixelfx (MIT, lihat THIRD_PARTY_NOTICES.md): assets/avengers/fx/<efek>.{png,json}, format JSON Aseprite.
 * Pixel-perfect: inScaled=false, ARGB_8888; rendering memakai FilterQuality.None.
 */
object AvengersSheetLoader {

    private const val ASSET_ROOT = "avengers"

    /** Memuat FX pixelfx: assets/avengers/fx/<id>.png + <id>.json (format Aseprite). */
    suspend fun loadFx(context: Context, id: String): AvengersFxSheet? =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = JSONObject(
                    context.assets.open("$ASSET_ROOT/fx/$id.json").bufferedReader().use { it.readText() }
                )
                val framesJson = json.getJSONArray("frames")
                val frames = (0 until framesJson.length()).map { i ->
                    val f = framesJson.getJSONObject(i).getJSONObject("frame")
                    val duration = framesJson.getJSONObject(i).optInt("duration", 33)
                    SheetFrame(f.getInt("x"), f.getInt("y"), f.getInt("w"), f.getInt("h"), duration)
                }
                require(frames.isNotEmpty()) { "$id tanpa frame" }
                val meta = json.getJSONObject("meta")
                val bitmap = decode(context, "$ASSET_ROOT/fx/${meta.optString("image", "$id.png")}")
                for (f in frames) {
                    require(f.x + f.width <= bitmap.width && f.y + f.height <= bitmap.height) {
                        "$id frame keluar batas sheet"
                    }
                }
                val pixelfx = meta.optJSONObject("pixelfx")
                val pivot = pixelfx?.optJSONArray("pivot")
                val frameTags = meta.optJSONArray("frameTags")
                val loop = pixelfx?.optBoolean("loop", true)
                    ?: (frameTags?.getJSONObject(0)?.optString("direction", "forward") != "once")
                AvengersFxSheet(
                    id = id,
                    image = bitmap.asImageBitmap(),
                    frames = frames,
                    fps = pixelfx?.optInt("fps", 30) ?: 30,
                    loop = loop,
                    pivotX = pivot?.optInt(0, frames[0].width / 2) ?: frames[0].width / 2,
                    pivotY = pivot?.optInt(1, frames[0].height - 10) ?: frames[0].height - 10,
                )
            }.getOrNull()
        }

    @Throws(IOException::class)
    private fun decode(context: Context, path: String): Bitmap {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inDither = false
            inMutable = false
        }
        context.assets.open(path).use { stream ->
            return BitmapFactory.decodeStream(stream, null, options)
                ?: throw IOException("Gagal decode $path")
        }
    }
}
