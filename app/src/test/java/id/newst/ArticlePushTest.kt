package id.newst

import android.app.Application
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActCells
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.Move
import id.newst.ui.reader.ArticlePush
import id.newst.ui.reader.PushMove
import id.newst.ui.swipe.SwipeDeckMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/** Ke-14 hero mendorong artikel dengan jurusnya sendiri: gambarnya, letaknya, giliran, dan ucapannya. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ArticlePushTest {
    private val half = 540f
    private val k = ArticlePush.scale(half * 2f)
    private fun name(move: PushMove) = HeroActData.of(move.heroId).getValue(move.kind).sheet

    @Test
    fun everyHeroPushesWithASkillOfHisOwn() {
        assertEquals("semua hero, masing-masing sekali", HeroStageMath.HERO_IDS, ArticlePush.heroIds.sorted())
        assertEquals("masing-masing punya kalimatnya sendiri", ArticlePush.turns.size, ArticlePush.turns.map { it.line }.toSet().size)
        assertTrue("kalimatnya muat di balon dua baris", ArticlePush.turns.all { it.line.length in 5..36 })
        assertEquals("Mode Swipe: lima hero sudah punya peran", 9, ArticlePush.deck.size)
        assertEquals("jurusnya milik hero itu sendiri", ArticlePush.turns.map { it.heroId }, ArticlePush.turns.map { it.act.heroId })
        for (move in ArticlePush.turns) {
            assertTrue("${name(move)}: kena selagi kartunya masih di layar, ${move.hitMs} ms", move.hitMs in 0f..200f)
            assertTrue("${name(move)}: tidak lama menutupi artikel berikutnya, ${move.strikeMs} ms", move.strikeMs in 350f..850f)
        }
    }

    /** Diukur dari pikselnya: serangannya memang sampai ke tepi kartu, setinggi titik percikannya, dan badannya tidak menembus kartu. */
    @Test
    fun theSkillReallyReachesTheCard() {
        val assets = ApplicationProvider.getApplicationContext<Application>().assets
        for (move in ArticlePush.turns) {
            val cells = ActCells(assets.open("atlas/${move.act.sheet}.txt").bufferedReader().use { it.readText() })
            val image = assets.open("atlas/${move.act.sheet}.png").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false })!! }
            /** Piksel terdepan gambar ke-[frame] di antara [rows] px di atas titik pijak, dari badannya. */
            fun front(frame: Int, rows: IntRange): Int {
                val c = move.act.cells[frame]
                return (0 until cells.height(c)).filter { -(it + cells.top(c)) in rows }.maxOfOrNull { y ->
                    (cells.width(c) - 1 downTo 0).firstOrNull { x -> image.getPixel(cells.x(c) + x, cells.y(c) + y) ushr 24 > 100 }?.let { it + cells.left(c) + 1 } ?: -99
                }?.minus(move.act.bodyX[frame]) ?: -99
            }
            val rows = move.reach - 6..move.reach + 6
            val struck = move.strike.maxOf { front(it, rows) }
            assertTrue("${name(move)}: serangannya sampai $struck px, kartunya di ${move.tip}", struck >= move.tip - 3)
            if (move.hits) assertTrue("${name(move)}: sudah mengenai kartu selagi ditahan", move.hold.maxOf { front(it, rows) } >= move.tip - 3)
            // Kepalanya di luar kartu: yang masuk paling banyak ujung tangan atau efeknya.
            val head = move.hold.minOf { front(it, 36..52) }
            if (!move.beam) assertTrue("${name(move)}: kepalanya sampai $head px, kartunya di ${move.tip}", head <= move.tip)
        }
    }

    @Test
    fun theHeroComesFromOffScreenAndHoldsTheEdge() {
        assertEquals(0f, ArticlePush.approach(0f), 0f)
        assertEquals("menempel sebelum artikelnya pindah", 1f, ArticlePush.approach(-0.7f), 0.001f)
        for (move in ArticlePush.turns) {
            assertTrue("${name(move)}: belum terlihat", ArticlePush.body(move, 0f, 500f, half, k) - move.tip * k > half)
            assertEquals("${name(move)}: menempel di tepinya", 500f + move.tip * k, ArticlePush.body(move, 1f, 500f, half, k), 0.01f)
            val far = ArticlePush.body(move, 1f, -200f, half, k)
            if (move.beam) assertTrue("${name(move)}: berhenti di tempat, sinarnya yang memanjang", far > half - 40 * k && far < half)
            else assertEquals("${name(move)}: ikut mendorong", -200f + move.tip * k, far, 0.01f)
            // Selama ditahan badannya tidak maju mundur, walau di gambarnya ia menerjang.
            val held = (0 until move.hold.size).map { ArticlePush.dragged(move, 1f, (it + 0.5f) * Move.FRAME_MS, 300f, half, k) }
            assertTrue("jurusnya yang diputar", held.all { it.inAct })
            assertEquals(1, held.mapIndexed { n, p -> p.x - move.act.bodyX[move.hold[n]] * k }.map { Math.round(it) }.toSet().size)
        }
    }

    /** Dari jari dilepas sampai ia pergi: badannya tidak pernah meloncat, dan akhirnya di luar layar. */
    @Test
    fun theStrikeStartsWhereHeStoodAndHeRunsOffTheScreen() {
        for (move in ArticlePush.turns) for (from in listOf(half + 30f * k, half - 10f * k, 0f)) {
            val total = move.strikeMs + ArticlePush.LEAVE_MS
            val frames = (0..(total / 16f).toInt()).map { it * 16f }
            val body = frames.map { ms ->
                val p = ArticlePush.striking(move, ms, ms, from, half, k)
                if (p.inAct) p.x - move.act.bodyX[move.strike[(ms / Move.FRAME_MS).toInt().coerceAtMost(move.strike.size - 1)]] * k else p.x
            }
            val dash = move.strike.maxOf { move.act.bodyX[it] } - move.act.bodyX[move.strike[0]]
            assertEquals("${name(move)}: mulai di tempatnya berdiri", from, body[0], 0.01f)
            val steps = body.zipWithNext { a, b -> abs(b - a) }
            assertTrue("${name(move)}: meloncat ${steps.max() / k} px", steps.max() <= 15f * k)
            assertTrue("${name(move)}: menerjang paling jauh $dash px", dash <= 45)
            val gone = ArticlePush.striking(move, total, total, from, half, k)
            assertTrue("${name(move)}: berbalik lalu pergi", gone.away && !gone.inAct && gone.x - move.tip * k > half)
            val hit = ArticlePush.striking(move, move.hitMs + 1f, 0f, from, half, k)
            assertTrue("${name(move)}: percikannya mulai saat kena", hit.spark in 0f..0.05f)
        }
    }

    /** Angka pembandingnya diukur dari piksel kartu 600 px yang miring 22 derajat (kamera 28): 263 px di kanan, 295 px di kiri. */
    @Test
    fun theTiltedCardEdgeMatchesTheDrawnPixels() {
        assertEquals(263f, SwipeDeckMath.tiltedEdge(300f, 22f, 0f, 28f).first, 1f)
        assertEquals(-295f, SwipeDeckMath.tiltedEdge(-300f, 22f, 0f, 28f).first, 1f)
        val flat = SwipeDeckMath.tiltedEdge(300f, 0f, 0f, 28f)
        assertEquals(300f, flat.first, 0f)
        assertEquals(0f, flat.second, 0f)
    }
}
