package id.hpdealfinder.ui.components.desktop

/**
 * Rangkaian gerak di sheet hero_move_*. Semua gambar berjalan 30 per detik ([FRAME_MS]) dan digambar menghadap kanan.
 * [key] = namanya di [HeroMoveData].
 */
enum class Move(val key: String, val loops: Boolean = false) {
    /** Berdiri bernapas. Gambar pertamanya = gambar terakhir semua rangkaian yang berakhir di tanah. */
    STAND("diam", loops = true),

    /** Langkah pertama dari diam sampai gambar pertama [WALK]. */
    START("mulai"),
    WALK("jalan", loops = true),

    /** Berhenti dari gambar pertama [WALK], dan dari pertengahannya (kaki yang lain di depan). */
    STOP("henti"),
    STOP_FAR("henti2"),

    /** Meloncat: jongkok, di udara (dipilih menurut kemajuan loncatannya), lalu menapak. */
    CROUCH("ancang"),
    LEAP("udara"),
    LAND("tapak"),

    /** Iron Man: dari pose mendarat berlutut sampai berdiri. */
    RISE("bangun"),

    /** Hero terbang: melayang, turun sampai berdiri, dan lepas landas sampai melayang lagi. */
    HOVER("layang", loops = true),
    DESCEND("turun"),
    ASCEND("naik"),

    /** Spider-Man: menembak jaring, berayun (dipilih menurut sudut jaringnya), salto, jatuh, dan mendarat. */
    SHOOT("tembak"),
    SWING("ayun"),
    FLIP("salto"),
    FALL("jatuh", loops = true),
    TOUCHDOWN("darat");

    companion object {
        const val FRAME_MS = 1000f / 30f
    }
}

/**
 * Satu rangkaian gambar. [cells] = sel di sheet, [hold] = lama tampil (tick 1/30 detik).
 * [shift] = badan maju sekian px sprite saat berpindah ke gambar berikutnya, dihitung dari telapak yang sedang menapak:
 * selama badan digeser tepat sebanyak itu, telapak tidak bergeser satu piksel pun di lantai.
 * [enter] = pergeseran dari pose sebelumnya ke gambar pertama. [cue] = gambar penting (menapak, lepas, jaring keluar).
 */
class MoveClip(
    val cells: IntArray,
    val shift: IntArray,
    val hold: IntArray,
    val enter: Int = 0,
    val cue: Int = -1,
    private val hands: IntArray = IntArray(0),
) {
    val size: Int get() = cells.size
    val ticks: Int = hold.sum()

    /** Jarak seluruh rangkaian (px sprite), termasuk [enter]. */
    val travel: Int = enter + shift.sum()

    fun travel(from: Int, until: Int): Int {
        var d = 0
        for (k in from until until) d += shift[k]
        return d
    }

    /** Ujung tangan yang memegang jaring, terhadap titik pijak (px sprite, menghadap kanan). */
    fun handX(frame: Int): Int = hands[frame * 2]
    fun handY(frame: Int): Int = hands[frame * 2 + 1]

    /** Lama satu putaran penuh (milidetik). */
    val durationMs: Float get() = ticks * Move.FRAME_MS

    /** Sel yang tampil [ms] milidetik sejak rangkaian ini mulai; sesudah habis tetap di gambar terakhir. */
    fun cellAt(ms: Float): Int {
        var left = (ms.coerceAtLeast(0f) / Move.FRAME_MS + 0.001f).toInt()
        for (k in cells.indices) {
            if (left < hold[k]) return cells[k]
            left -= hold[k]
        }
        return cells.last()
    }
}

/** Sheet gerak satu hero. ([footX], [footY]) = titik pijak di dalam sel: garis lantai tepat di bawah telapak. */
class HeroMoves(
    val heroId: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val columns: Int,
    val cells: Int,
    val footX: Int,
    val footY: Int,
    /** Hero terbang: tengah badannya terhadap titik pijak saat melayang di awal [Move.DESCEND] (y ke atas). */
    val hoverX: Int = 0,
    val hoverY: Int = 0,
    script: List<String>,
) {
    private val clips: Map<Move, MoveClip> = script.associate { line ->
        val part = line.split('|')
        val extra = part.getOrNull(4)?.split(';').orEmpty().associate { it.substringBefore('=') to it.substringAfter('=') }
        val clip = MoveClip(
            cells = MoveScript.runs(part[1]),
            shift = MoveScript.repeats(part[2]),
            hold = MoveScript.repeats(part[3]),
            enter = extra["masuk"]?.toInt() ?: 0,
            cue = extra["saat"]?.toInt() ?: -1,
            hands = extra["tangan"]?.split(' ', ',')?.map { it.toInt() }?.toIntArray() ?: IntArray(0),
        )
        require(clip.cells.size == clip.shift.size && clip.cells.size == clip.hold.size) { "hero $heroId ${part[0]}" }
        MOVES.getValue(part[0]) to clip
    }

    operator fun contains(move: Move): Boolean = move in clips
    operator fun get(move: Move): MoveClip = clips.getValue(move)
    val moves: Set<Move> get() = clips.keys

    /** Sel loncatan pada kemajuan [p] (0 = lepas landas, 1 = menyentuh lantai). */
    fun leapCell(p: Float): Int = this[Move.LEAP].let { it.cells[(p * it.size).toInt().coerceIn(0, it.size - 1)] }

    /** Sel [ms] milidetik sesudah menyentuh lantai: menapak, lalu berdiri bernapas. */
    fun landedCell(ms: Float): Int {
        val stand = this[Move.STAND]
        val rest = ms - this[Move.LAND].durationMs
        return if (rest < 0f) this[Move.LAND].cellAt(ms) else stand.cellAt(rest % stand.durationMs)
    }

    private companion object {
        val MOVES = Move.entries.associateBy { it.key }
    }
}

/** Deretan angka ringkas di [HeroMoveData] dan [HeroActData]. */
internal object MoveScript {
    /** "0-3 7 9*2" -> 0 1 2 3 7 9 9 */
    fun runs(text: String): IntArray = text.split(' ').flatMap { word ->
        if ('-' in word) (word.substringBefore('-').toInt()..word.substringAfter('-').toInt()).toList() else repeats(word).toList()
    }.toIntArray()

    /** "1*3 -1 0" -> 1 1 1 -1 0 */
    fun repeats(text: String): IntArray = text.split(' ').flatMap { word ->
        val value = word.substringBefore('*').toInt()
        List(if ('*' in word) word.substringAfter('*').toInt() else 1) { value }
    }.toIntArray()
}
