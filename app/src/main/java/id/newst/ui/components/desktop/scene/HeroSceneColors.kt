package id.newst.ui.components.desktop.scene

import id.newst.ui.components.HeroStageMath
import kotlin.math.roundToInt

/**
 * Warna langit satu hero. Semua deret berisi warna ARGB dari gelap ke terang; warnanya sama dengan video di folder
 * adegan-hero (warna.py).
 */
internal class HeroSceneColors private constructor(sky: String, cloud: String, ring: String, edge: String) {
    val sky = ramp(sky, 14)
    val cloud = ramp(cloud, 10)

    /** Inti cincin, dan cahaya dingin di tepinya. */
    val ring = ramp(ring, 5)
    val edge = ramp(edge, 4)

    /** Awan yang tersorot cincin: dari awan gelapnya sendiri ke warna tepi cincin. */
    val lit: IntArray = this.cloud.copyOfRange(0, 2) +
        intArrayOf(blend(this.cloud[2], this.edge[0], 0.45f, 0.30f), blend(this.cloud[3], this.edge[0], 0.45f, 0.44f)) + ramp(edge, 6)
    val sea = intArrayOf(
        blend(this.sky[2], this.cloud[2], 0.7f), this.cloud[2], blend(this.sky[6], this.cloud[4], 0.5f), this.sky[8],
        blend(this.sky[9], this.cloud[6], 0.6f), this.cloud[7], this.cloud[8], this.cloud[9],
    )
    val mountains = intArrayOf(blend(this.sky[6], this.sky[8], 0.75f), blend(this.sky[4], this.sky[6], 0.8f), this.sky[2])
    val mountainEdge = blend(this.sky[9], this.cloud[7], 0.7f)
    val rock: IntArray = this.sky[3].let { tint ->
        val top = maxOf(tint.red, tint.green, tint.blue, 1).toFloat()
        ROCK.map { v -> argb(v * (0.42f + 0.68f * tint.red / top), v * (0.42f + 0.68f * tint.green / top), v * (0.42f + 0.68f * tint.blue / top)) }.toIntArray()
    }
    val sun = intArrayOf(blend(this.sky[13], WHITE, 0.25f), this.sky[13])
    val lamp = intArrayOf(scaled(this.ring[0], 0.55f), this.ring[0], this.ring[2], this.ring[3])
    val embers = intArrayOf(scaled(this.ring[0], 0.45f)) + this.ring

