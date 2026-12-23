package id.hpdealfinder.music.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Suara alam yang dihitung sendiri oleh aplikasi: tanpa file rekaman, tanpa internet, tidak pernah berulang. */
enum class AmbientSound(val label: String) {
    RAIN("Hujan"),
    WAVES("Ombak"),
    RIVER("Sungai"),
    WIND("Angin"),
    FIRE("Api unggun"),
    CRICKETS("Jangkrik"),
    THUNDER("Guntur jauh"),
    FAN("Kipas angin")
}

/** Campuran siap pakai. */
enum class AmbientScene(val label: String, val levels: Map<AmbientSound, Float>) {
    HUJAN_MALAM("Hujan malam", mapOf(AmbientSound.RAIN to 0.7f, AmbientSound.THUNDER to 0.5f, AmbientSound.CRICKETS to 0.15f)),
    PANTAI("Pantai", mapOf(AmbientSound.WAVES to 0.8f, AmbientSound.WIND to 0.25f)),
    KEMAH("Kemah", mapOf(AmbientSound.FIRE to 0.75f, AmbientSound.CRICKETS to 0.35f, AmbientSound.WIND to 0.2f)),
    SAWAH("Sawah", mapOf(AmbientSound.RIVER to 0.55f, AmbientSound.CRICKETS to 0.4f)),
    TIDUR("Tidur nyenyak", mapOf(AmbientSound.FAN to 0.8f, AmbientSound.RAIN to 0.25f))
}

/** Bilangan acak cepat (xorshift) untuk thread audio. */
internal class NoiseGen(seed: Int) {
    private var s = if (seed == 0) 0x1F123BB5 else seed

    /** -1..1 */
    fun next(): Float {
        s = s xor (s shl 13)
        s = s xor (s ushr 17)
        s = s xor (s shl 5)
        return s * 4.656613e-10f
    }

    /** 0..1 */
    fun unit(): Float = (next() + 1f) * 0.5f

    fun between(a: Float, b: Float): Float = a + (b - a) * unit()
}

/** Penyaring satu kutub: meloloskan nada di bawah [hz]. */
private class LowPass(rate: Int, hz: Float) {
    private val a = 1f - exp(-2f * PI.toFloat() * hz / rate)
    var y = 0f
    fun run(x: Float): Float { y += a * (x - y); return y }
}

/** Derau merah muda (energi sama di tiap oktaf), rumus hemat Paul Kellet. */
private class Pink(seed: Int) {
    private val n = NoiseGen(seed)
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f
    fun next(): Float {
        val w = n.next()
        b0 = 0.99765f * b0 + w * 0.0990460f
        b1 = 0.96300f * b1 + w * 0.2965164f
        b2 = 0.57000f * b2 + w * 1.0526913f
        return (b0 + b1 + b2 + w * 0.1848f) * 0.25f
    }
}

/** Penyaring pita yang titik tengahnya boleh digeser terus-menerus (Chamberlin). */
private class BandPass(private val rate: Int, private val damp: Float) {
    private var f = 0f
    private var low = 0f
    private var band = 0f
    fun tune(hz: Float) { f = 2f * sin(PI.toFloat() * min(hz, rate / 7f) / rate) }
    fun run(x: Float): Float {
        low += f * band
        val high = x - low - damp * band
        band += f * high
        return band
    }
}

/** Nilai yang mengembara pelan antara [lo] dan [hi]; dihitung sekali tiap blok. */
private class Drift(private val rate: Int, seed: Int, private val lo: Float, private val hi: Float, private val seconds: Float) {
    private val n = NoiseGen(seed)
    private var goal = n.between(lo, hi)
    var value = n.between(lo, hi)
        private set
    private var left = 0
    fun advance(frames: Int): Float {
        left -= frames
        if (left <= 0) {
            goal = n.between(lo, hi)
            left = (rate * seconds * n.between(0.5f, 1.5f)).toInt()
        }
        value += (goal - value) * (1f - exp(-frames / (rate * seconds * 0.45f)))
        return value
    }
}

