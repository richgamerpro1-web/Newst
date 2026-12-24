package id.newst

import id.newst.data.EffortLevel
import id.newst.data.KategoriPromo
import id.newst.data.StockStatus
import id.newst.data.ai.OfflineDigest
import id.newst.data.local.PromoItem
import id.newst.ui.intro.IntroMath
import id.newst.ui.swipe.DeckFilter
import id.newst.ui.swipe.SwipeDecision
import id.newst.ui.swipe.SwipeDeckMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SwipeIntroDigestTest {
    private val now = 1_797_700_000_000L

    private fun item(id: String, title: String, kategori: KategoriPromo = KategoriPromo.PROMO, ageDays: Long = 1, likes: Int = 10) = PromoItem(
        id = id, namaEvent = title, freeItem = "Belum disebutkan", ringkasan = "", syaratKlaim = emptyList(),
        namaMall = "Grand Indonesia", kotaLokasi = "Jakarta", kategori = kategori, effortLevel = EffortLevel.GRATIS_MURNI,
        tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "", statusStok = StockStatus.TERSEDIA,
        sourceLinks = emptyList(), tags = emptyList(), likeCount = likes, authorHandle = "@promo",
        eventTimestampMillis = now - ageDays * 86_400_000L, isInFeed = true, isSaved = false, savedAtMillis = null,
        expiresAtMillis = now + 2 * 86_400_000L, updatedAtMillis = now
    )

    @Test
    fun swipeDecisionUsesDistanceOrFlingVelocity() {
        val w = 1000f
        assertEquals(SwipeDecision.RETURN, SwipeDeckMath.decide(100f, 0f, w))
        assertEquals(SwipeDecision.SAVE, SwipeDeckMath.decide(400f, 0f, w))
        assertEquals(SwipeDecision.SKIP, SwipeDeckMath.decide(-400f, 0f, w))
        assertEquals(SwipeDecision.SAVE, SwipeDeckMath.decide(60f, 2_500f, w))    // dilempar cepat
        assertEquals(SwipeDecision.SKIP, SwipeDeckMath.decide(-60f, -2_500f, w))
        assertEquals(SwipeDecision.RETURN, SwipeDeckMath.decide(0f, 0f, 0f))
    }

    @Test
    fun cardTiltsIn3dAndStackRisesSmoothly() {
        val w = 1000f
        assertEquals(-SwipeDeckMath.MAX_ROTATION_Y, SwipeDeckMath.rotationY(5_000f, w), 0.001f)
        assertEquals(0f, SwipeDeckMath.rotationY(0f, w), 0.001f)
        assertTrue(SwipeDeckMath.rotationZ(200f, w) > 0f)
        // Kartu belakang naik ke posisi kartu atas saat swipe selesai.
        assertEquals(0.93f, SwipeDeckMath.stackScale(1, 0f), 0.001f)
        assertEquals(1f, SwipeDeckMath.stackScale(1, 1f), 0.001f)
        assertEquals(0f, SwipeDeckMath.stackOffsetDp(1, 1f), 0.001f)
        assertEquals(0f, SwipeDeckMath.stackTiltX(1, 1f), 0.001f)
        assertEquals("sudah terang saat menjadi kartu atas", 0f, SwipeDeckMath.stackDim(1, 1f), 0.001f)
    }

    /** Saat gilirannya tiba, tiap kartu belakang sudah persis di tempat kartu di depannya: tidak ada loncatan. */
    @Test
    fun everyCardInTheStackTakesTheNextPlaceWithoutAJump() {
        for (depth in 2..SwipeDeckMath.VISIBLE_STACK) for (side in listOf(-1f, 1f)) {
            assertEquals(SwipeDeckMath.stackScale(depth - 1, 0f), SwipeDeckMath.stackScale(depth, side), 0.001f)
            assertEquals(SwipeDeckMath.stackOffsetDp(depth - 1, 0f), SwipeDeckMath.stackOffsetDp(depth, side), 0.001f)
            assertEquals(SwipeDeckMath.stackTiltX(depth - 1, 0f), SwipeDeckMath.stackTiltX(depth, side), 0.001f)
            assertEquals(SwipeDeckMath.stackDim(depth - 1, 0f), SwipeDeckMath.stackDim(depth, side), 0.001f)
            assertEquals(1f, SwipeDeckMath.stackAlpha(depth, side), 0.001f)
        }
        assertEquals("kartu paling belakang muncul dari bening", 0f, SwipeDeckMath.stackAlpha(SwipeDeckMath.VISIBLE_STACK, 0f), 0f)
    }

    /** Kartu yang dilepas berangkat dengan kecepatan jari, tidak pernah mundur, dan sampai tepat di tujuannya. */
    @Test
    fun aReleasedCardLeavesAtTheSpeedOfTheFinger() {
        val distance = 1_200f
        for (velocity in listOf(0f, 800f, 2_000f, 5_000f, 9_000f)) {
            val ms = SwipeDeckMath.exitMs(distance, velocity)
            val start = SwipeDeckMath.startSlope(distance, velocity, ms)
            fun x(t: Float) = distance * SwipeDeckMath.carry(t / ms, start, 1.7f)
            assertEquals("kecepatan awal pada $velocity px/detik", velocity, x(1f) * 1000f, 40f + velocity * 0.03f)
            assertTrue("tidak mundur", (0 until ms).all { x(it + 1f) >= x(it.toFloat()) })
            assertEquals(distance, x(ms.toFloat()), 0.01f)
        }
        assertEquals("ke kiri sama lamanya", SwipeDeckMath.exitMs(distance, 5_000f), SwipeDeckMath.exitMs(-distance, -5_000f))
    }

    @Test
    fun aCardHeldAtTheBottomSwingsTheOtherWay() {
        assertEquals(1f, SwipeDeckMath.gripAt(0.2f), 0f)
        assertEquals(-0.7f, SwipeDeckMath.gripAt(1f), 0.001f)
        assertTrue(SwipeDeckMath.rotationZ(300f, 1000f, SwipeDeckMath.gripAt(0.95f)) < 0f)
        val steps = (0..100).map { SwipeDeckMath.gripAt(it / 100f) }
        assertTrue("tidak ada loncatan", steps.zipWithNext().all { (a, b) -> a >= b && a - b < 0.08f })
    }

    @Test
    fun foodPromosAreDetectedAndFiltered() {
        val kopi = item("1", "Gratis Es Kopi Susu di Janji Jiwa")
        val burger = item("2", "Buy 1 Get 1 Burger")
        val gadget = item("3", "Diskon headphone")
        val teknik = item("4", "Workshop fotografi kafetaria", KategoriPromo.EVENT) // "kafe" di dalam kata lain tidak dihitung
        assertTrue(SwipeDeckMath.isFoodPromo(kopi))
        assertTrue(SwipeDeckMath.isFoodPromo(burger))
        assertFalse(SwipeDeckMath.isFoodPromo(gadget))
        assertFalse(SwipeDeckMath.isFoodPromo(teknik))
        assertEquals(listOf(kopi, burger), SwipeDeckMath.filter(listOf(kopi, burger, gadget, teknik), DeckFilter.FOOD))
        assertEquals(listOf(teknik), SwipeDeckMath.filter(listOf(kopi, teknik), DeckFilter.EVENT))
        assertEquals("☕", SwipeDeckMath.themeEmoji(kopi))
        assertEquals("🍔", SwipeDeckMath.themeEmoji(burger))
    }

    @Test
    fun burstParticlesFlyOutThenFade() {
        val start = SwipeDeckMath.burstParticle(3, 12, 0f, 100f)
        val end = SwipeDeckMath.burstParticle(3, 12, 1f, 100f)
        assertEquals(0f, abs(start[0]) + abs(start[1]), 0.001f)
        assertTrue(abs(end[0]) + abs(end[1]) > 40f)
        assertEquals(0f, end[3], 0.001f)
    }

    @Test
    fun introTimelinePlaysEveryFrameRevealsAppAndEnds() {
        val frames = (0L..IntroMath.TOTAL_MS).map { IntroMath.frameAt(it) }
        assertEquals(0, frames.first())
        assertEquals(IntroMath.FRAMES - 1, frames.last())
        assertTrue("tidak ada gambar yang terlewat atau mundur", frames.zipWithNext().all { (x, y) -> y - x in 0..1 })
        assertTrue("pose akhir tampil sebelum tersingkap", IntroMath.frameAt(IntroMath.REVEAL_MS - 300) == IntroMath.FRAMES - 1)
        assertTrue(IntroMath.letterProgress(0, 11, 2_700) > IntroMath.letterProgress(10, 11, 2_700))
        assertEquals(1f, IntroMath.letterProgress(10, 11, IntroMath.REVEAL_MS), 0.001f)
        assertEquals(0f, IntroMath.revealRadius(IntroMath.REVEAL_MS, 400f, 800f), 0.001f)
        assertTrue(IntroMath.revealRadius(IntroMath.TOTAL_MS, 400f, 800f) >= 447f) // setengah diagonal 894
        assertFalse(IntroMath.isFinished(1_000, reducedMotion = false))
        assertTrue(IntroMath.isFinished(IntroMath.TOTAL_MS, reducedMotion = false))
        assertTrue(IntroMath.isFinished(IntroMath.REDUCED_MOTION_MS, reducedMotion = true))
    }

    @Test
    fun introStageCoversEveryScreenAndKeepsHeroesVisible() {
        val screens = listOf(720f to 1280f, 1080f to 2400f, 1440f to 3120f, 1080f to 2520f, 1812f to 2176f, 1600f to 2560f, 2400f to 1080f)
        for ((w, h) in screens) {
            val p = IntroMath.place(w, h)
            assertTrue("$w x $h: panggung menutup layar", p.stageLeft <= 0 && p.stageLeft + p.stageWidth >= w)
            assertTrue("$w x $h: panggung menutup tinggi", p.top <= 1 && p.top + p.stageHeight >= h - 1)
            assertTrue("$w x $h: baris hero 48..432 terlihat", p.top + 48 * p.scale >= -1 && p.top + 432 * p.scale <= h + 1)
            assertTrue("$w x $h: sisi hero 8..208 terlihat", p.left + 8 * p.scale >= 0 && p.left + 208 * p.scale <= w)
        }
        assertEquals(5f, IntroMath.place(1080f, 2400f).scale, 0.001f)
    }

    @Test
    fun offlineDigestSummarizes30DaysWithoutPretendingToBeGenerativeAi() {
        val items = listOf(
            item("1", "Gratis Es Kopi Susu", KategoriPromo.FREEBIES, ageDays = 2, likes = 300),
            item("2", "Event Natal Mall", KategoriPromo.EVENT, ageDays = 10, likes = 20),
            item("3", "Promo lama", KategoriPromo.PROMO, ageDays = 45, likes = 999)
        )
        assertTrue(OfflineDigest.isLast30DaysRequest(OfflineDigest.LAST30_PROMPT))
        val digest = OfflineDigest.last30Days(items, emptyList(), now)
        assertTrue(digest.contains("Total 2 postingan"))
        assertTrue(digest.contains("Gratis Es Kopi Susu"))
        assertFalse(digest.contains("Promo lama"))           // di luar 30 hari
        assertTrue(digest.contains("AI Offline"))
        val chat = item("4", "Curhat hari ini", KategoriPromo.SOSIAL, ageDays = 1, likes = 50_000).copy(cachedSection = "SOSIAL")
        val withChat = OfflineDigest.last30Days(items + chat, emptyList(), now)
        assertTrue("tetap dihitung", withChat.contains("Total 3 postingan"))
        assertFalse("tetapi bukan sorotan, seviral apa pun", withChat.contains("Curhat hari ini"))
        // Satu akun cukup sekali; katalog memuat promo banyak toko, jadi semuanya boleh.
        val oneAccount = (1..3).map { item("akun$it", "Dari akun yang sama $it", KategoriPromo.PROMO, ageDays = 1, likes = 400).copy(authorHandle = "@satu", sourceChannel = "PUBLIC") }
        val catalog = (1..2).map { item("kat$it", "Dari katalog $it", KategoriPromo.PROMO, ageDays = 1, likes = 0).copy(authorHandle = "@katalog", sourceChannel = "CATALOG") }
        val spread = OfflineDigest.last30Days(oneAccount + catalog, emptyList(), now)
        assertEquals(1, Regex("Dari akun yang sama").findAll(spread).count())
        assertEquals(2, Regex("Dari katalog").findAll(spread).count())
        val counts = OfflineDigest.last30Days(items, emptyList(), now, countsOnly = true)
        assertTrue(counts.contains("Total 2 postingan") && !counts.contains("Gratis Es Kopi Susu"))
        val search = OfflineDigest.answer("ada kopi gratis?", items, emptyList(), now)
        assertTrue(search.lines().first().contains("cocok"))
        assertTrue(search.contains("Gratis Es Kopi Susu"))
        assertTrue(OfflineDigest.answer("sepatu lari", items, emptyList(), now).startsWith("Tidak ada postingan"))
    }
}
