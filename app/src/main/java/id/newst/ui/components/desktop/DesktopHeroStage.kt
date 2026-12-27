package id.newst.ui.components.desktop

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.newst.pixelengine.engine.AnimType
import id.newst.pixelengine.engine.SceneClock
import id.newst.pixelworlds.core.renderer.dither.BayerDither
import id.newst.ui.components.HeroCue
import id.newst.ui.components.HeroSpot
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.HeroStageEvent
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.heroSpot
import id.newst.ui.discover.PixelFxId
import id.newst.ui.motion.LocalAmbientPaused
import id.newst.ui.glasmio.LocalGlassAppearance
import id.newst.ui.motion.rememberReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Sheet gerak hero yang tampil, menurut id-nya. */
internal typealias HeroSprites = Map<Int, ActSheet>

/** Hero yang sheet geraknya harus siap: yang dipilih, dan Doctor Strange yang bisa datang sebagai tamu saat refresh. */
private fun heroesToLoad(crowd: Int): Set<Int> {
    val ids = HeroStageMath.HERO_IDS
    val chosen = DesktopHeroWorld.rosterOf(crowd, ids).map { ids[it] }.toSet()
    return if (chosen.isEmpty()) chosen else chosen + HeroStageMath.ID_DOCTOR_STRANGE
}

/**
 * Hero pixel sebagai "desktop pet" di atas aplikasi: lapisan bening seukuran layar tanpa latar apa pun.
 * Hero berjalan di tepi atas bar bawah yang asli, meloncat ke tombol, terbang keliling layar, dan bisa diangkat lalu
 * dijatuhkan ke ikon atau kartu. Sentuhannya dibaca oleh [id.newst.ui.components.heroStageTouch] di wadah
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
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val liteMode = LocalGlassAppearance.current.liteMode
    val store = remember(context) { HeroDesktopStore(context.applicationContext) }
    val prefs by store.prefs.collectAsStateWithLifecycle(initialValue = null, context = Dispatchers.Main.immediate)
    val mode = prefs?.mode ?: if (reduceMotion) DesktopMode.REST else DesktopMode.AUTO
    val crowd = prefs?.crowd ?: 0
    val visible = active && !LocalAmbientPaused.current

    val engine = remember(controller) {
        val now = System.currentTimeMillis()
        val day = HeroStageMath.localEpochDay(now, TimeZone.getDefault().getOffset(now))
        HeroStageEngine(controller, HeroStageMath.heroOfDay(day, HeroStageMath.HERO_IDS.size), seed = now.toInt())
    }
    // Gambar aksi dimuat saat dibutuhkan; yang sedang tampil tidak pernah dilepas.
    val acts = remember(engine) {
        HeroActSheets(
            // Daftar gambarnya hanya disentuh dari thread utama, di mana pun pemuatannya selesai.
            scope = CoroutineScope(scope.coroutineContext + Dispatchers.Main.immediate),
            inUse = { engine.world.bodies.mapNotNullTo(HashSet()) { (it.act ?: it.next)?.sheet } },
            load = { HeroActSheets.load(context.applicationContext, it) },
        ).also { engine.world.library = it }
    }
    val voices = remember(context) { HeroVoices(context.applicationContext, scope) }
    var sprites by remember { mutableStateOf<HeroSprites>(emptyMap()) }
    var phone by remember { mutableStateOf(PhoneCondition()) }
    var dockOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(crowd) {
        val wanted = heroesToLoad(crowd)
        val moves = sprites.filterKeys { it in wanted }.toMutableMap()
        for (id in wanted - moves.keys) moves[id] = HeroMoveSheets.load(context, id)
        // Sesudah pemuatan di latar, coroutine ini belum tentu lanjut di main thread; perubahan layar harus dari sana supaya tidak terlewat.
        withContext(Dispatchers.Main.immediate) { sprites = moves }
    }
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
        engine.onShock = { power -> view.performHapticFeedback(buzzOf(power)) }
        engine.onPray = voices::pray
        engine.onSnap = voices::snap
        engine.menuOpen = dockOpen
        engine.scenes = !reduceMotion && !phone.saver && !liteMode
        engine.onCloseMenu = { dockOpen = false }
        engine.world.mode = mode
        engine.world.quiet = phone.night || phone.saver
        engine.world.setRoster(crowd)
    }

    SceneClock(
        running = visible && sprites.isNotEmpty() && crowd > 0,
        targetFps = if (phone.saver) HeroStageMath.FPS_SAVER else HeroStageMath.FPS_NORMAL,
        onTick = engine::tick,
    )
    if (!reduceMotion) FeedReactions(controller, engine, density)
    if (visible && crowd > 0 && !reduceMotion) {
        if (!phone.saver) OnShake(engine.world::shake)
        OnCharging {
            phone = readPhoneCondition(context)
            engine.world.charge()
            engine.replies.expect(HeroStageMath.ID_THOR, "Petir untuk bateraimu!", PixelFxId.LIGHTNING)
        }
    }
    LaunchedEffect(acts, visible, crowd) {
        if (visible && crowd > 0) return@LaunchedEffect
        acts.trim(0)
        voices.stop()
    }
    OnMemoryNeeded { acts.trim(0) }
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
        if (images.isNotEmpty() && crowd > 0) {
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
                translate(top = -engine.band.top.toFloat()) { drawHeroes(engine, images, acts, sky = false) }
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
                drawHeroes(engine, images, acts, sky = true)
                drawPlay(engine.world)
                drawWidowScan(engine, controller)
            }
            StageFxLayer(engine.fx, engine.world.unit.toInt(), engine::fxDone)
            HeroSpeechBubble(engine.speech)
        }
        HeroDock(
            state = HeroDockState(
                heroId = HeroStageMath.HERO_IDS[engine.heroOfDay],
                note = when {
                    phone.saver -> "Hemat baterai: hero lebih santai"
                    phone.night -> "Malam: hero lebih santai"
                    else -> null
                },
                mode = mode,
                crowd = crowd,
                game = engine.game,
                gameLeft = { engine.gameLeft },
                onGame = { game ->
                    dockOpen = false
                    engine.play(game)
                    // Panggungnya sedang kosong: hero dipanggil dulu, permainannya mulai begitu mereka datang.
                    if (crowd == 0) scope.launch { store.setCrowd(GAME_CROWD) }
                },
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
            open = dockOpen,
            onToggle = {
                dockOpen = !dockOpen
                controller.emit(HeroStageEvent.Press(HeroSpot.TOOLS))
            },
            modifier = Modifier.align(Alignment.BottomStart).padding(dockPadding),
            buttonModifier = Modifier.heroSpot(controller, HeroSpot.TOOLS),
            menuModifier = Modifier.heroSpot(controller, HeroSpot.MENU),
            hintModifier = Modifier.heroSpot(controller, HeroSpot.GAME_HINT),
            still = reduceMotion,
        )
    }
}

/** Tekanan di bar terasa oleh hero yang berdiri sedekat ini dengannya. */
private const val KNOCK_REACH_DP = 46f

