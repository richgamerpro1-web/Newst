package id.hpdealfinder.music.audio

import android.content.Context
import android.content.SharedPreferences
import id.hpdealfinder.music.musicJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.pow
import kotlin.math.roundToInt

/** Semua setelan suara pemutar. */
@Serializable
data class SoundSettings(
    val eqOn: Boolean = false,
    val gains: List<Float> = EqParams.FLAT,
    val bass: Float = 0f,
    val skipSilence: Boolean = false,
    /** Volume suara alam 0..1 dengan kunci nama [AmbientSound]; yang tidak ada = mati. */
    val ambient: Map<String, Float> = AmbientScene.HUJAN_MALAM.levels.mapKeys { it.key.name },
    /** Suara alam ikut berbunyi di bawah lagu / radio, bukan hanya di "Suara tenang". */
    val ambientOverMusic: Boolean = false,
    /** Gaya visualizer (urutan VisualStyle) dan sampul berbentuk piringan. */
    val visual: Int = 0,
    val disc: Boolean = false,
    // Tempo & nada sengaja tidak disimpan: lagu tidak tiba-tiba terdengar aneh saat aplikasi dibuka lagi.
    @Transient val speed: Float = 1f,
    @Transient val semitones: Int = 0
) {
    val eq: EqParams get() = EqParams(eqOn, gains, bass)
    val pitch: Float get() = 2f.pow(semitones / 12f)
    val tempoChanged: Boolean get() = speed != 1f || semitones != 0

    fun level(sound: AmbientSound): Float = ambient[sound.name] ?: 0f

    /** Volume semua suara alam, urut [AmbientSound]. */
    fun levels(): FloatArray = FloatArray(AmbientSound.entries.size) { level(AmbientSound.entries[it]) }

    fun withLevel(sound: AmbientSound, value: Float): SoundSettings {
        val v = value.coerceIn(0f, 1f)
        return copy(ambient = if (v < 0.02f) ambient - sound.name else ambient + (sound.name to v))
    }

    fun withScene(scene: AmbientScene): SoundSettings = copy(ambient = scene.levels.mapKeys { it.key.name })

    /** Campuran siap pakai yang sedang dipakai, atau null = racikan sendiri. */
    val scene: AmbientScene? get() = AmbientScene.entries.firstOrNull { s -> s.levels.mapKeys { it.key.name } == ambient }

    /** "Hujan + Guntur jauh", atau null bila semuanya mati. */
    val ambientSummary: String?
        get() = AmbientSound.entries.filter { level(it) > 0f }.joinToString(" + ") { it.label }.ifEmpty { null }

    /** Laju putar 0,5x sampai 2x, dibulatkan ke kelipatan 0,05. */
    fun withSpeed(value: Float): SoundSettings = copy(speed = (value.coerceIn(0.5f, 2f) * 20).roundToInt() / 20f)
}

/** Setelan suara & salinan suara yang dipakai bersama oleh layar dan PlaybackService (satu proses). */
object MusicAudio {
    private const val PREFS = "music_sound"
    private const val KEY = "settings"

    /** Suara yang sedang diputar, bahan visualizer. */
    val tap = AudioTap()

    private val _settings = MutableStateFlow(SoundSettings())
    val settings: StateFlow<SoundSettings> = _settings.asStateFlow()

    private var prefs: SharedPreferences? = null

    /** Baca setelan tersimpan (sekali saja). */
    @Synchronized
    fun load(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        p.getString(KEY, null)?.let { raw ->
            runCatching { musicJson.decodeFromString(SoundSettings.serializer(), raw) }.getOrNull()?.let { _settings.value = it }
        }
    }

    fun update(transform: (SoundSettings) -> SoundSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        _settings.value = next
        prefs?.edit()?.putString(KEY, musicJson.encodeToString(SoundSettings.serializer(), next))?.apply()
    }
}
