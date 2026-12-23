package id.hpdealfinder.ui.components.desktop

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.hpdealfinder.pixelengine.data.AtlasLayout
import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.AtlasLoader
import id.hpdealfinder.pixelengine.engine.SceneClock
import id.hpdealfinder.pixelworlds.core.renderer.dither.BayerDither
import id.hpdealfinder.ui.components.HeroSpot
import id.hpdealfinder.ui.components.HeroStageController
import id.hpdealfinder.ui.components.HeroStageEvent
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.heroSpot
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import id.hpdealfinder.ui.motion.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/** Gambar yang dipakai panggung, dimuat sekali di latar belakang. */
internal class HeroSprites(val atlas: Map<String, ImageBitmap>, val strips: Map<Int, ImageBitmap>)

private suspend fun loadHeroSprites(context: Context): HeroSprites? {
    val bundle = AtlasLoader.loadAll(context, CharacterCatalog.atlasKeys)
    val problems = AtlasLoader.validate(bundle.atlases, CharacterCatalog.characters)
    if (problems.isNotEmpty()) Log.e("DesktopHeroStage", "Masalah atlas hero: ${problems.joinToString("; ")}")
    if (!bundle.isUsable) return null
    val strips = withContext(Dispatchers.IO) {
        DesktopHeroLooks.strips.associate { it.res to ImageBitmap.imageResource(context.resources, it.res) }
    }
    return HeroSprites(bundle.atlases, strips)
}

/**
 * Hero pixel sebagai "desktop pet" di atas aplikasi: lapisan bening seukuran layar tanpa latar apa pun.
 * Hero berjalan di tepi atas bar bawah yang asli, meloncat ke tombol, terbang keliling layar, dan bisa diangkat lalu
 * dijatuhkan ke ikon atau kartu. Sentuhannya dibaca oleh [id.hpdealfinder.ui.components.heroStageTouch] di wadah
 * terluar; lapisan ini sendiri tidak menangkap sentuhan apa pun selain tombol toolbarnya.
 *
 * [dockPadding] = letak tombol toolbar hero dari pojok kiri bawah. [active] = false saat ada layar lain di atasnya.
 */
