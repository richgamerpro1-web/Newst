package id.hpdealfinder.ui.motion

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Token gerak MallHunt AI: satu sumber durasi & pegas untuk seluruh aplikasi,
 * supaya animasi terasa konsisten (konsep "design tokens").
 */
object MotionTokens {
    const val DURATION_SHORT = 160
    const val DURATION_MEDIUM = 280
    const val DURATION_LONG = 420
    const val STAGGER_STEP_MS = 70L
    const val STAGGER_MAX_ITEMS = 8

    /** Pegas lembut untuk umpan balik sentuhan. */
    val pressSpring = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

    /** Pegas untuk elemen yang masuk ke layar. */
    val enterSpring = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)
}

/**
 * true jika pengguna mematikan animasi di Opsi Pengembang / Aksesibilitas Android
 * ("Hapus animasi"). Semua efek di file ini menghormatinya.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Kartu sedikit mengecil saat ditekan lalu memantul kembali (efek pegas).
 * Tidak memakan event sentuhan, jadi klik pada konten di dalamnya tetap berjalan.
 */
fun Modifier.pressScale(pressedScale: Float = 0.97f): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) pressedScale else 1f,
        animationSpec = MotionTokens.pressSpring,
        label = "pressScale"
    )
    this
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                waitForUpOrCancellation()
                pressed = false
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Elemen muncul berurutan (fade + naik sedikit), seperti efek stagger anime.js / Motion.
 * [animate] = false untuk item yang sudah pernah tampil agar tidak mengulang saat scroll.
 */
fun Modifier.staggeredEntrance(index: Int, animate: Boolean): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    // Keputusan animasi diambil sekali saat item pertama kali tampil; rekomposisi berikutnya tidak memotongnya.
    val shouldAnimate = remember { animate && !reduceMotion }
    val delayMs = remember { index.coerceIn(0, MotionTokens.STAGGER_MAX_ITEMS) * MotionTokens.STAGGER_STEP_MS }
    val progress = remember { Animatable(if (shouldAnimate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (shouldAnimate) {
            delay(delayMs)
            progress.animateTo(1f, MotionTokens.enterSpring)
        }
    }
    this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1.2f)
        alpha = p.coerceAtMost(1f)
        translationY = (1f - p) * 56.dp.toPx()
        val s = 0.92f + 0.08f * p.coerceAtMost(1f)
        scaleX = s
        scaleY = s
    }
}

/** Kilau bergerak untuk skeleton loading. */
fun Modifier.shimmer(): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerShift"
    )
    this.drawWithContent {
        drawContent()
        if (reduceMotion) {
            drawRect(base)
        } else {
            val x = size.width * shift
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(x - size.width * 0.5f, 0f),
                    end = Offset(x, size.height)
                )
            )
        }
    }
}

@Composable
private fun SkeletonBar(width: Dp?, height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .shimmer()
    )
}

/** Kerangka kartu promo selama data pertama sedang diambil (menggantikan layar kosong statis). */
@Composable
fun PromoCardSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .shimmer()
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBar(width = 120.dp, height = 12.dp)
                SkeletonBar(width = 80.dp, height = 10.dp)
            }
        }
        SkeletonBar(width = null, height = 14.dp)
        SkeletonBar(width = 240.dp, height = 14.dp)
        SkeletonBar(width = null, height = 66.dp, modifier = Modifier.clip(RoundedCornerShape(18.dp)))
    }
}

/** Angka yang bergulir naik/turun saat nilainya berubah. */
@Composable
fun AnimatedCount(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = ""
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(tween(MotionTokens.DURATION_MEDIUM, easing = FastOutSlowInEasing)) { h -> if (up) h else -h } +
                fadeIn(tween(MotionTokens.DURATION_MEDIUM))) togetherWith
                (slideOutVertically(tween(MotionTokens.DURATION_SHORT)) { h -> if (up) -h else h } +
                    fadeOut(tween(MotionTokens.DURATION_SHORT)))
        },
        modifier = modifier,
        label = "animatedCount"
    ) { target ->
        Text(text = "$target$suffix", style = style.tabularNumbers(), color = color)
    }
}

/** Ikon "bernapas" pelan, dipakai di tampilan kosong agar layar tidak terasa mati. */
fun Modifier.breathing(): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    if (reduceMotion) return@composed this
    val transition = rememberInfiniteTransition(label = "breathing")
    val scale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathScale"
    )
    val lift by transition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathLift"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationY = lift.dp.toPx()
    }
}

/** Ikon berputar terus (indikator sinkronisasi). */
fun Modifier.spinning(enabled: Boolean = true): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    if (!enabled || reduceMotion) return@composed this
    val transition = rememberInfiniteTransition(label = "spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "spinAngle"
    )
    this.graphicsLayer { rotationZ = angle }
}

/**
 * Konten bergeser masuk dari kanan/kiri saat tab berganti (arah mengikuti urutan tab),
 * seperti transisi halaman di Motion / Swiper.
 */
fun Modifier.tabSlideIn(tabIndex: Int): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    var previous by remember { mutableIntStateOf(tabIndex) }
    val offset = remember { Animatable(0f) }
    LaunchedEffect(tabIndex) {
        if (tabIndex != previous && !reduceMotion) {
            offset.snapTo(if (tabIndex > previous) 1f else -1f)
            previous = tabIndex
            offset.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
        } else {
            previous = tabIndex
        }
    }
    this.graphicsLayer {
        translationX = offset.value * 72.dp.toPx()
        alpha = 1f - kotlin.math.abs(offset.value) * 0.6f
    }
}

/** Denyut halus berulang untuk penanda "Baru" / "Live" agar mata langsung menangkapnya. */
fun Modifier.attentionPulse(enabled: Boolean = true): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    if (!enabled || reduceMotion) return@composed this
    val transition = rememberInfiniteTransition(label = "attentionPulse")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    this.graphicsLayer {
        val s = 1f + 0.08f * t
        scaleX = s
        scaleY = s
    }
}

/** Nyala api: ikon berkedip dan bergoyang seperti api sungguhan (untuk promo "Hot"). */
fun Modifier.flameFlicker(enabled: Boolean = true): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    if (!enabled || reduceMotion) return@composed this
    val transition = rememberInfiniteTransition(label = "flame")
    val scale by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "flameScale"
    )
    val tilt by transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "flameTilt"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        rotationZ = tilt
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
    }
}
