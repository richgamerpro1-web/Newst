package id.hpdealfinder.pixelworlds.core.world

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CameraMode
import id.hpdealfinder.pixelworlds.core.model.InteractionKind
import id.hpdealfinder.pixelworlds.core.model.WorldDefinition
import id.hpdealfinder.pixelworlds.core.renderer.CameraProjection
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer
import id.hpdealfinder.pixelworlds.core.renderer.dither.BayerDither
import id.hpdealfinder.pixelworlds.core.vfx.SeededRandom
import id.hpdealfinder.pixelworlds.core.vfx.kit.ArmoryPaths
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.math.sin

object WorldRenderer {
    private data class ParallaxShape(
        val layerIndex: Int,
        val speed: Float,
        val amplitudePx: Int,
        val colour: Color,
        val baseX: Int,
        val baseY: Int,
        val width: Int,
        val height: Int
    )

    private val parallaxCache = ConcurrentHashMap<String, List<ParallaxShape>>()

    private fun shapesFor(world: WorldDefinition): List<ParallaxShape> =
        parallaxCache.getOrPut(world.id) {
            buildList {
                world.parallaxLayers.forEachIndexed { layerIndex, layer ->
                    val random = SeededRandom(layer.proceduralSeed.toLong())
                    val colour = Color(layer.paletteHash or 0xFF000000.toInt())
                    val count = 8 + layerIndex * 5
                    repeat(count) {
                        add(
                            ParallaxShape(
                                layerIndex = layerIndex,
                                speed = layer.speed,
                                amplitudePx = layer.amplitudePx,
                                colour = colour,
                                baseX = random.rangeInt(0, world.logicalWidth),
                                baseY = random.rangeInt(
                                    layerIndex * 30,
                                    (layerIndex * 42 + 72).coerceAtMost(world.logicalHeight - 36)
                                ),
                                width = random.rangeInt(8, 38),
                                height = random.rangeInt(5, 30)
                            )
                        )
                    }
                }
            }
        }

