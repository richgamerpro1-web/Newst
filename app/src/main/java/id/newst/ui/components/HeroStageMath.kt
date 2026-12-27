package id.newst.ui.components

import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.MindCards
import kotlin.math.abs

/**
 * Aturan murni panggung hero di feed (dites di JVM, tanpa Android): combo tap, hero hari ini, penjaga tab,
 * ambang scroll cepat, jadwal duet antar-hero, dan kondisi malam / hemat baterai. Waktu dalam ms.
 * Gerak dan fisikanya ada di [id.newst.ui.components.desktop.DesktopHeroWorld].
 */
object HeroStageMath {
    const val TAP_COMBO_WINDOW_MS = 2500L
    const val ULTIMATE_TAPS = 5
    const val FAST_SCROLL_DP_PER_S = 1600f
    const val REACTION_COOLDOWN_MS = 1500L
    /** Kata Doctor Strange setelah feed di-refresh dan ia selesai melihat masa depan. Angkanya tidak boleh terpisah baris. */
    const val FORESEE_LINE = "Aku sudah melihat 19\u00A0juta kemungkinan"
    /** Kata armada zirah yang mengelilingi Iron Man sebelum ia menjentikkan jarinya. */
    const val FLEET_LINE = "Jarvis always with you"
    /** Kata Iron Man tepat sebelum menjentikkan jarinya. */
    const val SNAP_LINE = "I am Iron Man."

    /** Kata Doctor Strange setelah melihat isi hati Spider-Man. */
    const val STRONGEST_LINE = "Kamu manusia paling kuat yang aku kenal."
    /** Tahan sekian lama untuk mengangkat hero (menggeser lebih cepat = scroll feed biasa). */
    const val LONG_PRESS_MS = 320L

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
    const val ID_SHANG_CHI = 14

    /** Semua hero di panggung. */
    val HERO_IDS: List<Int> = (ID_WAR_MACHINE..ID_SHANG_CHI).toList()

    /** Yang dimainkan hero saat ditap: jurus panjang, gerakan singkat, gaya santai, atau pamungkas. */
    enum class TapMove { SKILL, QUICK, STYLE, FINALE }

    private val TAP_TURNS = listOf(TapMove.SKILL, TapMove.QUICK, TapMove.STYLE)

    /**
     * Tap bergiliran jurus, gerakan singkat, dan gaya santai; giliran ke-[turn] tetap berlanjut walau ditap pelan-pelan.
     * Ketukan ke-5 dalam satu combo selalu pamungkas.
     */
    fun tapMove(tapsInCombo: Int, turn: Int): TapMove =
        if (tapsInCombo >= ULTIMATE_TAPS) TapMove.FINALE else TAP_TURNS[turn.mod(TAP_TURNS.size)]

    /** Hero dengan adegan panjangnya masing-masing; Doctor Strange dan Iron Man punya lebih dari satu. */
    val STAR_IDS: List<Int> = listOf(ID_DOCTOR_STRANGE, ID_IRON_MAN, ID_THOR, ID_SHANG_CHI)

    /** Sepuluh hero lainnya, masing-masing dengan satu cerita ([ActKind.STORY]). */
    val STORY_IDS: List<Int> = HERO_IDS - STAR_IDS.toSet()

    /**
     * Siapa yang mendapat giliran adegan panjang ke-[turn] di antara yang [present]: satu dari [STAR_IDS], lalu satu dari [STORY_IDS], dan
     * seterusnya, supaya adegan Doctor Strange yang banyak tetap sering tampil. Ceritanya dimulai dari hero ke-[first], yang
     * berganti tiap hari. null = tidak ada yang bisa tampil.
     */
    fun showAt(turn: Int, present: Collection<Int>, first: Int = 0): Int? {
        val stars = STAR_IDS.filter { it in present }
        val start = first.mod(STORY_IDS.size)
        val stories = (STORY_IDS.drop(start) + STORY_IDS.take(start)).filter { it in present }
        return when {
            stars.isEmpty() && stories.isEmpty() -> null
            stars.isEmpty() -> stories[turn.mod(stories.size)]
            stories.isEmpty() -> stars[turn.mod(stars.size)]
            turn % 2 == 0 -> stars[(turn / 2).mod(stars.size)]
            else -> stories[(turn / 2).mod(stories.size)]
        }
    }

    /** Kalimat ke-[turn] di tengah adegan hero [heroId]: di adegan Iron Man armadanya bicara lebih dulu, baru ia sendiri. */
    fun lineOf(heroId: Int, turn: Int = 0): String = when (heroId) {
        ID_WAR_MACHINE -> "Semua sasaran terkunci."
        ID_FALCON -> "Langit ini wilayahku."
        ID_SPIDER_MAN -> "Aku\u2026 nggak boleh\u2026 nyerah!"
        ID_VISION -> "Yang rapuh justru yang indah."
        ID_HAWKEYE -> "Nggak pernah meleset."
        ID_SCARLET_WITCH -> "Kekacauan ini milikku."
        ID_CAPTAIN_AMERICA -> "Aku sanggup begini seharian."
        ID_HULK -> "HULK\u2026 HANCURKAN!"
        ID_BLACK_WIDOW -> "Cuma segini pengamanannya?"
        ID_BLACK_PANTHER -> "Leluhurku berlari bersamaku."
        ID_IRON_MAN -> if (turn == 0) FLEET_LINE else SNAP_LINE
        else -> FORESEE_LINE
    }

