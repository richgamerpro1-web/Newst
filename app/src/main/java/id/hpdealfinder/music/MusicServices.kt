package id.hpdealfinder.music

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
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

/** Satu repository per sumber dan per proses (cache memori dipakai bersama layar & pemutar). */
object MusicServices {
    @Volatile private var repo: MusicRepository? = null
    private val http by lazy { OkHttpMusicHttp() }
    private val radioCatalog by lazy { RadioCatalog(http) }
    private val audiusCatalog by lazy { AudiusCatalog(http) }
    @Volatile private var radioRepo: MusicRepository? = null
    @Volatile private var freeRepo: MusicRepository? = null
    @Volatile private var lyricsRepo: LyricsRepository? = null

    fun repository(context: Context): MusicRepository = repo ?: synchronized(this) {
        repo ?: run {
            val app = context.applicationContext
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

    /** Stasiun radio. Datanya domain publik, jadi boleh disimpan dan tetap tampil saat offline. */
    fun radio(context: Context): MusicRepository = radioRepo ?: synchronized(this) {
        radioRepo ?: MusicRepository(
            catalogs = listOf(radioCatalog),
            cache = MusicCache(File(context.applicationContext.cacheDir, "radio-meta")),
            isOnline = online(context),
            chartTtlMs = RADIO_TTL
        ).also { radioRepo = it }
    }

    /** Lagu penuh gratis (Audius). Syaratnya hanya boleh disimpan selama sesi, jadi cache-nya memori saja. */
    fun free(context: Context): MusicRepository = freeRepo ?: synchronized(this) {
        freeRepo ?: MusicRepository(
            catalogs = listOf(audiusCatalog),
            cache = MusicCache(dir = null),
            isOnline = online(context)
        ).also { freeRepo = it }
    }

    fun lyrics(context: Context): LyricsRepository = lyricsRepo ?: synchronized(this) {
        lyricsRepo ?: LyricsRepository(http, online(context)).also { lyricsRepo = it }
    }

    /** Sumber yang memiliki lagu ini. */
    fun repositoryFor(context: Context, trackId: String): MusicRepository = when (trackId.substringBefore(':')) {
        "rb" -> radio(context)
        "au" -> free(context)
        else -> repository(context)
    }

    private fun online(context: Context): () -> Boolean {
        val connectivity = MusicConnectivity.get(context.applicationContext)
        return { connectivity.checkNow() }
    }

    /** Beri tahu Radio Browser bahwa stasiun didengar. Gagal pun tidak apa-apa. */
    suspend fun reportRadio(stationId: String) {
        try { radioCatalog.reportPlayed(stationId) } catch (e: CancellationException) { throw e } catch (_: Exception) { }
    }

    /** Isi lagi judul lagu Audius di koleksi (di HP hanya tersimpan penunjuknya). */
    suspend fun freeTracks(ids: List<String>): List<Track> =
        try { withContext(Dispatchers.Default) { audiusCatalog.byIds(ids) } } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }

    private const val RADIO_TTL = 12L * 60 * 60 * 1000
}
