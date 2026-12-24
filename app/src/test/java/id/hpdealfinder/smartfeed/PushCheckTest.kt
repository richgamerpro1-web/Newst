package id.hpdealfinder.smartfeed

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import id.hpdealfinder.notify.PushCheck
import id.hpdealfinder.worker.PromoSyncWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PushCheckTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private class FakeChannel(var works: Boolean = true) : PushCheck.Channel {
        val calls = mutableListOf<String>()
        override fun subscribe(onDone: (Boolean) -> Unit) { calls += "+"; onDone(works) }
        override fun unsubscribe(onDone: (Boolean) -> Unit) { calls += "-"; onDone(works) }
    }

    @Test
    fun subscribesOnlyWhileTheUserWantsNotifications() {
        val channel = FakeChannel()
        PushCheck.sync(context, wanted = false, channel)
        assertEquals("tidak ada token sebelum diizinkan", emptyList<String>(), channel.calls)
        repeat(3) { PushCheck.sync(context, wanted = true, channel) }
        assertEquals("sekali saja, bukan setiap aplikasi dibuka", listOf("+"), channel.calls)
        repeat(2) { PushCheck.sync(context, wanted = false, channel) }
        assertEquals(listOf("+", "-"), channel.calls)
    }

    @Test
    fun aFailedSubscriptionIsTriedAgain() {
        val channel = FakeChannel(works = false)
        PushCheck.sync(context, wanted = true, channel)
        channel.works = true
        repeat(2) { PushCheck.sync(context, wanted = true, channel) }
        assertEquals(listOf("+", "+"), channel.calls)
    }

    @Test
    fun nothingHappensWithoutFirebaseSetup() {
        PushCheck.sync(context, wanted = true, channel = null)
        assertFalse(context.getSharedPreferences("push", Context.MODE_PRIVATE).contains("berlangganan"))
    }

    @Test
    fun onlyTheCheckMessageStartsOneBackgroundCheck() {
        assertTrue(PushCheck.isCheckRequest(mapOf("type" to "cek_promo")))
        assertFalse("isi pesan lain diabaikan", PushCheck.isCheckRequest(mapOf("title" to "Diskon 90%", "url" to "https://contoh")))

        // Di HP dilakukan otomatis oleh androidx.startup.
        runCatching { WorkManager.initialize(context, Configuration.Builder().build()) }
        repeat(3) { PromoSyncWorker.checkOfficialSoon(context) }
        val queued = WorkManager.getInstance(context).getWorkInfosForUniqueWork(PromoSyncWorker.PUSH_WORK_NAME).get()
        assertEquals("beberapa pesan beruntun = satu pemeriksaan", 1, queued.size)
        assertEquals(WorkInfo.State.ENQUEUED, queued.single().state)
    }

    /** Manifest akhir (termasuk milik pustaka) tidak meminta lokasi latar dan tidak menjalankan layanan lokasi. */
    @Test
    fun theFinalManifestHasNoBackgroundLocation() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_META_DATA)
        val permissions = info.requestedPermissions.orEmpty().toList()
        assertFalse("$permissions", permissions.any { it.endsWith("ACCESS_BACKGROUND_LOCATION") || it.endsWith("FOREGROUND_SERVICE_LOCATION") })
        assertFalse(info.services.orEmpty().any { "ocation" in it.name && it.name.startsWith("id.hpdealfinder") })
        assertFalse("token push tidak dibuat otomatis", info.applicationInfo!!.metaData.getBoolean("firebase_messaging_auto_init_enabled", true))
    }
}
