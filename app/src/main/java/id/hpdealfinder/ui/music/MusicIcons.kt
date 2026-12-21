package id.hpdealfinder.ui.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ikon tambahan khusus Musik, bergaya garis sama dengan MhIcons (digambar sendiri, bukan aset pihak lain). */
internal object MusicIcons {
    private fun icon(name: String, vararg d: String): ImageVector {
        val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (p in d) {
            b.addPath(
                pathData = addPathNodes(p),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        return b.build()
    }

    val Home by lazy { icon("MusicHome", "M3 10.5 12 3l9 7.5", "M5 9.5V20a1 1 0 0 0 1 1h4v-6h4v6h4a1 1 0 0 0 1-1V9.5") }
    val Compass by lazy { icon("MusicCompass", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20Z", "M15.5 8.5 13.5 13.5 8.5 15.5 10.5 10.5Z") }
    val Library by lazy { icon("MusicLibrary", "M4 4v16", "M8 4v16", "M12.5 4.5l4 15", "M17 4l4 15.5") }
    val Queue by lazy { icon("MusicQueue", "M3 6h13", "M3 12h9", "M3 18h7", "M17 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0Z", "M21 18V8l-4 1.5") }
    val ListPlus by lazy { icon("MusicListPlus", "M3 6h12", "M3 12h12", "M3 18h7", "M18 14v8", "M14 18h8") }
    val Disc by lazy { icon("MusicDisc", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20Z", "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z", "M6.5 12a5.5 5.5 0 0 1 5.5-5.5") }
    val WifiOff by lazy { icon("MusicWifiOff", "M2 2l20 20", "M8.5 16.5a5 5 0 0 1 7 0", "M5 12.9a10 10 0 0 1 5.2-2.8", "M19 12.9a10 10 0 0 0-2.2-1.6", "M2 8.8a15 15 0 0 1 4.2-2.6", "M22 8.8A15 15 0 0 0 11 5", "M12 20h.01") }
    val Edit by lazy { icon("MusicEdit", "M4 20h4L19 9l-4-4L4 16Z", "M13.5 6.5l4 4") }
    val Trending by lazy { icon("MusicTrending", "M3 17l6-6 4 4 8-8", "M15 7h6v6") }
    val ChevronDown by lazy { icon("MusicChevronDown", "M6 9l6 6 6-6") }
}
