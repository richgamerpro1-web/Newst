package id.hpdealfinder

import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.notify.NotificationPolicy
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.notify.SentNotification
import id.hpdealfinder.smartfeed.ContentClassifier
import id.hpdealfinder.smartfeed.DAY
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.smartfeed.HOUR
import id.hpdealfinder.smartfeed.LocationRadius
import id.hpdealfinder.smartfeed.LocationScope
import id.hpdealfinder.smartfeed.NOW
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import id.hpdealfinder.smartfeed.news
import id.hpdealfinder.smartfeed.promo
import id.hpdealfinder.smartfeed.testCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Promo mana yang boleh jadi notifikasi: jenisnya, wilayahnya, jam tenang, dan batas harian. */
class NotificationPolicyTest {
    private val all = NotificationPrefs(verifiedOnly = false)

    private fun select(
        items: List<PromoItem>,
        prefs: NotificationPrefs = all,
        region: String = "",
        muted: Set<FeedCategory> = emptySet(),
        hidden: Set<String> = emptySet(),
        history: List<SentNotification> = emptyList(),
        now: Long = NOW
    ) = NotificationPolicy.select(
        items, { ContentClassifier.classify(it) }, prefs,
        LocationScope(testCatalog.regions, testCatalog.malls, region, null, SmartFeedPrefs(radius = LocationRadius.KM_10)),
        muted, hidden, history, now
    ).map { it.id }

    private fun verified(id: String, text: String = "Diskon sepatu", regions: List<String> = emptyList(), end: String = "Tidak disebutkan") =
        promo(id, text = text, regions = regions, end = end).copy(verification = VerificationStatus.VERIFIED)

    @Test
    fun hanyaWilayahTerpilihDanBelumBerakhir() {
        val jakarta = verified("jkt", regions = listOf("jakarta-pusat"))
        val bandung = verified("bdg", regions = listOf("bandung"))
        val unknown = verified("tanpa")
        val soldOut = verified("habis", regions = listOf("jakarta-pusat")).copy(statusStok = StockStatus.HABIS)
        val expired = verified("lewat", regions = listOf("jakarta-pusat"), end = "2026-12-23")
        val items = listOf(jakarta, bandung, unknown, soldOut, expired)
        assertEquals(listOf("jkt"), select(items, region = "jakarta"))
        assertEquals("tanpa wilayah, semua yang masih berlaku", setOf("jkt", "bdg", "tanpa"), select(items).toSet())
    }

    @Test
    fun bawaannyaHanyaPromoTerverifikasi() {
        val items = listOf(verified("resmi"), promo("biasa", text = "Diskon sepatu"))
        assertEquals(listOf("resmi"), select(items, NotificationPrefs()))
        assertEquals(listOf("resmi", "biasa"), select(items))
    }

    @Test
    fun tiapJenisBisaDimatikan() {
        val food = verified("makan", "Diskon nasi goreng")
        val giveaway = promo("undian", text = "Giveaway jaket, follow dan tag teman", section = "GRATISAN").copy(verification = VerificationStatus.VERIFIED)
        val flash = verified("kilat", "Flash sale kulkas")
        val items = listOf(food, giveaway, flash)
        assertEquals(items.map { it.id }.toSet(), select(items).toSet())
        val foodOnly = all.copy(shopping = false, freebies = false, giveaways = false, mall = false, flashSales = false)
        assertEquals(listOf("makan"), select(items, foodOnly))
        assertFalse("makan" in select(items, all.copy(food = false, shopping = false)))
        assertEquals("kategori yang dibisukan ikut diam", listOf("undian", "kilat").toSet(), select(items, muted = setOf(FeedCategory.FOOD)).toSet())
        assertEquals(emptyList<String>(), select(listOf(news("n"))))
        assertEquals(listOf("n"), select(listOf(news("n")), all.copy(news = true)))
        val headline = promo("judul", text = "Diskon tiket konser", channel = NewsFeed.CHANNEL)
        assertEquals("judul berita bukan promo", emptyList<String>(), select(listOf(headline)))
        assertEquals(listOf("judul"), select(listOf(headline), all.copy(news = true)))
    }

    @Test
    fun jamTenangMelewatiTengahMalam() {
        val night = NOW + 13 * HOUR // 23.00 WIB
        val early = NOW + 20 * HOUR // 06.00 WIB
        val morning = NOW + 21 * HOUR // 07.00 WIB
        val item = listOf(verified("a").copy(eventTimestampMillis = night))
        assertEquals(emptyList<String>(), select(item, now = night))
        assertEquals(emptyList<String>(), select(item, now = early))
        assertEquals(listOf("a"), select(item, now = morning))
        assertEquals(listOf("a"), select(item, all.copy(quietHours = false), now = night))
    }

    @Test
    fun tidakBerulangDanTidakMembanjiri() {
        val item = verified("a")
        val sentLongAgo = SentNotification(NotificationPolicy.keyOf(item), NOW - 5 * DAY)
        assertEquals("promo yang sama tidak dikirim lagi", emptyList<String>(), select(listOf(item), history = listOf(sentLongAgo)))

        val justSent = SentNotification("baru:lain", NOW - 10 * 60_000)
        assertEquals("jeda minimum", emptyList<String>(), select(listOf(item), history = listOf(justSent)))
        val twoToday = listOf(SentNotification("baru:x", NOW - 9 * HOUR), SentNotification("baru:y", NOW - 7 * HOUR))
        assertEquals(listOf("a"), select(listOf(item), all.copy(maxPerDay = 4), history = twoToday))
        assertEquals("batas harian", emptyList<String>(), select(listOf(item), all.copy(maxPerDay = 2), history = twoToday))
        // Lima promo dalam satu notifikasi dihitung satu.
        val oneBatch = List(5) { SentNotification("baru:b$it", NOW - 9 * HOUR) }
        assertEquals(listOf("a"), select(listOf(item), all.copy(maxPerDay = 2), history = oneBatch))
    }

    @Test
    fun yangLamaDisimpanAtauDisembunyikanDilewati() {
        val old = verified("lama").copy(eventTimestampMillis = NOW - 3 * DAY)
        val saved = verified("simpan").copy(isSaved = true)
        assertEquals(emptyList<String>(), select(listOf(old, saved, verified("sembunyi")), hidden = setOf("sembunyi")))
    }

    @Test
    fun yangTerverifikasiDanLokalDidahulukan() {
        val items = listOf(
            promo("biasa", text = "Diskon sepatu", regions = listOf("kuta"), ageHours = 0),
            verified("nasional", regions = listOf("nasional")), verified("lokal", regions = listOf("kuta"))
        )
        assertEquals(listOf("lokal", "nasional", "biasa"), select(items, region = "kuta"))
        assertTrue(select(items, region = "kuta").size == 3)
    }
}
