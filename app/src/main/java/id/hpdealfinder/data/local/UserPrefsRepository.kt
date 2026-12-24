package id.hpdealfinder.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.FreeAiConfig
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiGuardStore
import id.hpdealfinder.data.ai.LocalModelOption
import id.hpdealfinder.data.scraper.ScraperConfig
import id.hpdealfinder.location.SavedLocation
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import id.hpdealfinder.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val Context.mallHuntPrefs by preferencesDataStore(name = "mallhunt_prefs")

private const val LEGACY_HANDLES_V1 =
    "giladiskon, katalogpromosi, grandindonesia, centralparkmall, aeonmall_bsdcity, kotakasablanka, senayancity"
private const val LEGACY_HANDLES_V2 =
    "katalogpromosi, kotakasablanka, pondokindahmall.id, tunjungan_plaza, sociolla, chatimeindo, fore.coffee, kopikenangan.id, guardian_id, watsonsindo, minisoindo"
private const val LEGACY_HANDLES_V3 =
    "katalogpromosi, uniqloindonesia, jktfoodbang, kotakasablanka, gandariacity, mallofindonesia, tunjungan_plaza, pondokindahmall.id, eventjakarta, chatimeindo, fore.coffee, kopikenangan.id, sociolla, guardian_id, watsonsindo, minisoindo, alfamart"

private const val LEGACY_HANDLES_V4 =
    "katalogpromosi, uniqloindonesia, jktfoodbang, kotakasablanka, gandariacity, mallofindonesia, tunjungan_plaza, pondokindahmall.id, eventjakarta, chatimeindo, fore.coffee, kopikenangan.id, sociolla, guardian_id, watsonsindo, minisoindo, alfamart, folkative, openai, google"
private val LEGACY_HANDLES = setOf(LEGACY_HANDLES_V1, LEGACY_HANDLES_V2, LEGACY_HANDLES_V3, LEGACY_HANDLES_V4)

/** Hanya akun yang masih rutin memposting promo atau pengumuman (dicek 22 Desember 2026). */
const val DEFAULT_THREADS_HANDLES_CSV =
    "katalogpromosi, uniqloindonesia, alfamart, indomaret, mcdonaldsid, kfcindonesia, kotakasablanka, gandariacity, mallofindonesia, tunjungan_plaza, pondokindahmall.id, centralparkmall, aeonmallbsdcity, chatimeindo, fore.coffee, kopikenangan.id, jcoindonesia, cgv.id, sociolla, minisoindo, hypermart_id, gojekindonesia, grabid, openai, google"

@Serializable
data class ThreadsAccountProfile(
    val id: String,
    val handle: String,
    val displayName: String = "",
    val cookieHeader: String = "",
    val addedAtMillis: Long = System.currentTimeMillis()
)

private val prefsJson = Json { ignoreUnknownKeys = true }

