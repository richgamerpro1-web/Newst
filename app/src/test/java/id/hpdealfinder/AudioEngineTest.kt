package id.hpdealfinder

import id.hpdealfinder.music.audio.AmbientMixer
import id.hpdealfinder.music.audio.AmbientScene
import id.hpdealfinder.music.audio.AmbientSound
import id.hpdealfinder.music.audio.AudioTap
import id.hpdealfinder.music.audio.EqChain
import id.hpdealfinder.music.audio.EqEngine
import id.hpdealfinder.music.audio.EqParams
import id.hpdealfinder.music.audio.EqPreset
import id.hpdealfinder.music.audio.Fft
import id.hpdealfinder.music.audio.SleepTimer
import id.hpdealfinder.music.audio.SoundSettings
import id.hpdealfinder.music.audio.SpectrumAnalyzer
import id.hpdealfinder.music.audio.softLimit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/** Mesin suara yang ditulis sendiri: visualizer, equalizer, suara alam, dan timer tidur. Semua diukur dengan angka. */
class AudioEngineTest {
    private val rate = 44_100

    private fun sine(hz: Float, n: Int, amp: Float = 0.5f) = FloatArray(n) { amp * sin(2 * PI * hz * it / rate).toFloat() }

    private fun pcm16(mono: FloatArray): ByteBuffer = ByteBuffer.allocateDirect(mono.size * 4).order(ByteOrder.nativeOrder()).apply {
        for (v in mono) { val s = (v * 32767).toInt().toShort(); putShort(s); putShort(s) }
        flip()
    }

    private fun rms(x: FloatArray, from: Int = 0) = sqrt((from until x.size).sumOf { (x[it] * x[it]).toDouble() } / (x.size - from))

    /** Putar [signal] lewat penyadap dan panggil [each] tiap frame 60 fps, seperti layar sungguhan. */
    private fun play(signal: FloatArray, analyzer: SpectrumAnalyzer, tap: AudioTap, clock: LongArray, each: (Int) -> Unit = {}) {
        tap.onFormat(rate, 2, AudioTap.Pcm.INT16)
        val ahead = rate / 4 // pemutar mengisi 250 ms sebelum terdengar
        var fed = 0
        val step = rate / 60
        for (frame in 0 until signal.size / step) {
            val heard = frame * step
            while (fed < minOf(signal.size, heard + ahead)) {
                val end = minOf(signal.size, fed + 1024)
                tap.onPcm(pcm16(signal.copyOfRange(fed, end)), fed * 1_000_000L / rate)
                fed = end
            }
            tap.onAudible(heard * 1_000_000L / rate)
            clock[0] += 1_000_000_000L / 60
            tap.onAudible(heard * 1_000_000L / rate)
            analyzer.update(clock[0])
            each(frame)
        }
    }

    @Test fun fftFindsTheRightFrequency() {
        val n = 1024
        val re = FloatArray(n) { sin(2 * PI * 37 * it / n).toFloat() }
        val im = FloatArray(n)
        Fft(n).forward(re, im)
        val mag = FloatArray(n / 2) { sqrt(re[it] * re[it] + im[it] * im[it]) }
        assertEquals(37, mag.indices.maxByOrNull { mag[it] })
        assertEquals(n / 2f, mag[37], 1f)
        assertTrue(mag.withIndex().filter { it.index != 37 }.all { it.value < 0.5f })
    }

    @Test fun tapReturnsExactlyWhatIsAudibleNow() {
        val clock = longArrayOf(1_000L)
        val tap = AudioTap(capacity = 4_096, nanoTime = { clock[0] })
        tap.onFormat(rate, 2, AudioTap.Pcm.INT16)
        // Tanpa layar yang melihat, tidak ada yang disalin.
        tap.onPcm(pcm16(FloatArray(512) { 0.5f }), 0L)
        tap.acquire()
        val out = FloatArray(64)
        assertFalse(tap.read(out))
        // Tanda gergaji: nilai sampel = nomornya, jadi posisi yang salah langsung ketahuan.
        val ramp = FloatArray(10_000) { (it % 1000) / 1000f }
        for (i in ramp.indices step 500) tap.onPcm(pcm16(ramp.copyOfRange(i, i + 500)), i * 1_000_000L / rate)
        tap.onAudible(8_900L * 1_000_000L / rate)
        assertTrue(tap.read(out))
        assertEquals(ramp[8_899], out.last(), 0.003f)
        assertEquals(ramp[8_899 - 63], out.first(), 0.003f)
        // 10 ms kemudian (pemutar belum melapor lagi) bacaannya ikut maju 441 sampel.
        clock[0] += 10_000_000L
        assertTrue(tap.read(out))
        assertEquals(ramp[9_340], out.last(), 0.003f)
        // Bagian yang sudah tertimpa tidak boleh ditampilkan seolah-olah masih ada.
        tap.onAudible(1_000L * 1_000_000L / rate)
        assertFalse(tap.read(out))
        tap.release()
        assertFalse(tap.active)
    }

