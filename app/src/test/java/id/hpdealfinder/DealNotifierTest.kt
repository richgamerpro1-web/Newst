package id.hpdealfinder

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import id.hpdealfinder.data.local.ActivityDatabase
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.ContentStateEntity
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.UserPrefs
import id.hpdealfinder.data.local.toEntity
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.location.LocationMode
import id.hpdealfinder.location.RegionOrigin
import id.hpdealfinder.location.ResolvedRegion
import id.hpdealfinder.location.SavedLocation
import id.hpdealfinder.notify.DealNotifier
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.notify.PromoNotifier
import id.hpdealfinder.smartfeed.DAY
import id.hpdealfinder.smartfeed.HOUR
import id.hpdealfinder.smartfeed.NOW
import id.hpdealfinder.smartfeed.promo
import id.hpdealfinder.smartfeed.testCatalog
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Pemeriksaan latar: memakai wilayah tersimpan tanpa GPS, tidak berulang, dan jujur soal asal wilayahnya. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DealNotifierTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val promos = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
    private val activity = Room.inMemoryDatabaseBuilder(app, ActivityDatabase::class.java).allowMainThreadQueries().build()
    private val sent = mutableListOf<Pair<List<String>, ActiveRegion>>()
    private var canSend = true

    private val notifier = DealNotifier(promos.promoDao(), activity.dao(), { testCatalog }, { emptyList() }) { items, region ->
        if (canSend) sent += items.map { it.id } to region
        canSend
    }

    /** Terakhir terdeteksi di Kuta dua hari lalu, lalu Newst ditutup. */
    private val prefs = UserPrefs(
        location = SavedLocation(mode = LocationMode.AUTO).withDetected(ResolvedRegion("kuta", "Kuta"), NOW - 2 * DAY),
        notifications = NotificationPrefs()
    )

    @After
    fun tearDown() {
        promos.close()
        activity.close()
    }

    private fun store(vararg items: PromoItem) = runBlocking { promos.promoDao().upsertAll(items.map { it.toEntity() }) }

    private fun verified(id: String, region: String, ageHours: Long = 1) =
        promo(id, text = "Diskon sepatu", regions = listOf(region), ageHours = ageHours).copy(verification = VerificationStatus.VERIFIED)

    @Test
    fun mengabarkanPromoWilayahTerakhirSekaliSaja() = runBlocking {
        store(verified("kuta", "kuta"), verified("jakarta", "jakarta-pusat"), promo("belum", regions = listOf("kuta"), text = "Diskon"))
        assertEquals(1, notifier.run(prefs, NOW))
        val (ids, region) = sent.single()
        assertEquals(listOf("kuta"), ids)
        assertEquals("aplikasi tertutup tidak boleh mengaku tahu posisi sekarang", RegionOrigin.LAST_KNOWN, region.origin)

        assertEquals("tidak berulang", 0, notifier.run(prefs, NOW + 5 * HOUR))
        store(verified("kuta2", "kuta", ageHours = -4))
        assertEquals(1, notifier.run(prefs, NOW + 5 * HOUR))
        assertEquals(listOf("kuta2"), sent.last().first)
    }

    @Test
    fun yangTidakTerkirimTidakDicatatTerkirim() = runBlocking {
        store(verified("kuta", "kuta"))
        canSend = false
        assertEquals(0, notifier.run(prefs, NOW))
        canSend = true
        assertEquals("setelah izin diberikan, promonya masih bisa dikabarkan", 1, notifier.run(prefs, NOW + HOUR))
    }

    @Test
    fun matiJamTenangDanTersembunyiDihormati() = runBlocking {
        store(verified("kuta", "kuta"))
        assertEquals(0, notifier.run(prefs.copy(notifyNewPromos = false), NOW))
        assertEquals(0, notifier.run(prefs, NOW + 14 * HOUR)) // 00.00 WIB
        activity.dao().upsertStates(listOf(ContentStateEntity("kuta", hidden = true, updatedAtMillis = NOW)))
        assertEquals(0, notifier.run(prefs, NOW))
        assertEquals(emptyList<Any>(), sent)
    }

    @Test
    fun isiNotifikasiMenyebutLokasiTerakhir() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val region = ActiveRegion.of(prefs.location, testCatalog.regions, detectedThisSession = false)
        assertTrue(PromoNotifier.notifyNewPromos(app, listOf(verified("kuta", "kuta")), region))
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(manager).allNotifications.single()
        assertEquals("Lokasi terakhir: Kuta & Legian", notification.extras.getCharSequence("android.subText").toString())
    }

    @Test
    fun tanpaIzinNotifikasiTidakDipaksakan() {
        shadowOf(app).denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(PromoNotifier.notifyNewPromos(app, listOf(verified("kuta", "kuta")), ActiveRegion()))
    }
}
