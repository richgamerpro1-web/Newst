package id.hpdealfinder.ui.motion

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
    val phaseState = if (reduceMotion) null else rememberSteppedPhase(periodMs = 16_000, fps = AMBIENT_FPS)
    val blobs = listOf(tint, tint.copy(red = tint.blue, blue = tint.red), tint)
    Canvas(modifier = modifier) {
        val t = phaseState?.value ?: 0.2f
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
    val phase by rememberSteppedPhase(periodMs = 2_600, fps = ACCENT_FPS)
    this.drawWithContent {
        drawContent()
        val bandStart = size.width * (-1f + 3f * phase)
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
