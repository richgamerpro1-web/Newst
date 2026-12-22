package id.hpdealfinder.ui.motion

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cahaya aurora yang bergerak pelan di belakang header kaca. Header Glasmio membiaskan lapisan ini,
 * jadi warnanya hanya terlihat sebagai pendar lembut; warna utama aplikasi tidak berubah.
 */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier, tint: Color = Color(0xFF2997FF)) {
    val reduceMotion = rememberReduceMotion()
    // Ikuti tema aplikasi (bisa dipaksa Terang/Gelap di Pengaturan), bukan tema sistem.
    val dark = GlasmioTheme.colors.isDark
    val alpha = if (dark) 0.34f else 0.26f
    val t = if (reduceMotion) {
        0.2f
    } else {
        val transition = rememberInfiniteTransition(label = "aurora")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Restart),
            label = "auroraPhase"
        )
        v
    }
    val blobs = listOf(tint, tint.copy(red = tint.blue, blue = tint.red), tint)
    Canvas(modifier = modifier) {
        val a = 2f * PI.toFloat() * t
        blobs.forEachIndexed { i, c ->
            val phase = a + i * 2.1f
            val center = Offset(
                x = size.width * (0.5f + 0.38f * cos(phase)),
                y = size.height * (0.45f + 0.25f * sin(phase * 1.3f))
            )
            val radius = size.width * (0.55f + 0.08f * sin(phase * 0.7f))
            drawCircle(
                brush = Brush.radialGradient(listOf(c.copy(alpha = alpha), Color.Transparent), center, radius),
                radius = radius,
                center = center
            )
        }
    }
}

/** Kilau holografik yang menyapu elemen (dipakai pada label promo "Hot"). Pasang setelah clip. */
fun Modifier.holoSheen(enabled: Boolean = true): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    if (!enabled || reduceMotion) return@composed this
    val transition = rememberInfiniteTransition(label = "holo")
    val x by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(2_600, easing = LinearEasing), RepeatMode.Restart),
        label = "holoX"
    )
    this.drawWithContent {
        drawContent()
        val bandStart = size.width * x
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x66FF7AD9),
                    Color(0x8079E6FF),
                    Color(0x66FFF27A),
                    Color.Transparent
                ),
                start = Offset(bandStart - size.height * 2f, 0f),
                end = Offset(bandStart, size.height)
            )
        )
    }
}