/** Kumpulan bunyi pendek yang meluruh (tetes hujan, gelembung air): gelombang sinus dengan nada bergeser. */
private class Droplets(private val rate: Int, seed: Int, private val count: Int) {
    private val n = NoiseGen(seed)
    private val phase = FloatArray(count)
    private val step = FloatArray(count)
    private val glide = FloatArray(count)
    private val amp = FloatArray(count)
    private val fall = FloatArray(count)
    private val pan = FloatArray(count)
    private var at = 0

    fun spawn(hz: Float, decayMs: Float, level: Float, rise: Float = 0f) {
        val i = at
        at = (at + 1) % count
        phase[i] = 0f
        step[i] = 2f * PI.toFloat() * hz / rate
        glide[i] = 1f + rise / rate
        amp[i] = level
        fall[i] = exp(-1f / (rate * decayMs / 1000f))
        pan[i] = n.unit()
    }

    fun render(l: FloatArray, r: FloatArray, from: Int, to: Int) {
        for (i in 0 until count) {
            var a = amp[i]
            if (a < 1e-4f) continue
            var p = phase[i]; var s = step[i]
            val gl = 1f - pan[i]; val gr = pan[i]
            for (k in from until to) {
                val v = sin(p) * a
                l[k] += v * gl
                r[k] += v * gr
                p += s
                s *= glide[i]
                a *= fall[i]
            }
            phase[i] = if (p > TWO_PI) p % TWO_PI else p
            step[i] = s; amp[i] = a
        }
    }
}

private val TWO_PI = (2.0 * PI).toFloat()

/** Satu suara alam: MENAMBAHKAN [n] sampel stereo ke [l] dan [r] (blok kecil, paling banyak [AmbientMixer.BLOCK]). */
internal abstract class AmbientVoice(protected val rate: Int) {
    abstract fun add(l: FloatArray, r: FloatArray, n: Int)
}

private class RainVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    private val nl = NoiseGen(seed); private val nr = NoiseGen(seed * 31 + 7); private val rnd = NoiseGen(seed * 17 + 3)
    private val hl = LowPass(rate, 700f); private val hr = LowPass(rate, 700f)
    private val tl = LowPass(rate, 6_500f); private val tr = LowPass(rate, 6_500f)
    private val bl = Pink(seed + 11); private val br = Pink(seed + 12)
    private val bodyL = LowPass(rate, 420f); private val bodyR = LowPass(rate, 420f)
    private val strength = Drift(rate, seed + 5, 0.75f, 1.2f, 5f)
    private val drops = Droplets(rate, seed + 9, 14)

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        val g = strength.advance(n)
        // Tetes yang jatuh dekat: rata-rata 45 per detik.
        if (rnd.unit() < 45f * n / rate) {
            val u = rnd.unit()
            drops.spawn(rnd.between(1_100f, 4_800f), rnd.between(1.6f, 7f), u * u * u * 0.55f)
        }
        for (i in 0 until n) {
            val a = tl.run(nl.next()); val b = tr.run(nr.next())
            l[i] += (a - hl.run(a)) * 0.30f * g + bodyL.run(bl.next()) * 0.35f
            r[i] += (b - hr.run(b)) * 0.30f * g + bodyR.run(br.next()) * 0.35f
        }
        drops.render(l, r, 0, n)
    }
}

