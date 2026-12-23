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
    val Radio by lazy { icon("MusicRadio", "M4 9h16a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-9a1 1 0 0 1 1-1Z", "M7 9 17 4", "M8.5 12.2a2.3 2.3 0 1 0 0 4.6a2.3 2.3 0 1 0 0-4.6Z", "M14 13h4", "M14 16h4") }
    val Sliders by lazy { icon("MusicSliders", "M5 4v5", "M5 13v7", "M3 11h4", "M12 4v9", "M12 17v3", "M10 15h4", "M19 4v2", "M19 10v10", "M17 8h4") }
    val Moon by lazy { icon("MusicMoon", "M20 14.5A8.5 8.5 0 1 1 9.5 4A7 7 0 0 0 20 14.5Z") }
    val Lyrics by lazy { icon("MusicLyrics", "M4 5h16", "M4 10h11", "M4 15h6", "M13 18.5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0Z", "M17 18.5V11l3.5 1.5") }
    val Leaf by lazy { icon("MusicLeaf", "M6 18C3 11 9 4 20 4c0 11-5 16-12 14.5", "M4 21c2-5 5-8 9-10") }
    val Rain by lazy { icon("MusicRain", "M7 14.5a4 4 0 0 1 .3-8A5.5 5.5 0 0 1 18 8a3.300 3.300 0 0 1-.5 6.500Z", "M9 18l-1 3", "M13 18l-1 3", "M17 18l-1 3") }
    val Waves by lazy { icon("MusicWaves", "M2 7c2.500 0 2.500-2 5-2s2.500 2 5 2 2.500-2 5-2 2.500 2 5 2", "M2 13c2.500 0 2.500-2 5-2s2.500 2 5 2 2.500-2 5-2 2.500 2 5 2", "M2 19c2.500 0 2.500-2 5-2s2.500 2 5 2 2.500-2 5-2 2.500 2 5 2") }
    val River by lazy { icon("MusicRiver", "M5 3c4 3 0 6 3 9s0 6 3 9", "M13 3c4 3 0 6 3 9s0 6 3 9") }
    val Wind by lazy { icon("MusicWind", "M3 8h11a2.500 2.500 0 1 0-2.500-2.500", "M3 12h16a2.500 2.500 0 1 1-2.500 2.500", "M3 16h8a2.500 2.500 0 1 1-2.500 2.500") }
    val Cricket by lazy { icon("MusicCricket", "M12 8c2.500 0 4 2.200 4 5s-1.500 5-4 5-4-2.200-4-5 1.500-5 4-5Z", "M10.500 8 8 3.500", "M13.500 8 16 3.500", "M8 12H4", "M16 12h4", "M8.700 16 5 19.500", "M15.300 16 19 19.500") }
    val Fan by lazy { icon("MusicFan", "M12 10.200a1.800 1.800 0 1 0 0 3.600a1.800 1.800 0 1 0 0-3.600Z", "M12 10.200C9 7 9.500 3 12.500 3s3.500 4 .5 7.300", "M13.600 12.900c4.300-1 7.500 1.500 6 4.100s-5.300 1.200-6.700-3.300", "M10.500 13c-1.300 4.200-5 5.700-6.500 3.100s1.600-5.100 6.300-4.100") }
    val Copy by lazy { icon("MusicCopy", "M9 9h11v11H9Z", "M5 15H4V4h11v1") }
    val ChevronDown by lazy { icon("MusicChevronDown", "M6 9l6 6 6-6") }
}
