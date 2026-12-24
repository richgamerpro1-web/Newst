package id.hpdealfinder.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.icons.MhIcons
import kotlinx.coroutines.delay

/*
 * Efek AI MallHunt/Newst: semua menghormati "Hapus animasi" Android ([rememberReduceMotion]).
 * Bentuk gerakannya dihitung di [AiFxMath] supaya bisa diuji tanpa perangkat.
 */

private val AuroraRingColors = listOf(Color(0xFF2997FF), Color(0xFF8B5CF6), Color(0xFF14B8A6), Color(0xFFFF9F0A))

/**
 * Cincin aurora berputar di sekeliling avatar bundar saat AI sedang berpikir/menunggu.
 * Dipasang SEBELUM clip/background avatar agar cincinnya tidak ikut terpotong.
 */
fun Modifier.auraRing(
    active: Boolean,
    strokeWidth: Dp = 2.5.dp,
    colors: List<Color> = AuroraRingColors
): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val glow by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(MotionTokens.DURATION_LONG),
        label = "auraGlow"
    )
    val angle: State<Float>? = if (active && !reduceMotion) {
        rememberInfiniteTransition(label = "aura").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2_200, easing = LinearEasing)),
            label = "auraAngle"
        )
    } else {
        null
    }
    val sweep = remember(colors) { Brush.sweepGradient(colors + colors.first()) }
    drawWithContent {
        drawContent()
        if (glow > 0.01f) {
            val stroke = strokeWidth.toPx()
            rotate(angle?.value ?: 0f) {
                drawCircle(
                    brush = sweep,
                    radius = size.minDimension / 2f + stroke * 1.4f,
                    style = Stroke(width = stroke),
                    alpha = glow
                )
            }
        }
    }
}

/** Tiga titik "sedang mengetik" yang bergelombang. */
@Composable
fun TypingDots(
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp
) {
    val reduceMotion = rememberReduceMotion()
    val time: State<Float>? = if (!reduceMotion) {
        rememberInfiniteTransition(label = "typing").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_150, easing = LinearEasing)),
            label = "typingTime"
        )
    } else {
        null
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(dotSize * 0.6f),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.semantics { contentDescription = "AI sedang menyiapkan jawaban" }
    ) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        val lift = time?.let { AiFxMath.typingDotLift(it.value, index) } ?: 0f
                        translationY = -lift * dotSize.toPx() * 0.9f
                        val s = 0.8f + 0.35f * lift
                        scaleX = s
                        scaleY = s
                        alpha = 0.45f + 0.55f * lift
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Teks yang muncul huruf demi huruf (sekali saja). Ukuran akhir sudah dipesan sejak awal,
 * jadi gelembung chat tidak "melompat" dan scroll tetap pas.
 */
@Composable
fun TypewriterText(
    text: AnnotatedString,
    animate: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceMotion()
    val shouldAnimate = remember { animate && !reduceMotion }
    var visible by remember(text) { mutableIntStateOf(if (shouldAnimate) 0 else text.length) }
    LaunchedEffect(text) {
        if (shouldAnimate && visible < text.length) {
            val start = withFrameMillis { it }
            while (visible < text.length) {
                val now = withFrameMillis { it }
                visible = AiFxMath.typewriterVisibleChars(now - start, text.length)
            }
        }
    }
    Box(modifier = modifier) {
        // Pemesan ukuran + teks untuk pembaca layar (isi lengkap).
        Text(text = text, style = style, color = Color.Transparent)
        Text(
            text = if (visible < text.length) text.subSequence(0, visible) + AnnotatedString("▍") else text,
            style = style,
            color = color,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/**
 * Cincin hitung mundur menunggu AI gratis: busur menyusut sampai penyedia gratis berikutnya siap.
 */
@Composable
fun CountdownRing(
    startMillis: Long,
    untilMillis: Long,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    strokeWidth: Dp = 5.dp
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMillis, untilMillis) {
        while (true) {
            now = System.currentTimeMillis()
            if (now >= untilMillis) break
            delay(100)
        }
    }
    val fraction = AiFxMath.countdownFraction(now, startMillis, untilMillis)
    val label = AiFxMath.formatCountdown(untilMillis - now)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Dicoba lagi dalam $label" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold).tabularNumbers(),
            color = color,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/** Goyangan "ditolak" setiap kali [key] berubah (tidak saat pertama tampil). */
fun Modifier.shakeOnChange(key: Any?, amplitude: Dp = 7.dp): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(1f) }
    val firstRun = remember { booleanArrayOf(true) }
    LaunchedEffect(key) {
        if (firstRun[0]) {
            firstRun[0] = false
            return@LaunchedEffect
        }
        if (reduceMotion) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 560, easing = LinearEasing))
    }
    graphicsLayer {
        translationX = AiFxMath.shakeOffset(progress.value) * amplitude.toPx()
    }
}