private class WavesVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    /** Satu ombak: naik perlahan, pecah, lalu buih yang surut. */
    private inner class Wave(seed: Int, start: Float) {
        private val rnd = NoiseGen(seed)
        private val pl = Pink(seed + 1); private val pr = Pink(seed + 2)
        private val wl = NoiseGen(seed + 3); private val wr = NoiseGen(seed + 4)
        private val fl = LowPass(rate, 1_800f); private val fr = LowPass(rate, 1_800f)
        private var lpL = 0f; private var lpR = 0f
        private var t = start
        private var period = rnd.between(10f, 15f)
        private var size = rnd.between(0.6f, 1f)
        private var pan = rnd.between(0.3f, 0.7f)

        fun add(l: FloatArray, r: FloatArray, n: Int) {
            t += n / (rate * period)
            if (t >= 1f) {
                t -= 1f
                period = rnd.between(10f, 15f); size = rnd.between(0.55f, 1f); pan = rnd.between(0.25f, 0.75f)
            }
            // Badan ombak memuncak di 42% waktunya; buih menyusul dan surut lebih lama. Ujungnya nol agar tidak "klik".
            val ends = min(1f, min(t, 1f - t) * 12f)
            val swell = bump(t, 0.42f, 0.15f) * ends
            val foam = bump(t, 0.47f, if (t < 0.47f) 0.05f else 0.17f) * ends
            val a = 1f - exp(-2f * PI.toFloat() * (180f + 2_600f * swell * swell) / rate)
            val body = 1.25f * swell * size
            val hiss = 0.17f * foam * size
            val gl = 1.2f - pan * 0.8f; val gr = 0.4f + pan * 0.8f
            for (i in 0 until n) {
                lpL += a * (pl.next() - lpL); lpR += a * (pr.next() - lpR)
                val nl = wl.next(); val nr = wr.next()
                l[i] += (lpL * body + (nl - fl.run(nl)) * hiss) * gl
                r[i] += (lpR * body + (nr - fr.run(nr)) * hiss) * gr
            }
        }
    }

    private val waves = arrayOf(Wave(seed, 0.15f), Wave(seed * 7 + 1, 0.65f))
    private val dl = Pink(seed + 40); private val dr = Pink(seed + 41)
    private val deepL = LowPass(rate, 130f); private val deepR = LowPass(rate, 130f)

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        for (w in waves) w.add(l, r, n)
        for (i in 0 until n) {
            l[i] += deepL.run(dl.next()) * 0.3f
            r[i] += deepR.run(dr.next()) * 0.3f
        }
    }
}

private class RiverVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    private val pl = Pink(seed); private val pr = Pink(seed + 1); private val rnd = NoiseGen(seed + 2)
    private val hl = LowPass(rate, 260f); private val hr = LowPass(rate, 260f)
    private val tl = LowPass(rate, 2_300f); private val tr = LowPass(rate, 2_300f)
    private val flow = Drift(rate, seed + 3, 0.8f, 1.15f, 3f)
    private val bubbles = Droplets(rate, seed + 4, 18)

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        val g = flow.advance(n) * 0.58f
        // Gelembung air: nadanya naik sedikit sebelum hilang.
        if (rnd.unit() < 32f * n / rate) {
            val u = rnd.unit()
            bubbles.spawn(rnd.between(380f, 1_500f), rnd.between(9f, 38f), 0.02f + u * u * 0.16f, rise = rnd.between(1f, 9f))
        }
        for (i in 0 until n) {
            val a = tl.run(pl.next()); val b = tr.run(pr.next())
            l[i] += (a - hl.run(a)) * g
            r[i] += (b - hr.run(b)) * g
        }
        bubbles.render(l, r, 0, n)
    }
}

private class WindVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    private val pl = Pink(seed); private val pr = Pink(seed + 1)
    private val low = BandPass(rate, 0.55f); private val high = BandPass(rate, 0.35f)
    private val lowR = BandPass(rate, 0.55f); private val highR = BandPass(rate, 0.35f)
    private val tone = Drift(rate, seed + 2, 190f, 420f, 3.5f)
    private val howl = Drift(rate, seed + 3, 480f, 900f, 2.6f)
    private val gust = Drift(rate, seed + 4, 0.25f, 1.15f, 2.8f)
    private val side = Drift(rate, seed + 5, 0.7f, 1.3f, 4f)

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        val c = tone.advance(n); val h = howl.advance(n)
        low.tune(c); lowR.tune(c * 1.07f); high.tune(h); highR.tune(h * 0.94f)
        val g = gust.advance(n)
        val a = 0.55f * (0.35f + g); val b = 0.22f * g * g
        val pan = side.advance(n)
        for (i in 0 until n) {
            val x = pl.next(); val y = pr.next()
            l[i] += (low.run(x) * a + high.run(x) * b) * pan
            r[i] += (lowR.run(y) * a + highR.run(y) * b) * (2f - pan)
        }
    }
}

