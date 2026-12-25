package id.newst.ui.components.desktop

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import id.newst.ui.components.HeroStageMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Suara berduka tiap hero: tarikan napas, isakan, lalu gumaman panjang. Seluruhnya dihitung di sini, bukan rekaman dan bukan
 * tiruan suara siapa pun; yang membedakan hero hanya nada, besar badan, banyak isakan, dan getar logamnya.
 */
internal object HeroVoiceMath {
    const val RATE = 22_050
    private const val PEAK = 0.55f

    /** [pitch] = nada dasar (Hz), [size] = panjang rongga suara (1 = biasa, lebih besar = lebih berat), [sobs] = banyaknya isakan, [metal] = getar baju zirah. */
    class Voice(val pitch: Float, val size: Float, val sobs: Int = 3, val metal: Float = 0f)

    fun of(heroId: Int): Voice = when (heroId) {
        HeroStageMath.ID_WAR_MACHINE -> Voice(104f, 1.06f, 2, metal = 0.55f)
        HeroStageMath.ID_FALCON -> Voice(126f, 1f)
        HeroStageMath.ID_DOCTOR_STRANGE -> Voice(112f, 1.03f, 2)
        HeroStageMath.ID_SPIDER_MAN -> Voice(188f, 0.9f, 5)
        HeroStageMath.ID_VISION -> Voice(120f, 1f, 2, metal = 0.3f)
        HeroStageMath.ID_HAWKEYE -> Voice(134f, 0.98f)
        HeroStageMath.ID_SCARLET_WITCH -> Voice(232f, 0.84f, 4)
        HeroStageMath.ID_CAPTAIN_AMERICA -> Voice(117f, 1.02f)
        HeroStageMath.ID_THOR -> Voice(88f, 1.12f)
        HeroStageMath.ID_HULK -> Voice(62f, 1.38f, 4)
        HeroStageMath.ID_BLACK_WIDOW -> Voice(208f, 0.87f)
        HeroStageMath.ID_BLACK_PANTHER -> Voice(97f, 1.05f, 2)
        HeroStageMath.ID_SHANG_CHI -> Voice(142f, 0.96f)
        else -> Voice(120f, 1f)
    }

    /** Gelombang satu doa, 16 bit mono pada [RATE]. Mulai dan berakhir hening supaya tidak ada bunyi klik. */
    fun prayer(heroId: Int): ShortArray {
        val v = of(heroId)
        val out = FloatArray((RATE * (0.16f + v.sobs * SOB_S + HUM_S)).toInt())
        val rnd = Random(heroId)
        breath(out, 0f, 0.16f, 0.10f, rnd)
        for (n in 0 until v.sobs) {
            val at = 0.16f + n * SOB_S
            // "hu": terbuka, nadanya jatuh, dan makin pelan.
            tone(out, v, at, SOB_S * 0.68f, v.pitch * (1.18f - 0.04f * n), v.pitch * 0.95f, 0.9f - 0.1f * n, OPEN, 0f)
            breath(out, at, SOB_S * 0.9f, 0.05f, rnd)
        }
        // Gumaman dengan mulut tertutup, sedikit bergetar.
        tone(out, v, 0.16f + v.sobs * SOB_S, HUM_S, v.pitch * 0.98f, v.pitch * 0.84f, 0.8f, CLOSED, 0.022f)
        val top = out.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        return ShortArray(out.size) { (out[it] / top * PEAK * Short.MAX_VALUE).toInt().toShort() }
    }

    /** Jentikan jari: gesekan singkat, lalu "ctek" yang cepat hilang. */
    fun snap(): ShortArray {
        val rnd = Random(11)
        val out = FloatArray((RATE * 0.2f).toInt())
        breath(out, 0f, 0.03f, 0.2f, rnd)
        val hit = (RATE * 0.022f).toInt()
        for (k in hit until out.size) {
            val s = (k - hit) / RATE.toFloat()
            fun ring(hz: Float, fade: Float) = exp(-s / fade) * sin(2f * PI.toFloat() * hz * s)
            val click = (rnd.nextFloat() * 2f - 1f) * exp(-s / 0.0025f) * min(1f, s * RATE / 6f)
            out[k] += 0.7f * click + 0.8f * ring(1_850f, 0.010f) + 0.45f * ring(3_050f, 0.006f) + 0.4f * ring(820f, 0.014f)
        }
        val top = out.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        return ShortArray(out.size) { (out[it] / top * PEAK * Short.MAX_VALUE).toInt().toShort() }
    }

    private const val SOB_S = 0.23f
    private const val HUM_S = 0.62f

