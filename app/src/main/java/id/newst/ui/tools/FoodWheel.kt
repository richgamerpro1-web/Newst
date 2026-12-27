package id.newst.ui.tools

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.newst.data.local.PromoItem
import id.newst.ui.discover.CategoryStyles
import id.newst.ui.components.desktop.CameoCue
import id.newst.ui.components.desktop.HeroCameo
import id.newst.ui.discover.PixelFx
import id.newst.ui.discover.PixelFxId
import id.newst.ui.discover.dealTemperature
import id.newst.ui.icons.MhIcons
import id.newst.ui.motion.pressScale
import id.newst.ui.motion.rememberReduceMotion
import id.newst.ui.motion.rememberSteppedPhase
import id.newst.ui.motion.rememberTapHaptic
import id.newst.ui.swipe.SwipeDeckMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Daftar menu di roda, disimpan di HP. */
internal object WheelMenu {
    val DEFAULT = listOf("Nasi Padang", "Bakso", "Ayam Geprek", "Mie Ayam", "Sushi", "Seblak", "Burger", "Soto")
    const val MIN = 2
    const val MAX = 12
    const val MAX_LENGTH = 18
    private const val KEY = "wheel_menu"
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("tools", Context.MODE_PRIVATE)

    fun load(context: Context): List<String> =
        prefs(context).getString(KEY, null)?.split('\n')?.filter { it.isNotBlank() }?.take(MAX)?.takeIf { it.size >= MIN } ?: DEFAULT

    fun save(context: Context, menu: List<String>) = prefs(context).edit().putString(KEY, menu.joinToString("\n")).apply()

    /** null bila tidak bisa ditambahkan (kosong, sudah ada, atau roda penuh). */
    fun add(menu: List<String>, raw: String): List<String>? {
        val name = raw.replace(Regex("\\s+"), " ").trim().take(MAX_LENGTH)
        return if (name.isEmpty() || menu.size >= MAX || menu.any { it.equals(name, ignoreCase = true) }) null else menu + name
    }
}

/** Judul promo di roda boleh dua baris, jadi lebih panjang daripada nama menu. */
private const val PROMO_LABEL = 28

