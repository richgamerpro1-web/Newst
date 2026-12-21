package id.hpdealfinder.ui.music

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlin.math.cos
import kotlin.math.sin

/** Palet gelap premium untuk seluruh bagian Musik (tidak memengaruhi tema halaman lain). */
internal object MusicColors {
    val Background = Color(0xFF07080D)
    val Surface = Color(0xFF11131C)
    val Glass = Color.White.copy(alpha = 0.07f)
    val GlassStrong = Color.White.copy(alpha = 0.12f)
    val Stroke = Color.White.copy(alpha = 0.14f)
    val Text = Color(0xFFF4F5FA)
    val TextDim = Color(0xFFA7ABBE)
    val TextFaint = Color(0xFF6E7289)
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

/**
 * Latar dinamis: sampul lagu dibesarkan dan diburamkan (blur nyata di Android 12+, di bawahnya hanya
 * diredupkan) ditambah gumpalan gradien warna aksen yang bergerak pelan.
 */
@Composable
internal fun DynamicBackdrop(
    artworkUrl: String?,
    accent: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "backdrop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val p = if (animate) phase else 0.6f
    Box(modifier.fillMaxSize().background(MusicColors.Background)) {
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(70.dp)
                    .alpha(0.45f)
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.65f
            fun blob(c: Color, cx: Float, cy: Float, alpha: Float) = drawCircle(
                Brush.radialGradient(listOf(c.copy(alpha = alpha), Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r, center = Offset(cx, cy)
            )
            blob(accent, w * (0.2f + 0.15f * cos(p)), h * (0.12f + 0.08f * sin(p)), 0.55f)
            blob(lerp(accent, MusicColors.SecondAccent, 0.6f), w * (0.85f + 0.1f * sin(p * 0.7f)), h * (0.45f + 0.1f * cos(p)), 0.30f)
            blob(lerp(accent, Color(0xFFFF5C8A), 0.5f), w * (0.3f + 0.2f * sin(p * 1.3f)), h * (0.95f + 0.05f * cos(p)), 0.22f)
            // Gelap di bawah supaya teks & kontrol selalu terbaca.
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, MusicColors.Background.copy(alpha = 0.85f)), startY = h * 0.35f))
        }
    }
}

/** Warna aksen dari sampul (rata-rata piksel jenuh), dianimasikan saat lagu berganti. */
@Composable
internal fun rememberArtworkAccent(url: String?): Color {
    val context = LocalContext.current
    var target by remember { mutableStateOf(MusicColors.DefaultAccent) }
    LaunchedEffect(url) {
        target = url?.let { extractAccent(context, it) } ?: MusicColors.DefaultAccent
    }
    val animated by animateColorAsState(target, animationSpec = tween(900), label = "accent")
    return animated
}

private suspend fun extractAccent(context: Context, url: String): Color? {
    val request = ImageRequest.Builder(context).data(url).size(48).allowHardware(false).build()
    val result = runCatching { context.imageLoader.execute(request) }.getOrNull() as? SuccessResult ?: return null
    val bmp: Bitmap = runCatching { result.drawable.toBitmap(48, 48, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
    return accentFromPixels(IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) })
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
