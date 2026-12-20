package id.hpdealfinder.pixelworlds.feature.challenge

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelworlds.content.worlds.Worlds
import id.hpdealfinder.pixelworlds.core.animation.AnimationClock
import id.hpdealfinder.pixelworlds.core.performance.LifecycleAwareClock
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer
import id.hpdealfinder.pixelworlds.core.renderer.PixelStage
import id.hpdealfinder.pixelworlds.data.character.Characters

@Composable
fun ChallengeScreen(
    characterId: String,
    onBack: () -> Unit
) {
    val character = remember(characterId) { Characters.byId(characterId) }
    val world = remember(characterId) { Worlds.forCharacter(characterId) }
    val engine = remember(characterId) {
        ChallengeEngine(
            id = world.challengeId ?: "target",
            title = "${character.provisionalName}: ${(world.challengeId ?: "target").replace('_', ' ')}"
        )
    }
    val clock = remember(characterId) { AnimationClock() }
    val haptics = LocalHapticFeedback.current
    val elapsedHolder = remember(characterId) { LongArray(1) }
    var drawTick by remember { mutableLongStateOf(0L) }
    var score by remember { mutableIntStateOf(0) }
    var attempts by remember { mutableIntStateOf(0) }
    var complete by remember { mutableStateOf(false) }
    var lastTapLogical by remember { mutableStateOf<Offset?>(null) }
    var lastHit by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(PixelCanvasRenderer.Viewport(1f, 0f, 0f)) }

    LifecycleAwareClock(clock)
    LaunchedEffect(clock) {
        clock.start(this) { now ->
            elapsedHolder[0] = now
            drawTick = now
        }
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(world.palettePrimary or 0xFF000000.toInt()))
            .padding(top = topInset, bottom = bottomInset)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_challenge_back")
            ) {
                Text("< BACK", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            Text(
                text = engine.title.uppercase(),
                color = Color(0xFFFFD166),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$score/${engine.targetHits} · TRY $attempts",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .background(Color(0xFF0A0D16), RoundedCornerShape(14.dp))
        ) {
            PixelStage(
                onViewport = { viewport = it },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("challenge_pixel_stage")
                    .pointerInput(characterId) {
                        detectTapGestures { screenPos ->
                            val logical = PixelCanvasRenderer.toLogical(screenPos, viewport)
                            lastTapLogical = logical
                            lastHit = engine.submit(logical, elapsedHolder[0])
                            score = engine.score
                            attempts = engine.attempts
                            complete = engine.isComplete
                            if (lastHit) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    }
            ) { scale ->
                val currentMs = drawTick
                val accent = Color(world.paletteAccent or 0xFF000000.toInt())
                val floorColor = Color(world.paletteSecondary or 0xFF000000.toInt())
                drawRect(floorColor, Offset(0f, 148 * scale), Size(320 * scale, 32 * scale))

                val target = engine.targetLogicalPosition(currentMs)
                // Crisp outer target box + white core crosshair
                drawRect(
                    color = accent,
                    topLeft = Offset((target.x - 10) * scale, (target.y - 10) * scale),
                    size = Size(20 * scale, 20 * scale)
                )
                drawRect(
                    color = Color(0xFF0D1018),
                    topLeft = Offset((target.x - 6) * scale, (target.y - 6) * scale),
                    size = Size(12 * scale, 12 * scale)
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset((target.x - 2) * scale, (target.y - 2) * scale),
                    size = Size(4 * scale, 4 * scale)
                )

                lastTapLogical?.let { tap ->
                    drawRect(
                        color = if (lastHit) Color(0xFF8FF5C5) else Color(0xFFFF708A),
                        topLeft = Offset((tap.x - 3) * scale, (tap.y - 3) * scale),
                        size = Size(6 * scale, 6 * scale)
                    )
                }
            }

            if (complete) {
                Surface(
                    color = Color(0xEE101826),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "CHALLENGE COMPLETE!",
                            color = Color(0xFF8FF5C5),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$score/${engine.targetHits} hits in $attempts attempts",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap kotak target yang bergerak tepat waktu",
                color = Color(0xFFD6DCE8),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    engine.reset()
                    score = 0
                    attempts = 0
                    complete = false
                    lastTapLogical = null
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7AE2FF), contentColor = Color(0xFF0E1018)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_challenge_reset")
            ) {
                Text("RESET", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}