data class UserPrefs(
    val selectedCity: String = "Semua Kota",
    val lastSyncWibDate: String = "",
    val lastSyncMillis: Long = 0L,
    val hideSoldOut: Boolean = false,
    val localModelId: String = LocalModelOption.MULTILINGUAL_E5.id,
    val preferredAiProvider: AiProviderId = AiProviderId.AUTO,
    val monitoredHandlesCsv: String = DEFAULT_THREADS_HANDLES_CSV,
    val liveRefreshSeconds: Int = 30,
    val periodicSyncEnabled: Boolean = true,
    val periodicIntervalHours: Int = 1,
    val mallSortMode: SortMode = SortMode.RECOMMENDED,
    val promoSortMode: SortMode = SortMode.RECOMMENDED,
    val gratisanSortMode: SortMode = SortMode.RECOMMENDED,
    val aiSortMode: SortMode = SortMode.NEWEST,
    val threadsAccounts: List<ThreadsAccountProfile> = emptyList(),
    val activeAccountId: String? = null,
    val liquidGlassEnabled: Boolean = true,
    val reduceTransparency: Boolean = false,
    val autoLiteMode: Boolean = true,
    val glassDiffusion: Float = 0.5f,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    /** Token Threads Graph API resmi (opsional, izin threads_keyword_search). */
    val threadsApiToken: String = "",
    /** URL scraper bridge milik sendiri (opsional), harus https://. */
    val scraperBridgeUrl: String = "",
    val notifyNewPromos: Boolean = true,
    val notifyExpiringSaved: Boolean = true,
    /** Pengunci "AI cloud gratis saja": penyedia yang dinonaktifkan otomatis, konfirmasi Spark, jatah harian. */
    val freeAiGuard: FreeAiGuardState = FreeAiGuardState(),
    /** Urutan untuk For You, Berita, dan Belanja. */
    val forYouSortMode: SortMode = SortMode.RECOMMENDED,
    val smartFeed: SmartFeedPrefs = SmartFeedPrefs(),
    val notifications: NotificationPrefs = NotificationPrefs(),
    val location: SavedLocation = SavedLocation()
) {
    val activeAccount: ThreadsAccountProfile?
        get() = threadsAccounts.firstOrNull { it.id == activeAccountId }
            ?: threadsAccounts.firstOrNull()

    fun sortModeForSection(section: String): SortMode = when (section) {
        "MALL" -> mallSortMode
        "PROMO" -> promoSortMode
        "GRATISAN" -> gratisanSortMode
        "AI" -> aiSortMode
        "FOR_YOU" -> forYouSortMode
        else -> mallSortMode
    }

    fun toFreeAiConfig(): FreeAiConfig = FreeAiConfig(
        preferredProvider = preferredAiProvider
    )

    fun toScraperConfig(): ScraperConfig {
        val personalHandle = activeAccount?.handle?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }
        val baseHandles = monitoredHandlesCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val mergedHandles = if (personalHandle != null) {
            (listOf(personalHandle) + baseHandles).distinct()
        } else {
            baseHandles
        }
        return ScraperConfig(
            monitoredHandles = mergedHandles,
            externalScraperBridgeUrl = scraperBridgeUrl.trim(),
            officialThreadsToken = threadsApiToken.trim(),
            activeAccountHandle = personalHandle,
            activeCookieHeader = activeAccount?.cookieHeader?.takeIf { it.isNotBlank() }
        )
    }
}

private fun decodeGuard(raw: String?): FreeAiGuardState =
    if (raw.isNullOrBlank()) {
        FreeAiGuardState()
    } else {
        // Data rusak tidak boleh membuka kunci: AI-9 tetap terkunci karena bawaannya belum dikonfirmasi.
        runCatching { prefsJson.decodeFromString<FreeAiGuardState>(raw) }.getOrDefault(FreeAiGuardState())
    }

private inline fun <reified T> decodeOr(raw: String?, default: T): T =
    if (raw.isNullOrBlank()) default else runCatching { prefsJson.decodeFromString<T>(raw) }.getOrDefault(default)

class UserPrefsRepository(private val context: Context) : FreeAiGuardStore {
    private object Keys {
        val SELECTED_CITY = stringPreferencesKey("selected_city")
        val LAST_SYNC_WIB_DATE = stringPreferencesKey("last_sync_wib_date")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val HIDE_SOLD_OUT = booleanPreferencesKey("hide_sold_out")
        val LOCAL_MODEL_ID = stringPreferencesKey("local_model_id")
        val PREFERRED_AI_PROVIDER = stringPreferencesKey("preferred_ai_provider")
        val MONITORED_HANDLES = stringPreferencesKey("monitored_handles")
        val LIVE_REFRESH_MINUTES = intPreferencesKey("live_refresh_minutes")
        val LIVE_REFRESH_SECONDS = intPreferencesKey("live_refresh_seconds")
        val PERIODIC_SYNC_ENABLED = booleanPreferencesKey("periodic_sync_enabled")
        val PERIODIC_INTERVAL_HOURS = intPreferencesKey("periodic_interval_hours")
        val MALL_SORT_MODE = stringPreferencesKey("mall_sort_mode")
        val PROMO_SORT_MODE = stringPreferencesKey("promo_sort_mode")
        val GRATISAN_SORT_MODE = stringPreferencesKey("gratisan_sort_mode")
        val AI_SORT_MODE = stringPreferencesKey("ai_sort_mode")
        val THREADS_ACCOUNTS_JSON = stringPreferencesKey("threads_accounts_json")
        val ACTIVE_ACCOUNT_ID = stringPreferencesKey("active_threads_account_id")
        val LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val AUTO_LITE_MODE = booleanPreferencesKey("auto_lite_mode")
        val GLASS_DIFFUSION = floatPreferencesKey("glass_diffusion")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THREADS_API_TOKEN = stringPreferencesKey("threads_api_token")
        val SCRAPER_BRIDGE_URL = stringPreferencesKey("scraper_bridge_url")
        val NOTIFY_NEW_PROMOS = booleanPreferencesKey("notify_new_promos")
        val NOTIFY_EXPIRING_SAVED = booleanPreferencesKey("notify_expiring_saved")
        val FREE_AI_GUARD = stringPreferencesKey("free_ai_guard_v1")
        val FOR_YOU_SORT_MODE = stringPreferencesKey("for_you_sort_mode")
        val SMART_FEED = stringPreferencesKey("smart_feed_v1")
        val NOTIFICATIONS = stringPreferencesKey("notification_prefs_v1")
        val LOCATION = stringPreferencesKey("saved_location_v1")

