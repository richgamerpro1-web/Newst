package id.newst.ui.swipe

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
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
import id.newst.data.local.PromoItem
import id.newst.ui.components.desktop.ActSheet
import id.newst.ui.components.desktop.HeroAct
import id.newst.ui.components.desktop.rememberMoveSheets
import id.newst.ui.icons.MhIcons
import id.newst.ui.motion.pressScale
import id.newst.ui.motion.rememberReduceMotion
import id.newst.ui.reader.ArticlePush
import id.newst.ui.reader.PushLine
import id.newst.ui.reader.PushScene
import id.newst.ui.reader.PushStriker
import id.newst.ui.reader.rememberPushSheets
import id.newst.ui.reader.rememberPushTalk
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
 * emoji), kiri = lewati. Kartu atas miring 3D mengikuti jari, kartu di belakang naik dengan pegas halus. Selama kartunya
 * digeser satu hero membantu mendorong ([ArticlePush.deck]), dan hero yang beraksi mengatakan sesuatu ([DeckLine]).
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
    // Urutan dikunci saat dek dibuka: sinkron otomatis tidak boleh mengganti kartu yang sedang dilihat.
    var opened by remember { mutableStateOf(items) }
    LaunchedEffect(items) { if (opened.isEmpty()) opened = items }
    val deck = remember(opened, items, filter) {
        val live = items.associateBy { it.id }
        SwipeDeckMath.filter(opened, filter).map { live[it.id] ?: it }
    }
    var index by rememberSaveable(filter) { mutableIntStateOf(0) }
    val history = remember(filter) { mutableStateListOf<Int>() }
    var burstKey by remember { mutableIntStateOf(0) }
    var burstEmoji by remember { mutableStateOf("🍔") }
    var savedCount by rememberSaveable { mutableIntStateOf(0) }

    // Reaksi hero (mati otomatis bila "Hapus animasi" aktif): tombol memakai jalur animasi yang sama dengan swipe.
    val heroes = !rememberReduceMotion()
    var deckCommand by remember { mutableStateOf<DeckCommand?>(null) }
    var commandSeq by remember { mutableIntStateOf(0) }
    var saveTick by remember { mutableIntStateOf(0) }
    var undoTick by remember { mutableIntStateOf(0) }
    var emergeIndex by remember { mutableIntStateOf(-1) }
    var assembleTick by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf<DeckSaid?>(null) }
    var lines by remember { mutableIntStateOf(0) }
    fun say(line: DeckLine, right: Boolean) {
        if (heroes) said = DeckSaid(line, right, ++lines)
    }
    LaunchedEffect(said) {
        if (said != null) {
            delay(DECK_LINE_MS)
            said = null
        }
    }
    val acts = rememberSwipeActs(heroes)
    // Sheet semua hero hanya dipegang di sekitar simpanan kesepuluh.
    var assembling by remember { mutableStateOf(false) }
    LaunchedEffect(assembleTick) {
        if (assembleTick > 0) {
            assembling = true
            delay(HeroReactionMath.ASSEMBLE_TOTAL_MS.toLong())
            assembling = false
        }
    }
    val crowd = rememberMoveSheets(HeroReactionMath.ASSEMBLE, wanted = heroes && (assembling || HeroReactionMath.nearAssemble(savedCount)))

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Tanpa ini sentuhan di area kosong menembus ke kartu feed di belakang.
            .pointerInput(Unit) {}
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
                        onClick = { filter = f; emergeIndex = -1; deckCommand = null },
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
                    EmptyDeck(filter = filter, onRestart = { opened = items; index = 0; history.clear(); emergeIndex = -1 })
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
                                saveTick++
                                if (HeroReactionMath.shouldAssemble(savedCount)) {
                                    assembleTick++
                                    say(DeckLine.ASSEMBLE, right = false)
                                } else {
                                    say(DeckLine.SAVE, right = false)
                                }
                            }
                            emergeIndex = -1
                            history.add(index)
                            index++
                        },
                        onOpen = onOpen,
                        heroes = heroes,
                        acts = acts,
                        command = deckCommand,
                        onCommandHandled = { deckCommand = null },
                        emergeIndex = emergeIndex,
                        emergeTick = undoTick,
                        onSay = ::say,
                        saying = said != null
                    )
                }
                EmojiBurst(key = burstKey, emoji = burstEmoji)
                if (heroes) {
                    CapShieldReaction(trigger = saveTick, acts = acts)
                    AssembleReaction(trigger = assembleTick, sheets = crowd)
                    DeckSpeech(said, Modifier.matchParentSize())
                }
                IronManIntro(enabled = heroes)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)
            ) {
                DeckButton("✕", "Lewati", Color(0xFFFF5A5F), enabled = index < deck.size, tag = "btn_deck_skip") {
                    if (heroes) {
                        commandSeq++
                        deckCommand = DeckCommand(commandSeq, SwipeDecision.SKIP)
                    } else {
                        history.add(index); index++
                    }
                }
                DeckButton("↶", "Kembali", Color(0xFFFFC145), enabled = history.isNotEmpty(), small = true, tag = "btn_deck_undo") {
                    index = history.removeAt(history.lastIndex)
                    if (heroes) {
                        emergeIndex = index
                        undoTick++
                        say(DeckLine.UNDO, right = false)
                    }
                }
                DeckButton("♥", "Simpan", Color(0xFF30C26A), enabled = index < deck.size, tag = "btn_deck_save") {
                    if (heroes) {
                        commandSeq++
                        deckCommand = DeckCommand(commandSeq, SwipeDecision.SAVE)
                    } else {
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
}

/** Perintah dari tombol bawah: dijalankan lewat animasi kartu yang sama dengan swipe. */
private data class DeckCommand(val id: Int, val decision: SwipeDecision)

@Composable
private fun SwipeStack(
    deck: List<PromoItem>,
    index: Int,
    onDecided: (PromoItem, SwipeDecision) -> Unit,
    onOpen: (PromoItem) -> Unit,
    heroes: Boolean = false,
    acts: Map<HeroAct, ActSheet> = emptyMap(),
    command: DeckCommand? = null,
    onCommandHandled: () -> Unit = {},
    emergeIndex: Int = -1,
    emergeTick: Int = 0,
    onSay: (line: DeckLine, right: Boolean) -> Unit = { _, _ -> },
    /** Hero lain sedang bicara: pendorong kartunya diam. */
    saying: Boolean = false
) {
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val offsetX = remember(index) { Animatable(0f) }
        val offsetY = remember(index) { Animatable(0f) }
        // Dibaca saat menggambar, bukan saat menyusun: menggeser kartu tidak menyusun ulang seluruh tumpukan tiap gambar.
        val progress = { SwipeDeckMath.progress(offsetX.value, widthPx) }
        var grip by remember(index) { mutableFloatStateOf(1f) }
        var homing by remember(index) { mutableStateOf<Job?>(null) }

        // Reaksi hero yang terikat ke kartu atas (lihat HeroReactionMath).
        val pushApproach = remember(index) { Animatable(0f) }
        val pushMs = remember(index) { Animatable(0f) }
        var pushing by remember(index) { mutableStateOf(false) }
        var busy by remember(index) { mutableStateOf(false) }
        val emergeMs = remember(index, emergeTick) {
            Animatable(if (heroes && emergeTick > 0 && emergeIndex == index) 0f else HeroReactionMath.UNDO_TOTAL_MS.toFloat())
        }
        LaunchedEffect(emergeMs) {
            if (emergeMs.value < HeroReactionMath.UNDO_TOTAL_MS) {
                emergeMs.animateTo(
                    HeroReactionMath.UNDO_TOTAL_MS.toFloat(),
                    tween(HeroReactionMath.UNDO_TOTAL_MS, easing = LinearEasing)
                )
            }
        }
        val webMs = remember(index) { Animatable(HeroReactionMath.WEB_TOTAL_MS.toFloat()) }
        var webFromLeft by remember(index) { mutableStateOf(true) }
        val boltMs = remember { Animatable(HeroReactionMath.BOLT_TOTAL_MS.toFloat()) }
        var boltOnRight by remember { mutableStateOf(false) }
        var boltTargetX by remember { mutableFloatStateOf(0f) }

        // Hero yang membantu mendorong selama kartunya digeser. [running] = yang jurusnya sedang melempar kartunya keluar.
        var helps by remember { mutableIntStateOf(ArticlePush.nextInDeck) }
        val helper = ArticlePush.turn(helps, ArticlePush.deck)
        val helperSheets = rememberPushSheets(helps, wanted = heroes, among = ArticlePush.deck)
        var running by remember { mutableStateOf<PushStriker?>(null) }
        val scene = remember(widthPx, heightPx, density.density) {
            PushScene(widthPx, widthPx, heightPx * CARD_HEIGHT, 14f * density.density, { SwipeDeckMath.rotationY(it, widthPx) }, { x, grip -> SwipeDeckMath.rotationZ(x, widthPx, grip) })
        }

        /** Pembantu sebelumnya menyingkir begitu kartu berikutnya disentuh atau dilempar. */
        fun clearRunning() {
            val old = running ?: return
            if (old.alpha == 1f) scope.launch {
                old.fade()
                if (running === old) running = null
            }
        }

        val top = deck[index]

        /** Kartu atas keluar (SAVE kanan / SKIP kiri) meneruskan kecepatan jari, dengan reaksi hero bila aktif. */
        fun fling(decision: SwipeDecision, vx: Float, vy: Float = 0f) {
            if (busy) return
            busy = true
            clearRunning()
            val fast = heroes && HeroReactionMath.isFastFling(vx, widthPx)
            // Digeser dengan jari: hero yang sudah mendorong menyelesaikannya. Lewat tombol: War Machine yang datang.
            val helped = helper.takeIf { heroes && it.heroId in helperSheets && offsetX.value != 0f && (offsetX.value > 0f) == (decision == SwipeDecision.SAVE) }
            val heroSkip = heroes && decision == SwipeDecision.SKIP && !fast && helped == null
            if (heroSkip) onSay(DeckLine.SKIP, true)
            if (fast) {
                onSay(DeckLine.FAST, decision == SwipeDecision.SAVE)
                // Di sisi yang dituju kartu: saat menyimpan, kiri bawah milik Captain America.
                boltOnRight = decision == SwipeDecision.SAVE
                boltTargetX = offsetX.value
                scope.launch {
                    boltMs.snapTo(0f)
                    boltMs.animateTo(
                        HeroReactionMath.BOLT_TOTAL_MS.toFloat(),
                        tween(HeroReactionMath.BOLT_TOTAL_MS, easing = LinearEasing)
                    )
                }
            }
            scope.launch {
                if (heroSkip) {
                    pushing = true
                    val total = HeroReactionMath.PUSH_APPROACH_MS + HeroReactionMath.PUSH_EXIT_MS
                    launch { pushMs.animateTo(total.toFloat(), tween(total, easing = LinearEasing)) }
                    // Kartu tetap meluncur pelan selama War Machine datang, tidak membeku di udara.
                    launch { offsetX.animateDecay(vx, exponentialDecay(GLIDE_FRICTION)) }
                    pushApproach.animateTo(1f, tween(HeroReactionMath.PUSH_APPROACH_MS, easing = LinearOutSlowInEasing))
                }
                // Sampai tepat hilang dari layar; dengan War Machine lebih jauh karena ia ikut keluar bersama kartunya.
                val target = widthPx * (if (heroSkip) 1.6f else 1.3f) * (if (decision == SwipeDecision.SAVE) 1f else -1f)
                val distance = target - offsetX.value
                val speed = if (heroSkip) offsetX.velocity else vx
                val exitMs = if (heroSkip) HeroReactionMath.PUSH_EXIT_MS else SwipeDeckMath.exitMs(distance, speed)
                val start = SwipeDeckMath.startSlope(distance, speed, exitMs)
                if (helped != null) {
                    val card = offsetX
                    val saved = decision == SwipeDecision.SAVE
                    // Saat menyimpan, kiri bawah milik Captain America: ia menyelesaikan jurusnya lebih cepat.
                    val striker = PushStriker(helped, card.value, grip, { card.value }, strikeMs = if (saved) minOf(helped.strikeMs, exitMs.toFloat()) else helped.strikeMs)
                    running = striker
                    helps++
                    ArticlePush.nextInDeck = helps
                    scope.launch {
                        striker.play()
                        if (running === striker) running = null
                    }
                }
                launch { offsetY.animateDecay(vy, exponentialDecay(EXIT_FRICTION)) }
                offsetX.animateTo(target, tween(exitMs, easing = Easing { SwipeDeckMath.carry(it, start, end = 1.7f) }))
                offsetY.stop()
                onDecided(top, decision)
            }
        }

        LaunchedEffect(command) {
            val c = command ?: return@LaunchedEffect
            onCommandHandled()
            fling(c.decision, 0f)
        }

        /** Kartu dilepas sebelum cukup jauh: pulang ke tengah, dipegas atau ditarik Spider-Man. */
        fun comeHome(vx: Float, vy: Float) {
            homing = scope.launch {
                if (heroes && abs(offsetX.value) > widthPx * HeroReactionMath.WEB_MIN_PULL) {
                    webFromLeft = offsetX.value > 0f
                    onSay(DeckLine.CANCEL, !webFromLeft)
                    launch {
                        webMs.snapTo(0f)
                        webMs.animateTo(HeroReactionMath.WEB_TOTAL_MS.toFloat(), tween(HeroReactionMath.WEB_TOTAL_MS, easing = LinearEasing))
                    }
                    // Sampai jaringnya menempel kartu masih meluncur pelan, lalu ditarik kembali ke tengah.
                    launch { offsetY.animateDecay(vy, exponentialDecay(GLIDE_FRICTION)) }
                    launch { offsetX.animateDecay(vx, exponentialDecay(GLIDE_FRICTION)) }
                    delay(HeroReactionMath.WEB_ATTACH_MS.toLong())
                    val pull = tween<Float>(HeroReactionMath.WEB_PULL_MS, easing = HeroReactionMath::webPull)
                    launch { offsetX.animateTo(0f, pull) }
                    offsetY.animateTo(0f, pull)
                } else {
                    launch { offsetX.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), initialVelocity = vx) }
                    offsetY.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), initialVelocity = vy)
                }
            }
        }

        // Kartu belakang dulu, lalu kartu atas. Satu daftar: kartu berikutnya naik tanpa dibuat ulang saat gilirannya tiba.
        for (depth in SwipeDeckMath.VISIBLE_STACK downTo 0) {
            val item = deck.getOrNull(index + depth) ?: continue
            if (depth == 0) UndoPortal(elapsedMs = emergeMs, widthPx = widthPx)
            key(item.id) {
                val placed = if (depth == 0) {
                    Modifier
                        // Di luar lapisan yang bergerak: posisi jari dibaca apa adanya, jadi kecepatannya benar.
                        .pointerInput(top.id, widthPx) {
                            val tracker = VelocityTracker()
                            var holding = false
                            detectDragGestures(
                                onDragStart = { at ->
                                    // Kartu yang sudah dilempar tidak bisa direbut lagi; yang sedang pulang bisa.
                                    holding = !busy
                                    if (holding) {
                                        homing?.cancel()
                                        clearRunning()
                                        scope.launch { webMs.snapTo(HeroReactionMath.WEB_TOTAL_MS.toFloat()) }
                                        if (abs(offsetX.value) < 1f) grip = SwipeDeckMath.gripAt(at.y / size.height)
                                        tracker.resetTracking()
                                    }
                                },
                                onDragEnd = {
                                    if (holding) {
                                        val v = tracker.calculateVelocity()
                                        val decision = SwipeDeckMath.decide(offsetX.value, v.x, widthPx)
                                        if (decision == SwipeDecision.RETURN) comeHome(v.x, v.y * DRAG_Y) else fling(decision, v.x, v.y * DRAG_Y)
                                    }
                                },
                                onDragCancel = { if (holding) comeHome(0f, 0f) }
                            ) { change, drag ->
                                change.consume()
                                if (!holding) return@detectDragGestures
                                tracker.addPointerInputChange(change)
                                // Langsung, tanpa menunggu gambar berikutnya: kartu menempel di jari.
                                scope.launch(start = CoroutineStart.UNDISPATCHED) { offsetX.snapTo(offsetX.value + drag.x) }
                                scope.launch(start = CoroutineStart.UNDISPATCHED) { offsetY.snapTo(offsetY.value + drag.y * DRAG_Y) }
                            }
                        }
                        .graphicsLayer {
                            val em = emergeMs.value
                            translationX = offsetX.value
                            translationY = offsetY.value
                            rotationY = if (reduceMotion) 0f else SwipeDeckMath.rotationY(offsetX.value, widthPx)
                            rotationZ = SwipeDeckMath.rotationZ(offsetX.value, widthPx, grip)
                            cameraDistance = 14f * density.density
                            // Setelah "Kembali": kartu keluar dari tengah portal (1 = tampil normal).
                            scaleX = HeroReactionMath.emergeScale(em)
                            scaleY = HeroReactionMath.emergeScale(em)
                            alpha = HeroReactionMath.emergeAlpha(em)
                        }
                        .testTag("deck_top_card")
                } else {
                    Modifier.graphicsLayer {
                        val p = progress()
                        val s = SwipeDeckMath.stackScale(depth, p)
                        // Mengecil dari tepi bawah: kartu belakang menyembul penuh di bawah kartu atas.
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleX = s
                        scaleY = s
                        alpha = SwipeDeckMath.stackAlpha(depth, p)
                        translationY = SwipeDeckMath.stackOffsetDp(depth, p) * density.density
                        rotationX = SwipeDeckMath.stackTiltX(depth, p)
                        cameraDistance = 14f * density.density
                    }
                }
                DeckCard(
                    item = item,
                    modifier = placed,
                    swipeProgress = if (depth == 0) progress else NoSwipe,
                    dim = { if (depth == 0) 0f else SwipeDeckMath.stackDim(depth, progress()) },
                    onClick = if (depth == 0) ({ onOpen(top) }) else null
                )
            }
        }

        // Reaksi hero di atas kartu; semuanya dibaca saat menggambar, jadi kartunya tidak ikut disusun ulang.
        val card = { Offset(offsetX.value, offsetY.value) }
        if (pushing) {
            WarMachinePush(approach = { pushApproach.value }, elapsedMs = { pushMs.value }, card = card, acts = acts)
        }
        val moving by remember(offsetX) { derivedStateOf { offsetX.value != 0f || running != null } }
        if (heroes && !pushing) {
            if (moving && helperSheets.isNotEmpty()) {
                val clock = remember { mutableFloatStateOf(0f) }
                LaunchedEffect(Unit) {
                    val start = withFrameMillis { it }
                    while (true) withFrameMillis { clock.floatValue = (it - start).toFloat() }
                }
                val shown = running
                Canvas(Modifier.matchParentSize().testTag("deck_helper_${(shown?.move ?: helper).heroId}")) {
                    if (shown != null) {
                        val sheets = helperSheets[shown.move.heroId] ?: return@Canvas
                        scene.draw(this, shown.move, sheets, scene.striking(shown, clock.floatValue), shown.cardX, shown.grip, shown.right, shown.alpha)
                    } else if (offsetX.value != 0f && !busy) {
                        val sheets = helperSheets[helper.heroId] ?: return@Canvas
                        // Begitu Spider-Man menempelkan jaringnya untuk menarik kartu pulang, pendorongnya sudah mundur.
                        val web = webMs.value
                        val giving = if (web < HeroReactionMath.WEB_TOTAL_MS) (1f - web / HeroReactionMath.WEB_ATTACH_MS).coerceAtLeast(0f) else 1f
                        val x = offsetX.value
                        scene.draw(this, helper, sheets, scene.dragged(helper, x, grip, minOf(giving, ArticlePush.approach(progress())), clock.floatValue), x, grip, right = x < 0f)
                    }
                }
            }
            val talking by rememberPushTalk {
                running?.move ?: helper.takeIf { !saying && !busy && it.heroId in helperSheets && ArticlePush.approach(progress()) >= ArticlePush.TALK_AT }
            }
            PushLine(talking.takeIf { !saying }, foot = {
                val striker = running
                val x = offsetX.value
                when {
                    striker != null -> scene.striking(striker, 0f).takeIf { !it.away }?.let { if (striker.right) it.x else -it.x }
                    x != 0f -> scene.dragged(helper, x, grip, ArticlePush.approach(progress()), 0f).let { if (x < 0f) it.x else -it.x }
                    else -> null
                }
            }, k = scene.k, cardHeight = CARD_HEIGHT)
        }
        val pulling by remember(webMs) { derivedStateOf { webMs.value < HeroReactionMath.WEB_TOTAL_MS } }
        if (pulling) SpiderManPull(elapsedMs = { webMs.value }, card = card, fromLeft = webFromLeft, acts = acts)
        val striking by remember(boltMs) { derivedStateOf { boltMs.value < HeroReactionMath.BOLT_TOTAL_MS } }
        if (striking) ThorStrike(elapsedMs = { boltMs.value }, onRight = boltOnRight, targetX = boltTargetX, acts = acts)
    }
}