private class FireVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    private val pl = Pink(seed); private val pr = Pink(seed + 1); private val rnd = NoiseGen(seed + 2)
    private val nz = NoiseGen(seed + 3)
    private val rl = LowPass(rate, 150f); private val rr = LowPass(rate, 150f)
    private val softL = LowPass(rate, 900f); private val softR = LowPass(rate, 900f)
    private val flicker = Drift(rate, seed + 4, 0.55f, 1.3f, 0.35f)
    private val busy = Drift(rate, seed + 5, 4f, 20f, 2.2f)

    private val count = 8
    private val amp = FloatArray(count); private val fall = FloatArray(count); private val pan = FloatArray(count)
    private val filters = Array(count) { BandPass(rate, 0.6f) }
    private var at = 0

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        val g = flicker.advance(n)
        // Letupan kayu: jumlahnya berubah-ubah, sebagian kecil jauh lebih keras.
        if (rnd.unit() < busy.advance(n) * n / rate) {
            val u = rnd.unit()
            amp[at] = 0.16f + u * u * u * u * 3.0f
            fall[at] = exp(-1f / (rate * rnd.between(0.0008f, 0.007f)))
            pan[at] = rnd.between(0.2f, 0.8f)
            filters[at].tune(rnd.between(1_100f, 5_200f))
            at = (at + 1) % count
        }
        for (i in 0 until n) {
            val a = pl.next(); val b = pr.next()
            l[i] += rl.run(a) * 0.55f * g + softL.run(a) * 0.20f
            r[i] += rr.run(b) * 0.55f * g + softR.run(b) * 0.20f
        }
        for (c in 0 until count) {
            var a = amp[c]
            if (a < 1e-4f) continue
            val f = filters[c]
            for (i in 0 until n) {
                val v = f.run(nz.next() * a)
                l[i] += v * (1f - pan[c])
                r[i] += v * pan[c]
                a *= fall[c]
            }
            amp[c] = a
        }
    }
}

private class CricketsVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    /** Satu jangkrik: deretan 3-5 "krik" pendek, jeda, lalu mengulang dengan irama sendiri. */
    private inner class Cricket(seed: Int, hz: Float, val pan: Float, val level: Float) {
        private val rnd = NoiseGen(seed)
        private var step = TWO_PI * hz / rate
        private var phase = 0f
        private var pulsesLeft = 0
        private var wait = (rate * rnd.between(0.1f, 1.2f)).toInt()
        private var t = 0
        private val on = (rate * 0.017f).toInt()
        private val gap = (rate * 0.019f).toInt()
        private val rest = rnd.between(0.35f, 0.75f)

        fun next(): Float {
            if (wait > 0) {
                wait--
                if (wait == 0) { pulsesLeft = 3 + (rnd.unit() * 2.99f).toInt(); t = 0 }
                return 0f
            }
            phase += step
            if (phase > TWO_PI) phase -= TWO_PI
            val v = if (t < on) {
                val e = sin(PI.toFloat() * t / on)
                sin(phase) * e * e
            } else 0f
            if (++t >= on + gap) {
                t = 0
                if (--pulsesLeft <= 0) wait = (rate * rest * rnd.between(0.85f, if (rnd.unit() < 0.08f) 5f else 1.2f)).toInt().coerceAtLeast(1)
            }
            return v * level
        }
    }

    private val crickets = arrayOf(
        Cricket(seed + 1, 4_350f, 0.22f, 0.20f),
        Cricket(seed + 2, 4_720f, 0.78f, 0.17f),
        Cricket(seed + 3, 4_050f, 0.55f, 0.09f),
        Cricket(seed + 4, 5_050f, 0.38f, 0.07f)
    )
    private val pl = Pink(seed + 6); private val pr = Pink(seed + 7)
    private val nl = LowPass(rate, 900f); private val nr = LowPass(rate, 900f)
    private var trill = 0f; private var beat = 0f
    private val farLevel = Drift(rate, seed + 8, 0f, 0.009f, 6f)

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        val farGain = farLevel.advance(n)
        for (i in 0 until n) {
            var a = nl.run(pl.next()) * 0.10f
            var b = nr.run(pr.next()) * 0.10f
            for (c in crickets) {
                val v = c.next()
                a += v * (1f - c.pan); b += v * c.pan
            }
            // Serangga jauh: nada panjang yang bergetar.
            trill += TWO_PI * 3_050f / rate; if (trill > TWO_PI) trill -= TWO_PI
            beat += TWO_PI * 42f / rate; if (beat > TWO_PI) beat -= TWO_PI
            val far = sin(trill) * (0.5f + 0.5f * sin(beat)) * farGain
            l[i] += a + far
            r[i] += b + far * 0.7f
        }
    }
}

