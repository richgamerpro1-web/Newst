package id.hpdealfinder

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.theme.AppThemeMode
import id.hpdealfinder.ui.theme.MallHuntTheme
import id.hpdealfinder.ui.tools.ToolTab
import id.hpdealfinder.ui.tools.ToolsScreen
import id.hpdealfinder.ui.tools.WheelMenu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun toolPromo(id: String, title: String, benefit: String, mall: String = "Grand Indonesia", stock: StockStatus = StockStatus.TERSEDIA) = PromoItem(
    id = id, namaEvent = title, freeItem = benefit, ringkasan = "", syaratKlaim = emptyList(), namaMall = mall, kotaLokasi = "Jakarta",
    kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.SYARAT_BELANJA, tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "",
    statusStok = stock, sourceLinks = emptyList(), tags = emptyList(), likeCount = 10, cachedSection = "PROMO", eventTimestampMillis = 0, isInFeed = true, isSaved = false,
    savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = 0
)

private val toolPromos = listOf(
    toolPromo("a", "Kopi Susu Beli 1 Gratis 1", "Kopi susu kedua gratis"),
    toolPromo("b", "Ramen Hemat Akhir Tahun", "Ramen + ocha Rp25.000", "Pakuwon Mall"),
    toolPromo("c", "Diskon Sepatu 70%", "Sepatu lari diskon 70%", "Kota Kasablanka"),
    toolPromo("d", "Martabak Manis Setengah Harga", "Martabak diskon 50%"),
    toolPromo("e", "Pizza Reguler Rp1", "Pizza kedua Rp1", stock = StockStatus.HABIS)
)

/**
 * Gulir sampai elemennya terlihat. performScrollTo() bawaan menunggu animasi gulir selesai, padahal jam di tes ini
 * dimajukan manual, jadi ia akan menunggu selamanya.
 */
private fun ComposeContentTestRule.reveal(node: SemanticsNodeInteraction): SemanticsNodeInteraction {
    repeat(8) {
        val n = node.fetchSemanticsNode()
        val screen = onNodeWithTag("tools_screen").fetchSemanticsNode().size.height
        val top = n.positionInRoot.y
        val bottom = top + n.size.height
        val dy = when {
            bottom > screen - 60 -> bottom - screen * 0.6f
            top < screen * 0.16f -> top - screen * 0.3f
            else -> return node
        }
        onNodeWithTag("tools_page").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, dy) }
        forward(700)
    }
    return node
}

/**
 * Umumkan perubahan dari sentuhan, lalu majukan jam animasi. Di HP pengumumannya otomatis lewat antrean utama. Robolectric
 * mengosongkan antrean itu di antara kelas tes, dan sesudahnya pengumum bawaan Compose bisa macet sampai proses tes berakhir.
 */
internal fun ComposeContentTestRule.forward(ms: Long) {
    runOnIdle { Snapshot.sendApplyNotifications() }
    mainClock.advanceTimeBy(ms)
}