    /** Resonansi mulut: frekuensi, lebar, dan kuatnya. */
    private val OPEN = arrayOf(floatArrayOf(360f, 110f, 1f), floatArrayOf(850f, 160f, 0.5f), floatArrayOf(2_400f, 300f, 0.12f))
    private val CLOSED = arrayOf(floatArrayOf(250f, 90f, 1f), floatArrayOf(1_000f, 260f, 0.09f))

    /** Nada bersuara dari penjumlahan harmonik; kuat tiap harmoniknya menurut resonansi mulutnya. */
    private fun tone(out: FloatArray, v: Voice, at: Float, long: Float, from: Float, to: Float, loud: Float, mouth: Array<FloatArray>, vibrato: Float) {
        val first = (at * RATE).toInt()
        val n = min((long * RATE).toInt(), out.size - first)
        val count = (3_200f / max(from, to)).toInt().coerceIn(3, 40)
        val gain = FloatArray(count) { h ->
            val f = (h + 1) * (from + to) / 2f * v.size
            mouth.sumOf { (hz, wide, power) -> (power / (1f + ((f - hz) / wide).let { it * it })).toDouble() }.toFloat() / (1f + h * 0.25f)
        }
        var phase = 0.0
        for (k in 0 until n) {
            val t = k.toFloat() / n
            val s = k.toFloat() / RATE
            val hz = (from + (to - from) * t) * (1f + vibrato * sin(2f * PI.toFloat() * 5.4f * s))
            phase += 2.0 * PI * hz / RATE
            var x = 0f
            for (h in 0 until count) x += gain[h] * sin(phase * (h + 1)).toFloat()
            if (v.metal > 0f) x *= 1f - v.metal + v.metal * sin(2f * PI.toFloat() * 71f * s)
            out[first + k] += x * loud * swell(t)
        }
    }

    /** Desah napas: derau yang dihaluskan. */
    private fun breath(out: FloatArray, at: Float, long: Float, loud: Float, rnd: Random) {
        val first = (at * RATE).toInt()
        val n = min((long * RATE).toInt(), out.size - first)
        var soft = 0f
        for (k in 0 until n) {
            soft += ((rnd.nextFloat() * 2f - 1f) - soft) * 0.35f
            out[first + k] += soft * loud * swell(k.toFloat() / n)
        }
    }

    /** Mengeras cepat, mereda pelan, nol di kedua ujungnya. */
    private fun swell(t: Float): Float = min(1f, t / 0.12f) * min(1f, (1f - t) / 0.45f)
}

/**
 * Memutar doa hero satu per satu dan jentikan jari Iron Man. Hanya untuk adegan yang diminta pengguna, dan ikut volume notifikasi: HP yang senyap atau
 * bergetar, dan yang sedang memutar musik, tidak bersuara.
 */
internal class HeroVoices(context: Context, private val scope: CoroutineScope) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val known = ConcurrentHashMap<Int, ShortArray>()

    /** Suara yang sedang terdengar. Ekornya boleh bertumpuk dengan hero berikutnya: giliran doanya lebih pendek dari suaranya. */
    private val playing = mutableListOf<Job>()

    fun pray(heroId: Int, asked: Boolean) = play(heroId, asked) { HeroVoiceMath.prayer(heroId) }

    fun snap(asked: Boolean) = play(SNAP, asked, HeroVoiceMath::snap)

    private fun play(key: Int, asked: Boolean, make: () -> ShortArray) {
        if (!asked || !allowed()) return
        playing.removeAll { it.isCompleted }
        playing += scope.launch(Dispatchers.Default) {
            val wave = known.getOrPut(key, make)
            val track = runCatching { track(wave) }.getOrNull() ?: return@launch
            try {
                // Sistem suara HP bisa menolak kapan saja: doanya lalu hanya terbaca, tidak terdengar.
                if (track.state != AudioTrack.STATE_INITIALIZED || runCatching { track.play() }.isFailure) return@launch
                delay(wave.size * 1_000L / HeroVoiceMath.RATE + 60L)
            } finally {
                track.release()
            }
        }
    }

    fun stop() {
        playing.forEach { it.cancel() }
        playing.clear()
    }

    private fun allowed(): Boolean = audio != null && audio.ringerMode == AudioManager.RINGER_MODE_NORMAL && !audio.isMusicActive

    private fun track(wave: ShortArray): AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(HeroVoiceMath.RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
        )
        .setBufferSizeInBytes(wave.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()
        .also { it.write(wave, 0, wave.size) }

    private companion object {
        /** Kunci bunyi jentikan; id hero mulai dari 1. */
        const val SNAP = 0
    }
}