        /** Ada setelah pengguna memilih urutan sendiri sejak urutan "Relevan" tersedia. */
        val SORT_CHOSEN = booleanPreferencesKey("sort_chosen_v2")
    }

    /**
     * Sebelum ada "Relevan", "Terbaru" adalah nilai bawaan yang juga ikut tersimpan saat menekan Simpan. Jadi nilai itu
     * belum tentu pilihan pengguna dan dibaca sebagai Relevan. Pilihan lain (mis. Like & Komen) tetap dihormati.
     */
    private fun Preferences.sortMode(key: Preferences.Key<String>): SortMode {
        val stored = SortMode.fromName(this[key])
        return if (this[Keys.SORT_CHOSEN] != true && stored == SortMode.NEWEST) SortMode.RECOMMENDED else stored
    }

    private fun Preferences.forYouSortMode(): SortMode =
        this[Keys.FOR_YOU_SORT_MODE]?.let(SortMode::fromName) ?: sortMode(Keys.MALL_SORT_MODE)

    private fun Preferences.location(): SavedLocation =
        decodeOr(this[Keys.LOCATION], SavedLocation.fromLegacyCity(this[Keys.SELECTED_CITY].orEmpty()))

    val prefsFlow: Flow<UserPrefs> = context.mallHuntPrefs.data.map { prefs ->
        val rawHandles = prefs[Keys.MONITORED_HANDLES]?.trim().orEmpty()
        val effectiveHandles = when {
            rawHandles.isEmpty() || rawHandles in LEGACY_HANDLES -> DEFAULT_THREADS_HANDLES_CSV
            else -> rawHandles
        }
        val accounts = runCatching {
            val raw = prefs[Keys.THREADS_ACCOUNTS_JSON].orEmpty()
            if (raw.isBlank()) emptyList() else prefsJson.decodeFromString<List<ThreadsAccountProfile>>(raw)
        }.getOrDefault(emptyList())

        val refreshSeconds = prefs[Keys.LIVE_REFRESH_SECONDS]
            ?: prefs[Keys.LIVE_REFRESH_MINUTES]?.let { it.coerceAtLeast(1) * 60 }
            ?: 30

        UserPrefs(
            selectedCity = prefs[Keys.SELECTED_CITY] ?: "Semua Kota",
            lastSyncWibDate = prefs[Keys.LAST_SYNC_WIB_DATE] ?: "",
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            hideSoldOut = prefs[Keys.HIDE_SOLD_OUT] ?: false,
            localModelId = prefs[Keys.LOCAL_MODEL_ID] ?: LocalModelOption.MULTILINGUAL_E5.id,
            preferredAiProvider = AiProviderId.fromName(prefs[Keys.PREFERRED_AI_PROVIDER]),
            monitoredHandlesCsv = effectiveHandles,
            liveRefreshSeconds = refreshSeconds.coerceAtLeast(15),
            periodicSyncEnabled = prefs[Keys.PERIODIC_SYNC_ENABLED] ?: true,
            periodicIntervalHours = prefs[Keys.PERIODIC_INTERVAL_HOURS] ?: 1,
            mallSortMode = prefs.sortMode(Keys.MALL_SORT_MODE),
            promoSortMode = prefs.sortMode(Keys.PROMO_SORT_MODE),
            gratisanSortMode = prefs.sortMode(Keys.GRATISAN_SORT_MODE),
            aiSortMode = SortMode.fromName(prefs[Keys.AI_SORT_MODE]),
            threadsAccounts = accounts,
            activeAccountId = prefs[Keys.ACTIVE_ACCOUNT_ID],
            liquidGlassEnabled = prefs[Keys.LIQUID_GLASS_ENABLED] ?: true,
            reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
            autoLiteMode = prefs[Keys.AUTO_LITE_MODE] ?: true,
            glassDiffusion = (prefs[Keys.GLASS_DIFFUSION] ?: 0.5f).coerceIn(0f, 1f),
            themeMode = AppThemeMode.fromName(prefs[Keys.THEME_MODE]),
            threadsApiToken = prefs[Keys.THREADS_API_TOKEN].orEmpty(),
            scraperBridgeUrl = prefs[Keys.SCRAPER_BRIDGE_URL].orEmpty(),
            notifyNewPromos = prefs[Keys.NOTIFY_NEW_PROMOS] ?: true,
            notifyExpiringSaved = prefs[Keys.NOTIFY_EXPIRING_SAVED] ?: true,
            freeAiGuard = decodeGuard(prefs[Keys.FREE_AI_GUARD]),
            forYouSortMode = prefs.forYouSortMode(),
            smartFeed = decodeOr(prefs[Keys.SMART_FEED], SmartFeedPrefs()),
            notifications = decodeOr(prefs[Keys.NOTIFICATIONS], NotificationPrefs()),
            location = prefs.location()
        )
    }