/** Tinggi kartu terhadap wadahnya. */
private const val CARD_HEIGHT = 0.88f

/** Kembali: Doctor Strange membuka portal di belakang kartu yang dikembalikan. Hanya bagian ini yang disusun ulang tiap gambar. */
@Composable
private fun UndoPortal(elapsedMs: Animatable<Float, *>, widthPx: Float) {
    val ms = elapsedMs.value
    if (ms >= HeroReactionMath.UNDO_TOTAL_MS || HeroReactionMath.strangeAlpha(ms) <= 0f) return
    val spec = HeroSwipeAssets.STRANGE_PORTAL
    HeroFrame(
        spec = spec,
        frame = HeroReactionMath.portalFrame(ms, spec.frameCount),
        pixel = HeroReactionMath.pixelScale(widthPx, spec.frameWidth, 0.95f),
        modifier = Modifier.graphicsLayer { alpha = HeroReactionMath.strangeAlpha(elapsedMs.value) }
    )
}

private val NoSwipe: () -> Float = { 0f }

/** Gerak naik-turun kartu mengikuti jari sebagian saja. */
private const val DRAG_Y = 0.4f

/** Gesekan saat kartu meluncur menunggu hero datang, dan saat keluar layar. */
private const val GLIDE_FRICTION = 3f
private const val EXIT_FRICTION = 0.8f

