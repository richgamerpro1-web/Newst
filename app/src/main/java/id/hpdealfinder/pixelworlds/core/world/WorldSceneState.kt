package id.hpdealfinder.pixelworlds.core.world

import id.hpdealfinder.pixelworlds.content.vfx.Effects
import id.hpdealfinder.pixelworlds.core.animation.CharacterController
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CameraMode
import id.hpdealfinder.pixelworlds.core.model.FrameEvent
import id.hpdealfinder.pixelworlds.core.model.InteractiveObject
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

    var characterX = 160
        private set
    var characterY = 136
        private set
    var aimX = 160f
        private set
    var aimY = 90f
        private set
    var charge = 0f
        private set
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
        if (controller.definition.anchorType.name == "FLYING") {
            characterY = 104
        }
        controller.setEventSink { _, event ->
            handleFrameEvent(event, currentClockMs)
        }
    }

    fun tick(nowMs: Long, deltaMs: Int) {
        currentClockMs = nowMs
        controller.tick(nowMs)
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

    fun requestState(state: AnimationState, nowMs: Long) {
        currentClockMs = nowMs
        controller.requestState(state, nowMs)
    }

    fun moveCharacter(x: Int) {
        characterX = x.coerceIn(28, world.logicalWidth - 28)
    }

    fun setAim(x: Float, y: Float) {
        aimX = x.coerceIn(0f, world.logicalWidth.toFloat())
        aimY = y.coerceIn(0f, world.logicalHeight.toFloat())
    }

    fun setCharge(value: Float) {
        charge = value.coerceIn(0f, 1f)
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
        characterX = 160
        characterY = if (controller.definition.anchorType.name == "FLYING") 104 else 136
        aimX = 160f
        aimY = 90f
        charge = 0f
        cameraShakeX = 0
        cameraShakeY = 0
        flashIntensity = 0f
    }

    private fun handleFrameEvent(event: FrameEvent, nowMs: Long) {
        when (event.kind) {
            "HIT" -> {
                val animation = controller.snapshot.value.animation
                val id = event.payload["vfx"] ?: animation?.vfxId
                id?.let {
                    spawnEffect(it, characterX.toFloat(), characterY.toFloat() - 16f, nowMs)
                }
                animation?.environmentEventId?.let {
                    triggerReaction(it, nowMs)
                }
            }
            "STEP" -> {
                spawnEffect(
                    "vfx_${world.id}_foreground",
                    characterX.toFloat(),
                    characterY.toFloat() + 6f,
                    nowMs
                )
            }
            "AFTERMATH" -> {
                spawnEffect(
                    world.ultimateAftermathVfxId,
                    characterX.toFloat(),
                    characterY.toFloat() - 14f,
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
}
