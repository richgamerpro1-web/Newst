package id.hpdealfinder.pixelengine.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import kotlin.math.roundToInt

/*
 * Data-driven sheet layer untuk aset Avengers (di atas pixelengine yang sudah ada).
 *
 * Aset (MIT, hasil ekspor pixelfx / PixelForge — lihat THIRD_PARTY_NOTICES.md):
 *   assets/avengers/hero/testhero_sheet.{png,json}   — PixelForge "simple" format
 *   assets/avengers/fx/<efek>.{png,json}             — pixelfx, format JSON Aseprite
 *
 * Format manifest karakter (AVENGERS_RESEARCH.md §4.2):
 * {
 *   "cell": {"w":64,"h":64},
 *   "pivot": {"x":32,"y":60},
 *   "footBaseline": 60,
 *   "actions": { "idle": {"row":0,"frames":8,"fps":8,"loop":true}, ... }
 * }
 */

/** Delapan aksi standar dari checklist P0 riset Avengers. */
enum class AvengersAction {
    IDLE, WALK, RUN, JUMP, ATTACK, CAST, HURT, DIE;

    companion object {
        fun from(raw: String): AvengersAction? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

/**
 * Pemetaan jujur aksi 8-nama ke AnimType atlas char_01..char_13 (5 baris asli).
 * HURT dan DIE tidak punya baris di atlas asli -> null (jangan diklaim sebagai animasi).
 */
fun AvengersAction.toEngineAnimType(): id.hpdealfinder.pixelengine.engine.AnimType? =
    when (this) {
        AvengersAction.IDLE -> id.hpdealfinder.pixelengine.engine.AnimType.IDLE
        AvengersAction.WALK,
        AvengersAction.RUN,
        AvengersAction.JUMP -> id.hpdealfinder.pixelengine.engine.AnimType.MOVEMENT
        AvengersAction.ATTACK -> id.hpdealfinder.pixelengine.engine.AnimType.ATTACK
        AvengersAction.CAST -> id.hpdealfinder.pixelengine.engine.AnimType.SPECIAL
        AvengersAction.HURT,
        AvengersAction.DIE -> null
    }

data class SheetActionSpec(
    val action: AvengersAction,
    val row: Int,
    val frames: Int,
    val fps: Int,
    val loop: Boolean,
) {
    init {
        require(frames > 0) { "$action tanpa frame" }
        require(fps > 0) { "$action fps harus positif" }
    }
}

data class AvengersSheetManifest(
    val cellWidth: Int,
    val cellHeight: Int,
    val pivotX: Int,
    val pivotY: Int,
    val footBaseline: Int,
    val actions: Map<AvengersAction, SheetActionSpec>,
) {
    init {
        require(cellWidth > 0 && cellHeight > 0) { "cell tidak valid" }
        require(actions.containsKey(AvengersAction.IDLE)) { "manifest wajib punya idle" }
    }

    companion object {
        fun fromJson(text: String): AvengersSheetManifest {
            val root = JSONObject(text)
            val cell = root.optJSONObject("cell")
                ?: throw IOException("manifest tanpa cell")
            val pivot = root.optJSONObject("pivot") ?: JSONObject()
            val actionsJson = root.optJSONObject("actions")
                ?: throw IOException("manifest tanpa actions")
            val actions = LinkedHashMap<AvengersAction, SheetActionSpec>()
            for (key in actionsJson.keys()) {
                val action = AvengersAction.from(key) ?: continue
                val spec = actionsJson.getJSONObject(key)
                actions[action] = SheetActionSpec(
                    action = action,
                    row = spec.optInt("row", 0),
                    frames = spec.getInt("frames"),
                    fps = spec.optInt("fps", 12),
                    loop = spec.optBoolean("loop", true),
                )
            }
            return AvengersSheetManifest(
                cellWidth = cell.getInt("w"),
                cellHeight = cell.getInt("h"),
                pivotX = pivot.optInt("x", cell.getInt("w") / 2),
                pivotY = pivot.optInt("y", cell.getInt("h") - 4),
                footBaseline = root.optInt("footBaseline", pivot.optInt("y", cell.getInt("h") - 4)),
                actions = actions,
            )
        }
    }
}

/** Satu frame ter-resolve dalam koordinat sheet (piksel). */
data class SheetFrame(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val durationMs: Int,
)

/** Sheet karakter yang sudah dimuat + tervalidasi. */
data class AvengersCharacterSheet(
    val name: String,
    val image: ImageBitmap,
    val manifest: AvengersSheetManifest,
    val framesByAction: Map<AvengersAction, List<SheetFrame>>,
) {
    fun frames(action: AvengersAction): List<SheetFrame>? = framesByAction[action]
}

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
 * Loader tunggal untuk sheet karakter manifest-driven dan sheet FX Aseprite.
 * Pixel-perfect: inScaled=false, ARGB_8888; rendering memakai FilterQuality.None.
 */
object AvengersSheetLoader {

    private const val ASSET_ROOT = "avengers"

    suspend fun loadCharacter(context: Context, name: String): AvengersCharacterSheet? =
        withContext(Dispatchers.IO) {
            runCatching {
                val manifestText = context.assets.open("$ASSET_ROOT/$name/manifest.json")
                    .bufferedReader().use { it.readText() }
                val manifest = AvengersSheetManifest.fromJson(manifestText)
                val imageFile = JSONObject(manifestText).optString("image", "sheet.png")
                val bitmap = decode(context, "$ASSET_ROOT/$name/$imageFile")

                val columns = bitmap.width / manifest.cellWidth
                val rows = bitmap.height / manifest.cellHeight
                val framesByAction = LinkedHashMap<AvengersAction, List<SheetFrame>>()
                for ((action, spec) in manifest.actions) {
                    val frames = (0 until spec.frames).map { i ->
                        // PixelForge simple format: baris = grid 4 kolom, aksi saling ikuti
                        val baseRow = spec.row * columns
                        val col = i % columns
                        val row = baseRow + i / columns
                        SheetFrame(
                            x = col * manifest.cellWidth,
                            y = row * manifest.cellHeight,
                            width = manifest.cellWidth,
                            height = manifest.cellHeight,
                            durationMs = 1000 / spec.fps,
                        ).also {
                            require(spec.row < (bitmap.height / manifest.cellHeight)) {
                                "$action row ${spec.row} di luar sheet (${bitmap.height / manifest.cellHeight} baris)"
                            }
                            require((col + 1) * manifest.cellWidth <= bitmap.width &&
                                (row + 1) * manifest.cellHeight <= bitmap.height) {
                                "$action frame $i di luar atlas"
                            }
                        }
                    }
                    framesByAction[action] = frames
                }
                AvengersCharacterSheet(name, bitmap.asImageBitmap(), manifest, framesByAction)
            }.getOrNull()
        }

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

/**
 * Playback state satu sheet (karakter atau FX). Pola sama dengan CharacterAnimState:
 * pemanggil memanggil advance(dtMs) dari SceneClock/onTick — tidak punya coroutine sendiri.
 */
class AvengersSheetState(
    private val frames: List<SheetFrame>,
    private val loop: Boolean,
    private val onFinished: (() -> Unit)? = null,
) {
    var frameIndex: Int = 0
        private set
    var finished: Boolean = false
        private set
    private var accMs = 0f

    val currentFrame: SheetFrame
        get() = frames[frameIndex.coerceIn(0, frames.lastIndex)]

    fun advance(dtMs: Float) {
        if (finished || frames.isEmpty()) return
        accMs += dtMs
        var guard = 0
        while (accMs >= currentFrame.durationMs && guard++ < 240) {
            accMs -= currentFrame.durationMs
            if (frameIndex == frames.lastIndex) {
                if (loop) {
                    frameIndex = 0
                } else {
                    finished = true
                    onFinished?.invoke()
                    return
                }
            } else {
                frameIndex++
            }
        }
    }
}

/**
 * Menggambar satu frame sheet dengan pivot. [additive] untuk glow FX (blend plus).
 * Nearest-neighbor + skala integer menjaga pixel art tetap tajam.
 */
fun DrawScope.drawAvengersFrame(
    image: ImageBitmap,
    frame: SheetFrame,
    destX: Float,
    destY: Float,
    scale: Int,
    pivotX: Int,
    pivotY: Int,
    additive: Boolean = false,
) {
    val dstW = frame.width * scale
    val dstH = frame.height * scale
    val x = (destX - pivotX * scale).roundToInt()
    val y = (destY - pivotY * scale).roundToInt()
    withTransform({
        if (additive) {
            // blend additive diterapkan pada drawImage lewat blendMode di bawah
        }
    }) {
        drawImage(
            image = image,
            srcOffset = IntOffset(frame.x, frame.y),
            srcSize = IntSize(frame.width, frame.height),
            dstOffset = IntOffset(x, y),
            dstSize = IntSize(dstW, dstH),
            filterQuality = FilterQuality.None,
            blendMode = if (additive) BlendMode.Plus else BlendMode.SrcOver,
        )
    }
}