    suspend fun updateSmartFeed(transform: (SmartFeedPrefs) -> SmartFeedPrefs) {
        context.mallHuntPrefs.edit {
            it[Keys.SMART_FEED] = prefsJson.encodeToString(transform(decodeOr(it[Keys.SMART_FEED], SmartFeedPrefs())))
        }
    }

    suspend fun updateNotifications(transform: (NotificationPrefs) -> NotificationPrefs) {
        context.mallHuntPrefs.edit {
            it[Keys.NOTIFICATIONS] = prefsJson.encodeToString(transform(decodeOr(it[Keys.NOTIFICATIONS], NotificationPrefs())))
        }
    }

    /** [cityOf] menerjemahkan kode wilayah ke filter kota lama, supaya keduanya tidak pernah berbeda. */
    suspend fun updateLocation(cityOf: (String) -> String, transform: (SavedLocation) -> SavedLocation) {
        context.mallHuntPrefs.edit {
            val next = transform(it.location())
            it[Keys.LOCATION] = prefsJson.encodeToString(next)
            it[Keys.SELECTED_CITY] = cityOf(next.regionId).ifBlank { SavedLocation.ALL_CITIES }
        }
    }

    suspend fun getSnapshot(): UserPrefs = prefsFlow.first()

    override suspend fun readGuard(): FreeAiGuardState =
        decodeGuard(context.mallHuntPrefs.data.first()[Keys.FREE_AI_GUARD])

    override suspend fun updateGuard(transform: (FreeAiGuardState) -> FreeAiGuardState): FreeAiGuardState {
        var result = FreeAiGuardState()
        context.mallHuntPrefs.edit { prefs ->
            val next = transform(decodeGuard(prefs[Keys.FREE_AI_GUARD]))
            prefs[Keys.FREE_AI_GUARD] = prefsJson.encodeToString(next)
            result = next
        }
        return result
    }

    suspend fun setSelectedCity(city: String) {
        context.mallHuntPrefs.edit {
            it[Keys.SELECTED_CITY] = city
            it[Keys.LOCATION] = prefsJson.encodeToString(SavedLocation.fromLegacyCity(city))
        }
    }

    suspend fun setHideSoldOut(hide: Boolean) {
        context.mallHuntPrefs.edit { it[Keys.HIDE_SOLD_OUT] = hide }
    }

    suspend fun setLocalModelId(modelId: String) {
        context.mallHuntPrefs.edit { it[Keys.LOCAL_MODEL_ID] = modelId }
    }

    suspend fun setPreferredAiProvider(provider: AiProviderId) {
        context.mallHuntPrefs.edit { it[Keys.PREFERRED_AI_PROVIDER] = provider.name }
    }

    suspend fun setCategorySortMode(section: String, mode: SortMode) {
        context.mallHuntPrefs.edit {
            if (it[Keys.SORT_CHOSEN] != true) {
                // Kunci dulu urutan yang sedang berlaku di kategori lain, supaya hanya kategori ini yang berubah.
                it[Keys.FOR_YOU_SORT_MODE] = it.forYouSortMode().name
                listOf(Keys.MALL_SORT_MODE, Keys.PROMO_SORT_MODE, Keys.GRATISAN_SORT_MODE).forEach { key -> it[key] = it.sortMode(key).name }
                it[Keys.SORT_CHOSEN] = true
            }
            when (section) {
                "FOR_YOU" -> it[Keys.FOR_YOU_SORT_MODE] = mode.name
                "MALL" -> it[Keys.MALL_SORT_MODE] = mode.name
                "PROMO" -> it[Keys.PROMO_SORT_MODE] = mode.name
                "GRATISAN" -> it[Keys.GRATISAN_SORT_MODE] = mode.name
                "AI" -> it[Keys.AI_SORT_MODE] = mode.name
            }
        }
    }

