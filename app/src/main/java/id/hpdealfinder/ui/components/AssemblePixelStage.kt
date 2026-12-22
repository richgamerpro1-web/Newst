package id.hpdealfinder.ui.components

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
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
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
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
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Overlay stage animasi pixel-art 13 karakter asli (assets/atlas/char_01..char_13.png)
 * menggunakan PixelEngine (AtlasLoader + SceneClock + SpriteScene nearest-neighbor)
 * plus Bayer-dithered Pixel VFX particle burst saat ATTACK / ULTIMATE.
 *
 * Interaktif (lihat HeroStageMath):
 * - tap hero: serang -> spesial, 5 tap cepat = ultimate; 5 tap ke Hulk membuat semua hero menyerang;
 * - tahan lalu seret: hero terangkat dan bisa dilempar (gravitasi, memantul, mendarat, jalan pulang;
 *   hero melayang ditarik pegas kembali);
 * - sesekali dua hero beraksi berurutan (duet);
 * - [controller] meneruskan kejadian feed (scroll cepat, simpan, item baru, ganti tab, sinkronisasi);
 * - malam: panggung redup & hero santai; hemat baterai: 10 fps tanpa ultimate/duet otomatis.
 * Sentuhan tetap sampai ke feed di bawahnya. Ultimate otomatis dimainkan oleh hero hari ini.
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

    // Kondisi HP, dibaca saat panggung mulai lalu tiap menit dari tick.
    var night by remember { mutableStateOf(false) }
    var saver by remember { mutableStateOf(false) }

    // Angkat & lempar: posisi tambahan tiap hero (px scene) yang digambar SpriteScene.
    val throws = remember(states.size) { Array(states.size) { HeroStageMath.Throw() } }
    val offsets = remember(states.size) {
        mutableStateListOf<IntOffset>().apply { repeat(states.size) { add(IntOffset.Zero) } }
    }
    val floating = remember(states) { BooleanArray(states.size) { states[it].def.idle.pivot.y < 0.7f } }
    val memory = remember(states.size) { StageMemory(states.size) }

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

    fun setOffset(i: Int, x: Float, y: Float) {
        val o = IntOffset(x.roundToInt(), y.roundToInt())
        if (offsets[i] != o) offsets[i] = o
    }

    // ---- Sentuhan: tap, angkat, seret, lempar (Black Widow juga bisa dibawa ke kartu feed).
    val touchHandler = remember(states, react, controller) {
        object : HeroStageTouchHandler {
            private fun sceneOf(bounds: IntSize) = HeroStageMath.transform(
                bounds.width.toFloat(), bounds.height.toFloat(),
                CharacterCatalog.SCENE.width, CharacterCatalog.SCENE.height
            )

            private fun centerX(i: Int): Float = states[i].def.anchor.x + states[i].travel.x + throws[i].x

            private fun centerY(i: Int): Float =
                HeroStageMath.bodyCenterY(states[i].def.anchor.y, states[i].travel.y, floating[i]) + throws[i].y

            private fun heroAt(position: Offset, bounds: IntSize): Int {
                if (bundle?.isUsable != true) return -1
                val t = sceneOf(bounds)
                val cx = FloatArray(states.size) { centerX(it) }
                val cy = FloatArray(states.size) { centerY(it) }
                return HeroStageMath.pickHero(HeroStageMath.toSceneX(position.x, t), HeroStageMath.toSceneY(position.y, t), cx, cy)
            }

            override fun tap(position: Offset, bounds: IntSize): Boolean {
                val i = heroAt(position, bounds)
                if (i < 0) return false
                val now = SystemClock.uptimeMillis()
                if (now - memory.comboAt[i] > HeroStageMath.TAP_COMBO_WINDOW_MS) memory.comboCount[i] = 0
                memory.comboCount[i]++
                memory.comboAt[i] = now
                val action = HeroStageMath.tapAction(memory.comboCount[i])
                react(i, action)
                if (action == AnimType.ULTIMATE) {
                    memory.comboCount[i] = 0
                    // Easter egg: 5 tap ke Hulk -> semua hero ikut menyerang.
                    if (states[i].def.id == HeroStageMath.ID_HULK) {
                        for (j in states.indices) if (j != i) react(j, AnimType.ATTACK)
                    }
                }
                return true
            }

            override fun pickUp(position: Offset, bounds: IntSize): Boolean {
                if (memory.held >= 0) return false
                val i = heroAt(position, bounds)
                if (i < 0) return false
                val t = sceneOf(bounds)
                memory.held = i
                memory.grabDX = centerX(i) - HeroStageMath.toSceneX(position.x, t)
                memory.grabDY = centerY(i) - HeroStageMath.toSceneY(position.y, t)
                throws[i] = throws[i].copy(vx = 0f, vy = 0f, phase = HeroStageMath.ThrowPhase.HELD, bounces = 0)
                // Diam (tanpa travel animasi) supaya hero tetap tepat di bawah jari.
                states[i].play(AnimType.IDLE, force = true)
                return true
            }

            override fun drag(position: Offset, bounds: IntSize) {
                val i = memory.held
                if (i < 0) return
                val c = controller
                if (c != null && HeroStageMath.canLeaveStage(states[i].def.id) && HeroStageMath.isCarriedOut(position.y)) {
                    // Black Widow dibawa keluar panggung: HeroCarryLayer menggambarnya di bawah jari.
                    c.carry = memory.stageRoot + position
                    val hideY = -(states[i].def.anchor.y + 120).toFloat()
                    throws[i] = throws[i].copy(y = hideY)
                    setOffset(i, throws[i].x, hideY)
                    return
                }
                if (c?.carry != null) c.carry = null
                val t = sceneOf(bounds)
                val anchor = states[i].def.anchor
                val homeY = HeroStageMath.bodyCenterY(anchor.y, 0, floating[i])
                val wantX = HeroStageMath.toSceneX(position.x, t) + memory.grabDX - anchor.x
                val wantY = HeroStageMath.toSceneY(position.y, t) + memory.grabDY - homeY
                val (x, y) = HeroStageMath.clampHeld(
                    wantX, wantY, anchor.x, anchor.y, floating[i],
                    CharacterCatalog.SCENE.width, CharacterCatalog.SCENE.height
                )
                throws[i] = throws[i].copy(x = x, y = y)
                setOffset(i, x, y)
            }

            override fun release(velocityPxPerMs: Offset, bounds: IntSize) {
                val i = memory.held
                if (i < 0) return
                val c = controller
                val carried = c?.carry
                if (c != null && carried != null) {
                    // Dilepas di luar panggung: pindai kartu di bawah jari (bila ada), lalu Widow kembali.
                    c.carry = null
                    c.cards.hit(carried)?.let { (id, rect) -> c.requestScan(id, rect) }
                    val top = 10f - states[i].def.anchor.y
                    throws[i] = HeroStageMath.Throw(x = throws[i].x, y = top, phase = HeroStageMath.ThrowPhase.AIR)
                    setOffset(i, throws[i].x, top)
                    react(i, AnimType.SPECIAL)
                    memory.held = -1
                    return
                }
                val t = sceneOf(bounds)
                throws[i] = throws[i].copy(
                    vx = HeroStageMath.releaseVelocity(velocityPxPerMs.x, t.scale),
                    vy = HeroStageMath.releaseVelocity(velocityPxPerMs.y, t.scale),
                    phase = HeroStageMath.ThrowPhase.AIR,
                    bounces = 0
                )
                memory.held = -1
            }
        }
    }

    // ---- Kejadian feed -> reaksi hero (mati bila "Hapus animasi" aktif).
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current.density
    if (controller != null && !reduceMotion) {
        LaunchedEffect(controller, states) {
            val flyers = states.indices.filter { floating[it] }
            var lastFlyMs = 0L
            controller.events.collect { event ->
                when (event) {
                    is HeroStageEvent.FastScroll -> {
                        val now = SystemClock.uptimeMillis()
                        if (HeroStageMath.isFastScroll(event.velocityPxPerS, density) &&
                            now - lastFlyMs > HeroStageMath.REACTION_COOLDOWN_MS
                        ) {
                            lastFlyMs = now
                            flyers.filter { throws[it].phase == HeroStageMath.ThrowPhase.HOME }
                                .forEach { states[it].play(AnimType.MOVEMENT, force = true) }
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
        running = bundle?.isUsable == true && !LocalAmbientPaused.current,
        targetFps = if (saver) HeroStageMath.FPS_SAVER else HeroStageMath.FPS_NORMAL,
    ) { dtMs ->
        elapsedMs += dtMs
        val hadActiveParticles = particleSystem.pool.active > 0
        if (hadActiveParticles) {
            particleSystem.tick(dtMs.roundToInt().coerceIn(1, 50))
        }

        // Kondisi HP: saat mulai, lalu tiap menit.
        memory.sinceConditionsMs += dtMs
        if (memory.sinceConditionsMs >= HeroStageMath.CONDITION_POLL_MS) {
            memory.sinceConditionsMs = 0f
            val (isNight, isSaver) = readStageConditions(context)
            if (night != isNight) night = isNight
            if (saver != isSaver) saver = isSaver
        }
        val quiet = night || saver
        val calm = HeroStageMath.cooldownFactor(night, saver)

        // Fisika hero yang dilempar.
        for (i in states.indices) {
            val th = throws[i]
            if (th.phase == HeroStageMath.ThrowPhase.HOME || th.phase == HeroStageMath.ThrowPhase.HELD) continue
            val anchor = states[i].def.anchor
            val step = HeroStageMath.stepThrow(
                th, dtMs, floating[i], anchor.x, anchor.y,
                CharacterCatalog.SCENE.width, CharacterCatalog.SCENE.height
            )
            throws[i] = step.state
            setOffset(i, step.state.x, step.state.y)
            if (step.landed) {
                react(i, AnimType.ATTACK)
            } else if (step.state.phase == HeroStageMath.ThrowPhase.RETURN && states[i].current.type == AnimType.IDLE) {
                states[i].play(AnimType.MOVEMENT, force = true)
            }
        }

        // Ultimate otomatis oleh hero hari ini (tidak saat hemat baterai; malam lebih jarang).
        if (elapsedMs >= nextUltAtMs) {
            if (!saver && throws[ultimateIndex].phase == HeroStageMath.ThrowPhase.HOME) {
                states.getOrNull(ultimateIndex)?.let { ultState ->
                    ultState.play(AnimType.ULTIMATE, force = true)
                    val fxId = Effects.byId("vfx_world_${(ultimateIndex + 1).toString().padStart(2, '0')}_ultimate")
                    if (fxId != null) {
                        val lx = 40f + (ultimateIndex.toFloat() / (states.size - 1).coerceAtLeast(1)) * 240f
                        particleSystem.spawn(fxId, lx, 118f, "LOW")
                    }
                }
            }
            nextUltAtMs = elapsedMs + 7600f * calm
        }

        // Duet: dua hero beraksi berurutan (tidak saat malam / hemat baterai).
        if (!quiet && elapsedMs >= memory.nextDuetAtMs) {
            val duet = HeroStageMath.duetAt(memory.duetCount)
            val lead = duet.leadId - 1
            val partner = duet.partnerId - 1
            val free = listOf(lead, partner).all {
                throws[it].phase == HeroStageMath.ThrowPhase.HOME && states[it].current.type == AnimType.IDLE
            }
            if (free) {
                react(lead, duet.leadAnim)
                memory.pendingPartner = partner
                memory.pendingAnim = duet.partnerAnim
                memory.pendingAtMs = elapsedMs + duet.delayMs
            }
            memory.duetCount++
            memory.nextDuetAtMs = elapsedMs + HeroStageMath.duetGapMs(memory.duetCount)
        }
        val pending = memory.pendingPartner
        if (pending >= 0 && elapsedMs >= memory.pendingAtMs) {
            if (throws[pending].phase == HeroStageMath.ThrowPhase.HOME) react(pending, memory.pendingAnim)
            memory.pendingPartner = -1
        }

        for (i in states.indices) {
            val state = states[i]
            if (state.current.type == AnimType.ULTIMATE) continue
            if (throws[i].phase != HeroStageMath.ThrowPhase.HOME) continue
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
                val cooldown = (1550f + (uHash(i * 19, actionCounters[i]) % 1650)) * calm
                nextActionAtMs[i] = elapsedMs + cooldown
            }
        }

        if (hadActiveParticles || particleSystem.pool.active > 0) {
            particleFrameTick++
        }
    }

    // Panggung melebur ke latar aplikasi (terang maupun gelap), bukan pita abu-abu.
    val stageColor = MaterialTheme.colorScheme.background
    val backdropBrush = remember(stageColor) {
        Brush.verticalGradient(
            0f to stageColor.copy(alpha = 0f),
            0.22f to stageColor.copy(alpha = 0.72f),
            0.60f to stageColor.copy(alpha = 0.90f),
            1f to stageColor.copy(alpha = 0.96f),
        )
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(backdropBrush)
            .heroStageTouch(touchHandler)
            .onGloballyPositioned { memory.stageRoot = it.positionInRoot() }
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
                    // Layer sendiri: frame hero tidak merekam ulang header & tombol kaca.
                    .graphicsLayer()
                    .testTag("assemble_pixel_stage_canvas"),
                showAnchors = false,
                extraOffsetOf = { id -> offsets.getOrElse(id - 1) { IntOffset.Zero } },
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer()
            ) {
                // Malam: lapisan biru gelap tipis di atas hero.
                if (night) drawRect(color = Color(0x3D000A1E))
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
            val mode = when {
                saver -> " · hemat baterai"
                night -> " · malam, hero santai"
                else -> ""
            }
            Text(
                text = "Hero hari ini: $ultHeroName$mode",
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

/** Memori sentuhan & jadwal panggung (bukan state Compose: hanya dibaca/ditulis di sentuhan dan tick). */
private class StageMemory(count: Int) {
    var stageRoot = Offset.Zero
    var held = -1
    var grabDX = 0f
    var grabDY = 0f
    val comboCount = IntArray(count)
    val comboAt = LongArray(count)
    var sinceConditionsMs = HeroStageMath.CONDITION_POLL_MS
    var nextDuetAtMs = HeroStageMath.FIRST_DUET_MS.toFloat()
    var duetCount = 0
    var pendingPartner = -1
    var pendingAnim = AnimType.IDLE
    var pendingAtMs = 0f
}

/** (malam, hemat baterai) dari jam lokal, baterai, dan mode hemat daya Android. */
private fun readStageConditions(context: Context): Pair<Boolean, Boolean> {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val level = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
    val charging = battery?.isCharging ?: true
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val powerSave = power?.isPowerSaveMode ?: false
    return HeroStageMath.isNight(hour) to HeroStageMath.batterySaver(level, charging, powerSave)
}

private fun uHash(a: Int, b: Int): Int {
    var h = a * 0x27D4EB2D xor (b + 0x9E3779B9.toInt())
    h = h xor (h ushr 15); h *= 0x2C1B3C6D
    h = h xor (h ushr 12); h *= 0x297A2D39
    h = h xor (h ushr 15)
    return h and 0x7FFFFFFF
}
