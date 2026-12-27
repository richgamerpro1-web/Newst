package id.newst

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActOrder
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroWorld
import id.newst.ui.components.desktop.DesktopMode
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroActSheets
import id.newst.ui.components.desktop.MindCards
import id.newst.ui.components.desktop.WebHang
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

/** Doctor Strange memegang kepala Spider-Man: keduanya selalu bersama, tepat berhadapan, dan berhenti bersama. */
class HeroMindTest : HeroWorldTestBase() {
    private val strange = idx(HeroStageMath.ID_DOCTOR_STRANGE)
    private val spider = idx(HeroStageMath.ID_SPIDER_MAN)
    private val mind = HeroActData.of(HeroStageMath.ID_DOCTOR_STRANGE).getValue(ActKind.MIND)
    private val held = HeroActData.of(HeroStageMath.ID_SPIDER_MAN).getValue(ActKind.HELD)

    private fun DesktopHeroWorld.ask() {
        assertTrue("keduanya bebas", runUntil(30_000) { duet == null && ready(strange) && ready(spider) } >= 0)
        perform(strange, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.MIND))
        assertEquals(HeroStageMath.MIND_DUET, duet)
    }
    private fun DesktopHeroWorld.together() = kind(strange) == ActKind.MIND && kind(spider) == ActKind.HELD

    /** Tidak pernah sendirian: yang satu tidak memainkan bagiannya tanpa yang lain di gambar yang sama. */
    private fun DesktopHeroWorld.checkPair() {
        assertEquals("selalu berdua", kind(strange) == ActKind.MIND, kind(spider) == ActKind.HELD)
        if (!together()) return
        val (a, b) = bodies[strange] to bodies[spider]
        assertEquals("gambar yang sama", a.actAge, b.actAge)
        assertEquals("tangannya tepat di kepalanya", 2f * HeroStageMath.MIND_DUET.gap * u, abs(a.x - b.x), 0f)
        assertEquals("di lantai yang sama", a.y, b.y, 0f)
        assertEquals("berhadapan", b.x < a.x, a.facingLeft)
        assertEquals("berhadapan", !a.facingLeft, b.facingLeft)
        val middle = (a.x + b.x) / 2f
        assertTrue("kartunya muat di layar: ${middle / u}", middle - MindCards.REACH * u >= 0f && middle + MindCards.REACH * u <= w)
        assertEquals("Spider-Man paling depan", listOf(strange, spider), drawOrder().takeLast(2))
    }

    @Test
    fun theyMeetExactlyAndPlayFrameByFrameTogether() {
        for (seed in 1..12) {
            val world = world(seed = seed)
            world.run(1_000 + seed * 700)
            var said = false
            world.ask()
            assertTrue("mulai ($seed)", world.runUntil(16_000) { world.checkPair(); world.together() } > 0)
            assertEquals(0, world.bodies[strange].actFrame)
            val ms = world.runUntil(40_000) {
                world.checkPair()
                if (world.speaker == strange) {
                    said = true
                    assertEquals(HeroStageMath.STRONGEST_LINE, world.saying)
                    assertTrue("baru bicara sesudah melihat semuanya", !MindCards.visible(world.bodies[strange].actAge))
                }
                !world.together()
            }
            assertTrue("ia mengatakannya ($seed)", said)
            assertEquals("lamanya ($seed)", mind.ticks * 1000f / 30f, ms.toFloat(), 120f)
            for (i in listOf(strange, spider)) assertNull(world.kind(i))
        }
    }

    @Test
    fun draggingOneOntoTheOtherStartsIt() {
        for ((first, second) in listOf(spider to strange, strange to spider)) {
            val world = world().apply { mode = DesktopMode.REST }
            world.run(3_000)
            for (i in world.roster) if (!world.bodies[i].flyer) world.stand(i, dp(50f)) // yang dituju harus yang terdekat
            world.stand(second, dp(190f))
            assertTrue(world.pickUp(first))
            // Jari mengikuti yang dituju; Spider-Man tergantung di bawah jari, jadi jarinya lebih tinggi.
            world.run(2_500) {
                val b = world.bodies[second]
                val foot = if (b.aloft) b.y + 24f * u else b.y
                world.dragTo(b.x, foot - (if (first == strange) 24f else WebHang.LENGTH + 39f) * u)
            }
            world.release(0f, 0f)
            assertTrue("${world.name(first)} ke ${world.name(second)}", world.runUntil(16_000) { world.checkPair(); world.together() } > 0)
        }
    }

    /** Salah satunya pergi di tengah adegan: yang lain berhenti saat itu juga, tidak memegang (atau dipegang) udara. */
    @Test
    fun whenOneIsTakenAwayTheOtherStops() {
        for (gone in listOf(strange, spider)) {
            val world = world().apply { mode = DesktopMode.REST }
            world.run(2_000)
            world.ask()
            assertTrue(world.runUntil(16_000) { world.together() } > 0)
            world.run(5_000)
            assertTrue(world.together())
            assertTrue(world.pickUp(gone))
            world.run(33)
            for (i in listOf(strange, spider)) assertNull(world.name(i), world.kind(i))
            val stays = strange + spider - gone
            assertEquals(BodyPhase.STAND, world.bodies[stays].phase)
            world.release(0f, 0f)
            world.run(6_000) { world.checkPair() }
        }
        // Diangkat selagi mereka baru saling mendekat: tidak ada yang bermain sendiri.
        val world = world().apply { mode = DesktopMode.REST }
        world.run(2_000)
        world.ask()
        world.run(500)
        world.pickUp(spider)
        world.run(12_000) { world.checkPair() }
        assertNull(world.duet)
    }

    /** Ditap di tengah adegan: sisanya dipercepat, dan tetap berdua sampai habis. */
    @Test
    fun tappingEitherOneHurriesBoth() {
        for (i in listOf(strange, spider)) {
            val world = world().apply { mode = DesktopMode.REST }
            world.run(2_000)
            world.ask()
            assertTrue(world.runUntil(16_000) { world.together() } > 0)
            world.run(3_000)
            world.tapped(i, HeroStageMath.TapMove.QUICK)
            val ms = world.runUntil(20_000) { world.checkPair(); !world.together() }
            assertTrue("dipercepat: $ms ms", ms in 1..8_000)
            assertTrue("lalu melakukan yang diminta", world.runUntil(3_000) { world.bodies[i].let { it.act != null || it.moving } } >= 0)
        }
    }

    /** Dengan sendirinya: adegan ini mendapat gilirannya di antara adegan Doctor Strange yang lain. */
    @Test
    fun itTakesItsTurnAmongTheOtherShows() {
        fun shows(seed: Int, ms: Int): List<ActKind> {
            val world = world(seed = seed)
            val shows = mutableListOf<ActKind>()
            var last: ActKind? = null
            world.run(ms) {
                world.checkPair()
                val now = world.kind(strange)?.takeIf { it.isShow }
                if (now != null && last == null) shows += now
                last = now
            }
            return shows
        }
        assertEquals(listOf(ActKind.SCENE, ActKind.MIND, ActKind.GATE, ActKind.CLOAK), shows(7, 1_100_000).take(4))
        // Spider-Man yang sedang sibuk ditunggu sebentar, jadi gilirannya jarang terlewat.
        val second = (1..10).map { shows(it, 380_000).getOrNull(1) }
        assertTrue("$second", second.count { it == ActKind.MIND } >= 8 && null !in second)
    }

    /** Spider-Man tidak dipilih di toolbar, atau gambarnya belum bisa dimuat: Doctor Strange tidak menunggu selamanya. */
    @Test
    fun strangeDoesNotWaitForeverForSpiderMan() {
        val world = world()
        world.library = id.newst.ui.components.desktop.ActLibrary {
            if (it.kind == ActKind.HELD) id.newst.ui.components.desktop.ActState.MISSING else id.newst.ui.components.desktop.ActState.READY
        }
        world.run(2_000)
        world.ask()
        world.run(20_000) { world.checkPair() }
        assertFalse(world.together())
        assertNull(world.duet?.takeIf { it.touching })
        assertTrue("ia bermain lagi", world.runUntil(330_000) { world.kind(strange) != null } >= 0)
    }

    // ------------------------------------------------------------------ kartu

    /** Keluar satu per satu, mengitari mereka, lalu pecah satu per satu sampai tinggal yang terakhir. */
    @Test
    fun theCardsComeOutCircleAndBreakOneByOne() {
        assertEquals(mind.ticks, held.ticks)
        val talks = mind.marks.single { it.talks }.frame
        assertTrue("semua kartu kembali sebelum ia bicara", MindCards.CLOSES < talks)
        assertTrue(MindCards.at(MindCards.OPENS - 1).isEmpty() && MindCards.at(MindCards.CLOSES).isEmpty())
        val whole = (0 until mind.ticks).map { t -> MindCards.at(t).filter { it.broken == 0 }.map { it.clip }.toSet() }
        val all = (0 until MindCards.COUNT).toSet()
        assertTrue("semuanya bersama selama ${whole.count { it == all }} tick", whole.count { it == all } >= 180)
        val falls = whole.zipWithNext().filter { (a, b) -> b.size < a.size }
        assertTrue("pecah satu per satu", falls.dropLast(1).all { (a, b) -> a.size - b.size == 1 })
        assertEquals("yang tersisa kenangan terakhir", setOf(MindCards.COUNT - 1), falls[falls.size - 2].second)
        for (t in 0 until mind.ticks) for (c in MindCards.at(t)) {
            val far = abs(c.x - HeroStageMath.MIND_DUET.gap) + c.width / 2f + 1f
            assertTrue("kartu ${c.clip} di tick $t: $far", c.broken > 0 || far <= MindCards.REACH)
            assertTrue("kartu ${c.clip} tidak menembus lantai di tick $t", c.y + c.height / 2f <= 4f)
        }
        // Berputar mulus: tidak ada kartu yang melompat dari satu tick ke tick berikutnya.
        for (t in 1 until mind.ticks) {
            val before = MindCards.at(t - 1).associateBy { it.clip }
            for (c in MindCards.at(t)) before[c.clip]?.let {
                val step = hypot(c.x - it.x, c.y - it.y)
                assertTrue("kartu ${c.clip} bergeser $step px di tick $t", step < 14f)
            }
        }
    }
}

