package id.hpdealfinder.ui.music

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import id.hpdealfinder.ui.motion.AMBIENT_FPS
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberSteppedPhase
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Palet gelap premium untuk seluruh bagian Musik (tidak memengaruhi tema halaman lain). */
internal object MusicColors {
    val Background = Color(0xFF07080D)
    val Surface = Color(0xFF11131C)
    val Glass = Color.White.copy(alpha = 0.07f)
    val GlassStrong = Color.White.copy(alpha = 0.12f)
    val Stroke = Color.White.copy(alpha = 0.14f)
    val Text = Color(0xFFF4F5FA)
    val TextDim = Color(0xFFBCC0D0)
    val TextFaint = Color(0xFF9A9FB6)
    val DefaultAccent = Color(0xFF8B7CFF)
    val SecondAccent = Color(0xFF2FD3C5)
    val Danger = Color(0xFFFF6B7A)
}

/** Permukaan kaca: tembus pandang, kilau tipis di atas, garis tepi halus. */
@Composable
internal fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (strong) MusicColors.GlassStrong else MusicColors.Glass,
                        Color.White.copy(alpha = if (strong) 0.06f else 0.03f)
                    )
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f)))
                ),
                shape
            ),
        content = content
    )
}

/** Warna aksen dan versi buram dari satu sampul. Dihitung sekali lalu dipakai bersama semua layar musik. */
@Immutable
internal class ArtworkMood(val accent: Color, val soft: ImageBitmap?, val scrim: Float)

private val DefaultMood = ArtworkMood(MusicColors.DefaultAccent, null, scrimFor(MusicColors.DefaultAccent, MusicColors.Background))

/**
 * Seberapa kuat latar harus digelapkan supaya teks abu-abu di atasnya tetap terbaca (kontras sekitar 4,5:1).
 * Sampul gelap nyaris tidak disentuh, sampul terang digelapkan lebih banyak.
 */
internal fun scrimFor(accent: Color, brightest: Color): Float {
    val second = lerp(accent, MusicColors.SecondAccent, 0.6f)
    val worst = lerp(lerp(lerp(MusicColors.Background, brightest, SOFT_ALPHA), accent, BLOB_ALPHA), second, BLOB_ALPHA * 0.35f)
    var scrim = 0f
    while (scrim < 0.8f && lerp(worst, MusicColors.Background, scrim).luminance() > 0.052f) scrim += 0.02f
    return scrim
}

private const val SOFT_ALPHA = 0.5f
private const val BLOB_ALPHA = 0.55f

private val moods = object : LinkedHashMap<String, ArtworkMood>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkMood>?) = size > 24
}

@Composable
internal fun rememberArtworkMood(url: String?): ArtworkMood {
    val context = LocalContext.current
    var mood by remember { mutableStateOf(synchronized(moods) { moods[url.orEmpty()] } ?: DefaultMood) }
    LaunchedEffect(url) {
        mood = if (url.isNullOrBlank()) DefaultMood else synchronized(moods) { moods[url] }
            ?: loadMood(context, url)?.also { synchronized(moods) { moods[url] = it } } ?: DefaultMood
    }
    return mood
}

/** Warna aksen dari sampul (rata-rata piksel jenuh), dianimasikan saat lagu berganti. */
@Composable
internal fun rememberArtworkAccent(url: String?): Color {
    val animated by animateColorAsState(rememberArtworkMood(url).accent, animationSpec = tween(900), label = "accent")
    return animated
}

