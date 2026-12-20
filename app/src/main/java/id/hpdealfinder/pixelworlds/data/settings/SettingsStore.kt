package id.hpdealfinder.pixelworlds.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pixelWorldDataStore by preferencesDataStore("pixel_world_settings")

data class AppSettings(
    val reducedMotion: Boolean = false,
    val screenShake: Boolean = true,
    val flashReduction: Boolean = false,
    val haptics: Boolean = true,
    val highContrast: Boolean = false,
    val qualityMode: String = "MEDIUM",
    val fpsLimit: Int = 60,
    val tutorialSeen: Boolean = false,
    val debugOverlay: Boolean = false,
    val visitedWorlds: Set<String> = emptySet(),
    val foundInteractions: Set<String> = emptySet(),
    val seenAnimations: Set<String> = emptySet()
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val reducedMotion = booleanPreferencesKey("reduced_motion")
        val screenShake = booleanPreferencesKey("screen_shake")
        val flashReduction = booleanPreferencesKey("flash_reduction")
        val haptics = booleanPreferencesKey("haptics")
        val highContrast = booleanPreferencesKey("high_contrast")
        val qualityMode = stringPreferencesKey("quality_mode")
        val fpsLimit = intPreferencesKey("fps_limit")
        val tutorialSeen = booleanPreferencesKey("tutorial_seen")
        val debugOverlay = booleanPreferencesKey("debug_overlay")
        val visitedWorlds = stringSetPreferencesKey("visited_worlds")
        val foundInteractions = stringSetPreferencesKey("found_interactions")
        val seenAnimations = stringSetPreferencesKey("seen_animations")
    }

    val settings: Flow<AppSettings> = context.pixelWorldDataStore.data.map { values ->
        AppSettings(
            reducedMotion = values[Keys.reducedMotion] ?: false,
            screenShake = values[Keys.screenShake] ?: true,
            flashReduction = values[Keys.flashReduction] ?: false,
            haptics = values[Keys.haptics] ?: true,
            highContrast = values[Keys.highContrast] ?: false,
            qualityMode = values[Keys.qualityMode] ?: "MEDIUM",
            fpsLimit = values[Keys.fpsLimit] ?: 60,
            tutorialSeen = values[Keys.tutorialSeen] ?: false,
            debugOverlay = values[Keys.debugOverlay] ?: false,
            visitedWorlds = values[Keys.visitedWorlds] ?: emptySet(),
            foundInteractions = values[Keys.foundInteractions] ?: emptySet(),
            seenAnimations = values[Keys.seenAnimations] ?: emptySet()
        )
    }

    suspend fun setReducedMotion(value: Boolean) = edit(Keys.reducedMotion, value)
    suspend fun setScreenShake(value: Boolean) = edit(Keys.screenShake, value)
    suspend fun setFlashReduction(value: Boolean) = edit(Keys.flashReduction, value)
    suspend fun setHaptics(value: Boolean) = edit(Keys.haptics, value)
    suspend fun setHighContrast(value: Boolean) = edit(Keys.highContrast, value)
    suspend fun setQualityMode(value: String) = edit(Keys.qualityMode, value)
    suspend fun setFpsLimit(value: Int) = edit(Keys.fpsLimit, value.coerceIn(24, 60))
    suspend fun setTutorialSeen(value: Boolean) = edit(Keys.tutorialSeen, value)
    suspend fun setDebugOverlay(value: Boolean) = edit(Keys.debugOverlay, value)
    suspend fun markWorldVisited(id: String) = addToSet(Keys.visitedWorlds, id)
    suspend fun markInteractionFound(id: String) = addToSet(Keys.foundInteractions, id)
    suspend fun markAnimationSeen(id: String) = addToSet(Keys.seenAnimations, id)

    private suspend fun <T> edit(key: Preferences.Key<T>, value: T) {
        context.pixelWorldDataStore.edit { it[key] = value }
    }

    private suspend fun addToSet(key: Preferences.Key<Set<String>>, value: String) {
        context.pixelWorldDataStore.edit { values ->
            values[key] = (values[key] ?: emptySet()) + value
        }
    }
}
