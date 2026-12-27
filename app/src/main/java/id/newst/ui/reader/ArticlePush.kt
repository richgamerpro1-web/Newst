package id.newst.ui.reader

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActSheet
import id.newst.ui.components.desktop.HeroAct
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroActSheets
import id.newst.ui.components.desktop.HeroMoveData
import id.newst.ui.components.desktop.HeroMoveSheets
import id.newst.ui.components.desktop.Move
import id.newst.ui.components.desktop.MoveClip
import id.newst.ui.components.desktop.MoveScript
import id.newst.ui.components.desktop.PixelCorners
import id.newst.ui.components.desktop.drawCel
import id.newst.ui.glasmio.GlasmioTheme
import id.newst.ui.swipe.SwipeDeckMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Satu hero yang mendorong artikel dengan jurusnya sendiri. Semua gambarnya diambil apa adanya dari lembar aksi [kind] hero itu;
 * angka di [wind], [hold], dan [strike] = nomor gambar di aksinya, 30 gambar per detik.
 *
 * [wind] = ancang-ancang, mengikuti jari selama ia mendekat. [hold] = diputar terus selama kartunya masih ditahan jari.
 * [strike] = sejak kartunya dilepas: jurusnya melempar kartu itu keluar, tepat di gambar ke-[hit].
 * [tip] = jarak titik pijak ke tepi kartu (px sprite), [reach] = tinggi serangannya di atas titik pijak; keduanya diukur dari
 * pikselnya dan dijaga ArticlePushTest. [beam] = serangannya menyambung sampai jauh: ia berhenti di tempatnya dan sinarnya
 * memanjang mengikuti kartu. [spark] = warna percikan di tepi kartu; [hits] = percikannya sudah ada selagi kartunya ditahan.
 */
internal class PushMove(
    val heroId: Int,
    val line: String,
    wind: String,
    hold: String,
    strike: String,
    val hit: Int,
    val tip: Int,
    val reach: Int,
    val spark: Color,
    val kind: ActKind = ActKind.QUICK,
    val beam: Boolean = false,
    val hits: Boolean = false,
) {
    val act: HeroAct = HeroActData.of(heroId).getValue(kind)
    val wind: IntArray = MoveScript.runs(wind)
    val hold: IntArray = MoveScript.runs(hold)
    val strike: IntArray = MoveScript.runs(strike)

    /** Mendorong di lantai (tepi bawah kartu), bukan melayang di tengah tepinya. */
    val onFoot: Boolean get() = kind != ActKind.AIR

    /** Datang dan perginya: berjalan, atau melayang. */
    val steps: MoveClip get() = HeroMoveData.of(heroId)[if (onFoot) Move.WALK else Move.HOVER]

    val strikeMs: Float get() = strike.size * Move.FRAME_MS
    val hitMs: Float get() = strike.indexOf(hit) * Move.FRAME_MS

    init {
        require(hit in this.strike && (this.wind + this.hold + this.strike).all { it in 0 until act.size }) { "hero $heroId" }
    }
}

/**
 * Satu gambar pendorong. [x] = titik pijaknya dari tengah wadah ke arah sisi heronya (px layar); [cell] di lembar aksinya bila
 * [inAct], selain itu di lembar geraknya. [away] = sudah berbalik dan pergi. [spark] = umur percikan di tepi kartu, 0..1.
 */
internal class PushPose(val x: Float, val cell: Int, val inAct: Boolean, val away: Boolean = false, val spark: Float = -1f)

/**
 * Ke-14 hero bergantian mendorong artikel, di layar baca dan di Mode Swipe. Selama jari menggeser, letaknya hanya bergantung pada
 * geseran kartu: ia masuk, menempel di tepi kartu, dan mundur lagi bila geserannya dibatalkan. Begitu dilepas ia menyerang di
 * tempat, kartunya terlempar, lalu ia berbalik dan pergi ([PushStriker]).
 */