@Composable
fun DesktopHeroStage(
    controller: HeroStageController,
    hasBottomBar: Boolean,
    dockPadding: PaddingValues,
    onOpenPixelWorlds: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val store = remember(context) { HeroDesktopStore(context.applicationContext) }
    val prefs by store.prefs.collectAsStateWithLifecycle(initialValue = null)
    val mode = prefs?.mode ?: if (reduceMotion) DesktopMode.REST else DesktopMode.AUTO
    val crowd = prefs?.crowd ?: 0
    val visible = active && !LocalAmbientPaused.current

    val engine = remember(controller) {
        val now = System.currentTimeMillis()
        val day = HeroStageMath.localEpochDay(now, TimeZone.getDefault().getOffset(now))
        HeroStageEngine(controller, HeroStageMath.heroOfDay(day, CharacterCatalog.characters.size), seed = now.toInt())
    }
    var sprites by remember { mutableStateOf<HeroSprites?>(null) }
    var phone by remember { mutableStateOf(PhoneCondition()) }
    var dockOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { sprites = loadHeroSprites(context) }
    LaunchedEffect(Unit) {
        while (isActive) {
            phone = readPhoneCondition(context)
            delay(HeroStageMath.CONDITION_POLL_MS)
        }
    }
    SideEffect {
        engine.density = density
        engine.hasBottomBar = hasBottomBar
        engine.onPickedUp = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
        engine.menuOpen = dockOpen
        engine.onCloseMenu = { dockOpen = false }
        engine.world.mode = mode
        engine.world.quiet = phone.night || phone.saver
        engine.world.setRoster(crowd)
    }

    SceneClock(
        states = engine.states,
        running = visible && sprites != null && crowd > 0,
        targetFps = if (phone.saver) HeroStageMath.FPS_SAVER else HeroStageMath.FPS_NORMAL,
        onTick = engine::tick,
    )
    if (!reduceMotion) FeedReactions(controller, engine, density)
    if (visible) {
        DisposableEffect(controller, engine) {
            controller.touch = engine
            onDispose { controller.touch = null }
        }
    }
    BackHandler(enabled = dockOpen) { dockOpen = false }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned {
                engine.root = it.positionInRoot()
                engine.size = it.size
            }
            .testTag("desktop_hero_stage")
    ) {
        val images = sprites
        if (images != null && crowd > 0) {
            // Jalur bawah: hanya bagian layar ini yang digambar ulang selama hero berjalan di bar.
            Canvas(
                Modifier
                    .layout { measurable, constraints ->
                        val band = engine.band
                        val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, band.height.coerceAtLeast(0)))
                        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, band.top) }
                    }
                    .clipToBounds()
                    .graphicsLayer()
                    .testTag("hero_lane")
            ) {
                @Suppress("UNUSED_EXPRESSION")
                engine.laneTick
                translate(top = -engine.band.top.toFloat()) { drawHeroes(engine, images, sky = false) }
            }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer()
                    .testTag("hero_sky")
            ) {
                @Suppress("UNUSED_EXPRESSION")
                engine.skyTick
                drawHeroes(engine, images, sky = true)
                drawWidowScan(engine, controller)
            }
            HeroSpeechBubble(engine.speech, HeroStageMath.FORESEE_LINE)
        }
        HeroDock(
            state = HeroDockState(
                heroId = engine.states[engine.heroOfDay].def.id,
                heroName = engine.states[engine.heroOfDay].def.name,
                note = when {
                    phone.saver -> "Hemat baterai: hero lebih santai"
                    phone.night -> "Malam: hero lebih santai"
                    else -> null
                },
                mode = mode,
                crowd = crowd,
                onMode = { scope.launch { store.setMode(mode.next()) } },
                onCrowd = {
                    val sizes = DesktopHeroWorld.CROWDS
                    scope.launch { store.setCrowd(sizes[(sizes.indexOf(crowd) + 1) % sizes.size]) }
                },
                onAssemble = {
                    dockOpen = false
                    engine.world.assemble()
                },
                onOpenPixelWorlds = {
                    dockOpen = false
                    onOpenPixelWorlds()
                },
            ),
            sprites = sprites,
            open = dockOpen,
            onToggle = { dockOpen = !dockOpen },
            modifier = Modifier.align(Alignment.BottomStart).padding(dockPadding),
            buttonModifier = Modifier.heroSpot(controller, HeroSpot.TOOLS),
            menuModifier = Modifier.heroSpot(controller, HeroSpot.MENU),
        )
    }
}