/** Alat dipakai sungguhan: mengetik, menggeser, memutar, dan menggosok lewat sentuhan. */
@RunWith(RobolectricTestRunner::class)
// Bekas gosokan memakai Bitmap sungguhan, yang hanya ada di mode grafis asli.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ToolsScreenTest {
    @get:Rule
    val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun clean() { context.getSharedPreferences("tools", Context.MODE_PRIVATE).edit().clear().commit() }

    private fun tick(ms: Long = 1_500) = compose.forward(ms)

    private fun show(tab: ToolTab, promos: List<PromoItem> = toolPromos, onOpen: (PromoItem, List<PromoItem>) -> Unit = { _, _ -> }, onFind: (String) -> Unit = {}, leaked: () -> Unit = {}) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme {
                Box(Modifier.fillMaxSize().clickable { leaked() })
                ToolsScreen(promos, onClose = {}, onOpenPromo = onOpen, onFindFood = onFind, startTab = tab)
            }
        }
        tick()
    }

    @Test
    fun calculatorFollowsTypingSlidersAndButtons() {
        show(ToolTab.DEAL)
        compose.onNodeWithTag("deal_pay").assertTextEquals("Rp125.000")
        compose.onNodeWithTag("deal_price").performTextReplacement("300.000 rupiah"); tick()
        compose.onNodeWithTag("deal_pay").assertTextEquals("Rp150.000")
        compose.onNodeWithTag("deal_extra").performSemanticsAction(SemanticsActions.SetProgress) { it(20f) }; tick()
        compose.onNodeWithTag("deal_pay").assertTextEquals("Rp120.000")
        compose.onNodeWithTag("deal_saved_percent").assertTextEquals("60%")
        compose.onNodeWithTag("deal_insight").assertTextContains("setara 60%", substring = true)
        compose.reveal(compose.onNodeWithTag("deal_cap")).performTextInput("40000"); tick()
        compose.onNodeWithTag("deal_pay").assertTextEquals("Rp260.000")
        compose.reveal(compose.onNodeWithTag("deal_restaurant")).performClick(); tick()
        compose.onNodeWithTag("deal_pay").assertTextEquals("Rp300.300")
        compose.reveal(compose.onNodeWithText("+")).performClick(); tick()
        compose.onNodeWithTag("deal_per_person").assertTextEquals("Rp150.200 per orang")
        compose.reveal(compose.onNodeWithText("Ulangi")).performClick(); tick()
        compose.onNodeWithTag("deal_pay").assertTextEquals("Rp0")
        compose.onNodeWithTag("deal_people").assertTextEquals("1")
    }

    @Test
    fun wheelSpinsStopsAndOffersTheWinner() {
        var find: String? = null
        show(ToolTab.WHEEL, onFind = { find = it })
        compose.onNodeWithTag("wheel_spin").performClick(); tick(1_000)
        compose.onNodeWithTag("wheel_spin").assertIsNotEnabled()
        assertEquals("belum ada pemenang selama berputar", 0, compose.onAllNodesWithTag("wheel_winner").fetchSemanticsNodes().size)
        tick(6_000)
        compose.onNodeWithTag("wheel_winner").assertExists()
        compose.reveal(compose.onNodeWithTag("wheel_action")).performClick(); tick()
        assertTrue("$find", find in WheelMenu.DEFAULT)
        compose.reveal(compose.onNodeWithTag("wheel_nearby")).performClick(); tick()
        val map = shadowOf(context as android.app.Application).nextStartedActivity
        assertEquals("geo:0,0?q=" + android.net.Uri.encode("$find terdekat"), map.dataString)
    }

    @Test
    fun winnerOpensItsRealPromosWhenThereAreAny() {
        WheelMenu.save(context, listOf("Kopi Susu", "kopi  gratis"))
        var opened: Pair<String, List<String>>? = null
        show(ToolTab.WHEEL, onOpen = { p, all -> opened = p.id to all.map { it.id } })
        compose.onNodeWithTag("wheel_spin").performClick(); tick(7_000)
        compose.waitUntil(5_000) { tick(50); compose.onAllNodesWithText("Lihat 1 promonya").fetchSemanticsNodes().isNotEmpty() }
        compose.reveal(compose.onNodeWithTag("wheel_action")).performClick(); tick()
        assertEquals("a" to listOf("a"), opened)
    }

    @Test
    fun flickingTheWheelAlsoPicksAWinner() {
        show(ToolTab.WHEEL)
        compose.onNodeWithTag("wheel_face").performTouchInput {
            down(Offset(width * 0.2f, height * 0.25f))
            repeat(6) { moveBy(Offset(width * 0.09f, -height * 0.01f), delayMillis = 12) }
            up()
        }
        tick(12_000)
        compose.onNodeWithTag("wheel_winner").assertExists()
    }

    @Test
    fun wheelMenuIsEditableAndRemembered() {
        show(ToolTab.WHEEL)
        compose.reveal(compose.onNodeWithTag("wheel_add_field")).performTextInput("  Martabak   Telur "); tick()
        compose.onNodeWithTag("wheel_add").performClick(); tick()
        assertEquals(WheelMenu.DEFAULT + "Martabak Telur", WheelMenu.load(context))
        compose.reveal(compose.onNodeWithText("Bakso")).performClick(); tick()
        assertTrue("Bakso" !in WheelMenu.load(context))
        assertNull("nama kembar ditolak", WheelMenu.add(listOf("Bakso"), "bakso"))
        assertNull("roda penuh", WheelMenu.add(List(WheelMenu.MAX) { "m$it" }, "baru"))
    }

    @Test
    fun wheelCanUseRealFoodPromos() {
        var opened: Pair<String, List<String>>? = null
        show(ToolTab.WHEEL, onOpen = { p, all -> opened = p.id to all.map { it.id } })
        // Penyaringan makanan berjalan di thread lain.
        compose.waitUntil(5_000) { tick(50); compose.onAllNodesWithTag("wheel_promos").fetchSemanticsNodes().any { n -> n.config.any { "3" in it.value.toString() } } }
        compose.onNodeWithTag("wheel_promos").performClick(); tick()
        compose.onNodeWithTag("wheel_spin").performClick(); tick(7_000)
        compose.reveal(compose.onNodeWithTag("wheel_action")).performClick(); tick()
        // Sepatu bukan makanan dan pizza sudah habis.
        assertEquals(setOf("a", "b", "d"), opened!!.second.toSet())
        assertTrue(opened!!.first in opened!!.second)
    }

    @Test
    fun scratchingHalfTheCardRevealsAPromo() {
        val opened = mutableListOf<String>()
        show(ToolTab.SCRATCH, onOpen = { p, _ -> opened += p.id })
        assertEquals(0, compose.onAllNodesWithTag("scratch_open").fetchSemanticsNodes().size)
        compose.onNodeWithTag("scratch_foil").performTouchInput {
            down(Offset(10f, 60f)); moveTo(Offset(width - 10f, 60f)); up()
        }
        tick()
        assertEquals("satu goresan belum cukup", 0, compose.onAllNodesWithTag("scratch_open").fetchSemanticsNodes().size)
        compose.onNodeWithTag("scratch_foil").performTouchInput {
            down(Offset(10f, 60f))
            for (y in 60..height - 40 step 70) { moveTo(Offset(width - 10f, y.toFloat())); moveTo(Offset(10f, y + 35f)) }
            up()
        }
        tick(2_500)
        compose.reveal(compose.onNodeWithTag("scratch_open")).performClick(); tick()
        assertEquals(1, opened.size)
        assertTrue(opened[0] in setOf("a", "b", "c", "d"))
        // Kartu berikutnya tertutup lagi dan isinya berbeda.
        compose.onNodeWithTag("scratch_next").performClick(); tick(2_500)
        compose.onNodeWithTag("scratch_skip").performClick(); tick(2_500)
        compose.onNodeWithTag("scratch_open").performClick(); tick()
        assertTrue("${opened}", opened[1] != opened[0])
    }

    /** Dua promo saja: kartu pertama pasti muncul lagi, dan harus tertutup lagi. */
    @Test
    fun aPromoThatComesBackIsCoveredAgain() {
        val opened = mutableListOf<String>()
        show(ToolTab.SCRATCH, promos = toolPromos.filter { it.id in setOf("a", "b") }, onOpen = { p, _ -> opened += p.id })
        repeat(3) { round ->
            assertEquals("kartu ke-$round harus tertutup", 0, compose.onAllNodesWithTag("scratch_open").fetchSemanticsNodes().size)
            compose.onNodeWithTag("scratch_skip").performClick(); tick(2_500)
            compose.onNodeWithTag("scratch_open").performClick(); tick()
            compose.onNodeWithTag("scratch_next").performClick(); tick(2_500)
            // Kartu di antaranya dilewati tanpa dibuka.
            compose.onNodeWithTag("scratch_foil").assertExists()
            compose.onNodeWithTag("scratch_next").performClick(); tick(2_500)
        }
        assertEquals("selalu promo yang sama yang kembali", 1, opened.toSet().size)
    }

    /** Sinkronisasi yang mengosongkan daftar promo tidak boleh mengganti isi roda atau membuang hasilnya. */
    @Test
    fun promosDisappearingMidSpinDoNotChangeTheWheel() {
        val feed = mutableStateOf(toolPromos)
        var opened: PromoItem? = null
        compose.mainClock.autoAdvance = false
        compose.setContent { MallHuntTheme { ToolsScreen(feed.value, onClose = {}, onOpenPromo = { p, _ -> opened = p }, onFindFood = {}, startTab = ToolTab.WHEEL) } }
        tick()
        compose.waitUntil(5_000) { tick(50); compose.onAllNodesWithText("Promo makan (3)").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("wheel_promos").performClick(); tick()
        compose.onNodeWithTag("wheel_spin").performClick(); tick(800)
        feed.value = emptyList(); tick(200)
        compose.waitUntil(5_000) { tick(50); compose.onAllNodesWithText("Promo makan belum ada").fetchSemanticsNodes().isNotEmpty() }
        tick(9_000)
        compose.reveal(compose.onNodeWithTag("wheel_action")).performClick(); tick()
        assertTrue("$opened", opened?.id in setOf("a", "b", "d"))
    }

    @Test
    fun emptyFeedAndBackgroundTouches() {
        var leaked = 0
        show(ToolTab.SCRATCH, promos = emptyList(), leaked = { leaked++ })
        compose.onNodeWithText("Belum ada promo untuk digosok").assertExists()
        compose.onNodeWithTag("tools_screen").performTouchInput { click(Offset(width / 2f, height - 12f)) }; tick()
        assertEquals("sentuhan tembus ke feed", 0, leaked)
        compose.onNodeWithTag("tool_tab_DEAL").performClick(); tick()
        compose.onNodeWithTag("deal_pay").assertExists()
    }
}

