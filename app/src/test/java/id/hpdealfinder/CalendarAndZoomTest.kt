package id.hpdealfinder

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.SuccessResult
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.calendar.PromoCalendar
import id.hpdealfinder.ui.calendar.PromoCalendarScreen
import id.hpdealfinder.ui.components.ZoomPhoto
import id.hpdealfinder.ui.reader.ArticleReader
import id.hpdealfinder.ui.theme.MallHuntTheme
import net.engawapg.lib.zoomable.ZoomState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class CalendarAndZoomTest {
    @get:Rule
    val compose = createComposeRule()

    /** 20 Des 2026 08:00 WIB. */
    private val now = Instant.parse("2026-12-20T01:00:00Z").toEpochMilli()

    private fun promo(id: String, start: String, end: String, images: List<String> = emptyList()) = PromoItem(
        id = id, namaEvent = "Artikel $id", freeItem = "Hadiah", ringkasan = "Isi", syaratKlaim = emptyList(),
        namaMall = "Grand Indonesia", kotaLokasi = "Jakarta", kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.GRATIS_MURNI,
        tanggalMulai = start, tanggalBerakhir = end, periodeTeks = "", kuotaInfo = "", statusStok = StockStatus.TERSEDIA,
        sourceLinks = emptyList(), tags = emptyList(), imageUrls = images, eventTimestampMillis = now, isInFeed = true, isSaved = false,
        savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = 0L
    )

    private val items = listOf(
        promo("a", "2026-12-20", "2026-12-24"),
        promo("b", "2026-12-24", "2027-01-05"),
        promo("c", "2026-12-20", PromoDateParser.NOT_MENTIONED),
        // Hanya tanggal mulai yang disebut: tetap ada di kalender, bukan "tanpa tanggal".
        promo("d", "2027-01-05", PromoDateParser.NOT_MENTIONED)
    )

    @Test
    fun groupsByDateAndSkipsAutoFilledStart() {
        val days = PromoCalendar.build(items)
        assertEquals(setOf(LocalDate.of(2026, 12, 24), LocalDate.of(2027, 1, 5)), days.keys)
        val d24 = days.getValue(LocalDate.of(2026, 12, 24))
        assertEquals(listOf("a"), d24.ending.map { it.id })
        assertEquals(listOf("b"), d24.starting.map { it.id })
        // Tanggal mulai = tanggal posting hanyalah isian otomatis.
        assertNull(PromoCalendar.startOf(items[0]))
        // 23:30 UTC sudah tanggal berikutnya di WIB.
        assertEquals(LocalDate.of(2026, 12, 21), PromoCalendar.today(Instant.parse("2026-12-20T23:30:00Z").toEpochMilli()))
    }

    private fun tick() = compose.mainClock.advanceTimeBy(1_500)

    @Test
    fun calendarPicksNearestDateAndOpensPromo() {
        var leaked = 0
        val opened = mutableListOf<Pair<String, List<String>>>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().clickable { leaked++ })
                PromoCalendarScreen(items, now, onClose = {}, onOpen = { i, all -> opened += i.id to all.map { it.id } })
            }
        }
        tick()
        compose.onNodeWithTag("calendar_selected").assertTextEquals("24 Desember 2026")
        compose.onNodeWithTag("calendar_undated").assertTextContains("1 promo", substring = true)
        compose.onNodeWithTag("calendar_promo_b").performClick(); tick()
        assertEquals(listOf("b" to listOf("a", "b")), opened)
        compose.onNodeWithTag("day_2026-12-25").performTouchInput { click() }; tick()
        compose.onNodeWithTag("calendar_empty").assertExists()
        compose.onNodeWithTag("btn_calendar_next").performClick(); tick()
        compose.onNodeWithTag("calendar_month").assertTextEquals("Januari 2027")
        compose.onNodeWithTag("promo_calendar").performTouchInput { click(Offset(width * 0.9f, height - 10f)) }; tick()
        assertEquals("sentuhan tembus ke feed", 0, leaked)
    }

    private fun fakeImages() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val picture = BitmapDrawable(context.resources, Bitmap.createBitmap(800, 1_000, Bitmap.Config.ARGB_8888))
        Coil.setImageLoader(
            ImageLoader.Builder(context).components {
                add(Interceptor { chain -> SuccessResult(picture, chain.request, DataSource.MEMORY) })
            }.build()
        )
    }

    @Test
    fun pinchAndDoubleTapZoomThePhoto() {
        fakeImages()
        val zoom = ZoomState(maxScale = 6f)
        compose.setContent { MallHuntTheme { ZoomPhoto("https://x/1.jpg", "Foto", zoom) } }
        compose.waitForIdle()
        compose.onNodeWithTag("zoom_photo").performTouchInput {
            pinch(center - Offset(40f, 0f), center - Offset(240f, 0f), center + Offset(40f, 0f), center + Offset(240f, 0f))
        }
        compose.waitForIdle()
        assertTrue("cubit tidak memperbesar: ${zoom.scale}", zoom.scale > 2f)
        compose.onNodeWithTag("zoom_photo").performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals("ketuk dua kali saat besar mengembalikan ukuran", 1f, zoom.scale, 0.01f)
    }

    @Test
    fun photoSwipeChangesPhotoNotArticle() {
        fakeImages()
        val withPhotos = listOf(promo("a", "", "", listOf("https://x/1.jpg", "https://x/2.jpg")), promo("b", "", ""))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme { ArticleReader(withPhotos[0], withPhotos, {}, {}, {}, {}, {}, { _, _ -> }, {}, { _, _ -> }) }
        }
        tick()
        compose.onNodeWithTag("photo_detail_a_0").performClick(); tick()
        compose.onNodeWithTag("photo_position").assertTextEquals("1 / 2")
        compose.onNodeWithTag("photo_zoom").performTouchInput { swipeLeft() }; tick()
        compose.onNodeWithTag("photo_position").assertTextEquals("2 / 2")
        compose.onNodeWithTag("btn_photo_close").performClick(); tick()
        assertTrue(compose.onAllNodesWithTag("photo_zoom").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("reader_position").assertTextEquals("1 / 2")
    }
}
