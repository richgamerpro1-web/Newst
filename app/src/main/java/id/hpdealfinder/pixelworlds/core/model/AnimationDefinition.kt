package id.hpdealfinder.pixelworlds.core.model

import id.hpdealfinder.ui.components.desktop.HeroAct
import id.hpdealfinder.ui.components.desktop.HeroMoves

data class FrameEvent(
    val frameIndex: Int,
    val kind: String, // CHARGE, HIT, AFTERMATH, STEP
    val payload: Map<String, String> = emptyMap()
)

/** Sheet asal sebuah gambar: sheet gerak hero, atau sheet salah satu aksinya ([act]). */
data class SpriteSource(val moves: HeroMoves, val act: HeroAct? = null)

/**
 * Satu gambar: potongan ke-[cell] di [sheet], digeser ([dx], [dy]) px dari titik pijak hero.
 * [bodyX] = letak badannya di dalam gambar itu (px, menghadap kanan), untuk bayangan dan efeknya.
 */
class SpriteFrame(val sheet: SpriteSource, val cell: Int, val dx: Int = 0, val dy: Int = 0, val bodyX: Int = 0)

/**
 * Satu animasi hero, 30 gambar per detik. Gambarnya boleh berasal dari beberapa sheet: turun, jurus, lalu naik lagi.
 */
class AnimationDefinition(
    val id: String,
    val state: AnimationState,
    val frames: List<SpriteFrame>,
    val frameDurationsMs: IntArray,
    val playMode: PlayMode,
    /** Badan maju sekian px saat meninggalkan tiap gambar, supaya telapak yang menapak tidak bergeser di lantai. */
    val travel: IntArray = IntArray(frames.size),
    /** Badan maju sekian px saat masuk ke gambar pertamanya. */
    val enter: Int = 0,
    val hitFrames: IntArray = IntArray(0),
    val events: List<FrameEvent> = emptyList(),
    val vfxId: String? = null,
    val environmentEventId: String? = null,
    /** Yang menyusul sesudahnya, bila animasinya tidak berulang. */
    val next: AnimationState = AnimationState.IDLE
) {
    init {
        require(frames.isNotEmpty() && frameDurationsMs.size == frames.size && travel.size == frames.size) { id }
    }

    val frameCount: Int get() = frames.size
    val totalDurationMs: Int = frameDurationsMs.sum()
}
