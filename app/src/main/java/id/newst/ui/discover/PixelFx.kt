package id.newst.ui.discover

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import id.newst.pixelengine.data.HeroFxSheet
import id.newst.pixelengine.data.HeroSheetLoader
import androidx.compose.ui.graphics.graphicsLayer
import id.newst.ui.glasmio.GlasmioTheme
import id.newst.ui.motion.LocalAmbientPaused
import id.newst.ui.motion.msToNextStep
import id.newst.ui.motion.rememberReduceMotion
import kotlinx.coroutines.delay
import java.lang.ref.SoftReference
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.math.roundToInt

/** Id sheet pixelfx (MIT, patch-gg/pixelfx) di assets/hero/fx. */
object PixelFxId {
    const val GEM = "gem-spin"
    const val CONFETTI = "confetti"
    const val HOLOGRAM = "hologram"
    const val CAMPFIRE = "campfire"
    const val BEAM = "arcane-beam"
    const val LIGHTNING = "chain-lightning"
    const val DISINTEGRATE = "disintegrate"
    const val SHIELD = "shield-block"
    const val PORTAL = "portal"
}

/**
 * Pendaran di sheet dibuat untuk latar gelap; di tema terang ia menjadi noda abu-abu. Filter ini membuang piksel yang
 * lebih bening dari setengah dan membiarkan sisanya, jadi gambar tampil langsung di latar aplikasi tanpa kotak gelap.
 */
private val WithoutGlow = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 2f, -255f
        )
    )
)

/** SoftReference: sheet dipakai bersama antar-elemen, tetapi boleh dibuang sistem saat RAM sempit. */
private val fxCache = ConcurrentHashMap<String, SoftReference<HeroFxSheet>>()

/**
 * Memutar satu efek pixelfx. Gambar tetap tajam (nearest-neighbor) dan berhenti di frame tengah
 * bila pengguna mematikan animasi. [playKey] baru = efek sekali-jalan diputar ulang dari awal.
 * [once] = efek yang biasanya berputar terus pun hanya dimainkan satu putaran.
 */
@Composable
fun PixelFx(
    id: String,
    modifier: Modifier = Modifier,
    playKey: Any = Unit,
    once: Boolean = false,
    onFinished: () -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val reduceMotion = rememberReduceMotion()
    val finished by rememberUpdatedState(onFinished)
    val sheet by produceState(initialValue = fxCache[id]?.get(), id) {
        if (value == null) {
            value = HeroSheetLoader.loadFx(context, id)?.also { fxCache[id] = SoftReference(it) }
            // Aset gagal dimuat: jangan biarkan pemanggil menunggu efek yang tidak pernah selesai.
            if (value == null) finished()
        }
    }
    var frameIndex by remember(id, playKey) { mutableIntStateOf(0) }
    var done by remember(id, playKey) { mutableStateOf(false) }

    val paused = LocalAmbientPaused.current
    LaunchedEffect(sheet, playKey, reduceMotion, paused) {
        val s = sheet ?: return@LaunchedEffect
        val loop = s.loop && !once
        if (paused && loop) return@LaunchedEffect
        if (reduceMotion) {
            if (loop) frameIndex = s.frames.size / 2 else { done = true; finished() }
            return@LaunchedEffect
        }
        val start = withFrameMillis { it }
        while (true) {
            val elapsed = withFrameMillis { it } - start
            val raw = (elapsed * s.fps / 1000L).toInt()
            if (loop) {
                frameIndex = raw % s.frames.size
            } else if (raw >= s.frames.size) {
                done = true
                finished()
                break
            } else {
                frameIndex = raw
            }
            // Tidur sampai frame sprite berikutnya, bukan meminta frame di setiap vsync.
            delay(msToNextStep(elapsed, (1000L / s.fps).coerceAtLeast(1L)))
        }
    }

    val filter = if (GlasmioTheme.colors.isDark) null else WithoutGlow
    Canvas(modifier.graphicsLayer()) {
        val s = sheet ?: return@Canvas
        if (done) return@Canvas
        val f = s.frames[frameIndex.coerceIn(0, s.frames.lastIndex)]
        val scale = min(size.width / f.width, size.height / f.height)
        val w = (f.width * scale).roundToInt()
        val h = (f.height * scale).roundToInt()
        drawImage(
            image = s.image,
            srcOffset = IntOffset(f.x, f.y),
            srcSize = IntSize(f.width, f.height),
            dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
            dstSize = IntSize(w, h),
            colorFilter = filter,
            filterQuality = FilterQuality.None
        )
    }
}
