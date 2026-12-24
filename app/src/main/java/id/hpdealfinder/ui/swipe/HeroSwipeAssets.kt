package id.hpdealfinder.ui.swipe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import id.hpdealfinder.R
import id.hpdealfinder.ui.components.desktop.ActSheet
import id.hpdealfinder.ui.components.desktop.HeroAct
import id.hpdealfinder.ui.components.desktop.HeroActSheets
import id.hpdealfinder.ui.pixel.PixelSpriteSpec

/**
 * Strip dari lembar gambar pemilik repo untuk Mode Swipe, dibuat avengers-13/anim/build_app_assets.py
 * (res/drawable-nodpi, strip horizontal, transparan). Gerakan hero lainnya ada di [SwipeActData].
 */
object HeroSwipeAssets {
    /** Doctor Strange membuka portal emas (40 frame). */
    val STRANGE_PORTAL = PixelSpriteSpec(R.drawable.hero_strange_portal, 75, 60, IntArray(40) { 28 }, loop = false)

    /** Doctor Strange dengan api emas yang naik (48 frame); diputar maju-mundur. */
    val STRANGE_AURA = PixelSpriteSpec(R.drawable.hero_strange_aura, 75, 60, IntArray(48) { 60 }, loop = true)

    /** Doctor Strange menggambar mandala dengan satu tangan: semua 100 gambar dari lembarnya. */
    val STRANGE_MANDALA = PixelSpriteSpec(R.drawable.hero_strange_mandala, 75, 60, IntArray(100) { 40 }, loop = true, columns = 25)

    /** Doctor Strange membuka gerbang besar dengan dua tangan: semua 100 gambar dari lembarnya. */
    val STRANGE_GATE = PixelSpriteSpec(R.drawable.hero_strange_portal_full, 75, 60, IntArray(100) { 40 }, loop = true, columns = 25)

    /** Iron Man berlutut dan kelima batunya menyala satu per satu: frame 101 sampai 172 dari lembarnya. */
    val IRON_MAN_STONES = PixelSpriteSpec(R.drawable.hero_iron_stones, 32, 43, IntArray(72) { 50 }, loop = true, columns = 25)

    /** Bergantian saat semua kartu sudah dilihat. */
    val END_TURNS = listOf(STRANGE_MANDALA, IRON_MAN_STONES, STRANGE_GATE, STRANGE_AURA)

    /** Iron Man mendarat, berdiri, lalu menjadi debu (41 frame). */
    val IRON_MAN_LAND = PixelSpriteSpec(R.drawable.hero_ironman_land, 42, 39, IntArray(41) { 70 }, loop = false)
}

/** Gambar gerakan Mode Swipe, dimuat di latar begitu layarnya dibuka. Yang belum siap tidak ada di dalamnya. */
@Composable
internal fun rememberSwipeActs(enabled: Boolean): Map<HeroAct, ActSheet> {
    val context = LocalContext.current.applicationContext
    val sheets = remember { mutableStateMapOf<HeroAct, ActSheet>() }
    LaunchedEffect(enabled) {
        if (enabled) for (act in SwipeActData.all) if (act !in sheets) HeroActSheets.load(context, act)?.let { sheets[act] = it }
    }
    return sheets
}
