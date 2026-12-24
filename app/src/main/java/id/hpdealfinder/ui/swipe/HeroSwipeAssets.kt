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
