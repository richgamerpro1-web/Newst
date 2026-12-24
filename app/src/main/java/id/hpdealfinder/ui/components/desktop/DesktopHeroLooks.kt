package id.hpdealfinder.ui.components.desktop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import id.hpdealfinder.R
import id.hpdealfinder.ui.components.HeroStageMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Nama dan sheet gerak satu hero. Isi sheet-nya (diam, jalan, loncat, turun, terbang) dijelaskan [HeroMoveData]; aksinya
 * punya sheet sendiri ([HeroActData]). Semuanya digambar menghadap kanan.
 * [headX], [headY] = pusat kepala saat berdiri, terhadap titik pijaknya (px sprite), untuk wajah di tombol toolbar.
 */
class HeroLook(val name: String, @DrawableRes val sheet: Int, val headX: Int, val headY: Int)

object DesktopHeroLooks {
    fun of(id: Int): HeroLook = LOOKS.getValue(id)

    /** Wajah hero: persegi berisi [size] x [size] px sprite di sekitar kepalanya, dipotong dari pose diamnya. */
    suspend fun face(context: Context, id: Int, size: Int): ImageBitmap = withContext(Dispatchers.IO) {
        val look = of(id)
        val moves = HeroMoveData.of(id)
        val cell = moves[Move.STAND].cells[0]
        val options = BitmapFactory.Options().apply { inScaled = false }
        val sheet = BitmapFactory.decodeResource(context.resources, look.sheet, options)
        val cellX = cell % moves.columns * moves.frameWidth
        val cellY = cell / moves.columns * moves.frameHeight
        val left = moves.footX + look.headX - size / 2
        val top = moves.footY + look.headY - size / 2
        val pixels = IntArray(size * size)
        // Bagian persegi yang keluar dari selnya tetap kosong, bukan terisi gambar di sel sebelahnya.
        for (y in maxOf(0, -top) until minOf(size, moves.frameHeight - top)) {
            val from = maxOf(0, -left)
            val until = minOf(size, moves.frameWidth - left)
            if (until > from) sheet.getPixels(pixels, y * size + from, size, cellX + left + from, cellY + top + y, until - from, 1)
        }
        sheet.recycle()
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private val LOOKS: Map<Int, HeroLook> = mapOf(
        HeroStageMath.ID_WAR_MACHINE to HeroLook("War Machine", R.drawable.hero_move_war_machine, 0, -40),
        HeroStageMath.ID_FALCON to HeroLook("Falcon", R.drawable.hero_move_falcon, 0, -40),
        HeroStageMath.ID_DOCTOR_STRANGE to HeroLook("Doctor Strange", R.drawable.hero_move_doctor_strange, 1, -42),
        HeroStageMath.ID_SPIDER_MAN to HeroLook("Spider-Man", R.drawable.hero_move_spider_man, 1, -36),
        HeroStageMath.ID_VISION to HeroLook("Vision", R.drawable.hero_move_vision, 1, -40),
        HeroStageMath.ID_HAWKEYE to HeroLook("Hawkeye", R.drawable.hero_move_hawkeye, 2, -34),
        HeroStageMath.ID_SCARLET_WITCH to HeroLook("Scarlet Witch", R.drawable.hero_move_scarlet_witch, -1, -36),
        HeroStageMath.ID_CAPTAIN_AMERICA to HeroLook("Captain America", R.drawable.hero_move_captain_america, 0, -38),
        HeroStageMath.ID_THOR to HeroLook("Thor", R.drawable.hero_move_thor, 1, -38),
        HeroStageMath.ID_HULK to HeroLook("Hulk", R.drawable.hero_move_hulk, 4, -46),
        HeroStageMath.ID_IRON_MAN to HeroLook("Iron Man", R.drawable.hero_move_iron_man, 1, -36),
        HeroStageMath.ID_BLACK_WIDOW to HeroLook("Black Widow", R.drawable.hero_move_black_widow, -1, -36),
        HeroStageMath.ID_BLACK_PANTHER to HeroLook("Black Panther", R.drawable.hero_move_black_panther, 0, -32),
        HeroStageMath.ID_SHANG_CHI to HeroLook("Shang-Chi", R.drawable.hero_move_shang_chi, 0, -37),
    )
}