/** Selama ini sesudah pencarian dimulai, sinkronnya dianggap bagian dari pencarian itu. */
private const val SEARCH_FLOOR_MS = 2_500L

/** Banyaknya hero yang dipanggil bila permainan dipilih selagi semuanya disembunyikan. */
private const val GAME_CROWD = 6

/** Getaran HP untuk hantaman sekuat [power]: ketukan halus sampai hentakan. */
internal fun buzzOf(power: Int): Int = when {
    power <= 0 -> HapticFeedbackConstants.CLOCK_TICK
    power == 1 -> HapticFeedbackConstants.KEYBOARD_TAP
    power == 2 -> HapticFeedbackConstants.VIRTUAL_KEY
    else -> HapticFeedbackConstants.LONG_PRESS
}

/** Kejadian di feed membuat hero bereaksi: berlari ke ikon tab, menyorot item baru, ikut melesat saat feed dilempar. */
@Composable
private fun FeedReactions(controller: HeroStageController, engine: HeroStageEngine, density: Float) {
    LaunchedEffect(controller, engine) {
        val world = engine.world
        var lastSwoop = 0L
        var lastSearch = 0L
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
                is HeroStageEvent.PromoSaved -> {
                    toIcon(HeroStageMath.ID_CAPTAIN_AMERICA, event.position)
                    engine.replies.expect(HeroStageMath.ID_CAPTAIN_AMERICA, "Kujaga simpananmu!", PixelFxId.SHIELD)
                }
                is HeroStageEvent.NewItems -> {
                    world.act(HeroStageMath.ID_VISION - 1, AnimType.SPECIAL)
                    engine.replies.expect(HeroStageMath.ID_VISION, "Ada ${event.count} info baru.")
                    if (event.count >= 5) world.act(HeroStageMath.ID_SPIDER_MAN - 1, AnimType.SPECIAL)
                }
                is HeroStageEvent.TabChanged -> {
                    val keeper = HeroStageMath.tabHeroId(event.tabName)
                    toIcon(keeper, event.position)
                    engine.replies.expect(keeper, HeroReplies.tabLine(event.tabName))
                }
                HeroStageEvent.SyncStarted -> {
                    world.act(HeroStageMath.ID_THOR - 1, AnimType.ATTACK)
                    // Mencari sesuatu juga menyinkronkan: yang menjawab pencarian tidak dipotong Doctor Strange.
                    if (SystemClock.uptimeMillis() - lastSearch > SEARCH_FLOOR_MS) world.foresee()
                }
                is HeroStageEvent.Cue -> {
                    if (event.cue == HeroCue.SEARCH) lastSearch = SystemClock.uptimeMillis()
                    engine.replies.cue(event.cue)
                }
                is HeroStageEvent.Press -> {
                    // Selama pemutar musik tampil, hero berjalan di atasnya dan bukan di atas bar.
                    val spot = controller.spots[event.spot]
                    val ledge = when (event.spot) {
                        HeroSpot.ADD -> "add"
                        HeroSpot.CHAT -> "chat"
                        HeroSpot.TOOLS -> "tools"
                        HeroSpot.PLAYER -> "floor"
                        HeroSpot.BAR -> if (controller.spots[HeroSpot.PLAYER] == null) "floor" else null
                        else -> null
                    }
                    if (spot != null && ledge != null) {
                        val reach = if (ledge == "floor") KNOCK_REACH_DP * density else spot.width
                        engine.replies.knock(ledge, spot.left + spot.width * event.position - engine.root.x, reach)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- gambar

private fun DrawScope.drawHeroes(engine: HeroStageEngine, sprites: HeroSprites, acts: HeroActSheets, sky: Boolean) {
    val u = engine.world.unit.toInt()
    for (i in engine.order) {
        val pose = engine.poses[i]
        if (pose.inSky != sky) continue
        if (pose.web) drawWeb(pose, u)
        drawHero(pose, sprites, acts, u)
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

private fun DrawScope.drawHero(pose: HeroPose, sprites: HeroSprites, acts: HeroActSheets, u: Int) {
    val act = pose.act
    val sheet = (if (act != null) acts[act] else pose.moves?.let { sprites[it.heroId] }) ?: return
    sheet.film?.let { with(MindCards) { drawMindCards(it, pose.age, pose.x, pose.y, u, pose.flip) } }
    withTransform({
        if (pose.turn != 0) rotate(90f * pose.turn, Offset(pose.x.toFloat(), (pose.y - HeroStageEngine.BODY_MIDDLE * u).toFloat()))
    }) {
        drawCel(sheet, pose.cell, pose.x, pose.y, u, pose.flip)
    }
}

private val WebWhite = Color(0xFFF9F9F9)
private val WebShade = Color(0x7A1B2236)

/** Jaring satu piksel, di petak piksel yang sama dengan badannya; bayangannya membuatnya terbaca di latar terang. */
private fun DrawScope.drawWeb(pose: HeroPose, u: Int) {
    fun line(shift: Int, color: Color) = pixelRuns(pose.tipX, pose.tipY, pose.handX, pose.handY) { x, y, w, h ->
        drawRect(
            color = color,
            topLeft = Offset((pose.x + (x + shift) * u).toFloat(), (pose.y + y * u).toFloat()),
            size = Size((w * u).toFloat(), (h * u).toFloat()),
        )
    }
    line(1, WebShade)
    line(0, WebWhite)
    if (!pose.webStuck) return
    // Bercak kecil tempat jaringnya menempel.
    for ((x, y) in WEB_SPLAT) {
        drawRect(
            color = WebWhite,
            topLeft = Offset((pose.x + (pose.tipX + x) * u).toFloat(), (pose.y + (pose.tipY + y) * u).toFloat()),
            size = Size(u.toFloat(), u.toFloat()),
        )
    }
}

private val WEB_SPLAT = listOf(-3 to 0, -2 to 0, 2 to 0, 3 to 0, 0 to -3, 0 to -2, -2 to -2, 2 to -2, -1 to -1, 1 to -1, -1 to 1, 1 to 1, -2 to 2, 2 to 2)

/** Garis Bresenham sebagai deretan kotak lurus: piksel yang bersambung pada satu kolom atau baris digambar sekaligus. */
internal inline fun pixelRuns(x0: Int, y0: Int, x1: Int, y1: Int, draw: (x: Int, y: Int, w: Int, h: Int) -> Unit) {
    val steep = abs(y1 - y0) >= abs(x1 - x0)
    val n = max(abs(x1 - x0), abs(y1 - y0))
    if (n == 0) {
        draw(x0, y0, 1, 1)
        return
    }
    val along = if (steep) (y1 - y0) / n else (x1 - x0) / n // -1 atau 1
    var start = 0
    var across = 0
    for (k in 0..n + 1) {
        val side = if (k > n) Int.MIN_VALUE else ((if (steep) x1 - x0 else y1 - y0) * k.toFloat() / n).roundToInt()
        if (k == 0) across = side
        if (side == across) continue
        val from = min(start * along, (k - 1) * along)
        if (steep) draw(x0 + across, y0 + from, 1, k - start) else draw(x0 + from, y0 + across, k - start, 1)
        start = k
        across = side
    }
}

private val BiteCyan = Color(0xFF9DFFFA)

/** Bidikan pixel di ujung jari selama Black Widow dibawa, dan denyut di kartu yang dipindainya. */
private fun DrawScope.drawWidowScan(engine: HeroStageEngine, controller: HeroStageController) {
    val b = engine.world.unit
    val finger = engine.finger
    val held = engine.world.held
    if (finger != null && held >= 0 && HeroStageMath.HERO_IDS[held] == HeroStageMath.ID_BLACK_WIDOW) {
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
