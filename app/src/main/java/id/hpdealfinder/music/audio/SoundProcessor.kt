package id.hpdealfinder.music.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Pengolah suara pemutar: equalizer lalu suara alam dicampurkan di bawah lagu. Bila keduanya mati, suara
 * diteruskan persis apa adanya. Setelan boleh diganti dari thread mana pun; terdengar dalam sekejap.
 */
@OptIn(UnstableApi::class)
class SoundProcessor : BaseAudioProcessor() {
    @Volatile var eq: EqParams = EqParams()

    /** Volume 0..1 per [AmbientSound]; kosong = tidak ada suara alam. */
    @Volatile var ambient: FloatArray = NO_AMBIENT

    private var engine: EqEngine? = null
    private var mixer: AmbientMixer? = null
    private var rate = 0
    private var channels = 0
    private val left = FloatArray(BLOCK)
    private val right = FloatArray(BLOCK)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        val out = replaceOutputBuffer(bytes)
        val eqEngine = engine
        val levels = ambient
        eqEngine?.setParams(eq)
        val mix = mixer?.takeIf { it.audible(levels) }
        if (eqEngine == null || (eqEngine.isFlat && mix == null)) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        var frames = bytes / (2 * channels)
        while (frames > 0) {
            val n = min(frames, BLOCK)
            mix?.render(left, right, n, levels)
            for (i in 0 until n) for (c in 0 until channels) {
                var v = eqEngine.process(inputBuffer.getShort() / 32768f, c)
                if (mix != null) v += when {
                    channels == 1 -> (left[i] + right[i]) * 0.5f
                    c == 0 -> left[i]
                    c == 1 -> right[i]
                    else -> 0f
                }
                out.putShort((softLimit(v) * 32767f).toInt().toShort())
            }
            frames -= n
        }
        inputBuffer.position(inputBuffer.limit())
        eqEngine.flushTiny()
        out.flip()
    }

    override fun onFlush() {
        val format = inputAudioFormat
        if (format.sampleRate <= 0 || format.channelCount <= 0) return
        if (format.sampleRate == rate && format.channelCount == channels && engine != null) {
            engine?.reset()
            return
        }
        // Suara alam melanjutkan yang tadi bila laju sampelnya sama (mis. hanya ganti lagu).
        if (format.sampleRate != rate || mixer == null) mixer = AmbientMixer(format.sampleRate)
        rate = format.sampleRate
        channels = format.channelCount
        engine = EqEngine(channels, rate)
    }

    override fun onReset() {
        engine = null
        mixer = null
        rate = 0
        channels = 0
    }

    companion object {
        val NO_AMBIENT = FloatArray(0)
        private const val BLOCK = 512
    }
}

/** Meneruskan suara ke [AudioSink] asli sambil menyalinnya ke [AudioTap] untuk visualizer. */
@OptIn(UnstableApi::class)
internal class TapAudioSink(sink: AudioSink, private val tap: AudioTap) : ForwardingAudioSink(sink) {
    /** Potongan yang sudah disalin tetapi belum habis diterima pemutar (akan dikirim ulang). */
    private var copied: ByteBuffer? = null

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
        copied = null
        tap.onFormat(
            inputFormat.sampleRate, inputFormat.channelCount,
            when (inputFormat.pcmEncoding) {
                C.ENCODING_PCM_16BIT -> AudioTap.Pcm.INT16
                C.ENCODING_PCM_FLOAT -> AudioTap.Pcm.FLOAT
                else -> AudioTap.Pcm.NONE
            }
        )
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (copied !== buffer) {
            tap.onPcm(buffer, presentationTimeUs)
            copied = buffer
        }
        val done = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        if (done) copied = null
        return done
    }

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val position = super.getCurrentPositionUs(sourceEnded)
        if (position != AudioSink.CURRENT_POSITION_NOT_SET) tap.onAudible(position)
        return position
    }

    override fun flush() {
        copied = null
        tap.clear()
        super.flush()
    }

    override fun reset() {
        copied = null
        tap.clear()
        super.reset()
    }
}

/** Renderer bawaan ExoPlayer dengan [SoundProcessor] dan [AudioTap] terpasang di jalur suaranya. */
@OptIn(UnstableApi::class)
class MusicRenderersFactory(context: Context, private val sound: SoundProcessor, private val tap: AudioTap) :
    DefaultRenderersFactory(context) {

    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
        TapAudioSink(
            DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(sound))
                .build(),
            tap
        )
}
