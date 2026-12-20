package id.hpdealfinder.ui.components

import id.hpdealfinder.pixelengine.engine.AnimType
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Matematika murni interaksi panggung hero di feed (dites di JVM, tanpa Android):
 * memetakan tap ke hero, combo tap, hero hari ini, penjaga tab, dan ambang scroll cepat.
 * Koordinat scene = CharacterCatalog.SCENE (356x148), sama persis dengan SpriteScene.
 */
object HeroStageMath {
    const val TAP_COMBO_WINDOW_MS = 2500L
    const val ULTIMATE_TAPS = 5
    /** Jarak maksimum (px scene) dari pusat badan hero agar tap dianggap mengenai hero itu. */
    const val HIT_RADIUS = 26f
    const val FAST_SCROLL_DP_PER_S = 1600f
    const val REACTION_COOLDOWN_MS = 1500L

    // Id karakter di CharacterCatalog.
    const val ID_FALCON = 2
    const val ID_SPIDER_MAN = 4
    const val ID_VISION = 5
    const val ID_CAPTAIN_AMERICA = 8
    const val ID_THOR = 9
    const val ID_HULK = 10
    const val ID_IRON_MAN = 11
    const val ID_BLACK_WIDOW = 12
    const val ID_BLACK_PANTHER = 13

    data class SceneTransform(val scale: Int, val originX: Int, val originY: Int)

    /** Skala bulat + titik asal, identik dengan SpriteScene (integerScaleFor + pusat). */
    fun transform(canvasW: Float, canvasH: Float, sceneW: Int, sceneH: Int): SceneTransform {
        val scale = if (sceneW <= 0 || sceneH <= 0) 1 else {
            minOf((canvasW / sceneW).toInt(), (canvasH / sceneH).toInt()).coerceAtLeast(1)
        }
        val originX = ((canvasW - sceneW * scale) / 2f).roundToInt()
        val originY = ((canvasH - sceneH * scale) / 2f).roundToInt()
        return SceneTransform(scale, originX, originY)
    }

    fun toSceneX(px: Float, t: SceneTransform): Float = (px - t.originX) / t.scale
    fun toSceneY(py: Float, t: SceneTransform): Float = (py - t.originY) / t.scale

    /** Pusat badan hero (px scene): figur berdiri sekitar 30 px di atas kakinya, figur melayang tepat di anchor. */
    fun bodyCenterY(anchorY: Int, travelY: Int, floating: Boolean): Float =
        if (floating) (anchorY + travelY).toFloat() else (anchorY + travelY) - 30f

    /** Hero terdekat dari titik (sx, sy) dalam [radius]; -1 bila tap tidak mengenai hero mana pun. */
    fun pickHero(sx: Float, sy: Float, centersX: FloatArray, centersY: FloatArray, radius: Float = HIT_RADIUS): Int {
        var best = -1
        var bestD = radius * radius
        for (i in centersX.indices) {
            val dx = centersX[i] - sx
            val dy = centersY[i] - sy
            val d = dx * dx + dy * dy
            if (d <= bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }

    /** Tap ke-1, 3: serang; ke-2, 4: jurus spesial; tap ke-5 dalam satu combo: ultimate. */
    fun tapAction(tapsInCombo: Int): AnimType = when {
        tapsInCombo >= ULTIMATE_TAPS -> AnimType.ULTIMATE
        tapsInCombo % 2 == 1 -> AnimType.ATTACK
        else -> AnimType.SPECIAL
    }

    fun localEpochDay(nowMillis: Long, utcOffsetMillis: Int): Long = (nowMillis + utcOffsetMillis).floorDiv(86_400_000L)

    /** Hero hari ini: bergantian tiap hari dan melewati ke-13 hero dalam 13 hari (5 dan 13 saling prima). */
    fun heroOfDay(epochDay: Long, count: Int): Int =
        if (count <= 0) 0 else (epochDay * 5L + 2L).mod(count.toLong()).toInt()

    /** Penjaga tiap tab feed (id karakter). */
    fun tabHeroId(tabName: String): Int = when (tabName) {
        "MALL" -> ID_BLACK_PANTHER
        "PROMO" -> ID_BLACK_WIDOW
        "GRATISAN" -> ID_HULK
        "AI" -> ID_VISION
        "SAVED" -> ID_CAPTAIN_AMERICA
        else -> ID_IRON_MAN
    }

    fun isFastScroll(velocityPxPerS: Float, density: Float): Boolean =
        abs(velocityPxPerS) / density.coerceAtLeast(0.5f) >= FAST_SCROLL_DP_PER_S
}