/** Kejadian di feed membuat hero bereaksi: berlari ke ikon tab, menyorot item baru, ikut melesat saat feed dilempar. */
@Composable
private fun FeedReactions(controller: HeroStageController, engine: HeroStageEngine, density: Float) {
    LaunchedEffect(controller, engine) {
        val world = engine.world
        var lastSwoop = 0L
        fun toIcon(heroId: Int, position: Float) {
            val bar = controller.spots[HeroSpot.BAR]
            val hero = heroId - 1
            if (bar != null) world.sendTo(hero, bar.left + bar.width * position - engine.root.x, AnimType.SPECIAL)
            else world.act(hero, AnimType.SPECIAL)
        }
        controller.events.collect { event ->
            when (event) {
                is HeroStageEvent.FastScroll -> {
                    val now = SystemClock.uptimeMillis()
                    if (HeroStageMath.isFastScroll(event.velocityPxPerS, density) &&
                        now - lastSwoop > HeroStageMath.REACTION_COOLDOWN_MS
                    ) {
                        lastSwoop = now
                        world.swoop()
                    }
                }
                is HeroStageEvent.PromoSaved -> toIcon(HeroStageMath.ID_CAPTAIN_AMERICA, event.position)
                is HeroStageEvent.NewItems -> {
                    world.act(HeroStageMath.ID_VISION - 1, AnimType.SPECIAL)
                    if (event.count >= 5) world.act(HeroStageMath.ID_SPIDER_MAN - 1, AnimType.SPECIAL)
                }
                is HeroStageEvent.TabChanged -> toIcon(HeroStageMath.tabHeroId(event.tabName), event.position)
                HeroStageEvent.SyncStarted -> {
                    world.act(HeroStageMath.ID_THOR - 1, AnimType.ATTACK)
                    world.foresee()
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- gambar

private fun DrawScope.drawHeroes(engine: HeroStageEngine, sprites: HeroSprites, sky: Boolean) {
    val u = engine.world.unit.toInt()
    for (i in engine.order) {
        val pose = engine.poses[i]
        if (pose.inSky == sky) drawHero(pose, engine.states[i].def.idle.atlasKey, engine.world.bodies[i].flyer, sprites, u)
    }
    engine.particles.pool.forEachActive { p ->
        val life = 1f - p.ageMs.toFloat() / p.lifeMs.coerceAtLeast(1)
        if (life <= 0f || engine.inBand(p.y * u) == sky) return@forEachActive
        val px = p.x.roundToInt()
        val py = p.y.roundToInt()
        val alpha = BayerDither.hardAlpha(life, 4, px, py)
        if (alpha > 0f) {
            drawRect(
                color = Color(p.color).copy(alpha = alpha),
                topLeft = Offset((px * u).toFloat(), (py * u).toFloat()),
                size = Size((p.size * u).toFloat(), (p.size * u).toFloat())
            )
        }
    }
}

/** Satu frame, diperbesar dengan kelipatan bulat tanpa penghalusan, sehingga pikselnya persis seperti file aslinya. */
private fun DrawScope.drawHero(pose: HeroPose, atlasKey: String, flyer: Boolean, sprites: HeroSprites, u: Int) {
    val strip = pose.strip
    val image = (if (strip != null) sprites.strips[strip.res] else sprites.atlas[pose.sheet?.atlasKey ?: atlasKey]) ?: return
    val w = pose.width
    val h = pose.height
    val center = Offset(
        pose.x + AtlasLayout.CELL / 2f * u,
        pose.y + (if (flyer) AtlasLayout.CELL / 2f else HeroStageEngine.FOOT_Y - 24f) * u
    )
    withTransform({
        if (pose.turn != 0) rotate(90f * pose.turn, center)
        if (pose.flip) scale(-1f, 1f, center)
    }) {
        drawImage(
            image = image,
            srcOffset = IntOffset(pose.col * w, pose.row * h),
            srcSize = IntSize(w, h),
            dstOffset = IntOffset(pose.x + pose.dx * u, pose.y + pose.dy * u),
            dstSize = IntSize(w * u, h * u),
            filterQuality = FilterQuality.None,
        )
    }
}

private val BiteCyan = Color(0xFF9DFFFA)

/** Bidikan pixel di ujung jari selama Black Widow dibawa, dan denyut di kartu yang dipindainya. */
private fun DrawScope.drawWidowScan(engine: HeroStageEngine, controller: HeroStageController) {
    val b = engine.world.unit
    val finger = engine.finger
    val held = engine.world.held
    if (finger != null && held >= 0 && engine.states[held].def.id == HeroStageMath.ID_BLACK_WIDOW) {
        for (d in 3..6) {
            drawRect(BiteCyan, Offset(finger.x + d * b, finger.y), Size(b, b))
            drawRect(BiteCyan, Offset(finger.x - (d + 1) * b, finger.y), Size(b, b))
            drawRect(BiteCyan, Offset(finger.x, finger.y + d * b), Size(b, b))
            drawRect(BiteCyan, Offset(finger.x, finger.y - (d + 1) * b), Size(b, b))
        }
    }
    val scan = controller.scan ?: return
    val age = (SystemClock.uptimeMillis() - scan.startedAtMs).coerceAtLeast(0L)
    val t = (age.toFloat() / HeroStageMath.SCAN_PULSE_MS).coerceIn(0f, 1f)
    for (ring in 0..1) {
        val grow = (t * 6f + ring * 3f) * b
        drawRect(
            color = BiteCyan.copy(alpha = (1f - t) * (if (ring == 0) 0.95f else 0.5f)),
            topLeft = scan.rect.topLeft - engine.root - Offset(grow, grow),
            size = Size(scan.rect.width + 2 * grow, scan.rect.height + 2 * grow),
            style = Stroke(width = b)
        )
    }
}

// ---------------------------------------------------------------------- kondisi HP

private data class PhoneCondition(val night: Boolean = false, val saver: Boolean = false)

/** Malam dan hemat baterai, dari jam lokal, baterai, dan mode hemat daya Android. */
private fun readPhoneCondition(context: Context): PhoneCondition {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val level = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
    val charging = battery?.isCharging ?: true
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    return PhoneCondition(
        night = HeroStageMath.isNight(hour),
        saver = HeroStageMath.batterySaver(level, charging, power?.isPowerSaveMode ?: false)
    )
}
