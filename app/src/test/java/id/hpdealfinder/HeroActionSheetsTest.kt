package id.hpdealfinder

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.data.HeroActionSheets
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.AtlasLoader
import id.hpdealfinder.pixelengine.engine.SpriteAnimation
import id.hpdealfinder.ui.components.desktop.DesktopHeroLooks
import id.hpdealfinder.ui.components.HeroSpot
import id.hpdealfinder.ui.components.HeroStageController
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.desktop.BodyPhase
import id.hpdealfinder.ui.components.desktop.HeroStageEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Serangan, spesial, dan ultimate Captain America, Thor, dan Iron Man dari lembar gerakan pemilik repo. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class HeroActionSheetsTest {
    private val heroes = listOf(HeroStageMath.ID_CAPTAIN_AMERICA, HeroStageMath.ID_THOR, HeroStageMath.ID_IRON_MAN)
    private val sheets = heroes.flatMap { id -> HeroActionSheets.of(id).values.map { id to it } }
    private val actions = listOf(AnimType.ATTACK, AnimType.SPECIAL, AnimType.ULTIMATE)

    private fun image(anim: SpriteAnimation): Bitmap {
        val file = RuntimeEnvironment.getApplication().assets.open("atlas/${anim.atlasKey}.png").use { it.readBytes() }
        return BitmapFactory.decodeByteArray(file, 0, file.size, BitmapFactory.Options().apply { inScaled = false })
    }

    private fun Bitmap.frame(anim: SpriteAnimation, col: Int, row: Int): IntArray =
        IntArray(anim.frameWidth * anim.frameHeight).also {
            getPixels(it, 0, anim.frameWidth, col * anim.frameWidth, row * anim.frameHeight, anim.frameWidth, anim.frameHeight)
        }

    @Test
    fun threeHeroesUseTheirOwnSheetsAndTheRestKeepTheAtlas() {
        for (hero in CharacterCatalog.characters) {
            for (type in actions) {
                val own = hero.animations.getValue(type).atlasKey != hero.idle.atlasKey
                assertEquals("${hero.name} $type", hero.id in heroes, own)
            }
            assertEquals(hero.name, hero.idle.atlasKey, hero.animations.getValue(AnimType.MOVEMENT).atlasKey)
        }
        assertEquals(9, sheets.size)
    }

    @Test
    fun everySheetLoadsAndEveryPlayedFrameIsDrawn() {
        val bundle = runBlocking { AtlasLoader.loadAll(RuntimeEnvironment.getApplication(), CharacterCatalog.atlasKeys) }
        assertEquals(emptyList<String>(), bundle.missing)
        assertEquals(emptyList<String>(), AtlasLoader.validate(bundle.atlases, CharacterCatalog.characters))
        for ((id, anim) in sheets) {
            val bitmap = bundle.atlases.getValue(anim.atlasKey).asAndroidBitmap()
            for (f in anim.frames) {
                val solid = bitmap.frame(anim, f.col, f.row).count { it ushr 24 == 255 }
                assertTrue("hero $id ${anim.type} ${f.col},${f.row}: $solid px", solid > 500)
            }
        }
    }

    /** Lembar aslinya berlatar abu-abu (96,104,124); di aplikasi latarnya harus benar-benar bening. */
    @Test
    fun sheetsHaveNoBackgroundLeft() {
        for ((id, anim) in sheets) {
            val bitmap = image(anim)
            val all = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
            assertEquals("hero $id ${anim.type}", 0, all.count { it == 0xFF60687C.toInt() })
            assertTrue("hero $id ${anim.type}", all.count { it ushr 24 == 0 } > all.size / 2)
        }
    }

    /** Pada frame pertama hero masih di lantai: telapaknya tepat di garis pijak, tidak melayang dan tidak tenggelam. */
    @Test
    fun heroesStartWithTheirFeetOnTheGround() {
        for ((id, anim) in sheets) {
            val first = anim.frames.first()
            val px = image(anim).frame(anim, first.col, first.row)
            val lowest = (anim.frameHeight - 1 downTo 0).first { y ->
                (0 until anim.frameWidth).count { x -> px[y * anim.frameWidth + x] ushr 24 == 255 } >= 5
            }
            assertEquals("hero $id ${anim.type}", anim.pivotY - 1, lowest)
        }
    }

    @Test
    fun actionsStayShortAndWindUpBeforeTheHit() {
        for ((id, anim) in sheets) {
            val limit = when (anim.type) {
                AnimType.ATTACK -> 400..850
                AnimType.SPECIAL -> 900..1_400
                else -> 1_400..1_900
            }
            assertTrue("hero $id ${anim.type} ${anim.cycleMs} ms", anim.cycleMs in limit)
            assertTrue("hero $id ${anim.type}", anim.frames.first().holdTicks >= 2)
            assertFalse(anim.loop)
        }
    }

    /** Lembar kedua pemilik repo: Doctor Strange bersila lalu memutar waktu. Semua frame-nya tampil, sesuai urutannya. */
    @Test
    fun doctorStrangeSceneShowsAllEightyFramesInOrder() {
        for (hero in CharacterCatalog.characters) {
            assertEquals(hero.name, hero.id == HeroStageMath.ID_DOCTOR_STRANGE, hero.scene != null)
        }
        val strange = CharacterCatalog.characters[HeroStageMath.ID_DOCTOR_STRANGE - 1]
        val scene = strange.scene!!
        assertEquals((0 until 80).toList(), scene.frames.map { it.row * 6 + it.col })
        assertTrue("${scene.cycleMs} ms", scene.cycleMs in 5_000..7_000)
        assertFalse(scene.loop)
        assertEquals(AnimType.IDLE, scene.nextOnFinish)
        // Ultimate lamanya masih ada.
        assertEquals(strange.idle.atlasKey, strange.animations.getValue(AnimType.ULTIMATE).atlasKey)

        val bundle = runBlocking { AtlasLoader.loadAll(RuntimeEnvironment.getApplication(), CharacterCatalog.atlasKeys) }
        assertEquals(emptyList<String>(), AtlasLoader.validate(bundle.atlases, listOf(strange)))
        val bitmap = image(scene)
        assertEquals(6 * scene.frameWidth, bitmap.width)
        assertEquals(14 * scene.frameHeight, bitmap.height)
        val w = scene.frameWidth
        val h = scene.frameHeight
        for (f in scene.frames) {
            val px = bitmap.frame(scene, f.col, f.row)
            val name = "frame ${f.row * 6 + f.col + 1}"
            assertTrue(name, px.count { it ushr 24 == 255 } > 700)
            // Latar hitamnya hilang: tepi atas dan bawah sel bening, begitu juga keempat sudutnya.
            assertTrue(name, (0 until w).all { px[it] ushr 24 == 0 && px[(h - 1) * w + it] ushr 24 == 0 })
            for (y in listOf(4, h - 8)) for (x in listOf(1, w - 2)) assertEquals("$name $x,$y", 0, px[y * w + x] ushr 24)
        }
    }

    /** Adegannya dimulai tepat di tempat ia melayang (pusat badan yang sama), dan arah hadapnya tidak berubah. */
    @Test
    fun doctorStrangeSceneStartsExactlyWhereHeFloats() {
        val controller = HeroStageController()
        controller.spots[HeroSpot.BAR] = Rect(20f, 1_500f, 780f, 1_620f)
        val engine = HeroStageEngine(controller, heroOfDay = 0, seed = 7).apply {
            size = IntSize(800, 1_700)
            density = 2f
        }
        engine.tick(16f)
        val i = HeroStageMath.ID_DOCTOR_STRANGE - 1
        val pose = engine.poses[i]
        for (left in listOf(false, true)) {
            engine.world.bodies[i].apply {
                halt()
                x = 400f
                facingLeft = left
            }
            engine.pose()
            val moves = pose.moves!!
            val side = if (left) -1 else 1
            val before = listOf(pose.x + side * moves.hoverX * 2, pose.y + (HeroStageEngine.FOOT_Y - 40 - moves.hoverY) * 2, pose.flip)
            assertNull(pose.sheet)
            engine.world.bodies[i].sceneNext = true
            engine.world.act(i, AnimType.ULTIMATE)
            engine.pose()
            assertEquals(HeroActionSheets.sceneOf(HeroStageMath.ID_DOCTOR_STRANGE), pose.sheet)
            assertEquals(before, listOf(pose.x, pose.y, pose.flip))
            assertEquals("potongan sel mulai 6,12", 6 to 12, pose.dx to pose.dy)
            engine.states[i].resetToIdle()
        }
    }

    /** Atlas Thor digambar menghadap kiri, sheet gerak dan sheet aksinya menghadap kanan: di panggung semuanya searah. */
    @Test
    fun heroesFaceTheSameWayWhileWalkingAndActing() {
        val controller = HeroStageController()
        controller.spots[HeroSpot.BAR] = Rect(20f, 1_500f, 780f, 1_620f)
        val engine = HeroStageEngine(controller, heroOfDay = 0, seed = 7).apply {
            size = IntSize(800, 1_700)
            density = 2f
        }
        engine.tick(16f)
        assertTrue(DesktopHeroLooks.of(HeroStageMath.ID_THOR).facesLeft)
        for (id in heroes) for (left in listOf(false, true)) {
            val i = id - 1
            val b = engine.world.bodies[i]
            b.halt()
            b.phase = BodyPhase.STAND
            b.facingLeft = left
            engine.pose()
            assertEquals("diam $id", left, engine.poses[i].flip)
            for (type in actions) {
                engine.world.act(i, type, aim = false)
                engine.pose()
                assertEquals("$id $type", left, engine.poses[i].flip)
                engine.states[i].resetToIdle()
            }
        }
    }

    /** Berganti dari pose diam ke sheet aksi tidak menggeser hero, dan efeknya tidak terpotong tepi jalur bawah. */
    @Test
    fun theStageDrawsTheSheetAtTheHerosFeet() {
        val controller = HeroStageController()
        controller.spots[HeroSpot.BAR] = Rect(20f, 1_500f, 780f, 1_620f)
        val engine = HeroStageEngine(controller, heroOfDay = 0, seed = 7).apply {
            size = IntSize(800, 1_700)
            density = 2f
        }
        engine.tick(16f)
        for (id in heroes) {
            val i = id - 1
            val b = engine.world.bodies[i]
            for (type in actions) {
                b.halt()
                b.phase = BodyPhase.STAND
                b.ledge = engine.world.floor.id
                b.x = 400f
                b.y = engine.world.floor.topAt(400f)
                engine.world.act(i, type)
                engine.pose()
                val pose = engine.poses[i]
                val sheet = HeroActionSheets.of(id).getValue(type)
                assertEquals(sheet, pose.sheet)
                val nudge = DesktopHeroLooks.of(id).actDx * 2
                assertEquals("kaki x $id $type", 400 + nudge, pose.x + (pose.dx + sheet.pivotX) * 2)
                assertEquals("kaki y $id $type", b.y.toInt(), pose.y + (pose.dy + sheet.pivotY) * 2)
                assertFalse("$id $type digambar di jalur bawah", pose.inSky)
                engine.states[i].resetToIdle()
                engine.pose()
                assertNull(engine.poses[i].sheet)
            }
        }
        assertEquals(Offset.Zero, engine.root)
    }
}
