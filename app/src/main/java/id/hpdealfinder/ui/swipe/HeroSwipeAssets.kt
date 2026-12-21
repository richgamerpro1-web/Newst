package id.hpdealfinder.ui.swipe

import id.hpdealfinder.R
import id.hpdealfinder.ui.pixel.PixelSpriteSpec

/**
 * Strip pixel untuk reaksi hero di Mode Swipe. Dibuat oleh avengers-13/anim/build_app_assets.py
 * (res/drawable-nodpi, strip horizontal, transparan). Gambar di sini tidak diedit manual.
 */
object HeroSwipeAssets {
    private fun idle(res: Int, w: Int, h: Int) = PixelSpriteSpec(res, w, h, IntArray(16) { 110 }, loop = true)

    val IDLE_IRON_MAN = idle(R.drawable.hero_idle_iron_man, 42, 49)
    val IDLE_IRON_MAN_STANDING = idle(R.drawable.hero_idle_iron_man_standing, 45, 60)
    val IDLE_WAR_MACHINE = idle(R.drawable.hero_idle_war_machine, 57, 48)
    val IDLE_FALCON = idle(R.drawable.hero_idle_falcon, 80, 69)
    val IDLE_DOCTOR_STRANGE = idle(R.drawable.hero_idle_doctor_strange, 78, 68)
    val IDLE_SPIDER_MAN = idle(R.drawable.hero_idle_spider_man, 53, 53)
    val IDLE_VISION = idle(R.drawable.hero_idle_vision, 53, 58)
    val IDLE_HAWKEYE = idle(R.drawable.hero_idle_hawkeye, 45, 55)
    val IDLE_SCARLET_WITCH = idle(R.drawable.hero_idle_scarlet_witch, 59, 65)
    val IDLE_CAPTAIN_AMERICA = idle(R.drawable.hero_idle_captain_america, 45, 60)
    val IDLE_THOR = idle(R.drawable.hero_idle_thor, 64, 63)
    val IDLE_HULK = idle(R.drawable.hero_idle_hulk, 54, 71)
    val IDLE_BLACK_WIDOW = idle(R.drawable.hero_idle_black_widow, 43, 59)
    val IDLE_BLACK_PANTHER = idle(R.drawable.hero_idle_black_panther, 41, 54)

    /** Captain America tanpa perisai, sesudah melempar (1 frame). */
    val CAP_THROW = PixelSpriteSpec(R.drawable.hero_cap_throw, 45, 60, intArrayOf(100), loop = false)

    /** Perisai berputar (8 frame). */
    val SHIELD_SPIN = PixelSpriteSpec(R.drawable.hero_shield_spin, 12, 20, IntArray(8) { 45 }, loop = true)

    /** Doctor Strange membuka portal emas (40 frame, dari sheet pengguna). */
    val STRANGE_PORTAL = PixelSpriteSpec(R.drawable.hero_strange_portal, 75, 60, IntArray(40) { 28 }, loop = false)

    /** Doctor Strange dengan api emas yang naik (48 frame, dari sheet pengguna); diputar maju-mundur. */
    val STRANGE_AURA = PixelSpriteSpec(R.drawable.hero_strange_aura, 75, 60, IntArray(48) { 60 }, loop = true)

    /** Iron Man mendarat, berdiri, lalu menjadi debu (41 frame, dari sheet pengguna). */
    val IRON_MAN_LAND = PixelSpriteSpec(R.drawable.hero_ironman_land, 42, 39, IntArray(41) { 70 }, loop = false)

    /** Urutan pose "Assemble": 7 di baris belakang lalu 7 di baris depan. */
    val ASSEMBLE: List<PixelSpriteSpec> = listOf(
        IDLE_FALCON, IDLE_DOCTOR_STRANGE, IDLE_VISION, IDLE_SCARLET_WITCH, IDLE_WAR_MACHINE, IDLE_SPIDER_MAN, IDLE_IRON_MAN,
        IDLE_HAWKEYE, IDLE_BLACK_WIDOW, IDLE_CAPTAIN_AMERICA, IDLE_HULK, IDLE_THOR, IDLE_IRON_MAN_STANDING, IDLE_BLACK_PANTHER,
    )
}
