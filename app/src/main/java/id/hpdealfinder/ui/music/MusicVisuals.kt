package id.hpdealfinder.ui.music

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.hpdealfinder.music.waveformLevels
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Sampul besar beranimasi: piringan hitam berputar mengintip di belakang sampul saat lagu berjalan,
 * sampul "bernapas" pelan, dan bergeser halus ketika lagu berganti.
 */
@Composable
internal fun AnimatedArtwork(url: String?, trackKey: String?, isPlaying: Boolean, size: Dp, accent: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "art")
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(9_000, easing = LinearEasing)), label = "spin")
    val breathe by transition.animateFloat(0.985f, 1.015f, infiniteRepeatable(tween(2_400), RepeatMode.Reverse), label = "breathe")
    val playing by animateFloatAsState(if (isPlaying) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 120f), label = "playing")
    val enter = remember { Animatable(1f) }
    LaunchedEffect(trackKey) {
        enter.snapTo(0.88f)
        enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 140f))
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // Piringan: keluar ke kanan saat diputar.
        Canvas(
            Modifier
                .size(size * 0.92f)
                .offset(x = size * 0.16f * playing)
                .rotate(if (isPlaying) spin else 0f)
        ) {
            val r = this.size.minDimension / 2
            drawCircle(Color(0xFF0B0C10), r)
            for (i in 1..6) drawCircle(Color.White.copy(alpha = 0.05f), r * (0.45f + i * 0.085f), style = Stroke(1.2f))
            drawCircle(Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.12f), Color.Transparent)), r)
            drawCircle(accent, r * 0.28f)
            drawCircle(Color(0xFF0B0C10), r * 0.05f)
        }
        CoverImage(
            url = url,
            size = size * 0.9f,
            corner = 26.dp,
            modifier = Modifier
                .offset(x = -size * 0.05f * playing)
                .scale(enter.value * (if (isPlaying) breathe else 1f))
                .shadow(28.dp, androidx.compose.foundation.shape.RoundedCornerShape(26.dp), ambientColor = accent, spotColor = accent)
        )
    }
}

/**
 * Visualizer batang. Tingginya dianimasikan dari pola gelombang + status putar, bukan hasil analisis
 * sinyal audio (yang butuh izin rekam audio): batang menari saat lagu berjalan dan turun saat dijeda.
 */
@Composable
internal fun VisualizerBars(isPlaying: Boolean, accent: Color, modifier: Modifier = Modifier, bars: Int = 28) {
    val transition = rememberInfiniteTransition(label = "viz")
    val t by transition.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1_600, easing = LinearEasing)), label = "t")
    val energy by animateFloatAsState(if (isPlaying) 1f else 0.08f, tween(600), label = "energy")
    Canvas(modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "Visualizer musik" }) {
        val gap = 4.dp.toPx()
        val bw = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val phase = i * 0.55f
            val wave = 0.5f + 0.25f * sin(t * 2 + phase) + 0.18f * sin(t * 3.3f - phase * 1.7f) + 0.07f * sin(t * 7 + i)
            val level = (0.12f + energy * abs(wave)).coerceIn(0.06f, 1f)
            val h = size.height * level
            val x = i * (bw + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.25f)), startY = size.height - h, endY = size.height),
                topLeft = Offset(x, size.height - h),
                size = Size(bw, h),
                cornerRadius = CornerRadius(bw / 2, bw / 2)
            )
        }
    }
}

/** Ikon equalizer kecil (3 batang) untuk menandai lagu yang sedang diputar di daftar. */
@Composable
internal fun MiniEqualizer(isPlaying: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    val t by transition.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "eqT")
    Canvas(modifier.size(16.dp)) {
        val bw = size.width / 5
        for (i in 0 until 3) {
            val level = if (isPlaying) 0.35f + 0.65f * abs(sin(t + i * 1.3f)) else 0.3f
            val h = size.height * level
            drawRoundRect(color, Offset(i * bw * 2, size.height - h), Size(bw, h), CornerRadius(bw / 2, bw / 2))
        }
    }
}

/**
 * Seek bar berbentuk gelombang: bagian yang sudah diputar berwarna aksen. Ketuk atau geser untuk pindah posisi.
 * Bentuk gelombang dekoratif dan stabil per lagu (lihat [waveformLevels]).
 */
@Composable
internal fun WaveformSeekBar(
    seed: String,
    progress: Float,
    accent: Color,
    onSeekPreview: (Float) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    bars: Int = 56
) {
    val levels = remember(seed, bars) { waveformLevels(seed, bars) }
    val seek by rememberUpdatedState(onSeek)
    val preview by rememberUpdatedState(onSeekPreview)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val shown = if (dragging) dragValue else progress.coerceIn(0f, 1f)
    BoxWithConstraints(modifier.fillMaxWidth().height(52.dp)) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("music_wave_seek")
                .semantics {
                    contentDescription = "Posisi lagu"
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                    setProgress { v -> seek(v.coerceIn(0f, 1f)); true }
                }
                .pointerInput(widthPx) {
                    detectTapGestures { pos -> seek((pos.x / widthPx).coerceIn(0f, 1f)) }
                }
                .pointerInput(widthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { pos -> dragging = true; dragValue = (pos.x / widthPx).coerceIn(0f, 1f); preview(dragValue) },
                        onDragEnd = { seek(dragValue); dragging = false },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            dragValue = (change.position.x / widthPx).coerceIn(0f, 1f)
                            preview(dragValue)
                        }
                    )
                }
        ) {
            val gap = 2.5.dp.toPx()
            val bw = (size.width - gap * (bars - 1)) / bars
            val mid = size.height / 2
            for (i in 0 until bars) {
                val x = i * (bw + gap)
                val h = size.height * 0.9f * levels[i]
                val played = (x + bw / 2) / size.width <= shown
                drawRoundRect(
                    color = if (played) accent else Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(x, mid - h / 2),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(bw / 2, bw / 2)
                )
            }
            // Kepala posisi.
            val hx = (size.width * shown).coerceIn(0f, size.width)
            drawLine(Color.White, Offset(hx, 4f), Offset(hx, size.height - 4f), strokeWidth = 2.dp.toPx())
        }
    }
}
