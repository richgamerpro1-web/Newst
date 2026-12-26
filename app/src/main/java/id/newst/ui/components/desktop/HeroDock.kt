package id.newst.ui.components.desktop

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.newst.ui.glasmio.GlasmioTheme
import id.newst.ui.icons.MhIcons
import id.newst.ui.theme.LocalMallHuntColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Yang ditampilkan dan bisa dilakukan kipas aksi hero. */
internal class HeroDockState(
    val heroId: Int,
    /** Keterangan tambahan: malam atau hemat baterai. */
    val note: String?,
    val mode: DesktopMode,
    val crowd: Int,
    /** Permainan yang sedang berjalan, dan sisa waktunya (0..[HeroStageEngine.GAME_STEPS]; dibaca saat menggambar saja). */
    val game: HeroGame?,
    val gameLeft: () -> Int,
    val onGame: (HeroGame) -> Unit,
    val onMode: () -> Unit,
    val onCrowd: () -> Unit,
    val onAssemble: () -> Unit,
    val onOpenPixelWorlds: () -> Unit,
)

/** Satu gelembung di kipas aksi: ikon piksel ([art]) untuk permainan, ikon garis ([icon]) untuk setelan. */
private class Bubble(
    val label: String,
    val tag: String,
    val about: String,
    val color: Color,
    val art: PixelArt? = null,
    val icon: ImageVector? = null,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Kipas aksi: tombol bulat bergambar wajah hero hari ini. Ditekan, gelembung-gelembung permainan memantul keluar dari
 * tombolnya dan berjajar melengkung di atasnya. Bisa diketuk satu per satu, atau tombolnya langsung digeser ke gelembung
 * yang dimau lalu dilepas. Selama bermain, cincin di sekeliling tombol menunjukkan sisa waktunya.
 *
 * Warnanya permukaan biasa, bukan kaca, supaya tidak menambah pekerjaan blur saat feed digulir.
 */
@Composable
internal fun HeroDock(
    state: HeroDockState,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    menuModifier: Modifier = Modifier,
    hintModifier: Modifier = Modifier,
    still: Boolean = false,
) {
    val colors = GlasmioTheme.colors
    val hairline = BorderStroke(0.6.dp, LocalMallHuntColors.current.hairline)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val face by produceState<ImageBitmap?>(null, state.heroId) {
        val loaded = DesktopHeroLooks.face(context, state.heroId, DOCK_SIZE.value.toInt())
        withContext(Dispatchers.Main.immediate) { value = loaded }
    }
    val bubbles = bubblesOf(state)
    val latest by rememberUpdatedState(bubbles)
    val isOpen by rememberUpdatedState(open)
    val toggle by rememberUpdatedState(onToggle)
    var aimed by remember { mutableIntStateOf(-1) }
    val spread = animateFloatAsState(if (open) 1f else 0f, if (still) snap() else tween(if (open) 260 else 160), label = "kipas")
    val present by remember { derivedStateOf { spread.value > 0.01f } }

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.BottomStart) {
        val roomy = maxHeight >= FAN_SIZE + CAPTION_ROOM && maxWidth >= FAN_SIZE
        if (open || present) {
            if (roomy) {
                Fan(state, bubbles, open, { spread.value }, { aimed }, still, onToggle, menuModifier)
            } else {
                Strip(state, bubbles, { spread.value }, still, hairline, menuModifier)
            }
        }
        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = colors.elevatedBackground,
            contentColor = colors.content,
            border = hairline,
            shadowElevation = 4.dp,
            modifier = buttonModifier
                .size(DOCK_SIZE)
                .pointerInput(roomy) {
                    // Tekan, geser ke gelembungnya, lepas: satu gerakan dari tombol sampai permainannya mulai.
                    if (!roomy) return@pointerInput
                    detectDragGestures(
                        onDragStart = { if (!isOpen) toggle() },
                        onDragEnd = {
                            val pick = aimed
                            aimed = -1
                            latest.getOrNull(pick)?.onClick?.invoke()
                        },
                        onDragCancel = { aimed = -1 },
                    ) { change, _ ->
                        change.consume()
                        val at = change.position - Offset(size.width / 2f, size.height / 2f)
                        val over = SPOTS.indexOfFirst { hypot(it.x.toPx() - at.x, it.y.toPx() - at.y) < AIM.toPx() }
                        if (over != aimed) {
                            aimed = over
                            if (over >= 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
                .drawBehind {
                    if (state.game == null) return@drawBehind
                    val wide = 3.dp.toPx()
                    val out = 4.dp.toPx()
                    drawArc(
                        color = colors.accent,
                        startAngle = -90f,
                        sweepAngle = 360f * state.gameLeft() / HeroStageEngine.GAME_STEPS,
                        useCenter = false,
                        topLeft = Offset(-out, -out),
                        size = Size(size.width + 2 * out, size.height + 2 * out),
                        style = Stroke(wide),
                    )
                }
                .semantics { contentDescription = if (open) "Tutup kipas aksi hero" else "Buka kipas aksi hero" }
                .testTag("hero_dock_toggle"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                val image = face
                if (open || image == null) {
                    Icon(
                        if (open) MhIcons.Close else MhIcons.Person,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = if (open) (1f - spread.value) * -180f else 0f },
                    )
                } else {
                    HeroFace(image, Modifier.size(DOCK_SIZE).clip(CircleShape))
                }
            }
        }
        // Di layar pendek tidak ada tempat di atas hero: ajakannya di samping tombol.
        val hintAt = if (maxHeight >= HINT_RISE + CAPTION_ROOM * 2) Modifier.padding(bottom = HINT_RISE) else Modifier.padding(start = DOCK_SIZE + 10.dp)
        GameHint(state, visible = !open, still = still, hairline = hairline, place = hintAt, modifier = hintModifier)
    }
}

/** Ajakan singkat di atas hero saat permainan baru mulai; hilang sendiri. */
@Composable
private fun GameHint(state: HeroDockState, visible: Boolean, still: Boolean, hairline: BorderStroke, place: Modifier, modifier: Modifier) {
    val game = state.game
    var shown by remember { mutableStateOf<HeroGame?>(null) }
    LaunchedEffect(game) {
        shown = game
        delay(HINT_MS)
        shown = null
    }
    var last by remember { mutableStateOf(HeroGame.BALL) }
    if (game != null) last = game
    AnimatedVisibility(
        visible = visible && shown != null && game != null,
        enter = if (still) fadeIn(snap()) else fadeIn() + expandHorizontally(spring(dampingRatio = 0.7f, stiffness = 420f)),
        exit = if (still) fadeOut(snap()) else fadeOut() + shrinkHorizontally(),
        modifier = place,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GlasmioTheme.colors.elevatedBackground,
            contentColor = GlasmioTheme.colors.content,
            border = hairline,
            shadowElevation = 4.dp,
            modifier = modifier.widthIn(max = 280.dp).testTag("hero_game_hint"),
        ) {
            Text(
                text = last.hint,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun bubblesOf(state: HeroDockState): List<Bubble> {
    val quiet = GlasmioTheme.colors.content.copy(alpha = 0.08f)
    val settings = listOf(
        Bubble("Worlds", "btn_open_pixel_worlds", "Buka Pixel Worlds", quiet, icon = MhIcons.Public, onClick = state.onOpenPixelWorlds),
        Bubble(
            if (state.crowd == 0) "Sembunyi" else "${state.crowd} hero", "hero_dock_crowd",
            if (state.crowd == 0) "Jumlah hero: sembunyi. Ketuk untuk mengganti" else "Jumlah hero: ${state.crowd}. Ketuk untuk mengganti",
            quiet, icon = MhIcons.Person, onClick = state.onCrowd,
        ),
        Bubble(state.mode.label, "hero_dock_mode", "Gerakan: ${state.mode.label}. Ketuk untuk mengganti", quiet, icon = MhIcons.Repeat, onClick = state.onMode),
    )
    val games = HeroGame.entries.map { game ->
        val on = state.game == game
        Bubble(
            label = if (on) "Berhenti" else game.label,
            tag = "hero_game_${game.name.lowercase()}",
            about = if (on) "Hentikan ${game.label}" else "${game.label}. ${game.hint}",
            color = GAME_COLORS.getValue(game),
            art = artOf(game),
            active = on,
            onClick = { state.onGame(game) },
        )
    }
    val assemble = Bubble(
        "Kumpul!", "hero_dock_assemble", "Kumpul! Semua hero berbaris lalu beraksi bersama", Color(0xFFB23A48), art = PlayArt.bolt,
        onClick = state.onAssemble,
    )
    return settings + games + assemble
}

private fun artOf(game: HeroGame): PixelArt = when (game) {
    HeroGame.BALL -> PlayArt.ball(0f)
    HeroGame.LIGHT -> PlayArt.light
    HeroGame.STARS -> PlayArt.star
    HeroGame.BALLOON -> PlayArt.balloon
    HeroGame.RACE -> PlayArt.flag
    HeroGame.DANCE -> PlayArt.note
    HeroGame.WAVE -> PlayArt.wave
    HeroGame.MOON -> PlayArt.moon
}

/** Seperempat lingkaran di sekitar tombol, dengan tiga lengkung gelembung. */
@Composable
private fun Fan(
    state: HeroDockState,
    bubbles: List<Bubble>,
    open: Boolean,
    spread: () -> Float,
    aimed: () -> Int,
    still: Boolean,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val colors = GlasmioTheme.colors
    val line = LocalMallHuntColors.current.hairline
    val sway = swayOf(still)
    Box(
        modifier
            .size(FAN_SIZE, FAN_SIZE + CAPTION_ROOM)
            // Menyentuh sela di antara gelembung menutup kipasnya, bukan menggulir feed di belakangnya.
            .pointerInput(Unit) { detectTapGestures { onClose() } }
            .testTag("hero_dock_menu")
            .drawBehind {
                val s = spread()
                val center = Offset(DOCK_SIZE.toPx() / 2f, size.height - DOCK_SIZE.toPx() / 2f)
                val full = FAN_RADIUS.toPx() * s
                // Sampai ke tepi kiri layar dan ke lantai tempat hero berdiri; barnya tidak tertutup.
                clipRect(left = -EDGE.toPx(), bottom = size.height + FLOOR_GAP.toPx(), right = size.width + EDGE.toPx(), top = -EDGE.toPx()) {
                    drawCircle(colors.elevatedBackground, full, center, alpha = 0.97f)
                    drawCircle(line, full, center, style = Stroke(1.dp.toPx()))
                    for (r in listOf(RING_1 + 35.dp, RING_2 + 35.dp)) {
                        drawCircle(line, r.toPx() * s, center, alpha = 0.6f * s, style = Stroke(0.8.dp.toPx()))
                    }
                }
            },
        contentAlignment = Alignment.BottomStart,
    ) {
        bubbles.forEachIndexed { n, bubble ->
            val at = SPOTS[n]
            val pop = remember { Animatable(if (still) 1f else 0f) }
            LaunchedEffect(open) {
                if (still) return@LaunchedEffect
                if (open) {
                    // Dari lengkung dalam ke luar, menyebar ke dua arah.
                    delay(24L * n)
                    pop.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 340f))
                } else {
                    pop.animateTo(0f, tween(140))
                }
            }
            BubbleView(
                bubble = bubble,
                size = if (n < SETTINGS) 42.dp else 52.dp,
                aimed = aimed() == n,
                still = still,
                sway = { sway(n) },
                modifier = Modifier
                    .offset(x = at.x + DOCK_SIZE / 2 - CELL_W / 2, y = at.y - DOCK_SIZE / 2 + CELL_H / 2)
                    .size(CELL_W, CELL_H)
                    .graphicsLayer {
                        val p = pop.value
                        // Keluar dari tombolnya sambil berputar, sedikit kelewatan, lalu kembali ke tempatnya.
                        translationX = -at.x.toPx() * (1f - p)
                        translationY = -at.y.toPx() * (1f - p)
                        scaleX = (0.2f + 0.8f * p).coerceAtLeast(0f)
                        scaleY = scaleX
                        rotationZ = (1f - p) * -70f
                        alpha = (p * 1.6f).coerceIn(0f, 1f)
                    },
            )
        }
        Caption(
            state,
            Modifier
                .align(Alignment.TopStart)
                .graphicsLayer { alpha = spread() },
        )
    }
}

/** Layar pendek (HP dimiringkan): gelembung yang sama, sebaris dan bisa digeser. */
@Composable
private fun Strip(
    state: HeroDockState,
    bubbles: List<Bubble>,
    spread: () -> Float,
    still: Boolean,
    hairline: BorderStroke,
    modifier: Modifier,
) {
    val sway = swayOf(still)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = GlasmioTheme.colors.elevatedBackground,
        contentColor = GlasmioTheme.colors.content,
        border = hairline,
        shadowElevation = 6.dp,
        modifier = modifier
            .padding(bottom = DOCK_SIZE + 10.dp)
            .graphicsLayer {
                alpha = spread()
                translationY = (1f - spread()) * 24.dp.toPx()
            }
            .testTag("hero_dock_menu"),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Caption(state, Modifier.padding(horizontal = 6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            ) {
                // Permainannya dulu; setelannya di ujung.
                val order = bubbles.indices.drop(SETTINGS) + bubbles.indices.take(SETTINGS)
                for (n in order) BubbleView(bubbles[n], if (n < SETTINGS) 42.dp else 52.dp, false, still, { sway(n) }, Modifier.size(CELL_W, CELL_H))
            }
        }
    }
}

/** Ayunan ikon yang tidak serempak (dp bulat, supaya pikselnya tetap di petaknya). */
@Composable
private fun swayOf(still: Boolean): (Int) -> Int {
    if (still) return { 0 }
    val phase = rememberInfiniteTransition(label = "ayun").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1_500, easing = LinearEasing), RepeatMode.Restart), label = "ayun",
    )
    return { n -> (1.6f * sin(2f * PI.toFloat() * (phase.value + n * 0.17f))).roundToInt() }
}

