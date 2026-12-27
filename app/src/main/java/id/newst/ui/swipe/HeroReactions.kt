package id.newst.ui.swipe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.newst.ui.components.desktop.ActSheet
import id.newst.ui.components.desktop.HeroAct
import id.newst.ui.components.desktop.drawCel
import id.newst.ui.pixel.PixelSpriteSpec
import id.newst.ui.reader.PixelLine
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private val WebWhite = Color(0xFFF9F9F9)
private val WebShade = Color(0xFFC8CDD8)
private val BoltGlow = Color(0xFFB4FFFB)
private val BoltCore = Color(0xFFFFFFFF)

/**
 * Satu frame strip sprite pada skala piksel bulat [pixel] (tanpa blur). Ukurannya tepat
 * frameWidth*pixel x frameHeight*pixel; posisikan dengan graphicsLayer di parent yang rata tengah.
 */
@Composable
internal fun HeroFrame(
    spec: PixelSpriteSpec,
    frame: Int,
    pixel: Int,
    modifier: Modifier = Modifier,
    image: ImageBitmap = ImageBitmap.imageResource(spec.drawableRes)
) {
    val density = LocalDensity.current
    val w = with(density) { (spec.frameWidth * pixel).toDp() }
    val h = with(density) { (spec.frameHeight * pixel).toDp() }
    val f = frame.coerceIn(0, spec.frameCount - 1)
    Canvas(modifier.size(w, h)) {
        drawImage(
            image = image,
            srcOffset = spec.offset(f),
            srcSize = IntSize(spec.frameWidth, spec.frameHeight),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(spec.frameWidth * pixel, spec.frameHeight * pixel),
            filterQuality = FilterQuality.None
        )
    }
}

/** Milidetik sejak composable ini mulai tampil (berhenti otomatis saat keluar komposisi). */
@Composable
internal fun rememberLoopClockMs(): Long {
    val ms by produceState(0L) {
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            value = now - start
        }
    }
    return ms
}

/** Garis tegas dari blok piksel berukuran [block] (gaya pixel art, tanpa anti-alias). */
internal fun DrawScope.drawPixelLine(from: Offset, to: Offset, block: Float, color: Color) {
    val b = max(1f, block)
    val steps = (max(abs(to.x - from.x), abs(to.y - from.y)) / b).toInt().coerceAtLeast(1)
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = floor((from.x + (to.x - from.x) * t) / b) * b
        val y = floor((from.y + (to.y - from.y) * t) / b) * b
        drawRect(color = color, topLeft = Offset(x, y), size = Size(b, b))
    }
}

/** Jaring Spider-Man: dua helai berdampingan, putih dengan bayangan. */
internal fun DrawScope.drawPixelWeb(from: Offset, to: Offset, block: Float) {
    drawPixelLine(from + Offset(block, 0f), to + Offset(block, 0f), block, WebShade)
    drawPixelLine(from, to, block, WebWhite)
}

/** Petir zig-zag: cahaya cyan tebal lalu inti putih. Titik dari [HeroReactionMath.boltPoints]. */
internal fun DrawScope.drawPixelBolt(points: FloatArray, block: Float) {
    for (pass in 0..1) {
        var i = 0
        while (i + 3 < points.size) {
            val a = Offset(points[i], points[i + 1])
            val c = Offset(points[i + 2], points[i + 3])
            if (pass == 0) {
                drawPixelLine(a + Offset(-block, 0f), c + Offset(-block, 0f), block, BoltGlow)
                drawPixelLine(a + Offset(block, 0f), c + Offset(block, 0f), block, BoltGlow)
            } else {
                drawPixelLine(a, c, block, BoltCore)
            }
            i += 2
        }
    }
}

/** Jam satu reaksi: berjalan dari 0 sampai [totalMs] tiap kali [trigger] berubah. Dibaca di blok gambar, bukan di komposisi. */
@Composable
private fun rememberReactionClock(trigger: Int, totalMs: Int): Animatable<Float, AnimationVector1D> {
    val clock = remember(trigger) { Animatable(if (trigger == 0) totalMs.toFloat() else 0f) }
    LaunchedEffect(clock) { clock.animateTo(totalMs.toFloat(), tween(totalMs, easing = LinearEasing)) }
    return clock
}

