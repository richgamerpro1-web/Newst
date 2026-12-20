package id.hpdealfinder.pixelworlds.data.export

import id.hpdealfinder.pixelworlds.core.model.EffectDefinition
import id.hpdealfinder.pixelworlds.core.model.Pivot
import id.hpdealfinder.pixelworlds.core.model.VfxLayer
import org.json.JSONObject

/**
 * Reads the Aseprite "hash" JSON exported by Jeff FX forge, including
 * meta.jeff_fx { fps, loop, frameW, frameH, pivot }.
 */
object AsepriteSheet {
    data class Frame(
        val name: String,
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
        val durationMs: Int
    )

    data class Parsed(
        val frames: List<Frame>,
        val fps: Int,
        val loop: Boolean,
        val frameWidth: Int,
        val frameHeight: Int,
        val pivot: Pivot,
        val image: String?
    )

    fun parse(json: String): Parsed {
        val root = JSONObject(json)
        val framesObject = root.getJSONObject("frames")
        val names = framesObject.keys().asSequence().sorted().toList()
        val frames = names.map { name ->
            val value = framesObject.getJSONObject(name)
            val rect = value.getJSONObject("frame")
            Frame(
                name = name,
                x = rect.getInt("x"),
                y = rect.getInt("y"),
                width = rect.getInt("w"),
                height = rect.getInt("h"),
                durationMs = value.optInt("duration", 100)
            )
        }
        require(frames.isNotEmpty()) { "Jeff FX sheet contains no frames" }
        val meta = root.getJSONObject("meta")
        val jeff = meta.optJSONObject("jeff_fx")
        val frameWidth = jeff?.optInt("frameW", frames.first().width) ?: frames.first().width
        val frameHeight = jeff?.optInt("frameH", frames.first().height) ?: frames.first().height
        val pivotArray = jeff?.optJSONArray("pivot")
        val pivot = if (pivotArray != null && pivotArray.length() >= 2) {
            Pivot(pivotArray.getInt(0), pivotArray.getInt(1))
        } else {
            Pivot(frameWidth / 2, frameHeight / 2)
        }
        return Parsed(
            frames = frames,
            fps = jeff?.optInt("fps", 12) ?: 12,
            loop = jeff?.optBoolean("loop", false) ?: false,
            frameWidth = frameWidth,
            frameHeight = frameHeight,
            pivot = pivot,
            image = meta.optString("image").ifBlank { null }
        )
    }

    fun toEffectDefinition(
        parsed: Parsed,
        id: String,
        layers: List<VfxLayer>,
        palette: IntArray,
        seed: Long,
        densityBase: Int,
        impactFrame: Int,
        environmentEventId: String? = null
    ) = EffectDefinition(
        id = id,
        frameCount = parsed.frames.size,
        frameDurationsMs = IntArray(parsed.frames.size) { parsed.frames[it].durationMs },
        loop = parsed.loop,
        pivot = parsed.pivot,
        layers = layers,
        seed = seed,
        palette = palette,
        densityBase = densityBase,
        impactFrame = impactFrame.coerceIn(0, parsed.frames.lastIndex),
        environmentEventId = environmentEventId
    )
}
