package id.newst.ui.components.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import id.newst.ui.components.HeroStageMath
import id.newst.ui.motion.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** Kejadian di layar penuh (layar baca, roda makan, kartu gosok) yang ditanggapi satu hero. */
internal enum class CameoCue { SAVED, UNSAVED, SHARED, SOURCE, STOCK, FIRST, LAST, WON }

/** Hero yang mampir: melompat masuk dari kiri bawah, memainkan [kind] sambil mengatakan [line], lalu melompat keluar. */
internal class Cameo(val heroId: Int, val line: String, val kind: ActKind) {
    val moves: HeroMoves get() = HeroMoveData.of(heroId)
    val act: HeroAct get() = HeroActData.of(heroId).getValue(kind)
}

/** Matematika kunjungannya (dites di JVM). Titik pijak dalam px layar dari tepi kiri; lantainya tepi bawah wadahnya. */
internal object HeroCameoMath {
    const val HOP_IN_MS = 430f
    const val HOP_OUT_MS = 430f

    /** Tinggi loncatan masuk dan keluar (px sprite). */
    private const val ARC = 26f

    val CAST: Map<CameoCue, List<Cameo>> = with(HeroStageMath) {
        mapOf(
            CameoCue.SAVED to listOf(Cameo(ID_CAPTAIN_AMERICA, "Aman, kusimpan!", ActKind.JOY), Cameo(ID_BLACK_PANTHER, "Pilihan bagus!", ActKind.JOY)),
            CameoCue.UNSAVED to listOf(Cameo(ID_CAPTAIN_AMERICA, "Oke, kulepas.", ActKind.QUICK), Cameo(ID_BLACK_WIDOW, "Sudah kuhapus.", ActKind.STYLE)),
            CameoCue.SHARED to listOf(Cameo(ID_SPIDER_MAN, "Sebarkan ke teman!", ActKind.JOY), Cameo(ID_HAWKEYE, "Meluncur!", ActKind.QUICK)),
            CameoCue.SOURCE to listOf(Cameo(ID_HAWKEYE, "Ini sumbernya!", ActKind.QUICK), Cameo(ID_BLACK_WIDOW, "Selalu cek sumbernya.", ActKind.STYLE)),
            CameoCue.STOCK to listOf(Cameo(ID_HULK, "Hulk catat!", ActKind.JOY), Cameo(ID_SHANG_CHI, "Terima kasih kabarnya!", ActKind.JOY)),
            CameoCue.FIRST to listOf(Cameo(ID_BLACK_PANTHER, "Ini yang paling awal.", ActKind.STYLE), Cameo(ID_SCARLET_WITCH, "Tidak ada lagi di sana.", ActKind.STYLE)),
            CameoCue.LAST to listOf(Cameo(ID_SPIDER_MAN, "Sudah yang terakhir!", ActKind.JOY), Cameo(ID_THOR, "Habis! Mana lagi?", ActKind.STYLE)),
            CameoCue.WON to listOf(
                Cameo(ID_THOR, "Pesta dimulai!", ActKind.DANCE), Cameo(ID_HULK, "Hulk senang!", ActKind.JOY),
                Cameo(ID_IRON_MAN, "Pilihan jenius.", ActKind.DANCE), Cameo(ID_SHANG_CHI, "Mantap!", ActKind.DANCE),
            ),
        )
    }

    fun pick(cue: CameoCue, turn: Int): Cameo = CAST.getValue(cue).let { it[turn.mod(it.size)] }

    /** [cell] di sheet aksinya bila [inAct], selain itu di sheet geraknya. */
    data class Pose(val x: Float, val y: Float, val cell: Int, val inAct: Boolean, val left: Boolean)

    fun actFrom(c: Cameo): Float = HOP_IN_MS + c.moves[Move.LAND].durationMs
    fun actUntil(c: Cameo): Float = actFrom(c) + c.act.ticks * Move.FRAME_MS
    fun totalMs(c: Cameo): Float = actUntil(c) + c.moves[Move.CROUCH].durationMs + HOP_OUT_MS

    /** Balonnya tampil selama ia beraksi, dan paling sedikit cukup lama untuk dibaca. */
    fun talks(c: Cameo, ms: Float): Boolean = ms >= HOP_IN_MS && ms < max(actUntil(c), HOP_IN_MS + 1_300f).coerceAtMost(totalMs(c) - HOP_OUT_MS)

    /** Tempat ia berdiri: cukup jauh dari tepi untuk badannya. */
    fun slot(c: Cameo, k: Int): Float = max(30, c.moves.footX + 4) * k.toFloat()

