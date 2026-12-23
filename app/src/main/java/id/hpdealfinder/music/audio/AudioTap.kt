package id.hpdealfinder.music.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger

/**
 * Salinan kecil suara yang sedang diputar aplikasi ini, bahan visualizer.
 *
 * Tidak merekam mikrofon dan tidak butuh izin rekam audio: datanya diambil dari pemutar sendiri, hanya
 * disimpan di memori (sekitar 3 detik, mono), dan hanya disalin selama ada layar yang menampilkannya.
 *
 * Pemutar mengisi suara beberapa ratus milidetik sebelum terdengar. Karena itu setiap potongan dicatat
 * waktunya, lalu [read] mengambil bagian yang benar-benar sedang terdengar.
 */
class AudioTap(
    private val capacity: Int = 1 shl 17,
    private val nanoTime: () -> Long = System::nanoTime
) {
    enum class Pcm { INT16, FLOAT, NONE }

    private val lock = Any()
    private val ring = FloatArray(capacity)
    private val users = AtomicInteger(0)

    private var written = 0L
    private var endPtsUs = 0L
    private var rate = 0
    private var channels = 0
    private var pcm = Pcm.NONE
    private var audibleUs = UNSET
    private var audibleAtNs = 0L

    /** Ada layar yang sedang memakai data ini. */
    val active: Boolean get() = users.get() > 0

    val sampleRate: Int get() = synchronized(lock) { rate }

    fun acquire() { users.incrementAndGet() }

    fun release() {
        if (users.decrementAndGet() <= 0) {
            users.set(0)
            clear()
        }
    }

    fun onFormat(sampleRate: Int, channelCount: Int, encoding: Pcm) = synchronized(lock) {
        rate = sampleRate.coerceAtLeast(0)
        channels = channelCount.coerceAtLeast(0)
        pcm = if (rate == 0 || channels == 0) Pcm.NONE else encoding
        written = 0L
        audibleUs = UNSET
    }

    /** Buang isi (seek, ganti lagu, tidak ada yang melihat). */
    fun clear() = synchronized(lock) {
        written = 0L
        audibleUs = UNSET
    }

    /** Potongan suara baru; [buffer] tidak digeser posisinya. [ptsUs] = waktu sampel pertama. */
    fun onPcm(buffer: ByteBuffer, ptsUs: Long) {
        if (!active) return
        synchronized(lock) {
            if (pcm == Pcm.NONE) return
            val src = buffer.duplicate().order(ByteOrder.nativeOrder())
            val bytesPerSample = if (pcm == Pcm.FLOAT) 4 else 2
            val frames = src.remaining() / (bytesPerSample * channels)
            val gain = 1f / channels
            var at = (written % capacity).toInt()
            repeat(frames) {
                var sum = 0f
                for (c in 0 until channels) sum += if (pcm == Pcm.FLOAT) src.getFloat() else src.getShort() / 32768f
                ring[at] = sum * gain
                at++
                if (at == capacity) at = 0
            }
            written += frames
            endPtsUs = ptsUs + frames * 1_000_000L / rate
        }
    }

    /** Posisi yang sedang terdengar menurut pemutar. */
    fun onAudible(positionUs: Long) {
        if (!active) return
        val now = nanoTime()
        synchronized(lock) {
            audibleUs = positionUs
            audibleAtNs = now
        }
    }

    /**
     * Isi [out] dengan sampel yang sedang terdengar sekarang (yang terbaru di akhir).
     * false = belum ada data yang cocok; [out] dinolkan.
     */
    fun read(out: FloatArray): Boolean {
        val now = nanoTime()
        synchronized(lock) {
            if (rate == 0 || written == 0L || audibleUs == UNSET) {
                out.fill(0f)
                return false
            }
            val sinceUs = ((now - audibleAtNs) / 1000L).coerceIn(0L, MAX_GUESS_US)
            val aheadUs = endPtsUs - (audibleUs + sinceUs)
            val end = (written - (aheadUs * rate + 500_000L) / 1_000_000L).coerceAtMost(written)
            val oldest = (written - capacity).coerceAtLeast(0L)
            if (end <= oldest) {
                out.fill(0f)
                return false
            }
            val start = end - out.size
            for (i in out.indices) {
                val s = start + i
                out[i] = if (s < oldest) 0f else ring[(s % capacity).toInt()]
            }
            return true
        }
    }

    private companion object {
        const val UNSET = Long.MIN_VALUE
        /** Pemutar melapor tiap ~10 ms; tebakan lebih jauh dari ini berarti ia sedang tersendat. */
        const val MAX_GUESS_US = 250_000L
    }
}
