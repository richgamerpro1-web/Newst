package id.hpdealfinder.ui.components

import id.hpdealfinder.pixelengine.engine.AnimType
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Matematika murni interaksi panggung hero di feed (dites di JVM, tanpa Android):
 * memetakan tap ke hero, combo tap, hero hari ini, penjaga tab, ambang scroll cepat,
 * fisika angkat & lempar hero, jadwal duet antar-hero, dan kondisi malam / hemat baterai.
 * Koordinat scene = CharacterCatalog.SCENE (356x148), sama persis dengan SpriteScene; waktu dalam ms.
 */
object HeroStageMath {
    /** Tinggi minimum (dp) untuk judul, penjelasan, dan dua tombol di feed kosong. */
    private const val EMPTY_STATE_MIN_DP = 300f

    /** Panggung tampil bila feed berisi, atau bila pesan feed kosong tetap muat di atasnya. */
    fun stageFits(feedEmpty: Boolean, freeHeightDp: Float, fontScale: Float): Boolean =
        !feedEmpty || freeHeightDp >= EMPTY_STATE_MIN_DP * fontScale.coerceAtLeast(1f)

    const val TAP_COMBO_WINDOW_MS = 2500L
    const val ULTIMATE_TAPS = 5
    /** Jarak maksimum (px scene) dari pusat badan hero agar tap dianggap mengenai hero itu. */
    const val HIT_RADIUS = 26f
    const val FAST_SCROLL_DP_PER_S = 1600f
    const val REACTION_COOLDOWN_MS = 1500L
    /** Tahan sekian lama lalu geser untuk mengangkat hero (geser lebih cepat = scroll feed biasa). */
    const val LONG_PRESS_MS = 320L

    // Id karakter di CharacterCatalog.
    const val ID_WAR_MACHINE = 1
    const val ID_FALCON = 2
    const val ID_DOCTOR_STRANGE = 3
    const val ID_SPIDER_MAN = 4
    const val ID_VISION = 5
    const val ID_HAWKEYE = 6
    const val ID_SCARLET_WITCH = 7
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

    // ------------------------------------------------------------------ angkat & lempar
    enum class ThrowPhase { HOME, HELD, AIR, RETURN }

    /** Posisi hero relatif ke titik asalnya (px scene; y negatif = naik) dan kecepatannya (px scene / ms). */
    data class Throw(
        val x: Float = 0f,
        val y: Float = 0f,
        val vx: Float = 0f,
        val vy: Float = 0f,
        val phase: ThrowPhase = ThrowPhase.HOME,
        val bounces: Int = 0,
    )

    /** [landed] = hero berdiri baru saja menyentuh tanah untuk terakhir kali (saatnya hentakan mendarat). */
    data class ThrowStep(val state: Throw, val landed: Boolean)

    const val GRAVITY = 0.0016f
    const val MAX_THROW_SPEED = 1.4f
    const val WALK_HOME_PX_PER_MS = 0.07f
    private const val BOUNCE_KEEP = 0.38f
    private const val MIN_BOUNCE_SPEED = 0.18f
    private const val MAX_BOUNCES = 3
    private const val SPRING_K = 0.00004f
    private const val SPRING_C = 0.009f
    private const val EDGE = 8f
    private const val SKY = 10f

    /** Kecepatan lepas (px layar / ms) -> px scene / ms, dibatasi supaya hero tidak terlempar keluar panggung. */
    fun releaseVelocity(screenPxPerMs: Float, scale: Int): Float =
        (screenPxPerMs / scale.coerceAtLeast(1)).coerceIn(-MAX_THROW_SPEED, MAX_THROW_SPEED)

    /** Batas geser hero yang sedang dipegang: tetap di dalam panggung; hero berdiri tidak bisa ditekan ke bawah tanah. */
    fun clampHeld(x: Float, y: Float, anchorX: Int, anchorY: Int, floating: Boolean, sceneW: Int, sceneH: Int): Pair<Float, Float> {
        val cx = x.coerceIn(EDGE - anchorX, sceneW - EDGE - anchorX)
        val maxY = if (floating) (sceneH - SKY) - anchorY else 0f
        val cy = y.coerceIn(SKY - anchorY, maxY)
        return cx to cy
    }