@Composable
private fun Caption(state: HeroDockState, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GlasmioTheme.colors.elevatedBackground,
        contentColor = GlasmioTheme.colors.content,
        modifier = modifier,
    ) {
        Text(
            text = state.note ?: "Hero hari ini: ${DesktopHeroLooks.of(state.heroId).name}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun BubbleView(
    bubble: Bubble,
    size: Dp,
    aimed: Boolean,
    still: Boolean,
    sway: () -> Int,
    modifier: Modifier,
) {
    val colors = GlasmioTheme.colors
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val squash by animateFloatAsState(
        targetValue = if (aimed) 1.16f else if (pressed) 0.84f else 1f,
        animationSpec = if (still) snap() else spring(dampingRatio = 0.4f, stiffness = 600f),
        label = "pencet",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clickable(interactionSource = touch, indication = null, role = Role.Button, onClick = bubble.onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = bubble.about
                if (bubble.active) selected = true
            }
            .testTag(bubble.tag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    // Dipencet melebar, bukan sekadar mengecil.
                    scaleX = if (squash < 1f) 2f - squash - (1f - squash) * 0.6f else squash
                    scaleY = squash
                }
                .drawBehind {
                    drawCircle(bubble.color)
                    if (bubble.art != null) {
                        // Kilau di kiri atas, seperti gelembung.
                        drawCircle(Color.White.copy(alpha = 0.20f), this.size.minDimension * 0.30f, Offset(this.size.width * 0.38f, this.size.height * 0.36f))
                    }
                    if (bubble.active || aimed) drawCircle(colors.accent, this.size.minDimension / 2f + 3.dp.toPx(), style = Stroke(2.5.dp.toPx()))
                },
        ) {
            if (bubble.art != null) {
                Canvas(Modifier.size(size)) {
                    val k = (density * ICON_SCALE).roundToInt().coerceAtLeast(1)
                    bubble.art.draw(this, center.x, center.y + sway() * k, k)
                }
            } else if (bubble.icon != null) {
                Icon(bubble.icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            text = bubble.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (bubble.active) colors.accent else colors.content,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

/** Kepala hero, diperbesar dengan kelipatan bulat supaya pikselnya tetap tajam: 1 px sprite = 1 dp, sama dengan di panggung. */
@Composable
private fun HeroFace(image: ImageBitmap, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val k = density.roundToInt().coerceAtLeast(1)
        drawImage(
            image = image,
            dstOffset = IntOffset(((size.width - image.width * k) / 2f).roundToInt(), ((size.height - image.height * k) / 2f).roundToInt()),
            dstSize = IntSize(image.width * k, image.height * k),
            filterQuality = FilterQuality.None,
        )
    }
}

private val GAME_COLORS = mapOf(
    HeroGame.BALL to Color(0xFF2F9E62),
    HeroGame.LIGHT to Color(0xFF3B3F8F),
    HeroGame.STARS to Color(0xFF2E6FC7),
    HeroGame.BALLOON to Color(0xFF45B5C9),
    HeroGame.RACE to Color(0xFFE07A2F),
    HeroGame.DANCE to Color(0xFF8A46C9),
    HeroGame.WAVE to Color(0xFF17807A),
    HeroGame.MOON to Color(0xFF39406B),
)

internal val DOCK_SIZE = 44.dp
private const val HINT_MS = 5_000L
private const val ICON_SCALE = 2f

/** Banyaknya gelembung setelan, di lengkung paling dalam; sisanya permainan. */
private const val SETTINGS = 3
private val RING_1 = 88.dp
private val RING_2 = 158.dp
private val RING_3 = 228.dp
private val FAN_RADIUS = 266.dp
private val CELL_W = 68.dp
private val CELL_H = 70.dp

/** Jarak jari dari pusat gelembung yang masih dianggap memilihnya. */
private val AIM = 34.dp
private val EDGE = 16.dp

/** Dari bawah tombol sampai lantai hero (tepi atas bar). */
private val FLOOR_GAP = 12.dp

/** Ajakan bermain tampil setinggi ini di atas tombol, supaya hero di lantai tidak tertutup. */
private val HINT_RISE = 148.dp
private val FAN_SIZE = 286.dp
private val CAPTION_ROOM = 34.dp

/** Pusat tiap gelembung terhadap pusat tombolnya, dari lengkung dalam ke luar. */
@VisibleForTesting
internal val SPOTS: List<DpOffset> = ring(RING_1, 3, 11f, 90f) + ring(RING_2, 4, 7f, 90f) + ring(RING_3, 5, 5f, 90f)

private fun ring(radius: Dp, count: Int, from: Float, to: Float): List<DpOffset> = List(count) { n ->
    val a = (to + (from - to) * n / (count - 1)) * PI.toFloat() / 180f
    DpOffset(radius * cos(a), radius * -sin(a))
}
