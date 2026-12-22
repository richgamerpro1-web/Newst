package id.hpdealfinder.music.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Setelan nada yang dikerjakan aplikasi sendiri (bukan equalizer bawaan HP yang berbeda-beda tiap merek). */
data class EqParams(val enabled: Boolean = false, val gainsDb: List<Float> = FLAT, val bassDb: Float = 0f) {
    /** Tidak mengubah suara sama sekali. */
    val isFlat: Boolean get() = !enabled || (abs(bassDb) < 0.05f && gainsDb.all { abs(it) < 0.05f })

    companion object {
        val BANDS_HZ = floatArrayOf(60f, 230f, 910f, 3_600f, 12_000f)
        val BAND_LABELS = listOf("60", "230", "910", "3,6k", "12k")
        val FLAT = List(BANDS_HZ.size) { 0f }
        const val MAX_DB = 12f
    }
}

/** Pilihan cepat. Angka dalam dB untuk 60 Hz, 230 Hz, 910 Hz, 3,6 kHz, 12 kHz. */
enum class EqPreset(val label: String, val gains: List<Float>) {
    NORMAL("Normal", listOf(0f, 0f, 0f, 0f, 0f)),
    BASS("Bass nendang", listOf(7f, 4f, 0f, 0f, 1f)),
    KOPLO("Koplo", listOf(6f, 2f, -1f, 3f, 5f)),
    POP("Pop", listOf(1f, 2f, 3f, 2f, 1f)),
    ROCK("Rock", listOf(5f, 2f, -2f, 3f, 4f)),
    VOKAL("Vokal jelas", listOf(-3f, -1f, 3f, 4f, 1f)),
    AKUSTIK("Akustik", listOf(3f, 1f, 1f, 2f, 3f)),
    MALAM("Malam", listOf(-5f, -1f, 1f, 0f, -4f));

    companion object {
        /** Preset yang angkanya sama persis, atau null = diatur sendiri. */
        fun of(gains: List<Float>): EqPreset? =
            entries.firstOrNull { p -> p.gains.size == gains.size && p.gains.indices.all { abs(p.gains[it] - gains[it]) < 0.05f } }
    }
}

/** Koefisien satu filter orde dua (rumus Audio EQ Cookbook, Robert Bristow-Johnson), a0 sudah dibagi habis. */
class Biquad(val b0: Double, val b1: Double, val b2: Double, val a1: Double, val a2: Double) {

    /** Penguatan pada [hz], dalam dB. */
    fun responseDb(hz: Float, rate: Int): Double {
        val w = 2 * PI * hz / rate
        val c1 = cos(w); val s1 = sin(w); val c2 = cos(2 * w); val s2 = sin(2 * w)
        val nr = b0 + b1 * c1 + b2 * c2; val ni = -(b1 * s1 + b2 * s2)
        val dr = 1 + a1 * c1 + a2 * c2; val di = -(a1 * s1 + a2 * s2)
        return 10 * log10((nr * nr + ni * ni) / (dr * dr + di * di))
    }

    companion object {
        fun peaking(hz: Float, db: Float, q: Double, rate: Int): Biquad {
            val a = 10.0.pow(db / 40.0)
            val w = 2 * PI * hz / rate
            val alpha = sin(w) / (2 * q)
            val a0 = 1 + alpha / a
            return Biquad((1 + alpha * a) / a0, -2 * cos(w) / a0, (1 - alpha * a) / a0, -2 * cos(w) / a0, (1 - alpha / a) / a0)
        }

        fun lowShelf(hz: Float, db: Float, rate: Int): Biquad = shelf(hz, db, rate, 1.0)

        fun highShelf(hz: Float, db: Float, rate: Int): Biquad = shelf(hz, db, rate, -1.0)

        /** [side] 1 = rak rendah, -1 = rak tinggi (hanya tanda cosinus yang berbeda). */
        private fun shelf(hz: Float, db: Float, rate: Int, side: Double): Biquad {
            val a = 10.0.pow(db / 40.0)
            val w = 2 * PI * hz / rate
            val c = cos(w) * side
            val beta = 2 * sqrt(a) * sin(w) / 2 * sqrt(2.0)
            val a0 = (a + 1) + (a - 1) * c + beta
            return Biquad(
                b0 = a * ((a + 1) - (a - 1) * c + beta) / a0,
                b1 = side * 2 * a * ((a - 1) - (a + 1) * c) / a0,
                b2 = a * ((a + 1) - (a - 1) * c - beta) / a0,
                a1 = side * -2 * ((a - 1) + (a + 1) * c) / a0,
                a2 = ((a + 1) + (a - 1) * c - beta) / a0
            )
        }
    }
}

