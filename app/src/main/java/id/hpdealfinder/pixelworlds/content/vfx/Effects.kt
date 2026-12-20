package id.hpdealfinder.pixelworlds.content.vfx

import id.hpdealfinder.pixelworlds.content.worlds.Worlds
import id.hpdealfinder.pixelworlds.core.model.EffectDefinition
import id.hpdealfinder.pixelworlds.core.model.EffectKnobs
import id.hpdealfinder.pixelworlds.core.model.Pivot
import id.hpdealfinder.pixelworlds.core.model.TimingBeats
import id.hpdealfinder.pixelworlds.core.model.VfxLayer
import id.hpdealfinder.pixelworlds.core.vfx.kit.VfxKit
import id.hpdealfinder.pixelworlds.data.character.Characters

object Effects {
    private val ultimateIds =
        Characters.ultimateVfxIds + Worlds.all.map { it.ultimateAftermathVfxId }

    private val allIds = Characters.requiredVfxIds + Worlds.requiredVfxIds

    val all: List<EffectDefinition> = allIds.sorted().map(::definitionFor)
    private val byId = all.associateBy { it.id }

    fun byId(id: String): EffectDefinition? = byId[id]

    private fun definitionFor(id: String): EffectDefinition {
        val isUltimate = id in ultimateIds || id.endsWith("_ultimate")
        val isAmbient = id.endsWith("_ambient") || id.endsWith("_foreground")
        val frameCount = when {
            isUltimate -> 14
            isAmbient -> 12
            else -> 8
        }
        val palette = paletteFor(id)
        val layers = layersFor(id, isUltimate, isAmbient)
        return EffectDefinition(
            id = id,
            frameCount = frameCount,
            frameDurationsMs = when {
                isUltimate -> intArrayOf(120, 100, 80, 70, 55, 55, 55, 60, 80, 100, 120, 150, 180, 220)
                isAmbient -> IntArray(frameCount) { 100 }
                else -> IntArray(frameCount) { index -> if (index == frameCount / 2) 45 else 70 }
            },
            loop = isAmbient,
            pivot = Pivot(8, 8),
            layers = layers,
            seed = stableSeed(id),
            palette = palette,
            densityBase = when {
                isUltimate -> 80
                isAmbient -> 14
                else -> 28
            },
            beats = if (isUltimate) {
                TimingBeats(
                    poseMs = 120,
                    chargeMs = 180,
                    shapeMs = 120,
                    motionMs = 100,
                    impactMs = 60,
                    aftermathMs = 300,
                    recoveryMs = 220
                )
            } else null,
            impactFrame = if (isUltimate) 7 else frameCount / 2,
            environmentEventId = if (id.startsWith("vfx_world_")) {
                id.removePrefix("vfx_").removeSuffix("_ultimate") + "_ultimate"
            } else null,
            params = mapOf(
                "drag" to 0.98f,
                "gravity" to if (layers.contains(VfxLayer.DEBRIS)) 0.12f else 0f,
                "breakup" to if (layers.contains(VfxLayer.TRAIL)) 0.35f else 0f
            ),
            knobs = EffectKnobs(
                brightness = if (isUltimate) 1.25f else 1f,
                particleDensity = 1f,
                hitStop = if (isUltimate) 1f else 0.3f,
                screenShake = if (isUltimate) 1f else 0.5f,
                flash = if (isUltimate) 1f else 0.4f,
                pacingContrast = if (isUltimate) 1f else 0.5f,
                dither = !id.contains("web"),
                outline = true
            )
        )
    }

    private fun layersFor(
        id: String,
        ultimate: Boolean,
        ambient: Boolean
    ): List<VfxLayer> {
        if (ultimate) {
            return VfxKit.flattenedLayers(VfxKit.standardRecipe(id))
        }
        if (ambient) {
            return if (id.endsWith("_foreground")) {
                listOf(VfxLayer.DUST, VfxLayer.TRAIL)
            } else {
                listOf(VfxLayer.GLOW, VfxLayer.DUST)
            }
        }
        return when {
            id.contains("portal") -> listOf(VfxLayer.PORTAL, VfxLayer.GLOW, VfxLayer.SPARK)
            id.contains("shield") -> listOf(VfxLayer.SHIELD, VfxLayer.GLOW, VfxLayer.SPARK)
            id.contains("lightning") || id.contains("widows") ->
                listOf(VfxLayer.CHARGE, VfxLayer.LIGHTNING, VfxLayer.IMPACT)
            id.contains("arrow") || id.contains("web") || id.contains("repulsor") ||
                id.contains("projectile") || id.contains("beam") ->
                listOf(VfxLayer.CHARGE, VfxLayer.PROJECTILE, VfxLayer.TRAIL, VfxLayer.IMPACT)
            id.contains("smash") || id.contains("slam") || id.contains("impact") ->
                listOf(VfxLayer.IMPACT, VfxLayer.SHOCKWAVE, VfxLayer.DEBRIS, VfxLayer.DUST)
            id.contains("dash") || id.contains("pounce") || id.contains("swing") ->
                listOf(VfxLayer.TRAIL, VfxLayer.DUST)
            else -> listOf(VfxLayer.CORE, VfxLayer.GLOW, VfxLayer.SPARK)
        }
    }

    private fun paletteFor(id: String): IntArray {
        val hash = id.hashCode()
        val r = 64 + (hash and 0x7F)
        val g = 64 + ((hash ushr 8) and 0x7F)
        val b = 64 + ((hash ushr 16) and 0x7F)
        val main = 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
        val bright = 0xFFFFFFFF.toInt()
        val middle = 0xFF000000.toInt() or
            ((r + 255) / 2 shl 16) or
            ((g + 255) / 2 shl 8) or
            ((b + 255) / 2)
        val dark = 0xFF000000.toInt() or
            (r / 2 shl 16) or
            (g / 2 shl 8) or
            (b / 2)
        return intArrayOf(bright, middle, main, dark)
    }

    private fun stableSeed(id: String): Long {
        var hash = -3750763034362895579L
        id.forEach { char ->
            hash = hash xor char.code.toLong()
            hash *= 1099511628211L
        }
        return hash
    }
}
