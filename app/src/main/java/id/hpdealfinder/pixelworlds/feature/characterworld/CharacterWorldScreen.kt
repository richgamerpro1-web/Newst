package id.hpdealfinder.pixelworlds.feature.characterworld

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelworlds.content.worlds.Worlds
import id.hpdealfinder.pixelworlds.core.animation.AnimationClock
import id.hpdealfinder.pixelworlds.core.animation.CharacterController
import id.hpdealfinder.pixelworlds.core.interaction.Gesture
import id.hpdealfinder.pixelworlds.core.interaction.GestureArbiter
import id.hpdealfinder.pixelworlds.core.interaction.InteractionRouter
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CameraMode
import id.hpdealfinder.pixelworlds.core.performance.LifecycleAwareClock
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.core.renderer.LocalSpriteLoader
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer.drawSpriteFrame
import id.hpdealfinder.pixelworlds.core.renderer.PixelStage
import id.hpdealfinder.pixelworlds.core.renderer.SpriteSheetLoader
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawArmoryActionBeam
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawBackground
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawFlash
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawObjects
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawParticles
import id.hpdealfinder.pixelworlds.core.world.WorldSceneState
import id.hpdealfinder.pixelworlds.data.character.Characters
import id.hpdealfinder.pixelworlds.data.settings.AppSettings
import id.hpdealfinder.pixelworlds.data.settings.SettingsStore
import id.hpdealfinder.pixelworlds.feature.photomode.PhotoModeController
import id.hpdealfinder.pixelworlds.placeholder.PlaceholderSpriteFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun CharacterWorldScreen(
    characterId: String,
    settingsStore: SettingsStore,
    governor: PerformanceGovernor,
    onBack: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenChallenge: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val settings by settingsStore.settings.collectAsState(initial = AppSettings())
    val quality by governor.profile.collectAsState()
    val fallbackLoader = remember(context) { SpriteSheetLoader(context) }
    val spriteLoader = LocalSpriteLoader.current ?: fallbackLoader

    val character = remember(characterId) { Characters.byId(characterId) }
    val world = remember(characterId) { Worlds.forCharacter(characterId) }
    val controller = remember(characterId) { CharacterController(character) }
    val scene = remember(characterId) { WorldSceneState(world, controller) { governor.profile.value } }
    val clock = remember(characterId) { AnimationClock() }
    val arbiter = remember(characterId) { GestureArbiter() }
    val router = remember(characterId) { InteractionRouter(world.interactiveObjects) }
    val photoController = remember { PhotoModeController() }

    var photoMode by remember { mutableStateOf(false) }
    var photoPaused by remember { mutableStateOf(false) }
    var hudHidden by remember { mutableStateOf(false) }
    val elapsedHolder = remember(characterId) { LongArray(1) }
    var drawTick by remember { mutableLongStateOf(0L) }
    var statusText by remember { mutableStateOf("") }
    var viewport by remember { mutableStateOf(PixelCanvasRenderer.Viewport(1f, 0f, 0f)) }

    LaunchedEffect(characterId) {
        settingsStore.markWorldVisited(world.id)
    }

    LaunchedEffect(settings) {
        scene.reducedMotion = settings.reducedMotion
        scene.flashReduction = settings.flashReduction
        scene.screenShakeEnabled = settings.screenShake
    }

    val snapshot by controller.snapshot.collectAsState()
    LaunchedEffect(snapshot.state) {
        settingsStore.markAnimationSeen("${character.id}.${snapshot.state.name.lowercase()}")
    }
    LaunchedEffect(snapshot.state, snapshot.frameIndex) {
        val hitFrames = snapshot.animation?.hitFrames ?: return@LaunchedEffect
        if (settings.haptics && snapshot.frameIndex in hitFrames) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LifecycleAwareClock(clock)

    LaunchedEffect(clock, photoPaused, settings.fpsLimit) {
        if (photoPaused) {
            clock.pause()
        } else {
            val minStepMs = (1_000L / settings.fpsLimit.coerceIn(24, 60))
            var lastDrawMs = 0L
            clock.resume()
            clock.start(this) { now ->
                val delta = (now - elapsedHolder[0]).coerceIn(1L, 50L).toInt()
                elapsedHolder[0] = now
                val t0 = System.nanoTime()
                scene.tick(now, delta)
                governor.reportFrameTime((System.nanoTime() - t0) / 1_000_000L)
                if (now - lastDrawMs >= minStepMs) {
                    lastDrawMs = now
                    drawTick = now
                }
            }
        }
    }

    val currentAnim = snapshot.animation
    val activeAnim = currentAnim ?: character.animations.getValue(AnimationState.IDLE)
    val spriteSheet by produceState<Bitmap?>(
        initialValue = spriteLoader.get(activeAnim.spriteSheetKey),
        key1 = characterId,
        key2 = activeAnim.spriteSheetKey
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                spriteLoader.loadOrPlaceholder(activeAnim.spriteSheetKey) {
                    PlaceholderSpriteFactory.generate(activeAnim, character.paletteHash)
                }
            }
        }
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(world.palettePrimary or 0xFF000000.toInt()))
    ) {
        PixelStage(
            onViewport = { viewport = it },
            modifier = Modifier
                .fillMaxSize()
                .testTag("world_pixel_stage")
                .pointerInput(characterId) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val startPos = down.position
                        val startTime = System.currentTimeMillis()
                        var lastPos = startPos
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            lastPos = change.position
                            val logical = PixelCanvasRenderer.toLogical(lastPos, viewport)
                            scene.setAim(logical.x, logical.y)
                            change.consume()
                        } while (event.changes.any { it.pressed })

                        val endTime = System.currentTimeMillis()
                        val gesture = arbiter.classify(startPos, lastPos, startTime, endTime)
                        val routed = router.route(gesture) { p ->
                            PixelCanvasRenderer.toLogical(p, viewport)
                        }
                        val nowMs = elapsedHolder[0]
                        routed.hitObject?.let { hit ->
                            scene.triggerObject(hit.id, nowMs)
                            scope.launch {
                                settingsStore.markInteractionFound("${world.id}:${hit.id}")
                            }
                            if (settings.haptics) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            statusText = hit.label
                            val next = if (hit.attackable) AnimationState.ATTACK else AnimationState.SPECIAL
                            scene.requestState(next, nowMs)
                            return@awaitEachGesture
                        }
                        when (routed.gesture) {
                            is Gesture.Tap -> {
                                statusText = "Serangan"
                                scene.requestState(AnimationState.ATTACK, nowMs)
                            }
                            is Gesture.DoubleTap -> {
                                statusText = "Spesial"
                                scene.requestState(AnimationState.SPECIAL, nowMs)
                            }
                            is Gesture.LongPress -> {
                                statusText = "Ultimate"
                                scene.requestState(AnimationState.ULTIMATE, nowMs)
                            }
                            is Gesture.Drag -> {
                                val logical = PixelCanvasRenderer.toLogical(routed.gesture.at, viewport)
                                scene.moveCharacter(logical.x.roundToInt())
                                scene.requestState(AnimationState.MOVEMENT, nowMs)
                                statusText = "Pindah x=${scene.characterX}"
                            }
                            is Gesture.SwipeHorizontal -> {
                                val deltaX = if (routed.gesture.at.x > routed.gesture.from.x) 36 else -36
                                scene.moveCharacter(scene.characterX + deltaX)
                                scene.requestState(AnimationState.MOVEMENT, nowMs)
                                statusText = "Dash"
                            }
                            is Gesture.SwipeVertical -> {
                                statusText = "Spesial Udara"
                                scene.requestState(AnimationState.SPECIAL, nowMs)
                            }
                        }
                    }
                }
        ) { scale ->
            val currentMs = drawTick
            drawBackground(world, scene, scale, currentMs, quality.backgroundDetail)
            drawObjects(world, scene, scale, currentMs)
            val bmp = spriteSheet
            if (currentAnim != null && bmp != null) {
                val destX = scene.characterX - currentAnim.pivot.x + scene.cameraShakeX
                val destY = scene.characterY - currentAnim.pivot.y + scene.cameraShakeY
                drawSpriteFrame(
                    sheet = bmp,
                    frameIndex = snapshot.frameIndex,
                    columns = currentAnim.columns,
                    rowOffset = currentAnim.rowOffset,
                    frameW = currentAnim.frameWidth,
                    frameH = currentAnim.frameHeight,
                    destXLogical = destX,
                    destYLogical = destY,
                    scale = scale
                )
            }
            drawArmoryActionBeam(world, scene, scale, snapshot.frameIndex)
            drawParticles(scene, scale, useDither = scene.cameraMode.dither || !settings.reducedMotion)
            drawFlash(scene)
        }

        if (!hudHidden) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = topInset)
            ) {
                CharacterWorldTopBar(
                    title = "${character.provisionalName} · ${world.displayName}",
                    cameraMode = scene.cameraMode,
                    onBack = onBack,
                    onToggleCamera = {
                        scene.cameraMode = if (scene.cameraMode == CameraMode.TWO_D) {
                            CameraMode.TWO_POINT_FIVE_D
                        } else {
                            CameraMode.TWO_D
                        }
                    },
                    onReset = {
                        scene.reset()
                        statusText = "Reset"
                    },
                    onOpenChallenge = onOpenChallenge,
                    onOpenLab = onOpenLab,
                    onOpenPhotoMode = {
                        photoMode = true
                        hudHidden = false
                    }
                )
                if (!settings.tutorialSeen && !photoMode) {
                    Spacer(Modifier.height(4.dp))
                    WorldTutorialHintBar(
                        onDismiss = {
                            scope.launch { settingsStore.setTutorialSeen(true) }
                        }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = bottomInset + 10.dp)
        ) {
            if (!hudHidden && (settings.debugOverlay || statusText.isNotEmpty())) {
                Text(
                    text = buildString {
                        if (statusText.isNotEmpty()) append("$statusText · ")
                        append("${snapshot.state.name} #${snapshot.frameIndex}")
                        if (settings.debugOverlay) {
                            append(" · ${scene.cameraMode.name} · ${quality.mode.name} · found ${scene.discoveredHidden.size}")
                        }
                    },
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .background(Color(0xAA0D1018))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
                Spacer(Modifier.height(6.dp))
            }

            if (photoMode) {
                PhotoModeHud(
                    paused = photoPaused,
                    hudHidden = hudHidden,
                    onTogglePause = { photoPaused = !photoPaused },
                    onStepFrame = {
                        photoPaused = true
                        elapsedHolder[0] += 80L
                        scene.tick(elapsedHolder[0], 80)
                        drawTick = elapsedHolder[0]
                    },
                    onToggleHideHud = { hudHidden = !hudHidden },
                    onCapture = {
                        val anim = currentAnim ?: character.animations.getValue(AnimationState.IDLE)
                        val capturedSheet = spriteSheet
                        val result = photoController.captureLogicalBuffer(
                            context = context,
                            characterId = character.id
                        ) { canvas ->
                            val paint = Paint().apply {
                                isAntiAlias = false
                                isFilterBitmap = false
                                isDither = false
                            }
                            paint.color = world.palettePrimary or 0xFF000000.toInt()
                            canvas.drawRect(0f, 0f, 320f, 180f, paint)
                            paint.color = world.paletteSecondary or 0xFF000000.toInt()
                            canvas.drawRect(0f, 148f, 320f, 180f, paint)
                            if (capturedSheet != null) {
                                val col = snapshot.frameIndex % anim.columns.coerceAtLeast(1)
                                val row = anim.rowOffset + (snapshot.frameIndex / anim.columns.coerceAtLeast(1))
                                val src = Rect(
                                    col * anim.frameWidth,
                                    row * anim.frameHeight,
                                    (col + 1) * anim.frameWidth,
                                    (row + 1) * anim.frameHeight
                                )
                                val dx = scene.characterX - anim.pivot.x
                                val dy = scene.characterY - anim.pivot.y
                                val dst = Rect(dx, dy, dx + anim.frameWidth, dy + anim.frameHeight)
                                canvas.drawBitmap(capturedSheet, src, dst, paint)
                            }
                        }
                        Toast.makeText(
                            context,
                            result.fold(
                                onSuccess = { "Tersimpan: ${it.name}" },
                                onFailure = { "Gagal simpan foto: ${it.message}" }
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onExit = {
                        photoMode = false
                        photoPaused = false
                        hudHidden = false
                    }
                )
            } else {
                CharacterWorldActionStrip(
                    currentState = snapshot.state,
                    accentColour = world.paletteAccent,
                    onAction = { nextState ->
                        statusText = nextState.name
                        scene.requestState(nextState, elapsedHolder[0])
                    }
                )
            }
        }
    }
}
