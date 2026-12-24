package id.hpdealfinder.ui.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.ActSheet
import id.hpdealfinder.ui.components.desktop.Move
import id.hpdealfinder.ui.components.desktop.MoveScript
import id.hpdealfinder.ui.components.desktop.drawCel
import id.hpdealfinder.ui.swipe.SwipeDeckMath
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Hero yang mendorong artikel, 30 gambar per detik, berputar tanpa sambungan, menghadap kanan. Gambarnya diambil apa adanya dari
 * sheet gerak hero itu sendiri (hero_move_*); [cells] = urutan gambarnya.
 *
 * [palmX], [palmY] = ujung telapak depan di tiap gambar, terhadap titik pijak (px sprite). Diukur dari pikselnya dan dijaga
 * oleh ArticlePushTest, supaya telapaknya selalu menempel di tepi kartu.
 */
internal class PushMove(val heroId: Int, cells: String, palmX: String, palmY: String) {
    val cells: IntArray = MoveScript.runs(cells)
    val palmX: IntArray = MoveScript.repeats(palmX)
    val palmY: IntArray = MoveScript.repeats(palmY)
    val size: Int get() = cells.size

    init {
        require(this.palmX.size == size && this.palmY.size == size) { "hero $heroId" }
    }

    fun frameAt(ms: Float): Int = (ms / Move.FRAME_MS).toInt() % size
}

/**
 * Iron Man dan Vision bergantian mendorong artikel. Letaknya hanya bergantung pada geseran kartu: ia terbang masuk selagi jari
 * menggeser, menempel di tepi kartu, ikut keluar bersama kartunya, dan mundur lagi bila geserannya dibatalkan.
 */
internal object ArticlePush {
    /** Melayang dengan tangan lurus ke depan; kakinya menekuk lalu menjulur lagi. */
    val IRON_MAN = PushMove(
        heroId = HeroStageMath.ID_IRON_MAN,
        cells = "89-101 100 99 98 97 96 95 94 93 92 91 90",
        palmX = "20 21*8 20*7 21*8",
        palmY = "-28 -29 -30*4 -29*2 -30 -32 -33*5 -32 -30 -29*2 -30*4 -29",
    )

    /** Pose terbang dari lembar aslinya, tangan terulur dan jubah berkibar: urutan melayangnya sendiri. */
    val VISION = PushMove(
        heroId = HeroStageMath.ID_VISION,
        cells = "150 225-235 226 150*11 236-245 236 246",
        palmX = "21*36",
        palmY = "-41*2 -40*3 -39*4 -40*4 -41*11 -42*3 -43*6 -42*3",
    )

    val turns: List<PushMove> = listOf(IRON_MAN, VISION)
    val heroIds: List<Int> = turns.map { it.heroId }

    /** Lewat tombol, hero datang dulu selama ini sebelum kartunya bergerak. */
    const val ARRIVE_MS = 90

    /** Kartu yang didorong keluar sejauh ini (lebar layar), supaya hero di belakangnya juga sudah tidak terlihat. */
    const val EXIT_WIDTHS = 1.55f

    /** Bagian ambang geser saat telapaknya sudah menempel. */
    private const val TOUCH_AT = 0.7f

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
        val side = if (right) 1f else -1f
        val half = min(cardWidthPx, size.width) / 2f
        val (ex, ey) = SwipeDeckMath.tiltedEdge(half * side, readerRotationY(at, widthPx), readerRotationZ(at, widthPx, grip()), READER_CAMERA * density)
        val k = ArticlePush.scale(half * 2f)
        val frame = move.frameAt(clockMs())
        val approach = maxOf(ArticlePush.approach(SwipeDeckMath.progress(at, widthPx)), abs(arrived()))
        val (fx, fy) = ArticlePush.foot(approach, frame, (at + ex) * side, ey, widthPx / 2f, k, move)
        drawCel(sheet, move.cells[frame], (size.width / 2f + fx * side).roundToInt(), (size.height / 2f + fy).roundToInt(), k, flip = right)
    }
}