/** "Makan apa hari ini?": roda dari menu sendiri, atau langsung dari promo makan yang masih berlaku. */
@Composable
internal fun FoodWheelPage(
    promos: List<PromoItem>,
    onOpenPromo: (PromoItem, List<PromoItem>) -> Unit,
    onFindFood: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(WheelMenu.load(context)) }
    val food by produceState(emptyList<PromoItem>(), promos) {
        value = withContext(Dispatchers.Default) {
            surprisePool(promos).filter(SwipeDeckMath::isFoodPromo).sortedByDescending(::dealTemperature).distinctBy { wheelLabel(it.namaEvent, PROMO_LABEL) }.take(10)
        }
    }
    var wantPromo by rememberSaveable { mutableStateOf(false) }
    // Isi roda dibekukan selama berputar dan selama hasilnya tampil: promo baru dari sinkronisasi tidak boleh menggesernya.
    var spinning by remember { mutableStateOf(false) }
    var winner by remember { mutableStateOf<Int?>(null) }
    val frozen = remember { arrayOf(food) }
    if (!spinning && winner == null) frozen[0] = food
    val wheelPromos = frozen[0]
    val fromPromo = wantPromo && wheelPromos.size >= WheelMenu.MIN
    val labels = if (fromPromo) wheelPromos.map { wheelLabel(it.namaEvent, PROMO_LABEL) } else menu
    var wins by remember { mutableIntStateOf(0) }
    var celebrated by remember { mutableIntStateOf(0) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolChip("Menu sendiri", { if (!spinning) { wantPromo = false; winner = null } }, selected = !fromPromo)
            ToolChip(if (food.size >= WheelMenu.MIN) "Promo makan (${food.size})" else "Promo makan belum ada", { if (!spinning) { wantPromo = true; winner = null } }, selected = fromPromo, modifier = Modifier.testTag("wheel_promos"))
        }
        BoxWithConstraints(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            SpinWheel(
                labels = labels, winner = winner, diameter = min(maxWidth.value, 348f).dp,
                onStart = { spinning = true; winner = null },
                onStop = { spinning = false; winner = it; wins++ }
            )
            if (wins > celebrated) PixelFx(PixelFxId.CONFETTI, Modifier.fillMaxWidth().heightIn(max = 320.dp).matchParentSize(), playKey = wins, onFinished = { celebrated = wins })
            HeroCameo(CameoCue.WON, wins, Modifier.matchParentSize())
        }
        AnimatedContent(
            winner,
            transitionSpec = { (fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = 380f), initialScale = 0.8f)) togetherWith fadeOut(tween(120)) },
            contentAlignment = Alignment.Center, label = "winner",
            modifier = Modifier.fillMaxWidth().heightIn(min = 148.dp)
        ) { index ->
            val name = index?.let(labels::getOrNull)
            if (name == null) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(148.dp)) {
                    Text(
                        if (spinning) "Berputar…" else "Tekan tombolnya, atau sentil rodanya dengan jari.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                    )
                }
            } else {
                val color = sliceColor(index, labels.size)
                val promo = if (fromPromo) wheelPromos.getOrNull(index) else null
                if (promo != null) WinnerCard(promo.namaMall.ifBlank { "Promo terpilih" }, promo.namaEvent, color) {
                    WinnerButton("Buka promonya", color, Modifier.testTag("wheel_action")) { onOpenPromo(promo, wheelPromos) }
                } else {
                    val found by produceState(emptyList<PromoItem>(), name, promos) { value = withContext(Dispatchers.Default) { foodMatches(surprisePool(promos), name) } }
                    WinnerCard("Hari ini makan", name, color) {
                        WinnerButton(if (found.isEmpty()) "Cari promonya" else "Lihat ${found.size} promonya", color, Modifier.testTag("wheel_action")) {
                            if (found.isEmpty()) onFindFood(name) else onOpenPromo(found.first(), found)
                        }
                        WinnerButton("Cari terdekat", color, Modifier.testTag("wheel_nearby"), MhIcons.LocationOn) { openNearby(context, name) }
                    }
                }
            }
        }
        if (!fromPromo) MenuEditor(menu, enabled = !spinning) { menu = it; winner = null; WheelMenu.save(context, it) }
    }
}

/** Membuka aplikasi peta di HP dengan pencarian [food]; tanpa aplikasi peta, dibuka di browser. */
private fun openNearby(context: Context, food: String) {
    val query = Uri.encode("$food terdekat")
    for (link in listOf("geo:0,0?q=$query", "https://www.google.com/maps/search/?api=1&query=$query")) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) { }
    }
    Toast.makeText(context, "Tidak ada aplikasi peta di HP ini.", Toast.LENGTH_SHORT).show()
}

