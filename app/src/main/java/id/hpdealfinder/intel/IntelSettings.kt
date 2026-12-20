package id.hpdealfinder.intel

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.intelPrefs by preferencesDataStore(name = "intel_prefs")

enum class TranslationMode(val label: String, val description: String) {
    AUTO("Otomatis", "Judul & ringkasan diterjemahkan di latar belakang"),
    ON_DEMAND("Saat dibuka", "Diterjemahkan hanya saat Anda membuka berita"),
    OFF("Mati", "Selalu tampilkan bahasa asli");

    companion object {
        fun fromName(name: String?): TranslationMode = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

data class IntelSettings(
    val autoSyncOnOpen: Boolean = true,
    val backgroundSync: Boolean = true,
    val wifiOnly: Boolean = false,
    val intervalHours: Int = 3,
    val loadImages: Boolean = true,
    val dataSaver: Boolean = false,
    val maxCacheMb: Int = 60,
    val autoCleanup: Boolean = true,
    val retentionDays: Int = 14,
    val translationMode: TranslationMode = TranslationMode.AUTO,
    /** Model terjemahan (~30 MB per bahasa) hanya diunduh lewat Wi-Fi. */
    val modelDownloadWifiOnly: Boolean = true,
    val dedupThreshold: Float = 0.6f,
    val githubToken: String = "",
    val redditClientId: String = "",
    val redditDeviceId: String = ""
) {
    /** Mode hemat data mematikan gambar, memaksa Wi-Fi untuk model, dan memperjarang sinkronisasi. */
    val effectiveLoadImages: Boolean get() = loadImages && !dataSaver
    val effectiveModelWifiOnly: Boolean get() = modelDownloadWifiOnly || dataSaver
    val effectiveIntervalHours: Int get() = if (dataSaver) intervalHours.coerceAtLeast(6) else intervalHours.coerceAtLeast(1)
    val effectiveWifiOnly: Boolean get() = wifiOnly || dataSaver

    /** Perkiraan jumlah artikel yang muat di batas cache (≈2 KB per artikel termasuk terjemahan). */
    val maxArticles: Int get() = (maxCacheMb.coerceIn(10, 2_000) * 1024 * 6 / 10) / 2
    val imageCacheBytes: Long get() = maxCacheMb.coerceIn(10, 2_000).toLong() * 1024L * 1024L * 4L / 10L
}

class IntelSettingsRepository(private val context: Context) {

    private object Keys {
        val AUTO_SYNC_ON_OPEN = booleanPreferencesKey("auto_sync_on_open")
        val BACKGROUND_SYNC = booleanPreferencesKey("background_sync")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val INTERVAL_HOURS = intPreferencesKey("interval_hours")
        val LOAD_IMAGES = booleanPreferencesKey("load_images")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val MAX_CACHE_MB = intPreferencesKey("max_cache_mb")
        val AUTO_CLEANUP = booleanPreferencesKey("auto_cleanup")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val TRANSLATION_MODE = stringPreferencesKey("translation_mode")
        val MODEL_WIFI_ONLY = booleanPreferencesKey("model_wifi_only")
        val DEDUP_THRESHOLD = floatPreferencesKey("dedup_threshold")
        val GITHUB_TOKEN = stringPreferencesKey("github_token")
        val REDDIT_CLIENT_ID = stringPreferencesKey("reddit_client_id")
        val REDDIT_DEVICE_ID = stringPreferencesKey("reddit_device_id")
    }

    val settings: Flow<IntelSettings> = context.intelPrefs.data.map { it.toSettings() }

    suspend fun snapshot(): IntelSettings {
        val current = settings.first()
        if (current.redditDeviceId.isNotBlank()) return current
        // ID perangkat acak untuk OAuth Reddit "installed client" (bukan data pribadi).
        val deviceId = UUID.randomUUID().toString().replace("-", "").take(30)
        context.intelPrefs.edit { it[Keys.REDDIT_DEVICE_ID] = deviceId }
        return current.copy(redditDeviceId = deviceId)
    }

    suspend fun update(transform: (IntelSettings) -> IntelSettings) {
        context.intelPrefs.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[Keys.AUTO_SYNC_ON_OPEN] = next.autoSyncOnOpen
            prefs[Keys.BACKGROUND_SYNC] = next.backgroundSync
            prefs[Keys.WIFI_ONLY] = next.wifiOnly
            prefs[Keys.INTERVAL_HOURS] = next.intervalHours.coerceIn(1, 24)
            prefs[Keys.LOAD_IMAGES] = next.loadImages
            prefs[Keys.DATA_SAVER] = next.dataSaver
            prefs[Keys.MAX_CACHE_MB] = next.maxCacheMb.coerceIn(10, 2_000)
            prefs[Keys.AUTO_CLEANUP] = next.autoCleanup
            prefs[Keys.RETENTION_DAYS] = next.retentionDays.coerceIn(1, 365)
            prefs[Keys.TRANSLATION_MODE] = next.translationMode.name
            prefs[Keys.MODEL_WIFI_ONLY] = next.modelDownloadWifiOnly
            prefs[Keys.DEDUP_THRESHOLD] = next.dedupThreshold.coerceIn(0.3f, 0.95f)
            prefs[Keys.GITHUB_TOKEN] = next.githubToken.trim()
            prefs[Keys.REDDIT_CLIENT_ID] = next.redditClientId.trim()
        }
    }

    private fun Preferences.toSettings() = IntelSettings(
        autoSyncOnOpen = this[Keys.AUTO_SYNC_ON_OPEN] ?: true,
        backgroundSync = this[Keys.BACKGROUND_SYNC] ?: true,
        wifiOnly = this[Keys.WIFI_ONLY] ?: false,
        intervalHours = this[Keys.INTERVAL_HOURS] ?: 3,
        loadImages = this[Keys.LOAD_IMAGES] ?: true,
        dataSaver = this[Keys.DATA_SAVER] ?: false,
        maxCacheMb = this[Keys.MAX_CACHE_MB] ?: 60,
        autoCleanup = this[Keys.AUTO_CLEANUP] ?: true,
        retentionDays = this[Keys.RETENTION_DAYS] ?: 14,
        translationMode = TranslationMode.fromName(this[Keys.TRANSLATION_MODE]),
        modelDownloadWifiOnly = this[Keys.MODEL_WIFI_ONLY] ?: true,
        dedupThreshold = this[Keys.DEDUP_THRESHOLD] ?: 0.6f,
        githubToken = this[Keys.GITHUB_TOKEN].orEmpty(),
        redditClientId = this[Keys.REDDIT_CLIENT_ID].orEmpty(),
        redditDeviceId = this[Keys.REDDIT_DEVICE_ID].orEmpty()
    )
}