    fun DrawScope.drawBackground(
        world: WorldDefinition,
        state: WorldSceneState,
        scale: Float,
        elapsedMs: Long,
        detail: Int
    ) {
        val wPx = PixelCanvasRenderer.LOGICAL_W * scale
        val hPx = PixelCanvasRenderer.LOGICAL_H * scale
        drawRect(Color(world.palettePrimary or 0xFF000000.toInt()), Offset.Zero, Size(wPx, hPx))

        val cameraOffset = (state.characterX - world.logicalWidth / 2) * 0.35f
        val quantizedMs = CameraProjection.stepTime(state.cameraMode, elapsedMs)

        val shapes = shapesFor(world)
        for (s in shapes) {
            if (s.layerIndex > detail + 1) continue
            val sway = if (state.reducedMotion || s.amplitudePx == 0) 0 else {
                (sin(quantizedMs / 900.0 + s.layerIndex) * s.amplitudePx).roundToInt()
            }
            val x = (s.baseX - cameraOffset * s.speed).roundToInt() + state.cameraShakeX
            val y = s.baseY + sway + state.cameraShakeY
            drawRect(
                color = s.colour,
                topLeft = Offset(x * scale, y * scale),
                size = Size(s.width * scale, s.height * scale)
            )
        }

        // Ground deck floor
        drawRect(
            color = Color(world.paletteSecondary or 0xFF000000.toInt()),
            topLeft = Offset(0f, (world.logicalHeight - 32 + state.cameraShakeY) * scale),
            size = Size(wPx, 32 * scale)
        )
        // Pixel top trim on floor
        drawRect(
            color = Color(world.paletteAccent or 0xFF000000.toInt()).copy(alpha = 0.45f),
            topLeft = Offset(0f, (world.logicalHeight - 32 + state.cameraShakeY) * scale),
            size = Size(wPx, 2 * scale)
        )

        // Hard ground shadow under character using 2D or 2.5D projection offset
        val (shadowDx, shadowDy) = CameraProjection.shadowOffset(state.cameraMode, 16f)
        val shadowY = (world.logicalHeight - 28 + shadowDy + state.cameraShakeY).coerceAtMost(world.logicalHeight - 6)
        val shadowW = if (state.cameraMode == CameraMode.TWO_POINT_FIVE_D) 26 else 20
        drawRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset((state.characterX - shadowW / 2 + shadowDx + state.cameraShakeX) * scale, shadowY * scale),
            size = Size(shadowW * scale, 3 * scale)
        )
    }

    fun DrawScope.drawObjects(
        world: WorldDefinition,
        state: WorldSceneState,
        scale: Float,
        nowMs: Long
    ) {
        world.interactiveObjects.forEach { obj ->
            val hiddenFound = obj.id in state.discoveredHidden
            if (obj.hidden && !hiddenFound) {
                // Subtle 1-px glimmer hint so hidden object can be spotted by observant players
                if ((nowMs / 400L) % 3L == 0L) {
                    val hx = obj.x + obj.w / 2 + state.cameraShakeX
                    val hy = obj.y + obj.h / 2 + state.cameraShakeY
                    drawRect(
                        color = Color(world.paletteAccent or 0xFF000000.toInt()).copy(alpha = 0.7f),
                        topLeft = Offset(hx * scale, hy * scale),
                        size = Size(2 * scale, 2 * scale)
                    )
                }
                return@forEach
            }
            val broken = state.isObjectBroken(obj.id, nowMs)
            val active = state.isObjectActive(obj.id, nowMs)
            val height = if (broken) (obj.h / 2).coerceAtLeast(3) else obj.h
            val y = if (broken) obj.y + obj.h - height else obj.y
            val colour = when {
                broken -> 0xFF332822.toInt()
                active -> world.paletteAccent or 0xFF000000.toInt()
                obj.kind == InteractionKind.ATTACKABLE -> 0xFFB84444.toInt()
                else -> world.paletteSecondary or 0xFF000000.toInt()
            }
            val x = obj.x + state.cameraShakeX
            val drawY = y + state.cameraShakeY
            drawRect(
                color = Color(0xFF101014),
                topLeft = Offset((x - 1) * scale, (drawY - 1) * scale),
                size = Size((obj.w + 2) * scale, (height + 2) * scale)
            )
            drawRect(
                color = Color(colour),
                topLeft = Offset(x * scale, drawY * scale),
                size = Size(obj.w * scale, height * scale)
            )
            // 1px accent rim to indicate interactability clearly
            val rim = if (obj.attackable) Color(0xFFFF9070) else Color(world.paletteAccent or 0xFF000000.toInt())
            drawRect(
                color = rim.copy(alpha = if (active) 1f else 0.65f),
                topLeft = Offset(x * scale, drawY * scale),
                size = Size(obj.w * scale, 1 * scale)
            )
        }
    }

    fun DrawScope.drawArmoryActionBeam(
        world: WorldDefinition,
        state: WorldSceneState,
        scale: Float,
        frameIndex: Int
    ) {
        val currentState = state.controller.snapshot.value.state
        if (currentState != AnimationState.ATTACK &&
            currentState != AnimationState.SPECIAL &&
            currentState != AnimationState.ULTIMATE
        ) {
            return
        }
        val origin = ArmoryPaths.Point(
            (state.characterX + 8).toFloat(),
            (state.characterY - 18).toFloat()
        )
        val target = ArmoryPaths.Point(state.aimX, state.aimY)
        val path = ArmoryPaths.Quadratic(
            from = origin,
            control = ArmoryPaths.Point((origin.x + target.x) / 2f, minOf(origin.y, target.y) - 14f),
            to = target
        )
        val points = ArmoryPaths.stroke(
            path = path,
            samples = if (currentState == AnimationState.ULTIMATE) 18 else 11,
            frameIndex = frameIndex,
            seed = world.id.hashCode().toLong(),
            breakup = 0.25f
        )
        val main = Color(world.paletteAccent or 0xFF000000.toInt())
        val dark = Color(world.paletteSecondary or 0xFF000000.toInt())
        points.forEach { pt ->
            if (!pt.visible) return@forEach
            val c = when (pt.tier) {
                0 -> Color.White
                1 -> main
                else -> dark
            }
            val sizePx = if (pt.tier == 0) 2 else 1
            drawRect(
                color = c,
                topLeft = Offset((pt.x + state.cameraShakeX) * scale, (pt.y + state.cameraShakeY) * scale),
                size = Size(sizePx * scale, sizePx * scale)
            )
        }
    }

    fun DrawScope.drawParticles(
        state: WorldSceneState,
        scale: Float,
        useDither: Boolean = true
    ) {
        state.particles.pool.forEachActive { particle ->
            val life = 1f - particle.ageMs.toFloat() / particle.lifeMs.coerceAtLeast(1)
            if (life <= 0f) return@forEachActive
            val x = particle.x.roundToInt() + state.cameraShakeX
            val y = particle.y.roundToInt() + state.cameraShakeY
            val alpha = if (useDither) {
                BayerDither.hardAlpha(life, 4, x, y)
            } else {
                when {
                    life > 0.75f -> 1f
                    life > 0.5f -> 0.75f
                    life > 0.25f -> 0.5f
                    else -> 0.25f
                }
            }
            if (alpha <= 0f) return@forEachActive
            drawRect(
                color = Color(particle.color).copy(alpha = alpha),
                topLeft = Offset(x * scale, y * scale),
                size = Size(particle.size * scale, particle.size * scale)
            )
        }
    }

    fun DrawScope.drawFlash(state: WorldSceneState) {
        if (state.flashIntensity > 0f) {
            val wPx = PixelCanvasRenderer.LOGICAL_W * 8f
            val hPx = PixelCanvasRenderer.LOGICAL_H * 8f
            if (state.flashReduction) {
                // Replace full-screen flash with crisp localized outline border flash
                val strokeColor = Color.White.copy(alpha = (state.flashIntensity * 0.9f).coerceIn(0f, 0.5f))
                drawRect(color = strokeColor, topLeft = Offset.Zero, size = Size(size.width, 6f))
                drawRect(color = strokeColor, topLeft = Offset(0f, size.height - 6f), size = Size(size.width, 6f))
            } else {
                drawRect(
                    color = Color.White.copy(alpha = state.flashIntensity.coerceIn(0f, 0.6f)),
                    topLeft = Offset.Zero,
                    size = Size(wPx.coerceAtLeast(size.width), hPx.coerceAtLeast(size.height))
                )
            }
        }
    }
}