/** Cuplikan di kartunya: lengkap, tidak dibuat piksel, dan hemat memori. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class HeroMindFilmTest {
    @Test
    fun everyClipIsThereAndMoves() {
        val act = HeroActData.of(HeroStageMath.ID_DOCTOR_STRANGE).getValue(ActKind.MIND)
        val sheet = runBlocking { HeroActSheets.load(RuntimeEnvironment.getApplication(), act) } ?: error("gagal dimuat")
        val film = sheet.film
        assertNotNull(film)
        assertEquals(MindCards.COUNT, film!!.clips.size)
        assertTrue("memori ${film.bytes + act.bytes}", film.bytes < 15_000_000 && film.bytes + act.bytes < 22_000_000)
        for ((n, clip) in film.clips.withIndex()) {
            val image = clip.image.asAndroidBitmap()
            assertEquals("babak $n", Bitmap.Config.RGB_565, image.config)
            assertEquals("babak $n: 3 banding 2", clip.width * 2, clip.height * 3)
            val shown = (0 until 200).map { clip.source(it) }.toSet()
            assertEquals("babak $n: semua gambarnya diputar", clip.frames.toSet().size, shown.size)
            val hashes = shown.map { at ->
                assertTrue("babak $n di dalam lembarnya", at.x + clip.width <= image.width && at.y + clip.height <= image.height)
                IntArray(clip.width * clip.height).also { image.getPixels(it, 0, clip.width, at.x, at.y, clip.width, clip.height) }.contentHashCode()
            }
            assertTrue("babak $n bergerak", hashes.toSet().size >= shown.size * 9 / 10)
        }
    }
}
