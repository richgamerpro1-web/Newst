package id.hpdealfinder.pixelworlds.feature.herofeed

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelworlds.content.worlds.Worlds
import id.hpdealfinder.pixelworlds.core.animation.AnimationClock
import id.hpdealfinder.pixelworlds.core.animation.CharacterController
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.performance.FeedPlaybackCoordinator
import id.hpdealfinder.pixelworlds.core.performance.LifecycleAwareClock
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.core.renderer.LocalSpriteLoader
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer.drawSpriteFrame
import id.hpdealfinder.pixelworlds.core.renderer.PixelStage
import id.hpdealfinder.pixelworlds.core.renderer.SpriteSheetLoader
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawBackground
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawFlash
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawObjects
import id.hpdealfinder.pixelworlds.core.world.WorldRenderer.drawParticles
import id.hpdealfinder.pixelworlds.core.world.WorldSceneState
import id.hpdealfinder.pixelworlds.data.settings.AppSettings
import id.hpdealfinder.pixelworlds.placeholder.PlaceholderSpriteFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HeroPostCard(
    character: CharacterDefinition,
    playbackLevel: FeedPlaybackCoordinator.PlaybackLevel,
    governor: PerformanceGovernor,
    settings: AppSettings,
    onOpenWorld: () -> Unit,
    onOpenLab: () -> Unit
) {
    val world = remember(character.id) { Worlds.forCharacter(character.id) }
    val controller = remember(character.id) { CharacterController(character) }
    val scene = remember(character.id) { WorldSceneState(world, controller) { governor.profile.value } }
    val clock = remember(character.id) { AnimationClock() }
    val context = LocalContext.current
    val fallbackLoader = remember(context) { SpriteSheetLoader(context) }
    val spriteLoader = LocalSpriteLoader.current ?: fallbackLoader

    var likes by remember(character.id) { mutableStateOf(0) }
    var liked by remember(character.id) { mutableStateOf(false) }
    val elapsedHolder = remember(character.id) { LongArray(1) }
    var drawTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(settings) {
        scene.reducedMotion = settings.reducedMotion
        scene.flashReduction = settings.flashReduction
        scene.screenShakeEnabled = settings.screenShake
    }

    LifecycleAwareClock(clock)

    LaunchedEffect(playbackLevel, settings.reducedMotion) {
        if (playbackLevel == FeedPlaybackCoordinator.PlaybackLevel.POSTER || settings.reducedMotion) {
            clock.pause()
        } else {
            var lastStepMs = 0L
            val minStepMs = if (playbackLevel == FeedPlaybackCoordinator.PlaybackLevel.LOW_FPS) 120L else 33L
            clock.resume()
            clock.start(this) { now ->
                if (now - lastStepMs < minStepMs) return@start
                lastStepMs = now
                val dt = (now - elapsedHolder[0]).coerceIn(1L, 60L).toInt()
                elapsedHolder[0] = now
                scene.tick(now, dt)
                drawTick = now
            }
        }
    }

    val snapshot by controller.snapshot.collectAsState()
    val anim = snapshot.animation
    val activeDef = anim ?: character.animations.getValue(AnimationState.IDLE)
    val sheet by produceState<Bitmap?>(
        initialValue = spriteLoader.get(activeDef.spriteSheetKey),
        key1 = character.id,
        key2 = activeDef.spriteSheetKey
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                spriteLoader.loadOrPlaceholder(activeDef.spriteSheetKey) {
                    PlaceholderSpriteFactory.generate(activeDef, character.paletteHash)
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF171A26)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_post_${character.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = character.provisionalName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${world.displayName} · @${character.id}",
                        color = Color(world.paletteAccent or 0xFF000000.toInt()),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    color = Color(0xFF23283A),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = playbackLevel.name,
                        color = Color(0xFF9EA8BC),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(Color(world.palettePrimary or 0xFF000000.toInt()), RoundedCornerShape(12.dp))
                    .pointerInput(character.id) {
                        detectTapGestures(
                            onTap = { scene.requestState(AnimationState.ATTACK, elapsedHolder[0]) },
                            onDoubleTap = {
                                liked = true
                                likes++
                                scene.requestState(AnimationState.SPECIAL, elapsedHolder[0])
                            },
                            onLongPress = { scene.requestState(AnimationState.ULTIMATE, elapsedHolder[0]) }
                        )
                    }
            ) {
                PixelStage { scale ->
                    val currentMs = drawTick
                    drawBackground(world, scene, scale, currentMs, 1)
                    drawObjects(world, scene, scale, currentMs)
                    val bmp = sheet
                    if (anim != null && bmp != null) {
                        val dx = scene.characterX - anim.pivot.x + scene.cameraShakeX
                        val dy = scene.characterY - anim.pivot.y + scene.cameraShakeY
                        drawSpriteFrame(
                            sheet = bmp,
                            frameIndex = snapshot.frameIndex,
                            columns = anim.columns,
                            rowOffset = anim.rowOffset,
                            frameW = anim.frameWidth,
                            frameH = anim.frameHeight,
                            destXLogical = dx,
                            destYLogical = dy,
                            scale = scale
                        )
                    }
                    drawParticles(scene, scale)
                    drawFlash(scene)
                }

                Text(
                    text = "Tap ATK · 2x SPEC · Tahan ULT",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .background(Color(0xAA0D1018), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        liked = !liked
                        likes += if (liked) 1 else -1
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("btn_like_${character.id}")
                ) {
                    Text(
                        text = if (liked) "LIKED ($likes)" else "LIKE ($likes)",
                        color = if (liked) Color(0xFFFF708A) else Color(0xFFD6DCE8),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                TextButton(
                    onClick = { scene.requestState(AnimationState.ULTIMATE, elapsedHolder[0]) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("btn_ult_${character.id}")
                ) {
                    Text("REPLAY ULT", color = Color(0xFFFFD166), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                TextButton(
                    onClick = onOpenLab,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("btn_feed_lab_${character.id}")
                ) {
                    Text("LAB", color = Color(0xFFB8C0D0), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                TextButton(
                    onClick = onOpenWorld,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("btn_enter_world_${character.id}")
                ) {
                    Text("WORLD >", color = Color(0xFF7AE2FF), fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