internal object ArticlePush {
    val turns: List<PushMove> = with(HeroStageMath) {
        listOf(
            PushMove(
                ID_IRON_MAN, "Repulsor, tembak!", wind = "3-13", hold = "18-26", strike = "14-30", hit = 15,
                tip = 32, reach = 26, spark = Color(0xFF8FEBFF), beam = true, hits = true,
            ),
            PushMove(
                ID_VISION, "Sinar pikiran!", wind = "2-11", hold = "15-23", strike = "12-26", hit = 13,
                tip = 30, reach = 32, spark = Color(0xFFFFD84A), kind = ActKind.AIR, beam = true, hits = true,
            ),
            PushMove(
                ID_SPIDER_MAN, "Pukul, lalu tendang!", wind = "2-8", hold = "9-27", strike = "17-28", hit = 20,
                tip = 32, reach = 24, spark = Color(0xFFFFFFFF), hits = true,
            ),
            PushMove(
                ID_HULK, "HULK TINJU!", wind = "3-11", hold = "12-22 25 28 31 33 4 7 10", strike = "12-29", hit = 15,
                tip = 33, reach = 30, spark = Color(0xFFC9F27B), hits = true,
            ),
            PushMove(
                ID_CAPTAIN_AMERICA, "Perisaiku, maju!", wind = "1-6", hold = "5-8 7 6", strike = "9-33", hit = 14,
                tip = 22, reach = 24, spark = Color(0xFFFF5A6E),
            ),
            PushMove(
                ID_WAR_MACHINE, "Tembakan beruntun!", wind = "3-10", hold = "11-15", strike = "11-22 27-29", hit = 12,
                tip = 34, reach = 26, spark = Color(0xFFFFB13B), beam = true, hits = true,
            ),
            PushMove(
                ID_THOR, "Petir, sapu semuanya!", wind = "3-11", hold = "12-16 15 14 13", strike = "17-33", hit = 20,
                tip = 26, reach = 8, spark = Color(0xFF9FF6FF),
            ),
            PushMove(
                ID_BLACK_WIDOW, "Tongkat listrik!", wind = "2-9", hold = "10-27", strike = "11-26", hit = 13,
                tip = 34, reach = 19, spark = Color(0xFF7CF5F0), hits = true,
            ),
            PushMove(
                ID_BLACK_PANTHER, "Rasakan cakarku!", wind = "2-9", hold = "12-25", strike = "11-25", hit = 14,
                tip = 34, reach = 22, spark = Color(0xFFB57BFF), hits = true,
            ),
            PushMove(
                ID_SHANG_CHI, "Cincinku, terbang!", wind = "2-9", hold = "6-10 9 8 7", strike = "11-33", hit = 13,
                tip = 28, reach = 25, spark = Color(0xFFFFA733),
            ),
            PushMove(
                ID_HAWKEYE, "Panah listrik, lepas!", wind = "2-15", hold = "18-21 20 19", strike = "22-34", hit = 25,
                tip = 28, reach = 25, spark = Color(0xFF7FE9FF),
            ),
            PushMove(
                ID_SCARLET_WITCH, "Bola sihir, pergilah!", wind = "3-11", hold = "12-15 14 13", strike = "15-31", hit = 17,
                tip = 27, reach = 20, spark = Color(0xFFFF4FA3),
            ),
            PushMove(
                ID_FALCON, "Sayap, hempaskan!", wind = "2-9", hold = "10-22", strike = "13-30", hit = 17,
                tip = 42, reach = 26, spark = Color(0xFFFF6B7A), beam = true, hits = true,
            ),
            PushMove(
                ID_DOCTOR_STRANGE, "Mandala, dorong!", wind = "3-12", hold = "12-15 14 13", strike = "15-31", hit = 17,
                tip = 32, reach = 27, spark = Color(0xFFFFC04D),
            ),
        )
    }
    val heroIds: List<Int> = turns.map { it.heroId }

    /** Di Mode Swipe lima hero sudah punya peran sendiri (lihat HeroReactions); sembilan lainnya yang membantu mendorong. */
    val deck: List<PushMove> = with(HeroStageMath) { listOf(ID_WAR_MACHINE, ID_CAPTAIN_AMERICA, ID_DOCTOR_STRANGE, ID_SPIDER_MAN, ID_THOR) }
        .let { cast -> turns.filter { it.heroId !in cast } }

    fun turn(n: Int, among: List<PushMove> = turns): PushMove = among[n.mod(among.size)]

    /** Giliran berikutnya, dilanjutkan antar-layar: membuka artikel lain tidak selalu dimulai dari Iron Man. */
    var next = 0
    var nextInDeck = 0

    /** Lewat tombol, hero datang dan menggeser kartunya sejauh [NUDGE_WIDTHS] dulu selama ini, seperti digeser jari; baru jurusnya keluar. */
    const val ARRIVE_MS = 220
    const val NUDGE_WIDTHS = 0.3f

