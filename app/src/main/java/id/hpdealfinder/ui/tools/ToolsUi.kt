package id.hpdealfinder.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberTapHaptic
import id.hpdealfinder.ui.motion.tabularNumbers
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min

/** Ikon khusus Alat, bergaya garis sama dengan MhIcons (digambar sendiri). */
object ToolIcons {
    private fun icon(name: String, vararg d: String): ImageVector {
        val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (p in d) {
            b.addPath(
                pathData = addPathNodes(p), stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
            )
        }
        return b.build()
    }

    val Calculator by lazy { icon("ToolCalculator", "M6 2.500h12a1.500 1.500 0 0 1 1.500 1.500v16a1.500 1.500 0 0 1-1.500 1.500H6A1.500 1.500 0 0 1 4.500 20V4A1.500 1.500 0 0 1 6 2.500Z", "M8 6.500h8v3H8Z", "M8.300 13.500h.01", "M12 13.500h.01", "M15.700 13.500h.01", "M8.300 17.500h.01", "M12 17.500h.01", "M15.700 17.500h.01") }
    val Percent by lazy { icon("ToolPercent", "M19 5 5 19", "M7 4.500a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5Z", "M17 14.500a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5Z") }
    val Wheel by lazy { icon("ToolWheel", "M12 3.500a9 9 0 1 0 0 18a9 9 0 1 0 0-18Z", "M12 3.500v18", "M4.200 8l15.600 9", "M19.800 8 4.200 17", "M10.300 1.500h3.400L12 4.500Z") }
    val Scratch by lazy { icon("ToolScratch", "M4 5h16a1.500 1.500 0 0 1 1.500 1.500v11A1.500 1.500 0 0 1 20 19H4a1.500 1.500 0 0 1-1.500-1.500v-11A1.500 1.500 0 0 1 4 5Z", "M6 14.500l3-5.500 1.500 5 3-5.500 1.500 5 3-4.500") }
    val Pencil by lazy { icon("ToolPencil", "M4 20l1-4.500L16.500 4a2 2 0 0 1 2.800 0l.7.700a2 2 0 0 1 0 2.800L8.500 19Z", "M14 6.500l3.500 3.500") }
}

/** Kartu putih/gelap standar untuk isi Alat. */
@Composable
internal fun ToolCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth(), content = content)

@Composable
internal fun ToolButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true
) {
    val haptic = rememberTapHaptic()
    val content = if (primary) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .pressScale(0.95f)
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (primary) CategoryStyles.Promo.brush else SolidColor(MaterialTheme.colorScheme.surfaceVariant))
            .clickable(enabled = enabled, role = Role.Button) { haptic(); onClick() }
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Pil kecil yang bisa dipilih atau ditekan. */
@Composable
internal fun ToolChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    val haptic = rememberTapHaptic()
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) scheme.background else scheme.onSurface,
        maxLines = 1,
        modifier = modifier
            .pressScale(0.93f)
            .clip(CircleShape)
            .background(if (selected) scheme.onBackground else scheme.surfaceVariant)
            .clickable(role = Role.Button) { haptic(); onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    )
}

private fun digitAt(value: Long, place: Int): Int {
    var v = value
    repeat(place) { v /= 10 }
    return (v % 10).toInt()
}

/**
 * Nominal rupiah yang tiap angkanya bergulir sendiri ke angka baru seperti meteran. Gerakannya hanya di fase gambar,
 * jadi menggeser slider tidak menyusun ulang layar untuk animasinya.
 */
@Composable
internal fun RollingMoney(value: Long, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 16)
    val full = style.tabularNumbers().copy(color = color)
    val glyphs = remember(full, measurer) { ("0123456789.".map { it.toString() } + "Rp").map { measurer.measure(it, full) } }
    val wheels = remember { FloatArray(MAX_MONEY_DIGITS + 2) { digitAt(value, it).toFloat() } }
    val tick = remember { mutableIntStateOf(0) }
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(value, reduceMotion) {
        var last = 0L
        while (true) {
            var moving = false
            val now = if (reduceMotion) 0L else withFrameNanos { it }
            val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            for (k in wheels.indices) {
                val target = digitAt(value, k)
                // Jalan terpendek: 9 ke 0 cukup satu langkah, bukan mundur sembilan langkah.
                val left = (target - wheels[k] + 5f).mod(10f) - 5f
                if (reduceMotion || abs(left) < 0.01f) wheels[k] = target.toFloat() else {
                    wheels[k] = (wheels[k] + left * (1f - exp(-dt / (0.07f + 0.012f * k)))).mod(10f)
                    moving = true
                }
            }
            tick.intValue++
            if (!moving) break
        }
    }
    val height = with(LocalDensity.current) { glyphs[0].size.height.toDp() }
    val digits = value.toString().length
    Canvas(modifier.fillMaxWidth().height(height).graphicsLayer().semantics { text = AnnotatedString(rupiah(value)) }) {
        tick.intValue
        val cell = glyphs[0].size.width.toFloat()
        val h = glyphs[0].size.height.toFloat()
        val dot = glyphs[10].size.width.toFloat()
        val prefix = glyphs[11].size.width + cell * 0.12f
        val total = prefix + digits * cell + (digits - 1) / 3 * dot
        val fit = min(1f, size.width / total)
        scale(fit, pivot = Offset(0f, h)) {
            drawText(glyphs[11])
            var x = prefix
            for (k in digits - 1 downTo 0) {
                val at = floor(wheels[k])
                val shift = wheels[k] - at
                clipRect(x, 0f, x + cell, h) {
                    drawText(glyphs[at.toInt() % 10], topLeft = Offset(x, -shift * h))
                    if (shift > 0f) drawText(glyphs[(at.toInt() + 1) % 10], topLeft = Offset(x, (1f - shift) * h))
                }
                x += cell
                if (k > 0 && k % 3 == 0) { drawText(glyphs[10], topLeft = Offset(x, 0f)); x += dot }
            }
        }
    }
}

/** Warna roda & batang rincian. Semuanya cukup gelap untuk teks putih. */
internal val ToolPalette = listOf(
    Color(0xFFC2261B), Color(0xFFC54C0B), Color(0xFFA26700), Color(0xFF4F7A12), Color(0xFF12824C), Color(0xFF0B7A75),
    Color(0xFF1C70BE), Color(0xFF1F4FD8), Color(0xFF4B2FD0), Color(0xFF9A2FC4), Color(0xFFB3247F), Color(0xFFC92F5C)
)

internal fun softGlow(color: Color): Brush = Brush.radialGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent))
