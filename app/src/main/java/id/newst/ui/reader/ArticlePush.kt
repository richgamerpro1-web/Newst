package id.newst.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import id.newst.ui.components.desktop.ActSheet
import id.newst.ui.components.desktop.HeroMoveData
import id.newst.ui.components.desktop.HeroMoveSheets
import id.newst.ui.components.desktop.Move
import id.newst.ui.components.desktop.MoveScript
import id.newst.ui.components.desktop.PixelCorners
import id.newst.ui.components.desktop.drawCel
import id.newst.ui.glasmio.GlasmioTheme
import id.newst.ui.swipe.SwipeDeckMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Hero yang mendorong artikel, 30 gambar per detik, berputar tanpa sambungan, menghadap kanan. Gambarnya diambil apa adanya dari
 * sheet gerak hero itu sendiri (hero_move_*); [cells] = urutan gambarnya.
 *
 * [palmX], [palmY] = bagian badan yang menekan kartu di tiap gambar, terhadap titik pijak (px sprite). Diukur dari pikselnya
 * dan dijaga oleh ArticlePushTest, supaya selalu menempel di tepi kartu. [onFoot] = mendorong sambil berjalan di lantai
 * (tepi bawah kartu), bukan melayang di tengah tepinya. [line] = yang ia katakan.
 */
internal class PushMove(
    val heroId: Int,
    val cells: IntArray,
    val palmX: IntArray,
    val palmY: IntArray,
    val line: String,
    val onFoot: Boolean = false,
) {
    constructor(heroId: Int, cells: String, palmX: String, palmY: String, line: String) :
        this(heroId, MoveScript.runs(cells), MoveScript.repeats(palmX), MoveScript.repeats(palmY), line)

    val size: Int get() = cells.size

    init {
        require(palmX.size == size && palmY.size == size) { "hero $heroId" }
    }

    fun frameAt(ms: Float): Int = (ms / Move.FRAME_MS).toInt() % size
}

/**
 * Ke-14 hero bergantian mendorong artikel, di layar baca dan di Mode Swipe. Letaknya hanya bergantung pada geseran kartu: ia
 * masuk selagi jari menggeser, menempel di tepi kartu, ikut keluar bersama kartunya, dan mundur lagi bila geserannya dibatalkan.
 */
internal object ArticlePush {
    /** Melayang dengan tangan lurus ke depan; kakinya menekuk lalu menjulur lagi. */
    val IRON_MAN = PushMove(
        heroId = HeroStageMath.ID_IRON_MAN,
        cells = "89-101 100 99 98 97 96 95 94 93 92 91 90",
        palmX = "20 21*8 20*7 21*8",
        palmY = "-28 -29 -30*4 -29*2 -30 -32 -33*5 -32 -30 -29*2 -30*4 -29",
        line = "Tenaga penuh!",
    )

    /** Pose terbang dari lembar aslinya, tangan terulur dan jubah berkibar: urutan melayangnya sendiri. */
    val VISION = PushMove(
        heroId = HeroStageMath.ID_VISION,
        cells = "150 225-235 226 150*11 236-245 236 246",
        palmX = "21*36",
        palmY = "-41*2 -40*3 -39*4 -40*4 -41*11 -42*3 -43*6 -42*3",
        line = "Berikutnya sudah siap.",
    )

    /** Terbang condong ke depan: bahunya yang menghantam tepi kartu. */
    private val WAR_MACHINE = HeroMoveData.of(HeroStageMath.ID_WAR_MACHINE)[Move.HOVER].cells.let { cells ->
        PushMove(HeroStageMath.ID_WAR_MACHINE, cells, IntArray(cells.size) { 13 }, IntArray(cells.size) { -48 }, "Minggir, lewat jalur udara!")
    }

    /** Mendorong sambil berjalan; [reach] = jarak tangan atau perisainya di depan titik pijak, tetap supaya badannya tidak bergetar. */
    private fun walker(heroId: Int, reach: Int, line: String): PushMove {
        val cells = HeroMoveData.of(heroId)[Move.WALK].cells
        return PushMove(heroId, cells, IntArray(cells.size) { reach }, IntArray(cells.size) { -PUSH_HEIGHT }, line, onFoot = true)
    }

    /** Tinggi tangan pendorong yang berjalan (px sprite di atas lantai). */
    private const val PUSH_HEIGHT = 18