    companion object {
        private const val WHITE = -1
        private val ROCK = floatArrayOf(6f, 13f, 22f, 34f, 50f, 74f, 104f)

        fun of(heroId: Int): HeroSceneColors = when (heroId) {
            HeroStageMath.ID_SHANG_CHI -> HeroSceneColors("07060f 1a1233 50265c bb4a55 fcb468", "0c0a18 261737 7c3150 d9663f ffe6ad", "d65c22 ffb04c fffbe6", "185c84 4cc0b8 d0faea")
            HeroStageMath.ID_THOR -> HeroSceneColors("05060f 0d1530 1d2f5e 3f6296 9cc3d8", "080b16 16213f 2f4473 6f95bd dcf2ff", "2a5fc4 7fd0ff f4fdff", "3a2f8f 8a7cf0 d9d2ff")
            HeroStageMath.ID_SCARLET_WITCH -> HeroSceneColors("0c0510 2a0b2a 5e1440 a92d4d ff9a7a", "120713 3a1030 7a1d47 cf4560 ffc2b0", "a3123f ff4f8b ffe3ec", "5b1a8c b65cf0 f0d4ff")
            HeroStageMath.ID_HULK -> HeroSceneColors("050b0c 0c2326 1e4a3c 5c8f4a e6e08a", "08100f 16332c 35664a 8fb45a f4f0b4", "2f8f2a 8fe04a f4ffd0", "5a2a8c a06ae0 e6d2ff")
            HeroStageMath.ID_DOCTOR_STRANGE -> HeroSceneColors("080612 1a1038 42205c 9a4a54 ffb765", "0d0a18 2a1842 64304f c9703f ffdd9a", "d9540f ffa52e fff3c4", "1f6f4c 58d08a d6ffe0")
            HeroStageMath.ID_VISION -> HeroSceneColors("080a14 1a2044 4a3f74 b0726a ffe09a", "0d0f1c 2b2c55 6a4c78 d08f62 fff0bc", "d99a10 ffd84a fffbe0", "17705f 4fd3a6 d8fff0")
            HeroStageMath.ID_SPIDER_MAN -> HeroSceneColors("060818 111b46 2f3a86 b0508a ffae7c", "0b0d20 1f2756 504a92 d2688c ffd0a8", "c21a2c ff5a4a ffe6dc", "1c4fb0 5aa4ff dcefff")
            HeroStageMath.ID_CAPTAIN_AMERICA -> HeroSceneColors("070d1c 16305a 3d6b9c c08a86 ffe0b0", "0d1424 2a4166 647fa4 dba494 fff0d8", "c02a34 ff7a6a fff4ee", "2456b8 74b4ff eef8ff")
            HeroStageMath.ID_IRON_MAN -> HeroSceneColors("0a0710 2a1228 6a2230 c4552e ffc25a", "100a14 3c1a28 862f2c e07a34 ffe09a", "d98a12 ffd050 fffbe4", "1a7fa8 6fe6ff ecfeff")
            HeroStageMath.ID_WAR_MACHINE -> HeroSceneColors("08090d 1b1f28 3e434e 8a6258 f0a070", "0c0d12 262a34 52525a b07a62 ffd0a2", "c8340f ff7c2e ffeec8", "4a5668 9fb2c6 eef5ff")
            HeroStageMath.ID_FALCON -> HeroSceneColors("08101c 1c3c5e 4c7c9c d99c7c ffe6b4", "101824 304e6c 7494a8 ecb490 fff4d8", "c01f2a ff6a58 ffeae0", "4a7890 a8d4e4 f2fcff")
            HeroStageMath.ID_HAWKEYE -> HeroSceneColors("0a0616 221040 50246e a8507c ffb48c", "100a1e 301a50 6c3a80 cc6e86 ffd6b4", "7a2fc0 c486ff f8ecff", "b86a1a ffbe5a fff2cc")
            HeroStageMath.ID_BLACK_WIDOW -> HeroSceneColors("08060a 20101a 4e1a26 a03a30 ff9c5c", "0e090e 30161e 6a2630 c25a3c ffc890", "c0161f ff4a3c ffe2d6", "1c5c86 58b4e0 dcf4ff")
            HeroStageMath.ID_BLACK_PANTHER -> HeroSceneColors("06060e 141230 36265e 7a4a8c f0a890", "0b0a18 221c44 4c3676 9a68a4 ffd0c4", "6a32d0 b48cff f4ecff", "2b7c9c 74d8e8 e6fdff")
            else -> error("hero $heroId tidak punya warna adegan")
        }

        /** "070612 fcb468" -> [n] warna yang dibagi rata di antara titik-titiknya. */
        fun ramp(text: String, n: Int): IntArray {
            val stops = text.split(' ').map { it.toInt(16) or OPAQUE }
            return IntArray(n) { k ->
                val at = k.toFloat() / (n - 1) * (stops.size - 1)
                val i = at.toInt().coerceAtMost(stops.size - 2)
                blend(stops[i], stops[i + 1], 1f - (at - i))
            }
        }

        private fun scaled(c: Int, k: Float) = argb(c.red * k, c.green * k, c.blue * k)
        private fun blend(a: Int, b: Int, ka: Float, kb: Float = 1f - ka) =
            argb(a.red * ka + b.red * kb, a.green * ka + b.green * kb, a.blue * ka + b.blue * kb)
    }
}

internal const val OPAQUE = 0xFF shl 24
internal inline val Int.red: Int get() = this shr 16 and 255
internal inline val Int.green: Int get() = this shr 8 and 255
internal inline val Int.blue: Int get() = this and 255

private fun argb(r: Float, g: Float, b: Float): Int =
    OPAQUE or (r.roundToInt().coerceIn(0, 255) shl 16) or (g.roundToInt().coerceIn(0, 255) shl 8) or b.roundToInt().coerceIn(0, 255)

/** [top] menutupi [under] sebesar [a] (0..256). */
internal fun over(under: Int, top: Int, a: Int): Int {
    val rb = ((under and 0xFF00FF) * (256 - a) + (top and 0xFF00FF) * a) ushr 8 and 0xFF00FF
    val g = ((under and 0x00FF00) * (256 - a) + (top and 0x00FF00) * a) ushr 8 and 0x00FF00
    return OPAQUE or rb or g
}
