package id.hpdealfinder

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.DesktopHeroLooks
import id.hpdealfinder.ui.components.desktop.HeroMoveData
import id.hpdealfinder.ui.components.desktop.HeroMoves
import id.hpdealfinder.ui.components.desktop.Move
import id.hpdealfinder.ui.components.desktop.WebSwing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

/** Sheet gerak hero diperiksa dari pikselnya sendiri: telapak yang menapak tidak bergeser, dan rangkaiannya bersambung. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class HeroMovesTest {
    private val names = CharacterCatalog.characters.associate { it.id to it.name }

    private fun sheet(id: Int): Bitmap = BitmapFactory.decodeResource(
        RuntimeEnvironment.getApplication().resources,
        DesktopHeroLooks.of(id).sheet,
        BitmapFactory.Options().apply { inScaled = false },
    )

    private fun Bitmap.cell(m: HeroMoves, cell: Int): IntArray = IntArray(m.frameWidth * m.frameHeight).also {
        getPixels(it, 0, m.frameWidth, cell % m.columns * m.frameWidth, cell / m.columns * m.frameHeight, m.frameWidth, m.frameHeight)
    }

    /** Kolom (terhadap titik pijak) yang menyentuh garis lantai. */
    private fun Bitmap.soles(m: HeroMoves, cell: Int): Set<Int> {
        val pixels = cell(m, cell)
        return (0 until m.frameWidth).filter { pixels[(m.footY - 1) * m.frameWidth + it] ushr 24 > 200 }.map { it - m.footX }.toSet()
    }

    @Test
    fun everyHeroHasItsMovesAndEveryCellIsDrawn() {
        assertEquals((1..13).toSet(), HeroMoveData.all.keys)
        for ((id, m) in HeroMoveData.all) {
            val sheet = sheet(id)
            assertEquals("${names[id]} lebar", m.columns * m.frameWidth, sheet.width)
            assertEquals("${names[id]} tinggi", (m.cells + m.columns - 1) / m.columns * m.frameHeight, sheet.height)
            assertTrue("${names[id]} muat di semua GPU", sheet.width <= 2048 && sheet.height <= 2048)
            val ground = setOf(Move.STAND, Move.START, Move.WALK, Move.STOP, Move.STOP_FAR)
            val air = when (id) {
                HeroStageMath.ID_SPIDER_MAN -> setOf(Move.CROUCH, Move.LEAP, Move.LAND, Move.SHOOT, Move.SWING, Move.FLIP, Move.FALL, Move.TOUCHDOWN)
                HeroStageMath.ID_WAR_MACHINE, HeroStageMath.ID_FALCON, HeroStageMath.ID_DOCTOR_STRANGE, HeroStageMath.ID_VISION ->
                    setOf(Move.HOVER, Move.DESCEND, Move.ASCEND)
                HeroStageMath.ID_IRON_MAN -> setOf(Move.CROUCH, Move.LEAP, Move.LAND, Move.RISE)
                else -> setOf(Move.CROUCH, Move.LEAP, Move.LAND)
            }
            assertEquals("${names[id]}", ground + air, m.moves)
            val used = m.moves.flatMap { m[it].cells.toList() }.toSet()
            assertEquals("${names[id]}: semua sel terpakai", (0 until m.cells).toSet(), used)
            for (c in used) assertTrue("${names[id]} sel $c", sheet.cell(m, c).count { it ushr 24 == 255 } > 200)
        }
    }

    /**
     * Badan digeser per gambar sejauh [step]; berapa gambar berturut-turut paling lama satu titik lantai yang sama
     * tertutup telapak (bagian dari satu putaran jalan), dan irisan terkecil dua gambar berurutan.
     */
    private fun lock(m: HeroMoves, soles: List<Set<Int>>, step: (Int) -> Int): Pair<Float, Int> {
        var x = 0
        var run = emptyMap<Int, Int>()
        var longest = 0
        var shared = Int.MAX_VALUE
        for (q in 0 until soles.size * 2) {
            val at = soles[q % soles.size].map { it + x }.toSet()
            if (q > 0) shared = minOf(shared, at.count { it in run })
            run = at.associateWith { (run[it] ?: 0) + 1 }
            longest = maxOf(longest, run.values.maxOrNull() ?: 0)
            x += step(q % soles.size)
        }
        return longest.toFloat() / m[Move.WALK].size to shared
    }

    /** Berjalan yang benar: tiap telapak diam di tempatnya lebih dari separuh putaran, seperti orang berjalan. */
    @Test
    fun plantedFeetStayOnTheSamePixelWhileTheBodyMovesOverThem() {
        for ((id, m) in HeroMoveData.all) {
            val sheet = sheet(id)
            val walk = m[Move.WALK]
            val soles = walk.cells.map { sheet.soles(m, it) }
            val (locked, shared) = lock(m, soles) { walk.shift[it] }
            assertTrue("${names[id]}: telapak diam ${(locked * 100).toInt()}% putaran", locked >= 0.54f)
            assertTrue("${names[id]}: irisan $shared px", shared >= 2)
            // Ukuran yang sama harus gagal bila badannya meluncur satu piksel per gambar lebih cepat.
            val sliding = lock(m, soles) { walk.shift[it] + 1 }
            assertTrue("${names[id]}: ukuran ini tidak peka (${sliding.first})", sliding.first < 0.4f)
        }
    }

    /** Mulai, berjalan, dan berhenti (dari kaki kiri maupun kanan): selalu ada telapak yang tetap di tempatnya. */
    @Test
    fun startingAndStoppingAlsoKeepAFootPlanted() {
        for ((id, m) in HeroMoveData.all) {
            val sheet = sheet(id)
            for (half in 0..1) {
                val walk = m[Move.WALK]
                val stop = m[if (half == 0) Move.STOP else Move.STOP_FAR]
                var x = 0
                var before = sheet.soles(m, m[Move.STAND].cells[0])
                fun show(cell: Int, what: String) {
                    val now = sheet.soles(m, cell).map { it + x }.toSet()
                    assertTrue("${names[id]} $what: telapak lepas atau meluncur", now.any { it in before })
                    before = now
                }
                x += m[Move.START].enter
                for (k in 0 until m[Move.START].size) {
                    show(m[Move.START].cells[k], "mulai $k")
                    x += m[Move.START].shift[k]
                }
                // Berhenti dimulai tepat setelah gambar tempat satu telapak baru mendarat.
                val last = walk.size + half * walk.size / 2
                for (k in 0..last) {
                    show(walk.cells[k % walk.size], "jalan $k")
                    if (k < last) x += walk.shift[k % walk.size]
                }
                x += stop.enter
                for (k in 0 until stop.size) {
                    show(stop.cells[k], "henti$half $k")
                    x += stop.shift[k]
                }
                show(m[Move.STAND].cells[0], "diam$half")
            }
        }
    }

    /** Semua gerak di tanah bertumpu tepat di garis lantai: tidak melayang dan tidak tenggelam. */
    @Test
    fun groundMovesTouchTheFloorLineExactly() {
        val ground = listOf(
            Move.STAND, Move.START, Move.WALK, Move.STOP, Move.STOP_FAR, Move.CROUCH, Move.LAND, Move.RISE, Move.TOUCHDOWN,
        )
        for ((id, m) in HeroMoveData.all) {
            val sheet = sheet(id)
            for (move in ground.filter { it in m }) for ((k, cell) in m[move].cells.withIndex()) {
                val pixels = sheet.cell(m, cell)
                val lowest = pixels.indices.last { pixels[it] ushr 24 > 200 } / m.frameWidth
                assertEquals("${names[id]} ${move.key} $k", m.footY - 1, lowest)
            }
        }
    }

    /** Turun dari melayang, lalu berdiri; lepas landas, lalu melayang: gambar di sambungannya sama atau nyaris sama. */
    @Test
    fun landingAndTakeOffJoinTheHoverAndTheStandingPose() {
        for ((id, m) in HeroMoveData.all) {
            val sheet = sheet(id)
            val stand = sheet.cell(m, m[Move.STAND].cells.first())
            fun differs(a: IntArray, b: IntArray) = a.indices.count { (a[it] ushr 24 > 200) != (b[it] ushr 24 > 200) }
            for (move in listOf(Move.STOP, Move.STOP_FAR, Move.LAND, Move.RISE, Move.DESCEND, Move.TOUCHDOWN).filter { it in m }) {
                val end = sheet.cell(m, m[move].cells.last())
                assertTrue("${names[id]} ${move.key} -> diam: ${differs(end, stand)} px", differs(end, stand) <= 90)
            }
            if (Move.HOVER !in m) continue
            val hover = sheet.cell(m, m[Move.HOVER].cells.first())
            assertTrue(names[id], differs(hover, sheet.cell(m, m[Move.DESCEND].cells.first())) <= 90)
            assertTrue(names[id], differs(hover, sheet.cell(m, m[Move.ASCEND].cells.last())) <= 90)
        }
    }

    /** Bandul sungguhan: tali tidak mulur, tangannya selalu di ujung tali, dan jatuhnya mengikuti gravitasi. */
    @Test
    fun webSwingIsARealPendulumThatLandsNearItsGoal() {
        val m = HeroMoveData.of(HeroStageMath.ID_SPIDER_MAN)
        for (goal in listOf(140f, 180f, 240f, 320f, 420f)) {
            val s = WebSwing.plan(m, distance = goal, room = goal + 60f, ceiling = 400f)!!
            var rope = 0f
            var ticks = 0
            var before = 0f
            var fall = 0f
            var free = 0
            var lowest = Float.NEGATIVE_INFINITY
            while (s.step()) {
                ticks++
                val hand = hypot(s.handX - s.anchorX, s.handY - s.anchorY)
                if (s.stage == WebSwing.Stage.SHOOT) rope = hand
                if (s.stage == WebSwing.Stage.SWING) {
                    assertTrue("tali mulur di $goal: $rope -> $hand", hand <= rope + 0.01f)
                    lowest = maxOf(lowest, s.y)
                }
                if (s.stage == WebSwing.Stage.FLIGHT) {
                    val drop = s.y - before
                    // Tick pertama masih berisi gerak ayunannya.
                    if (++free > 2) assertEquals("percepatan jatuh", 1_150f / 900f, drop - fall, 0.02f)
                    fall = drop
                }
                before = s.y
            }
            assertTrue("mendarat di ${s.x}, tujuan $goal", abs(s.x - goal) <= 26f)
            assertTrue("kaki tidak menyeret lantai: $lowest", lowest <= 0f)
            assertTrue("$goal: ${ticks / 30f} detik", ticks in 25..75)
        }
        assertNull("tidak ada ruang", WebSwing.plan(m, distance = 60f, room = 60f, ceiling = 400f))
        assertNull("langit-langit terlalu rendah", WebSwing.plan(m, distance = 200f, room = 260f, ceiling = 90f))
        assertNotNull(WebSwing.plan(m, distance = 200f, room = 260f, ceiling = 160f))
    }
}
