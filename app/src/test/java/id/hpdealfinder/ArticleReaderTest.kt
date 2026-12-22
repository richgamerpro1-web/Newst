package id.hpdealfinder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.AppTab
import id.hpdealfinder.ui.RadarFeedList
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.ui.reader.ArticleReader
import id.hpdealfinder.ui.reader.returnTargets
import id.hpdealfinder.ui.swipe.PromoSwipeDeckScreen
import id.hpdealfinder.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ArticleReaderTest {
    @get:Rule
    val compose = createComposeRule()

    private fun promo(i: Int) = PromoItem(
        id = "p$i", namaEvent = "Artikel $i", freeItem = "Hadiah $i", ringkasan = "Isi $i", syaratKlaim = emptyList(),
        namaMall = "Grand Indonesia", kotaLokasi = "Jakarta", kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.GRATIS_MURNI,
        tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "", statusStok = StockStatus.TERSEDIA,
        sourceLinks = emptyList(), tags = emptyList(), eventTimestampMillis = 1_797_700_000_000L - i, isInFeed = true, isSaved = false,
        savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = 0L
    )

    private var items by mutableStateOf((0 until 20).map(::promo))
    private var behindClicks = 0
    private val closing = mutableListOf<List<String>>()
    private var closed = 0

    private fun open(start: Int) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().clickable { behindClicks++ })
                ArticleReader(
                    initial = items[start], items = items, onCoverChange = {}, onClosing = { closing += it }, onClosed = { closed++ },
                    onToggleSave = {}, onDeleteSaved = {}, onUpdateStock = { _, _ -> }, onOpenSource = {}, onOpenInAppThreads = { _, _ -> }
                )
            }
        }
        step()
    }

    private fun step() = compose.mainClock.advanceTimeBy(1_000)
    private fun position(text: String) = compose.onNodeWithTag("reader_position").assertTextEquals(text)

    @Test
    fun swipingManyTellsFeedOnlyOnceWhenClosing() {
        open(2)
        repeat(4) { compose.onNodeWithTag("reader_card").performTouchInput { swipeLeft() }; step() }
        compose.onNodeWithTag("reader_card").performTouchInput { swipeRight() }; step()
        position("6 / 20")
        assertTrue("feed tidak boleh ikut selama menggeser", closing.isEmpty())
        compose.onNodeWithTag("btn_reader_close").performClick(); step()
        assertEquals("p5", closing.single().first())
        assertEquals(1, closed)
    }

    @Test
    fun syncWhileReadingKeepsTheSameArticleAndOrder() {
        open(2)
        items = (100 until 105).map(::promo) + items.filterNot { it.id == "p3" }
        step()
        position("3 / 20")
        compose.onNodeWithTag("reader_card").performTouchInput { swipeLeft() }; step()
        position("4 / 20")
        compose.onNodeWithTag("btn_reader_close").performClick(); step()
        // p3 sudah hilang dari feed: tetangga sebelumnya menjadi cadangan.
        assertEquals(listOf("p3", "p2"), closing.single().take(2))
    }

    @Test
    fun edgesStayPutAndNoMoveMeansNoScroll() {
        open(0)
        compose.onNodeWithTag("reader_card").performTouchInput { swipeRight() }; step()
        position("1 / 20")
        compose.onNodeWithTag("btn_reader_close").performClick(); step()
        assertEquals(listOf(emptyList<String>()), closing)
        assertEquals(emptyList<String>(), returnTargets(listOf("a", "b"), 1, 1))
    }

    @Test
    fun touchesDoNotLeakToTheFeedBehind() {
        open(1)
        compose.onNodeWithTag("article_reader").performTouchInput { click(Offset(width * 0.5f, 40f)) }; step()
        assertEquals(0, behindClicks)
    }

    @Test
    fun swipeDeckBlocksTouchesAndKeepsItsCardDuringSync() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().clickable { behindClicks++ })
                PromoSwipeDeckScreen(items = items, onClose = {}, onSave = {}, onOpen = { closing += listOf(it.id) })
            }
        }
        step()
        compose.onNodeWithTag("swipe_deck_screen").performTouchInput { click(Offset(width * 0.5f, 30f)) }; step()
        assertEquals("sentuhan tembus ke feed", 0, behindClicks)
        items = (100 until 105).map(::promo) + items
        step()
        compose.onNodeWithTag("deck_top_card").performClick(); step()
        assertEquals(listOf(listOf("p0")), closing)
    }

    @Test
    fun feedJumpsToLastReadArticleOnReturn() {
        val listState = LazyListState()
        var target by mutableStateOf(emptyList<String>())
        var done = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                RadarFeedList(
                    activeTab = AppTab.PROMO, sortMode = SortMode.NEWEST, items = items, nowMillis = 1_797_700_000_000L, isSyncing = false,
                    topContentPadding = 0.dp, bottomContentPadding = 0.dp, onSyncClick = {}, onThreadsLoginClick = {}, onCardClick = {},
                    onToggleSave = {}, onUpdateStock = { _, _ -> }, onOpenSource = {}, showSpotlight = true,
                    listState = listState, scrollTo = target, onScrolled = { target = emptyList(); done++ }
                )
            }
        }
        step()
        assertEquals(0, listState.firstVisibleItemIndex)
        target = listOf("hilang", "p9", "p8")
        step()
        assertEquals(1, done)
        assertEquals("p9", listState.layoutInfo.visibleItemsInfo.first { it.offset >= 0 }.key)
    }
}
