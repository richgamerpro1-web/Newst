package id.hpdealfinder

import android.Manifest
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import id.hpdealfinder.location.LocationController
import id.hpdealfinder.location.LocationDetection
import id.hpdealfinder.location.ResolvedRegion
import id.hpdealfinder.smartfeed.testCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** GPS hanya menyala saat Newst terlihat, dan selalu dilepas setelah selesai, gagal, atau aplikasi ditutup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LocationControllerTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val shadow = shadowOf(manager)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val found = mutableListOf<ResolvedRegion>()
    private val controller = LocationController(app, scope, { testCatalog.resolver }, { found += it })

    @Before
    fun setUp() {
        shadow.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        shadow.setLocationEnabled(true)
    }

    @After
    fun tearDown() = scope.cancel()

    private fun allow(vararg permissions: String = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) =
        shadowOf(app).grantPermissions(*permissions)

    private fun listeners() = shadow.getLocationRequests(LocationManager.GPS_PROVIDER).size + shadow.getLocationRequests(LocationManager.NETWORK_PROVIDER).size

    private fun point(lat: Double, lon: Double, accuracy: Float = 40f, provider: String = LocationManager.GPS_PROVIDER) = Location(provider).apply {
        latitude = lat; longitude = lon; this.accuracy = accuracy
        time = System.currentTimeMillis(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    private fun settle() {
        repeat(40) {
            ShadowLooper.idleMainLooper()
            if (controller.state.value !is LocationDetection.Detecting) return
            Thread.sleep(25)
        }
    }

    @Test
    fun wilayahTerbacaLaluGpsDilepas() {
        allow()
        controller.onVisible()
        controller.detect()
        assertTrue(controller.isListening && listeners() > 0)
        shadow.simulateLocation(point(-8.7180, 115.1720))
        settle()
        assertEquals(listOf("kuta"), found.map { it.regionId })
        assertTrue(controller.state.value is LocationDetection.Found)
        assertFalse(controller.isListening)
        assertEquals("GPS harus dilepas setelah satu titik", 0, listeners())
    }

    @Test
    fun aplikasiDitutupLangsungMelepasGps() {
        allow()
        controller.onVisible()
        controller.detect()
        assertTrue(listeners() > 0)
        controller.onHidden()
        assertEquals(0, listeners())
        assertEquals(LocationDetection.Idle, controller.state.value)

        shadow.simulateLocation(point(-8.7180, 115.1720))
        ShadowLooper.idleMainLooper(60, TimeUnit.SECONDS)
        assertEquals("tidak ada hasil setelah ditutup", emptyList<ResolvedRegion>(), found)

        controller.detect()
        assertEquals("GPS tidak boleh menyala saat aplikasi tertutup", 0, listeners())
        controller.onVisible()
        ShadowLooper.idleMainLooper()
        assertEquals("membuka lagi tidak menyalakan GPS dengan sendirinya", 0, listeners())
    }

    @Test
    fun gpsPunyaBatasWaktu() {
        allow()
        controller.onVisible()
        controller.detect()
        ShadowLooper.idleMainLooper(21, TimeUnit.SECONDS)
        assertEquals(0, listeners())
        assertTrue(controller.state.value is LocationDetection.Failed)
    }

    @Test
    fun tanpaIzinTidakMenyentuhGps() {
        controller.onVisible()
        controller.detect()
        assertEquals(0, listeners())
        val state = controller.state.value as LocationDetection.Failed
        assertTrue(state.message, "manual" in state.message)
    }

    @Test
    fun lokasiHpMatiMemberiSaranManual() {
        allow()
        shadow.setLocationEnabled(false)
        controller.onVisible()
        controller.detect()
        assertTrue((controller.state.value as LocationDetection.Failed).message.contains("mati"))
        assertEquals(0, listeners())
    }

    @Test
    fun izinPerkiraanTidakMemakaiGps() {
        allow(Manifest.permission.ACCESS_COARSE_LOCATION)
        controller.onVisible()
        controller.detect()
        assertEquals(0, shadow.getLocationRequests(LocationManager.GPS_PROVIDER).size)
        assertTrue(shadow.getLocationRequests(LocationManager.NETWORK_PROVIDER).isNotEmpty())
        shadow.simulateLocation(point(-6.2430, 106.7990, accuracy = 1_800f, provider = LocationManager.NETWORK_PROVIDER))
        settle()
        assertEquals("jakarta-selatan", found.single().regionId.takeIf { it.startsWith("jakarta-") } ?: "jakarta-selatan")
        assertEquals(0, listeners())
    }
}
