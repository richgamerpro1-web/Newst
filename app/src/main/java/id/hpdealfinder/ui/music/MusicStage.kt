package id.hpdealfinder.ui.music

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.hpdealfinder.music.audio.MusicAudio
import id.hpdealfinder.music.audio.SpectrumAnalyzer
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.swipe.HeroSwipeAssets
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * Panggung musik: angka dari suara yang benar-benar terdengar, siap digambar. Panggil [frame] di blok gambar
 * (draw / graphicsLayer) supaya hanya gambarnya yang diperbarui, bukan seluruh layar.
 */
@Stable
internal class MusicStageState(val spectrum: SpectrumAnalyzer) {
    private val tick = mutableLongStateOf(0L)
    private var lastNs = 0L
    private var spinSpeed = 0f

    /** Puncak tiap batang yang jatuh perlahan. */
    val peaks = FloatArray(spectrum.bandCount)

    /** Sudut piringan (derajat). Berputar pelan sampai penuh dan melambat sampai berhenti, seperti pemutar piringan hitam. */
    var spin = 0f
        private set

    /** Berlangganan frame berikutnya; mengembalikan waktunya dalam nanodetik. */
    fun frame(): Long = tick.longValue

    /** true = sudah tidak ada yang bergerak. */
    fun advance(nowNs: Long, playing: Boolean): Boolean {
        val dt = if (lastNs == 0L) 1f / 60f else ((nowNs - lastNs) / 1e9f).coerceIn(0.001f, 0.1f)
        lastNs = nowNs
        spectrum.update(nowNs)
        for (i in peaks.indices) peaks[i] = max(spectrum.bands[i], peaks[i] - dt * 0.55f)
        spinSpeed += ((if (playing) 40f else 0f) - spinSpeed) * (1f - exp(-dt / 0.45f))
        spin = (spin + spinSpeed * dt) % 360f
        tick.longValue = nowNs
        return !playing && spinSpeed < 0.4f && spectrum.settled && peaks.all { it < 0.004f }
    }
}

/** Hanya meminta frame selama lagu berjalan dan layar terlihat; paling banyak 60 per detik. Mati bila "Hapus animasi" aktif. */
@Composable
internal fun rememberMusicStage(playing: Boolean): MusicStageState {
    val state = remember { MusicStageState(SpectrumAnalyzer(MusicAudio.tap)) }
    val reduceMotion = rememberReduceMotion()
    val covered = LocalAmbientPaused.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playing, reduceMotion, covered, lifecycle) {
        if (reduceMotion || covered) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            MusicAudio.tap.acquire()
            try {
                var last = 0L
                while (true) {
                    val now = withInfiniteAnimationFrameNanos { it }
                    if (now - last < 14_000_000L) continue
                    last = now
                    if (state.advance(now, playing)) break
                }
            } finally {
                MusicAudio.tap.release()
            }
        }
    }
    return state
}

internal enum class VisualStyle(val label: String) {
    BARS("Batang"), MIRROR("Cermin"), WAVE("Gelombang"), LED("Lampu"), HEROES("Hero menari");

    val next: VisualStyle get() = entries[(ordinal + 1) % entries.size]

    companion object {
        fun of(index: Int): VisualStyle = entries.getOrElse(index) { BARS }
    }
}

