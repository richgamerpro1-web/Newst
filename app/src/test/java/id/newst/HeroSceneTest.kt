package id.newst

import android.graphics.Bitmap
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.DesktopHeroLooks
import id.newst.ui.components.desktop.scene.HeroSceneLayout
import id.newst.ui.components.desktop.scene.HeroSceneScript
import id.newst.ui.components.desktop.scene.HeroSceneSky
import id.newst.ui.components.desktop.scene.HeroSceneStage
import id.newst.ui.components.desktop.scene.SkyState
import id.newst.ui.components.desktop.scene.irisOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.system.measureNanoTime

/** Adegan jurus: jalannya cocok dengan sheet, langitnya terlukis utuh di semua ukuran layar, untuk ke-14 hero. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class HeroSceneTest {
    private val screens = listOf(1080 to 2400, 720 to 1600, 480 to 800, 1440 to 3120, 2400 to 1080, 1600 to 2560, 2560 to 1600, 600 to 2400, 320 to 480)

    @Test
    fun everyHeroHasAShortSceneBuiltFromItsOwnActs() {
        for (id in HeroStageMath.HERO_IDS) {
            val name = DesktopHeroLooks.of(id).name
            val s = HeroSceneScript(id)
            assertTrue("$name ${s.ticks} tick", s.ticks in 150..345)
            assertTrue("$name meledak di dalam adegan", s.peak in s.firstAct until s.ticks - 50)
            assertTrue("$name cincin menyatu dulu", s.gather + 40 <= s.peak)
            for (t in 0 until s.ticks) {
                val act = s.actAt(t)
                val cells = if (act != null) act.cells.max() + 1 else s.moves.cells
                assertTrue("$name tick $t", s.cellAt(t) in 0 until cells)
            }
            // Tiap hantaman jatuh pada gambar yang dicatat datanya.
            for (hit in s.hits) {
                val act = s.actAt(hit.tick)!!
                assertTrue("$name ${hit.tick}", act.marks.any { act.cells[it.frame] == s.cellAt(hit.tick) && it.quake + 1 == hit.power })
            }
        }
    }

    @Test
    fun heroesStayOnScreenOnEveryPhoneAndTablet() {
        for ((w, h) in screens) {
            val l = HeroSceneLayout(w, h)
            assertTrue("$w x $h menutupi layar", (l.width - 2 * HeroSceneLayout.MARGIN) * l.scale >= w && (l.height - 2 * HeroSceneLayout.MARGIN) * l.scale >= h)
            assertTrue("$w x $h: ${l.width * l.height} piksel", l.width * l.height < 160_000)
            assertTrue("$w x $h tebing di layar", l.footY + 8 < l.height - HeroSceneLayout.MARGIN && l.horizon > 40)
            if (w < 210 * l.scale) continue // jendela sempit: ujung jurus boleh terpotong
            val foot = l.footX - HeroSceneLayout.MARGIN
            for (id in HeroStageMath.HERO_IDS) for (act in HeroSceneScript(id).acts) {
                assertTrue("$w x $h ${act.sheet} belakang", foot - act.back >= 0)
                assertTrue("$w x $h ${act.sheet} depan", foot + act.front <= l.width - 2 * HeroSceneLayout.MARGIN + 1)
            }
        }
    }

    @Test
    fun skyIsOpaqueRepeatableAndTheSameHoweverItIsSplit() {
        val state = SkyState()
        for ((w, h) in screens) {
            val l = HeroSceneLayout(w, h)
            val s = HeroSceneScript(HeroStageMath.ID_SHANG_CHI)
            val sky = HeroSceneSky(s, l)
            for (t in listOf(0, s.gather + 20, s.peak - 4, s.peak, s.peak + 9, s.ticks - 1)) {
                sky.stateAt(t.toFloat(), 40f, 0.8f, state)
                val whole = IntArray(l.width * l.height)
                sky.paint(state, whole, 0, l.height)
                sky.finish(state, whole)
                assertTrue("$w x $h tick $t bening", whole.all { it ushr 24 == 255 })
                val parts = IntArray(whole.size)
                for (k in 0 until 4) sky.paint(state, parts, l.height * k / 4, l.height * (k + 1) / 4)
                sky.finish(state, parts)
                assertArrayEquals("$w x $h tick $t", whole, parts)
            }
        }
    }

    /** Batas longgar: hanya menangkap kemunduran besar. Angka sebenarnya dicetak untuk dibaca. */
    @Test
    fun paintingOneFrameIsFarFasterThanAFrame() {
        val l = HeroSceneLayout(1080, 2400)
        val state = SkyState()
        val out = IntArray(l.width * l.height)
        val s = HeroSceneScript(HeroStageMath.ID_SHANG_CHI)
        lateinit var sky: HeroSceneSky
        val setup = measureNanoTime { sky = HeroSceneSky(s, l) } / 1e6
        fun paint(t: Int) = measureNanoTime {
            sky.stateAt(t.toFloat(), 40f, 0.8f, state)
            sky.paint(state, out, 0, l.height)
            sky.finish(state, out)
        } / 1e6
        repeat(120) { paint(it * 2) }
        val ms = (0 until s.ticks step 3).map(::paint).sorted()
        println("ADEGAN siap %.0f ms, satu gambar (satu thread) tengah %.1f ms, terlama %.1f ms".format(setup, ms[ms.size / 2], ms.last()))
        assertTrue("${ms[ms.size / 2]} ms", ms[ms.size / 2] < 60)
    }

    @Test
    fun irisOpensFullyAndClosesAgain() {
        assertEquals(0f, irisOf(0f, 9_000f), 0f)
        assertEquals(1f, irisOf(420f, 9_000f), 0f)
        assertEquals(1f, irisOf(8_600f, 9_000f), 0f)
        assertEquals(0f, irisOf(9_000f, 9_000f), 0f)
    }

    /** Semua gambar tiap hero benar-benar bisa dimuat; dengan SCENE_SHOTS=folder hasilnya disimpan untuk dilihat. */
    @Test
    fun everySceneLoadsAndPaints() = runBlocking {
        val shots = System.getenv("SCENE_SHOTS")?.let { File(it).apply { mkdirs() } }
        for (id in HeroStageMath.HERO_IDS) {
            val stage = HeroSceneStage.load(RuntimeEnvironment.getApplication(), id, IntSize(1080, 2400))
            val s = stage.script
            for (t in 0 until s.ticks) stage.sheetAt(t)
            for ((k, t) in listOf(s.firstAct + 30, s.gather + 34, s.peak - 5, s.peak + 1, s.peak + 12, s.ticks - 1).withIndex()) {
                val shown = stage.picture
                stage.paintNow(t)
                assertFalse("lukisan yang tampil tidak ditulisi", shown === stage.picture)
                if (shots != null) {
                    val out = stage.picture.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true)
                    val sheet = stage.sheetAt(t)
                    val c = s.cellAt(t)
                    val cel = Bitmap.createBitmap(sheet.image.asAndroidBitmap(), sheet.cells.x(c), sheet.cells.y(c), sheet.cells.width(c), sheet.cells.height(c))
                    android.graphics.Canvas(out).drawBitmap(cel, (stage.layout.footX + sheet.cells.left(c)).toFloat(), (stage.layout.footY + sheet.cells.top(c)).toFloat(), null)
                    File(shots, "%02d_%d.png".format(id, k)).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
    }
}
