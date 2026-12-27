package id.newst.ui.tools

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas as BitmapCanvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.newst.data.local.PromoItem
import id.newst.ui.discover.CategoryStyles
import id.newst.ui.discover.MeshBackdrop
import id.newst.ui.components.desktop.CameoCue
import id.newst.ui.components.desktop.HeroCameo
import id.newst.ui.discover.PixelFx
import id.newst.ui.discover.PixelFxId
import id.newst.ui.discover.deadlineLabel
import id.newst.ui.icons.MhIcons
import id.newst.ui.motion.ACCENT_FPS
import id.newst.ui.motion.rememberReduceMotion
import id.newst.ui.motion.rememberSteppedPhase
import kotlin.math.roundToInt
import kotlin.random.Random

/** Sebagian kartu yang harus tergosok sebelum sisanya terbuka sendiri. */
private const val REVEAL_AT = 0.5f

/** "Gosok Kejutan": satu promo acak yang masih berlaku, tersembunyi di balik lapisan perak. */
@Composable
internal fun ScratchPage(promos: List<PromoItem>, onOpenPromo: (PromoItem, List<PromoItem>) -> Unit, modifier: Modifier = Modifier) {
    val pool = remember(promos) { surprisePool(promos) }
    var seen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val current = promos.firstOrNull { it.id == seen.lastOrNull() }
    /** Nomor kartu yang sedang tampil. Promo yang sama bisa muncul lagi, tetapi kartunya selalu baru dan tertutup. */
    var card by rememberSaveable { mutableIntStateOf(0) }
    var openCard by rememberSaveable { mutableIntStateOf(-1) }
    var wins by remember { mutableIntStateOf(0) }
    var celebrated by remember { mutableIntStateOf(0) }

    fun next() {
        val before = if (seen.toSet().containsAll(pool.map { it.id })) seen.takeLast(1) else seen
        nextSurprise(pool, before.toSet(), Random.Default)?.let { seen = before - it.id + it.id; card++ }
    }
    fun open(number: Int) { if (openCard != number) { openCard = number; wins++ } }
    LaunchedEffect(pool.isEmpty(), current == null) { if (current == null && pool.isNotEmpty()) next() }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (current == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 72.dp)) {
                Icon(ToolIcons.Scratch, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                Text("Belum ada promo untuk digosok", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                Text("Tarik beranda ke bawah untuk mengambil promo terbaru, lalu kembali ke sini.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            return@Column
        }
        val revealed = openCard == card
        Text(
            if (revealed) "Ini kejutanmu!" else "Gosok kartunya dengan jari untuk membuka satu promo.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.widthIn(max = 380.dp)) {
            AnimatedContent(
                card to current, contentKey = { it.first },
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = 0.72f, stiffness = 260f)) { it / 3 } + scaleIn(initialScale = 0.86f) + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(260)) { -it } + fadeOut(tween(220)))
                },
                label = "surprise"
            ) { (number, promo) ->
                Box(Modifier.fillMaxWidth().aspectRatio(0.98f).clip(RoundedCornerShape(30.dp))) {
                    SurpriseFace(promo, openCard == number)
                    ScratchFoil(revealed = openCard == number) { open(number) }
                }
            }
            if (wins > celebrated) PixelFx(PixelFxId.CONFETTI, Modifier.matchParentSize(), playKey = wins, onFinished = { celebrated = wins })
            HeroCameo(CameoCue.WON, wins, Modifier.matchParentSize())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (revealed) ToolButton("Buka promonya", { onOpenPromo(current, listOf(current)) }, Modifier.weight(1.25f).testTag("scratch_open"), icon = MhIcons.OpenInNew)
            else ToolButton("Buka tanpa gosok", { open(card) }, Modifier.weight(1.25f).testTag("scratch_skip"), primary = false)
            ToolButton("Kartu lain", { next() }, Modifier.weight(1f).testTag("scratch_next"), icon = MhIcons.Refresh, primary = false, enabled = pool.size > 1)
        }
        Text(
            "Diambil acak dari ${pool.size} promo di aplikasi yang belum habis. Bukan undian dan tidak ada hadiah tambahan.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

/** Isi kartu di balik lapisan perak. */
@Composable
private fun SurpriseFace(promo: PromoItem, readable: Boolean) {
    val style = CategoryStyles.of(promo)
    Box(Modifier.fillMaxSize().then(if (readable) Modifier else Modifier.clearAndSetSemantics { })) {
        MeshBackdrop(listOf(style.start, style.end, lerp(style.end, style.glow, 0.25f), lerp(style.start, Color.Black, 0.4f)), running = readable, modifier = Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(style.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(style.label, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
                deadlineLabel(promo)?.let { (a, b) ->
                    Text("$a $b", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.3f)).padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                promo.freeItem.ifBlank { promo.namaEvent }, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.ExtraBold),
                color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("scratch_title")
            )
            if (promo.freeItem.isNotBlank()) Text(promo.namaEvent, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.95f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            val place = listOf(promo.namaMall, promo.kotaLokasi).filter { it.isNotBlank() && it != "Cek Sumber" }.distinct().joinToString(", ")
            if (place.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(MhIcons.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(place, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Serpihan perak yang jatuh dari ujung jari. */
private class Flakes(private val capacity: Int = 54) {
    val x = FloatArray(capacity); val y = FloatArray(capacity); val life = FloatArray(capacity); val turn = FloatArray(capacity); val big = FloatArray(capacity)
    private val vx = FloatArray(capacity); private val vy = FloatArray(capacity)
    private var next = 0
    private val random = Random(5)

    fun drop(px: Float, py: Float, unit: Float) {
        val i = next; next = (next + 1) % capacity
        x[i] = px + (random.nextFloat() - 0.5f) * 30 * unit; y[i] = py; life[i] = 1f
        vx[i] = (random.nextFloat() - 0.5f) * 220 * unit; vy[i] = -random.nextFloat() * 160 * unit
        turn[i] = random.nextFloat() * 360f; big[i] = (2f + random.nextFloat() * 4f) * unit
    }

    /** true selama masih ada yang jatuh. */
    fun step(dt: Float, unit: Float): Boolean {
        var any = false
        for (i in 0 until capacity) if (life[i] > 0f) {
            vy[i] += 900 * unit * dt; x[i] += vx[i] * dt; y[i] += vy[i] * dt; turn[i] += 240 * dt; life[i] -= dt * 1.5f
            any = true
        }
        return any
    }
}

/**
 * Bekas gosokan sebagai gambar kecil (1 titik per dp). Tiap gerakan jari hanya menambah satu ruas garis, jadi ringannya
 * sama saja di awal maupun setelah kartu digosok lama.
 */
private class ScratchMask {
    var image: ImageBitmap? = null
        private set
    private var canvas: BitmapCanvas? = null
    private var scale = 1f
    private val paint = Paint().apply { color = Color.Black; strokeCap = StrokeCap.Round; style = PaintingStyle.Stroke; isAntiAlias = true }

    fun rub(from: Offset, to: Offset, radius: Float, width: Int, height: Int, density: Float) {
        if (width <= 0 || height <= 0) return
        val target = canvas ?: run {
            scale = 1f / density.coerceAtLeast(1f)
            val bitmap = ImageBitmap((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
            image = bitmap
            BitmapCanvas(bitmap).also { canvas = it }
        }
        paint.strokeWidth = radius * 2 * scale
        target.drawLine(from * scale, to * scale, paint)
    }
}

/**
 * Lapisan perak yang bisa digosok. Hiasannya punya lapisan sendiri yang tidak pernah digambar ulang selama menggosok;
 * yang berubah hanya gambar bekas gosokan yang melubanginya.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ScratchFoil(revealed: Boolean, onReveal: () -> Unit) {
    val mask = remember { ScratchMask() }
    val grid = remember { ScratchGrid() }
    val strokes = remember { mutableIntStateOf(0) }
    val fade = remember { Animatable(if (revealed) 0f else 1f) }
    val flakes = remember { Flakes() }
    val flakeTick = remember { mutableIntStateOf(0) }
    var falling by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val done by rememberUpdatedState(onReveal)
    val isRevealed by rememberUpdatedState(revealed)
    val reduceMotion = rememberReduceMotion()
    val view = LocalView.current
    val sheen = if (touched || revealed || reduceMotion) null else rememberSteppedPhase(periodMs = 2_600, fps = ACCENT_FPS)

    LaunchedEffect(revealed) {
        if (revealed && fade.value > 0f) {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            if (reduceMotion) fade.snapTo(0f) else fade.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(falling) {
        if (!falling) return@LaunchedEffect
        val unit = view.resources.displayMetrics.density
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val more = flakes.step(((now - last) / 1e9f).coerceAtMost(0.05f), unit)
            last = now
            flakeTick.intValue++
            if (!more) break
        }
        falling = false
    }
    val gone by remember { derivedStateOf { fade.value <= 0f } }
    if (!gone || !revealed) Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = fade.value
                val s = 1f + (1f - fade.value) * 0.12f
                scaleX = s; scaleY = s
            }
            .pointerInput(Unit) {
                val radius = 27.dp.toPx()
                val unit = density
                var notch = 0
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (isRevealed) return@awaitEachGesture
                    down.consume()
                    touched = true
                    var at = down.position
                    fun rubTo(p: Offset) {
                        mask.rub(at, p, radius, size.width, size.height, unit)
                        grid.rub(at.x, at.y, p.x, p.y, radius, size.width.toFloat(), size.height.toFloat())
                        at = p
                    }
                    // Garis sepanjang nol tidak digambar; geser sedikit supaya ketukan pun meninggalkan bekas.
                    rubTo(at + Offset(0.5f, 0f))
                    strokes.intValue++
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        change.historical.forEach { rubTo(it.position) }
                        rubTo(change.position)
                        strokes.intValue++
                        if (!reduceMotion) { repeat(2) { flakes.drop(at.x, at.y, unit) }; falling = true }
                        val step = (grid.fraction * 24).toInt()
                        if (step != notch) { notch = step; view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                        if (grid.fraction >= REVEAL_AT) { done(); break }
                    }
                }
            }
            .testTag("scratch_foil")
            .clearAndSetSemantics { contentDescription = "Kartu gosok"; onClick("Buka kejutan") { done(); true } }
    ) {
        FoilArt(Modifier.fillMaxSize().graphicsLayer())
        Canvas(Modifier.fillMaxSize()) {
            if (sheen != null) {
                val at = size.width * (-0.6f + 2.4f * sheen.value)
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent), start = Offset(at, 0f), end = Offset(at + size.width * 0.4f, size.height * 0.3f)))
            }
            if (strokes.intValue > 0) mask.image?.let {
                drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), blendMode = BlendMode.DstOut)
            }
        }
    }
    if (falling) Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        flakeTick.intValue
        for (i in flakes.x.indices) if (flakes.life[i] > 0f) rotate(flakes.turn[i], Offset(flakes.x[i], flakes.y[i])) {
            val s = flakes.big[i]
            drawRect(Color(0xFFD5DAE4).copy(alpha = flakes.life[i].coerceIn(0f, 1f)), Offset(flakes.x[i] - s, flakes.y[i] - s / 2), Size(s * 2, s))
        }
    }
}

/** Lembaran perak dengan pola % dan ajakan menggosok. */
@Composable
private fun FoilArt(modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val family = MaterialTheme.typography.titleSmall.fontFamily
    Spacer(
        modifier.drawWithCache {
            val silver = Brush.linearGradient(
                0f to Color(0xFFB9BFCC), 0.22f to Color(0xFFEFF2F7), 0.45f to Color(0xFFA9B0C0), 0.7f to Color(0xFFE2E6EE), 1f to Color(0xFF9BA3B4),
                start = Offset.Zero, end = Offset(size.width, size.height)
            )
            val mark = measurer.measure("%", TextStyle(fontFamily = family, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF5A6278).copy(alpha = 0.16f)))
            val title = measurer.measure("GOSOK DI SINI", TextStyle(fontFamily = family, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp, color = Color(0xFF353B50)))
            val hint = measurer.measure("ada promo di baliknya", TextStyle(fontFamily = family, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF454C63)))
            val gap = 58.dp.toPx()
            onDrawBehind {
                drawRect(silver)
                rotate(-18f) {
                    var row = 0
                    var y = -size.height * 0.2f
                    while (y < size.height * 1.2f) {
                        var x = -size.width * 0.2f + if (row % 2 == 0) 0f else gap / 2
                        while (x < size.width * 1.2f) { drawText(mark, topLeft = Offset(x, y)); x += gap }
                        y += gap * 0.8f; row++
                    }
                }
                drawText(title, topLeft = Offset((size.width - title.size.width) / 2, size.height / 2 - title.size.height))
                drawText(hint, topLeft = Offset((size.width - hint.size.width) / 2, size.height / 2 + 4.dp.toPx()))
            }
        }
    )
}