    /** Doa hero [heroId] untuk Iron Man yang gugur, satu balon tiap barisnya; kalimat Spider-Man dibagi dua supaya balonnya pendek. */
    fun prayersOf(heroId: Int): List<String> = when (heroId) {
        ID_SPIDER_MAN -> listOf("Mengapa Kau mengambil\u2026", "\u2026hal yang berharga lagi dariku, Tuhan?")
        else -> listOf(prayerOf(heroId))
    }

    private fun prayerOf(heroId: Int): String = when (heroId) {
        ID_WAR_MACHINE -> "Istirahatlah, sahabatku."
        ID_FALCON -> "Terbanglah dengan tenang."
        ID_DOCTOR_STRANGE -> "Semoga jalanmu terang."
        ID_VISION -> "Terima kasih, Pencipta."
        ID_HAWKEYE -> "Kami jaga keluargamu."
        ID_SCARLET_WITCH -> "Damailah di sana."
        ID_CAPTAIN_AMERICA -> "Jasamu takkan kami lupa."
        ID_THOR -> "Sampai jumpa di Valhalla."
        ID_HULK -> "Hulk\u2026 sedih."
        ID_BLACK_WIDOW -> "Kamu sudah cukup berjuang."
        ID_BLACK_PANTHER -> "Leluhur menyambutmu."
        ID_SHANG_CHI -> "Doaku menyertaimu."
        else -> "Selamat jalan."
    }

    fun localEpochDay(nowMillis: Long, utcOffsetMillis: Int): Long = (nowMillis + utcOffsetMillis).floorDiv(86_400_000L)

    /** Hero hari ini: bergantian tiap hari dan melewati ke-14 hero dalam 14 hari (5 dan 14 saling prima). */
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
     * Bagian satu hero: aksinya, dan tick ke-[beat] sejak aksinya mulai, saat ia bertemu aksi lawannya.
     * [kind] null = benar-benar berpindah tempat: berayun, terbang keliling, atau meloncat.
     */
    data class Part(val heroId: Int, val kind: ActKind?, val beat: Int = 0)

    /**
     * Dua hero beraksi bersama. [partner] mulai [delay] tick setelah [lead], sehingga kedua aksinya bertemu tepat pada saat
     * yang sama. [gap] = jarak masing-masing dari titik tengah (px sprite), diukur dari gambarnya: perisai berbalik tepat di
     * ujung tebasan, panah sampai tepat di cakar. [apart] = punggung ke punggung, menyerang ke dua arah.
     *
     * [reach] > 0 = saling menyentuh: jaraknya harus tepat sampai satu piksel, dan gambarnya menjangkau sejauh itu ke tiap sisi titik
     * tengahnya. Kalau tidak bisa tepat, duetnya batal.
     */
    data class Duet(val lead: Part, val partner: Part, val gap: Int, val label: String, val apart: Boolean = false, val reach: Int = 0) {
        val touching: Boolean get() = reach > 0
        val delay: Int get() = lead.beat - partner.beat

        fun pairs(a: Int, b: Int): Boolean =
            (lead.heroId == a && partner.heroId == b) || (lead.heroId == b && partner.heroId == a)
    }

    val DUETS: List<Duet> = listOf(
        Duet(Part(ID_CAPTAIN_AMERICA, ActKind.QUICK, 20), Part(ID_THOR, ActKind.QUICK, 20), 75, "Perisai Cap ditebas pedang petir Thor"),
        Duet(Part(ID_HAWKEYE, ActKind.QUICK, 29), Part(ID_BLACK_PANTHER, ActKind.QUICK, 14), 88, "Panah Hawkeye dicakar Black Panther"),
        Duet(Part(ID_IRON_MAN, ActKind.QUICK, 16), Part(ID_WAR_MACHINE, ActKind.QUICK, 14), 15, "Iron Man & War Machine beradu punggung", apart = true),
        Duet(Part(ID_SCARLET_WITCH, ActKind.QUICK, 22), Part(ID_VISION, ActKind.QUICK, 15), 89, "Bola sihir Wanda bertemu sinar Vision"),
        Duet(Part(ID_SPIDER_MAN, null, 5), Part(ID_FALCON, null), 21, "Kejar-kejaran Spider-Man & Falcon"),
        Duet(Part(ID_DOCTOR_STRANGE, ActKind.QUICK, 18), Part(ID_BLACK_WIDOW, ActKind.QUICK, 13), 56, "Mandala Strange menahan tongkat Black Widow"),
        Duet(Part(ID_THOR, ActKind.QUICK, 20), Part(ID_HULK, ActKind.QUICK, 15), 49, "Adu kekuatan Hulk & Thor"),
        Duet(Part(ID_DOCTOR_STRANGE, ActKind.QUICK, 18), Part(ID_SHANG_CHI, ActKind.QUICK, 15), 72, "Lima gelang Shang-Chi ditahan mandala Strange"),
    )

    /** Adegan panjang berdua: jari Doctor Strange di kepala Spider-Man, dengan kartu-kartu kenangannya di sekeliling mereka. */
    val MIND_DUET = Duet(Part(ID_DOCTOR_STRANGE, ActKind.MIND), Part(ID_SPIDER_MAN, ActKind.HELD), 12, "Doctor Strange membaca hati Spider-Man", reach = MindCards.REACH)

    fun duetAt(n: Int): Duet = DUETS[n.mod(DUETS.size)]

    /** Duet untuk dua hero yang dipertemukan pengguna: pasangan aslinya bila ada, selain itu mereka beradu punggung dan mengeluarkan jurus. */
    fun duetOf(firstId: Int, secondId: Int): Duet =
        (DUETS + MIND_DUET).firstOrNull { it.pairs(firstId, secondId) }
            ?: Duet(Part(firstId, ActKind.SKILL, 9), Part(secondId, ActKind.SKILL), 17, "Dipertemukan pengguna", apart = true)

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
