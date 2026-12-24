package id.hpdealfinder

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.AppTab
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.discover.deadlineLabel
import id.hpdealfinder.ui.discover.pickSpotlight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverTest {
    private fun promo(id: String, likes: Int, stock: StockStatus = StockStatus.TERSEDIA, at: Long = 0L) = PromoItem(
        id = id, namaEvent = id, freeItem = "x", ringkasan = "", syaratKlaim = emptyList(), namaMall = "m",
        kotaLokasi = "k", kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.SYARAT_BELANJA,
        tanggalMulai = "", tanggalBerakhir = "2099-12-31", periodeTeks = "", kuotaInfo = "", statusStok = stock,
        relevanceScore = 0, sourceLinks = emptyList(), tags = emptyList(), likeCount = likes, replyCount = 0,
        repostCount = 0, authorHandle = "@a", isAuthorVerified = false, eventTimestampMillis = at, isInFeed = true,
        isSaved = false, savedAtMillis = null, expiresAtMillis = 0L, updatedAtMillis = 0L
    )

    @Test fun spotlightSkipsSoldOutAndSortsByHeatThenNewest() {
        val list = listOf(
            promo("dingin", 1), promo("habis", 999, StockStatus.HABIS),
            promo("panasLama", 50, at = 1), promo("panasBaru", 50, at = 2)
        )
        assertEquals(listOf("panasBaru", "panasLama", "dingin"), pickSpotlight(list).map { it.id })
        assertEquals(1, pickSpotlight(list, max = 1).size)
        assertTrue(pickSpotlight(emptyList()).isEmpty())
    }

    @Test fun spotlightNeverShowsAPromoWhoseLastDayHasPassed() {
        val list = listOf(
            promo("kemarin", 9_999).copy(tanggalBerakhir = "2026-12-22"), promo("hariIni", 10).copy(tanggalBerakhir = "2026-12-23"),
            promo("tanpaTanggal", 5).copy(tanggalBerakhir = "Belum disebutkan")
        )
        assertEquals(listOf("hariIni", "tanpaTanggal"), pickSpotlight(list, todayWibIso = "2026-12-23").map { it.id })
    }

    @Test fun deadlineNeverInventsADate() {
        assertNull(deadlineLabel(null as Int?))
        assertNull(deadlineLabel(400))
        assertEquals("Sudah" to "lewat", deadlineLabel(-1))
        assertEquals("Hari" to "ini", deadlineLabel(0))
        assertEquals("Besok" to "akhir", deadlineLabel(1))
        assertEquals("5" to "hari lagi", deadlineLabel(5))
    }

    /** Teks putih di atas tiket/tab harus memenuhi kontras WCAG AA (4.5:1) di kedua ujung gradien. */
    @Test fun whiteTextIsReadableOnEveryCategory() {
        (AppTab.entries.map { CategoryStyles.of(it) } + CategoryStyles.Sosial).forEach { s ->
            listOf(s.start, s.end).forEach { c ->
                val ratio = 1.05f / (c.luminance() + 0.05f)
                assertTrue("${s.label} $c kontras $ratio", ratio >= 4.5f)
            }
        }
        assertTrue(1.05f / (Color(0xFFD9382A).luminance() + 0.05f) >= 4.5f)
    }
}