    suspend fun recordSync(wibDateIso: String, nowMillis: Long) {
        context.mallHuntPrefs.edit {
            it[Keys.LAST_SYNC_WIB_DATE] = wibDateIso
            it[Keys.LAST_SYNC_MILLIS] = nowMillis
        }
    }

    suspend fun saveOrUpdateAccount(account: ThreadsAccountProfile, makeActive: Boolean = true) {
        context.mallHuntPrefs.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.THREADS_ACCOUNTS_JSON].orEmpty()
                if (raw.isBlank()) emptyList() else prefsJson.decodeFromString<List<ThreadsAccountProfile>>(raw)
            }.getOrDefault(emptyList()).toMutableList()

            val existingIdx = current.indexOfFirst {
                it.id == account.id ||
                    (it.handle.equals(account.handle, ignoreCase = true) && account.handle.isNotBlank())
            }
            if (existingIdx >= 0) {
                current[existingIdx] = account
            } else {
                current.add(account)
            }
            prefs[Keys.THREADS_ACCOUNTS_JSON] = prefsJson.encodeToString(current)
            if (makeActive) {
                prefs[Keys.ACTIVE_ACCOUNT_ID] = account.id
            }
        }
    }

    suspend fun setActiveAccount(accountId: String?) {
        context.mallHuntPrefs.edit { prefs ->
            if (accountId == null) {
                prefs.remove(Keys.ACTIVE_ACCOUNT_ID)
            } else {
                prefs[Keys.ACTIVE_ACCOUNT_ID] = accountId
            }
        }
    }

    suspend fun removeAccount(accountId: String) {
        context.mallHuntPrefs.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.THREADS_ACCOUNTS_JSON].orEmpty()
                if (raw.isBlank()) emptyList() else prefsJson.decodeFromString<List<ThreadsAccountProfile>>(raw)
            }.getOrDefault(emptyList()).filterNot { it.id == accountId }

            prefs[Keys.THREADS_ACCOUNTS_JSON] = prefsJson.encodeToString(current)
            if (prefs[Keys.ACTIVE_ACCOUNT_ID] == accountId) {
                val nextId = current.firstOrNull()?.id
                if (nextId != null) {
                    prefs[Keys.ACTIVE_ACCOUNT_ID] = nextId
                } else {
                    prefs.remove(Keys.ACTIVE_ACCOUNT_ID)
                }
            }
        }
    }

    suspend fun saveAiAndScraperSettings(updated: UserPrefs) {
        context.mallHuntPrefs.edit {
            it[Keys.LOCAL_MODEL_ID] = updated.localModelId
            it[Keys.PREFERRED_AI_PROVIDER] = updated.preferredAiProvider.name
            it[Keys.MONITORED_HANDLES] = updated.monitoredHandlesCsv
            it[Keys.LIVE_REFRESH_SECONDS] = updated.liveRefreshSeconds.coerceAtLeast(15)
            it[Keys.PERIODIC_SYNC_ENABLED] = updated.periodicSyncEnabled
            it[Keys.PERIODIC_INTERVAL_HOURS] = updated.periodicIntervalHours
            it[Keys.MALL_SORT_MODE] = updated.mallSortMode.name
            it[Keys.PROMO_SORT_MODE] = updated.promoSortMode.name
            it[Keys.GRATISAN_SORT_MODE] = updated.gratisanSortMode.name
            it[Keys.AI_SORT_MODE] = updated.aiSortMode.name
            it[Keys.FOR_YOU_SORT_MODE] = updated.forYouSortMode.name
            it[Keys.SORT_CHOSEN] = true
            it[Keys.LIQUID_GLASS_ENABLED] = updated.liquidGlassEnabled
            it[Keys.REDUCE_TRANSPARENCY] = updated.reduceTransparency
            it[Keys.AUTO_LITE_MODE] = updated.autoLiteMode
            it[Keys.GLASS_DIFFUSION] = updated.glassDiffusion.coerceIn(0f, 1f)
            it[Keys.THEME_MODE] = updated.themeMode.name
            it[Keys.THREADS_API_TOKEN] = updated.threadsApiToken.trim()
            it[Keys.SCRAPER_BRIDGE_URL] = updated.scraperBridgeUrl.trim()
            it[Keys.NOTIFY_NEW_PROMOS] = updated.notifyNewPromos
            it[Keys.NOTIFY_EXPIRING_SAVED] = updated.notifyExpiringSaved
        }
    }
}
