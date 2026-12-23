package id.hpdealfinder.ui.music

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.hpdealfinder.music.waveformLevels
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberSteppedPhase
import id.hpdealfinder.ui.motion.rememberTapHaptic
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Sampul besar yang hidup mengikuti musik. Kotak: piringan hitam mengintip di belakang sampul dan pendarnya
 * mengembang di tiap ketukan. [disc]: sampul menjadi piringan berputar dengan cincin spektrum dan lengan jarum.
 */
@Composable
internal fun AnimatedArtwork(
    url: String?,
    trackKey: String?,
    isPlaying: Boolean,
    size: Dp,
    accent: Color,
    stage: MusicStageState,
    modifier: Modifier = Modifier,
    disc: Boolean = false
) {
    val playing = animateFloatAsState(if (isPlaying) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 120f), label = "playing")
    val enter = remember { Animatable(1f) }
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(trackKey) {
        if (reduceMotion) return@LaunchedEffect
        enter.snapTo(0.88f)
        enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 140f))
    }
    val second = lerp(accent, MusicColors.SecondAccent, 0.65f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // Pendar: gambarnya tetap, yang berubah tiap ketukan hanya ukuran dan kejernihan lapisannya.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                stage.frame()
                val s = 1f + 0.13f * stage.spectrum.pulse
                scaleX = s; scaleY = s
                alpha = 0.5f + 0.5f * stage.spectrum.bass
                // Pendarnya lebih lebar dari kotaknya; cara lain memotongnya di tepi kotak.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }.drawWithCache {
                val r = this.size.minDimension * 0.58f
                val glow = Brush.radialGradient(listOf(accent.copy(alpha = 0.7f), Color.Transparent), Offset(this.size.width / 2, this.size.height / 2), r)
                onDrawBehind { drawCircle(glow, r) }
            }
        )
        Crossfade(disc, animationSpec = tween(320), label = "artShape") { round ->
            Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                if (round) {
                    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                        stage.frame()
                        val half = this.size.minDimension / 2
                        drawSpectrumRing(stage, half * 0.82f, half * 0.18f, accent, second)
                    }
                    Box(
                        Modifier.size(size * 0.78f).graphicsLayer {
                            stage.frame()
                            rotationZ = stage.spin
                            scaleX = enter.value; scaleY = enter.value
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Vinyl(accent)
                        CoverImage(url, size * 0.50f, 0.dp, circle = true)
                        Canvas(Modifier.size(size * 0.05f)) { drawCircle(MusicColors.Background) }
                    }
                    ToneArm({ playing.value }, Modifier.fillMaxSize())
                } else {
                    Box(
                        Modifier.size(size * 0.92f).graphicsLayer {
                            stage.frame()
                            translationX = this.size.width * 0.17f * playing.value
                            rotationZ = stage.spin
                        }
                    ) { Vinyl(accent) }
                    CoverImage(
                        url = url,
                        size = size * 0.9f,
                        corner = 26.dp,
                        modifier = Modifier.graphicsLayer {
                            stage.frame()
                            translationX = -this.size.width * 0.055f * playing.value
                            val s = enter.value * (1f + 0.018f * stage.spectrum.pulse)
                            scaleX = s; scaleY = s
                            shadowElevation = 28.dp.toPx()
                            shape = RoundedCornerShape(26.dp)
                            ambientShadowColor = accent
                            spotShadowColor = accent
                        }
                    )
                }
            }
        }
    }
}

/** Piringan hitam dengan alur dan kilau; diputar oleh graphicsLayer di atasnya, jadi cukup digambar sekali. */
@Composable
private fun Vinyl(accent: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension / 2
        drawCircle(Color(0xFF0B0C10), r)
        for (i in 1..9) drawCircle(Color.White.copy(alpha = if (i % 3 == 0) 0.09f else 0.045f), r * (0.42f + i * 0.06f), style = Stroke(1.2f))
        drawCircle(
            Brush.sweepGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Transparent, Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent)
            ), r
        )
        drawCircle(accent, r * 0.28f)
        drawCircle(Color(0xFF0B0C10), r * 0.05f)
    }
}

