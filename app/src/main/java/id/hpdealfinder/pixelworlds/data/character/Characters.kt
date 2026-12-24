package id.hpdealfinder.pixelworlds.data.character

import id.hpdealfinder.pixelworlds.core.model.AnchorType
import id.hpdealfinder.pixelworlds.core.model.AnimationDefinition
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.model.FrameEvent
import id.hpdealfinder.pixelworlds.core.model.IdentityStatus
import id.hpdealfinder.pixelworlds.core.model.PlayMode
import id.hpdealfinder.pixelworlds.core.model.SpriteFrame
import id.hpdealfinder.pixelworlds.core.model.SpriteSource
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.ActKind
import id.hpdealfinder.ui.components.desktop.DesktopHeroLooks
import id.hpdealfinder.ui.components.desktop.DesktopHeroWorld
import id.hpdealfinder.ui.components.desktop.HeroAct
import id.hpdealfinder.ui.components.desktop.HeroActData
import id.hpdealfinder.ui.components.desktop.HeroMoveData
import id.hpdealfinder.ui.components.desktop.HeroMoves
import id.hpdealfinder.ui.components.desktop.Move
import kotlin.math.roundToInt

private class CharacterSpec(
    val heroId: Int,
    val palette: Int,
    val attackVfx: String,
    val specialVfx: String,
    val ultimateVfx: String
)

/** Semua hero, dengan gambar gerak dan aksi yang sama dengan yang dipakai di layar utama ([HeroMoveData], [HeroActData]). */
object Characters {
    private val specs = listOf(
        CharacterSpec(HeroStageMath.ID_WAR_MACHINE, 0xC94B2A, "vfx_repulsor_light", "vfx_side_dash", "vfx_charged_repulsor"),
        CharacterSpec(HeroStageMath.ID_FALCON, 0xD8D8D8, "vfx_dive_attack", "vfx_air_turn", "vfx_air_assault"),
        CharacterSpec(HeroStageMath.ID_DOCTOR_STRANGE, 0xB23030, "vfx_magic_projectile", "vfx_portal", "vfx_magic_burst"),
        CharacterSpec(HeroStageMath.ID_SPIDER_MAN, 0xC41E3A, "vfx_web_shot", "vfx_web_swing", "vfx_acrobatic_combo"),
        CharacterSpec(HeroStageMath.ID_VISION, 0xD8BC42, "vfx_mind_beam", "vfx_phase_shift", "vfx_energy_burst"),
        CharacterSpec(HeroStageMath.ID_HAWKEYE, 0x6B2EBF, "vfx_arrow_shot", "vfx_special_arrow", "vfx_energy_arrow"),
        CharacterSpec(HeroStageMath.ID_SCARLET_WITCH, 0xB22222, "vfx_chaos_projectile", "vfx_chaos_shield", "vfx_chaos_explosion"),
        CharacterSpec(HeroStageMath.ID_CAPTAIN_AMERICA, 0x1E40AF, "vfx_shield_strike", "vfx_shield_throw", "vfx_combat_combo"),
        CharacterSpec(HeroStageMath.ID_THOR, 0xC9A227, "vfx_hammer_swing", "vfx_lightning_call", "vfx_thunder_slam"),
        CharacterSpec(HeroStageMath.ID_HULK, 0x2E8B2E, "vfx_heavy_punch", "vfx_ground_smash", "vfx_jump_slam"),
        CharacterSpec(HeroStageMath.ID_IRON_MAN, 0xD4341B, "vfx_hand_repulsor", "vfx_thruster_dodge", "vfx_armor_blast"),
        CharacterSpec(HeroStageMath.ID_BLACK_WIDOW, 0x6A2030, "vfx_dual_baton", "vfx_martial_combo", "vfx_widows_bite"),
        CharacterSpec(HeroStageMath.ID_BLACK_PANTHER, 0x24202C, "vfx_vibranium_claw", "vfx_pounce", "vfx_kinetic_release"),
        CharacterSpec(HeroStageMath.ID_SHANG_CHI, 0xCF2138, "vfx_ring_projectile", "vfx_ring_beam", "vfx_fire_wheel_slam")
    )

    val all: List<CharacterDefinition> = specs.map(::build)

    val requiredVfxIds: Set<String> = specs.flatMap {
        listOf(it.attackVfx, it.specialVfx, it.ultimateVfx)
    }.toSet()

    val ultimateVfxIds: Set<String> = specs.map { it.ultimateVfx }.toSet()

    fun byId(id: String): CharacterDefinition =
        all.firstOrNull { it.id == id } ?: all.first()

