package id.hpdealfinder.ui.components.desktop

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.heroDesktopStore by preferencesDataStore(name = "hero_desktop")

/** Pilihan pengguna di toolbar hero. [mode] kosong = belum pernah dipilih (ikuti setelan "Hapus animasi" HP). */
data class HeroDesktopPrefs(val mode: DesktopMode?, val crowd: Int)

class HeroDesktopStore(private val context: Context) {
    private object Keys {
        val mode = stringPreferencesKey("mode")
        val crowd = intPreferencesKey("crowd")
    }

    val prefs: Flow<HeroDesktopPrefs> = context.heroDesktopStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { values ->
            HeroDesktopPrefs(
                mode = values[Keys.mode]?.let(DesktopMode::from),
                crowd = values[Keys.crowd]?.takeIf { it in DesktopHeroWorld.CROWDS } ?: DesktopHeroWorld.CROWDS.first()
            )
        }

    suspend fun setMode(mode: DesktopMode) = save { it[Keys.mode] = mode.name }

    suspend fun setCrowd(count: Int) = save { it[Keys.crowd] = count }

    /** Penyimpanan penuh tidak boleh membuat aplikasi berhenti hanya karena pilihan toolbar. */
    private suspend fun save(change: (MutablePreferences) -> Unit) {
        try {
            context.heroDesktopStore.edit { change(it) }
        } catch (e: IOException) {
            Log.w("HeroDesktopStore", "Pilihan toolbar hero tidak tersimpan", e)
        }
    }
}
