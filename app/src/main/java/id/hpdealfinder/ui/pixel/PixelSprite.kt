package id.hpdealfinder.ui.pixel

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.motion.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Strip sprite horizontal hasil Pixelbolt (lihat art/pixelbolt/). */
class PixelSpriteSpec(
    @DrawableRes val drawableRes: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val durationsMs: IntArray,
    val loop: Boolean,
    /** Banyak gambar per baris di lembarnya; bawaannya satu baris panjang. */
    val columns: Int = durationsMs.size
) {
    val frameCount: Int get() = durationsMs.size

    /** Pojok kiri atas gambar ke-[frame] di lembarnya. */
    fun offset(frame: Int) = IntOffset(frame % columns * frameWidth, frame / columns * frameHeight)
}

/**
 * Memutar sprite pixel art dengan piksel tajam (tanpa blur). [fill] = isi penuh area (dipotong),
 * selain itu muat utuh di tengah. Animasi mati otomatis bila "Hapus animasi" aktif.
 */
@Composable
fun PixelSprite(
    spec: PixelSpriteSpec,
    modifier: Modifier = Modifier,
    playing: Boolean = true,
    fill: Boolean = false,
    playKey: Any? = Unit,
    onFinished: () -> Unit = {}
) {
    val image: ImageBitmap = ImageBitmap.imageResource(spec.drawableRes)
    val reduceMotion = rememberReduceMotion()
    val finished by rememberUpdatedState(onFinished)
    var frame by remember(spec, playKey) { mutableIntStateOf(0) }

    LaunchedEffect(spec, playKey, playing, reduceMotion) {
        if (!playing || spec.frameCount <= 1) return@LaunchedEffect
        if (reduceMotion) {
            if (!spec.loop) finished()
            return@LaunchedEffect
        }
        while (isActive) {
            delay(spec.durationsMs[frame].toLong().coerceAtLeast(16L))
            val next = frame + 1
            if (next >= spec.frameCount) {
                if (spec.loop) {
                    frame = 0
                } else {
                    finished()
                    break
                }
            } else {
                frame = next
            }
        }
    }

    Canvas(modifier = modifier) {
        val fw = spec.frameWidth.toFloat()
        val fh = spec.frameHeight.toFloat()
        val scale = if (fill) max(size.width / fw, size.height / fh) else min(size.width / fw, size.height / fh)
        val dw = (fw * scale).roundToInt().coerceAtLeast(1)
        val dh = (fh * scale).roundToInt().coerceAtLeast(1)
        drawImage(
            image = image,
            srcOffset = spec.offset(frame),
            srcSize = IntSize(spec.frameWidth, spec.frameHeight),
            dstOffset = IntOffset(((size.width - dw) / 2f).roundToInt(), ((size.height - dh) / 2f).roundToInt()),
            dstSize = IntSize(dw, dh),
            filterQuality = FilterQuality.None
        )
    }
}

/**
 * Kemiringan HP (-1..1) dari sensor gravitasi, hanya aktif selama composable terlihat.
 * Dipakai untuk efek paralaks 2.5D.
 */
@Composable
fun rememberDeviceTilt(enabled: Boolean = true): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(context, enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = (-event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val y = ((event.values[1] - 6.5f) / 9.81f).coerceIn(-1f, 1f)
                tilt.value = Offset(x, y)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled && sensor != null) {
            manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { manager?.unregisterListener(listener) }
    }
    return tilt
}

/**
 * Adegan Natal pixel 2.5D: langit (jauh), kado memantul (tengah), salju (dekat).
 * Tiap lapisan bergeser berbeda saat HP dimiringkan, sehingga terasa berkedalaman.
 */
@Composable
fun ChristmasParallaxScene(modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val tilt by rememberDeviceTilt(enabled = !reduceMotion)
    val spec = spring<Float>(dampingRatio = 0.8f, stiffness = 60f)
    val tx by animateFloatAsState(tilt.x, spec, label = "tiltX")
    val ty by animateFloatAsState(tilt.y, spec, label = "tiltY")

    Box(modifier = modifier.clip(RoundedCornerShape(20.dp))) {
        PixelSprite(
            spec = PixelArtAssets.CHRISTMAS_SKY,
            fill = true,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = 1.1f
                    scaleY = 1.1f
                    translationX = -tx * 5.dp.toPx()
                    translationY = -ty * 3.dp.toPx()
                }
        )
        PixelSprite(
            spec = PixelArtAssets.CHRISTMAS_GIFT,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxHeight(0.72f)
                .aspectRatio(1f)
                .graphicsLayer {
                    translationX = tx * 10.dp.toPx()
                    translationY = ty * 4.dp.toPx()
                }
        )
        PixelSprite(
            spec = PixelArtAssets.SNOWFALL,
            fill = true,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = 1.2f
                    scaleY = 1.2f
                    translationX = tx * 18.dp.toPx()
                    translationY = ty * 8.dp.toPx()
                }
        )
    }
}

/** Ikon pixel per kategori Radar Global. */
fun intelCategorySprite(categoryName: String): PixelSpriteSpec = when (categoryName) {
    "AI" -> PixelArtAssets.ICON_AI
    "LINUX" -> PixelArtAssets.ICON_LINUX
    "GITHUB" -> PixelArtAssets.ICON_GITHUB
    "SECURITY" -> PixelArtAssets.ICON_SECURITY
    "MOBILE" -> PixelArtAssets.ICON_MOBILE
    "HARDWARE" -> PixelArtAssets.ICON_HARDWARE
    "DEV" -> PixelArtAssets.ICON_DEV
    "SCIENCE" -> PixelArtAssets.ICON_SCIENCE
    "GAMING" -> PixelArtAssets.ICON_GAMING
    else -> PixelArtAssets.ICON_TECH
}

/**
 * Percikan pixel (Pixelbolt coin-sparkle) yang diputar sekali tiap [saved] berubah menjadi true.
 * Tidak menangkap sentuhan; tidak muncul saat pertama kali tampil.
 */
@Composable
fun SaveSparkleOverlay(saved: Boolean, modifier: Modifier = Modifier) {
    var burst by remember { mutableIntStateOf(0) }
    var previous by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) {
        if (saved && !previous) burst++
        previous = saved
    }
    if (burst > 0) {
        var visible by remember(burst) { mutableStateOf(true) }
        if (visible) {
            PixelSprite(
                spec = PixelArtAssets.SAVE_SPARKLE,
                playKey = burst,
                modifier = modifier,
                onFinished = { visible = false }
            )
        }
    }
}