/** Menggambar [cell] dengan titik pijak di [at] (relatif ke tengah area). */
private fun DrawScope.drawHeroAt(sheet: ActSheet, cell: Int, at: HeroReactionMath.Pos, k: Int, flip: Boolean = false, alpha: Float = 1f) =
    drawCel(sheet, cell, (size.width / 2f + at.x).roundToInt(), (size.height / 2f + at.y).roundToInt(), k, flip, alpha)

private fun DrawScope.fromCenter(p: HeroReactionMath.Pos) = Offset(size.width / 2f + p.x, size.height / 2f + p.y)

/**
 * Simpan: Captain America melompat masuk di kiri bawah, melempar perisai ke kanan atas (arah kartu yang disimpan),
 * menangkapnya lagi, lalu melompat keluar. Tidak menangkap sentuhan.
 */
@Composable
internal fun CapShieldReaction(trigger: Int, acts: Map<HeroAct, ActSheet>, modifier: Modifier = Modifier) {
    if (trigger == 0) return
    val clock = rememberReactionClock(trigger, HeroReactionMath.SAVE_TOTAL_MS)
    Canvas(modifier.fillMaxSize()) {
        val ms = clock.value
        val cap = acts[SwipeActData.CAP_THROW] ?: return@Canvas
        if (ms >= HeroReactionMath.SAVE_TOTAL_MS) return@Canvas
        val k = HeroReactionMath.pixelScale(size.width, HERO_WIDTH, 0.30f)
        val pose = HeroReactionMath.savePose(ms, size.width, size.height, k)
        drawHeroAt(cap, SwipeActData.CAP_THROW.cells[pose.frame], pose.cap, k)
        val shield = acts[SwipeActData.SHIELD] ?: return@Canvas
        // Bayangan geraknya lebih dulu, lalu perisainya.
        for (ghost in SHIELD_GHOSTS downTo 0) {
            val p = HeroReactionMath.savePose(ms - ghost * 26f, size.width, size.height, k)
            p.shield?.let { drawHeroAt(shield, p.shieldFrame, it, k, alpha = if (ghost == 0) 1f else 0.36f / ghost) }
        }
    }
}

/** Lebar badan hero kira-kira (px sprite), dasar menghitung skalanya. */
private const val HERO_WIDTH = 45
private const val SHIELD_GHOSTS = 3

/** Lewati: War Machine terbang masuk, menahan tepi kanan kartu, lalu mendorongnya keluar. [card] = tengah kartu saat ini. */
@Composable
internal fun WarMachinePush(approach: () -> Float, elapsedMs: () -> Float, card: () -> Offset, acts: Map<HeroAct, ActSheet>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val act = SwipeActData.WAR_PUSH
        val sheet = acts[act] ?: return@Canvas
        val k = HeroReactionMath.pixelScale(size.width, act.front + act.back, 0.42f)
        val frame = HeroReactionMath.frameAt(act, elapsedMs())
        val at = card()
        drawHeroAt(sheet, act.cells[frame], HeroReactionMath.pushPos(approach(), frame, at.x, at.y, size.width, k), k, flip = true)
    }
}

/** Batal: Spider-Man mendarat di sisi yang berlawanan dan menarik kartu pulang dengan jaringnya. */
@Composable
internal fun SpiderManPull(elapsedMs: () -> Float, card: () -> Offset, fromLeft: Boolean, acts: Map<HeroAct, ActSheet>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val ms = elapsedMs()
        val act = SwipeActData.SPIDER_PULL
        val sheet = acts[act] ?: return@Canvas
        if (ms >= HeroReactionMath.WEB_TOTAL_MS) return@Canvas
        val k = HeroReactionMath.pixelScale(size.width, HERO_WIDTH, 0.30f)
        val frame = HeroReactionMath.frameAt(act, ms)
        val foot = HeroReactionMath.spideyPos(ms, size.width, size.height, k, fromLeft)
        val reach = HeroReactionMath.webReach(ms)
        if (reach > 0f) {
            val hand = fromCenter(HeroReactionMath.webHand(foot, frame, k, fromLeft))
            val at = card()
            val target = fromCenter(HeroReactionMath.webTarget(at.x, at.y, size.width, size.height, fromLeft))
            drawPixelWeb(hand, hand + (target - hand) * reach, k.toFloat())
        }
        drawHeroAt(sheet, act.cells[frame], foot, k, flip = !fromLeft)
    }
}