/** Lengan jarum: turun ke piringan saat diputar, terangkat saat dijeda. */
@Composable
private fun ToneArm(playing: () -> Float, modifier: Modifier) {
    Canvas(modifier) {
        val pivot = Offset(size.width * 0.93f, size.height * 0.07f)
        rotate(-24f * (1f - playing()), pivot) {
            val elbow = Offset(size.width * 0.905f, size.height * 0.34f)
            val tip = Offset(size.width * 0.775f, size.height * 0.50f)
            val w = 4.dp.toPx()
            drawLine(Color.Black.copy(alpha = 0.35f), pivot + Offset(3f, 5f), elbow + Offset(3f, 5f), w * 1.4f, StrokeCap.Round)
            drawLine(Color(0xFFD9DCE6), pivot, elbow, w, StrokeCap.Round)
            drawLine(Color(0xFFD9DCE6), elbow, tip, w, StrokeCap.Round)
            drawLine(Color.White, tip, tip + (tip - elbow) * 0.14f, w * 2.4f, StrokeCap.Round)
        }
        drawCircle(Color(0xFF2A2E3C), 13.dp.toPx(), pivot)
        drawCircle(Color(0xFFD9DCE6), 5.dp.toPx(), pivot)
    }
}

/** Geser sampul: kiri = lagu berikutnya, kanan = sebelumnya, bawah = tutup. Tombol biasa tetap ada. */
@Composable
internal fun SwipeToSkip(onPrevious: () -> Unit, onNext: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    val close by rememberUpdatedState(onClose)
    val back = spring<Float>(dampingRatio = 0.62f, stiffness = 260f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pointerInput(Unit) {
                var horizontal: Boolean? = null
                fun finish(cancelled: Boolean) {
                    val w = size.width.toFloat()
                    val dx = x.value
                    val dy = y.value
                    horizontal = null
                    scope.launch {
                        if (!cancelled && abs(dx) > w * 0.24f) {
                            val dir = if (dx < 0) -1f else 1f
                            x.animateTo(dir * w, tween(150))
                            if (dir < 0) next() else previous()
                            x.snapTo(-dir * w * 0.5f)
                        }
                        x.animateTo(0f, back)
                    }
                    if (!cancelled && dy > size.height * 0.28f) close()
                    scope.launch { y.animateTo(0f, back) }
                }
                detectDragGestures(
                    onDragEnd = { finish(false) },
                    onDragCancel = { finish(true) }
                ) { change, d ->
                    change.consume()
                    val h = horizontal ?: (abs(d.x) >= abs(d.y)).also { horizontal = it }
                    scope.launch {
                        if (h) x.snapTo(x.value + d.x) else y.snapTo((y.value + d.y).coerceAtLeast(0f))
                    }
                }
            }
            .graphicsLayer {
                val t = (x.value / size.width.coerceAtLeast(1f)).coerceIn(-1f, 1f)
                translationX = x.value
                translationY = y.value * 0.7f
                rotationZ = t * 9f
                alpha = 1f - abs(t) * 0.7f
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) { content() }
}

/** Ikon equalizer kecil (3 batang) untuk menandai lagu yang sedang diputar di daftar. Diam total saat dijeda. */
@Composable
internal fun MiniEqualizer(isPlaying: Boolean, color: Color, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val phase = if (isPlaying && !reduceMotion) rememberSteppedPhase(periodMs = 1_800, fps = 15) else null
    Canvas(modifier.size(16.dp).graphicsLayer()) {
        val t = (phase?.value ?: 0f) * 2 * PI.toFloat()
        val bw = size.width / 5
        for (i in 0 until 3) {
            val level = if (isPlaying) 0.35f + 0.65f * abs(sin(t * (i + 1) + i * 1.3f)) else 0.3f
            val h = size.height * level
            drawRoundRect(color, Offset(i * bw * 2, size.height - h), Size(bw, h), CornerRadius(bw / 2, bw / 2))
        }
    }
}

/** Titik berdenyut: merah untuk siaran langsung. */
@Composable
internal fun LiveDot(active: Boolean, size: Dp = 9.dp, modifier: Modifier = Modifier, color: Color = MusicColors.Danger) {
    val reduceMotion = rememberReduceMotion()
    val phase = if (active && !reduceMotion) rememberSteppedPhase(periodMs = 1_400, fps = 20) else null
    Canvas(modifier.size(size * 2).graphicsLayer()) {
        val t = phase?.value ?: 0f
        val r = size.toPx() / 2
        if (phase != null) drawCircle(color.copy(alpha = 0.45f * (1f - t)), r * (1f + t))
        drawCircle(if (active) color else MusicColors.TextFaint, r)
    }
}

/** Tombol favorit: hati memantul dan percikan kecil menyebar saat lagu disukai. */
@Composable
internal fun HeartButton(isFavorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, iconSize: Dp = 24.dp, idle: Color = MusicColors.Text) {
    val burst = remember { Animatable(1f) }
    val reduceMotion = rememberReduceMotion()
    val haptic = rememberTapHaptic()
    val before = remember { booleanArrayOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        val liked = isFavorite && !before[0]
        before[0] = isFavorite
        if (liked && !reduceMotion) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(650, easing = LinearOutSlowInEasing))
        }
    }
    IconButton(
        onClick = { haptic(); onToggle() },
        modifier = modifier.drawBehind { if (burst.value < 1f) drawHeartBurst(burst.value, iconSize.toPx()) }
    ) {
        Icon(
            if (isFavorite) MhIcons.FavoriteFilled else MhIcons.Favorite,
            contentDescription = if (isFavorite) "Hapus dari favorit" else "Tambah ke favorit",
            tint = if (isFavorite) MusicColors.Danger else idle,
            modifier = Modifier.size(iconSize).graphicsLayer {
                val s = heartScale(burst.value)
                scaleX = s; scaleY = s
            }
        )
    }
}

