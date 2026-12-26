package id.newst.ui.components.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Gambar piksel kecil dari teks: satu huruf satu piksel, '.' = kosong. Piksel sewarna yang bersambung dalam satu baris
 * digambar sekaligus.
 */
internal class PixelArt(private val rows: List<String>, private val colors: Map<Char, Color>) {
    val width: Int = rows.maxOf { it.length }
    val height: Int get() = rows.size
    private val runs = ArrayList<Run>()

    private class Run(val x: Int, val y: Int, val length: Int, val key: Char)

    init {
        rows.forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                val from = x
                while (x < row.length && row[x] == row[from]) x++
                if (row[from] != '.') runs += Run(from, y, x - from, row[from])
            }
        }
    }

    /** Berpusat di (cx, cy), [k] px layar per piksel. [tint] mengganti warna huruf tertentu. */
    fun draw(scope: DrawScope, cx: Float, cy: Float, k: Int, alpha: Float = 1f, tint: Map<Char, Color>? = null) {
        val left = (cx - width * k / 2f).roundToInt()
        val top = (cy - height * k / 2f).roundToInt()
        for (r in runs) {
            val color = tint?.get(r.key) ?: colors.getValue(r.key)
            scope.drawRect(
                color = color,
                topLeft = Offset((left + r.x * k).toFloat(), (top + r.y * k).toFloat()),
                size = Size((r.length * k).toFloat(), k.toFloat()),
                alpha = alpha,
            )
        }
    }
}

/** Gambar mainan dan ikonnya. Semuanya digambar di sini sendiri; tidak ada yang diambil dari luar. */
internal object PlayArt {
    private val INK = Color(0xFF1B2236)
    private val PAPER = Color(0xFFF9F9F9)
    private val GOLD = Color(0xFFFFD54A)
    private val AMBER = Color(0xFFF29F1F)

    /** Warna cerah berpasangan: terang, gelap. */
    private val TINTS = listOf(
        Color(0xFFFF5C6C) to Color(0xFFC42F4C), Color(0xFF4FB3FF) to Color(0xFF2373CC), Color(0xFF5FD58A) to Color(0xFF2C9A5B),
        GOLD to AMBER, Color(0xFFC58BFF) to Color(0xFF8449CC),
    )
    private val TINT_MAPS = TINTS.map { (light, dark) -> mapOf('a' to light, 'b' to dark) }

    fun tint(n: Int): Map<Char, Color> = TINT_MAPS[n.mod(TINT_MAPS.size)]
    fun tintColor(n: Int): Color = TINTS[n.mod(TINTS.size)].first

