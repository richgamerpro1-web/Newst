package id.hpdealfinder.smartfeed

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import id.hpdealfinder.discovery.CatalogUpdater
import id.hpdealfinder.discovery.CatalogUpdater.Fetched
import id.hpdealfinder.discovery.CatalogUpdater.Outcome
import id.hpdealfinder.discovery.SmartCatalog
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogUpdaterTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val asked = mutableListOf<Pair<String, String?>>()
    private var changes = mapOf<String, String>()
    private var offline = false

    private fun bundled(name: String) = File("src/main/assets/smartfeed/$name").readText()

    private fun update(at: Long, installId: Long = SmartCatalog.installId(context)): Outcome = runBlocking {
        CatalogUpdater(context, installId) { name, etag ->
            asked += name to etag
            if (offline) throw IOException("tidak ada jaringan")
            val text = changes[name] ?: bundled(name)
            val tag = "\"${text.hashCode()}\""
            if (etag == tag) Fetched(null, etag) else Fetched(text, tag)
        }.updateIfDue(at)
    }

    private val withNewMall
        get() = bundled("malls.json").replaceFirst(
            Regex("\"malls\"\\s*:\\s*\\["), "\"malls\": [{\"id\":\"mall-baru\",\"name\":\"Mall Baru\",\"regionId\":\"kuta\",\"lat\":-8.7178,\"lon\":115.1690},"
        )

    @Before
    @After
    fun reset() {
        SmartCatalog.updateDir(context).deleteRecursively()
        SmartCatalog.invalidate()
    }

    @Test
    fun newMallsArriveWithoutAnAppRelease() {
        changes = mapOf("malls.json" to withNewMall)
        assertNull(SmartCatalog.get(context).malls["mall-baru"])
        assertEquals(Outcome.UPDATED, update(NOW))
        assertNotNull("dipakai pada pembacaan berikutnya", SmartCatalog.get(context).malls["mall-baru"])

        assertEquals("sehari sekali saja", Outcome.NOT_DUE, update(NOW + 23 * HOUR))
        asked.clear()
        assertEquals(Outcome.UNCHANGED, update(NOW + 25 * HOUR))
        assertTrue("berkas yang sama tidak diunduh ulang", asked.isNotEmpty() && asked.all { it.second != null })
    }

    @Test
    fun wrongDataIsRejectedAndTheOldCatalogStays() {
        val unknownRegion = bundled("regions.json").replace("\"kuta\"", "\"kuta-lama\"")
        val newerFormat = bundled("ranking.json").replaceFirst(Regex("\"version\"\\s*:\\s*1"), "\"version\": 2")
        // Denpasar yang diaku sebagai Badung.
        val wrongPlace = withNewMall.replace("-8.7178,\"lon\":115.1690", "-8.6705,\"lon\":115.2126")
        val cases = listOf("malls.json" to wrongPlace, "regions.json" to unknownRegion, "ranking.json" to newerFormat, "malls.json" to "{\"version\":1,\"malls\":[]}")
        cases.forEachIndexed { i, (name, text) ->
            changes = mapOf(name to text)
            assertEquals("$i $name", Outcome.REJECTED, update(NOW + i * 2 * DAY))
            assertEquals(testCatalog.malls.malls.size, SmartCatalog.get(context).malls.malls.size)
        }
        changes = mapOf("malls.json" to "<html>404</html>")
        assertEquals(Outcome.FAILED, update(NOW + 20 * DAY))
        assertNotNull(SmartCatalog.get(context).malls["beachwalk"])
    }

    @Test
    fun offlineKeepsWorkingAndIsRetriedLater() {
        offline = true
        assertEquals(Outcome.FAILED, update(NOW))
        assertNotNull(SmartCatalog.get(context).malls["beachwalk"])
        assertEquals("tidak mencoba terus-menerus", Outcome.NOT_DUE, update(NOW + HOUR))
        offline = false
        assertEquals(Outcome.UPDATED, update(NOW + 4 * HOUR))
    }

    @Test
    fun anAppUpdateDropsTheOldDownload() {
        changes = mapOf("malls.json" to withNewMall)
        assertEquals(Outcome.UPDATED, update(NOW, installId = 77L))
        assertNull("unduhan milik APK lain tidak dipakai", SmartCatalog.get(context).malls["mall-baru"])
        assertEquals("APK ini memeriksa lagi dari awal", Outcome.UPDATED, update(NOW + 1))
        assertNotNull(SmartCatalog.get(context).malls["mall-baru"])
    }
}
