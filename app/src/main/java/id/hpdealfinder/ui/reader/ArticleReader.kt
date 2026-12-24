package id.hpdealfinder.ui.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.smartfeed.FeedAction
import id.hpdealfinder.ui.components.PromoDetailBody
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberTapHaptic
import id.hpdealfinder.ui.swipe.SwipeDecision
import id.hpdealfinder.ui.swipe.SwipeDeckMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Artikel yang dicari saat kembali ke feed: yang terakhir dibaca dulu, lalu tetangga sebelumnya bila sudah hilang. */
internal fun returnTargets(ids: List<String>, startIndex: Int, index: Int): List<String> =
    if (index == startIndex) emptyList() else ids.subList(0, index + 1).asReversed()

/**
 * Layar baca artikel: tumpukan kartu 3D. Geser kiri = berikutnya, geser kanan = sebelumnya.
 *
 * Berpindah artikel hanya mengubah state di dalam layar ini. Feed di belakang diam dan baru diberi tahu lewat
 * [onClosing] saat pengguna kembali. Urutan artikel dikunci saat dibuka supaya sinkron otomatis tidak menggesernya.
 */
@Composable
fun ArticleReader(
    initial: PromoItem,
    items: List<PromoItem>,
    /** Benar saat layar ini menutup penuh isi di belakangnya (feed boleh berhenti digambar). */
    onCoverChange: (Boolean) -> Unit,
    /** Daftar id untuk posisi gulir feed, berurutan dari yang paling diinginkan; kosong = tidak perlu pindah. */
    onClosing: (List<String>) -> Unit,
    onClosed: () -> Unit,
    onToggleSave: (PromoItem) -> Unit,
    onDeleteSaved: (PromoItem) -> Unit,
    onUpdateStock: (PromoItem, StockStatus) -> Unit,
    onOpenSource: (String) -> Unit,
    onOpenInAppThreads: (PromoItem, String) -> Unit,
    /** Sumber dibuka atau artikel dibagikan, untuk minat pengguna. */
    onInteract: (PromoItem, FeedAction) -> Unit = { _, _ -> },
    /** Hasil pemeriksaan ulang terakhir; dipakai bila promonya sudah keluar dari feed. */
    rechecked: PromoItem? = null,
    trustSection: @Composable (PromoItem) -> Unit = {}
) {
    val ids = rememberSaveable { ArrayList(items.map { it.id }.takeIf { initial.id in it } ?: listOf(initial.id)) }
    val startIndex = remember { ids.indexOf(initial.id) }
    var index by rememberSaveable { mutableIntStateOf(startIndex) }

    // Data terbaru dipakai bila ada; artikel yang sudah keluar dari daftar tetap bisa dibaca dari salinannya.
    val opened = remember { (items + initial).associateBy { it.id } }
    val edited = remember { mutableStateMapOf<String, PromoItem>() }
    val live = remember(items) { items.associateBy { it.id } }
    fun article(i: Int): PromoItem? = ids.getOrNull(i)?.let { live[it] ?: edited[it] ?: opened[it] }
    LaunchedEffect(rechecked) { if (rechecked != null) edited[rechecked.id] = rechecked }

    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val haptic = rememberTapHaptic()
    val coverChange by rememberUpdatedState(onCoverChange)

    // 0 = di bawah layar, 1 = terbuka penuh.
    var shown by remember { mutableFloatStateOf(if (reduceMotion) 1f else 0f) }
    var entered by remember { mutableStateOf(reduceMotion) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) animate(0f, 1f, animationSpec = tween(280, easing = FastOutSlowInEasing)) { v, _ -> shown = v }
        entered = true
        if (!closing) coverChange(true)
    }
    DisposableEffect(Unit) { onDispose { coverChange(false) } }

    fun close() {
        if (closing) return
        closing = true
        onCoverChange(false)
        onClosing(returnTargets(ids, startIndex, index))
        scope.launch {
            if (!reduceMotion) animate(shown, 0f, animationSpec = tween(220, easing = FastOutSlowInEasing)) { v, _ -> shown = v }
            onClosed()
        }
    }
    BackHandler(onBack = ::close)

    val background = MaterialTheme.colorScheme.background
    val current = article(index) ?: initial
    val glow = CategoryStyles.of(current).glow.copy(alpha = 0.30f).compositeOver(background)

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            // Tanpa ini sentuhan di area kosong menembus ke kartu feed di belakang.
            .pointerInput(Unit) {}
            .graphicsLayer {
                translationY = (1f - shown) * size.height
                alpha = (shown * 2f).coerceAtMost(1f)
            }
            .background(Brush.verticalGradient(listOf(glow, background, background)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("article_reader")
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        var offset by remember(index) { mutableFloatStateOf(0f) }
        var busy by remember(index) { mutableStateOf(false) }
        var settle by remember(index) { mutableStateOf<Job?>(null) }

        /** Lempar kartu atas ke samping, lalu kartu di bawahnya menjadi kartu atas. */
        fun go(step: Int, velocity: Float = 0f) {
            if (busy || closing || index + step !in ids.indices) return
            busy = true
            settle?.cancel()
            haptic()
            scope.launch {
                if (!reduceMotion) {
                    animate(offset, -step * widthPx * 1.35f, velocity, tween(210, easing = FastOutSlowInEasing)) { v, _ -> offset = v }
                }
                index += step
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                IconButton(onClick = ::close, modifier = Modifier.testTag("btn_reader_close")) {
                    Icon(MhIcons.ArrowBack, contentDescription = "Kembali ke feed", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    text = CategoryStyles.of(current).label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (ids.size > 1) {
                    Text(
                        text = "${index + 1} / ${ids.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 14.dp).testTag("reader_position")
                    )
                }
            }

            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(top = 4.dp, bottom = 34.dp)
                    .draggable(
                        orientation = Orientation.Horizontal,
                        enabled = !busy && !closing && ids.size > 1,
                        state = rememberDraggableState { delta ->
                            // Di ujung daftar kartu terasa berat, tanda tidak ada artikel lagi di arah itu.
                            val hasTarget = index + (if (offset + delta < 0f) 1 else -1) in ids.indices
                            offset += if (hasTarget) delta else delta * 0.22f
                        },
                        onDragStarted = { settle?.cancel() },
                        onDragStopped = { velocity ->
                            val step = when (SwipeDeckMath.decide(offset, velocity, widthPx)) {
                                SwipeDecision.SKIP -> 1
                                SwipeDecision.SAVE -> -1
                                SwipeDecision.RETURN -> 0
                            }
                            if (step != 0 && index + step in ids.indices) {
                                go(step, velocity)
                            } else {
                                settle = scope.launch {
                                    animate(offset, 0f, animationSpec = spring(0.7f, Spring.StiffnessMediumLow)) { v, _ -> offset = v }
                                }
                            }
                        }
                    )
            ) {
                val progress = { SwipeDeckMath.progress(offset, widthPx) }
                val toPrevious by remember(index) { derivedStateOf { offset > 0f } }
                val behind = if (toPrevious) index - 1 else index + 1

                // Kartu ketiga hanya bidang kosong: memberi kedalaman tanpa menyusun artikel ketiga.
                if ((if (toPrevious) index - 2 else index + 2) in ids.indices) {
                    ReaderCard(Modifier.stacked(2, progress)) {}
                }
                // Hanya dua artikel yang disusun: yang dibaca dan satu tetangga di arah geser.
                (if (entered) listOf(behind, index) else listOf(index)).forEach { i ->
                    val item = article(i) ?: return@forEach
                    key(item.id) {
                        val isTop = i == index
                        ReaderCard(
                            if (isTop) {
                                Modifier
                                    .graphicsLayer {
                                        translationX = offset
                                        rotationY = SwipeDeckMath.rotationY(offset, widthPx)
                                        rotationZ = SwipeDeckMath.rotationZ(offset, widthPx) * 0.6f
                                        cameraDistance = 14f * density.density
                                    }
                                    .testTag("reader_card")
                            } else {
                                Modifier.stacked(1, progress)
                            }
                        ) {
                            PromoDetailBody(
                                item = item,
                                onToggleSave = {
                                    edited[item.id] = item.copy(isSaved = !item.isSaved)
                                    onToggleSave(item)
                                },
                                onDeleteSaved = {
                                    onDeleteSaved(item)
                                    close()
                                },
                                onUpdateStock = { status ->
                                    edited[item.id] = item.copy(statusStok = status)
                                    onUpdateStock(item, status)
                                },
                                onOpenSource = { url ->
                                    onInteract(item, FeedAction.SOURCE_CLICK)
                                    onOpenSource(url)
                                },
                                onOpenInAppThreads = { url ->
                                    onInteract(item, FeedAction.SOURCE_CLICK)
                                    onOpenInAppThreads(item, url)
                                },
                                onShared = { onInteract(item, FeedAction.SHARE) },
                                trustSection = { trustSection(item) }
                            )
                        }
                    }
                }
            }

            if (ids.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 10.dp)
                ) {
                    StepButton(MhIcons.ArrowBack, "Artikel sebelumnya", index > 0, "btn_reader_prev") { go(-1) }
                    Text(
                        text = "Geser kartu untuk artikel lain",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    StepButton(MhIcons.ArrowBack, "Artikel berikutnya", index < ids.lastIndex, "btn_reader_next", mirrored = true) { go(1) }
                }
            }
        }
    }
}

/** Kartu di belakang: mengecil dan condong, lalu naik ke depan mengikuti geseran kartu atas. */
@Composable
private fun Modifier.stacked(depth: Int, progress: () -> Float): Modifier {
    val density = LocalDensity.current.density
    return graphicsLayer {
        val p = progress()
        val s = SwipeDeckMath.stackScale(depth, p)
        transformOrigin = TransformOrigin(0.5f, 1f)
        scaleX = s
        scaleY = s
        translationY = SwipeDeckMath.stackOffsetDp(depth, p) * 0.5f * density
        rotationX = SwipeDeckMath.stackTiltX(depth, p) * 0.5f
        cameraDistance = 14f * density
    }
}

@Composable
private fun ReaderCard(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .fillMaxHeight()
            .shadow(12.dp, shape)
            .clip(shape)
            .background(GlasmioTheme.colors.groupedBackground)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
            .padding(top = 18.dp)
    ) { content() }
}

@Composable
private fun StepButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tag: String,
    mirrored: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (enabled) 3.dp else 0.dp,
        modifier = Modifier.size(48.dp).alpha(if (enabled) 1f else 0.4f).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp).graphicsLayer { if (mirrored) scaleX = -1f })
        }
    }
}
