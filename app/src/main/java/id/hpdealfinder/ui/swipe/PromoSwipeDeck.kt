package id.hpdealfinder.ui.swipe

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.rememberReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Gradasi kartu tanpa gambar, sesuai tema. */
private fun deckGradient(item: PromoItem): List<Color> = when {
    SwipeDeckMath.isFoodPromo(item) -> listOf(Color(0xFFFF7A45), Color(0xFFFFC145))
    item.kategori.code == "EVENT" -> listOf(Color(0xFF7B61FF), Color(0xFFFF5FA2))
    item.kategori.code == "AI" -> listOf(Color(0xFF2E7BFF), Color(0xFF00D1C1))
    else -> listOf(Color(0xFF22B573), Color(0xFF9BE15D))
}

/**
 * Mode Swipe 3D: kartu promo bertumpuk yang bisa digeser. Kanan = simpan (promo makanan memicu semburan
 * emoji), kiri = lewati. Kartu atas miring 3D mengikuti jari, kartu di belakang naik dengan pegas halus.
 */
@Composable
fun PromoSwipeDeckScreen(
    items: List<PromoItem>,
    onClose: () -> Unit,
    onSave: (PromoItem) -> Unit,
    onOpen: (PromoItem) -> Unit,
    initialFilter: DeckFilter = DeckFilter.FOOD
) {
    BackHandler(onBack = onClose)
    var filter by rememberSaveable { mutableStateOf(if (SwipeDeckMath.filter(items, initialFilter).isEmpty()) DeckFilter.ALL else initialFilter) }
    val deck = remember(items, filter) { SwipeDeckMath.filter(items, filter) }
    var index by rememberSaveable(filter) { mutableIntStateOf(0) }
    val history = remember(filter) { mutableStateListOf<Int>() }
    var burstKey by remember { mutableIntStateOf(0) }
    var burstEmoji by remember { mutableStateOf("🍔") }
    var savedCount by rememberSaveable { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1020), Color(0xFF1B1340), Color(0xFF0E1020))))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("swipe_deck_screen")
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("btn_swipe_close")) {
                    Icon(MhIcons.Close, contentDescription = "Tutup Mode Swipe", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text("Mode Swipe 3D", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Geser kanan simpan · kiri lewati · $savedCount disimpan",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(
                    text = if (deck.isEmpty()) "0/0" else "${(index + 1).coerceAtMost(deck.size)}/${deck.size}",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)
            ) {
                DeckFilter.entries.forEach { f ->
                    FilterChip(
                        selected = f == filter,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag("chip_deck_${f.name}")
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                if (index >= deck.size) {
                    EmptyDeck(filter = filter, onRestart = { index = 0; history.clear() })
                } else {
                    SwipeStack(
                        deck = deck,
                        index = index,
                        onDecided = { item, decision ->
                            if (decision == SwipeDecision.SAVE) {
                                onSave(item)
                                savedCount++
                                burstEmoji = SwipeDeckMath.themeEmoji(item)
                                burstKey++
                            }
                            history.add(index)
                            index++
                        },
                        onOpen = onOpen
                    )
                }
                EmojiBurst(key = burstKey, emoji = burstEmoji)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)
            ) {
                DeckButton("✕", "Lewati", Color(0xFFFF5A5F), enabled = index < deck.size, tag = "btn_deck_skip") {
                    history.add(index); index++
                }
                DeckButton("↶", "Kembali", Color(0xFFFFC145), enabled = history.isNotEmpty(), small = true, tag = "btn_deck_undo") {
                    index = history.removeAt(history.lastIndex)
                }
                DeckButton("♥", "Simpan", Color(0xFF30C26A), enabled = index < deck.size, tag = "btn_deck_save") {
                    deck.getOrNull(index)?.let { item ->
                        onSave(item); savedCount++
                        burstEmoji = SwipeDeckMath.themeEmoji(item); burstKey++
                        history.add(index); index++
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeStack(
    deck: List<PromoItem>,
    index: Int,
    onDecided: (PromoItem, SwipeDecision) -> Unit,
    onOpen: (PromoItem) -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val offsetX = remember(index) { Animatable(0f) }
        val offsetY = remember(index) { Animatable(0f) }
        val progress = SwipeDeckMath.progress(offsetX.value, widthPx)

        // Kartu belakang dulu (depth 2, 1), lalu kartu atas.
        for (depth in (SwipeDeckMath.VISIBLE_STACK - 1) downTo 1) {
            val item = deck.getOrNull(index + depth) ?: continue
            key(item.id) {
                DeckCard(
                    item = item,
                    dim = 0.35f * depth,
                    modifier = Modifier.graphicsLayer {
                        val s = SwipeDeckMath.stackScale(depth, progress)
                        // Mengecil dari tepi bawah: kartu belakang menyembul penuh di bawah kartu atas.
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleX = s
                        scaleY = s
                        translationY = SwipeDeckMath.stackOffsetDp(depth, progress) * density.density
                        rotationX = SwipeDeckMath.stackTiltX(depth, progress)
                        cameraDistance = 14f * density.density
                    }
                )
            }
        }
        val top = deck[index]
        key(top.id) {
            DeckCard(
                item = top,
                swipeProgress = progress,
                modifier = Modifier
                    .graphicsLayer {
                        translationX = offsetX.value
                        translationY = offsetY.value
                        rotationY = if (reduceMotion) 0f else SwipeDeckMath.rotationY(offsetX.value, widthPx)
                        rotationZ = SwipeDeckMath.rotationZ(offsetX.value, widthPx)
                        cameraDistance = 14f * density.density
                    }
                    .pointerInput(top.id) {
                        val tracker = VelocityTracker()
                        detectDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = {
                                val vx = tracker.calculateVelocity().x
                                when (val decision = SwipeDeckMath.decide(offsetX.value, vx, widthPx)) {
                                    SwipeDecision.RETURN -> scope.launch {
                                        launch { offsetX.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
                                        offsetY.animateTo(0f, spring(dampingRatio = 0.6f))
                                    }
                                    else -> scope.launch {
                                        val target = if (decision == SwipeDecision.SAVE) widthPx * 1.6f else -widthPx * 1.6f
                                        launch { offsetY.animateTo(offsetY.value + abs(vx) * 0.05f, tween(260)) }
                                        offsetX.animateTo(target, tween(durationMillis = 260))
                                        onDecided(top, decision)
                                    }
                                }
                            },
                            onDragCancel = { scope.launch { offsetX.animateTo(0f, spring()); offsetY.animateTo(0f, spring()) } }
                        ) { change, drag ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            scope.launch {
                                offsetX.snapTo(offsetX.value + drag.x)
                                offsetY.snapTo(offsetY.value + drag.y * 0.4f)
                            }
                        }
                    }
                    .testTag("deck_top_card"),
                onClick = { onOpen(top) }
            )
        }
    }
}

@Composable
private fun DeckCard(
    item: PromoItem,
    modifier: Modifier = Modifier,
    swipeProgress: Float = 0f,
    dim: Float = 0f,
    onClick: (() -> Unit)? = null
) {
    val colors = deckGradient(item)
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF15162A),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        shadowElevation = 14.dp,
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.fillMaxWidth().fillMaxHeight(0.88f)
    ) {
        Box(Modifier.fillMaxSize()) {
            val image = item.imageUrls.firstOrNull()
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = item.namaEvent,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    SwipeDeckMath.themeEmoji(item),
                    fontSize = 96.sp,
                    modifier = Modifier.align(Alignment.Center).padding(bottom = 90.dp)
                )
            }
            // Bayangan bawah untuk teks.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xEE0B0B16))
                )
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.align(Alignment.BottomStart).padding(18.dp)
            ) {
                Text(
                    text = "${item.kategori.label} · ${item.authorHandle}",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = item.namaEvent,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.freeItem.isNotBlank() && item.freeItem != "Belum disebutkan") {
                    Text("🎁 ${item.freeItem}", color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                val place = listOf(item.namaMall, item.kotaLokasi).filter { it.isNotBlank() && it != "Belum disebutkan" }.joinToString(", ")
                if (place.isNotBlank()) {
                    Text("📍 $place", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                Text("♥ ${item.likeCount}  💬 ${item.replyCount}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            }
            // Kartu belakang digelapkan (opak) agar teksnya tidak bertumpuk dengan kartu atas.
            if (dim > 0f) Box(Modifier.fillMaxSize().background(Color(0xFF0B0B16).copy(alpha = dim.coerceAtMost(0.8f))))
            // Stempel SIMPAN / LEWATI yang menguat saat digeser.
            if (swipeProgress > 0.05f) {
                Stamp("SIMPAN ♥", Color(0xFF30C26A), swipeProgress, Modifier.align(Alignment.TopStart).padding(22.dp), -14f)
            } else if (swipeProgress < -0.05f) {
                Stamp("LEWATI", Color(0xFFFF5A5F), -swipeProgress, Modifier.align(Alignment.TopEnd).padding(22.dp), 14f)
            }
        }
    }
}

@Composable
private fun Stamp(text: String, color: Color, strength: Float, modifier: Modifier, angle: Float) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(3.dp, color),
        modifier = modifier.graphicsLayer {
            alpha = strength.coerceIn(0f, 1f)
            rotationZ = angle
            val s = 0.8f + 0.25f * strength.coerceIn(0f, 1f)
            scaleX = s; scaleY = s
        }
    ) {
        Text(
            text,
            color = color,
            fontWeight = FontWeight.Black,
            fontSize = 26.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DeckButton(
    symbol: String,
    label: String,
    color: Color,
    enabled: Boolean,
    tag: String,
    small: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.10f else 0.04f),
        border = BorderStroke(2.dp, color.copy(alpha = if (enabled) 0.9f else 0.3f)),
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(if (small) 52.dp else 66.dp).pressScale(0.88f).semantics { contentDescription = label }.testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, color = color.copy(alpha = if (enabled) 1f else 0.4f), fontSize = if (small) 22.sp else 30.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EmptyDeck(filter: DeckFilter, onRestart: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🎉", fontSize = 64.sp)
        Text("Semua kartu ${filter.label.lowercase()} sudah dilihat", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text("Tekan Sync di beranda untuk promo baru.", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Surface(shape = CircleShape, color = Color(0xFF7B61FF), onClick = onRestart, modifier = Modifier.pressScale().testTag("btn_deck_restart")) {
            Text("Ulangi dari awal", color = Color.White, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
        }
    }
}

/** Semburan emoji (mis. 🍔☕🍕) saat promo disimpan. Tidak tampil bila "kurangi gerak" aktif. */
@Composable
private fun EmojiBurst(key: Int, emoji: String) {
    if (key == 0 || rememberReduceMotion()) return
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { progress.animateTo(1f, tween(900)) }
    if (progress.value >= 1f) return
    val density = LocalDensity.current
    val radius = with(density) { 150.dp.toPx() }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        val count = 12
        repeat(count) { i ->
            val p = SwipeDeckMath.burstParticle(i, count, progress.value, radius)
            Text(
                text = if (i % 3 == 0) "✨" else emoji,
                fontSize = 30.sp,
                modifier = Modifier
                    .graphicsLayer {
                        translationX = p[0]; translationY = p[1]
                        scaleX = p[2]; scaleY = p[2]
                        alpha = p[3]
                    }
            )
        }
    }
}
