package id.hpdealfinder.pixelworlds.core.vfx

/** xorshift64*. java.util.Random is banned everywhere in vfx. */
class SeededRandom(seed: Long) {
    private var state: Long = if (seed == 0L) -0x61c8864680b583ebL else seed

    fun nextLong(): Long {
        var x = state
        x = x xor (x ushr 12)
        x = x xor (x shl 25)
        x = x xor (x ushr 27)
        state = x
        return x * 0x2545F4914F6CDD1DL
    }

    fun nextFloat(): Float = ((nextLong() ushr 11) and 0xFFFFFF).toFloat() / 0x1000000f

    fun range(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    fun rangeInt(min: Int, max: Int): Int {
        if (max <= min) return min
        return min + (nextLong().toInt() and Int.MAX_VALUE) % (max - min + 1)
    }
}
