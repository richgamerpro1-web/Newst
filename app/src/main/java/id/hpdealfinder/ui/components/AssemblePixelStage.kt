package id.hpdealfinder.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.AtlasBundle
import id.hpdealfinder.pixelengine.engine.AtlasLoader
import id.hpdealfinder.pixelengine.engine.CharacterAnimState
import id.hpdealfinder.pixelengine.engine.SceneClock
import id.hpdealfinder.pixelengine.engine.SpriteScene
import id.hpdealfinder.pixelworlds.content.vfx.Effects
import id.hpdealfinder.pixelworlds.core.renderer.dither.BayerDither
import id.hpdealfinder.pixelworlds.core.vfx.ParticlePool
import id.hpdealfinder.pixelworlds.core.vfx.ParticleSystem
import id.hpdealfinder.ui.motion.rememberReduceMotion
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Overlay stage animasi pixel-art 13 karakter asli (assets/atlas/char_01..char_13.png)
 * menggunakan PixelEngine (AtlasLoader + SceneClock + SpriteScene nearest-neighbor)
 * plus Bayer-dithered Pixel VFX particle burst saat ATTACK / ULTIMATE.
 *
 * Interaktif: tap hero (serang -> spesial, 5 tap cepat = ultimate; 5 tap ke Hulk membuat semua hero menyerang)
 * tanpa menghalangi scroll feed di bawahnya, dan [controller] meneruskan kejadian feed (scroll cepat, simpan,
 * item baru, ganti tab, sinkronisasi) sebagai reaksi hero. Ultimate otomatis dimainkan oleh hero hari ini.
 */