private suspend fun loadMood(context: Context, url: String): ArtworkMood? {
    val n = 40
    val request = ImageRequest.Builder(context).data(url).size(n).allowHardware(false).build()
    val result = runCatching { context.imageLoader.execute(request) }.getOrNull() as? SuccessResult ?: return null
    return withContext(Dispatchers.Default) {
        val bmp = runCatching { result.drawable.toBitmap(n, n, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return@withContext null
        val pixels = IntArray(n * n).also { bmp.getPixels(it, 0, n, 0, 0, n, n) }
        val accent = accentFromPixels(pixels) ?: MusicColors.DefaultAccent
        val soft = softenPixels(IntArray(pixels.size) { vivid(pixels[it]) }, n, n, 5)
        val brightest = Color(soft.maxBy { Color(it).luminance() })
        ArtworkMood(accent, Bitmap.createBitmap(soft, n, n, Bitmap.Config.ARGB_8888).asImageBitmap(), scrimFor(accent, brightest))
    }
}

/** Naikkan kejenuhan 1,5x: warna latar sudah dibuat redup, tanpa ini hasilnya cokelat kusam. */
private fun vivid(c: Int): Int {
    val r = c shr 16 and 0xFF; val g = c shr 8 and 0xFF; val b = c and 0xFF
    val grey = 0.30f * r + 0.59f * g + 0.11f * b
    fun up(v: Int) = (grey + (v - grey) * 1.5f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (up(r) shl 16) or (up(g) shl 8) or up(b)
}

/** Buramkan gambar kecil (tiga kali rata-rata kotak, hasilnya mendekati blur Gauss). */
internal fun softenPixels(pixels: IntArray, w: Int, h: Int, radius: Int): IntArray {
    var src = pixels.copyOf()
    var dst = IntArray(pixels.size)
    fun pass(count: Int, length: Int, index: (line: Int, i: Int) -> Int) {
        val span = radius * 2 + 1
        for (line in 0 until count) {
            var r = 0; var g = 0; var b = 0
            for (k in -radius..radius) {
                val c = src[index(line, k.coerceIn(0, length - 1))]
                r += c shr 16 and 0xFF; g += c shr 8 and 0xFF; b += c and 0xFF
            }
            for (i in 0 until length) {
                dst[index(line, i)] = (0xFF shl 24) or ((r / span) shl 16) or ((g / span) shl 8) or (b / span)
                val add = src[index(line, (i + radius + 1).coerceAtMost(length - 1))]
                val drop = src[index(line, (i - radius).coerceAtLeast(0))]
                r += (add shr 16 and 0xFF) - (drop shr 16 and 0xFF)
                g += (add shr 8 and 0xFF) - (drop shr 8 and 0xFF)
                b += (add and 0xFF) - (drop and 0xFF)
            }
        }
        val t = src; src = dst; dst = t
    }
    repeat(3) {
        pass(h, w) { y, x -> y * w + x }
        pass(w, h) { x, y -> y * w + x }
    }
    return src
}

/**
 * Latar dinamis: sampul lagu yang diburamkan ditambah gumpalan warna aksen yang bergerak pelan.
 * Sampulnya diburamkan sekali saja dalam ukuran 40x40 lalu dibesarkan; blur satu layar penuh di tiap frame
 * adalah salah satu penyebab bagian Musik terasa berat.
 */
@Composable
internal fun DynamicBackdrop(
    artworkUrl: String?,
    accent: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true
) {
    val mood = rememberArtworkMood(artworkUrl)
    val soft = mood.soft
    val scrim = animateFloatAsState(mood.scrim, tween(900), label = "scrim")
    val shown = remember { mutableStateOf(soft) }
    val old = remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(soft) {
        if (soft === shown.value) return@LaunchedEffect
        old.value = shown.value
        shown.value = soft
        fade.snapTo(0f)
        fade.animateTo(1f, tween(900))
        old.value = null
    }
    val reduceMotion = rememberReduceMotion()
    val phase = if (animate && !reduceMotion) rememberSteppedPhase(periodMs = 18_000, fps = AMBIENT_FPS) else null
    Box(modifier.fillMaxSize().background(MusicColors.Background)) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val full = IntSize(size.width.toInt(), size.height.toInt())
            old.value?.let { drawImage(it, dstSize = full, alpha = SOFT_ALPHA * (1f - fade.value), filterQuality = FilterQuality.Low) }
            shown.value?.let { drawImage(it, dstSize = full, alpha = SOFT_ALPHA * fade.value, filterQuality = FilterQuality.Low) }
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val p = (phase?.value ?: 0.1f) * 2 * Math.PI.toFloat()
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.65f
            fun blob(c: Color, cx: Float, cy: Float, alpha: Float) = drawCircle(
                Brush.radialGradient(listOf(c.copy(alpha = alpha), Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r, center = Offset(cx, cy)
            )
            // Kelipatan bulat dari p: gerakannya menyambung tanpa lompatan saat fase kembali ke awal.
            blob(accent, w * (0.2f + 0.15f * cos(p)), h * (0.12f + 0.08f * sin(p)), BLOB_ALPHA)
            blob(lerp(accent, MusicColors.SecondAccent, 0.6f), w * (0.85f + 0.1f * sin(p)), h * (0.45f + 0.1f * cos(p)), 0.30f)
            blob(lerp(accent, Color(0xFFFF5C8A), 0.5f), w * (0.3f + 0.2f * sin(2 * p)), h * (0.95f + 0.05f * cos(p)), 0.22f)
            drawRect(MusicColors.Background.copy(alpha = scrim.value))
            // Gelap di bawah supaya teks & kontrol selalu terbaca.
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, MusicColors.Background.copy(alpha = 0.85f)), startY = h * 0.35f))
        }
    }
}

/** Pilih warna yang paling "hidup" dari kumpulan piksel ARGB; null bila semuanya abu-abu. */
internal fun accentFromPixels(pixels: IntArray): Color? {
    var rs = 0.0; var gs = 0.0; var bs = 0.0; var ws = 0.0
    for (p in pixels) {
        val r = (p shr 16 and 0xFF) / 255.0
        val g = (p shr 8 and 0xFF) / 255.0
        val b = (p and 0xFF) / 255.0
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val sat = if (max == 0.0) 0.0 else (max - min) / max
        val weight = sat * sat * (0.2 + max)
        rs += r * weight; gs += g * weight; bs += b * weight; ws += weight
    }
    if (ws < 1e-3) return null
    var r = rs / ws; var g = gs / ws; var b = bs / ws
    // Terangkan sedikit supaya cocok di atas latar gelap.
    val max = maxOf(r, g, b).coerceAtLeast(1e-3)
    val boost = (0.85 / max).coerceIn(1.0, 2.2)
    r = (r * boost).coerceIn(0.0, 1.0); g = (g * boost).coerceIn(0.0, 1.0); b = (b * boost).coerceIn(0.0, 1.0)
    return Color(r.toFloat(), g.toFloat(), b.toFloat())
}

/** Sampul dengan cadangan ikon disk bila gambar tidak ada / gagal dimuat. */
@Composable
internal fun CoverImage(url: String?, size: Dp, corner: Dp, modifier: Modifier = Modifier, circle: Boolean = false) {
    val shape = if (circle) CircleShape else RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF262A3B), Color(0xFF151824)))),
        contentAlignment = Alignment.Center
    ) {
        Icon(MusicIcons.Disc, contentDescription = null, tint = MusicColors.TextFaint, modifier = Modifier.size(size * 0.4f))
        if (!url.isNullOrBlank()) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}