    @Test fun spectrumPutsBassLeftAndTrebleRight() {
        for ((hz, expected) in listOf(70f to 0.0..0.2, 1_000f to 0.4..0.65, 9_000f to 0.8..1.0)) {
            val clock = longArrayOf(0L)
            val tap = AudioTap(nanoTime = { clock[0] }).apply { acquire() }
            val spectrum = SpectrumAnalyzer(tap)
            play(sine(hz, rate), spectrum, tap, clock)
            val top = spectrum.bands.indices.maxByOrNull { spectrum.bands[it] }!! / (spectrum.bandCount - 1.0)
            assertTrue("$hz Hz jatuh di $top", top in expected)
            assertTrue(spectrum.bands.max() > 0.8f)
        }
    }

    @Test fun beatsFollowTheKickDrumAndIgnoreSteadyTones() {
        // Bas drum 120 BPM selama 8 detik di atas nada tetap = 16 ketukan.
        val n = rate * 8
        val gap = rate / 2
        val music = FloatArray(n) { i ->
            val t = (i % gap).toFloat() / rate
            0.6f * exp(-t * 18f) * sin(2 * PI * 62 * t).toFloat() + 0.08f * sin(2 * PI * 440 * i / rate).toFloat()
        }
        val clock = longArrayOf(0L)
        val tap = AudioTap(nanoTime = { clock[0] }).apply { acquire() }
        val spectrum = SpectrumAnalyzer(tap)
        var pulses = 0f
        play(music, spectrum, tap, clock) { pulses = maxOf(pulses, spectrum.pulse) }
        assertTrue("ketukan terdeteksi: ${spectrum.beats}", spectrum.beats in 14..17)
        assertEquals(1f, pulses, 0.05f)

        val steady = SpectrumAnalyzer(tap)
        play(sine(100f, rate * 4), steady, tap, clock)
        assertTrue("nada tetap bukan ketukan: ${steady.beats}", steady.beats <= 1)
        // Lagu dijeda: batang turun sampai layar boleh berhenti menggambar.
        tap.clear()
        repeat(180) { clock[0] += 1_000_000_000L / 60; steady.update(clock[0]) }
        assertTrue(steady.settled)
    }

    @Test fun equalizerChangesTheBandsItPromises() {
        val gains = listOf(6f, 0f, -6f, 0f, 4f)
        val params = EqParams(enabled = true, gainsDb = gains, bassDb = 0f)
        val chain = EqChain.build(params, rate)
        assertEquals(6f, chain.responseDb(40f), 1f)
        assertEquals(-6f, chain.responseDb(910f), 1.2f)
        assertEquals(4f, chain.responseDb(14_000f), 1f)
        // Ukur dengan nada sungguhan: hasilnya sama dengan rumusnya.
        for (hz in listOf(50f, 910f, 13_000f)) {
            val engine = EqEngine(1, rate).apply { setParams(params) }
            val x = sine(hz, rate / 2, 0.1f)
            val y = FloatArray(x.size) { engine.process(x[it], 0) }
            val measured = 20 * log10(rms(y, rate / 10) / rms(x, rate / 10))
            assertEquals("$hz Hz", chain.responseDb(hz) + 20 * log10(chain.preGain), measured.toFloat(), 0.2f)
        }
    }

    @Test fun flatEqualizerIsUntouchedAndLoudMusicNeverClips() {
        assertTrue(EqEngine(2, rate).isFlat)
        assertTrue(EqEngine(2, rate).apply { setParams(EqParams(enabled = false, gainsDb = EqPreset.ROCK.gains)) }.isFlat)
        for (preset in EqPreset.entries) for (r in listOf(8_000, 22_050, 44_100, 48_000)) {
            val engine = EqEngine(2, r).apply { setParams(EqParams(true, preset.gains, 12f)) }
            var peak = 0f
            for (i in 0 until r) for (c in 0..1) {
                val y = softLimit(engine.process(if ((i / 40) % 2 == 0) 0.99f else -0.99f, c))
                assertFalse(y.isNaN())
                peak = maxOf(peak, abs(y))
            }
            assertTrue("${preset.label} $r Hz puncak $peak", peak < 1f)
        }
        assertEquals(0.5f, softLimit(0.5f), 0f)
        assertTrue(softLimit(9f) < 1f && softLimit(-9f) > -1f)
    }

