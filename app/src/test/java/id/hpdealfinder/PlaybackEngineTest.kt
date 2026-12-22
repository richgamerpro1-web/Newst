package id.hpdealfinder

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import id.hpdealfinder.music.AMBIENT_URI
import id.hpdealfinder.music.MusicMediaSourceFactory
import id.hpdealfinder.music.audio.AmbientSound
import id.hpdealfinder.music.audio.AudioTap
import id.hpdealfinder.music.audio.EqParams
import id.hpdealfinder.music.audio.MusicRenderersFactory
import id.hpdealfinder.music.audio.SoundProcessor
import id.hpdealfinder.music.audio.SpectrumAnalyzer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAudioTrack
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * ExoPlayer sungguhan dengan jalur suara buatan sendiri, dijalankan di simulator Android (Robolectric):
 * yang diperiksa adalah byte yang benar-benar ditulis ke AudioTrack.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaybackEngineTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sound = SoundProcessor()
    private val tap = AudioTap()
    private val written = java.io.ByteArrayOutputStream()
    private val listener = ShadowAudioTrack.OnAudioDataWrittenListener { _, data, _ -> synchronized(written) { written.write(data) } }
    private var player: ExoPlayer? = null

    @After fun tearDown() {
        ShadowAudioTrack.removeAudioDataListener(listener)
        player?.release()
    }

    /** Mainkan [item] sampai sedikitnya [samples] sampel tertulis (berkas dibaca thread lain, jadi ditunggu sungguhan). */
    private fun play(item: MediaItem, samples: Int): ExoPlayer {
        ShadowAudioTrack.addAudioDataListener(listener)
        // AudioTrack simulator langsung menelan semua data, jadi aliran 24 jam harus dipendekkan di sini.
        val p = ExoPlayer.Builder(context, MusicRenderersFactory(context, sound, tap), MusicMediaSourceFactory(context, 4_000_000L)).build()
        player = p
        p.setMediaItem(item)
        p.prepare()
        p.play()
        val giveUp = System.nanoTime() + 20_000_000_000L
        while (output().size < samples && p.playerError == null && System.nanoTime() < giveUp) {
            run(p, 50)
            Thread.sleep(5)
        }
        return p
    }

    private fun run(p: ExoPlayer, millis: Long) {
        repeat((millis / 10).toInt()) {
            shadowOf(p.playbackLooper).idleFor(Duration.ofMillis(10))
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    /** Sampel yang ditulis ke AudioTrack, -1..1. */
    private fun output(): FloatArray {
        val bytes = synchronized(written) { written.toByteArray() }
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray(b.remaining()) { b.get(it) / 32768f }
    }

    private fun rms(x: FloatArray) = if (x.isEmpty()) 0.0 else sqrt(x.sumOf { (it * it).toDouble() } / x.size)

    /** Berkas WAV stereo 16-bit berisi satu nada. */
    private fun wav(hz: Float, seconds: Int, amp: Float): File {
        val rate = 44_100
        val frames = rate * seconds
        val data = ByteBuffer.allocate(44 + frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        data.put("RIFF".toByteArray()).putInt(36 + frames * 4).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(rate).putInt(rate * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(frames * 4)
        for (i in 0 until frames) { val s = (amp * 32767 * sin(2 * PI * hz * i / rate)).toInt().toShort(); data.putShort(s).putShort(s) }
        return File.createTempFile("nada", ".wav", context.cacheDir).apply { writeBytes(data.array()) }
    }

    private fun item(f: File) = MediaItem.fromUri(android.net.Uri.fromFile(f))

    @Test fun musicPassesThroughUntouchedAndReachesTheVisualizer() {
        tap.acquire()
        val p = play(item(wav(440f, 3, 0.5f)), 60_000)
        assertNull(p.playerError?.stackTraceToString(), p.playerError)
        val out = output()
        assertTrue("sampel ${out.size}", out.size > 20_000)
        // Equalizer mati = byte persis sama dengan berkasnya (setelah 40 ms pertama yang memang dinaikkan halus oleh ExoPlayer).
        for (i in 3_528 until 20_000 step 2) {
            val expected = (0.5f * 32767 * sin(2 * PI * 440 * (i / 2) / 44_100)).toInt().toShort() / 32768f
            assertEquals(expected, out[i], 0f)
        }
        val spectrum = SpectrumAnalyzer(tap)
        var live = false
        repeat(10) { run(p, 20); live = spectrum.update(System.nanoTime()) || live }
        assertTrue("visualizer menerima suara", live)
        assertTrue(spectrum.bands.max() > 0.3f)
    }

    @Test fun equalizerReallyChangesTheSound() {
        sound.eq = EqParams(enabled = true, gainsDb = listOf(-12f, 0f, 0f, 0f, 0f))
        play(item(wav(50f, 2, 0.5f)), 60_000)
        val quiet = rms(output().drop(8_000).toFloatArray())
        assertTrue("bas dipotong: $quiet", quiet in 0.05..0.16) // tanpa EQ = 0,354
    }

    @Test fun ambientPlaysOverASilentStream() {
        val rain = FloatArray(AmbientSound.entries.size).also { it[AmbientSound.RAIN.ordinal] = 1f }
        sound.ambient = rain
        val p = play(MediaItem.fromUri(AMBIENT_URI), 60_000)
        assertNull(p.playerError?.stackTraceToString(), p.playerError)
        assertEquals(4_000L, p.duration)
        val out = output()
        assertTrue("sampel ${out.size}", out.size > 60_000)
        val tail = out.copyOfRange(out.size / 2, out.size)
        assertTrue("hujan terdengar: ${rms(tail)}", rms(tail) in 0.08..0.3)
        assertTrue(out.none { abs(it) >= 1f })
    }

    @Test fun ambientIsAddedUnderMusicAndSilentWhenOff() {
        sound.ambient = FloatArray(AmbientSound.entries.size).also { it[AmbientSound.FAN.ordinal] = 1f }
        val song = wav(1_000f, 2, 0.2f)
        play(item(song), 60_000)
        val mixed = rms(output().drop(20_000).toFloatArray())
        assertTrue("nada 0,141 + kipas: $mixed", mixed in 0.18..0.4)

        player?.release()
        synchronized(written) { written.reset() }
        sound.ambient = SoundProcessor.NO_AMBIENT
        play(MediaItem.fromUri(AMBIENT_URI), 60_000)
        assertTrue(output().isNotEmpty())
        assertEquals(0.0, rms(output()), 0.0)
    }
}