@Composable
private fun WinnerButton(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val haptic = rememberTapHaptic()
    val tint = lerp(color, Color.Black, 0.35f)
    Row(
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.pressScale(0.95f).clip(CircleShape).background(Color.White).clickable(role = Role.Button) { haptic(); onClick() }.padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = tint, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WinnerCard(caption: String, name: String, color: Color, actions: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(color, lerp(color, Color.Black, 0.28f)))).padding(16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Text(caption, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            name, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = Color.White, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("wheel_winner")
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp)
        ) { actions() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuEditor(menu: List<String>, enabled: Boolean, onChange: (List<String>) -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberTapHaptic()
    fun submit() { if (enabled) WheelMenu.add(menu, draft)?.let { onChange(it); draft = ""; haptic() } }
    ToolCard {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Isi roda (${menu.size}/${WheelMenu.MAX})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = scheme.onSurface, modifier = Modifier.weight(1f))
                if (menu != WheelMenu.DEFAULT) TextButton(onClick = { if (enabled) onChange(WheelMenu.DEFAULT) }) { Text("Kembalikan", color = scheme.secondary) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    draft, { draft = it.take(WheelMenu.MAX_LENGTH) }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface), cursorBrush = SolidColor(scheme.secondary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.weight(1f).testTag("wheel_add_field").semantics { contentDescription = "Tambah menu" },
                    decorationBox = { inner ->
                        Box(Modifier.clip(RoundedCornerShape(16.dp)).background(scheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 14.dp)) {
                            if (draft.isEmpty()) Text(if (menu.size >= WheelMenu.MAX) "Roda sudah penuh" else "Tambah menu, mis. Martabak", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            inner()
                        }
                    }
                )
                val ready = enabled && WheelMenu.add(menu, draft) != null
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(if (ready) scheme.secondary else scheme.surfaceVariant)
                        .clickable(enabled = ready, onClickLabel = "Tambahkan ke roda", role = Role.Button) { submit() }.testTag("wheel_add")
                ) { Icon(MhIcons.Add, contentDescription = "Tambahkan ke roda", tint = if (ready) scheme.onSecondary else scheme.onSurfaceVariant) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                menu.forEach { name ->
                    val removable = enabled && menu.size > WheelMenu.MIN
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clip(CircleShape).background(scheme.surfaceVariant)
                            .clickable(enabled = removable, onClickLabel = "Hapus dari roda", role = Role.Button) { haptic(); onChange(menu - name) }
                            .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp)
                    ) {
                        Text(name, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
                        if (menu.size > WheelMenu.MIN) {
                            Spacer(Modifier.width(6.dp))
                            Icon(MhIcons.Close, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

internal fun sliceColor(index: Int, count: Int): Color = ToolPalette[index * ToolPalette.size / count.coerceIn(1, ToolPalette.size) % ToolPalette.size]

/** Cepat di awal lalu melambat lama, seperti roda yang kehabisan tenaga. */
private val WheelEasing = Easing { 1f - (1f - it).pow(3.4f) }

@Stable
private class WheelState { val rotation = Animatable(0f); var direction = 1f }

@Composable
private fun SpinWheel(labels: List<String>, winner: Int?, diameter: Dp, onStart: () -> Unit, onStop: (Int) -> Unit) {
    val count = labels.size
    val state = remember { WheelState() }
    val rotation = state.rotation
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val reduceMotion = rememberReduceMotion()
    var busy by remember { mutableStateOf(false) }
    val start by rememberUpdatedState(onStart)
    val stop by rememberUpdatedState(onStop)

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        start()
        scope.launch {
            block()
            rotation.snapTo(rotation.value.mod(360f))
            busy = false
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            stop(wheelIndex(rotation.value, count))
        }
    }
    fun spin() = run {
        state.direction = 1f
        val target = wheelTarget(rotation.value, Random.nextInt(count), count, turns = 4 + Random.nextInt(2), inside = 0.15f + 0.7f * Random.nextFloat())
        if (reduceMotion) rotation.snapTo(target) else rotation.animateTo(target, tween(4_800, easing = WheelEasing))
    }
    fun fling(velocity: Float) = run {
        state.direction = if (velocity < 0) -1f else 1f
        rotation.animateDecay(velocity.coerceIn(-2_400f, 2_400f), exponentialDecay(frictionMultiplier = 0.24f, absVelocityThreshold = 16f))
        rotation.animateTo(wheelSettle(rotation.value, count), spring(dampingRatio = 0.45f, stiffness = 90f))
    }

    // Getar "tik" tiap kali paku melewati lidah penunjuk.
    LaunchedEffect(count) {
        var last = 0L
        snapshotFlow { wheelIndex(rotation.value, count) }.drop(1).collect {
            val now = SystemClock.uptimeMillis()
            if (now - last >= 40) { last = now; view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
        }
    }

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(diameter)) {
        Canvas(Modifier.fillMaxSize()) { drawCircle(softGlow(Color(0xFFFF7A45)), radius = size.minDimension * 0.56f) }
        WheelRim({ rotation.value }, busy)
        Box(
            Modifier.fillMaxSize().padding(diameter * 0.052f)
                // Di luar lapisan yang berputar, jadi posisi jari tidak ikut terputar.
                .pointerInput(count, reduceMotion) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (busy) return@awaitEachGesture
                        val center = Offset(size.width / 2f, size.height / 2f)
                        fun angle(p: Offset) = atan2(p.y - center.y, p.x - center.x) * 180f / PI.toFloat()
                        var last = angle(down.position)
                        var turned = 0f
                        var dragging = false
                        val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, Offset.Zero) }
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val velocity = tracker.calculateVelocity().x
                                if (dragging) { change.consume(); if (abs(velocity) > 220f && !reduceMotion) fling(velocity) }
                                break
                            }
                            val now = angle(change.position)
                            val step = (now - last + 540f).mod(360f) - 180f
                            last = now
                            turned += step
                            tracker.addPosition(change.uptimeMillis, Offset(turned, 0f))
                            if (!dragging && abs(turned) * PI.toFloat() / 180f * size.width / 2f < viewConfiguration.touchSlop) continue
                            dragging = true
                            change.consume()
                            if (step != 0f) state.direction = if (step < 0f) -1f else 1f
                            scope.launch { rotation.snapTo(rotation.value + step) }
                        }
                    }
                }
                .testTag("wheel_face")
                .graphicsLayer { rotationZ = rotation.value }
        ) {
            WheelFace(labels)
            WinnerMask(winner, count)
        }
        WheelPointer({ pointerBend(rotation.value, count, state.direction) }, Modifier.align(Alignment.TopCenter), diameter)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(diameter * 0.25f).shadow(10.dp, CircleShape).background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE6E9F4))), CircleShape).clip(CircleShape)
                .clickable(enabled = !busy, onClickLabel = "Putar roda", role = Role.Button) { spin() }
                .semantics { contentDescription = "Putar roda" }.testTag("wheel_spin")
        ) {
            Text("PUTAR", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp), color = if (busy) Color(0xFF9AA0B5) else CategoryStyles.Promo.start)
        }
    }
}