    /** Kartu yang dilempar berhenti sejauh ini (lebar layar): tepat di luar layar, juga sewaktu miring. */
    const val EXIT_WIDTHS = 1.2f

    /** Bagian ambang geser saat tangannya sudah menempel. */
    private const val TOUCH_AT = 0.7f

    /** Balon ucapannya muncul saat ia sudah sedekat ini (0..1). */
    const val TALK_AT = 0.4f

    /** Sejauh ini ia masih berjalan mendekat; sisanya ancang-ancang sambil merapat. */
    private const val WIND_AT = 0.6f

    /** Jarak aman di luar tepi layar (px sprite). */
    private const val HIDE = 14

    /** Sewaktu menyerang ia berdiri paling jauh sedekat ini dari tepi layar (px sprite), supaya badannya utuh. */
    private const val ROOM = 19

    /** Tinggi melayangnya: titik pijaknya di bawah tengah kartu (px sprite). */
    const val HOVER = 36

    /** Geseran dari tempatnya menempel ke tempatnya menyerang, dan lama ia berbalik lalu pergi. */
    private const val SETTLE_MS = 110f
    const val LEAVE_MS = 380f
    private const val SPARK_MS = 230f

    /** 0 = di luar layar, 1 = tangan menempel di kartu. [progress] dari [SwipeDeckMath.progress]. */
    fun approach(progress: Float): Float = SwipeDeckMath.rise(abs(progress) / TOUCH_AT)

    /** Skala piksel bulat: hero kira-kira selebar sepertiga kartu. */
    fun scale(cardWidth: Float): Int = (cardWidth * 0.36f / 41f).roundToInt().coerceAtLeast(1)

    private fun outside(move: PushMove, half: Float, k: Int): Float = half + (move.tip + HIDE) * k
    private fun stand(half: Float, k: Int): Float = half - ROOM * k

    /** Letak badannya selagi kartunya ditahan jari. [edge] = tepi kartu di setinggi serangannya, [half] = setengah lebar layar. */
    fun body(move: PushMove, approach: Float, edge: Float, half: Float, k: Int): Float {
        val touch = edge + move.tip * k
        val spot = if (move.beam) maxOf(touch, stand(half, k)) else touch
        return outside(move, half, k).let { it + (spot - it) * approach.coerceIn(0f, 1f) }
    }

    /** Selama jari menggeser. Badan yang menerjang di dalam gambarnya ditarik balik, supaya ia tetap menempel di tepi kartu. */
    fun dragged(move: PushMove, approach: Float, clockMs: Float, edge: Float, half: Float, k: Int): PushPose {
        val at = body(move, approach, edge, half, k)
        if (approach < WIND_AT) return PushPose(at, move.steps.cells.let { it[(clockMs / Move.FRAME_MS).toInt() % it.size] }, inAct = false)
        val ready = (approach - WIND_AT) / (1f - WIND_AT)
        val frame = if (ready < 1f) move.wind[(ready * move.wind.size).toInt()] else move.hold[(clockMs / Move.FRAME_MS).toInt() % move.hold.size]
        val spark = if (ready >= 1f && move.hits) clockMs % SPARK_MS / SPARK_MS else -1f
        return PushPose(at + move.act.bodyX[frame] * k, move.act.cells[frame], inAct = true, spark = spark)
    }

    /** [ms] sesudah kartunya dilepas, dari letak badan [from]. [strikeMs] = lama serangannya, bisa dipotong. */
    fun striking(move: PushMove, ms: Float, clockMs: Float, from: Float, half: Float, k: Int, strikeMs: Float = move.strikeMs): PushPose {
        fun foot(t: Float): Float {
            val u = (t / SETTLE_MS).coerceIn(0f, 1f)
            return from + (min(from, stand(half, k)) - from) * u * (2f - u) + move.act.bodyX[move.strike[0]] * k
        }
        if (ms < strikeMs) {
            val frame = move.strike[(ms / Move.FRAME_MS).toInt().coerceIn(0, move.strike.size - 1)]
            val spark = (ms - move.hitMs) / SPARK_MS
            return PushPose(foot(ms), move.act.cells[frame], inAct = true, spark = if (spark in 0f..1f) spark else -1f)
        }
        val last = move.strike[((strikeMs / Move.FRAME_MS).toInt() - 1).coerceIn(0, move.strike.size - 1)]
        val start = foot(strikeMs) - move.act.bodyX[last] * k
        val u = ((ms - strikeMs) / LEAVE_MS).coerceIn(0f, 1f)
        val steps = move.steps.cells
        // Langkahnya dipercepat: ia berlari keluar.
        val x = start + (outside(move, half, k) - start) * (0.45f * u + 0.55f * u * u)
        return PushPose(x, steps[(clockMs * 1.6f / Move.FRAME_MS).toInt() % steps.size], inAct = false, away = true)
    }
}

