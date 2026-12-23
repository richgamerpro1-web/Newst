package id.hpdealfinder

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import id.hpdealfinder.music.audio.AudioTap
import id.hpdealfinder.music.audio.EqParams
import id.hpdealfinder.music.audio.SoundSettings
import id.hpdealfinder.music.audio.SpectrumAnalyzer
import id.hpdealfinder.music.musicJson
import id.hpdealfinder.music.radioWindow
import id.hpdealfinder.ui.music.MusicColors
import id.hpdealfinder.ui.music.MusicStageState
import id.hpdealfinder.ui.music.VisualStyle
import id.hpdealfinder.ui.music.eqHzAt
import id.hpdealfinder.ui.music.heartScale
import id.hpdealfinder.ui.music.scrimFor
import id.hpdealfinder.ui.music.softenPixels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Hitungan di balik layar musik: keterbacaan, buram sampul, geseran equalizer, piringan, dan antrean radio. */
class MusicUiMathTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance() + 0.05f
        val y = b.luminance() + 0.05f
        return maxOf(x, y) / minOf(x, y)
    }

    @Test
    fun `teks abu-abu terbaca di atas sampul warna apa pun`() {
        var lowest = Float.MAX_VALUE
        for (h in 0 until 360 step 15) for (s in listOf(0f, 0.5f, 1f)) for (v in listOf(0.2f, 0.6f, 1f)) {
            val accent = Color.hsv(h.toFloat(), s, v)
            for (cover in listOf(accent, Color.White, Color.Black)) {
                // Ditumpuk seperti GPU menumpuknya, bukan dengan rumus yang dipakai scrimFor.
                val lit = accent.copy(alpha = 0.55f).compositeOver(cover.copy(alpha = 0.5f).compositeOver(MusicColors.Background))
                val shown = MusicColors.Background.copy(alpha = scrimFor(accent, cover)).compositeOver(lit)
                lowest = minOf(lowest, contrast(MusicColors.TextDim, shown))
            }
        }
        assertTrue("kontras terendah $lowest", lowest >= 4.5f)
        assertTrue("sampul gelap tidak perlu digelapkan", scrimFor(Color(0xFF202028), Color(0xFF101014)) < 0.1f)
    }

    @Test
    fun `sampul polos tetap polos setelah diburamkan dan tepinya tidak menggelap`() {
        val solid = Color(0xFF3366CC).toArgb()
        assertTrue(softenPixels(IntArray(40 * 40) { solid }, 40, 40, 5).all { it == solid })
        // Satu titik putih di sudut: menyebar halus, tidak ada piksel tembus pandang.
        val out = softenPixels(IntArray(40 * 40) { if (it == 0) -1 else 0xFF000000.toInt() }, 40, 40, 5)
        assertTrue(out.all { it ushr 24 == 0xFF })
        assertTrue(out[0] and 0xFF in 1..254)
        assertEquals(0, out[40 * 40 - 1] and 0xFF)
    }

    @Test
    fun `titik equalizer tepat di atas label frekuensinya`() {
        val n = EqParams.BANDS_HZ.size
        for (i in 0 until n) assertEquals(EqParams.BANDS_HZ[i], eqHzAt((i + 0.5f) / n), EqParams.BANDS_HZ[i] * 0.001f)
        val all = (0..100).map { eqHzAt(it / 100f) }
        assertTrue(all.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `denyut hati mulus dan berakhir di ukuran normal`() {
        val all = (0..200).map { heartScale(it / 200f) }
        assertEquals(1f, all.last(), 0f)
        assertTrue(all.max() > 1.25f)
        assertTrue("lompatan ${all.zipWithNext().maxOf { (a, b) -> abs(a - b) }}", all.zipWithNext().all { (a, b) -> abs(a - b) < 0.03f })
    }

    @Test
    fun `piringan berputar pelan lalu berhenti sendiri`() {
        val stage = MusicStageState(SpectrumAnalyzer(AudioTap()))
        var now = 1L
        fun run(seconds: Float, playing: Boolean): Boolean {
            var done = false
            repeat((seconds * 60).toInt()) { now += 16_666_667L; done = stage.advance(now, playing) }
            return done
        }
        assertFalse(run(3f, playing = true))
        val from = stage.spin
        run(1f, playing = true)
        assertEquals("derajat per detik", 40f, (stage.spin - from + 360f) % 360f, 1.5f)
        assertTrue("harus diam agar baterai tidak terpakai", run(4f, playing = false))
        val stopped = stage.spin
        run(1f, playing = false)
        assertEquals(stopped, stage.spin, 0.2f)
    }

    @Test
    fun `antrean radio dibatasi di sekitar stasiun yang dipilih`() {
        assertEquals(0..25, radioWindow(0, 500))
        assertEquals(75..125, radioWindow(100, 500))
        assertEquals(474..499, radioWindow(499, 500))
        assertEquals(0..0, radioWindow(0, 1))
    }

    @Test
    fun `pilihan tampilan tersimpan dan setelan lama tetap terbaca`() {
        val saved = musicJson.encodeToString(SoundSettings.serializer(), SoundSettings(visual = 3, disc = true, speed = 1.5f))
        val back = musicJson.decodeFromString(SoundSettings.serializer(), saved)
        assertEquals(VisualStyle.LED, VisualStyle.of(back.visual))
        assertTrue(back.disc)
        assertEquals("tempo sengaja tidak disimpan", 1f, back.speed, 0f)
        assertEquals(VisualStyle.BARS, VisualStyle.of(musicJson.decodeFromString(SoundSettings.serializer(), "{\"eqOn\":true}").visual))
        assertEquals(VisualStyle.BARS, VisualStyle.of(99))
        assertEquals(VisualStyle.entries.size, generateSequence(VisualStyle.BARS) { it.next }.take(VisualStyle.entries.size).toSet().size)
    }
}