    val heart = art(
        listOf(".kk.kk.", "kaakaak", "kawaaak", "kaaaabk", ".kaabk.", "..kbk..", "...k..."),
        'a' to Color(0xFFFF5C7C), 'b' to Color(0xFFC92F56), 'w' to PAPER,
    )
    val note = art(listOf("..kkkk.", "..kaaak", "..kakak", "..kak.k", "kkkak..", "kaaak..", "kaabk..", ".kkk..."), 'a' to GOLD, 'b' to AMBER)
    val starlet = art(listOf("..a..", ".aaa.", "aawaa", ".aaa.", "..a.."), 'a' to GOLD, 'w' to PAPER)
    val star = art(
        listOf(
            ".....k.....", "....kak....", "....kak....", "kkkkaaakkkk", "kaaawaaaaak", ".kaawaaabk.",
            "..kaaaabk..", "..kaaaabk..", ".kaabkabbk.", ".kabk.kbbk.", ".kkk...kkk.",
        ),
        'a' to GOLD, 'b' to AMBER, 'w' to PAPER,
    )
    val balloon = art(
        listOf(
            "....kkkkk....", "..kkaaaaakk..", ".kaaaaaaaaak.", ".kawwaaaaabk.", "kaawwaaaaaabk", "kaawaaaaaaabk", "kaaaaaaaaaabk",
            "kaaaaaaaaaabk", "kaaaaaaaaabbk", ".kaaaaaaabbk.", ".kaaaaaaabbk.", "..kaaaaabbk..", "...kkabbkk...", ".....kbk.....", "....kkkkk....",
        ),
        'a' to TINTS[0].first, 'b' to TINTS[0].second, 'w' to PAPER,
    )
    val wave = art(
        listOf(
            "......kkkkk.....", "....kkwwwwwkk...", "...kwwaaaaawwk..", "..kwaaaakkkaawk.", "..kwaaak...kkak.", ".kwaaaak.....k..",
            ".kwaaaabk.......", "kwaaaaaabkk...kk", "kwaaaaaaabbkkkbk", "kaaawwaaaaabbbbk", "kaawaawaawwaabbk", ".kbbbbbbbbbbbbk.", "..kkkkkkkkkkkk..",
        ),
        'a' to Color(0xFF4FB3FF), 'b' to Color(0xFF2373CC), 'w' to PAPER,
    )
    val moon = art(
        listOf(
            "....kkkkk...", "..kkaaakk...", ".kaaaakk....", ".kawaak.....", "kaaaabk.....", "kawaabk.....", "kaaaabk.....",
            "kaaaaabk..k.", ".kaaaabbkkbk", ".kbaaaaabbk.", "..kkbbbbkk..", "....kkkk....",
        ),
        'a' to Color(0xFFFFEFB0), 'b' to Color(0xFFD9B45C), 'w' to PAPER,
    )
    val flag = art(
        listOf(
            "kk..........", "kakkkkkkkkkk", "kakwwkkwwkkk", "kakwwkkwwkkk", "kakkkwwkkwwk", "kakkkwwkkwwk", "kakwwkkwwkkk",
            "kakwwkkwwkkk", "kakkkkkkkkkk", "kak.........", "kak.........", "kak.........", "kkk.........",
        ),
        'a' to AMBER, 'w' to PAPER,
    )
    val light = art(
        listOf(
            ".....a.....", ".a...a...a.", "..a.....a..", "....aaa....", "...awwwa...", "aa.awwwa.aa", "...awwwa...", "....aaa....", "..a.....a..",
            ".a...a...a.", ".....a.....",
        ),
        'a' to GOLD, 'w' to PAPER,
    )
    val bolt = art(
        listOf(
            "......kkkk.", ".....kaaak.", "....kaaak..", "...kaaak...", "..kaaakkkk.", ".kaaaaaaak.", ".kkkkaabk..", "...kaabk...", "..kaabk....",
            "..kabk.....", ".kabk......", ".kkk.......",
        ),
        'a' to GOLD, 'b' to AMBER,
    )
    private val digits = listOf(
        art(listOf(".kkk...kkk.", "kk....kk.kk", "kk....kk.kk", "kk.kk.kk.kk", "kk..k.kk.kk", "kk..k.kk.kk", ".kkk...kkk.")),
        art(listOf("..kk.", ".kkk.", "..kk.", "..kk.", "..kk.", "..kk.", ".kkkk")),
        art(listOf(".kkk.", "kk.kk", "...kk", "..kk.", ".kk..", "kk...", "kkkkk")),
        art(listOf("kkkk.", "...kk", "...kk", ".kkk.", "...kk", "...kk", "kkkk.")),
    )

    fun digit(n: Int): PixelArt = digits[n.coerceIn(0, digits.size - 1)]

    private fun art(rows: List<String>, vararg colors: Pair<Char, Color>) = PixelArt(rows, mapOf('k' to INK) + colors)

    /** Bola sepak dalam beberapa putaran. Coraknya lima kali berulang, jadi seperlima putaran sudah cukup. */
    private val balls: List<PixelArt> = List(BALL_TURNS) { turn ->
        val r = HeroPlay.BALL_R.toInt()
        val from = 2f * PI.toFloat() / 5f * turn / BALL_TURNS
        val rows = (-r..r).map { y ->
            (-r..r).joinToString("") { x ->
                val d = hypot(x.toFloat(), y.toFloat())
                val fifth = 2f * PI.toFloat() / 5f
                val a = abs((atan2(y.toFloat(), x.toFloat()) - from).mod(fifth) - fifth / 2f)
                when {
                    d > r + 0.35f -> "."
                    d > r - 0.75f || d < 2.3f || (d > 4.4f && a < 0.26f) -> "k"
                    x + y > r - 1 -> "s"
                    else -> "w"
                }
            }
        }
        art(rows, 'w' to PAPER, 's' to Color(0xFFC9CEDA))
    }