/** Potret Alat (tidak pernah menggagalkan build, lihat UiScreenshotTest). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class ToolsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()
    private val outDir = File("build/ui-shots").apply { mkdirs() }

    private fun shoot(name: String, dark: Boolean, tab: ToolTab, promos: List<PromoItem> = toolPromos, act: () -> Unit = {}) {
        runCatching {
            compose.mainClock.autoAdvance = false
            compose.setContent {
                MallHuntTheme(themeMode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT) { ToolsScreen(promos, {}, { _, _ -> }, {}, startTab = tab) }
            }
            compose.mainClock.advanceTimeBy(1_500)
            act()
            compose.onRoot().captureRoboImage(File(outDir, "$name.png").path, roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record))
            println("UI-SHOT saved $name")
        }.onFailure { println("UI-SHOT gagal $name: " + it.stackTraceToString().lines().take(40).joinToString(" | ")) }
    }

    private fun go(ms: Long) = compose.forward(ms)
    private fun fillDeal() {
        compose.onNodeWithTag("deal_price").performTextReplacement("300000")
        compose.onNodeWithTag("deal_extra").performSemanticsAction(SemanticsActions.SetProgress) { it(20f) }
        go(1_500)
    }

    @Test fun dealLight() = shoot("tools-deal", false, ToolTab.DEAL) { fillDeal() }
    @Test fun dealDark() = shoot("tools-deal-dark", true, ToolTab.DEAL) { fillDeal() }
    @Test fun dealRolling() = shoot("tools-deal-rolling", false, ToolTab.DEAL) { compose.onNodeWithTag("deal_price").performTextReplacement("987654"); go(110) }
    @Test fun dealBottom() = shoot("tools-deal-bottom", false, ToolTab.DEAL) {
        fillDeal()
        compose.reveal(compose.onNodeWithTag("deal_cap")).performTextInput("100000")
        compose.reveal(compose.onNodeWithTag("deal_restaurant")).performClick()
        repeat(3) { compose.reveal(compose.onNodeWithText("+")).performClick(); go(100) }
        compose.reveal(compose.onNodeWithText("Ulangi")); go(1_000)
    }
    @Test fun wheelLight() = shoot("tools-wheel", false, ToolTab.WHEEL)
    @Test fun wheelSpinning() = shoot("tools-wheel-spin", true, ToolTab.WHEEL) { compose.onNodeWithTag("wheel_spin").performClick(); go(700) }
    @Test fun wheelWinner() = shoot("tools-wheel-win", false, ToolTab.WHEEL) { compose.onNodeWithTag("wheel_spin").performClick(); go(5_600) }
    @Test fun wheelPromos() = shoot("tools-wheel-promo", true, ToolTab.WHEEL) {
        repeat(20) { Thread.sleep(20); go(50) }
        compose.onNodeWithTag("wheel_promos").performClick(); go(500)
        compose.onNodeWithTag("wheel_spin").performClick(); go(6_400)
    }
    @Test fun scratchClosed() = shoot("tools-scratch", false, ToolTab.SCRATCH)
    @Test fun scratchHalf() = shoot("tools-scratch-half", true, ToolTab.SCRATCH) {
        compose.onNodeWithTag("scratch_foil").performTouchInput {
            down(Offset(width * 0.12f, height * 0.42f))
            for (i in 1..14) moveTo(Offset(width * (0.12f + 0.055f * i), height * (0.42f + if (i % 2 == 0) 0.16f else -0.04f)), delayMillis = 16)
        }
        go(60)
    }
    @Test fun scratchOpen() = shoot("tools-scratch-open", false, ToolTab.SCRATCH) { compose.onNodeWithTag("scratch_skip").performClick(); go(1_300) }
    @Test fun scratchEmpty() = shoot("tools-scratch-empty", false, ToolTab.SCRATCH, promos = emptyList())
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun dealNarrow() = shoot("tools-deal-narrow", false, ToolTab.DEAL) { fillDeal() }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun wheelNarrow() = shoot("tools-wheel-narrow", false, ToolTab.WHEEL)
}
