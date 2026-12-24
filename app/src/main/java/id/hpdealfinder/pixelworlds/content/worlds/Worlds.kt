package id.hpdealfinder.pixelworlds.content.worlds

import id.hpdealfinder.pixelworlds.core.model.EnvironmentReaction
import id.hpdealfinder.pixelworlds.core.model.InteractionKind
import id.hpdealfinder.pixelworlds.core.model.InteractiveObject
import id.hpdealfinder.pixelworlds.core.model.ParallaxLayer
import id.hpdealfinder.pixelworlds.core.model.WorldDefinition

private data class WorldSpec(
    val id: String,
    val characterId: String,
    val name: String,
    val primary: Int,
    val secondary: Int,
    val accent: Int,
    val objectA: String,
    val objectB: String,
    val attackable: String,
    val hidden: String,
    val challengeId: String
)

object Worlds {
    private val specs = listOf(
        WorldSpec("world_01", "character_01", "Armor Hangar", 0x202838, 0x3A4A66, 0xE8C86A, "panel", "drone", "crate", "service_log", "repulsor_panels"),
        WorldSpec("world_02", "character_02", "City Sky", 0x4A6A98, 0x88AACC, 0xFFEEDD, "cloud", "air_lane", "balloon", "bird", "wind_gates"),
        WorldSpec("world_03", "character_03", "Mystic Courtyard", 0x1C1428, 0x4B2E66, 0xE0B04A, "candle", "rune", "gargoyle", "sigil", "portal_alignment"),
        WorldSpec("world_04", "character_04", "Rooftop", 0x101828, 0x2A3A5A, 0xFF5566, "antenna", "web_anchor", "ac_unit", "cat", "web_anchors"),
        WorldSpec("world_05", "character_05", "Synthetic Core", 0x101818, 0x30603A, 0xFFEE88, "panel", "console", "coil", "chip", "energy_routing"),
        WorldSpec("world_06", "character_06", "Archery Range", 0x203828, 0x486A42, 0xC9A227, "near_target", "far_target", "barrel", "quiver", "moving_targets"),
        WorldSpec("world_07", "character_07", "Ruins", 0x2A1818, 0x663030, 0xEE5533, "stone_a", "stone_b", "pillar", "amulet", "telekinesis_stack"),
        WorldSpec("world_08", "character_08", "Training Yard", 0x1C2838, 0x3A5A7A, 0xD8D8D8, "dummy", "ricochet_wall", "crate", "badge", "shield_ricochet"),
        WorldSpec("world_09", "character_09", "Storm Cliff", 0x1A1A2A, 0x383860, 0xFFF0B0, "storm_cloud", "lightning_anchor", "tree", "rune_stone", "lightning_timing"),
        WorldSpec("world_10", "character_10", "Rubble Arena", 0x2A2418, 0x5C4A2A, 0x80D040, "boulder_a", "boulder_b", "girder", "crack", "object_smash"),
        WorldSpec("world_11", "character_11", "Launch Deck", 0x181C28, 0x3A4458, 0xFF8822, "bay_door", "warning_lamp", "fuel_drum", "service_tag", "thruster_course"),
        WorldSpec("world_12", "character_12", "Spy Facility", 0x14181C, 0x2E3A44, 0xFF3344, "laser_grid", "terminal", "camera", "vent", "laser_disable"),
        WorldSpec("world_13", "character_13", "Vibranium Grove", 0x14201A, 0x2C4A32, 0x9A6AE8, "ore_node", "vine", "rock_face", "glyph", "kinetic_storage"),
        WorldSpec("world_14", "character_14", "Dragon Gate", 0x24121A, 0x5E2A24, 0xFFB040, "lantern", "gong", "training_post", "scroll", "ring_return")
    )

    val all: List<WorldDefinition> = specs.map(::build)

    val requiredVfxIds: Set<String> = specs.flatMap {
        listOf(
            "vfx_${it.id}_touch",
            "vfx_${it.id}_impact",
            "vfx_${it.id}_secret",
            "vfx_${it.id}_ambient",
            "vfx_${it.id}_foreground",
            "vfx_${it.id}_ultimate"
        )
    }.toSet()

    fun forCharacter(characterId: String): WorldDefinition =
        all.firstOrNull { it.characterId == characterId } ?: all.first()

    fun byId(id: String): WorldDefinition =
        all.firstOrNull { it.id == id } ?: all.first()

    private fun build(spec: WorldSpec): WorldDefinition {
        val reactionA = "${spec.id}_touch_a"
        val reactionB = "${spec.id}_touch_b"
        val reactionImpact = "${spec.id}_impact"
        val reactionSecret = "${spec.id}_secret"
        val reactionUltimate = "${spec.id}_ultimate"
        return WorldDefinition(
            id = spec.id,
            characterId = spec.characterId,
            displayName = spec.name,
            palettePrimary = spec.primary,
            paletteSecondary = spec.secondary,
            paletteAccent = spec.accent,
            parallaxLayers = listOf(
                ParallaxLayer("far", 0.1f, spec.primary, 1, spec.id.hashCode()),
                ParallaxLayer("middle", 0.4f, spec.secondary, 2, spec.id.hashCode() + 1),
                ParallaxLayer("near", 0.85f, spec.accent, 1, spec.id.hashCode() + 2)
            ),
            interactiveObjects = listOf(
                InteractiveObject(spec.objectA, spec.objectA.replace('_', ' '), 34, 82, 32, 28, InteractionKind.TAP, reactionA),
                InteractiveObject(spec.objectB, spec.objectB.replace('_', ' '), 238, 60, 34, 34, InteractionKind.TAP, reactionB),
                InteractiveObject(
                    spec.attackable,
                    spec.attackable.replace('_', ' '),
                    196,
                    124,
                    32,
                    26,
                    InteractionKind.ATTACKABLE,
                    reactionImpact,
                    attackable = true
                ),
                InteractiveObject(
                    spec.hidden,
                    spec.hidden.replace('_', ' '),
                    292,
                    148,
                    14,
                    14,
                    InteractionKind.HIDDEN,
                    reactionSecret,
                    hidden = true
                )
            ),
            environmentReactions = mapOf(
                reactionA to EnvironmentReaction(reactionA, "vfx_${spec.id}_touch", flashIntensity = 0.12f),
                reactionB to EnvironmentReaction(reactionB, "vfx_${spec.id}_touch", cameraShakePx = 1),
                reactionImpact to EnvironmentReaction(
                    reactionImpact,
                    "vfx_${spec.id}_impact",
                    cameraShakePx = 2,
                    flashIntensity = 0.22f,
                    resetAfterMs = 2_200
                ),
                reactionSecret to EnvironmentReaction(reactionSecret, "vfx_${spec.id}_secret", resetAfterMs = 4_000),
                reactionUltimate to EnvironmentReaction(
                    reactionUltimate,
                    "vfx_${spec.id}_ultimate",
                    cameraShakePx = 3,
                    flashIntensity = 0.45f,
                    resetAfterMs = 3_200
                )
            ),
            foregroundVfxId = "vfx_${spec.id}_foreground",
            ambientVfxId = "vfx_${spec.id}_ambient",
            ultimateAftermathVfxId = "vfx_${spec.id}_ultimate",
            resetSequenceId = "${spec.id}_reset",
            challengeId = spec.challengeId
        )
    }
}
