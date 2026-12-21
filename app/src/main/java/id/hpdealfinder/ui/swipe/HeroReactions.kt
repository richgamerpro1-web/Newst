package id.hpdealfinder.ui.swipe

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.pixel.PixelSpriteSpec
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

private val WebWhite = Color(0xFFF9F9F9)
private val WebShade = Color(0xFFC8CDD8)
private val BoltGlow = Color(0xFFB4FFFB)
private val BoltCore = Color(0xFFFFFFFF)

/**
 * Satu frame strip sprite pada skala piksel bulat [pixel] (tanpa blur). Ukurannya tepat
 * frameWidth*pixel x frameHeight*pixel; posisikan dengan graphicsLayer di parent yang rata tengah.
 */
@Composable
internal fun HeroFrame(spec: PixelSpriteSpec, frame: Int, pixel: Int, modifier: Modifier = Modifier) {
    val image: ImageBitmap = ImageBitmap.imageResource(spec.drawableRes)
    val density = LocalDensity.current
    val w = with(density) { (spec.frameWidth * pixel).toDp() }
    val h = with(density) { (spec.frameHeight * pixel).toDp() }
    val f = frame.coerceIn(0, spec.frameCount - 1)
    Canvas(modifier.size(w, h)) {
        drawImage(
            image = image,
            srcOffset = IntOffset(f * spec.frameWidth, 0),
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

/**
 * Simpan: Captain America muncul di kiri bawah, melempar perisai ke kanan atas (arah kartu yang disimpan),
 * perisai kembali ke tangannya, lalu ia keluar. Tidak menangkap sentuhan.
 */
@Composable
internal fun CapShieldReaction(trigger: Int, enabled: Boolean, modifier: Modifier = Modifier) {
    if (trigger == 0 || !enabled) return
    val t = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        t.animateTo(HeroReactionMath.SAVE_TOTAL_MS.toFloat(), tween(HeroReactionMath.SAVE_TOTAL_MS, easing = LinearEasing))
    }
    val ms = t.value
    if (ms <= 0f || ms >= HeroReactionMath.SAVE_TOTAL_MS) return
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val areaW = constraints.maxWidth.toFloat()
        val areaH = constraints.maxHeight.toFloat()
        val cap = HeroSwipeAssets.IDLE_CAPTAIN_AMERICA
        val shield = HeroSwipeAssets.SHIELD_SPIN
        val k = HeroReactionMath.pixelScale(areaW, cap.frameWidth, 0.30f)
        val pose = HeroReactionMath.savePose(
            ms, areaW, areaH,
            capW = (cap.frameWidth * k).toFloat(), capH = (cap.frameHeight * k).toFloat(),
            shieldW = (shield.frameWidth * k).toFloat()
        )
        HeroFrame(
            spec = if (pose.holdingShield) cap else HeroSwipeAssets.CAP_THROW,
            frame = if (pose.holdingShield) HeroReactionMath.loopFrame(ms.toLong(), 110, cap.frameCount) else 0,
            pixel = k,
            modifier = Modifier.graphicsLayer { translationX = pose.capX; translationY = pose.capY }
        )
        if (pose.shieldVisible) {
            HeroFrame(
                spec = shield,
                frame = pose.shieldFrame,
                pixel = k,
                modifier = Modifier.graphicsLayer { translationX = pose.shieldX; translationY = pose.shieldY }
            )
        }
    }
}

/** Tiap 10 promo disimpan: semua hero muncul dari bawah, melompat bergelombang, lalu turun lagi. */
@Composable
internal fun AssembleReaction(trigger: Int, enabled: Boolean, modifier: Modifier = Modifier) {
    if (trigger == 0 || !enabled) return
    val t = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        t.animateTo(HeroReactionMath.ASSEMBLE_TOTAL_MS.toFloat(), tween(HeroReactionMath.ASSEMBLE_TOTAL_MS, easing = LinearEasing))
    }
    val ms = t.value
    if (ms <= 0f || ms >= HeroReactionMath.ASSEMBLE_TOTAL_MS) return
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val areaW = constraints.maxWidth.toFloat()
        val areaH = constraints.maxHeight.toFloat()
        val heroes = HeroSwipeAssets.ASSEMBLE
        val k = HeroReactionMath.pixelScale(areaW, 80, 0.24f)
        heroes.forEachIndexed { i, spec ->
            val p = HeroReactionMath.assemblePose(
                ms, i, heroes.size, areaW, areaH,
                (spec.frameWidth * k).toFloat(), (spec.frameHeight * k).toFloat()
            )
            HeroFrame(
                spec = spec,
                frame = HeroReactionMath.loopFrame(ms.toLong() + i * 37L, 110, spec.frameCount),
                pixel = k,
                modifier = Modifier.graphicsLayer { translationX = p.x; translationY = p.y }
            )
        }
    }
}

/** Semua kartu sudah dilihat: Doctor Strange dengan api emas, diputar maju-mundur tanpa lompatan. */
@Composable
internal fun StrangeAuraBadge(widthDp: Int = 120, modifier: Modifier = Modifier) {
    val spec = HeroSwipeAssets.STRANGE_AURA
    val clockMs = rememberLoopClockMs()
    val widthPx = with(LocalDensity.current) { widthDp.dp.toPx() }
    HeroFrame(
        spec = spec,
        frame = HeroStageMath.pingPongFrame(clockMs, 60, spec.frameCount),
        pixel = HeroReactionMath.pixelScale(widthPx, spec.frameWidth, 1f),
        modifier = modifier
    )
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
