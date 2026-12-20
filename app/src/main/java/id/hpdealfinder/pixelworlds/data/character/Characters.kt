package id.hpdealfinder.pixelworlds.data.character

import id.hpdealfinder.pixelworlds.core.model.AnchorType
import id.hpdealfinder.pixelworlds.core.model.AnimationDefinition
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.AssetAvailability
import id.hpdealfinder.pixelworlds.core.model.BoundingBox
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.model.FrameEvent
import id.hpdealfinder.pixelworlds.core.model.IdentityStatus
import id.hpdealfinder.pixelworlds.core.model.Pivot
import id.hpdealfinder.pixelworlds.core.model.PlayMode

private data class CharacterSpec(
    val id: String,
    val atlasKey: String,
    val name: String,
    val palette: Int,
    val anchor: AnchorType,
    val origX: Int,
    val origY: Int,
    val origW: Int,
    val origH: Int,
    val attackVfx: String,
    val specialVfx: String,
    val ultimateVfx: String,
    val worldId: String,
    val missing: Set<AnimationState> = emptySet()
)

/**
 * 13 character manifests wired to the verified 12x5 80x80 atlases in assets/atlas/char_01..char_13.png.
 * Preserves original source coordinates from manifest.json and declares all 5 core categories + recovery.
 */
object Characters {
    private val specs = listOf(
        CharacterSpec(
            "character_01", "char_01", "War Machine", 0xC94B2A, AnchorType.FLYING,
            51, 162, 45, 37,
            "vfx_repulsor_light", "vfx_side_dash", "vfx_charged_repulsor", "world_01"
        ),
        CharacterSpec(
            "character_02", "char_02", "Falcon", 0xD8D8D8, AnchorType.FLYING,
            115, 146, 69, 58,
            "vfx_dive_attack", "vfx_air_turn", "vfx_air_assault", "world_02"
        ),
        CharacterSpec(
            "character_03", "char_03", "Doctor Strange", 0xB23030, AnchorType.FLYING,
            189, 159, 65, 56,
            "vfx_magic_projectile", "vfx_portal", "vfx_magic_burst", "world_03"
        ),
        CharacterSpec(
            "character_04", "char_04", "Spider-Man", 0xC41E3A, AnchorType.FLYING,
            257, 168, 41, 42,
            "vfx_web_shot", "vfx_web_swing", "vfx_acrobatic_combo", "world_04"
        ),
        CharacterSpec(
            "character_05", "char_05", "Vision", 0xD8BC42, AnchorType.FLYING,
            320, 153, 41, 47,
            "vfx_mind_beam", "vfx_phase_shift", "vfx_energy_burst", "world_05"
        ),
        CharacterSpec(
            "character_06", "char_06", "Hawkeye", 0x6B2EBF, AnchorType.GROUND,
            29, 242, 33, 43,
            "vfx_arrow_shot", "vfx_special_arrow", "vfx_energy_arrow", "world_06"
        ),
        CharacterSpec(
            "character_07", "char_07", "Scarlet Witch", 0xB22222, AnchorType.GROUND,
            73, 242, 47, 53,
            "vfx_chaos_projectile", "vfx_chaos_shield", "vfx_chaos_explosion", "world_07"
        ),
        CharacterSpec(
            "character_08", "char_08", "Captain America", 0x1E40AF, AnchorType.GROUND,
            120, 242, 33, 48,
            "vfx_shield_strike", "vfx_shield_throw", "vfx_combat_combo", "world_08"
        ),
        CharacterSpec(
            "character_09", "char_09", "Thor", 0xC9A227, AnchorType.GROUND,
            168, 242, 52, 51,
            "vfx_hammer_swing", "vfx_lightning_call", "vfx_thunder_slam", "world_09"
        ),
        CharacterSpec(
            "character_10", "char_10", "Hulk", 0x2E8B2E, AnchorType.GROUND,
            211, 243, 42, 59,
            "vfx_heavy_punch", "vfx_ground_smash", "vfx_jump_slam", "world_10"
        ),
        CharacterSpec(
            "character_11", "char_11", "Iron Man", 0xD4341B, AnchorType.GROUND,
            261, 242, 30, 35,
            "vfx_hand_repulsor", "vfx_thruster_dodge", "vfx_armor_blast", "world_11"
        ),
        CharacterSpec(
            "character_12", "char_12", "Black Widow", 0x6A2030, AnchorType.GROUND,
            295, 242, 31, 47,
            "vfx_dual_baton", "vfx_martial_combo", "vfx_widows_bite", "world_12"
        ),
        CharacterSpec(
            "character_13", "char_13", "Black Panther", 0x24202C, AnchorType.GROUND,
            331, 242, 29, 42,
            "vfx_vibranium_claw", "vfx_pounce", "vfx_kinetic_release", "world_13"
        )
    )

    val all: List<CharacterDefinition> = specs.map(::build)

    val requiredVfxIds: Set<String> = specs.flatMap {
        listOf(it.attackVfx, it.specialVfx, it.ultimateVfx)
    }.toSet()

    val ultimateVfxIds: Set<String> = specs.map { it.ultimateVfx }.toSet()

    fun byId(id: String): CharacterDefinition =
        all.firstOrNull { it.id == id } ?: all.first()

