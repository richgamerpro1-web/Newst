package id.newst.ui.components.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Satu babak kenangan: [frames] = gambar yang diputar, 23,976 per detik, lalu berulang. */
internal class MindClip(val image: ImageBitmap, val width: Int, val height: Int, private val columns: Int, val frames: IntArray) {
    fun source(age: Int): IntOffset {
        val cell = frames[(age * CLIP_RATE).toInt().mod(frames.size)]
        return IntOffset(cell % columns * width, cell / columns * height)
    }

    private companion object {
        /** Gambar cuplikan per tick panggung (30 per detik). */
        const val CLIP_RATE = 23.976f / 30f
    }
}

/** Cuplikan yang tampil di kartu-kartu itu, menurut urutan kejadiannya. */
internal class MindFilm(val clips: List<MindClip>) {
    val bytes: Int get() = clips.sumOf { it.image.width * it.image.height * BYTES }

    companion object {
        /** RGB_565: kartunya tidak tembus pandang, jadi cukup setengah memori gambar biasa. */
        const val BYTES = 2
    }
}

/**
 * Kartu di sekeliling Doctor Strange dan Spider-Man pada satu tick. ([x], [y]) = tengahnya dari titik pijak Strange (px sprite,
 * menghadap kanan, y ke bawah). [depth] = -1 (paling jauh) sampai 1 (paling dekat). [turn] = lebar yang terlihat selama kartunya berputar (0..1).
 * [broken] = tick sejak ia pecah; 0 = utuh.
 */
internal class MindCard(
    val clip: Int, val x: Float, val y: Float, val width: Float, val depth: Float, val alpha: Float,
    val edge: Color, val turn: Float = 1f, val broken: Int = 0,
) {
    val height: Float get() = width * 2f / 3f
}

/**
 * Yang dilihat Doctor Strange di kepala Spider-Man ([ActKind.MIND]): kenangannya keluar satu per satu menjadi kartu yang mengitari
 * mereka berdua, seperti kartu kemungkinan di adegan masa depannya. Badan keduanya selalu di depan kartunya, supaya tangan di
 * kepalanya terus kelihatan. Satu per satu kartunya pecah, sampai yang terakhir berubah
 * emas, membesar di atas kepala mereka, lalu kembali ke pemiliknya.
 *
 * Badan keduanya digambar batin_strange.py; tick di sini mengikuti waktunya.
 */
internal object MindCards {
    const val COUNT = 9
    private const val LAST = COUNT - 1

    /** Kartu pertama keluar; semuanya sudah mengorbit; satu per satu pecah; yang terakhir naik, dan masuk kembali ke kepalanya. */
    const val OPENS = 48
    private const val EVERY = 6
    private const val FLIGHT = 18
    val BREAKS = intArrayOf(290, 301, 311, 320, 328, 335, 341, 346)
    private const val SHATTER = 14
    const val RISES = 354
    private const val RISE = 24
    const val RETURNS = 446
    const val CLOSES = 466

    /** Tengah orbitnya di antara mereka, dan kepala Spider-Man yang menunduk (px sprite dari titik pijak Strange). */
    private const val MIDDLE_X = 12f
    private const val MIDDLE_Y = -47f
    private const val ORBIT_X = 84f
    private const val ORBIT_Y = 27f
    private const val HEAD_X = 21f
    private const val HEAD_Y = -38f
    private const val TOP_Y = -99f
    private const val TOP_WIDTH = 96f

    /** Sejauh apa kartunya menjangkau ke tiap sisi titik tengah mereka (px sprite): supaya semuanya muat di layar. */
    const val REACH = 108

    private val BLUE = Color(0xFF86CEFF)
    private val GREEN = Color(0xFFC4FFBE)
    private val RED = Color(0xFFFF4A58)
    private val GOLD = Color(0xFFFCCD48)
    private val GOLD_LIGHT = Color(0xFFFFF0B0)

    private fun ease(u: Float): Float = u.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    private fun mix(a: Float, b: Float, u: Float): Float = a + (b - a) * u

    fun visible(age: Int): Boolean = age in OPENS until CLOSES

    /** Semua kartu pada tick [age], dari yang paling belakang. */
    fun at(age: Int): List<MindCard> {
        if (!visible(age)) return emptyList()
        return (0 until COUNT).mapNotNull { card(it, age) }.sortedBy { it.depth }
    }

    private fun card(i: Int, age: Int): MindCard? {
        val born = OPENS + i * EVERY
        if (age < born) return null
        if (i == LAST && age >= RISES) return last(age)
        val breaks = if (i == LAST) Int.MAX_VALUE else BREAKS[i]
        val broken = if (age < breaks) 0 else age - breaks + 1
        if (broken > SHATTER) return null
        val still = min(age, breaks) // yang pecah jatuh dari tempatnya, tidak ikut berputar lagi
        val out = ease((age - born).toFloat() / FLIGHT)
        val (x, y, depth) = orbit(i, still)
        val edge = when {
            age >= breaks - 8 -> if (age / 2 % 2 == 0 || broken > 0) RED else BLUE
            (age / 5 + i * 4) % 13 == 0 -> GREEN // berkedip sesekali, seperti sedang dibaca
            else -> BLUE
        }
        return MindCard(
            clip = i,
            x = mix(HEAD_X, x, out),
            y = mix(HEAD_Y, y, out) - 14f * sin(PI.toFloat() * out),
            width = mix(5f, 42f + 13f * depth, out),
            depth = if (out < 1f) 1f else depth,
            alpha = min(1f, (age - born + 2) / 6f) * (if (broken > 0) 1f - (broken - 1f) / SHATTER else 1f) * (0.95f + 0.05f * depth),
            edge = edge,
            broken = broken,
        )
    }