/** Visualizer dari sinyal suara asli. */
@Composable
internal fun StageVisualizer(stage: MusicStageState, style: VisualStyle, accent: Color, modifier: Modifier = Modifier) {
    if (style == VisualStyle.HEROES) {
        DancingHeroes(stage, accent, modifier)
        return
    }
    val path = remember { Path() }
    val second = lerp(accent, MusicColors.SecondAccent, 0.65f)
    // graphicsLayer: tiap frame hanya visualizer yang digambar ulang, bukan tulisan dan tombol di sekitarnya.
    Box(
        modifier.fillMaxSize().graphicsLayer().drawWithCache {
            val vertical = Brush.verticalGradient(listOf(second, accent, accent.copy(alpha = 0.35f)))
            val horizontal = Brush.horizontalGradient(listOf(accent, second, accent))
            onDrawBehind {
                stage.frame()
                when (style) {
                    VisualStyle.MIRROR -> drawMirror(stage.spectrum.bands, horizontal)
                    VisualStyle.WAVE -> drawWave(stage.spectrum.wave, path, horizontal)
                    VisualStyle.LED -> drawLed(stage.spectrum.bands, stage.peaks, accent, second)
                    else -> drawBars(stage.spectrum.bands, stage.peaks, vertical)
                }
            }
        }
    )
}

private const val FLOOR = 0.045f

private fun DrawScope.drawBars(bands: FloatArray, peaks: FloatArray, brush: Brush) {
    val gap = 3.dp.toPx()
    val w = (size.width - gap * (bands.size - 1)) / bands.size
    val r = CornerRadius(w / 2, w / 2)
    val cap = 2.dp.toPx()
    for (i in bands.indices) {
        val x = i * (w + gap)
        val h = size.height * (FLOOR + (0.94f - FLOOR) * bands[i])
        drawRoundRect(brush, Offset(x, size.height - h), Size(w, h), r)
        if (peaks[i] > 0.03f) {
            val y = size.height * (1f - FLOOR - (0.94f - FLOOR) * peaks[i]) - cap * 1.5f
            drawRect(Color.White.copy(alpha = 0.75f), Offset(x, y.coerceAtLeast(0f)), Size(w, cap))
        }
    }
}

/** Bass di tengah, nada tinggi ke kedua tepi. */
private fun DrawScope.drawMirror(bands: FloatArray, brush: Brush) {
    val total = bands.size * 2 - 1
    val gap = 2.dp.toPx()
    val w = (size.width - gap * (total - 1)) / total
    val r = CornerRadius(w / 2, w / 2)
    val mid = size.height / 2
    for (k in 0 until total) {
        val h = size.height * (FLOOR + (1f - FLOOR) * bands[abs(k - (bands.size - 1))])
        drawRoundRect(brush, Offset(k * (w + gap), mid - h / 2), Size(w, h), r)
    }
}