    private fun build(spec: CharacterSpec): CharacterDefinition {
        val number = "%02d".format(spec.heroId)
        val id = "character_$number"
        val moves = HeroMoveData.of(spec.heroId)
        val acts = HeroActData.of(spec.heroId)
        val flies = Move.HOVER in moves
        val skill = acts[ActKind.SKILL] ?: acts.getValue(ActKind.ARMS)
        val quick = acts[ActKind.AIR] ?: acts.getValue(ActKind.QUICK)

        fun loop(state: AnimationState, move: Move) = Timeline(moves).add(move).toAnimation(id, state, loops = true)
        val idle = loop(AnimationState.IDLE, if (flies) Move.HOVER else Move.STAND)
        val animations = buildMap {
            put(AnimationState.IDLE, idle)
            if (flies) {
                put(AnimationState.MOVEMENT, AnimationDefinition("$id.movement", AnimationState.MOVEMENT, idle.frames, idle.frameDurationsMs, PlayMode.LOOP))
            } else {
                put(AnimationState.MOVEMENT, loop(AnimationState.MOVEMENT, Move.WALK))
                put(AnimationState.START, Timeline(moves).add(Move.START).toAnimation(id, AnimationState.START, next = AnimationState.MOVEMENT))
                put(AnimationState.STOP, Timeline(moves).add(Move.STOP).toAnimation(id, AnimationState.STOP))
                put(AnimationState.STOP_FAR, Timeline(moves).add(Move.STOP_FAR).toAnimation(id, AnimationState.STOP_FAR))
            }
            put(AnimationState.ATTACK, Timeline(moves).add(quick).toAnimation(id, AnimationState.ATTACK, spec.attackVfx))
            put(AnimationState.SPECIAL, Timeline(moves).onFloor { add(skill) }.toAnimation(id, AnimationState.SPECIAL, spec.specialVfx))
            // Adegan atau pamungkas dari lembar geraknya sendiri; yang tidak punya merangkai serangan cepat dan jurusnya.
            val finale = acts[ActKind.SCENE] ?: acts[ActKind.FINALE]
            val ultimate = if (finale != null) Timeline(moves).add(finale) else Timeline(moves).add(quick).onFloor { add(skill) }
            put(AnimationState.ULTIMATE, ultimate.toAnimation(id, AnimationState.ULTIMATE, spec.ultimateVfx, world = "world_$number"))
        }
        return CharacterDefinition(
            id = id,
            provisionalName = DesktopHeroLooks.of(spec.heroId).name,
            identityStatus = IdentityStatus.CONFIRMED,
            anchorType = if (flies) AnchorType.FLYING else AnchorType.GROUND,
            bodyHeight = if (flies) moves.hoverY else STANDING_BODY,
            paletteHash = spec.palette,
            animations = animations
        )
    }

    /** Tengah badan hero yang berdiri, di atas titik pijaknya (px). */
    private const val STANDING_BODY = 24
}

/** Merangkai gerak dan aksi satu hero menjadi satu animasi. Semuanya berawal dan berakhir di pose diam yang sama. */
private class Timeline(private val moves: HeroMoves) {
    private class Hit(val frame: Int, val strength: Int)

    private val flies = Move.HOVER in moves
    private val frames = ArrayList<SpriteFrame>()
    private val ticks = ArrayList<Int>()
    private val travel = ArrayList<Int>()
    private val hits = ArrayList<Hit>()
    private var enter = 0

    fun add(move: Move): Timeline {
        val clip = moves[move]
        val sheet = SpriteSource(moves)
        if (frames.isEmpty()) enter = clip.enter
        for (k in clip.cells.indices) {
            frames += SpriteFrame(sheet, clip.cells[k])
            ticks += clip.hold[k]
            travel += clip.shift[k]
        }
        return this
    }

    fun add(act: HeroAct): Timeline {
        val sheet = SpriteSource(moves, act)
        // Aksi di udara digambar dari bawah badan yang melayang, bukan dari lantai.
        val inAir = flies && (act.kind == ActKind.AIR || act.kind == ActKind.SCENE)
        val dx = if (inAir) moves.hoverX else 0
        val dy = if (inAir) DesktopHeroWorld.HOVER_FOOT - moves.hoverY else 0
        act.marks.filterNot { it.talks }.mapTo(hits) { Hit(frames.size + it.frame, it.quake) }
        for (k in act.cells.indices) {
            frames += SpriteFrame(sheet, act.cells[k], dx, dy, act.bodyX[k])
            ticks += act.hold[k]
            travel += 0
        }
        return this
    }

    /** Hero terbang turun dulu ke lantai untuk [part], lalu naik lagi. */
    fun onFloor(part: Timeline.() -> Unit): Timeline {
        if (flies) add(Move.DESCEND)
        part()
        if (flies) add(Move.ASCEND)
        return this
    }

    /** [vfx] muncul pada hantaman terkerasnya; [world] = dunia yang ikut bereaksi. */
    fun toAnimation(
        id: String,
        state: AnimationState,
        vfx: String? = null,
        loops: Boolean = false,
        next: AnimationState = AnimationState.IDLE,
        world: String? = null
    ): AnimationDefinition {
        val events = ArrayList<FrameEvent>()
        if (vfx != null) {
            val hit = hits.maxByOrNull { it.strength }?.frame ?: (frames.size / 2)
            events += FrameEvent(1, "CHARGE")
            events += FrameEvent(hit, "HIT", mapOf("vfx" to vfx))
            if (world != null) events += FrameEvent((hit + AFTERMATH).coerceAtMost(frames.lastIndex), "AFTERMATH")
        } else if (state == AnimationState.MOVEMENT) {
            // Debu kecil sesaat setelah tiap telapak mendarat.
            events += FrameEvent(1, "STEP")
            events += FrameEvent(frames.size / 2 + 1, "STEP")
        }
        var at = 0
        val durations = IntArray(ticks.size) { k ->
            val from = millis(at)
            at += ticks[k]
            millis(at) - from
        }
        return AnimationDefinition(
            id = "$id.${state.name.lowercase()}",
            state = state,
            frames = frames,
            frameDurationsMs = durations,
            playMode = if (loops) PlayMode.LOOP else PlayMode.ONCE,
            travel = travel.toIntArray(),
            enter = enter,
            hitFrames = hits.map { it.frame }.toIntArray(),
            events = events,
            vfxId = vfx,
            environmentEventId = world?.let { "${it}_ultimate" },
            next = next
        )
    }

    private fun millis(ticks: Int): Int = (ticks * Move.FRAME_MS).roundToInt()

    private companion object {
        const val AFTERMATH = 4
    }
}
