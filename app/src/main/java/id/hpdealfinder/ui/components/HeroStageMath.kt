package id.hpdealfinder.ui.components

import id.hpdealfinder.pixelengine.engine.AnimType
import kotlin.math.abs

/**
 * Aturan murni panggung hero di feed (dites di JVM, tanpa Android): combo tap, hero hari ini, penjaga tab,
 * ambang scroll cepat, jadwal duet antar-hero, dan kondisi malam / hemat baterai. Waktu dalam ms.
 * Gerak dan fisikanya ada di [id.hpdealfinder.ui.components.desktop.DesktopHeroWorld].
 */
object HeroStageMath {
    const val TAP_COMBO_WINDOW_MS = 2500L
    const val ULTIMATE_TAPS = 5
    const val FAST_SCROLL_DP_PER_S = 1600f
    const val REACTION_COOLDOWN_MS = 1500L
    /** Kata Doctor Strange setelah feed di-refresh dan ia selesai melihat masa depan. Angkanya tidak boleh terpisah baris. */
    const val FORESEE_LINE = "Aku sudah melihat 19\u00A0juta kemungkinan"
    /** Kata Iron Man tepat sebelum menjentikkan jarinya. */
    const val SNAP_LINE = "I am Iron Man."
    /** Tahan sekian lama untuk mengangkat hero (menggeser lebih cepat = scroll feed biasa). */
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

    /** Yang dimainkan hero saat ditap: jurus panjang, gerakan singkat, gaya santai, atau pamungkas. */
    enum class TapMove { SKILL, QUICK, STYLE, FINALE }

    private val TAP_TURNS = listOf(TapMove.SKILL, TapMove.QUICK, TapMove.STYLE)

    /**
     * Tap bergiliran jurus, gerakan singkat, dan gaya santai; giliran ke-[turn] tetap berlanjut walau ditap pelan-pelan.
     * Ketukan ke-5 dalam satu combo selalu pamungkas.
     */
    fun tapMove(tapsInCombo: Int, turn: Int): TapMove =
        if (tapsInCombo >= ULTIMATE_TAPS) TapMove.FINALE else TAP_TURNS[turn.mod(TAP_TURNS.size)]

    /** Hero yang punya adegan panjang, menurut giliran tampilnya. */
    val SHOW_IDS: List<Int> get() = listOf(ID_DOCTOR_STRANGE, ID_IRON_MAN, ID_THOR)

    /** Kalimat hero [heroId] di tengah adegannya. */
    fun lineOf(heroId: Int): String = if (heroId == ID_IRON_MAN) SNAP_LINE else FORESEE_LINE

    fun localEpochDay(nowMillis: Long, utcOffsetMillis: Int): Long = (nowMillis + utcOffsetMillis).floorDiv(86_400_000L)

    /** Hero hari ini: bergantian tiap hari dan melewati ke-13 hero dalam 13 hari (5 dan 13 saling prima). */
    fun heroOfDay(epochDay: Long, count: Int): Int =
        if (count <= 0) 0 else (epochDay * 5L + 2L).mod(count.toLong()).toInt()

    /** Penjaga tiap tab feed (id karakter). */
    fun tabHeroId(tabName: String): Int = when (tabName) {
        "MALL" -> ID_BLACK_PANTHER
        "PROMO" -> ID_BLACK_WIDOW
        "MAKAN" -> ID_THOR
        "GRATISAN" -> ID_HULK
        "AI" -> ID_VISION
        "SAVED" -> ID_CAPTAIN_AMERICA
        else -> ID_IRON_MAN
    }

    fun isFastScroll(velocityPxPerS: Float, density: Float): Boolean =
        abs(velocityPxPerS) / density.coerceAtLeast(0.5f) >= FAST_SCROLL_DP_PER_S

    // ------------------------------------------------------------------ duet antar-hero
    /**
     * Dua hero beraksi berurutan: [leadId] dulu, [partnerId] menyusul [delayMs] kemudian.
     * [gap] = jarak masing-masing dari titik tengah (px sprite): cukup jauh supaya yang menerjang tidak menembus lawannya.
     */
    data class Duet(
        val leadId: Int,
        val leadAnim: AnimType,
        val partnerId: Int,
        val partnerAnim: AnimType,
        val delayMs: Int,
        val label: String,
        val gap: Int = 21,
    )

