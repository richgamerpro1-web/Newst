package id.hpdealfinder.pixelworlds.feature.vfxlab

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelworlds.content.worlds.Worlds
import id.hpdealfinder.pixelworlds.core.interaction.InteractionPatterns
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.core.performance.QualityMode
import id.hpdealfinder.pixelworlds.core.renderer.LocalSpriteLoader
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer.drawSpriteFrame
import id.hpdealfinder.pixelworlds.core.renderer.PixelStage
import id.hpdealfinder.pixelworlds.core.renderer.SpriteSheetLoader
import id.hpdealfinder.pixelworlds.core.vfx.kit.ArmoryPaths
import id.hpdealfinder.pixelworlds.core.vfx.kit.CrowdModule
import id.hpdealfinder.pixelworlds.data.character.Characters
import id.hpdealfinder.pixelworlds.placeholder.PlaceholderSpriteFactory
import kotlinx.coroutines.delay

@Composable
fun VfxLabScreen(
    characterId: String,
    governor: PerformanceGovernor,
    onBack: () -> Unit
) {
    val character = remember(characterId) { Characters.byId(characterId) }
    val world = remember(characterId) { Worlds.forCharacter(characterId) }
    val quality by governor.profile.collectAsState()
    val context = LocalContext.current
    val fallbackLoader = remember(context) { SpriteSheetLoader(context) }
    val spriteLoader = LocalSpriteLoader.current ?: fallbackLoader

    var selectedState by remember { mutableStateOf(AnimationState.ULTIMATE) }
    var speed by remember { mutableFloatStateOf(1f) }
    var frameIndex by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var showPivot by remember { mutableStateOf(true) }
    var darkBackground by remember { mutableStateOf(true) }
    var showCrowd by remember { mutableStateOf(false) }
    var selectedFormation by remember { mutableStateOf(CrowdModule.Formation.WEDGE) }
    var waveElapsedMs by remember { mutableIntStateOf(0) }

    val anim = character.animations[selectedState] ?: character.animations.getValue(AnimationState.IDLE)
    val sheet = remember(character.id, anim.spriteSheetKey) {
        spriteLoader.loadOrPlaceholder(anim.spriteSheetKey) {
            PlaceholderSpriteFactory.generate(anim, character.paletteHash)
        }
    }

    val crowdUnits = remember(selectedFormation) {
        CrowdModule.build(
            count = 48,
            formation = selectedFormation,
            wave = CrowdModule.Wave(0f, 0f, startMs = 200L, speedPxPerSecond = 85f),
            reaction = CrowdModule.Reaction.THROWN,
            seed = 77L
        )
    }

    LaunchedEffect(playing, selectedState, speed) {
        if (!playing) return@LaunchedEffect
        while (true) {
            val dur = anim.frameDurationsMs[frameIndex.coerceIn(0, anim.frameCount - 1)]
            val wait = (dur / speed.coerceAtLeast(0.15f)).toLong().coerceAtLeast(16L)
            delay(wait)
            frameIndex = (frameIndex + 1) % anim.frameCount.coerceAtLeast(1)
            waveElapsedMs = (waveElapsedMs + wait.toInt()) % 2200
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1018))
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_lab_back")
            ) {
                Text("<", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "VFX LAB · ${character.provisionalName}",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { darkBackground = !darkBackground },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_lab_bg")
            ) {
                Text(if (darkBackground) "DARK" else "LIGHT", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(if (darkBackground) Color(0xFF141824) else Color(0xFFE6EAF2), RoundedCornerShape(14.dp))
        ) {
            PixelStage { scale ->
                val centerX = 160
                val centerY = 122
                val destX = centerX - anim.pivot.x
                val destY = centerY - anim.pivot.y

                drawSpriteFrame(
                    sheet = sheet,
                    frameIndex = frameIndex % anim.frameCount.coerceAtLeast(1),
                    columns = anim.columns,
                    rowOffset = anim.rowOffset,
                    frameW = anim.frameWidth,
                    frameH = anim.frameHeight,
                    destXLogical = destX,
                    destYLogical = destY,
                    scale = scale
                )

                val armory = ArmoryPaths.stroke(
                    path = ArmoryPaths.Line(ArmoryPaths.Point(168f, 96f), ArmoryPaths.Point(272f, 76f)),
                    samples = 14,
                    frameIndex = frameIndex,
                    seed = character.id.hashCode().toLong(),
                    breakup = 0.25f
                )
                armory.forEach { pt ->
                    if (!pt.visible) return@forEach
                    val col = when (pt.tier) {
                        0 -> Color.White
                        1 -> Color(world.paletteAccent or 0xFF000000.toInt())
                        else -> Color(world.paletteSecondary or 0xFF000000.toInt())
                    }
                    drawRect(col, Offset(pt.x * scale, pt.y * scale), Size(scale, scale))
                }

                if (showCrowd) {
                    crowdUnits.forEach { u ->
                        val hit = waveElapsedMs >= u.hitAtMs
                        val cx = 64f + u.x
                        val cy = 112f + u.y
                        drawRect(
                            color = if (hit) Color(0xFFFF6B6B) else Color(0xFF7AE2FF),
                            topLeft = Offset(cx * scale, cy * scale),
                            size = Size(2 * scale, 2 * scale)
                        )
                    }
                }

                if (showPivot) {
                    drawRect(Color.Red, Offset((centerX - 1) * scale, (centerY - 1) * scale), Size(2 * scale, 2 * scale))
                    val hitNow = frameIndex in anim.hitFrames
                    if (hitNow) {
                        drawRect(Color(0xFFFFD166), Offset((centerX - 8) * scale, (centerY - 22) * scale), Size(16 * scale, 1 * scale))
                    }
                }
            }
            Text(
                text = "${selectedState.name} F${frameIndex + 1}/${anim.frameCount} (${anim.nominalFps}fps) · ${anim.availability.name}",
                color = if (darkBackground) Color.White else Color.Black,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CharacterDefinition.CoreStates.forEach { st ->
                FilterChip(
                    selected = st == selectedState,
                    onClick = {
                        selectedState = st
                        frameIndex = 0
                    },
                    label = { Text(st.name, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                    modifier = Modifier.testTag("chip_lab_state_${st.name.lowercase()}")
                )
            }
        }

        Surface(
            color = Color(0xFF171A26),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Frame Scrubber (${frameIndex + 1}/${anim.frameCount})", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Slider(
                    value = frameIndex.toFloat(),
                    onValueChange = {
                        playing = false
                        frameIndex = it.toInt().coerceIn(0, (anim.frameCount - 1).coerceAtLeast(0))
                    },
                    valueRange = 0f..(anim.frameCount - 1).coerceAtLeast(1).toFloat(),
                    modifier = Modifier.testTag("slider_lab_frame")
                )

                Text("Speed ${"%.2f".format(speed)}x", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Slider(
                    value = speed,
                    onValueChange = { speed = InteractionPatterns.snappedSlider(it, 0.25f, 2f, 7) },
                    valueRange = 0.25f..2f,
                    modifier = Modifier.testTag("slider_lab_speed")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { playing = !playing },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7AE2FF), contentColor = Color(0xFF0E1018)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_lab_play_pause")
                    ) {
                        Text(if (playing) "PAUSE" else "PLAY", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showPivot = !showPivot },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_lab_pivot")
                    ) {
                        Text(if (showPivot) "PIVOT ON" else "PIVOT OFF", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { showCrowd = !showCrowd },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_lab_crowd")
                    ) {
                        Text(if (showCrowd) "CROWD ON" else "CROWD OFF", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }

                if (showCrowd) {
                    val killed = CrowdModule.killedAt(crowdUnits, waveElapsedMs.toLong())
                    Text(
                        text = "Crowd Wave (${selectedFormation.name}): $killed/${crowdUnits.size} hit @ ${waveElapsedMs}ms",
                        color = Color(0xFFFFD166),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CrowdModule.Formation.entries.forEach { form ->
                            FilterChip(
                                selected = form == selectedFormation,
                                onClick = {
                                    selectedFormation = form
                                    waveElapsedMs = 0
                                },
                                label = { Text(form.name, fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QualityMode.entries.forEach { mode ->
                        FilterChip(
                            selected = quality.mode == mode,
                            onClick = { governor.forceMode(mode) },
                            label = { Text(mode.name, fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