/** Rangkaian filter untuk satu setelan pada satu laju sampel. */
class EqChain private constructor(val filters: List<Biquad>, val rate: Int, val preGain: Float) {

    fun responseDb(hz: Float): Float = filters.sumOf { it.responseDb(hz, rate) }.toFloat()

    companion object {
        fun build(p: EqParams, rate: Int): EqChain {
            if (p.isFlat) return EqChain(emptyList(), rate, 1f)
            val list = ArrayList<Biquad>()
            val top = rate * 0.45f
            EqParams.BANDS_HZ.forEachIndexed { i, hz ->
                val db = p.gainsDb.getOrElse(i) { 0f }.coerceIn(-EqParams.MAX_DB, EqParams.MAX_DB)
                if (hz >= rate / 2f) return@forEachIndexed
                // Pita 0 dB tetap dipasang (tidak mengubah suara) supaya jumlah filter tetap saat slider digeser.
                list += when (i) {
                    0 -> Biquad.lowShelf(110f, db, rate)
                    EqParams.BANDS_HZ.lastIndex -> Biquad.highShelf(min(7_500f, top), db, rate)
                    else -> Biquad.peaking(hz, db, 0.85, rate)
                }
            }
            list += Biquad.lowShelf(85f, p.bassDb.coerceIn(0f, EqParams.MAX_DB), rate)
            // Suara yang dinaikkan bisa pecah: volume dasar diturunkan setengah dari kenaikan tertinggi,
            // sisanya ditahan pembatas halus ([softLimit]).
            var peak = 0.0
            var hz = 30f
            while (hz < top) {
                peak = maxOf(peak, list.sumOf { it.responseDb(hz, rate) })
                hz *= 1.12f
            }
            return EqChain(list, rate, 10.0.pow(-peak * 0.5 / 20.0).toFloat())
        }
    }
}

/** Menjalankan [EqChain] pada sampel bersisipan. Hanya dipakai satu thread (thread audio). */
class EqEngine(private val channels: Int, private val rate: Int) {
    private var chain: EqChain = EqChain.build(EqParams(), rate)
    private var params: EqParams = EqParams()
    private var z1 = DoubleArray(0)
    private var z2 = DoubleArray(0)

    val isFlat: Boolean get() = chain.filters.isEmpty()

    fun setParams(p: EqParams) {
        if (p == params) return
        params = p
        val next = EqChain.build(p, rate)
        // Memori filter dipertahankan selama jumlahnya sama supaya geseran slider tidak berbunyi "klik".
        if (next.filters.size != chain.filters.size) resize(next.filters.size)
        chain = next
    }

    /** Lupakan suara sebelumnya (setelah seek / ganti lagu). */
    fun reset() = resize(chain.filters.size)

    private fun resize(filters: Int) {
        z1 = DoubleArray(filters * channels)
        z2 = DoubleArray(filters * channels)
    }

    /** Satu sampel (-1..1) untuk kanal [ch]. Hasilnya bisa melewati 1: batasi dengan [softLimit]. */
    fun process(x: Float, ch: Int): Float {
        val fs = chain.filters
        var v = (x * chain.preGain).toDouble()
        for (i in fs.indices) {
            val f = fs[i]
            val k = i * channels + ch
            val y = f.b0 * v + z1[k]
            z1[k] = f.b1 * v - f.a1 * y + z2[k]
            z2[k] = f.b2 * v - f.a2 * y
            v = y
        }
        return v.toFloat()
    }

    /** Angka sangat kecil yang tersisa di filter memperlambat prosesor; dibuang tiap akhir potongan. */
    fun flushTiny() {
        for (i in z1.indices) {
            if (abs(z1[i]) < 1e-12) z1[i] = 0.0
            if (abs(z2[i]) < 1e-12) z2[i] = 0.0
        }
    }
}

private const val KNEE = 0.82f

/** Lurus sampai 0,82 lalu melengkung halus menuju 1 (tidak pernah melewatinya), jadi suara keras tidak pecah. */
fun softLimit(x: Float): Float {
    val a = abs(x)
    if (a <= KNEE) return x
    val over = (a - KNEE) / (1f - KNEE)
    val y = KNEE + (1f - KNEE) * (over / (1f + over))
    return if (x < 0f) -y else y
}