    val DUETS: List<Duet> = listOf(
        // Thor berdiri tepat di ujung lemparan perisai, dan menjawab begitu perisainya kena.
        Duet(ID_CAPTAIN_AMERICA, AnimType.ATTACK, ID_THOR, AnimType.SPECIAL, 380, "Perisai Cap memantul ke palu Thor", gap = 42),
        Duet(ID_HAWKEYE, AnimType.ATTACK, ID_BLACK_PANTHER, AnimType.SPECIAL, 260, "Panah Hawkeye ditangkap Black Panther", gap = 40),
        Duet(ID_IRON_MAN, AnimType.ATTACK, ID_WAR_MACHINE, AnimType.ATTACK, 120, "Repulsor Iron Man & War Machine", gap = 34),
        Duet(ID_SCARLET_WITCH, AnimType.SPECIAL, ID_VISION, AnimType.SPECIAL, 220, "Energi Wanda & Mind Stone Vision", gap = 36),
        Duet(ID_SPIDER_MAN, AnimType.MOVEMENT, ID_FALCON, AnimType.MOVEMENT, 160, "Kejar-kejaran Spider-Man & Falcon"),
        Duet(ID_DOCTOR_STRANGE, AnimType.SPECIAL, ID_BLACK_WIDOW, AnimType.MOVEMENT, 420, "Portal Strange, Black Widow melompat", gap = 32),
        Duet(ID_HULK, AnimType.ATTACK, ID_THOR, AnimType.ATTACK, 260, "Adu kekuatan Hulk & Thor", gap = 34),
    )

    fun duetAt(n: Int): Duet = DUETS[n.mod(DUETS.size)]

    /** Duet untuk dua hero yang dipertemukan pengguna: pasangan aslinya bila ada, selain itu keduanya mengeluarkan jurus. */
    fun duetOf(firstId: Int, secondId: Int): Duet =
        DUETS.firstOrNull { (it.leadId == firstId && it.partnerId == secondId) || (it.leadId == secondId && it.partnerId == firstId) }
            ?: Duet(firstId, AnimType.SPECIAL, secondId, AnimType.SPECIAL, 350, "Dipertemukan pengguna", gap = 42)

    /** Jeda sebelum duet berikutnya: 13–20 detik, berbeda tiap putaran. */
    fun duetGapMs(n: Int): Long = 13_000L + (n * 7919 + 17).mod(8) * 1_000L

    const val FIRST_DUET_MS = 9_000L

    // ------------------------------------------------------------------ kondisi HP
    const val FPS_NORMAL = 30
    const val FPS_SAVER = 15
    const val CONDITION_POLL_MS = 60_000L

    /** Malam (22.00–04.59 waktu lokal): hero lebih santai. */
    fun isNight(hourOfDay: Int): Boolean = hourOfDay >= 22 || hourOfDay < 5

    /** Hemat baterai: mode hemat daya Android aktif, atau baterai ≤15% dan tidak sedang diisi. */
    fun batterySaver(levelPercent: Int, charging: Boolean, powerSaveMode: Boolean): Boolean =
        powerSaveMode || (!charging && levelPercent in 0..15)

    // ------------------------------------------------------------------ Black Widow memindai kartu
    /** Lama denyut Widow's Bite di kartu, dan jeda sebelum detail kartu dibuka. */
    const val SCAN_PULSE_MS = 700L
    const val SCAN_OPEN_DELAY_MS = 450L

    /** Frame maju lalu mundur (0..n-1..1) agar animasi berulang tanpa lompatan. */
    fun pingPongFrame(elapsedMs: Long, frameMs: Int, count: Int): Int {
        if (count <= 1) return 0
        val period = 2 * count - 2
        val i = ((elapsedMs.coerceAtLeast(0L) / frameMs.coerceAtLeast(1)) % period).toInt()
        return if (i < count) i else period - i
    }
}
