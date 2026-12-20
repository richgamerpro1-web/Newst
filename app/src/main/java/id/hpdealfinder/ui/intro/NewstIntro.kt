package id.hpdealfinder.ui.intro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.rememberReduceMotion

private const val WORDMARK = "MallHunt AI"

/**
 * Intro pembuka ±1,9 detik: logo berputar 3D masuk, titik-titik mengorbit seperti planet, huruf nama
 * aplikasi jatuh bergiliran, lalu lingkaran membesar menyingkap aplikasi. Ketuk untuk melewati.
 * Jika "kurangi gerak" aktif, hanya muncul sebentar lalu memudar.
 * Aplikasi di bawahnya sudah dimuat sejak awal, jadi intro tidak menambah waktu tunggu data.
 */
@Composable
fun NewstIntro(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val finish by rememberUpdatedState(onFinished)
    var elapsed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(reduceMotion) {
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            elapsed = now - start
            if (IntroMath.isFinished(elapsed, reduceMotion)) break
        }
        finish()
    }

    val accent = Color(0xFF7B61FF)
    val mint = Color(0xFF00D1C1)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = if (reduceMotion) 1f - IntroMath.window(elapsed, 250, IntroMath.REDUCED_MOTION_MS) else 1f
            }
            .drawWithContent {
                drawContent()
                if (!reduceMotion) {
                    // Lubang lingkaran yang membesar: aplikasi di bawah tersingkap.
                    val r = IntroMath.revealRadius(elapsed, size.width, size.height)
                    if (r > 0f) drawCircle(Color.Black, radius = r, center = center, blendMode = BlendMode.Clear)
                }
            }
            .background(Brush.radialGradient(listOf(Color(0xFF241A55), Color(0xFF0B0C1A))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() }
            .testTag("newst_intro")
    ) {
        // Orbit 3D: titik di belakang logo digambar redup & kecil, di depan besar & terang.
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.34f
            val c = Offset(size.width / 2f, size.height / 2f - 40.dp.toPx())
            val appear = IntroMath.window(elapsed, 100, 600)
            repeat(IntroMath.ORBIT_DOTS) { i ->
                val p = IntroMath.orbitPoint(i, elapsed, radius * (0.6f + 0.4f * appear))
                val depth = (p[2] + 1f) / 2f
                drawCircle(
                    color = if (i % 3 == 0) mint else accent,
                    radius = (2.5f + 5f * depth) * density,
                    center = Offset(c.x + p[0], c.y + p[1]),
                    alpha = appear * (0.25f + 0.75f * depth)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(96.dp)
                    .graphicsLayer {
                        rotationY = if (reduceMotion) 0f else IntroMath.logoRotationY(elapsed)
                        val s = if (reduceMotion) 1f else IntroMath.logoScale(elapsed)
                        scaleX = s
                        scaleY = s
                        cameraDistance = 16f * density
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(accent, Color(0xFFFF5FA2), Color(0xFFFFC145))))
            ) {
                Icon(MhIcons.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(22.dp))
            Row {
                WORDMARK.forEachIndexed { i, ch ->
                    val p = if (reduceMotion) 1f else IntroMath.letterProgress(i, WORDMARK.length, elapsed)
                    Text(
                        text = ch.toString(),
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.graphicsLayer {
                            alpha = p
                            translationY = (1f - p) * -28.dp.toPx()
                            rotationX = (1f - p) * 70f
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Radar promo · AI cloud gratis saja",
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.graphicsLayer { alpha = if (reduceMotion) 1f else IntroMath.subtitleAlpha(elapsed) }
            )
        }
    }
}