/** Mengecil, melompat besar, lalu kembali ke ukuran asal. */
internal fun heartScale(t: Float): Float = when {
    t >= 1f -> 1f
    t < 0.2f -> 0.6f + t / 0.2f * 0.8f
    else -> 1f + 0.4f * (1f - (t - 0.2f) / 0.8f) * cos((t - 0.2f) * 7f)
}

private val BurstColors = listOf(MusicColors.Danger, Color(0xFFFFC24D), MusicColors.SecondAccent, MusicColors.DefaultAccent)

private fun DrawScope.drawHeartBurst(t: Float, icon: Float) {
    drawCircle(MusicColors.Danger.copy(alpha = 0.5f * (1f - t)), icon * (0.5f + 0.9f * t), style = Stroke(icon * 0.18f * (1f - t)))
    for (i in 0 until 12) {
        val a = 2 * PI.toFloat() * i / 12 + 0.26f
        val d = icon * (0.55f + (if (i % 2 == 0) 1.15f else 0.8f) * t)
        drawCircle(BurstColors[i % BurstColors.size].copy(alpha = 1f - t), icon * 0.09f * (1f - t * 0.6f), center + Offset(cos(a) * d, sin(a) * d))
    }
}

/**
 * Seek bar berbentuk gelombang: bagian yang sudah diputar berwarna aksen. Ketuk atau geser untuk pindah posisi.
 * Bentuk gelombang dekoratif dan stabil per lagu (lihat [waveformLevels]). [progress] dibaca saat menggambar.
 */
@Composable
internal fun WaveformSeekBar(
    seed: String,
    progress: () -> Float,
    accent: Color,
    onSeekPreview: (Float) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    bars: Int = 56
) {
    val levels = remember(seed, bars) { waveformLevels(seed, bars) }
    val seek by rememberUpdatedState(onSeek)
    val preview by rememberUpdatedState(onSeekPreview)
    val current by rememberUpdatedState(progress)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    fun shown() = if (dragging) dragValue else current().coerceIn(0f, 1f)
    BoxWithConstraints(modifier.fillMaxWidth().height(52.dp)) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("music_wave_seek")
                .semantics {
                    contentDescription = "Posisi lagu"
                    progressBarRangeInfo = ProgressBarRangeInfo(shown(), 0f..1f)
                    setProgress { v -> seek(v.coerceIn(0f, 1f)); true }
                }
                .pointerInput(widthPx) {
                    detectTapGestures { pos -> seek((pos.x / widthPx).coerceIn(0f, 1f)) }
                }
                .pointerInput(widthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { pos -> dragging = true; dragValue = (pos.x / widthPx).coerceIn(0f, 1f); preview(dragValue) },
                        onDragEnd = { seek(dragValue); dragging = false },
                        onDragCancel = { dragging = false; preview(-1f) },
                        onHorizontalDrag = { change, _ ->
                            dragValue = (change.position.x / widthPx).coerceIn(0f, 1f)
                            preview(dragValue)
                        }
                    )
                }
        ) {
            val at = shown()
            val gap = 2.5.dp.toPx()
            val bw = (size.width - gap * (bars - 1)) / bars
            val mid = size.height / 2
            for (i in 0 until bars) {
                val x = i * (bw + gap)
                val h = size.height * 0.9f * levels[i]
                // Batang yang sedang dilewati terisi sebagian, jadi geraknya halus.
                val fill = ((at * size.width - x) / bw).coerceIn(0f, 1f)
                drawRoundRect(
                    color = lerp(Color.White.copy(alpha = 0.22f), accent, fill),
                    topLeft = Offset(x, mid - h / 2),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(bw / 2, bw / 2)
                )
            }
            // Kepala posisi.
            val hx = (size.width * at).coerceIn(0f, size.width)
            drawLine(Color.White, Offset(hx, 4f), Offset(hx, size.height - 4f), strokeWidth = (if (dragging) 4 else 2).dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
