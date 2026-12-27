package id.newst.ui.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.newst.data.StockStatus
import id.newst.data.local.PromoItem
import id.newst.smartfeed.FeedAction
import id.newst.ui.components.PromoDetailBody
import id.newst.ui.components.desktop.CameoCue
import id.newst.ui.components.desktop.HeroCameo
import id.newst.ui.discover.CategoryStyles
import id.newst.ui.glasmio.GlasmioTheme
import id.newst.ui.icons.MhIcons
import id.newst.ui.motion.rememberReduceMotion
import id.newst.ui.motion.rememberTapHaptic
import id.newst.ui.swipe.SwipeDecision
import id.newst.ui.swipe.SwipeDeckMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Artikel yang dicari saat kembali ke feed: yang terakhir dibaca dulu, lalu tetangga sebelumnya bila sudah hilang. */
internal fun returnTargets(ids: List<String>, startIndex: Int, index: Int): List<String> =
    if (index == startIndex) emptyList() else ids.subList(0, index + 1).asReversed()

/**
 * Layar baca artikel: tumpukan kartu 3D. Geser kiri = berikutnya, geser kanan = sebelumnya. Kartunya didorong ke-14 hero bergantian.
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
    // Warna suasana beralih halus saat kategori artikel berganti, dan hanya digambar ulang, tidak disusun ulang.
    val glow = animateColorAsState(CategoryStyles.of(current).glow.copy(alpha = 0.30f).compositeOver(background), tween(260), label = "glow")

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
            .drawBehind { drawRect(Brush.verticalGradient(listOf(glow.value, background, background))) }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("article_reader")
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        var offset by remember { mutableFloatStateOf(0f) }
        var grip by remember { mutableFloatStateOf(1f) }
        var dragging by remember { mutableStateOf(false) }
        /** Kartu sedang pulang ke tengah; sentuhan berikutnya langsung menangkapnya. */
        var homing by remember { mutableStateOf<Job?>(null) }
        /** Kartu yang sudah dilempar, dari yang paling lama. Artikel berikutnya tidak menunggu mereka keluar. */
        val leaving = remember { mutableStateListOf<LeavingCard>() }
        /** Artikel yang boleh disusun di belakang kartu atas; tetangga baru menunggu sampai layar tenang. */
        var warm by remember { mutableStateOf(setOf(index)) }
        var lastStep by remember { mutableIntStateOf(1) }
        var cardHeight by remember { mutableIntStateOf(0) }
        /** Giliran mendorong; dilanjutkan saat artikel lain dibuka. */
        var pushes by remember { mutableIntStateOf(ArticlePush.next) }
        val heroSheets = rememberPushSheets(pushes, wanted = entered && !reduceMotion && ids.size > 1)
        val hero = ArticlePush.turn(pushes)
        /** Hero yang mampir ke bawah layar untuk menanggapi tombol. */
        var cameo by remember { mutableStateOf<CameoCue?>(null) }
        var cameos by remember { mutableIntStateOf(0) }
        fun react(cue: CameoCue) {
            cameo = cue
            cameos++
        }

        LaunchedEffect(index, entered) {
            if (!entered) return@LaunchedEffect
            snapshotFlow { leaving.isEmpty() && !dragging }.first { it }
            // Satu artikel per gambar, yang searah bacaan dulu.
            withFrameNanos { }
            warm = warm + (index + lastStep)
            withFrameNanos { }
            warm = warm + (index - lastStep)
        }

        fun release() {
            homing?.cancel()
            homing = null
        }

        /** Lempar kartu atas ke samping. Artikel berikutnya langsung menjadi kartu atas dan sudah bisa digeser. */
        fun go(step: Int, velocity: Float = 0f) {
            val next = index + step
            if (closing || next !in ids.indices) return
            release()
            haptic()
            // Artikel tujuan bisa jadi masih dalam perjalanan keluar: ambil kembali.
            leaving.filter { it.id == ids[next] }.forEach { it.motion?.cancel(); leaving.remove(it) }
            if (!reduceMotion) {
                val card = LeavingCard(ids[index], offset, grip, hero)
                leaving += card
                pushes++
                ArticlePush.next = pushes
                val byButton = offset == 0f && velocity == 0f
                val distance = -step * widthPx * ArticlePush.EXIT_WIDTHS - offset
                val ms = SwipeDeckMath.exitMs(distance, velocity)
                val start = SwipeDeckMath.startSlope(distance, velocity, ms)
                val from = offset
                card.motion = scope.launch {
                    if (byButton) animate(0f, -step.toFloat(), animationSpec = tween(ArticlePush.ARRIVE_MS, easing = LinearOutSlowInEasing)) { v, _ -> card.arrived = v }
                    animate(from, from + distance, animationSpec = tween(ms, easing = Easing { SwipeDeckMath.carry(it, start, end = 1.7f) })) { v, _ -> card.x = v }
                    leaving.remove(card)
                }
            }
            warm = setOf(index, next)
            lastStep = step
            index = next
            offset = 0f
            grip = 1f
        }

        /** Tumpukan masih naik selama kartu yang dilempar belum cukup jauh. Hanya kartu sebelum [until] yang dihitung. */
        fun rising(until: Int = leaving.size): Float {
            var left = 0f
            for (k in 0 until minOf(until, leaving.size)) left += 1f - SwipeDeckMath.rise(SwipeDeckMath.progress(leaving[k].x, widthPx))
            return left
        }
        fun lift(): Float = SwipeDeckMath.rise(SwipeDeckMath.progress(offset, widthPx))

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
                    .onSizeChanged { cardHeight = it.height }
                    .draggable(
                        orientation = Orientation.Horizontal,
                        enabled = !closing && ids.size > 1,
                        startDragImmediately = homing != null,
                        state = rememberDraggableState { delta ->
                            // Di ujung daftar kartu terasa berat, tanda tidak ada artikel lagi di arah itu.
                            val hasTarget = index + (if (offset + delta < 0f) 1 else -1) in ids.indices
                            offset += if (hasTarget) delta else delta * 0.22f
                        },
                        onDragStarted = { at ->
                            release()
                            dragging = true
                            if (abs(offset) < 1f && cardHeight > 0) grip = SwipeDeckMath.gripAt(at.y / cardHeight)
                        },
                        onDragStopped = { velocity ->
                            dragging = false
                            val step = when (SwipeDeckMath.decide(offset, velocity, widthPx)) {
                                SwipeDecision.SKIP -> 1
                                SwipeDecision.SAVE -> -1
                                SwipeDecision.RETURN -> 0
                            }
                            if (step != 0 && index + step in ids.indices) {
                                go(step, velocity)
                            } else if (offset != 0f) {
                                if (step != 0) react(if (step > 0) CameoCue.LAST else CameoCue.FIRST)
                                homing = scope.launch {
                                    animate(offset, 0f, velocity, spring(0.75f, Spring.StiffnessMediumLow)) { v, _ -> offset = v }
                                    homing = null
                                }
                            }
                        }
                    )
            ) {
                val toPrevious by remember { derivedStateOf { offset > 0f } }
                val towards by remember { derivedStateOf { if (offset > 0f) -1 else if (offset < 0f) 1 else 0 } }

                // Tetangga, kartu atas, lalu kartu yang sedang keluar. Satu daftar: artikel tidak disusun ulang saat berganti peran.
                val out = leaving.map { it.id }
                val cards = listOf(index - 1, index + 1).filter { it in ids.indices && ids[it] !in out && (it in warm || it == index + towards) } +
                    index + out.asReversed().map { ids.indexOf(it) }
                // Bidang kosong memberi kedalaman tanpa menyusun artikel ketiga, dan mengisi tempat tetangga yang belum siap.
                for (depth in 2 downTo 1) {
                    val i = if (toPrevious) index - depth else index + depth
                    if (i in ids.indices && (depth == 2 || i !in cards || ids[i] in out)) {
                        key(depth) { ReaderCard(Modifier.graphicsLayer { place(depth + rising() - lift()) }) {} }
                    }
                }
                cards.forEach { i ->
                    val item = article(i) ?: return@forEach
                    key(item.id) {
                        val flying = out.indexOf(item.id)
                        ReaderCard(
                            when {
                                i == index -> Modifier
                                    .graphicsLayer { place(rising(), offset, widthPx, grip) }
                                    .testTag("reader_card")
                                flying >= 0 -> Modifier
                                    .graphicsLayer { leaving.getOrNull(flying)?.let { place(rising(until = flying), it.x, widthPx, it.grip) } }
                                    .clearAndSetSemantics { testTag = "reader_card_leaving" }
                                else -> Modifier
                                    .graphicsLayer {
                                        // Hanya tetangga di arah geser yang terlihat; yang lain sudah siap tetapi tidak digambar.
                                        alpha = if ((i < index) == toPrevious) 1f else 0f
                                        place(1f + rising() - lift())
                                    }
                                    .clearAndSetSemantics { testTag = if (i < index) "reader_card_previous" else "reader_card_next" }
                            }
                        ) {
                            PromoDetailBody(
                                item = item,
                                onToggleSave = {
                                    edited[item.id] = item.copy(isSaved = !item.isSaved)
                                    react(if (item.isSaved) CameoCue.UNSAVED else CameoCue.SAVED)
                                    onToggleSave(item)
                                },
                                onDeleteSaved = {
                                    onDeleteSaved(item)
                                    close()
                                },
                                onUpdateStock = { status ->
                                    edited[item.id] = item.copy(statusStok = status)
                                    react(CameoCue.STOCK)
                                    onUpdateStock(item, status)
                                },
                                active = i == index,
                                onOpenSource = { url ->
                                    react(CameoCue.SOURCE)
                                    onInteract(item, FeedAction.SOURCE_CLICK)
                                    onOpenSource(url)
                                },
                                onOpenInAppThreads = { url ->
                                    onInteract(item, FeedAction.SOURCE_CLICK)
                                    onOpenInAppThreads(item, url)
                                },
                                onShared = {
                                    react(CameoCue.SHARED)
                                    onInteract(item, FeedAction.SHARE)
                                },
                                trustSection = { trustSection(item) }
                            )
                        }
                    }
                }

                // Satu hero mendorong kartu yang digeser, lalu ikut keluar bersamanya.
                val cardWidthPx = with(LocalDensity.current) { CARD_MAX_WIDTH.toPx() }
                val moving by remember { derivedStateOf { offset != 0f || leaving.isNotEmpty() } }
                if (moving && heroSheets.isNotEmpty()) {
                    val clock = remember { mutableFloatStateOf(0f) }
                    LaunchedEffect(Unit) {
                        val start = withFrameMillis { it }
                        while (true) withFrameMillis { clock.floatValue = (it - start).toFloat() }
                    }
                    if (towards != 0 && index + towards in ids.indices) {
                        PushingHero(hero, heroSheets[hero.heroId], { clock.floatValue }, { offset }, { grip }, widthPx, cardWidthPx)
                    }
                    leaving.forEach { card ->
                        key(card.id) {
                            PushingHero(card.hero, heroSheets[card.hero.heroId], { clock.floatValue }, { card.x }, { card.grip }, widthPx, cardWidthPx, { card.arrived })
                        }
                    }
                }
                val talking by rememberPushTalk {
                    leaving.lastOrNull()?.hero ?: hero.takeIf {
                        towards != 0 && index + towards in ids.indices && it.heroId in heroSheets &&
                            ArticlePush.approach(SwipeDeckMath.progress(offset, widthPx)) >= ArticlePush.TALK_AT
                    }
                }
                PushLine(talking, { leaving.lastOrNull()?.x ?: offset }, cardWidthPx)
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
        HeroCameo(cameo, cameos)
    }
}