/** Lempar cepat: Thor datang di dalam kilat di pojok bawah dan menyambar kartu dari ujung pedangnya. */
@Composable
internal fun ThorStrike(elapsedMs: () -> Float, onRight: Boolean, targetX: Float, acts: Map<HeroAct, ActSheet>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val ms = elapsedMs()
        val act = SwipeActData.THOR_STRIKE
        val sheet = acts[act] ?: return@Canvas
        if (ms >= HeroReactionMath.BOLT_TOTAL_MS) return@Canvas
        val k = HeroReactionMath.pixelScale(size.width, HERO_WIDTH, 0.27f)
        val frame = HeroReactionMath.frameAt(act, ms)
        val foot = HeroReactionMath.thorPos(size.width, size.height, k, onRight)
        if (HeroReactionMath.boltVisible(ms)) {
            val from = fromCenter(HeroReactionMath.boltFrom(foot, frame, k, onRight))
            val seed = (ms / 45f).toInt()
            drawPixelBolt(HeroReactionMath.boltPoints(seed, from.x, from.y, size.width / 2f + targetX, size.height / 2f, 7, k * 6f), k.toFloat())
        }
        drawHeroAt(sheet, act.cells[frame], foot, k, flip = onRight)
    }
}

/** Tiap 10 promo disimpan: semua hero berkumpul, melompat bergelombang, lalu turun lewat tepi bawah. */
@Composable
internal fun AssembleReaction(trigger: Int, sheets: Map<Int, ActSheet>, modifier: Modifier = Modifier) {
    if (trigger == 0) return
    val clock = rememberReactionClock(trigger, HeroReactionMath.ASSEMBLE_TOTAL_MS)
    Canvas(modifier.fillMaxSize()) {
        val ms = clock.value
        if (ms >= HeroReactionMath.ASSEMBLE_TOTAL_MS) return@Canvas
        val heroes = HeroReactionMath.ASSEMBLE
        val k = HeroReactionMath.pixelScale(size.width, 80, 0.24f)
        // Terpotong hanya di tepi bawah: mereka turun ke balik tombol, tetapi bebas masuk dari kiri, kanan, dan atas.
        clipRect(left = -size.width, top = -size.height, right = size.width * 2, bottom = size.height) {
            heroes.forEachIndexed { i, id ->
                val sheet = sheets[id] ?: return@forEachIndexed
                val pose = HeroReactionMath.assemblePose(ms, i, heroes, size.width, size.height, k)
                drawHeroAt(sheet, pose.cell, pose.foot, k, flip = pose.left)
            }
        }
    }
}

/** Semua kartu sudah dilihat: lembar gambar pemilik repo bergantian, masing-masing diputar maju lalu mundur tanpa lompatan. */
@Composable
internal fun StrangeAuraBadge(widthDp: Int = 120, modifier: Modifier = Modifier) {
    val images = HeroSwipeAssets.END_TURNS.map { ImageBitmap.imageResource(it.drawableRes) }
    val turn = HeroReactionMath.sheetTurn(rememberLoopClockMs(), HeroSwipeAssets.END_TURNS)
    val spec = HeroSwipeAssets.END_TURNS[turn.sheet]
    val widthPx = with(LocalDensity.current) { widthDp.dp.toPx() }
    // Ukuran pikselnya sama untuk semua lembar, jadi hero yang gambarnya lebih sempit tidak membesar.
    val widest = HeroSwipeAssets.END_TURNS.maxOf { it.frameWidth }
    val k = HeroReactionMath.pixelScale(widthPx, widest, 1f)
    val box = with(LocalDensity.current) { DpSize((widest * k).toDp(), (HeroSwipeAssets.END_TURNS.maxOf { it.frameHeight } * k).toDp()) }
    Box(modifier.size(box), contentAlignment = Alignment.BottomCenter) {
        HeroFrame(spec = spec, frame = turn.frame, pixel = k, image = images[turn.sheet])
    }
}

