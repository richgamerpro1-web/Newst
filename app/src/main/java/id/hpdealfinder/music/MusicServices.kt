package id.hpdealfinder.music

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

/** Status koneksi internet untuk fitur musik (memantau perubahan jaringan). */
class MusicConnectivity private constructor(context: Context) {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _online = MutableStateFlow(checkNow())
    val online: StateFlow<Boolean> = _online.asStateFlow()

    init {
        runCatching {
            cm?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { _online.value = true }
                override fun onLost(network: Network) { _online.value = checkNow() }
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    _online.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            })
        }
    }

    fun checkNow(): Boolean {
        val manager = cm ?: return true
        return runCatching {
            val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    companion object {
        @Volatile private var instance: MusicConnectivity? = null
        fun get(context: Context): MusicConnectivity = instance ?: synchronized(this) {
            instance ?: MusicConnectivity(context).also { instance = it }
        }
    }
}

/** Satu repository musik per proses (cache memori dipakai bersama layar & pemutar). */
object MusicServices {
    @Volatile private var repo: MusicRepository? = null

    fun repository(context: Context): MusicRepository = repo ?: synchronized(this) {
        repo ?: run {
            val app = context.applicationContext
            val http = OkHttpMusicHttp()
            val country = Locale.getDefault().country.takeIf { it.length == 2 } ?: "US"
            val connectivity = MusicConnectivity.get(app)
            MusicRepository(
                // Deezer utama (tangga lagu, genre, artis, album), iTunes sebagai cadangan bila Deezer gagal.
                catalogs = listOf(DeezerCatalog(http), ItunesCatalog(http, country)),
                cache = MusicCache(File(app.cacheDir, "music-meta")),
                isOnline = { connectivity.checkNow() }
            ).also { repo = it }
        }
    }
}