/** Kartu yang sudah dilempar dan masih keluar layar. */
private class LeavingCard(val id: String, x: Float, val grip: Float, val hero: PushMove) {
    var x by mutableFloatStateOf(x)

    /** Hero yang datang lebih dulu sebelum kartunya bergerak (lewat tombol): -1..0 dari kanan, 0..1 dari kiri. */
    var arrived by mutableFloatStateOf(0f)
    var motion: Job? = null
}

/**
 * Letak satu kartu di tumpukan. [depth] 0 = kartu atas, 1 = tepat di belakangnya; pecahan berarti sedang naik.
 * Semua kartu memakai rumus yang sama, jadi pergantian kartu tidak pernah meloncat.
 */
private fun GraphicsLayerScope.place(depth: Float, x: Float = 0f, widthPx: Float = 0f, grip: Float = 1f) {
    val s = SwipeDeckMath.stackScaleAt(depth)
    scaleX = s
    scaleY = s
    translationX = x
    // Mengecil dari tepi bawah: kartu belakang menyembul di bawah kartu atas.
    translationY = SwipeDeckMath.STACK_STEP_DP * 0.5f * depth * density + (1f - s) * size.height / 2f
    rotationX = 3f * depth
    rotationY = readerRotationY(x, widthPx)
    rotationZ = readerRotationZ(x, widthPx, grip)
    cameraDistance = READER_CAMERA * density
}

/** Miringnya kartu artikel yang digeser sejauh [x]; dipakai juga oleh hero yang memegang tepinya. */
internal const val READER_CAMERA = 14f
internal fun readerRotationY(x: Float, widthPx: Float): Float = SwipeDeckMath.rotationY(x, widthPx)
internal fun readerRotationZ(x: Float, widthPx: Float, grip: Float): Float = SwipeDeckMath.rotationZ(x, widthPx, grip) * 0.6f

private val CARD_MAX_WIDTH = 640.dp

@Composable
private fun ReaderCard(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .widthIn(max = CARD_MAX_WIDTH)
            .fillMaxWidth()
            .fillMaxHeight()
            .shadow(12.dp, shape)
            .clip(shape)
            .background(GlasmioTheme.colors.groupedBackground)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
            // Tanpa ini sentuhan di bawah artikel pendek menembus ke tombol artikel di belakangnya.
            .pointerInput(Unit) {}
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