private class ThunderVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    private val rnd = NoiseGen(seed)
    private val nl = NoiseGen(seed + 1); private val nr = NoiseGen(seed + 2)
    private val l1 = LowPass(rate, 95f); private val l2 = LowPass(rate, 95f)
    private val r1 = LowPass(rate, 95f); private val r2 = LowPass(rate, 95f)
    private val c1 = LowPass(rate, 480f); private val c2 = LowPass(rate, 480f)

    private var wait = rate * 3
    private var sinceStart = 0
    private val rolls = 6
    private val at = IntArray(rolls); private val amp = FloatArray(rolls); private val fall = FloatArray(rolls)
    private val env = FloatArray(rolls)
    private var crack = 0f
    private var crackFall = 0f
    private var smooth = 0f
    private var active = false

    private fun strike() {
        active = true
        sinceStart = 0
        val size = rnd.between(0.45f, 1f)
        for (i in 0 until rolls) {
            at[i] = if (i == 0) 0 else (rate * rnd.between(0.15f, 3.2f)).toInt()
            amp[i] = size * rnd.between(0.35f, 1f) * (if (i == 0) 1f else 0.8f)
            fall[i] = exp(-1f / (rate * rnd.between(0.35f, 1.5f)))
            env[i] = 0f
        }
        crack = size * rnd.between(0f, 0.5f)
        crackFall = exp(-1f / (rate * 0.12f))
        wait = (rate * rnd.between(16f, 38f)).toInt()
    }

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        wait -= n
        if (wait <= 0) strike()
        if (!active) return
        val attack = 1f - exp(-1f / (rate * 0.05f))
        var loudest = 0f
        for (i in 0 until n) {
            var e = 0f
            for (k in 0 until rolls) {
                if (sinceStart == at[k]) env[k] = amp[k]
                e += env[k]
                env[k] *= fall[k]
            }
            smooth += (e - smooth) * attack
            crack *= crackFall
            sinceStart++
            val a = nl.next(); val b = nr.next()
            // Pengeras HP tidak sanggup membunyikan nada sangat rendah, jadi sebagian gemuruh diberi nada tengah.
            val midL = c1.run(a); val midR = c2.run(b)
            l[i] += l2.run(l1.run(a)) * smooth * 5.2f + midL * (crack + smooth * 0.45f)
            r[i] += r2.run(r1.run(b)) * smooth * 5.2f + midR * (crack + smooth * 0.45f)
            if (smooth > loudest) loudest = smooth
        }
        if (sinceStart > rate * 4 && loudest < 0.002f) active = false
    }
}

private class FanVoice(rate: Int, seed: Int) : AmbientVoice(rate) {
    private val pl = Pink(seed); private val pr = Pink(seed + 1)
    private val tl = LowPass(rate, 750f); private val tr = LowPass(rate, 750f)
    private val speed = Drift(rate, seed + 2, 0.985f, 1.015f, 6f)
    private var p = 0f