    /**
     * Satu langkah fisika. Hero berdiri: gravitasi, pantul di dinding/langit-langit, memantul di tanah lalu mendarat
     * dan berjalan pulang. Hero melayang: ditarik pegas teredam kembali ke posisinya.
     */
    fun stepThrow(
        s: Throw,
        dtMs: Float,
        floating: Boolean,
        anchorX: Int,
        anchorY: Int,
        sceneW: Int,
        sceneH: Int,
    ): ThrowStep {
        if (s.phase == ThrowPhase.HOME || s.phase == ThrowPhase.HELD) return ThrowStep(s, false)
        var x = s.x
        var y = s.y
        var vx = s.vx
        var vy = s.vy
        var phase = s.phase
        var bounces = s.bounces
        var landed = false
        val minX = EDGE - anchorX
        val maxX = sceneW - EDGE - anchorX
        val minY = SKY - anchorY
        var left = dtMs.coerceIn(0f, 100f)
        while (left > 0f && phase != ThrowPhase.HOME) {
            val dt = minOf(16f, left)
            left -= dt
            if (phase == ThrowPhase.RETURN) {
                val step = WALK_HOME_PX_PER_MS * dt
                if (abs(x) <= step) {
                    x = 0f
                    phase = ThrowPhase.HOME
                } else {
                    x -= step * (if (x > 0f) 1f else -1f)
                }
                continue
            }
            if (floating) {
                vx += (-SPRING_K * x - SPRING_C * vx) * dt
                vy += (-SPRING_K * y - SPRING_C * vy) * dt
            } else {
                vy += GRAVITY * dt
            }
            x += vx * dt
            y += vy * dt
            if (x < minX) { x = minX; vx = abs(vx) * 0.5f }
            if (x > maxX) { x = maxX; vx = -abs(vx) * 0.5f }
            if (y < minY) { y = minY; vy = abs(vy) * 0.3f }
            if (floating) {
                val maxY = (sceneH - SKY) - anchorY
                if (y > maxY) { y = maxY; vy = -abs(vy) * 0.3f }
                if (abs(x) < 0.6f && abs(y) < 0.6f && abs(vx) < 0.02f && abs(vy) < 0.02f) {
                    x = 0f; y = 0f; vx = 0f; vy = 0f
                    phase = ThrowPhase.HOME
                }
            } else if (y >= 0f && vy > 0f) {
                y = 0f
                if (vy > MIN_BOUNCE_SPEED && bounces < MAX_BOUNCES) {
                    vy = -vy * BOUNCE_KEEP
                    vx *= 0.7f
                    bounces++
                } else {
                    vx = 0f
                    vy = 0f
                    phase = ThrowPhase.RETURN
                    landed = true
                }
            }
        }
        return ThrowStep(Throw(x, y, vx, vy, phase, bounces), landed)
    }

    // ------------------------------------------------------------------ duet antar-hero
    /** Dua hero beraksi berurutan: [leadId] dulu, [partnerId] menyusul [delayMs] kemudian. */
    data class Duet(
        val leadId: Int,
        val leadAnim: AnimType,
        val partnerId: Int,
        val partnerAnim: AnimType,
        val delayMs: Int,
        val label: String,
    )

    val DUETS: List<Duet> = listOf(
        Duet(ID_CAPTAIN_AMERICA, AnimType.ATTACK, ID_THOR, AnimType.SPECIAL, 320, "Perisai Cap memantul ke palu Thor"),
        Duet(ID_HAWKEYE, AnimType.ATTACK, ID_BLACK_PANTHER, AnimType.SPECIAL, 260, "Panah Hawkeye ditangkap Black Panther"),
        Duet(ID_IRON_MAN, AnimType.ATTACK, ID_WAR_MACHINE, AnimType.ATTACK, 120, "Repulsor Iron Man & War Machine"),
        Duet(ID_SCARLET_WITCH, AnimType.SPECIAL, ID_VISION, AnimType.SPECIAL, 220, "Energi Wanda & Mind Stone Vision"),
        Duet(ID_SPIDER_MAN, AnimType.MOVEMENT, ID_FALCON, AnimType.MOVEMENT, 160, "Kejar-kejaran Spider-Man & Falcon"),
        Duet(ID_DOCTOR_STRANGE, AnimType.SPECIAL, ID_BLACK_WIDOW, AnimType.MOVEMENT, 420, "Portal Strange, Black Widow melompat"),
        Duet(ID_HULK, AnimType.ATTACK, ID_THOR, AnimType.ATTACK, 260, "Adu kekuatan Hulk & Thor"),
    )

    fun duetAt(n: Int): Duet = DUETS[n.mod(DUETS.size)]

    /** Jeda sebelum duet berikutnya: 13–20 detik, berbeda tiap putaran. */
    fun duetGapMs(n: Int): Long = 13_000L + (n * 7919 + 17).mod(8) * 1_000L

    const val FIRST_DUET_MS = 9_000L

    // ------------------------------------------------------------------ kondisi HP
    const val FPS_NORMAL = 20
    const val FPS_SAVER = 10
    const val CONDITION_POLL_MS = 60_000f

    /** Malam (22.00–04.59 waktu lokal): panggung redup dan hero lebih santai. */
    fun isNight(hourOfDay: Int): Boolean = hourOfDay >= 22 || hourOfDay < 5

    /** Hemat baterai: mode hemat daya Android aktif, atau baterai ≤15% dan tidak sedang diisi. */
    fun batterySaver(levelPercent: Int, charging: Boolean, powerSaveMode: Boolean): Boolean =
        powerSaveMode || (!charging && levelPercent in 0..15)

    /** Pengali jeda aksi acak: malam / hemat baterai = dua kali lebih jarang. */
    fun cooldownFactor(night: Boolean, saver: Boolean): Float = if (night || saver) 2f else 1f

    // ------------------------------------------------------------------ Black Widow memindai kartu
    /** Lama denyut Widow's Bite di kartu, dan jeda sebelum detail kartu dibuka. */
    const val SCAN_PULSE_MS = 700L
    const val SCAN_OPEN_DELAY_MS = 450L

    /** Hanya Black Widow yang bisa dibawa keluar panggung ke kartu feed. */
    fun canLeaveStage(heroId: Int): Boolean = heroId == ID_BLACK_WIDOW

    /** Jari di atas tepi atas panggung (y lokal panggung < 0): hero sedang dibawa ke feed. */
    fun isCarriedOut(localY: Float): Boolean = localY < 0f

    /** Frame maju lalu mundur (0..n-1..1) agar animasi berulang tanpa lompatan. */
    fun pingPongFrame(elapsedMs: Long, frameMs: Int, count: Int): Int {
        if (count <= 1) return 0
        val period = 2 * count - 2
        val i = ((elapsedMs.coerceAtLeast(0L) / frameMs.coerceAtLeast(1)) % period).toInt()
        return if (i < count) i else period - i
    }
}
