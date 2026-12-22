package id.hpdealfinder.music.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** FFT radix-2 di tempat (Cooley-Tukey); tabel dihitung sekali. [size] harus pangkat dua. */
class Fft(val size: Int) {
    private val cosT = FloatArray(size / 2) { cos(2.0 * PI * it / size).toFloat() }
    private val sinT = FloatArray(size / 2) { -sin(2.0 * PI * it / size).toFloat() }
    private val rev = IntArray(size)

    init {
        require(size >= 2 && size and (size - 1) == 0) { "Ukuran FFT harus pangkat dua" }
        val bits = Integer.numberOfTrailingZeros(size)
        for (i in 0 until size) rev[i] = Integer.reverse(i) ushr (32 - bits)
    }

    fun forward(re: FloatArray, im: FloatArray) {
        for (i in 0 until size) {
            val j = rev[i]
            if (j > i) {
                val r = re[i]; re[i] = re[j]; re[j] = r
                val m = im[i]; im[i] = im[j]; im[j] = m
            }
        }
        var len = 2
        while (len <= size) {
            val half = len / 2
            val step = size / len
            var i = 0
            while (i < size) {
                var k = 0
                for (j in i until i + half) {
                    val c = cosT[k]; val s = sinT[k]
                    val xr = re[j + half] * c - im[j + half] * s
                    val xi = re[j + half] * s + im[j + half] * c
                    re[j + half] = re[j] - xr
                    im[j + half] = im[j] - xi
                    re[j] += xr
                    im[j] += xi
                    k += step
                }
                i += len
            }
            len *= 2
        }
    }
}

/**
 * Mengubah suara yang sedang terdengar menjadi angka untuk digambar: tinggi tiap pita frekuensi,
 * bentuk gelombang, dan ketukan. Dipanggil sekali per frame gambar; tidak membuat objek baru.
 */
class SpectrumAnalyzer(private val tap: AudioTap, val bandCount: Int = 40) {
    private val fft = Fft(FFT_SIZE)
    private val pcm = FloatArray(FFT_SIZE)
    private val re = FloatArray(FFT_SIZE)
    private val im = FloatArray(FFT_SIZE)
    private val window = FloatArray(FFT_SIZE) { (0.5 - 0.5 * cos(2.0 * PI * it / (FFT_SIZE - 1))).toFloat() }
    private val mag = FloatArray(FFT_SIZE / 2)
    private val target = FloatArray(bandCount)
    private val edges = FloatArray(bandCount + 1)
    private var edgesRate = 0

    /** Tinggi tiap pita (bass di awal), 0..1, sudah dihaluskan. */
    val bands = FloatArray(bandCount)

    /** Bentuk gelombang, -1..1. */
    val wave = FloatArray(WAVE_POINTS)

    /** Kekuatan bass 0..1. */
    var bass = 0f
        private set

    /** Naik ke 1 tepat di ketukan lalu meluruh ke 0. */
    var pulse = 0f
        private set

    /** Jumlah ketukan yang terdeteksi sejak dibuat. */
    var beats = 0
        private set

    private var lastNs = 0L
    private var refDb = START_REF_DB
    private var fluxMean = 0f
    private var prevLow = 0f
    private var sinceBeat = 10f

    /** Semua batang sudah turun: layar boleh berhenti meminta frame. */
    val settled: Boolean get() = pulse < 0.01f && bands.all { it < 0.004f }

    /** Hitung untuk waktu [nowNs]. true = ada suara nyata pada langkah ini. */
    fun update(nowNs: Long): Boolean {
        val dt = if (lastNs == 0L) 1f / 60f else ((nowNs - lastNs) / 1e9f).coerceIn(0.001f, 0.1f)
        lastNs = nowNs
        pulse *= exp(-dt / 0.16f)
        val live = tap.read(pcm)
        val rate = tap.sampleRate
        if (live && rate > 0) analyze(rate, dt) else idle()
        smooth(dt)
        return live
    }

    private fun idle() {
        target.fill(0f)
        wave.fill(0f)
        bass = 0f
        prevLow = 0f
    }