    override fun add(l: FloatArray, r: FloatArray, n: Int) {
        // Empat bilah, sekitar 17 putaran per detik: dengung 68 Hz dengan sedikit getaran.
        val step = TWO_PI * 68f * speed.advance(n) / rate
        for (i in 0 until n) {
            p += step
            if (p > TWO_PI) p -= TWO_PI
            val hum = sin(p) * 0.035f + sin(p * 2f) * 0.014f + sin(p * 3f) * 0.006f
            val wob = 1f + 0.10f * sin(p)
            l[i] += tl.run(pl.next()) * 0.62f * wob + hum
            r[i] += tr.run(pr.next()) * 0.62f * wob + hum
        }
    }
}

/** Lengkung halus setinggi 1 di [center], lebar [width]. */
private fun bump(t: Float, center: Float, width: Float): Float {
    val d = (t - center) / width
    return exp(-d * d * 0.5f)
}

/**
 * Mencampur suara alam yang dinyalakan. [render] menghasilkan stereo; perubahan volume dihaluskan supaya
 * tidak berbunyi "klik". Suara yang volumenya nol tidak dihitung sama sekali. Hanya dipakai satu thread.
 */
class AmbientMixer(private val rate: Int, seed: Int = 20_261) {
    private val sounds = AmbientSound.entries
    private val seeds = IntArray(sounds.size) { seed + it * 1_009 }
    private val voices = arrayOfNulls<AmbientVoice>(sounds.size)
    private val gains = FloatArray(sounds.size)
    private val tmpL = FloatArray(BLOCK)
    private val tmpR = FloatArray(BLOCK)
    // Nada di bawah 40 Hz tidak terdengar tetapi menghabiskan ruang volume, jadi dibuang.
    private val subL = LowPass(rate, 40f)
    private val subR = LowPass(rate, 40f)

    /** Masih ada yang terdengar (termasuk yang sedang mengecil). */
    fun audible(targets: FloatArray): Boolean = gains.any { it > SILENT } || targets.any { it > SILENT }

    /** Isi [l] dan [r] (ditimpa) sebanyak [n] sampel; [targets] = volume 0..1 per suara, urut [AmbientSound]. */
    fun render(l: FloatArray, r: FloatArray, n: Int, targets: FloatArray) {
        l.fill(0f, 0, n)
        r.fill(0f, 0, n)
        val k = 1f - exp(-1f / (rate * 0.08f))
        for (s in sounds.indices) {
            val goal = targets.getOrElse(s) { 0f }.coerceIn(0f, 1f)
            if (goal <= SILENT && gains[s] <= SILENT) {
                gains[s] = 0f
                continue
            }
            val voice = voices[s] ?: create(sounds[s], rate, seeds[s]).also { voices[s] = it }
            var done = 0
            var g = gains[s]
            // Telinga menilai keras-pelan secara logaritmis: slider dikuadratkan supaya terasa rata.
            val aim = goal * goal
            while (done < n) {
                val m = min(BLOCK, n - done)
                tmpL.fill(0f, 0, m)
                tmpR.fill(0f, 0, m)
                voice.add(tmpL, tmpR, m)
                for (i in 0 until m) {
                    g += (aim - g) * k
                    l[done + i] += tmpL[i] * g
                    r[done + i] += tmpR[i] * g
                }
                done += m
            }
            gains[s] = if (abs(g) < SILENT && aim == 0f) 0f else g
        }
        for (i in 0 until n) {
            l[i] -= subL.run(l[i])
            r[i] -= subR.run(r[i])
        }
    }

    companion object {
        const val BLOCK = 128
        private const val SILENT = 1e-4f

        private fun create(s: AmbientSound, rate: Int, seed: Int): AmbientVoice = when (s) {
            AmbientSound.RAIN -> RainVoice(rate, seed)
            AmbientSound.WAVES -> WavesVoice(rate, seed)
            AmbientSound.RIVER -> RiverVoice(rate, seed)
            AmbientSound.WIND -> WindVoice(rate, seed)
            AmbientSound.FIRE -> FireVoice(rate, seed)
            AmbientSound.CRICKETS -> CricketsVoice(rate, seed)
            AmbientSound.THUNDER -> ThunderVoice(rate, seed)
            AmbientSound.FAN -> FanVoice(rate, seed)
        }
    }
}