/** [swipeProgress] dan [dim] dibaca saat menggambar, jadi kartunya tidak disusun ulang tiap gambar. */
@Composable
private fun DeckCard(
    item: PromoItem,
    modifier: Modifier = Modifier,
    swipeProgress: () -> Float = NoSwipe,
    dim: () -> Float = NoSwipe,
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
        modifier = modifier.fillMaxWidth().fillMaxHeight(CARD_HEIGHT)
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
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFF0B0B16), alpha = dim().coerceIn(0f, 0.8f)) })
            // Stempel SIMPAN / LEWATI yang menguat saat digeser.
            val side by remember(swipeProgress) { derivedStateOf { swipeProgress().let { if (it > 0.05f) 1 else if (it < -0.05f) -1 else 0 } } }
            if (side > 0) {
                Stamp("SIMPAN ♥", Color(0xFF30C26A), swipeProgress, Modifier.align(Alignment.TopStart).padding(22.dp), -14f)
            } else if (side < 0) {
                Stamp("LEWATI", Color(0xFFFF5A5F), { -swipeProgress() }, Modifier.align(Alignment.TopEnd).padding(22.dp), 14f)
            }
        }
    }
}

@Composable
private fun Stamp(text: String, color: Color, strength: () -> Float, modifier: Modifier, angle: Float) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(3.dp, color),
        modifier = modifier.graphicsLayer {
            val k = strength().coerceIn(0f, 1f)
            alpha = k
            rotationZ = angle
            val s = 0.8f + 0.25f * k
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
        // Lembar gambar pemilik repo bergantian merayakan dek yang selesai (emoji bila "Hapus animasi" aktif).
        if (rememberReduceMotion()) Text("🎉", fontSize = 64.sp) else StrangeAuraBadge()
        Text(if (filter == DeckFilter.ALL) "Semua kartu sudah dilihat" else "Semua kartu ${filter.label.lowercase()} sudah dilihat", color = Color.White, style = MaterialTheme.typography.titleMedium)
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
    val done by remember(key) { derivedStateOf { progress.value >= 1f } }
    if (done) return
    val density = LocalDensity.current
    val radius = with(density) { 150.dp.toPx() }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        val count = 12
        repeat(count) { i ->
            Text(
                text = if (i % 3 == 0) "✨" else emoji,
                fontSize = 30.sp,
                modifier = Modifier
                    .graphicsLayer {
                        val p = SwipeDeckMath.burstParticle(i, count, progress.value, radius)
                        translationX = p[0]; translationY = p[1]
                        scaleX = p[2]; scaleY = p[2]
                        alpha = p[3]
                    }
            )
        }
    }
}
