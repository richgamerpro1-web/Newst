package id.hpdealfinder

import androidx.room.Room
import id.hpdealfinder.data.FeedPicker
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.toEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Batas umur di database sama dengan yang dipakai [FeedPicker]; kalau berbeda, promo hilang sendiri setelah disimpan. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PromoDaoTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
    private val dao = db.promoDao()

    private val today = MallHuntConstants.currentWibDateIso(TUESDAY_NOON)
    private val weekAgo = TUESDAY_NOON - MallHuntConstants.FEED_MAX_AGE_MILLIS
    private val longAgo = TUESDAY_NOON - FeedPicker.VALID_MAX_AGE_MILLIS

    private val cards: List<PromoItem> = listOf(
        card("baru", "Promo A", ageHours = 2),
        card("lama_berlaku", "Promo B", ends = "2026-12-31", ageHours = 20 * 24),
        card("lama_hari_terakhir", "Promo C", ends = "2026-12-22", ageHours = 9 * 24),
        card("lama_lewat", "Promo D", ends = "2026-12-21", ageHours = 9 * 24),
        card("lama_tanpa_tanggal", "Promo E", ageHours = 9 * 24),
        card("terlalu_lama", "Promo F", ends = "2026-12-31", ageHours = 46 * 24)
    )

    @After
    fun close() = db.close()

    @Test
    fun databaseKeepsExactlyWhatThePickerKeeps() = runBlocking {
        dao.upsertAll(cards.map { it.toEntity() })
        val expected = cards.filter { FeedPicker.isCurrent(it, TUESDAY_NOON) }.map { it.id }.toSet()
        assertEquals(setOf("baru", "lama_berlaku", "lama_hari_terakhir"), expected)
        assertEquals(expected, dao.observeActiveFeed(weekAgo, longAgo, today).first().map { it.id }.toSet())

        // Yang dibuang saat bersih-bersih tepat sisanya.
        assertEquals(cards.size - expected.size, dao.expireOldFeedItems(weekAgo, longAgo, today))
        assertEquals(expected, dao.observeActiveFeed(0L, 0L, today).first().map { it.id }.toSet())
    }
}