/**
 * Hero yang sedang melempar kartunya keluar. [at] = letak kartunya sekarang, [from] = letaknya saat jurusnya keluar. [early] =
 * lewat tombol: ia datang dulu selama [ArticlePush.ARRIVE_MS].
 */
internal class PushStriker(
    val move: PushMove,
    val from: Float,
    val grip: Float,
    private val at: () -> Float,
    early: Boolean = false,
    val strikeMs: Float = move.strikeMs,
) {
    /** Heronya di sisi kanan, mendorong ke kiri. */
    val right: Boolean = from < 0f
    var ms by mutableFloatStateOf(if (early) -ArticlePush.ARRIVE_MS.toFloat() else 0f)
    var alpha by mutableFloatStateOf(1f)
    val cardX: Float get() = at()
    val totalMs: Float get() = strikeMs + ArticlePush.LEAVE_MS

    /** Menjalankan seluruh gerakannya sampai ia keluar layar. */
    suspend fun play() {
        val start = ms
        animate(start, totalMs, animationSpec = tween((totalMs - start).roundToInt(), easing = LinearEasing)) { v, _ -> ms = v }
    }

    /** Kartu berikutnya sudah digeser: ia segera menyingkir. */
    suspend fun fade() = animate(alpha, 0f, animationSpec = tween(110)) { v, _ -> alpha = v }
}

