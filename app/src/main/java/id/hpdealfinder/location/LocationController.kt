package id.hpdealfinder.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface LocationDetection {
    data object Idle : LocationDetection
    data object Detecting : LocationDetection
    data class Found(val region: ResolvedRegion) : LocationDetection
    data class Failed(val message: String) : LocationDetection
}

/**
 * Membaca wilayah SATU KALI selama Newst dibuka, lalu melepas GPS. Hanya bekerja di antara [onVisible] (onStart) dan
 * [onHidden] (onStop). Tidak ada layanan latar, tidak ada izin lokasi latar, tidak ada pembacaan berkala.
 */
class LocationController(
    context: Context,
    private val scope: CoroutineScope,
    private val resolver: suspend () -> RegionResolver,
    private val onResolved: suspend (ResolvedRegion) -> Unit
) {
    private val app = context.applicationContext
    private val manager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager?

    private val _state = MutableStateFlow<LocationDetection>(LocationDetection.Idle)
    val state: StateFlow<LocationDetection> = _state.asStateFlow()

    private var listener: LocationListener? = null
    private var timeoutJob: Job? = null
    private var resolveJob: Job? = null
    private var best: Location? = null
    private var isVisible = false

    /** GPS sedang dinyalakan oleh Newst. */
    val isListening: Boolean get() = listener != null

    fun hasPermission(): Boolean = granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION)

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(app, permission) == PackageManager.PERMISSION_GRANTED

    fun onVisible() {
        isVisible = true
    }

    /** Lepas GPS saat itu juga dan tolak deteksi baru sampai [onVisible] dipanggil lagi. */
    fun onHidden() {
        isVisible = false
        cancel()
    }

    /** Mulai satu kali deteksi, dari main thread. Tidak melakukan apa-apa bila aplikasi sedang tidak terlihat. */
    @SuppressLint("MissingPermission") // Dicek oleh hasPermission().
    fun detect() {
        if (!isVisible || listener != null) return
        val lm = manager ?: return fail("HP ini tidak punya layanan lokasi. Pilih wilayah secara manual.")
        when {
            !hasPermission() -> return fail("Izin lokasi belum diberikan. Kamu tetap bisa memilih wilayah secara manual.")
            !LocationManagerCompat.isLocationEnabled(lm) -> return fail("Lokasi HP sedang mati. Nyalakan dulu, atau pilih wilayah secara manual.")
        }
        resolveJob?.cancel()
        best = null
        _state.value = LocationDetection.Detecting

        val providers = PROVIDERS.filter { provider ->
            runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false) && canUse(provider)
        }
        // Titik yang baru saja dibaca sistem cukup untuk tingkat wilayah: GPS tidak perlu dinyalakan.
        providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .filter { ageMillis(it) <= FRESH_ENOUGH_MS && isGoodEnough(it) }
            .minByOrNull(::ageMillis)
            ?.let { return accept(it) }

        if (providers.isEmpty()) return fail("Tidak ada penyedia lokasi yang aktif. Pilih wilayah secara manual.")

        val callback = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val current = best
                if (current == null || location.accuracy < current.accuracy) best = location
                if (isGoodEnough(location)) accept(location) else if (current == null) finishAfter(GRACE_MS)
            }

            // Wajib ada di Android 9 ke bawah: tanpa ini sistem melempar AbstractMethodError.
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        listener = callback
        val started = providers.count { provider ->
            runCatching { lm.requestLocationUpdates(provider, 0L, 0f, callback, Looper.getMainLooper()) }
                .onFailure { Log.w(TAG, "Penyedia $provider tidak bisa dipakai: ${it.message}") }
                .isSuccess
        }
        if (started == 0) return fail("Lokasi belum bisa dibaca. Pilih wilayah secara manual.")

        finishAfter(TIMEOUT_MS)
    }

    /** GPS tidak pernah menyala lebih lama dari ini, walau lokasinya tidak kunjung terbaca. */
    private fun finishAfter(millis: Long) {
        timeoutJob?.cancel()
        timeoutJob = scope.launch(Dispatchers.Main.immediate) {
            delay(millis)
            val location = best
            if (location != null) accept(location) else fail("Lokasi belum terbaca. Coba lagi di tempat terbuka, atau pilih manual.")
        }
    }

    /** Lepas GPS dan batalkan deteksi yang sedang berjalan. Aman dipanggil berkali-kali. */
    fun cancel() {
        release()
        resolveJob?.cancel()
        resolveJob = null
        best = null
        if (_state.value is LocationDetection.Detecting) _state.value = LocationDetection.Idle
    }

    private fun release() {
        listener?.let { active -> runCatching { manager?.removeUpdates(active) } }
        listener = null
        timeoutJob?.cancel()
        timeoutJob = null
    }

    private fun accept(location: Location) {
        val lat = location.latitude
        val lon = location.longitude
        val accuracy = location.accuracy
        release()
        best = null
        resolveJob = scope.launch(Dispatchers.Main.immediate) {
            val region = withContext(Dispatchers.Default) { resolver().resolve(lat, lon, accuracy) }
            if (region == null) {
                fail("Lokasimu di luar wilayah yang dikenal Newst. Pilih wilayah secara manual.")
            } else {
                onResolved(region)
                _state.value = LocationDetection.Found(region)
            }
        }
    }

    private fun fail(message: String) {
        release()
        _state.value = LocationDetection.Failed(message)
    }

    /** Dengan izin "perkiraan", akurasinya memang tidak akan membaik, jadi titik pertama langsung dipakai. */
    private fun isGoodEnough(location: Location) =
        location.accuracy <= GOOD_ACCURACY_M || !granted(Manifest.permission.ACCESS_FINE_LOCATION)

    /** Izin "perkiraan" saja tidak boleh membaca GPS di Android 11 ke bawah. */
    private fun canUse(provider: String) =
        provider != LocationManager.GPS_PROVIDER || granted(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun ageMillis(location: Location): Long =
        (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L

    private companion object {
        const val TAG = "LocationController"
        const val TIMEOUT_MS = 20_000L

        /** Setelah titik pertama, tunggu sebentar saja untuk yang lebih akurat. */
        const val GRACE_MS = 6_000L
        const val FRESH_ENOUGH_MS = 3 * 60_000L

        /** Cukup untuk membedakan kecamatan; tidak perlu menunggu GPS sampai akurat beberapa meter. */
        const val GOOD_ACCURACY_M = 500f
        val PROVIDERS = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
    }
}
