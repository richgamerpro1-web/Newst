package id.hpdealfinder.pixelworlds.core.world

import id.hpdealfinder.pixelworlds.content.vfx.Effects
import id.hpdealfinder.pixelworlds.core.animation.CharacterController
import id.hpdealfinder.pixelworlds.core.model.AnchorType
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CameraMode
import id.hpdealfinder.pixelworlds.core.model.FrameEvent
import id.hpdealfinder.pixelworlds.core.model.InteractiveObject
import id.hpdealfinder.pixelworlds.core.model.PlayMode
import id.hpdealfinder.pixelworlds.core.model.WorldDefinition
import id.hpdealfinder.pixelworlds.core.performance.QualityProfile
import id.hpdealfinder.pixelworlds.core.vfx.EffectInstance
import id.hpdealfinder.pixelworlds.core.vfx.ParticleSystem
import kotlin.math.abs
import kotlin.math.roundToInt

class WorldSceneState(
    val world: WorldDefinition,
    val controller: CharacterController,
    private val quality: () -> QualityProfile
) {
    val particles = ParticleSystem()
    private val effects = mutableListOf<EffectInstance>()
    private val activeObjects = mutableMapOf<String, Long>()
    private val brokenObjects = mutableMapOf<String, Long>()

    private val hero = controller.definition
    private val flies = hero.anchorType == AnchorType.FLYING

    /** Titik pijak hero di lantai ([FOOT_Y]), dan [characterY] = pusat badannya. */
    private var exactX = START_X.toFloat()
    val characterX: Int get() = exactX.roundToInt()
    val characterY: Int = FOOT_Y - hero.bodyHeight
    var facingLeft = false
        private set

    /** Tempat yang dituju; hero berjalan atau terbang ke sana begitu sempat. */
    private var goalX = START_X
    private var flySpeed = 0f

    /** Arah hadap yang diminta untuk aksi berikutnya. */
    private var aimLeft: Boolean? = null

    /** Letak badan yang terlihat: aksi bisa menerjang jauh dari titik pijaknya. */
    val bodyX: Int get() = characterX + side * controller.snapshot.value.frame.bodyX
    private val side: Int get() = if (facingLeft) -1 else 1

    var cameraShakeX = 0
        private set
    var cameraShakeY = 0
        private set
    var flashIntensity = 0f
        private set
    var cameraMode: CameraMode = CameraMode.TWO_D
    var reducedMotion = false
    var flashReduction = false
    var screenShakeEnabled = true
    val discoveredHidden: MutableSet<String> = mutableSetOf()

    private var currentClockMs = 0L

    init {
        controller.setEventSink { _, event ->
            handleFrameEvent(event, currentClockMs)
        }
    }

    fun tick(nowMs: Long, deltaMs: Int) {
        // Gambarnya dilalui satu per satu, sejarang apa pun layarnya menggambar, supaya telapaknya tetap terkunci di lantai.
        var at = maxOf(currentClockMs, nowMs - MAX_CATCH_UP_MS)
        do {
            val next = minOf(nowMs, at + STEP_MS).coerceAtLeast(at)
            currentClockMs = next
            step(next, (next - at).toInt())
            at = next
        } while (at < nowMs)
        particles.tick(deltaMs)
        var strongestShake = 0
        var strongestFlash = 0f
        effects.forEach { effect ->
            effect.sample(nowMs)?.let { sample ->
                if (abs(sample.shakePx) > abs(strongestShake)) {
                    strongestShake = sample.shakePx
                }
                strongestFlash = maxOf(strongestFlash, sample.flash)
            }
        }
        effects.removeAll { it.isFinished(nowMs) }
        cameraShakeX = strongestShake
        cameraShakeY = if (strongestShake == 0) 0 else -strongestShake / 2
        flashIntensity = strongestFlash
        activeObjects.entries.removeAll { it.value <= nowMs }
        brokenObjects.entries.removeAll { it.value <= nowMs }
    }

    private fun step(atMs: Long, dtMs: Int) {
        val before = controller.snapshot.value
        controller.tick(atMs)
        if (flies) glide(atMs, dtMs) else walk(before, atMs)
        val now = controller.snapshot.value.state
        if (now.isAction && now != before.state) {
            aimLeft?.let { facingLeft = it }
            aimLeft = null
        }
    }

    /** Berjalan sungguhan ke [goalX]: badan hanya maju sejauh geseran telapaknya, gambar demi gambar. */
    private fun walk(before: CharacterController.Snapshot, atMs: Long) {
        var after = controller.snapshot.value
        val half = before.animation.frameCount / 2
        if (before.state == AnimationState.MOVEMENT && after.frameIndex != before.frameIndex && before.frameIndex % half == 0) {
            // Berhenti hanya bisa tepat saat telapaknya menapak.
            val stop = if (before.frameIndex == 0) AnimationState.STOP else AnimationState.STOP_FAR
            val ahead = hero.animations.getValue(stop).let { it.enter + it.travel.sum() } + before.animation.travel.sum() / 4
            if (controller.waiting || side * (goalX - characterX) <= ahead) {
                controller.requestState(stop, atMs)
                after = controller.snapshot.value
            }
        }
        exactX += side * travelled(before, after)
        if (after.state == AnimationState.IDLE && !controller.waiting && abs(goalX - characterX) >= SHORTEST_WALK) {
            facingLeft = goalX < characterX
            controller.requestState(AnimationState.START, atMs)
            exactX += side * travelled(after, controller.snapshot.value)
        }
    }

    private fun travelled(from: CharacterController.Snapshot, to: CharacterController.Snapshot): Int {
        val old = from.animation
        val new = to.animation
        var distance = 0
        if (old !== new) {
            if (old.playMode == PlayMode.ONCE) for (k in from.frameIndex until old.frameCount) distance += old.travel[k]
            distance += new.enter
            for (k in 0 until to.frameIndex) distance += new.travel[k]
            return distance
        }
        var k = from.frameIndex
        while (k != to.frameIndex) {
            distance += old.travel[k]
            k = (k + 1) % old.frameCount
        }
        return distance
    }

    /** Hero terbang meluncur ke [goalX], melambat sebelum sampai. */
    private fun glide(atMs: Long, dtMs: Int) {
        val state = controller.snapshot.value.state
        val left = if (state.isAction || controller.waiting) 0f else goalX - exactX
        val dt = dtMs / 1_000f
        flySpeed += ((left * 2.4f).coerceIn(-FLY_SPEED, FLY_SPEED) - flySpeed) * minOf(1f, dt * 5f)
        exactX += flySpeed * dt
        if (abs(left) > 4f) facingLeft = left < 0f
        if (abs(goalX - exactX) < 0.5f && abs(flySpeed) < 4f) {
            exactX = goalX.toFloat()
            flySpeed = 0f
            if (state == AnimationState.MOVEMENT) controller.requestState(AnimationState.IDLE, atMs)
        } else if (state == AnimationState.IDLE && abs(left) > 4f) {
            controller.requestState(AnimationState.MOVEMENT, atMs)
        }
    }

    /** [towardsX] = tempat yang disentuh: hero menghadap ke sana. Tanpa itu, ia berbalik bila di depannya tidak ada tempat. */
    fun requestState(state: AnimationState, nowMs: Long, towardsX: Int? = null) {
        currentClockMs = nowMs
        if (state == AnimationState.MOVEMENT) {
            moveCharacter(if (characterX < world.logicalWidth / 2) world.logicalWidth else 0)
            return
        }
        val reach = hero.animations.getValue(state).frames.maxOf { it.sheet.act?.front ?: 0 }
        val right = world.logicalWidth - characterX
        val room = if (facingLeft) characterX else right
        aimLeft = when {
            towardsX != null && abs(towardsX - characterX) > 8 -> towardsX < characterX
            room < reach && room < world.logicalWidth / 2 -> !facingLeft
            else -> facingLeft
        }
        controller.requestState(state, nowMs)
        if (controller.snapshot.value.state == state) facingLeft = aimLeft ?: facingLeft
    }

    /** Hero pergi ke [x] dengan kakinya sendiri, atau terbang. */
    fun moveCharacter(x: Int) {
        goalX = x.coerceIn(EDGE, world.logicalWidth - EDGE)
    }

    fun triggerObject(objectId: String, nowMs: Long) {
        val obj = world.interactiveObjects.firstOrNull { it.id == objectId } ?: return
        if (obj.hidden) discoveredHidden += obj.id
        triggerReaction(obj.responseEventId, nowMs, obj)
    }

    fun triggerReaction(
        reactionId: String,
        nowMs: Long,
        objectHit: InteractiveObject? = null
    ) {
        val reaction = world.environmentReactions[reactionId] ?: return
        objectHit?.let { obj ->
            if (obj.attackable) {
                brokenObjects[obj.id] = nowMs + reaction.resetAfterMs
            } else {
                activeObjects[obj.id] = nowMs + reaction.resetAfterMs
            }
        }
        reaction.vfxId?.let {
            spawnEffect(
                it,
                objectHit?.let { o -> (o.x + o.w / 2).toFloat() } ?: characterX.toFloat(),
                objectHit?.let { o -> (o.y + o.h / 2).toFloat() } ?: characterY.toFloat(),
                nowMs
            )
        }
    }

    fun isObjectActive(id: String, nowMs: Long) =
        (activeObjects[id] ?: Long.MIN_VALUE) > nowMs

    fun isObjectBroken(id: String, nowMs: Long) =
        (brokenObjects[id] ?: Long.MIN_VALUE) > nowMs

    fun reset() {
        particles.clear()
        effects.clear()
        activeObjects.clear()
        brokenObjects.clear()
        exactX = START_X.toFloat()
        goalX = START_X
        flySpeed = 0f
        facingLeft = false
        aimLeft = null
        cameraShakeX = 0
        cameraShakeY = 0
        flashIntensity = 0f
    }

    private fun handleFrameEvent(event: FrameEvent, nowMs: Long) {
        when (event.kind) {
            "HIT" -> {
                val animation = controller.snapshot.value.animation
                val id = event.payload["vfx"] ?: animation.vfxId
                id?.let {
                    spawnEffect(it, (bodyX + side * HIT_REACH).toFloat(), characterY.toFloat(), nowMs)
                }
                animation.environmentEventId?.let {
                    triggerReaction(it, nowMs)
                }
            }
            "STEP" -> {
                spawnEffect(
                    "vfx_${world.id}_foreground",
                    characterX.toFloat(),
                    FOOT_Y.toFloat(),
                    nowMs
                )
            }
            "AFTERMATH" -> {
                spawnEffect(
                    world.ultimateAftermathVfxId,
                    bodyX.toFloat(),
                    characterY.toFloat(),
                    nowMs
                )
            }
        }
    }

    private fun spawnEffect(id: String, x: Float, y: Float, nowMs: Long) {
        val source = Effects.byId(id) ?: return
        val profile = quality()
        val scaled = source.copy(
            densityBase = (source.densityBase * profile.particleScale)
                .roundToInt()
                .coerceAtLeast(2)
        )
        particles.spawn(scaled, x, y, profile.mode.name)
        effects += EffectInstance(
            definition = scaled,
            startMs = nowMs,
            reducedMotion = reducedMotion,
            flashReduction = flashReduction,
            screenShakeEnabled = screenShakeEnabled
        )
        if (effects.size > 8) effects.removeAt(0)
    }

    companion object {
        /** Garis lantai tempat telapak menapak (px logis). */
        const val FOOT_Y = 154
        private const val START_X = 160
        private const val EDGE = 28

        /** Lebih dekat dari ini hero tidak perlu melangkah: satu langkah mulai dan berhenti saja sudah lebih jauh. */
        private const val SHORTEST_WALK = 24
        private const val FLY_SPEED = 90f
        private const val HIT_REACH = 24
        private const val STEP_MS = 16L
        private const val MAX_CATCH_UP_MS = 400L
    }
}