    /**
     * Letak kartu ke-[i] di orbitnya yang miring: di depan lebih rendah dan lebih besar, dan lewat lebih cepat karena di sana ia
     * tertutup badan mereka. Makin lama makin cepat.
     */
    private fun orbit(i: Int, age: Int): Triple<Float, Float, Float> {
        val fast = max(0, age - BREAKS[0] + 20).toFloat()
        val steady = 2f * PI.toFloat() * i / COUNT + 0.9f + 0.024f * (age - OPENS) + 0.00042f * fast * fast
        val angle = steady - 0.5f * cos(steady)
        return Triple(MIDDLE_X + cos(angle) * ORBIT_X, MIDDLE_Y + sin(angle) * ORBIT_Y, sin(angle))
    }

    /** Kenangan yang tersisa. */
    private fun last(age: Int): MindCard {
        val up = ease((age - RISES).toFloat() / RISE)
        val home = ease((age - RETURNS).toFloat() / (CLOSES - RETURNS))
        val (x, y, depth) = orbit(LAST, RISES)
        val width = mix(mix(42f + 13f * depth, TOP_WIDTH, up), 6f, home)
        return MindCard(
            clip = LAST,
            x = mix(mix(x, MIDDLE_X, up), HEAD_X, home),
            y = mix(mix(y, TOP_Y, up), HEAD_Y, home),
            width = width,
            depth = 2f,
            alpha = mix(0.95f + 0.05f * depth, 1f, up),
            edge = if (age % 16 < 3) GOLD_LIGHT else GOLD,
            turn = abs(cos(2f * PI.toFloat() * up)).coerceAtLeast(0.06f),
        )
    }

    /** ([footX], [footY]) = titik pijak Strange (px layar). [flip] = ia menghadap kiri: letaknya tercermin, cuplikannya tidak. */
    fun DrawScope.drawMindCards(film: MindFilm, age: Int, footX: Int, footY: Int, u: Int, flip: Boolean) {
        for (card in at(age)) {
            val clip = film.clips[card.clip]
            val w = max(2, (card.width * card.turn).roundToInt()) * u
            val h = max(2, card.height.roundToInt()) * u
            val left = footX + (if (flip) -card.x else card.x).roundToInt() * u - w / 2
            val top = footY + card.y.roundToInt() * u - h / 2
            if (card.broken == 0) {
                drawCard(clip, age, card, left, top, w, h, u)
                continue
            }
            // Pecah menyerong: dua belahannya terpisah lalu jatuh.
            val q = card.broken.toFloat()
            for (side in intArrayOf(-1, 1)) {
                val dx = (side * q * 0.9f).roundToInt() * u
                val dy = (q * q * if (side > 0) 0.2f else 0.15f).roundToInt() * u
                val half = Path().apply {
                    val edgeX = (if (side < 0) left - u else left + w + u) + dx
                    moveTo(edgeX.toFloat(), (top - u + dy).toFloat())
                    lineTo(left + w * 0.68f + dx, (top - u + dy).toFloat())
                    lineTo(left + w * 0.44f + dx, top + h * 0.45f + dy)
                    lineTo(left + w * 0.58f + dx, top + h * 0.55f + dy)
                    lineTo(left + w * 0.32f + dx, (top + h + u + dy).toFloat())
                    lineTo(edgeX.toFloat(), (top + h + u + dy).toFloat())
                    close()
                }
                clipPath(half) { drawCard(clip, age, card, left + dx, top + dy, w, h, u) }
            }
        }
    }

    /** Cuplikannya apa adanya pada ketajaman layar; hanya bingkainya yang piksel, dengan sudut terpotong. */
    private fun DrawScope.drawCard(clip: MindClip, age: Int, card: MindCard, left: Int, top: Int, w: Int, h: Int, u: Int) {
        val inner = Rect(Offset(left.toFloat(), top.toFloat()), Size(w.toFloat(), h.toFloat()))
        drawRect(Color(0xFF12162C).copy(alpha = 0.5f * card.alpha), inner.topLeft + Offset(u.toFloat(), 2f * u), inner.size)
        drawImage(
            image = clip.image,
            srcOffset = clip.source(age),
            srcSize = IntSize(clip.width, clip.height),
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(w, h),
            alpha = card.alpha,
            filterQuality = FilterQuality.Low,
        )
        val color = card.edge.copy(alpha = card.alpha)
        val t = u.toFloat()
        drawRect(color, Offset(inner.left + t, inner.top - t), Size(inner.width - 2f * t, t))
        drawRect(color, Offset(inner.left + t, inner.bottom), Size(inner.width - 2f * t, t))
        drawRect(color, Offset(inner.left - t, inner.top + t), Size(t, inner.height - 2f * t))
        drawRect(color, Offset(inner.right, inner.top + t), Size(t, inner.height - 2f * t))
        for (x in listOf(inner.left, inner.right - t)) for (y in listOf(inner.top, inner.bottom - t)) drawRect(color, Offset(x, y), Size(t, t))
    }
}
