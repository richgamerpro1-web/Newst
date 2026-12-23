package id.hpdealfinder

import id.hpdealfinder.data.FeedCandidate
import id.hpdealfinder.data.FeedPicker
import id.hpdealfinder.data.InstantClassifier
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.search.PromoSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dari semua yang diambil, mana yang tampil dan urutannya. */
class FeedPickerTest {

    private val router = FreeAiRouter(clock = { TUESDAY_NOON })

    private fun candidate(text: String, daysAgo: Int = 0, hoursAgo: Int = 1, author: String = "@akun", channel: String = "PUBLIC"): FeedCandidate {
        val raw = post(text, author = author, postedAt = TUESDAY_NOON - daysAgo * DAY - hoursAgo * HOUR, channel = channel).let { it.copy(postUrl = linkOf(it.postId, author)) }
        val local = InstantClassifier.classify(raw)
        return FeedCandidate(raw, local, router.extractOfflineInstant(raw, local))
    }

    private fun pick(vararg all: FeedCandidate, query: String? = null) =
        FeedPicker.pick(all.toList(), query?.let(PromoSearch::parse), TUESDAY_NOON).map { it.post.text }

    @Test
    fun aLongRunningPromoStaysUntilItsWrittenEnd() {
        val dated = "Diskon 30% semua sepatu lari, berlaku sampai 31 Desember 2026"
        val undated = "Diskon 25% semua tas ransel di gerai kami, yuk mampir"
        val ended = "Diskon 40% semua jaket, berlaku sampai 20 Desember 2026"
        assertEquals(listOf(dated), pick(candidate(dated, daysAgo = 20), candidate(undated, daysAgo = 8), candidate(ended, daysAgo = 10)))
        assertEquals(listOf(undated), pick(candidate(undated, daysAgo = 6), candidate(ended, daysAgo = 3)))
        assertTrue("pengumuman yang terlalu lama tidak dipercaya lagi", pick(candidate(dated, daysAgo = 46)).isEmpty())

        val card = candidate(dated, daysAgo = 20).item
        assertEquals("masih tampil sampai tanggal 31 berakhir", 10, FeedPicker.remainingDays(card, TUESDAY_NOON))
        assertTrue(FeedPicker.isCurrent(card, TUESDAY_NOON + 9 * DAY))
        assertFalse(FeedPicker.isCurrent(card, TUESDAY_NOON + 10 * DAY))
    }

    @Test
    fun chatterAndForeignPostsNeverFillTheFeed() {
        val offer = "Beli 1 gratis 1 semua kopi susu, khusus hari ini di gerai Bandung"
        assertEquals(
            listOf(offer),
            pick(
                candidate(offer),
                candidate("Besok Senin kopi apa yang promo?", hoursAgo = 0),
                candidate("Christmas sale up to 50% off, starts at PHP 499 only this week in all branches", hoursAgo = 0)
            )
        )
        val answer = "ChatGPT kini tersedia dengan fitur baru untuk semua pengguna gratis, caranya buka menu pengaturan"
        assertEquals("jawaban bot untuk orang lain bukan berita", listOf(answer), pick(candidate(answer), candidate("$answer lalu masuk lagi", hoursAgo = 0, author = "@meta.ai")))
        val mine = "Halo semua, apa kabar hari ini?"
        assertEquals("postingan dari akun pengguna sendiri selalu tampil", listOf(mine), pick(candidate(mine, channel = "MY_PROFILE")))
    }

    @Test
    fun searchWithFewResultsAddsRelatedTipsButNeverQuestions() {
        val offer = "Promo matcha latte 15rb hari ini di semua gerai"
        val tip = "Matcha latte paling enak menurutku tetap yang di dekat stasiun, creamy banget"
        val question = "Matcha latte yang enak di mana ya kak?"
        assertEquals(setOf(offer, tip), pick(candidate(question), candidate(tip), candidate(offer), query = "matcha").toSet())

        val plenty = (1..3).map { candidate("Promo matcha latte 1${it}rb hari ini di gerai nomor $it", hoursAgo = it, author = "@gerai$it") }
        assertFalse("sudah cukup banyak penawaran", tip in pick(*plenty.toTypedArray(), candidate(tip), query = "matcha"))
    }

    @Test
    fun bestMatchComesFirstThenTheNewest() {
        val bazaar = "Bazaar akhir tahun hari ini, masuk gratis mulai jam 10.00\nAda stan kopi juga"
        val old = "Promo kopi 10rb untuk semua ukuran, khusus hari ini"
        val fresh = "Promo kopi 12rb untuk semua ukuran, khusus hari ini"
        val all = arrayOf(candidate(bazaar, hoursAgo = 0, author = "@a"), candidate(old, hoursAgo = 9, author = "@b"), candidate(fresh, hoursAgo = 2, author = "@c"))
        assertEquals(listOf(fresh, old, bazaar), pick(*all, query = "promo kopi"))
        assertEquals("tanpa pencarian: yang terbaru dulu", listOf(bazaar, fresh, old), pick(*all))
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
    }
}