    fun ball(spin: Float): PixelArt {
        val fifth = 2f * PI.toFloat() / 5f
        return balls[(spin.mod(fifth) / fifth * BALL_TURNS).toInt().coerceIn(0, BALL_TURNS - 1)]
    }

    /** Bulan besar di langit, dengan kawah. */
    val bigMoon: PixelArt = run {
        val r = 17
        val craters = listOf(Triple(-6, -5, 4f), Triple(5, 3, 5f), Triple(-5, 8, 3f), Triple(7, -8, 2.6f), Triple(-11, 2, 2f))
        val rows = (-r..r).map { y ->
            (-r..r).joinToString("") { x ->
                val d = hypot(x.toFloat(), y.toFloat())
                val pit = craters.any { (cx, cy, cr) -> hypot((x - cx).toFloat(), (y - cy).toFloat()) < cr }
                when {
                    d > r + 0.3f -> "."
                    d > r - 0.8f -> "k"
                    pit -> "b"
                    hypot(x + 5f, y + 5f) > r + 1.5f -> "c"
                    else -> "a"
                }
            }
        }
        art(rows, 'a' to Color(0xFFFFF3C8), 'b' to Color(0xFFE2C988), 'c' to Color(0xFFEBD9A0))
    }

    private const val BALL_TURNS = 6
}

/** Mainan permainan yang sedang berjalan, di atas heronya. */
internal fun DrawScope.drawPlay(world: DesktopHeroWorld) {
    val play = world.play
    if (!play.visible) return
    val u = world.unit.toInt()
    when (play.game) {
        HeroGame.BALL -> {
            // Bayangannya di lantai membuat ketinggian bolanya terbaca.
            val high = ((world.floor.top - play.ballY) / world.unit).coerceIn(0f, 200f)
            val wide = (6f - high / 40f).roundToInt().coerceAtLeast(2)
            drawRect(
                color = SHADE,
                topLeft = Offset(snap(play.ballX, u) - wide * u, world.floor.topAt(play.ballX.coerceIn(world.floor.left, world.floor.right)) - u),
                size = Size(2f * wide * u, u.toFloat()),
            )
            PlayArt.ball(play.ballSpin).draw(this, snap(play.ballX, u), snap(play.ballY, u), u)
        }
        HeroGame.LIGHT -> drawLight(play.lightX, play.lightY, world.nowMs, u)
        HeroGame.STARS -> for (s in play.stars) {
            // Ekornya memudar ke atas.
            for (n in 1..4) {
                drawRect(
                    color = PlayArt.tintColor(3),
                    topLeft = Offset(snap(s.x - sin(world.nowMs / 620f + s.phase) * n * u, u) - u, snap(s.y, u) - (6f + 4f * n) * u),
                    size = Size(2f * u, 3f * u),
                    alpha = 0.5f - 0.1f * n,
                )
            }
            PlayArt.star.draw(this, snap(s.x, u), snap(s.y, u), u)
        }
        HeroGame.RACE -> drawRace(world, u)
        HeroGame.DANCE -> drawDanceFloor(world, u)
        HeroGame.MOON -> PlayArt.bigMoon.draw(this, snap(play.moonX, u), snap(play.moonY, u), u)
        HeroGame.BALLOON, HeroGame.WAVE, null -> Unit
    }
    for (o in play.balloons) {
        // Talinya bergelombang sampai ke tangan heronya.
        val length = if (o.hero >= 0) 26 else 14
        for (n in 0 until length step 2) {
            val sway = sin(n / 4f + world.nowMs / 260f) * (if (o.hero >= 0) 1f - n / length.toFloat() else 1f) * 2f
            drawRect(STRING, Offset(snap(o.x + sway * u, u), snap(o.y, u) + (7f + n) * u), Size(u.toFloat(), 2f * u))
        }
        PlayArt.balloon.draw(this, snap(o.x, u), snap(o.y, u), u, tint = PlayArt.tint(o.tint))
    }
    for (f in play.floaters) {
        if (!f.alive) continue
        val rest = 1f - f.ageMs / f.lifeMs
        val alpha = sqrt(rest)
        val x = snap(f.x, u)
        val y = snap(f.y, u)
        when (f.glyph) {
            Glyph.HEART -> PlayArt.heart.draw(this, x, y, u, alpha)
            Glyph.NOTE -> PlayArt.note.draw(this, x, y, u, alpha, PlayArt.tint(f.tint))
            Glyph.STAR -> PlayArt.starlet.draw(this, x, y, u, alpha)
            Glyph.SPARK -> drawRect(PlayArt.tintColor(f.tint), Offset(x - u, y - u), Size(2f * u, 2f * u), alpha)
        }
    }
}