    val turns: List<PushMove> = with(HeroStageMath) {
        listOf(
            IRON_MAN,
            VISION,
            walker(ID_SPIDER_MAN, 14, "Berat juga, ya!"),
            walker(ID_HULK, 24, "Hulk dorong!"),
            walker(ID_CAPTAIN_AMERICA, 21, "Aku bantu geser!"),
            WAR_MACHINE,
            walker(ID_THOR, 16, "Serahkan padaku!"),
            walker(ID_BLACK_WIDOW, 15, "Cepat dan rapi."),
            walker(ID_BLACK_PANTHER, 17, "Maju terus!"),
            walker(ID_SHANG_CHI, 20, "Satu, dua, dorong!"),
            walker(ID_HAWKEYE, 17, "Lurus ke sasaran."),
            walker(ID_SCARLET_WITCH, 19, "Geser sedikit lagi\u2026"),
            walker(ID_FALCON, 18, "Kubantu dari sini!"),
            walker(ID_DOCTOR_STRANGE, 15, "Tanpa portal pun bisa."),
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

    /** Lewat tombol, hero datang dulu selama ini sebelum kartunya bergerak. */
    const val ARRIVE_MS = 90

    /** Kartu yang didorong keluar sejauh ini (lebar layar), supaya hero di belakangnya juga sudah tidak terlihat. */
    const val EXIT_WIDTHS = 1.55f

    /** Bagian ambang geser saat telapaknya sudah menempel. */
    private const val TOUCH_AT = 0.7f

    /** Balon ucapannya muncul saat ia sudah sedekat ini (0..1). */
    const val TALK_AT = 0.4f

    /** Jarak aman di luar tepi layar (px sprite). */
    private const val HIDE = 10

    /** 0 = di luar layar, 1 = telapak menempel di kartu. [progress] dari [SwipeDeckMath.progress]. */
    fun approach(progress: Float): Float = SwipeDeckMath.rise(abs(progress) / TOUCH_AT)

    /** Skala piksel bulat: hero kira-kira selebar sepertiga kartu. */
    fun scale(cardWidth: Float): Int = (cardWidth * 0.36f / 41f).roundToInt().coerceAtLeast(1)

    /** Titik pijak terhadap tengah kartu saat diam, untuk hero di sisi kanan (menghadap kiri). [edgeX], [edgeY] = tepi kartu. */
    fun foot(approach: Float, frame: Int, edgeX: Float, edgeY: Float, halfArea: Float, k: Int, move: PushMove): Pair<Float, Float> {
        val hidden = halfArea + (move.palmX[frame] + HIDE) * k
        val contact = edgeX + move.palmX[frame] * k
        return hidden + (contact - hidden) * approach.coerceIn(0f, 1f) to edgeY - move.palmY[frame] * k
    }
}

/** Kartu yang didorong: kemiringannya, dan ukuran saat tegak. */
internal class PushedCard(val rotationY: Float, val rotationZ: Float, val camera: Float, val width: Float, val height: Float)

/**
 * Menggambar [move] di belakang kartu yang sedang digeser sejauh [at] px (negatif = ke kiri, heronya di kanan).
 * [approach] = 0..1 seberapa dekat ia sudah datang.
 */
internal fun DrawScope.drawPusher(move: PushMove, sheet: ActSheet, frame: Int, at: Float, dy: Float, right: Boolean, approach: Float, card: PushedCard, widthPx: Float) {
    val side = if (right) 1f else -1f
    val k = ArticlePush.scale(card.width)
    // Yang berjalan menekan tepi kartu sedikit di atas lantai; lantainya tepi bawah kartu.
    val py = if (move.onFoot) card.height / 2f + move.palmY[frame] * k else 0f
    val (ex, ey) = SwipeDeckMath.tiltedPoint(card.width / 2f * side, py, card.rotationY, card.rotationZ, card.camera)
    val (fx, fy) = ArticlePush.foot(approach, frame, (at + ex) * side, ey + dy, widthPx / 2f, k, move)
    val floor = if (move.onFoot) card.height / 2f else fy
    drawCel(sheet, move.cells[frame], (size.width / 2f + fx * side).roundToInt(), (size.height / 2f + floor).roundToInt(), k, flip = right)
}

/**
 * Satu hero yang mendorong satu kartu; hanya digambar, tidak menangkap sentuhan. [x] = geseran kartu, negatif = ke kiri dan
 * heronya di kanan. [arrived] = 0..1, seberapa jauh ia sudah datang tanpa menunggu geseran.
 */
@Composable
internal fun BoxScope.PushingHero(
    move: PushMove,
    sheet: ActSheet?,
    clockMs: () -> Float,
    x: () -> Float,
    grip: () -> Float,
    widthPx: Float,
    cardWidthPx: Float,
    arrived: () -> Float = { 0f }
) {
    if (sheet == null) return
    Canvas(Modifier.matchParentSize().testTag("reader_push_${move.heroId}")) {
        val at = x()
        if (at == 0f && arrived() == 0f) return@Canvas
        val right = at < 0f || (at == 0f && arrived() < 0f)
        val card = PushedCard(readerRotationY(at, widthPx), readerRotationZ(at, widthPx, grip()), READER_CAMERA * density, min(cardWidthPx, size.width), size.height)
        val approach = maxOf(ArticlePush.approach(SwipeDeckMath.progress(at, widthPx)), abs(arrived()))
        drawPusher(move, sheet, move.frameAt(clockMs()), at, 0f, right, approach, card, widthPx)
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
 * Ucapan [move] di atas kepalanya, selalu utuh di dalam layar: kalau heronya sudah keluar, balonnya tinggal di tepi. Letaknya
 * dibaca saat menempatkan, jadi tidak ada penyusunan ulang selama kartunya bergeser. [x] = geseran kartunya, 0 = tidak ada lagi.
 * [cardHeight] = bagian tinggi wadah yang ditempati kartunya.
 */
@Composable
internal fun BoxScope.PushLine(move: PushMove?, x: () -> Float, cardWidthPx: Float, cardHeight: Float = 1f) {
    // Kalimat dan letak terakhir disimpan supaya balonnya tidak berubah saat memudar.
    val last = remember { arrayOfNulls<PushMove>(1) }
    val lastX = remember { floatArrayOf(-1f) }
    if (move != null) last[0] = move
    val shown = last[0] ?: return
    AnimatedVisibility(visible = move != null, enter = fadeIn(tween(110)), exit = fadeOut(tween(180)), modifier = Modifier.matchParentSize()) {
        PixelLine(
            text = shown.line,
            modifier = Modifier.testTag("push_line"),
            place = { bubble, area ->
                x().let { if (it != 0f) lastX[0] = it }
                val at = lastX[0]
                val wide = min(cardWidthPx, area.width.toFloat())
                val side = if (at < 0f) 1f else -1f
                val k = ArticlePush.scale(wide)
                val hero = area.width / 2f + at + (wide / 2f + shown.palmX[0] * k) * side
                val feet = if (shown.onFoot) area.height * (1f + cardHeight) / 2f else area.height / 2f - shown.palmY[0] * k
                val head = min(HeroMoveData.of(shown.heroId).footY, HEAD) + 3
                IntOffset((hero - bubble.width / 2f).roundToInt(), (feet - head * k - bubble.height).roundToInt())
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

/**
 * Sheet hero di sekitar giliran ke-[turn]: yang sedang mendorong, dua sesudahnya, dan yang baru saja lewat (kartunya mungkin
 * masih dalam perjalanan keluar). Ke-14 sheet tidak pernah dipegang sekaligus.
 */
@Composable
internal fun rememberPushSheets(turn: Int, wanted: Boolean, among: List<PushMove> = ArticlePush.turns): Map<Int, ActSheet> {
    val context = LocalContext.current.applicationContext
    val sheets = remember { mutableStateMapOf<Int, ActSheet>() }
    LaunchedEffect(turn, wanted) {
        if (!wanted) {
            sheets.clear()
            return@LaunchedEffect
        }
        val ahead = (turn..turn + 2).map { ArticlePush.turn(it, among).heroId }
        val passed = (turn - 4 until turn).map { ArticlePush.turn(it, among).heroId }
        sheets.keys.filter { it !in ahead && it !in passed }.forEach(sheets::remove)
        for (id in ahead) if (id !in sheets) {
            val sheet = try {
                HeroMoveSheets.load(context, id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("ArticlePush", "Sheet gerak hero $id gagal dimuat", e)
                continue
            }
            // Dimuat di latar; keadaan layar hanya diubah dari main thread.
            withContext(Dispatchers.Main.immediate) { sheets[id] = sheet }
        }
    }
    return sheets
}
