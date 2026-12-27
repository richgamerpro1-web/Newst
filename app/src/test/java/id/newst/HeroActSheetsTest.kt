package id.newst

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Looper
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroSpot
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActCells
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActOrder
import id.newst.ui.components.desktop.ActSheet
import id.newst.ui.components.desktop.ActState
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroLooks
import id.newst.ui.components.desktop.DesktopHeroWorld
import id.newst.ui.components.desktop.HeroAct
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroActSheets
import id.newst.ui.components.desktop.HeroMoveData
import id.newst.ui.components.desktop.HeroStageEngine
import id.newst.ui.components.desktop.MournData
import id.newst.ui.components.desktop.Move
import id.newst.ui.swipe.HeroSwipeAssets
import id.newst.ui.swipe.SwipeActData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.math.roundToInt

/** Gambar semua aksi hero: lengkap, menyambung tepat dengan pose diamnya, dan hemat memori. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class HeroActSheetsTest {
    private val heroes = HeroStageMath.HERO_IDS
    private val all = heroes.flatMap { hero -> HeroActData.of(hero).values.map { hero to it } }
    private fun name(id: Int) = DesktopHeroLooks.of(id).name

    /** Digambar sambil melayang: terhadap titik [DesktopHeroWorld.HOVER_FOOT] px di bawah pusat badannya. */
    private fun HeroAct.floats() = (kind == ActKind.SCENE || kind == ActKind.AIR) && Move.HOVER in HeroMoveData.of(heroId)
    private val app get() = RuntimeEnvironment.getApplication()

    private fun sheet(act: HeroAct): ActSheet = runBlocking { HeroActSheets.load(app, act) } ?: error("gagal memuat ${act.sheet}")

    private fun moves(id: Int): Bitmap = BitmapFactory.decodeResource(
        app.resources, DesktopHeroLooks.of(id).sheet, BitmapFactory.Options().apply { inScaled = false },
    )

    /** Piksel yang tampak sebagai (x, y terhadap titik pijak) -> warna. */
    private fun Bitmap.pixels(x: Int, y: Int, w: Int, h: Int, left: Int, top: Int): Map<Pair<Int, Int>, Int> {
        val px = IntArray(w * h).also { getPixels(it, 0, w, x, y, w, h) }
        return buildMap { for (k in px.indices) if (px[k] ushr 24 != 0) put(left + k % w to top + k / w, px[k]) }
    }

    private fun ActSheet.pixels(cell: Int) =
        image.asAndroidBitmap().pixels(cells.x(cell), cells.y(cell), cells.width(cell), cells.height(cell), cells.left(cell), cells.top(cell))

    @Test
    fun everyHeroCanAttackAndRelaxAndHasAShow() {
        for (hero in heroes) {
            val kinds = HeroActData.of(hero).keys
            assertTrue(name(hero), ActKind.STYLE in kinds)
            assertTrue(name(hero), ActKind.QUICK in kinds)
            assertTrue(name(hero), ActKind.SKILL in kinds || ActKind.ARMS in kinds)
            assertEquals("${name(hero)} menyerang di udara", Move.HOVER in HeroMoveData.of(hero), ActKind.AIR in kinds)
            assertTrue("${name(hero)} bisa main bareng", kinds.containsAll(listOf(ActKind.KICK, ActKind.DANCE, ActKind.JOY, ActKind.TICKLE)))
            assertFalse("${name(hero)}: gerakan Mode Swipe bukan aksi panggung", ActKind.SWIPE in kinds)
        }
        assertEquals(heroes.toSet(), all.filter { it.second.isShow }.map { it.first }.toSet())
        assertEquals(HeroStageMath.STORY_IDS, all.filter { it.second.kind == ActKind.STORY }.map { it.first })
        assertTrue(SwipeActData.all.all { it.kind == ActKind.SWIPE })
    }

    @Test
    fun everySheetHoldsExactlyTheFramesThatArePlayed() {
        var pictures = 0
        for (act in all.map { it.second } + SwipeActData.all + MournData.all.values.map { it.act }) {
            val name = "${name(act.heroId)} ${act.kind}"
            val sheet = sheet(act)
            val c = sheet.cells
            assertEquals("$name: semua potongan dipakai", (0 until c.size).toSet(), act.cells.toSet())
            assertEquals("$name: potongan paling atas", act.top, (0 until c.size).minOf { c.top(it) })
            assertEquals("$name: potongan paling bawah", act.bottom, (0 until c.size).maxOf { c.top(it) + c.height(it) })
            val image = sheet.image.asAndroidBitmap()
            for (cell in 0 until c.size) {
                assertTrue("$name $cell di dalam sheet", c.x(cell) >= 0 && c.y(cell) >= 0 && c.x(cell) + c.width(cell) <= image.width && c.y(cell) + c.height(cell) <= image.height)
                // Sedikit piksel itu wajar: Spider-Man berputar menyamping, dan Vision menembus dirinya sendiri sampai nyaris bening.
                assertTrue("$name $cell berisi", sheet.pixels(cell).size > 10)
            }
            assertTrue("$name: penanda di dalam aksinya", act.marks.all { it.frame in 1 until act.size && it.quake in 0..3 })
            assertTrue("$name: satu titik badan untuk tiap gambar", act.bodyX.size == act.size && act.bodyY.size == act.size)
            pictures += (0 until c.size).map { listOf(c.x(it), c.y(it)) }.toSet().size
        }
        assertTrue("$pictures gambar berbeda", pictures > 3_800)
    }

    /** Lembar pemilik repo untuk Mode Swipe: ukurannya pas dengan susunannya, dan tiap gambarnya berisi dan bergerak. */
    @Test
    fun sheetsFromTheOwnerHoldAllTheirPictures() {
        for (s in HeroSwipeAssets.END_TURNS + HeroSwipeAssets.STRANGE_PORTAL + HeroSwipeAssets.IRON_MAN_LAND) {
            val bitmap = BitmapFactory.decodeResource(app.resources, s.drawableRes, BitmapFactory.Options().apply { inScaled = false })
            val name = app.resources.getResourceEntryName(s.drawableRes)
            assertEquals(name, s.columns * s.frameWidth to (s.frameCount + s.columns - 1) / s.columns * s.frameHeight, bitmap.width to bitmap.height)
            val pictures = (0 until s.frameCount).map { s.offset(it).let { o -> bitmap.pixels(o.x, o.y, s.frameWidth, s.frameHeight, 0, 0) } }
            // Debu Iron Man menipis sampai habis: hanya ujungnya yang boleh kosong, paling banyak dua gambar.
            val shown = pictures.dropLastWhile { it.isEmpty() }
            assertTrue("$name berisi", shown.size >= s.frameCount - 2 && shown.all { it.isNotEmpty() })
            assertTrue("$name bergerak", pictures.toSet().size >= s.frameCount * 9 / 10)
        }
    }

    /** Aksi menyambung tanpa loncatan: gambar pertama dan terakhirnya sama persis dengan pose diam hero itu. */
    @Test
    fun actsBeginAndEndExactlyOnTheIdlePicture() {
        for (hero in heroes) {
            val m = HeroMoveData.of(hero)
            val bitmap = moves(hero)
            fun idle(move: Move, dx: Int, dy: Int): Map<Pair<Int, Int>, Int> {
                val cell = m[move].cells[0]
                return bitmap.pixels(
                    cell % m.columns * m.frameWidth, cell / m.columns * m.frameHeight, m.frameWidth, m.frameHeight, dx - m.footX, dy - m.footY,
                )
            }
            for (act in HeroActData.of(hero).values + MournData.actOf(hero).values) {
                val expected = if (act.floats()) idle(Move.HOVER, -m.hoverX, m.hoverY - DesktopHeroWorld.HOVER_FOOT) else idle(Move.STAND, 0, 0)
                val sheet = sheet(act)
                assertEquals("${name(hero)} ${act.kind} awal", expected, sheet.pixels(act.cells.first()))
                assertEquals("${name(hero)} ${act.kind} akhir", expected, sheet.pixels(act.cells.last()))
                for (k in listOf(0, act.size - 1)) assertEquals("${name(hero)} ${act.kind}", 0 to 0, act.bodyX[k] to act.bodyY[k])
            }
        }
    }

    /** Bukan gambar yang ditahan lama: badannya terus bergerak, dan badan tidak pernah berpindah jauh dalam satu gambar. */
    @Test
    fun actsKeepMovingFrameByFrame() {
        for ((hero, act) in all) {
            val name = "${name(hero)} ${act.kind}"
            // Spesial dan pamungkas memakai gambar serangan yang dilukis pengguna: lebih sedikit, jadi tiap gambar tampil lebih lama.
            val drawn = act.kind == ActKind.SPECIAL || act.kind == ActKind.FINALE
            val quick = act.kind in setOf(ActKind.QUICK, ActKind.AIR, ActKind.KICK, ActKind.JOY, ActKind.TICKLE)
            val range = when {
                quick -> 30..60
                drawn -> 30..130
                hero == HeroStageMath.ID_IRON_MAN && act.kind == ActKind.SCENE -> 50..450 // armadanya datang dan bicara dulu
                act.kind == ActKind.MIND || act.kind == ActKind.HELD -> 550..660 // semua kenangannya terlihat, lalu ia bicara
                act.kind == ActKind.SCENE || act.kind == ActKind.RINGS || act.kind == ActKind.SUIT -> 50..360
                else -> 50..260
            }
            assertTrue("$name ${act.ticks / 30f} detik", act.ticks in range)
            if (drawn) continue
            assertTrue("$name: satu gambar tampil paling lama ${act.hold.max()} tick", act.hold.max() <= 5)
            assertTrue("$name: ${act.size} gambar untuk ${act.ticks} tick", act.size * 10 >= act.ticks * 7)
        }
    }

    /** Sesudah jentikannya badan Iron Man benar-benar habis jadi partikel, lalu utuh lagi di akhir. */
    @Test
    fun ironManTurnsIntoParticlesAndBack() {
        val act = HeroActData.of(HeroStageMath.ID_IRON_MAN).getValue(ActKind.SCENE)
        val sheet = sheet(act)
        val armour = { frame: Int -> sheet.pixels(act.cells[frame]).values.count { p -> (p ushr 24) == 255 && ((p shr 16) and 255) > ((p shr 8) and 255) + 40 } }
        val whole = armour(0)
        assertTrue("utuh: $whole", whole > 250)
        val left = DesktopHeroWorld.GONE.maxOf(armour)
        assertTrue("sisa $left dari $whole piksel zirah", left * 6 < whole)
        assertTrue(armour(act.size - 1) == whole)
    }

    /** Zirahnya terserap sampai tinggal orangnya, lalu mengalir keluar lagi: warna zirahnya hampir habis, kemudian utuh sebelum ia lepas landas. */
    @Test
    fun ironManTakesHisSuitOffAndPutsItBackOn() {
        val act = HeroActData.of(HeroStageMath.ID_IRON_MAN).getValue(ActKind.SUIT)
        val sheet = sheet(act)
        val red = { frame: Int -> sheet.pixels(act.cells[frame]).values.count { p -> (p ushr 24) == 255 && ((p shr 16) and 255) > ((p shr 8) and 255) + 40 && (p and 255) > ((p shr 8) and 255) } }
        val (tap, flow, palm, landing) = act.marks
        assertTrue(listOf(tap, flow, palm, landing).zipWithNext().all { (a, b) -> a.frame < b.frame } && landing.quake == 1)
        val worn = red(landing.frame - 20)
        assertTrue("utuh: $worn", worn > 200)
        assertTrue("tinggal bajunya: ${red(tap.frame)} dari $worn", red(tap.frame) * 8 < worn)
        assertTrue("mengalir dari dadanya: ${red(flow.frame + 25)}", red(flow.frame + 25) in worn / 12..worn * 3 / 4)
        assertTrue("sudah lengkap: ${red(palm.frame + 40)}", red(palm.frame + 40) * 10 > worn * 7)
    }

    // ------------------------------------------------------------------ di panggung

    private fun engine(): HeroStageEngine {
        val controller = HeroStageController()
        controller.spots[HeroSpot.BAR] = Rect(20f, 1_500f, 780f, 1_620f)
        return HeroStageEngine(controller, heroOfDay = 0, seed = 7).apply {
            size = IntSize(800, 1_700)
            density = 2f
            tick(16f)
        }
    }

    @Test
    fun theStageDrawsActsOnTheSpotWhereTheHeroStands() {
        val engine = engine()
        for (hero in heroes) for (left in listOf(false, true)) {
            val i = heroes.indexOf(hero)
            val b = engine.world.bodies[i]
            val m = b.moves
            for (act in b.acts.values) {
                val floats = act.floats()
                b.halt()
                b.phase = if (floats) BodyPhase.FLY else BodyPhase.STAND
                b.ledge = engine.world.floor.id
                b.x = 400f
                b.y = if (floats) 1_200f else engine.world.floor.topAt(400f)
                b.facingLeft = left
                b.play(if (floats) Move.HOVER else Move.STAND)
                engine.pose()
                val before = engine.poses[i].run { x to y }
                assertNull(engine.poses[i].act)
                b.prepare(act, ActOrder(AnimType.SPECIAL))
                b.begin()
                engine.pose()
                val pose = engine.poses[i]
                assertEquals(act, pose.act)
                // Titik pijak gambar melayangnya berbeda dari titik pijak aksi di udara; badannya tetap di tempat yang sama.
                val shift = if (floats) (if (left) m.hoverX else -m.hoverX) * 2 to (m.hoverY - DesktopHeroWorld.HOVER_FOOT) * 2 else 0 to 0
                assertEquals("${name(hero)} ${act.kind} menghadap kiri=$left", before, pose.x + shift.first to pose.y + shift.second)
                assertEquals(left, pose.flip)
                assertEquals(act.cells[0], pose.cell)
                if (!floats) assertFalse("${name(hero)} ${act.kind} digambar di jalur bawah", pose.inSky)
                b.halt()
            }
        }
    }

    @Test
    fun spiderManIsDrawnOverAShowThatReachesTheSky() {
        val engine = engine()
        val iron = heroes.indexOf(HeroStageMath.ID_IRON_MAN)
        val spider = heroes.indexOf(HeroStageMath.ID_SPIDER_MAN)
        for (i in listOf(iron, spider)) engine.world.bodies[i].run {
            halt()
            phase = BodyPhase.STAND
            ledge = engine.world.floor.id
            x = 400f
            y = engine.world.floor.topAt(400f)
            play(Move.STAND)
        }
        engine.pose()
        engine.world.pickUp(iron)
        engine.pose()
        assertTrue("yang dipegang digambar di kanvas langit", engine.poses[iron].inSky)
        assertTrue("Spider-Man ikut ke sana", engine.poses[spider].inSky)
        assertEquals(spider, engine.order.last())
    }

    // ------------------------------------------------------------------ memori

    private fun loader(budget: Int, inUse: () -> Set<String> = { emptySet() }, load: suspend (HeroAct) -> ActSheet?) =
        HeroActSheets(CoroutineScope(Dispatchers.Unconfined), budget, inUse, load)

    private val blank = ActSheet(ImageBitmap(1, 1), ActCells("0 0 1 1 0 0"))

    @Test
    fun picturesAreLoadedOnceAndOnlyWhenAsked() {
        var loads = 0
        val gate = CompletableDeferred<ActSheet?>()
        val sheets = loader(HeroActSheets.BUDGET) { loads++; gate.await() }
        val act = all.first().second
        assertNull(sheets[act])
        repeat(5) { assertEquals(ActState.LOADING, sheets.request(act)) }
        assertEquals(1, loads)
        gate.complete(blank)
        assertEquals(ActState.READY, sheets.request(act))
        assertNotNull(sheets[act])
        assertEquals(1, loads)
    }

    /** Panggung membaca daftar gambar di main thread setiap kali menggambar, jadi thread pemuat tidak boleh ikut menyentuhnya. */
    @Test
    fun aPictureFinishedOnAnotherThreadIsStoredOnTheMainThread() {
        val gate = CompletableDeferred<ActSheet?>()
        val storedOn = AtomicReference<Thread>()
        val sheets = loader(budget = 0, inUse = { storedOn.set(Thread.currentThread()); emptySet() }) { gate.await() }
        val act = all.first().second
        sheets.request(act)
        thread { gate.complete(blank) }.join()
        shadowOf(Looper.getMainLooper()).idle()
        assertSame(Looper.getMainLooper().thread, storedOn.get())
        assertEquals(ActState.READY, sheets.request(act))
    }

    @Test
    fun aBrokenFileIsReportedOnceAndNeverRetried() {
        var loads = 0
        val sheets = loader(HeroActSheets.BUDGET) { loads++; null }
        val act = all.first().second
        sheets.request(act)
        repeat(3) { assertEquals(ActState.MISSING, sheets.request(act)) }
        assertEquals(1, loads)
    }

    @Test
    fun theOldestPicturesAreDroppedButNeverTheOnesOnStage() {
        val acts = all.map { it.second }
        val playing = acts[2]
        val sheets = loader(HeroActSheets.BUDGET, inUse = { setOf(playing.sheet) }) { blank }
        for (act in acts) {
            sheets.request(act)
            sheets.request(act)
            assertEquals("baru dimuat", ActState.READY, sheets.request(act))
            assertTrue("${sheets.bytes / 1_000_000} MB", sheets.bytes <= HeroActSheets.BUDGET)
        }
        assertNotNull("yang sedang tampil tetap ada", sheets[playing])
        assertNull("yang lama dilepas", sheets[acts[0]])
        assertNotNull("yang terbaru masih ada", sheets[acts.last()])
        sheets.trim(0)
        assertEquals("sisanya hanya yang sedang tampil", playing.bytes, sheets.bytes)
        val biggest = acts.maxOf { it.bytes }
        assertTrue("adegan terbesar ${(biggest / 1e6).roundToInt()} MB", biggest < HeroActSheets.BUDGET / 2)
    }
}