/** Bingkai dengan lampu yang berkedip bergantian; saat roda berputar kedipnya mengikuti putaran. */
@Composable
private fun WheelRim(rotation: () -> Float, spinning: Boolean) {
    val reduceMotion = rememberReduceMotion()
    val idle = if (reduceMotion) null else rememberSteppedPhase(periodMs = 1_400, fps = 4)
    // Hanya digambar ulang saat lampunya berganti, bukan di setiap frame putaran.
    val blink by remember(spinning, idle) { derivedStateOf { if (spinning) (abs(rotation()) / 15f).toInt() else ((idle?.value ?: 0f) * 2).toInt() } }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val r = size.minDimension / 2
        drawCircle(Brush.verticalGradient(listOf(Color(0xFF343A5E), Color(0xFF14172A))), r)
        drawCircle(Color.White.copy(alpha = 0.18f), r - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
        val step = blink
        val bulbs = 24
        for (i in 0 until bulbs) {
            val a = 2 * PI.toFloat() * (i + 0.5f) / bulbs
            val at = Offset(center.x + r * 0.948f * cos(a), center.y + r * 0.948f * sin(a))
            val on = (i + step) % 2 == 0
            if (on) drawCircle(Color(0xFFFFD25E).copy(alpha = 0.35f), r * 0.042f, at)
            drawCircle(if (on) Color(0xFFFFE9A8) else Color(0xFF6B6440), r * 0.021f, at)
        }
    }
}

/** Ukuran terbesar yang muat: satu baris dulu, lalu dua baris, terakhir dipotong. Ukurannya ikut roda, bukan ikut skala huruf sistem. */
private fun Density.fitLabel(measurer: TextMeasurer, text: String, style: TextStyle, one: Int, two: Int): TextLayoutResult {
    for (size in 15 downTo 12) {
        val line = measurer.measure(text, style.copy(fontSize = size.dp.toSp()), softWrap = false, maxLines = 1)
        if (line.size.width <= one) return line
    }
    var last: TextLayoutResult? = null
    for (size in 13 downTo 10) {
        val font = size.dp.toSp()
        val lines = measurer.measure(text, style.copy(fontSize = font, lineHeight = font * 1.15f), overflow = TextOverflow.Ellipsis, maxLines = 2, constraints = Constraints(maxWidth = two))
        // minIntrinsicWidth = kata terpanjang; bila lebih lebar dari ruangnya, katanya akan terbelah.
        if (!lines.hasVisualOverflow && lines.multiParagraph.minIntrinsicWidth <= two) return lines
        last = lines
    }
    return last!!
}