    @Test fun movingTheSliderDoesNotClick() {
        val engine = EqEngine(1, rate)
        engine.setParams(EqParams(true, listOf(1f, 0f, 0f, 0f, 0f)))
        val x = sine(200f, rate, 0.3f)
        var previous = 0f
        var jump = 0f
        for (i in x.indices) {
            if (i % 2_000 == 0) engine.setParams(EqParams(true, listOf(1f + i / 5_000f, 0f, 0f, 0f, 0f)))
            val y = engine.process(x[i], 0)
            if (i > 0) jump = maxOf(jump, abs(y - previous))
            previous = y
        }
        // Nada 200 Hz sendiri berubah paling banyak ~0,0085 per sampel; lompatan "klik" jauh di atas itu.
        assertTrue("lompatan $jump", jump < 0.03f)
    }

    @Test fun everyAmbientSoundIsAudibleBalancedAndSafe() {
        for (sound in AmbientSound.entries) {
            val mixer = AmbientMixer(rate)
            val levels = FloatArray(AmbientSound.entries.size).also { it[sound.ordinal] = 1f }
            val n = rate / 10
            val l = FloatArray(n); val r = FloatArray(n)
            var energy = 0.0; var peak = 0f; var count = 0; var same = 0.0
            // Guntur datang sesekali, jadi diukur lebih lama.
            repeat(if (sound == AmbientSound.THUNDER) 200 else 80) { block ->
                mixer.render(l, r, n, levels)
                for (i in 0 until n) {
                    assertFalse("${sound.label} NaN", l[i].isNaN() || r[i].isNaN())
                    peak = maxOf(peak, abs(l[i]), abs(r[i]))
                    if (block >= 10) { energy += l[i] * l[i] + r[i] * r[i]; same += l[i] * r[i]; count += 2 }
                }
            }
            val db = 10 * log10(energy / count)
            assertTrue("${sound.label} rata-rata $db dB", db in -34.0..-11.0)
            assertTrue("${sound.label} puncak $peak", peak < 3.2f)
            // Kiri dan kanan berbeda supaya terasa lapang di headset.
            assertTrue("${sound.label} mono", same / (energy / 2) < 0.6)
        }
    }

    @Test fun ambientFadesInAndOutWithoutClicksAndStopsWorking() {
        val mixer = AmbientMixer(rate)
        val on = FloatArray(AmbientSound.entries.size).also { it[AmbientSound.FAN.ordinal] = 1f }
        val off = FloatArray(AmbientSound.entries.size)
        assertFalse(mixer.audible(off))
        val n = rate / 100
        val l = FloatArray(n); val r = FloatArray(n)
        mixer.render(l, r, n, on)
        assertTrue("mulai dari hening", abs(l[0]) < 0.01f && rms(l) < 0.12)
        repeat(100) { mixer.render(l, r, n, on) }
        val loud = rms(l)
        mixer.render(l, r, n, off)
        assertTrue("mengecil perlahan, tidak terputus", rms(l) > loud * 0.4)
        repeat(200) { mixer.render(l, r, n, off) }
        assertFalse(mixer.audible(off))
        assertEquals(0.0, rms(l), 1e-4)
    }

    @Test fun settingsKeepAmbientMixAndDescribeIt() {
        val s = SoundSettings()
        assertEquals(AmbientScene.HUJAN_MALAM, s.scene)
        assertEquals("Hujan + Jangkrik + Guntur jauh", s.ambientSummary)
        val custom = s.withLevel(AmbientSound.RAIN, 0.01f).withLevel(AmbientSound.FIRE, 2f)
        assertNull(custom.scene)
        assertEquals(0f, custom.level(AmbientSound.RAIN), 0f)
        assertEquals(1f, custom.level(AmbientSound.FIRE), 0f)
        assertEquals(1f, custom.levels()[AmbientSound.FIRE.ordinal], 0f)
        assertEquals(1.15f, s.withSpeed(1.15f).speed, 1e-4f)
        assertEquals(2f, s.withSpeed(9f).speed, 0f)
        assertEquals(2f, s.copy(semitones = 12).pitch, 1e-4f)
        assertEquals(EqPreset.ROCK, EqPreset.of(EqPreset.ROCK.gains))
        assertNull(EqPreset.of(listOf(1f, 9f, 0f, 0f, 0f)))
    }

    @Test fun sleepTimerFadesSmoothly() {
        assertEquals(1f, SleepTimer.volumeAt(SleepTimer.FADE_MS + 1), 0f)
        assertEquals(0f, SleepTimer.volumeAt(0), 0f)
        val steps = (20 downTo 0).map { SleepTimer.volumeAt(it * 1_000L) }
        assertTrue(steps.zipWithNext().all { (a, b) -> b <= a && a - b < 0.09f })
        assertEquals("12 menit lagi", SleepTimer.leftText(11 * 60_000L + 5_000))
        assertEquals("45 detik lagi", SleepTimer.leftText(44_200))
    }
}