/** Letak kartu dan heronya di satu layar. [width] = lebar layar, [cardWidth] dan [cardHeight] = ukuran kartu saat tegak. */
internal class PushScene(
    val width: Float,
    val cardWidth: Float,
    val cardHeight: Float,
    private val camera: Float,
    private val tiltY: (x: Float) -> Float,
    private val tiltZ: (x: Float, grip: Float) -> Float,
) {
    val k: Int = ArticlePush.scale(cardWidth)

    /** Lantainya tepi bawah kartu; yang melayang di tengah. */
    fun floor(move: PushMove): Float = if (move.onFoot) cardHeight / 2f else (ArticlePush.HOVER * k).toFloat()

    /** Titik tepi kartu setinggi [py] dari tengahnya, kartunya digeser [x]; [side] 1 = tepi kanan. */
    private fun rim(x: Float, grip: Float, side: Float, py: Float): Offset =
        SwipeDeckMath.tiltedPoint(cardWidth / 2f * side, py, tiltY(x), tiltZ(x, grip), camera).let { (ex, ey) -> Offset(x + ex, ey) }

    fun touch(move: PushMove, x: Float, grip: Float, side: Float): Offset = rim(x, grip, side, floor(move) - move.reach * k)

    fun dragged(move: PushMove, x: Float, grip: Float, approach: Float, clockMs: Float, right: Boolean = x < 0f): PushPose {
        val side = if (right) 1f else -1f
        return ArticlePush.dragged(move, approach, clockMs, touch(move, x, grip, side).x * side, width / 2f, k)
    }

    fun striking(s: PushStriker, clockMs: Float): PushPose {
        val side = if (s.right) 1f else -1f
        val approach = ArticlePush.approach(SwipeDeckMath.progress(s.from, width))
        if (s.ms < 0f) return dragged(s.move, s.cardX, s.grip, approach * (1f + s.ms / ArticlePush.ARRIVE_MS), clockMs, s.right)
        val from = ArticlePush.body(s.move, approach, touch(s.move, s.from, s.grip, side).x * side, width / 2f, k)
        return ArticlePush.striking(s.move, s.ms, clockMs, from, width / 2f, k, s.strikeMs)
    }

    /**
     * Menggambar [pose] di sisi kartu yang sedang di [x]. Sinar dan lemparannya berhenti tepat di tepi kartu, bukan lewat di
     * atas isinya, dan di sana memercik.
     */
    fun draw(scope: DrawScope, move: PushMove, sheets: PushSheets, pose: PushPose, x: Float, grip: Float, right: Boolean, alpha: Float = 1f) = with(scope) {
        val side = if (right) 1f else -1f
        val floor = floor(move)
        fun hero() = drawCel(
            if (pose.inAct) sheets.act else sheets.steps, pose.cell, (center.x + pose.x * side).roundToInt(), (center.y + floor).roundToInt(), k,
            flip = right != pose.away, alpha = alpha,
        )
        if (!pose.inAct) return@with hero()
        val top = rim(x, grip, side, -cardHeight / 2f)
        val bottom = rim(x, grip, side, cardHeight / 2f)
        // Garis tepinya diteruskan ke atas dan ke bawah, dan satu piksel masuk ke balik kartu supaya tidak ada celah.
        val slope = (bottom.x - top.x) / (bottom.y - top.y)
        fun line(y: Float) = Offset(center.x + top.x + (y - top.y) * slope - side * k, center.y + y)
        val far = cardHeight * 2f
        val open = Path().apply {
            line(-far).let { moveTo(it.x, it.y) }
            line(far).let { lineTo(it.x, it.y) }
            lineTo(center.x + side * width * 3f, center.y + far)
            lineTo(center.x + side * width * 3f, center.y - far)
            close()
        }
        clipPath(open) { hero() }
        if (pose.spark >= 0f) sparks(center + touch(move, x, grip, side), pose.spark, side, move.spark, alpha)
    }

    /** Percikan piksel dari titik benturannya, ke arah hero. */
    private fun DrawScope.sparks(at: Offset, age: Float, side: Float, color: Color, alpha: Float) {
        val fade = (1f - age) * alpha
        fun dot(x: Float, y: Float, size: Int, tint: Color) {
            val s = (size * k).toFloat()
            drawRect(tint, Offset(((at.x + x * k) / k).roundToInt() * k - s / 2f, ((at.y + y * k) / k).roundToInt() * k - s / 2f), Size(s, s), alpha = fade)
        }
        // Kilat berbentuk bintang yang menciut, lalu serpihannya berhamburan.
        val arm = (9f * (1f - age)).roundToInt()
        for (n in arm downTo 1) {
            val tint = if (n <= arm / 2) Color.White else color
            for (way in -1..1 step 2) {
                dot(0f, (n * way).toFloat(), 1, tint)
                dot((n * way).toFloat(), 0f, 1, tint)
                if (n <= arm / 3) for (up in -1..1 step 2) dot((n * way).toFloat(), (n * up).toFloat(), 1, color)
            }
        }
        if (arm > 1) dot(0f, 0f, 3, Color.White)
        for (n in 0 until SPARKS) {
            val angle = (n - (SPARKS - 1) / 2f) * 0.42f
            val far = (4f + n * 5 % 7) + 15f * age * (2f - age)
            dot(side * cos(angle) * far, sin(angle) * far + 7f * age * age, if (n % 2 == 0) 2 else 1, if (n % 3 == 0) Color.White else color)
        }
    }

    private companion object {
        const val SPARKS = 8
    }
}

/**
 * Yang sedang bicara: pendorong yang sudah dekat ([near]), dan sebentar sesudah ia pergi. Geseran yang cepat pun menyisakan
 * waktu untuk membaca kalimatnya.
 */
@Composable
internal fun rememberPushTalk(near: () -> PushMove?): State<PushMove?> {
    val talking = remember { mutableStateOf<PushMove?>(null) }
    val now by rememberUpdatedState(near)
    LaunchedEffect(Unit) {
        snapshotFlow { now() }.collectLatest { move ->
            if (move == null && talking.value != null) delay(LINGER_MS)
            talking.value = move
        }
    }
    return talking
}

/**
 * Ucapan [move] di atas kepalanya, selalu utuh di dalam layar. Letaknya dibaca saat menempatkan, jadi tidak ada penyusunan ulang
 * selama heronya bergerak. [foot] = titik pijaknya dari tengah layar (px), null = ia sudah pergi dan balonnya tinggal di sana.
 * [cardHeight] = bagian tinggi wadah yang ditempati kartunya.
 */