/** Petak piksel yang sama dengan heronya. */
private fun snap(v: Float, u: Int): Float = ((v / u).roundToInt() * u).toFloat()

private fun DrawScope.drawLight(cx: Float, cy: Float, nowMs: Float, u: Int) {
    val x = snap(cx, u)
    val y = snap(cy, u)
    val beat = (sin(nowMs / 130f) + 1f) / 2f
    for ((r, alpha) in listOf(15 + (2 * beat).roundToInt() to 0.16f, 10 to 0.30f)) {
        for (row in -r until r) {
            val half = sqrt((r * r - (row + 0.5f) * (row + 0.5f)).coerceAtLeast(0f)).roundToInt()
            drawRect(PlayArt.tintColor(3), Offset(x - half * u, y + row * u), Size(2f * half * u, u.toFloat()), alpha)
        }
    }
    PlayArt.light.draw(this, x, y, u)
}

private fun DrawScope.drawRace(world: DesktopHeroWorld, u: Int) {
    val play = world.play
    val x = snap(play.finishX, u)
    val floor = world.floor.topAt(play.finishX)
    drawRect(SHADE, Offset(x - u, floor - 58f * u), Size(3f * u, 58f * u))
    drawRect(Color.White, Offset(x, floor - 57f * u), Size(u.toFloat(), 56f * u))
    PlayArt.flag.draw(this, x + 6f * u, floor - 58f * u + (sin(world.nowMs / 180f) * 1.4f).roundToInt() * u, u)
    val n = play.countdown
    if (n < 0) return
    val art = PlayArt.digit(n)
    val at = Offset(world.width / 2f, floor - 128f * u)
    // Garis tepi putih supaya terbaca di latar apa pun.
    for ((dx, dy) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) art.draw(this, at.x + dx * 2f * u, at.y + dy * 2f * u, 5 * u, tint = DIGIT_EDGE)
    art.draw(this, at.x, at.y, 5 * u, tint = if (n == 0) DIGIT_GO else null)
}

/** Lantai disko: petaknya berganti warna di setiap ketukan. */
private fun DrawScope.drawDanceFloor(world: DesktopHeroWorld, u: Int) {
    val beat = world.frameNo / HeroPlay.BEAT
    val soft = 1f - world.frameNo % HeroPlay.BEAT / HeroPlay.BEAT.toFloat() * 0.45f
    val floor = world.floor
    val tile = 12f * u
    var x = floor.left + floor.radius
    var n = 0
    while (x + tile <= floor.right - floor.radius) {
        drawRect(PlayArt.tintColor(n * 2 + beat), Offset(x + u, floor.top - u), Size(tile - 2f * u, 3f * u), alpha = 0.85f * soft)
        x += tile
        n++
    }
}

private val SHADE = Color(0x551B2236)
private val STRING = Color(0xCC8A90A3)
private val DIGIT_EDGE = mapOf('k' to Color(0xFFF9F9F9))
private val DIGIT_GO = mapOf('k' to Color(0xFF2C9A5B))