    fun pose(c: Cameo, ms: Float, areaH: Float, k: Int): Pose {
        val moves = c.moves
        val outside = -(moves.frameWidth + 4f) * k
        val slot = slot(c, k)
        fun hop(p: Float) = -ARC * k * 4f * p * (1f - p)
        val from = actFrom(c)
        val until = actUntil(c)
        val leave = until + moves[Move.CROUCH].durationMs
        return when {
            ms < HOP_IN_MS -> (ms / HOP_IN_MS).coerceIn(0f, 1f).let { p -> Pose(outside + (slot - outside) * p, areaH + hop(p), moves.leapCell(p), false, false) }
            ms < from -> Pose(slot, areaH, moves[Move.LAND].cellAt(ms - HOP_IN_MS), false, false)
            ms < until -> {
                var left = ((ms - from) / Move.FRAME_MS + 0.001f).toInt()
                var n = 0
                while (n < c.act.size - 1 && left >= c.act.hold[n]) left -= c.act.hold[n++]
                Pose(slot, areaH, c.act.cells[n], true, false)
            }
            ms < leave -> Pose(slot, areaH, moves[Move.CROUCH].cellAt(ms - until), false, true)
            else -> ((ms - leave) / HOP_OUT_MS).coerceIn(0f, 1f).let { p -> Pose(slot + (outside - slot) * p, areaH + hop(p), moves.leapCell(p), false, true) }
        }
    }
}

/**
 * Tiap kali [turn] bertambah, satu hero menanggapi [cue] di kiri bawah wadah ini. Hanya digambar, tidak menangkap sentuhan;
 * yang baru menggantikan yang lama. Tidak tampil bila "Hapus animasi" aktif.
 */
@Composable
internal fun HeroCameo(cue: CameoCue?, turn: Int, modifier: Modifier = Modifier) {
    if (cue == null || turn == 0 || rememberReduceMotion()) return
    val context = LocalContext.current.applicationContext
    val cameo = remember(turn) { HeroCameoMath.pick(cue, visits++) }
    var move by remember(turn) { mutableStateOf<ActSheet?>(null) }
    var act by remember(turn) { mutableStateOf<ActSheet?>(null) }
    val clock = remember(turn) { Animatable(0f) }
    LaunchedEffect(turn) {
        val steps = runCatching { HeroMoveSheets.load(context, cameo.heroId) }.getOrNull() ?: return@LaunchedEffect
        val show = HeroActSheets.load(context, cameo.act) ?: return@LaunchedEffect
        // Dimuat di latar; keadaan layar hanya diubah dari main thread.
        withContext(Dispatchers.Main.immediate) {
            move = steps
            act = show
        }
        val total = HeroCameoMath.totalMs(cameo)
        clock.animateTo(total, tween(total.roundToInt(), easing = LinearEasing))
        withContext(Dispatchers.Main.immediate) {
            move = null
            act = null
        }
    }
    val steps = move ?: return
    val show = act ?: return
    var floor by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current.density
    // Dua kali hero di panggung: ia sendirian di layar ini, jadi gerakannya harus terbaca. Tetap piksel bulat.
    val k = (2f * density).roundToInt().coerceAtLeast(1)
    Canvas(modifier.then(Modifier.fillMaxSize()).onSizeChanged { floor = it.height }.testTag("hero_cameo_${cameo.heroId}")) {
        val p = HeroCameoMath.pose(cameo, clock.value, size.height, k)
        drawCel(if (p.inAct) show else steps, p.cell, p.x.roundToInt(), p.y.roundToInt(), k, flip = p.left)
    }
    val talking by remember(turn) { derivedStateOf { HeroCameoMath.talks(cameo, clock.value) } }
    // Balonnya menyisakan ruang setinggi hero di panggung; di sini heronya lebih tinggi.
    val y = floor - HEAD * k + (STAGE_HEAD_DP * density).roundToInt()
    HeroSpeechBubble(if (talking && floor > 0) HeroSpeech(HeroCameoMath.slot(cameo, k).roundToInt(), y, cameo.line) else null, modifier)
}

/** Dari lantai sampai sedikit di atas kepala (px sprite), dan ruang kepala yang sudah disediakan [HeroSpeechBubble]. */
private const val HEAD = 54
private const val STAGE_HEAD_DP = 27f

/** Kunjungan ke-berapa, supaya yang datang tidak selalu orang yang sama. */
private var visits = 0
