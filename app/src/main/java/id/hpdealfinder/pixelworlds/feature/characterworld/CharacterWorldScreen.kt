package id.hpdealfinder.pixelworlds.feature.characterworld

import android.graphics.Paint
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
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
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.performance.LifecycleAwareClock
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer.drawHero
import id.hpdealfinder.pixelworlds.core.renderer.PixelStage
import id.hpdealfinder.pixelworlds.core.renderer.rememberHeroSheets
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawBackground
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawFlash
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawObjects
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawParticles
import id.hpdealfinder.pixelworlds.core.world.WorldSceneState
import id.hpdealfinder.pixelworlds.data.character.Characters
import id.hpdealfinder.pixelworlds.data.settings.AppSettings
import id.hpdealfinder.pixelworlds.data.settings.SettingsStore
import id.hpdealfinder.pixelworlds.feature.photomode.PhotoModeController
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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

    val character = remember(characterId) { Characters.byId(characterId) }
    val sheets = rememberHeroSheets(character)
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

    // Gambarnya berganti 30 kali per detik; yang dibaca di sini hanya keadaannya, supaya layarnya tidak ikut disusun ulang.
    val state by remember(controller) { controller.snapshot.map { it.state }.distinctUntilChanged() }
        .collectAsState(AnimationState.IDLE)
    LaunchedEffect(state) {
        if (state in CharacterDefinition.CoreStates) {
            settingsStore.markAnimationSeen("${character.id}.${state.name.lowercase()}")
        }
    }
    val hapticsOn by rememberUpdatedState(settings.haptics)
    LaunchedEffect(controller) {
        controller.snapshot.collect { shot ->
            if (hapticsOn && shot.frameIndex in shot.animation.hitFrames) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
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
                            change.consume()
                        } while (event.changes.any { it.pressed })

                        val endTime = System.currentTimeMillis()
                        val gesture = arbiter.classify(startPos, lastPos, startTime, endTime)
                        val routed = router.route(gesture) { p ->
                            PixelCanvasRenderer.toLogical(p, viewport)
                        }
                        val nowMs = elapsedHolder[0]
                        val touchedX = PixelCanvasRenderer.toLogical(lastPos, viewport).x.roundToInt()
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
                            scene.requestState(next, nowMs, touchedX)
                            return@awaitEachGesture
                        }
                        when (routed.gesture) {
                            is Gesture.Tap -> {
                                statusText = "Serangan"
                                scene.requestState(AnimationState.ATTACK, nowMs, touchedX)
                            }
                            is Gesture.DoubleTap -> {
                                statusText = "Spesial"
                                scene.requestState(AnimationState.SPECIAL, nowMs, touchedX)
                            }
                            is Gesture.LongPress -> {
                                statusText = "Ultimate"
                                scene.requestState(AnimationState.ULTIMATE, nowMs, touchedX)
                            }
                            is Gesture.Drag -> {
                                scene.moveCharacter(touchedX)
                                statusText = "Pindah ke x=$touchedX"
                            }
                            is Gesture.SwipeHorizontal -> {
                                val deltaX = if (routed.gesture.at.x > routed.gesture.from.x) 72 else -72
                                scene.moveCharacter(scene.characterX + deltaX)
                                statusText = "Jalan"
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
            drawContext.canvas.drawHero(
                character = character,
                frame = controller.snapshot.value.frame,
                sheets = sheets,
                footX = scene.characterX + scene.cameraShakeX,
                footY = WorldSceneState.FOOT_Y + scene.cameraShakeY,
                scale = scale,
                facingLeft = scene.facingLeft
            )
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
                        append(state.name)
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
                        elapsedHolder[0] += 34L // satu gambar
                        scene.tick(elapsedHolder[0], 34)
                        drawTick = elapsedHolder[0]
                    },
                    onToggleHideHud = { hudHidden = !hudHidden },
                    onCapture = {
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
                            Canvas(canvas).drawHero(
                                character = character,
                                frame = controller.snapshot.value.frame,
                                sheets = sheets,
                                footX = scene.characterX,
                                footY = WorldSceneState.FOOT_Y,
                                scale = 1f,
                                facingLeft = scene.facingLeft
                            )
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
                    currentState = state,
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