    private fun build(spec: CharacterSpec): CharacterDefinition {
        val cell = 80
        val cols = 12
        val rows = 5
        val sheetKey = "asset://atlas/${spec.atlasKey}.png"
        val pivot = when (spec.anchor) {
            AnchorType.GROUND -> Pivot(40, 72)
            AnchorType.FLYING, AnchorType.VIRTUAL_GROUND -> Pivot(40, 40)
        }

        fun availability(state: AnimationState) =
            if (state in spec.missing) AssetAvailability.UNAVAILABLE_ASSET
            else AssetAvailability.AVAILABLE

        val animations = mapOf(
            AnimationState.IDLE to AnimationDefinition(
                id = "${spec.id}.idle",
                state = AnimationState.IDLE,
                spriteSheetKey = sheetKey,
                frameCount = 4,
                columns = cols,
                rows = rows,
                rowOffset = 0,
                frameWidth = cell,
                frameHeight = cell,
                frameDurationsMs = intArrayOf(150, 150, 150, 150),
                nominalFps = 7,
                playMode = PlayMode.LOOP,
                pivot = pivot,
                anchor = spec.anchor,
                availability = availability(AnimationState.IDLE)
            ),
            AnimationState.MOVEMENT to AnimationDefinition(
                id = "${spec.id}.movement",
                state = AnimationState.MOVEMENT,
                spriteSheetKey = sheetKey,
                frameCount = 6,
                columns = cols,
                rows = rows,
                rowOffset = 1,
                frameWidth = cell,
                frameHeight = cell,
                frameDurationsMs = IntArray(6) { 90 },
                nominalFps = 11,
                playMode = PlayMode.LOOP,
                pivot = pivot,
                anchor = spec.anchor,
                events = listOf(FrameEvent(2, "STEP"), FrameEvent(5, "STEP")),
                availability = availability(AnimationState.MOVEMENT)
            ),
            AnimationState.ATTACK to action(
                spec, sheetKey, cols, rows, 2, AnimationState.ATTACK, 6,
                intArrayOf(70, 60, 55, 110, 70, 85),
                3, spec.attackVfx, pivot, availability(AnimationState.ATTACK)
            ),
            AnimationState.SPECIAL to action(
                spec, sheetKey, cols, rows, 3, AnimationState.SPECIAL, 8,
                intArrayOf(80, 75, 65, 65, 130, 80, 75, 95),
                4, spec.specialVfx, pivot, availability(AnimationState.SPECIAL)
            ),
            AnimationState.ULTIMATE to action(
                spec, sheetKey, cols, rows, 4, AnimationState.ULTIMATE, 12,
                intArrayOf(90, 90, 150, 90, 75, 70, 65, 140, 85, 85, 95, 110),
                7, spec.ultimateVfx, pivot, availability(AnimationState.ULTIMATE),
                environmentEvent = "${spec.worldId}_ultimate"
            ),
            AnimationState.RECOVERY to AnimationDefinition(
                id = "${spec.id}.recovery",
                state = AnimationState.RECOVERY,
                spriteSheetKey = sheetKey,
                frameCount = 3,
                columns = cols,
                rows = rows,
                rowOffset = 0,
                frameWidth = cell,
                frameHeight = cell,
                frameDurationsMs = intArrayOf(110, 110, 110),
                nominalFps = 9,
                playMode = PlayMode.ONCE,
                pivot = pivot,
                anchor = spec.anchor,
                fallbackState = AnimationState.IDLE,
                availability = availability(AnimationState.IDLE)
            )
        )

        return CharacterDefinition(
            id = spec.id,
            provisionalName = spec.name,
            identityStatus = IdentityStatus.CONFIRMED,
            sourceFile = "assets/atlas/${spec.atlasKey}.png",
            sourceBoundingBox = BoundingBox(spec.origX - spec.origW / 2, spec.origY - spec.origH / 2, spec.origW, spec.origH),
            originalPosition = spec.origX to spec.origY,
            frameWidth = cell,
            frameHeight = cell,
            anchorType = spec.anchor,
            paletteHash = spec.palette,
            outlineIntegrityStatus = "VERIFIED_ATLAS_960x400_PIXEL_CRISP",
            animations = animations,
            missingFrames = spec.missing.toList()
        )
    }

    private fun action(
        spec: CharacterSpec,
        sheetKey: String,
        cols: Int,
        rows: Int,
        rowOffset: Int,
        state: AnimationState,
        frameCount: Int,
        durations: IntArray,
        hitFrame: Int,
        vfxId: String,
        pivot: Pivot,
        availability: AssetAvailability,
        environmentEvent: String? = null
    ) = AnimationDefinition(
        id = "${spec.id}.${state.name.lowercase()}",
        state = state,
        spriteSheetKey = sheetKey,
        frameCount = frameCount,
        columns = cols,
        rows = rows,
        rowOffset = rowOffset,
        frameWidth = 80,
        frameHeight = 80,
        frameDurationsMs = durations,
        nominalFps = 12,
        playMode = PlayMode.ONCE,
        pivot = pivot,
        anchor = spec.anchor,
        hitFrames = intArrayOf(hitFrame),
        events = buildList {
            add(FrameEvent(1.coerceAtMost(frameCount - 1), "CHARGE"))
            add(FrameEvent(hitFrame, "HIT", mapOf("vfx" to vfxId)))
            if (state == AnimationState.ULTIMATE) {
                add(FrameEvent((hitFrame + 1).coerceAtMost(frameCount - 1), "AFTERMATH"))
            }
        },
        vfxId = vfxId,
        environmentEventId = environmentEvent,
        recoveryState = AnimationState.RECOVERY,
        fallbackState = AnimationState.IDLE,
        availability = availability
    )
}