/** Saat Mode Swipe dibuka: Iron Man jatuh di kanan bawah, mendarat, berdiri, lalu menjadi debu. */
@Composable
internal fun IronManIntro(enabled: Boolean, modifier: Modifier = Modifier) {
    if (!enabled) return
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(HeroReactionMath.INTRO_TOTAL_MS.toFloat(), tween(HeroReactionMath.INTRO_TOTAL_MS, easing = LinearEasing))
    }
    val ms = t.value
    if (ms >= HeroReactionMath.INTRO_TOTAL_MS) return
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val areaW = constraints.maxWidth.toFloat()
        val areaH = constraints.maxHeight.toFloat()
        val spec = HeroSwipeAssets.IRON_MAN_LAND
        val k = HeroReactionMath.pixelScale(areaW, spec.frameWidth, 0.32f)
        val p = HeroReactionMath.introPos(ms, areaW, areaH, (spec.frameWidth * k).toFloat(), (spec.frameHeight * k).toFloat())
        HeroFrame(
            spec = spec,
            frame = HeroReactionMath.introFrame(ms),
            pixel = k,
            modifier = Modifier.graphicsLayer { translationX = p.x; translationY = p.y }
        )
    }
}

// ---------------------------------------------------------------------- ucapan

/** Yang dikatakan hero saat ia beraksi di Mode Swipe. */
internal enum class DeckLine(val text: String) {
    SKIP("Kudorong keluar!"),
    SAVE("Simpananmu kujaga!"),
    UNDO("Kembali ke sini."),
    CANCEL("Eits, sini lagi!"),
    FAST("Kilat menyambar!"),
    ASSEMBLE("Sepuluh lagi! Kumpul!"),
}

/** [line] dikatakan di sisi [right]; [turn] membedakan ucapan yang sama dua kali berturut-turut. */
internal class DeckSaid(val line: DeckLine, val right: Boolean, val turn: Int)

/** Balon ucapan di atas kepala hero yang sedang beraksi; hanya satu yang tampil. */
@Composable
internal fun DeckSpeech(said: DeckSaid?, modifier: Modifier = Modifier) {
    val last = remember { arrayOfNulls<DeckSaid>(1) }
    if (said != null) last[0] = said
    val at = last[0] ?: return
    AnimatedVisibility(visible = said != null, enter = fadeIn(tween(110)), exit = fadeOut(tween(180)), modifier = modifier) {
        PixelLine(
            text = at.line.text,
            modifier = Modifier.testTag("deck_line_${at.line.name}"),
            place = { bubble, area ->
                val k = HeroReactionMath.pixelScale(area.width.toFloat(), HERO_WIDTH, 0.30f)
                val side = (area.width * 0.2f - bubble.width / 2f).roundToInt()
                val x = when (at.line) {
                    DeckLine.UNDO, DeckLine.ASSEMBLE -> (area.width - bubble.width) / 2
                    else -> if (at.right) area.width - bubble.width - side else side
                }
                val y = when (at.line) {
                    DeckLine.SKIP -> area.height / 2 - 34 * k - bubble.height
                    DeckLine.UNDO -> area.height / 12
                    DeckLine.ASSEMBLE -> area.height / 2 - bubble.height
                    else -> area.height - HERO_TALL * k - bubble.height
                }
                IntOffset(x, y)
            },
        )
    }
}

/** Dari lantai sampai sedikit di atas kepala (px sprite). */
private const val HERO_TALL = 54

/** Lama satu ucapan tampil. */
internal const val DECK_LINE_MS = 1_400L