@Composable
internal fun BoxScope.PushLine(move: PushMove?, foot: (IntSize) -> Float?, k: Int, cardHeight: Float = 1f) {
    // Kalimat dan letak terakhir disimpan supaya balonnya tidak berubah saat memudar.
    val last = remember { arrayOfNulls<PushMove>(1) }
    val lastX = remember { floatArrayOf(0f) }
    if (move != null) last[0] = move
    val shown = last[0] ?: return
    AnimatedVisibility(visible = move != null, enter = fadeIn(tween(110)), exit = fadeOut(tween(180)), modifier = Modifier.matchParentSize()) {
        PixelLine(
            text = shown.line,
            modifier = Modifier.testTag("push_line"),
            place = { bubble, area ->
                foot(area)?.let { lastX[0] = it }
                val feet = if (shown.onFoot) area.height * (1f + cardHeight) / 2f else area.height / 2f + ArticlePush.HOVER * k
                val head = min(HeroMoveData.of(shown.heroId).footY, HEAD) + 3
                IntOffset((area.width / 2f + lastX[0] - bubble.width / 2f).roundToInt(), (feet - head * k - bubble.height).roundToInt())
            },
        )
    }
}

/** Balon ucapan bersudut pixel. [place] = letak pojok kiri atasnya di wadah ini; digeser seperlunya supaya tetap utuh. */
@Composable
internal fun PixelLine(text: String, place: (bubble: IntSize, area: IntSize) -> IntOffset, modifier: Modifier = Modifier) {
    val ink = GlasmioTheme.colors.content
    Box(
        Modifier.fillMaxSize().layout { measurable, constraints ->
            val bubble = measurable.measure(Constraints())
            val area = IntSize(constraints.maxWidth, constraints.maxHeight)
            layout(area.width, area.height) {
                val margin = 6.dp.roundToPx()
                val at = place(IntSize(bubble.width, bubble.height), area)
                bubble.place(
                    at.x.coerceIn(margin, (area.width - margin - bubble.width).coerceAtLeast(margin)),
                    at.y.coerceIn(margin, (area.height - bubble.height).coerceAtLeast(margin)),
                )
            }
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ink,
            textAlign = TextAlign.Center,
            modifier = modifier
                .background(GlasmioTheme.colors.elevatedBackground, PixelCorners)
                .border(2.dp, ink, PixelCorners)
                .widthIn(max = 176.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

/** Dari telapak kaki sampai atas kepala hero tertinggi (px sprite); di atasnya hanya cahaya, atau burung Falcon. */
private const val HEAD = 63

/** Balonnya tinggal selama ini sesudah heronya pergi. */
private const val LINGER_MS = 750L

/** Lembar gerak dan lembar jurus satu pendorong. */
internal class PushSheets(val steps: ActSheet, val act: ActSheet) {
    companion object {
        private val kept = HashMap<Int, WeakReference<ActSheet>>()
        private val lock = Mutex()

        suspend fun load(context: Context, move: PushMove): PushSheets {
            val steps = HeroMoveSheets.load(context, move.heroId)
            val act = lock.withLock {
                kept[move.heroId]?.get() ?: (HeroActSheets.load(context, move.act) ?: throw IOException(move.act.sheet)).also { kept[move.heroId] = WeakReference(it) }
            }
            return PushSheets(steps, act)
        }
    }
}

/**
 * Lembar hero di sekitar giliran ke-[turn]: yang sedang mendorong, dua sesudahnya, dan yang baru saja lewat (jurusnya mungkin
 * belum selesai). Lembar ke-14 hero tidak pernah dipegang sekaligus.
 */
@Composable
internal fun rememberPushSheets(turn: Int, wanted: Boolean, among: List<PushMove> = ArticlePush.turns): Map<Int, PushSheets> {
    val context = LocalContext.current.applicationContext
    val sheets = remember { mutableStateMapOf<Int, PushSheets>() }
    LaunchedEffect(turn, wanted) {
        if (!wanted) {
            sheets.clear()
            return@LaunchedEffect
        }
        val ahead = (turn..turn + 2).map { ArticlePush.turn(it, among) }
        val near = ahead + (turn - 2 until turn).map { ArticlePush.turn(it, among) }
        sheets.keys.filter { id -> near.none { it.heroId == id } }.forEach(sheets::remove)
        for (move in ahead) if (move.heroId !in sheets) {
            val loaded = try {
                PushSheets.load(context, move)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("ArticlePush", "Lembar hero ${move.heroId} gagal dimuat", e)
                continue
            }
            // Dimuat di latar; keadaan layar hanya diubah dari main thread.
            withContext(Dispatchers.Main.immediate) { sheets[move.heroId] = loaded }
        }
    }
    return sheets
}