/** Isi roda. Digambar sekali; memutar roda hanya memutar lapisannya. */
@Composable
private fun WheelFace(labels: List<String>) {
    val measurer: TextMeasurer = rememberTextMeasurer(cacheSize = 24)
    val family = MaterialTheme.typography.titleSmall.fontFamily
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val r = size.minDimension / 2
            val sweep = 360f / labels.size
            val c = Offset(size.width / 2, size.height / 2)
            val style = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.End)
            val texts = labels.map { fitLabel(measurer, it, style, (r * 0.55f).toInt(), (r * if (labels.size > 8) 0.44f else 0.52f).toInt()) }
            val brushes = labels.indices.map { i ->
                val color = sliceColor(i, labels.size)
                Brush.radialGradient(0f to lerp(color, Color.Black, 0.45f), 0.75f to color, 1f to color, center = c, radius = r)
            }
            onDrawBehind {
                for (i in labels.indices) {
                    drawArc(brushes[i], -90f + i * sweep, sweep, useCenter = true, topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2))
                    rotate(-90f + (i + 0.5f) * sweep, c) {
                        drawText(texts[i], topLeft = Offset(c.x + r * 0.89f - texts[i].size.width, c.y - texts[i].size.height / 2f))
                    }
                }
                for (i in labels.indices) rotate(-90f + i * sweep, c) {
                    drawLine(Color.White.copy(alpha = 0.55f), Offset(c.x + r * 0.2f, c.y), Offset(c.x + r, c.y), 1.5.dp.toPx())
                    drawCircle(Color.White, r * 0.022f, Offset(c.x + r * 0.965f, c.y))
                }
            }
        }
    )
}

/** Potongan yang kalah diredupkan supaya pemenangnya menonjol. */
@Composable
private fun WinnerMask(winner: Int?, count: Int) {
    val shown = remember { intArrayOf(0) }
    if (winner != null) shown[0] = winner
    val dim = animateFloatAsState(if (winner != null) 0.62f else 0f, tween(350), label = "dim")
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        if (dim.value <= 0f) return@Canvas
        val sweep = 360f / count
        val r = size.minDimension / 2
        drawArc(Color(0xFF0A0B12).copy(alpha = dim.value), -90f + (shown[0] + 1) * sweep, 360f - sweep, useCenter = true, topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2))
    }
}

/** Lidah penunjuk di atas roda; terdorong paku lalu melenting kembali. */
@Composable
private fun WheelPointer(bend: () -> Float, modifier: Modifier, diameter: Dp) {
    val path = remember { Path() }
    Canvas(
        modifier.size(diameter * 0.115f, diameter * 0.15f).graphicsLayer {
            translationY = -size.height * 0.24f
            transformOrigin = TransformOrigin(0.5f, 0.2f)
            rotationZ = -bend() * 24f
        }
    ) {
        val w = size.width; val h = size.height
        path.rewind()
        path.moveTo(w * 0.5f, h)
        path.cubicTo(w * 0.32f, h * 0.62f, 0f, h * 0.5f, 0f, h * 0.3f)
        path.cubicTo(0f, h * 0.1f, w * 0.22f, 0f, w * 0.5f, 0f)
        path.cubicTo(w * 0.78f, 0f, w, h * 0.1f, w, h * 0.3f)
        path.cubicTo(w, h * 0.5f, w * 0.68f, h * 0.62f, w * 0.5f, h)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFF8A6B), Color(0xFFC2261B))))
        drawPath(path, Color.White, style = Stroke(2.dp.toPx()))
        drawCircle(Color.White, w * 0.15f, Offset(w * 0.5f, h * 0.3f))
    }
}
