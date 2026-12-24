package id.hpdealfinder.ui.components.desktop

import androidx.annotation.DrawableRes
import id.hpdealfinder.R
import id.hpdealfinder.ui.components.HeroStageMath

/**
 * Gambar satu hero di panggung. Semua gerak dasarnya (diam, jalan, loncat, turun, terbang) ada di satu sheet [sheet]
 * yang isinya dijelaskan [HeroMoveData]; aksinya dari atlas atau sheet aksi.
 * [headX], [headY] = pusat kepala di sel atlas, untuk wajah di tombol toolbar.
 * [facesLeft] = atlasnya digambar menghadap kiri. Sheet gerak dan sheet aksi selalu menghadap kanan.
 * [actDx] = geseran gambar aksi (px sprite, ke arah hadap) supaya badannya tepat di tempat pose diamnya.
 */
class HeroLook(
    val headX: Int,
    val headY: Int,
    @DrawableRes val sheet: Int,
    val facesLeft: Boolean = false,
    val actDx: Int = 0,
)

object DesktopHeroLooks {
    fun of(id: Int): HeroLook = LOOKS.getValue(id)

    private val LOOKS: Map<Int, HeroLook> = mapOf(
        HeroStageMath.ID_WAR_MACHINE to HeroLook(24, 31, R.drawable.hero_move_war_machine, facesLeft = true),
        HeroStageMath.ID_FALCON to HeroLook(39, 31, R.drawable.hero_move_falcon, facesLeft = true),
        HeroStageMath.ID_DOCTOR_STRANGE to HeroLook(39, 28, R.drawable.hero_move_doctor_strange),
        HeroStageMath.ID_SPIDER_MAN to HeroLook(38, 32, R.drawable.hero_move_spider_man, facesLeft = true),
        HeroStageMath.ID_VISION to HeroLook(40, 25, R.drawable.hero_move_vision),
        HeroStageMath.ID_HAWKEYE to HeroLook(41, 38, R.drawable.hero_move_hawkeye, actDx = 1),
        HeroStageMath.ID_SCARLET_WITCH to HeroLook(39, 37, R.drawable.hero_move_scarlet_witch),
        HeroStageMath.ID_CAPTAIN_AMERICA to HeroLook(37, 32, R.drawable.hero_move_captain_america, actDx = 3),
        HeroStageMath.ID_THOR to HeroLook(41, 31, R.drawable.hero_move_thor, facesLeft = true),
        HeroStageMath.ID_HULK to HeroLook(47, 21, R.drawable.hero_move_hulk, actDx = -2),
        HeroStageMath.ID_IRON_MAN to HeroLook(38, 35, R.drawable.hero_move_iron_man, actDx = 2),
        HeroStageMath.ID_BLACK_WIDOW to HeroLook(37, 36, R.drawable.hero_move_black_widow, facesLeft = true, actDx = -2),
        HeroStageMath.ID_BLACK_PANTHER to HeroLook(38, 38, R.drawable.hero_move_black_panther),
    )
}