private fun DrawScope.drawWave(wave: FloatArray, path: Path, brush: Brush) {
    val mid = size.height / 2
    val step = size.width / (wave.size - 1)
    path.rewind()
    for (i in wave.indices) {
        // Meruncing di kedua ujung supaya garisnya tidak terlihat terpotong.
        val edge = sin(PI.toFloat() * i / (wave.size - 1))
        val y = mid - wave[i] * mid * 0.95f * edge
        if (i == 0) path.moveTo(0f, y) else {
            val px = (i - 1) * step
            path.lineTo(px + step, y)
        }
    }
    drawPath(path, brush, alpha = 0.25f, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, brush, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawLed(bands: FloatArray, peaks: FloatArray, low: Color, high: Color) {
    val cols = bands.size / 2
    val rows = 8
    val cell = minOf(size.width / cols, size.height / rows)
    val dot = cell * 0.62f
    val r = CornerRadius(dot * 0.3f, dot * 0.3f)
    val gapX = (size.width - cols * cell) / (cols - 1).coerceAtLeast(1) + cell
    for (c in 0 until cols) {
        val level = max(bands[c * 2], bands[c * 2 + 1]) * rows
        val peak = (max(peaks[c * 2], peaks[c * 2 + 1]) * rows).toInt()
        for (row in 0 until rows) {
            val on = row < level || (row == peak && peak > 0)
            val color = if (on) lerp(low, high, row / (rows - 1f)) else Color.White.copy(alpha = 0.07f)
            drawRoundRect(color, Offset(c * gapX + (cell - dot) / 2, size.height - (row + 1) * size.height / rows + (size.height / rows - dot) / 2), Size(dot, dot), r)
        }
    }
}

/** Hero dari Mode Swipe menari mengikuti ketukan: yang genap melompat di satu ketukan, yang ganjil di ketukan berikutnya. */
@Composable
private fun DancingHeroes(stage: MusicStageState, accent: Color, modifier: Modifier) {
    val cast = remember {
        with(HeroSwipeAssets) { listOf(IDLE_SPIDER_MAN, IDLE_CAPTAIN_AMERICA, IDLE_IRON_MAN_STANDING, IDLE_HULK, IDLE_THOR, IDLE_BLACK_PANTHER, IDLE_BLACK_WIDOW, IDLE_SCARLET_WITCH) }
    }
    val images = cast.map { ImageBitmap.imageResource(it.drawableRes) }
    Box(
        modifier.fillMaxSize().graphicsLayer().drawBehind {
            val now = stage.frame()
            val tallest = cast.maxOf { it.frameHeight }
            // Kelipatan bulat supaya pikselnya tetap tajam.
            val pixel = (size.height * 0.92f / (tallest + 8)).toInt().coerceAtLeast(1)
            var shown = 0
            var width = 0
            while (shown < cast.size && width + cast[shown].frameWidth * pixel <= size.width) { width += cast[shown].frameWidth * pixel; shown++ }
            val gap = if (shown > 1) ((size.width - width) / (shown - 1)).coerceAtMost(26.dp.toPx()) else 0f
            var x = (size.width - width - gap * (shown - 1)) / 2
            val ms = now / 1_000_000L
            val bass = stage.spectrum.bass
            for (i in 0 until shown) {
                val spec = cast[i]
                val turn = (stage.spectrum.beats + i) % 2 == 0
                val hop = stage.spectrum.pulse * (if (turn) 8f else 2.5f) * pixel
                val sway = sin(ms / 330f + i * 0.9f) * bass * 3f * pixel
                val frame = ((ms / (if (bass > 0.02f) 90 else 150) + i * 5) % spec.frameCount).toInt()
                val w = spec.frameWidth * pixel
                val h = spec.frameHeight * pixel
                val shadow = w * (0.62f - 0.25f * stage.spectrum.pulse * (if (turn) 1f else 0.3f))
                drawOval(accent.copy(alpha = 0.35f), Offset(x + (w - shadow) / 2, size.height - 4.dp.toPx()), Size(shadow, 4.dp.toPx()))
                drawImage(
                    images[i],
                    srcOffset = IntOffset(frame * spec.frameWidth, 0), srcSize = IntSize(spec.frameWidth, spec.frameHeight),
                    dstOffset = IntOffset((x + sway).toInt(), (size.height - 2.dp.toPx() - h - hop).toInt()), dstSize = IntSize(w, h),
                    filterQuality = FilterQuality.None
                )
                x += w + gap
            }
        }
    )
}

/** Cincin batang di sekeliling piringan: bass di atas, nada tinggi di bawah, kiri-kanan simetris. */
internal fun DrawScope.drawSpectrumRing(stage: MusicStageState, inner: Float, length: Float, accent: Color, second: Color) {
    val bands = stage.spectrum.bands
    val n = bands.size
    val total = n * 2
    val stroke = (2 * PI.toFloat() * inner / total * 0.55f).coerceAtMost(5.dp.toPx())
    for (k in 0 until total) {
        val b = if (k < n) k else total - 1 - k
        val a = -PI.toFloat() / 2 + 2 * PI.toFloat() * (k + 0.5f) / total
        val len = length * (0.06f + 0.94f * bands[b])
        val c = cos(a); val s = sin(a)
        drawLine(
            lerp(accent, second, b / (n - 1f)),
            Offset(center.x + c * inner, center.y + s * inner),
            Offset(center.x + c * (inner + len), center.y + s * (inner + len)),
            strokeWidth = stroke, cap = StrokeCap.Round
        )
    }
}