/**
 * Gelembung chat masuk dengan pegas dari sudut ekornya (kanan bawah untuk pengguna, kiri bawah untuk AI).
 */
fun Modifier.bubbleEntrance(animate: Boolean, fromEnd: Boolean): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val shouldAnimate = remember { animate && !reduceMotion }
    val progress = remember { Animatable(if (shouldAnimate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (shouldAnimate) {
            progress.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 380f))
        }
    }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        val s = 0.78f + 0.22f * p
        scaleX = s
        scaleY = s
        transformOrigin = TransformOrigin(if (fromEnd) 1f else 0f, 1f)
        translationY = (1f - p) * 16.dp.toPx()
    }
}

/**
 * Kartu miring 3D mengikuti jari saat ditekan, lalu memantul kembali. Tidak memakan sentuhan:
 * klik tetap jalan, dan begitu daftar mulai di-scroll kartunya langsung kembali datar.
 */
fun Modifier.pressTilt(maxDegrees: Float = 5f): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    if (reduceMotion) return@composed this
    var target by remember { mutableStateOf(Offset.Zero) }
    val rotationXAnim by animateFloatAsState(
        targetValue = target.y,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "tiltX"
    )
    val rotationYAnim by animateFloatAsState(
        targetValue = target.x,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "tiltY"
    )
    this
        .pointerInput(maxDegrees) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                fun aim(position: Offset) {
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    target = Offset(
                        x = AiFxMath.tiltDegrees(position.x / w, maxDegrees),
                        y = -AiFxMath.tiltDegrees(position.y / h, maxDegrees)
                    )
                }
                aim(down.position)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    // Daftar sedang di-scroll (gerakan dipakai komponen lain): kembali datar.
                    if (change.isConsumed) break
                    aim(change.position)
                }
                target = Offset.Zero
            }
        }
        .graphicsLayer {
            rotationX = rotationXAnim
            rotationY = rotationYAnim
            cameraDistance = 14f * density
        }
}

enum class FreeShieldMood { PROTECTED, WAITING, ALERT }

/**
 * Lencana perisai "AI cloud gratis saja": hijau = terlindungi, jingga = menunggu/terkunci,
 * merah = ada penyedia yang baru dinonaktifkan otomatis (bergoyang saat [alertKey] berubah).
 */
@Composable
fun FreeShieldBadge(
    mood: FreeShieldMood,
    alertKey: Any?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val tint = when (mood) {
        FreeShieldMood.PROTECTED -> Color(0xFF30C26A)
        FreeShieldMood.WAITING -> Color(0xFFFF9F0A)
        FreeShieldMood.ALERT -> Color(0xFFFF453A)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shakeOnChange(alertKey)
            .auraRing(
                active = mood != FreeShieldMood.PROTECTED,
                colors = listOf(tint, tint.copy(alpha = 0.15f), tint)
            )
            .size(size)
            .breathing()
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
    ) {
        Icon(
            imageVector = if (mood == FreeShieldMood.ALERT) MhIcons.ShieldAlert else MhIcons.ShieldCheck,
            contentDescription = when (mood) {
                FreeShieldMood.PROTECTED -> "Terlindungi: AI cloud gratis saja"
                FreeShieldMood.WAITING -> "AI gratis sedang menunggu atau terkunci"
                FreeShieldMood.ALERT -> "Ada penyedia AI yang dinonaktifkan otomatis"
            },
            tint = tint,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}
