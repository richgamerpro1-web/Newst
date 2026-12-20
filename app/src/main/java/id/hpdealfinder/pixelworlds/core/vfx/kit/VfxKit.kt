package id.hpdealfinder.pixelworlds.core.vfx.kit

import id.hpdealfinder.pixelworlds.core.model.VfxLayer
import id.hpdealfinder.pixelworlds.core.vfx.timing.Beat
import id.hpdealfinder.pixelworlds.core.vfx.timing.BeatKind

/**
 * Ported from Pixel VFX Codex engine/kit.js (MIT): an ultimate is composed
 * from shared modules across six stages. RECOVERY is this project's seventh
 * stage so the world returns to a stable state.
 */
enum class UltimateStage { POSE, CHARGE, SHAPE, MOTION, IMPACT, AFTERMATH, RECOVERY }

enum class KitModule {
    CASTER_POSE, ENERGY_CORE, CRESCENT, SWARM, CREATURE, GROWTH,
    SHOCKWAVE, AURA, DOMAIN, DEBRIS, IMPACT_FRAME, AFTERMATH_MARK
}

data class UltimateRecipe(
    val id: String,
    val stages: Map<UltimateStage, List<KitModule>>,
    val beats: List<Beat>
) {
    init {
        require(stages.keys.containsAll(UltimateStage.entries.toSet())) { "$id misses a stage" }
    }
}

object VfxKit {
    private val STAGE_FRAME = mapOf(
        UltimateStage.POSE to 0,
        UltimateStage.CHARGE to 1,
        UltimateStage.SHAPE to 2,
        UltimateStage.MOTION to 3,
        UltimateStage.IMPACT to 4,
        UltimateStage.AFTERMATH to 5,
        UltimateStage.RECOVERY to 7
    )

    fun stageOfFrame(frame: Int): UltimateStage = when {
        frame <= 0 -> UltimateStage.POSE
        frame == 1 -> UltimateStage.CHARGE
        frame == 2 -> UltimateStage.SHAPE
        frame == 3 -> UltimateStage.MOTION
        frame == 4 -> UltimateStage.IMPACT
        frame in 5..6 -> UltimateStage.AFTERMATH
        else -> UltimateStage.RECOVERY
    }

    fun frameOf(stage: UltimateStage): Int = STAGE_FRAME.getValue(stage)

    fun layersOf(module: KitModule): List<VfxLayer> = when (module) {
        KitModule.CASTER_POSE -> listOf(VfxLayer.GLOW)
        KitModule.ENERGY_CORE -> listOf(VfxLayer.CHARGE, VfxLayer.CORE, VfxLayer.GLOW)
        KitModule.CRESCENT -> listOf(VfxLayer.TRAIL, VfxLayer.IMPACT)
        KitModule.SWARM -> listOf(VfxLayer.PROJECTILE, VfxLayer.TRAIL)
        KitModule.CREATURE -> listOf(VfxLayer.CORE, VfxLayer.GLOW, VfxLayer.TRAIL)
        KitModule.GROWTH -> listOf(VfxLayer.CHARGE, VfxLayer.CORE)
        KitModule.SHOCKWAVE -> listOf(VfxLayer.IMPACT, VfxLayer.SHOCKWAVE)
        KitModule.AURA -> listOf(VfxLayer.CHARGE, VfxLayer.GLOW, VfxLayer.SPARK)
        KitModule.DOMAIN -> listOf(VfxLayer.GLOW, VfxLayer.GROUND_DECAL)
        KitModule.DEBRIS -> listOf(VfxLayer.DEBRIS, VfxLayer.DUST)
        KitModule.IMPACT_FRAME -> listOf(VfxLayer.IMPACT, VfxLayer.SPARK)
        KitModule.AFTERMATH_MARK -> listOf(VfxLayer.AFTERMATH, VfxLayer.GROUND_DECAL)
    }

    fun standardRecipe(id: String): UltimateRecipe = UltimateRecipe(
        id = id,
        stages = mapOf(
            UltimateStage.POSE to listOf(KitModule.CASTER_POSE),
            UltimateStage.CHARGE to listOf(KitModule.AURA, KitModule.ENERGY_CORE),
            UltimateStage.SHAPE to listOf(KitModule.GROWTH),
            UltimateStage.MOTION to listOf(KitModule.CRESCENT, KitModule.SWARM),
            UltimateStage.IMPACT to listOf(KitModule.IMPACT_FRAME, KitModule.SHOCKWAVE),
            UltimateStage.AFTERMATH to listOf(KitModule.DEBRIS, KitModule.AFTERMATH_MARK),
            UltimateStage.RECOVERY to listOf(KitModule.CASTER_POSE)
        ),
        beats = listOf(
            Beat(0.48f, BeatKind.CAST, 0.7f),
            Beat(0.78f, BeatKind.HIT, 1.25f),
            Beat(0.96f, BeatKind.BURST, 0.8f)
        )
    )

    fun flattenedLayers(recipe: UltimateRecipe): List<VfxLayer> =
        UltimateStage.entries
            .flatMap { stage -> recipe.stages.getValue(stage).flatMap(::layersOf) }
            .distinct()
}