    private fun analyze(rate: Int, dt: Float) {
        for (i in 0 until FFT_SIZE) {
            re[i] = pcm[i] * window[i]
            im[i] = 0f
        }
        fft.forward(re, im)
        // Jendela Hann menurunkan amplitudo setengahnya: sinus penuh menjadi 1.
        val norm = 4f / FFT_SIZE
        for (i in mag.indices) mag[i] = sqrt(re[i] * re[i] + im[i] * im[i]) * norm

        if (edgesRate != rate) buildEdges(rate)
        var loudest = SILENCE_DB
        for (b in 0 until bandCount) {
            val m = peakBetween(edges[b], edges[b + 1])
            // Nada tinggi wajarnya jauh lebih lemah: diangkat 2,5 dB tiap oktaf supaya batang kanan ikut hidup.
            val db = 20f * log10(max(m, 1e-6f)) + TILT_DB_PER_OCTAVE * b * OCTAVES / bandCount
            target[b] = db
            if (db > loudest) loudest = db
        }
        // Acuan mengikuti keras-pelannya lagu, jadi lagu yang direkam pelan pun tetap bergerak.
        refDb = max(loudest, refDb - REF_FALL_DB_PER_S * dt).coerceIn(MIN_REF_DB, 12f)
        for (b in 0 until bandCount) target[b] = ((target[b] - (refDb - RANGE_DB)) / RANGE_DB).coerceIn(0f, 1f)

        val stride = FFT_SIZE / 2 / WAVE_POINTS
        for (i in 0 until WAVE_POINTS) wave[i] = pcm[FFT_SIZE / 2 + i * stride].coerceIn(-1f, 1f)
        detectBeat(rate, dt)
    }

    /** Ketukan = lonjakan energi 40-150 Hz yang jauh di atas lonjakan rata-rata. */
    private fun detectBeat(rate: Int, dt: Float) {
        val hz = rate.toFloat() / FFT_SIZE
        var low = 0f
        var n = 0
        var i = max(1, (40f / hz).toInt())
        while (i <= 150f / hz) { low += mag[i]; n++; i++ }
        low = if (n > 0) low / n else 0f
        bass = (low * 5f).coerceIn(0f, 1f)
        val flux = max(0f, low - prevLow)
        prevLow = low
        sinceBeat += dt
        if (flux > fluxMean * 3f + 0.004f && sinceBeat > MIN_BEAT_GAP_S) {
            beats++
            pulse = 1f
            sinceBeat = 0f
        }
        val k = 1f - exp(-dt / 0.6f)
        fluxMean += (flux - fluxMean) * k
    }

    private fun smooth(dt: Float) {
        val up = 1f - exp(-dt / 0.030f)
        val down = 1f - exp(-dt / 0.170f)
        for (b in 0 until bandCount) {
            val d = target[b] - bands[b]
            bands[b] += d * if (d > 0f) up else down
        }
    }

    private fun buildEdges(rate: Int) {
        val top = minOf(TOP_HZ, rate * 0.46f)
        val hz = rate.toFloat() / FFT_SIZE
        for (i in 0..bandCount) edges[i] = LOW_HZ * (top / LOW_HZ).pow(i.toFloat() / bandCount) / hz
        edgesRate = rate
    }

    /** Puncak antara dua posisi bin; pita bass lebih sempit dari satu bin, jadi nilainya diinterpolasi. */
    private fun peakBetween(from: Float, to: Float): Float {
        var best = max(at(from), at(to))
        var i = floor(from).toInt() + 1
        while (i < to) { if (i < mag.size && mag[i] > best) best = mag[i]; i++ }
        return best
    }

    private fun at(pos: Float): Float {
        val i = floor(pos).toInt().coerceIn(0, mag.size - 2)
        val f = (pos - i).coerceIn(0f, 1f)
        return mag[i] * (1f - f) + mag[i + 1] * f
    }

    companion object {
        const val FFT_SIZE = 2048
        const val WAVE_POINTS = 128
        private const val LOW_HZ = 45f
        private const val TOP_HZ = 15_000f
        private val OCTAVES = (ln(TOP_HZ / LOW_HZ) / ln(2f))
        private const val TILT_DB_PER_OCTAVE = 2.5f
        private const val RANGE_DB = 42f
        private const val SILENCE_DB = -120f
        private const val START_REF_DB = -18f
        private const val MIN_REF_DB = -48f
        private const val REF_FALL_DB_PER_S = 5f
        private const val MIN_BEAT_GAP_S = 0.24f
    }
}
