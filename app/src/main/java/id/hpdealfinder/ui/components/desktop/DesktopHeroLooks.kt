package id.hpdealfinder.ui.components.desktop

import androidx.annotation.DrawableRes
import id.hpdealfinder.R
import id.hpdealfinder.ui.components.HeroStageMath

/**
 * Strip sprite horizontal di res/drawable-nodpi. [dx], [dy] = letak frame di dalam sel 80x80 atlas, diukur dari piksel
 * yang sama persis di kedua file, supaya hero tidak bergeser saat berganti dari strip ke atlas (serang, spesial, ultimate).
 */
class HeroStrip(
    @DrawableRes val res: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val frames: Int,
    val dx: Int,
    val dy: Int,
)

/** Cara badan bergerak saat berjalan: melangkah satu-satu, atau melayang rendah tanpa menapak. */
enum class WalkStyle { STEP, GLIDE }

/**
 * Gambar satu hero di panggung. Tidak ada gambar baru: semuanya file yang sudah ada di repo.
 * [idle] kosong = baris IDLE atlas. [walk] kosong = baris MOVEMENT atlas (hero berdiri) atau [idle] (hero terbang).
 * [headX], [headY] = pusat kepala di sel atlas, untuk wajah di tombol toolbar.
 * [facesLeft] = strip dan atlasnya digambar menghadap kiri. Sheet aksi selalu menghadap kanan.
 */
class HeroLook(
    val headX: Int,
    val headY: Int,
    val idle: HeroStrip?,
    val walk: HeroStrip? = null,
    val land: HeroStrip? = null,
    val walkStyle: WalkStyle = WalkStyle.STEP,
    val facesLeft: Boolean = false,
)

object DesktopHeroLooks {
    const val IDLE_FRAME_MS = 110

    private fun idle(@DrawableRes res: Int, w: Int, h: Int, dx: Int, dy: Int) = HeroStrip(res, w, h, 16, dx, dy)
    private fun walk(@DrawableRes res: Int, w: Int, h: Int, dx: Int, dy: Int) = HeroStrip(res, w, h, 8, dx, dy)

    fun of(id: Int): HeroLook = LOOKS.getValue(id)

    private val LOOKS: Map<Int, HeroLook> = mapOf(
        HeroStageMath.ID_WAR_MACHINE to HeroLook(
            headX = 24, headY = 31, facesLeft = true,
            idle = idle(R.drawable.hero_idle_war_machine, 57, 48, 11, 15),
        ),
        HeroStageMath.ID_FALCON to HeroLook(
            headX = 39, headY = 31,
            idle = idle(R.drawable.hero_idle_falcon, 80, 69, 0, 5),
        ),
        // Strip idle Doctor Strange memutar mandala di depan badannya; di panggung dipakai pose atlas yang polos.
        HeroStageMath.ID_DOCTOR_STRANGE to HeroLook(headX = 39, headY = 28, idle = null),
        HeroStageMath.ID_SPIDER_MAN to HeroLook(
            headX = 38, headY = 32, facesLeft = true,
            idle = idle(R.drawable.hero_idle_spider_man, 53, 53, 13, 13),
        ),
        HeroStageMath.ID_VISION to HeroLook(
            headX = 40, headY = 25,
            idle = idle(R.drawable.hero_idle_vision, 53, 58, 13, 10),
        ),
        HeroStageMath.ID_HAWKEYE to HeroLook(
            headX = 41, headY = 38,
            idle = idle(R.drawable.hero_idle_hawkeye, 45, 55, 17, 23),
            walk = walk(R.drawable.hero_walk_hawkeye, 45, 55, 17, 23),
        ),
        HeroStageMath.ID_SCARLET_WITCH to HeroLook(
            headX = 39, headY = 37, walkStyle = WalkStyle.GLIDE,
            idle = idle(R.drawable.hero_idle_scarlet_witch, 59, 65, 10, 13),
        ),
        HeroStageMath.ID_CAPTAIN_AMERICA to HeroLook(
            headX = 37, headY = 32,
            idle = idle(R.drawable.hero_idle_captain_america, 45, 60, 17, 18),
            walk = walk(R.drawable.hero_walk_captain_america, 45, 60, 17, 18),
        ),
        HeroStageMath.ID_THOR to HeroLook(
            headX = 41, headY = 31, facesLeft = true,
            idle = idle(R.drawable.hero_idle_thor, 64, 63, 8, 15),
            walk = walk(R.drawable.hero_walk_thor, 64, 63, 8, 15),
        ),
        HeroStageMath.ID_HULK to HeroLook(
            headX = 47, headY = 21,
            idle = idle(R.drawable.hero_idle_hulk, 54, 71, 13, 7),
            walk = walk(R.drawable.hero_walk_hulk, 54, 71, 13, 7),
        ),
        // Berdiri dan berjalan memakai versi berdiri; pose mendarat dipakai saat baru jatuh.
        HeroStageMath.ID_IRON_MAN to HeroLook(
            headX = 38, headY = 35,
            idle = idle(R.drawable.hero_idle_iron_man_standing, 45, 60, 20, 18),
            walk = walk(R.drawable.hero_walk_iron_man_standing, 45, 60, 20, 18),
            land = idle(R.drawable.hero_idle_iron_man, 42, 49, 19, 31),
        ),
        HeroStageMath.ID_BLACK_WIDOW to HeroLook(
            headX = 37, headY = 36, facesLeft = true,
            idle = idle(R.drawable.hero_idle_black_widow, 43, 59, 18, 19),
        ),
        HeroStageMath.ID_BLACK_PANTHER to HeroLook(
            headX = 38, headY = 38,
            idle = idle(R.drawable.hero_idle_black_panther, 41, 54, 19, 24),
            walk = walk(R.drawable.hero_walk_black_panther, 41, 54, 19, 24),
        ),
    )

    /** Semua strip yang harus dimuat sebelum panggung mulai. */
    val strips: List<HeroStrip> by lazy { LOOKS.values.flatMap { listOfNotNull(it.idle, it.walk, it.land) } }
}