@Composable
fun AssemblePixelStageOverlay(
    showUltimateDebug: Boolean,
    onDismissUltimateDebug: () -> Unit,
    onOpenPixelWorlds: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    controller: HeroStageController? = null,
) {
    val context = LocalContext.current
    val characters = remember { CharacterCatalog.characters }
    val states = remember(characters) { characters.map { CharacterAnimState(it) } }
    val ultimateIndex = remember(characters.size) {
        val now = System.currentTimeMillis()
        HeroStageMath.heroOfDay(
            HeroStageMath.localEpochDay(now, TimeZone.getDefault().getOffset(now)),
            characters.size
        )
    }
    val ultHeroName = remember(ultimateIndex) { characters[ultimateIndex].name }
    val particleSystem = remember { ParticleSystem(ParticlePool(96)) }

    var bundle by remember { mutableStateOf<AtlasBundle?>(null) }
    var problems by remember { mutableStateOf<List<String>>(emptyList()) }
    var particleFrameTick by remember { mutableIntStateOf(0) }

    // ---- Reaksi hero: animasi + percikan VFX di atas hero itu.
    val react: (Int, AnimType) -> Unit = remember(states, particleSystem) {
        { i, type ->
            states.getOrNull(i)?.let { st ->
                st.play(type, force = true)
                val suffix = if (type == AnimType.ULTIMATE) "ultimate" else "touch"
                val fxId = Effects.byId("vfx_world_${(i + 1).toString().padStart(2, '0')}_$suffix")
                if (fxId != null) {
                    val lx = 36f + (i.toFloat() / (states.size - 1).coerceAtLeast(1)) * 248f
                    particleSystem.spawn(fxId, lx, if (type == AnimType.ULTIMATE) 118f else 126f, "LOW")
                }
            }
        }
    }
    val comboCount = remember(states.size) { IntArray(states.size) }
    val comboAt = remember(states.size) { LongArray(states.size) }
    val onHeroTap: (Offset, IntSize) -> Boolean = remember(states, react) {
        { pos, bounds ->
            if (bundle?.isUsable != true) {
                false
            } else {
                val t = HeroStageMath.transform(
                    bounds.width.toFloat(), bounds.height.toFloat(),
                    CharacterCatalog.SCENE.width, CharacterCatalog.SCENE.height
                )
                val cx = FloatArray(states.size) { (states[it].def.anchor.x + states[it].travel.x).toFloat() }
                val cy = FloatArray(states.size) {
                    HeroStageMath.bodyCenterY(states[it].def.anchor.y, states[it].travel.y, states[it].def.idle.pivot.y < 0.7f)
                }
                val i = HeroStageMath.pickHero(HeroStageMath.toSceneX(pos.x, t), HeroStageMath.toSceneY(pos.y, t), cx, cy)
                if (i < 0) {
                    false
                } else {
                    val now = SystemClock.uptimeMillis()
                    if (now - comboAt[i] > HeroStageMath.TAP_COMBO_WINDOW_MS) comboCount[i] = 0
                    comboCount[i]++
                    comboAt[i] = now
                    val action = HeroStageMath.tapAction(comboCount[i])
                    react(i, action)
                    if (action == AnimType.ULTIMATE) {
                        comboCount[i] = 0
                        // Easter egg: 5 tap ke Hulk -> semua hero ikut menyerang.
                        if (states[i].def.id == HeroStageMath.ID_HULK) {
                            for (j in states.indices) if (j != i) react(j, AnimType.ATTACK)
                        }
                    }
                    true
                }
            }
        }
    }

    // ---- Kejadian feed -> reaksi hero (mati bila "Hapus animasi" aktif).
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current.density
    if (controller != null && !reduceMotion) {
        LaunchedEffect(controller, states) {
            val flyers = states.indices.filter { states[it].def.idle.pivot.y < 0.7f }
            var lastFlyMs = 0L
            controller.events.collect { event ->
                when (event) {
                    is HeroStageEvent.FastScroll -> {
                        val now = SystemClock.uptimeMillis()
                        if (HeroStageMath.isFastScroll(event.velocityPxPerS, density) &&
                            now - lastFlyMs > HeroStageMath.REACTION_COOLDOWN_MS
                        ) {
                            lastFlyMs = now
                            flyers.forEach { states[it].play(AnimType.MOVEMENT, force = true) }
                        }
                    }
                    HeroStageEvent.PromoSaved -> react(HeroStageMath.ID_CAPTAIN_AMERICA - 1, AnimType.SPECIAL)
                    is HeroStageEvent.NewItems -> {
                        react(HeroStageMath.ID_VISION - 1, AnimType.SPECIAL)
                        if (event.count >= 5) react(HeroStageMath.ID_SPIDER_MAN - 1, AnimType.SPECIAL)
                    }
                    is HeroStageEvent.TabChanged -> react(HeroStageMath.tabHeroId(event.tabName) - 1, AnimType.SPECIAL)
                    HeroStageEvent.SyncStarted -> react(HeroStageMath.ID_THOR - 1, AnimType.ATTACK)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val loaded = AtlasLoader.loadAll(context, CharacterCatalog.atlasKeys)
        bundle = loaded
        problems = AtlasLoader.validate(loaded.atlases, characters) +
            loaded.missing.map { "Atlas hilang: assets/atlas/$it.png" }
    }

    var elapsedMs by remember { mutableFloatStateOf(0f) }
    val nextActionAtMs = remember(states.size) {
        FloatArray(states.size) { idx -> 750f + (idx * 380f) }
    }
    val actionCounters = remember(states.size) { IntArray(states.size) { it } }
    var nextUltAtMs by remember { mutableFloatStateOf(950f) }

    SceneClock(
        states = states,
        running = bundle?.isUsable == true,
        targetFps = 20,
    ) { dtMs ->
        elapsedMs += dtMs
        val hadActiveParticles = particleSystem.pool.active > 0
        if (hadActiveParticles) {
            particleSystem.tick(dtMs.roundToInt().coerceIn(1, 50))
        }

        if (elapsedMs >= nextUltAtMs) {
            states.getOrNull(ultimateIndex)?.let { ultState ->
                ultState.play(AnimType.ULTIMATE, force = true)
                val fxId = Effects.byId("vfx_world_${(ultimateIndex + 1).toString().padStart(2, '0')}_ultimate")
                if (fxId != null) {
                    val lx = 40f + (ultimateIndex.toFloat() / (states.size - 1).coerceAtLeast(1)) * 240f
                    particleSystem.spawn(fxId, lx, 118f, "LOW")
                }
            }
            nextUltAtMs = elapsedMs + 7600f
        }

        for (i in states.indices) {
            val state = states[i]
            if (state.current.type == AnimType.ULTIMATE) continue
            if (elapsedMs >= nextActionAtMs[i]) {
                if (state.current.type == AnimType.IDLE) {
                    val step = ++actionCounters[i]
                    val pick = when ((uHash(i * 41 + 7, step)) % 5) {
                        0, 1 -> AnimType.MOVEMENT
                        2, 3 -> AnimType.ATTACK
                        else -> AnimType.SPECIAL
                    }
                    state.play(pick, force = true)
                    if (pick == AnimType.ATTACK || pick == AnimType.SPECIAL) {
                        val fxId = Effects.byId("vfx_world_${(i + 1).toString().padStart(2, '0')}_touch")
                        if (fxId != null) {
                            val lx = 36f + (i.toFloat() / (states.size - 1).coerceAtLeast(1)) * 248f
                            particleSystem.spawn(fxId, lx, 126f, "LOW")
                        }
                    }
                }
                val cooldown = 1550f + (uHash(i * 19, actionCounters[i]) % 1650)
                nextActionAtMs[i] = elapsedMs + cooldown
            }
        }

        if (hadActiveParticles || particleSystem.pool.active > 0) {
            particleFrameTick++
        }
    }

    val backdropBrush = remember {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.20f to Color(0x66090C12),
            0.60f to Color(0x9E090C12),
            1f to Color(0xC2090C12),
        )
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(backdropBrush)
            .heroTapPassThrough(onHeroTap)
            .testTag("assemble_pixel_stage_overlay"),
    ) {
        val current = bundle
        if (current != null && current.isUsable) {
            SpriteScene(
                states = states,
                atlases = current.atlases,
                sceneSize = CharacterCatalog.SCENE,
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .testTag("assemble_pixel_stage_canvas"),
                showAnchors = false,
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                @Suppress("UNUSED_EXPRESSION")
                particleFrameTick
                if (particleSystem.pool.active == 0) return@Canvas
                val sx = size.width / 320f
                val sy = size.height / 180f
                val scale = minOf(sx, sy).coerceAtLeast(1f)
                particleSystem.pool.forEachActive { p ->
                    val life = 1f - p.ageMs.toFloat() / p.lifeMs.coerceAtLeast(1)
                    if (life <= 0f) return@forEachActive
                    val px = p.x.roundToInt()
                    val py = p.y.roundToInt()
                    val alpha = BayerDither.hardAlpha(life, 4, px, py)
                    if (alpha > 0f) {
                        drawRect(
                            color = Color(p.color).copy(alpha = alpha),
                            topLeft = Offset(px * sx, py * sy),
                            size = Size(p.size * scale, p.size * scale)
                        )
                    }
                }
            }
        }

        if (problems.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .background(Color(0xCC2A0E12), RoundedCornerShape(6.dp))
                    .padding(6.dp),
            ) {
                Text(
                    text = "${problems.size} masalah aset:",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                problems.take(3).forEach { err ->
                    Text(
                        text = "• $err",
                        color = Color(0xFFFFB4B4),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        if (showUltimateDebug) {
            Text(
                text = "Hero hari ini: $ultHeroName",
                color = Color(0xFFF3F6FC),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 8.dp, top = 6.dp)
                    .background(Color(0x990A0D14), RoundedCornerShape(4.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissUltimateDebug,
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("assemble_ult_debug_label"),
            )
        }

        if (onOpenPixelWorlds != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenPixelWorlds)
                    .padding(end = 8.dp, top = 4.dp)
                    .testTag("btn_open_pixel_worlds")
            ) {
                Text(
                    text = "Pixel Worlds >",
                    color = Color(0xFF7AE2FF),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color(0xCC0A0D14), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun uHash(a: Int, b: Int): Int {
    var h = a * 0x27D4EB2D xor (b + 0x9E3779B9.toInt())
    h = h xor (h ushr 15); h *= 0x2C1B3C6D
    h = h xor (h ushr 12); h *= 0x297A2D39
    h = h xor (h ushr 15)
    return h and 0x7FFFFFFF
}
