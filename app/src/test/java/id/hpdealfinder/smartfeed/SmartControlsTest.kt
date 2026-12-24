package id.hpdealfinder.smartfeed

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.location.LocationDetection
import id.hpdealfinder.location.LocationMode
import id.hpdealfinder.location.SavedLocation
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.ui.CollapsingHeader
import id.hpdealfinder.ui.FeedScrollStates
import id.hpdealfinder.ui.components.SmartFeedActions
import id.hpdealfinder.ui.components.SmartFeedSheetBody
import id.hpdealfinder.ui.location.LocationActions
import id.hpdealfinder.ui.location.LocationSheetBody
import id.hpdealfinder.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Sheet wilayah, sheet rekomendasi, dan header yang menyingkir: setiap kendali benar-benar mengubah pengaturannya. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2600dp-xhdpi")
class SmartControlsTest {
    @get:Rule
    val compose = createComposeRule()

    private var saved by mutableStateOf(SavedLocation())
    private var prefs by mutableStateOf(SmartFeedPrefs())
    private var notifications by mutableStateOf(NotificationPrefs())
    private var allowed = false
    private var asked = 0
    private var automatic = 0

    private fun shown(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun press(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** Dialog izin Android diganti jawaban [grant], sisanya kode asli. */
    private fun locationSheet(grant: Boolean) {
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(code: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                asked++
                allowed = grant
                @Suppress("UNCHECKED_CAST")
                dispatchResult(code, (input as Array<String>).associateWith { grant })
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                MallHuntTheme {
                    LocationSheetBody(
                        regions = testCatalog.regions, saved = saved, active = ActiveRegion.of(saved, testCatalog.regions, false), prefs = prefs,
                        detection = LocationDetection.Idle, hasPermission = { allowed }, nowMillis = NOW,
                        actions = LocationActions(
                            onUseAutomatic = { automatic++ },
                            onSelectRegion = { saved = saved.copy(mode = LocationMode.MANUAL, manualRegionId = it) },
                            onClear = { saved = saved.copy(mode = LocationMode.OFF) },
                            onUpdatePrefs = { prefs = it(prefs) }
                        )
                    )
                }
            }
        }
    }

    @Test
    fun permissionIsExplainedBeforeAndroidAsks() {
        locationSheet(grant = true)
        press("location_mode_auto")
        assertTrue("penjelasan tampil dulu", shown("location_permission_explanation"))
        assertEquals("dialog Android belum muncul", 0, asked)
        press("btn_permission_continue")
        assertEquals(1, asked)
        assertEquals("lokasi otomatis baru berjalan setelah izin diberikan", 1, automatic)
        assertFalse(shown("location_permission_explanation"))
    }

    @Test
    fun manualRegionsWorkAfterPermissionIsDenied() {
        locationSheet(grant = false)
        press("location_mode_auto")
        press("btn_permission_continue")
        assertTrue(shown("location_permission_denied"))
        assertEquals(0, automatic)
        assertFalse("belum ada jangkauan tanpa wilayah", shown("radius_KM_10"))

        listOf("jakarta-pusat", "jakarta-selatan", "jakarta-utara", "jakarta-timur", "jakarta-barat", "kuta", "seminyak", "canggu", "jimbaran", "nusa-dua").forEach { id ->
            press("region_$id")
            assertEquals(id, saved.regionId)
            compose.onNodeWithTag("active_region_name").assertTextContains(testCatalog.regions.nameOf(id))
            compose.onNodeWithTag("active_region_origin").assertTextContains("dipilih", substring = true, ignoreCase = true)
        }
        press("radius_KM_10")
        assertEquals(LocationRadius.KM_10, prefs.radius)
        press("location_mode_off")
        assertEquals("", saved.regionId)
    }

    private fun smartSheet(on: Boolean = true) = compose.setContent {
        MallHuntTheme {
            SmartFeedSheetBody(
                prefs, notifications, notificationsOn = on, region = ActiveRegion.of(saved, testCatalog.regions, false),
                profile = InterestProfile.from(emptyList(), testCatalog.ranking, NOW),
                actions = SmartFeedActions(onUpdatePrefs = { prefs = it(prefs) }, onUpdateNotifications = { notifications = it(notifications) })
            )
        }
    }

    @Test
    fun recommendationChoicesAreSavedAndNeverContradict() {
        smartSheet()
        compose.onNodeWithTag("learning_status").assertTextContains("Belum cukup data", substring = true)
        press("prefer_FOOD")
        press("topic_BEAUTY")
        press("emphasis_NEARBY")
        assertEquals(SmartFeedPrefs(preferredCategories = setOf(FeedCategory.FOOD), preferredTopics = setOf(DealTopic.BEAUTY), emphasis = FeedEmphasis.NEARBY), prefs)
        press("mute_FOOD")
        assertEquals("dibisukan berarti tidak lagi disukai", emptySet<FeedCategory>(), prefs.preferredCategories)
        assertEquals(setOf(FeedCategory.FOOD), prefs.mutedCategories)
        press("prefer_FOOD")
        assertEquals(emptySet<FeedCategory>(), prefs.mutedCategories)
        press("switch_learn")
        assertFalse(prefs.learnFromActivity)
        compose.onNodeWithTag("learning_status").assertTextContains("Tidak mencatat apa pun.")
    }

    @Test
    fun everyNotificationSwitchChangesOnlyItsOwnType() {
        smartSheet()
        val expected = listOf<Pair<String, (NotificationPrefs) -> NotificationPrefs>>(
            "shopping" to { it.copy(shopping = false) }, "food" to { it.copy(food = false) }, "freebies" to { it.copy(freebies = false) },
            "giveaways" to { it.copy(giveaways = false) }, "mall" to { it.copy(mall = false) }, "flash" to { it.copy(flashSales = false) },
            "news" to { it.copy(news = true) }, "verified_only" to { it.copy(verifiedOnly = false) }, "quiet" to { it.copy(quietHours = false) }
        )
        for ((tag, change) in expected) {
            val before = notifications
            press("notify_$tag")
            assertEquals(tag, change(before), notifications)
        }
        press("notify_limit_2")
        assertEquals(2, notifications.maxPerDay)
        compose.onNodeWithTag("notify_limit_2").assertIsSelected()
    }

    @Test
    fun notificationTypesAreHiddenWhileTheMainSwitchIsOff() {
        smartSheet(on = false)
        assertTrue(shown("notifications_off"))
        assertFalse(shown("notify_food"))
    }

    @Test
    fun headerCollapsesButTheFilterStripStays() {
        val header = CollapsingHeader().apply { onMeasured(300, 100) }
        fun scroll(y: Float) = header.scrollConnection.onPreScroll(Offset(0f, y), NestedScrollSource.UserInput)
        assertEquals("gerakan feed tidak pernah diambil", Offset.Zero, scroll(-120f))
        assertEquals(-120f, header.offsetPx)
        scroll(-5_000f)
        assertEquals("100 px terbawah tetap terlihat", -200f, header.offsetPx)
        assertEquals(1f, header.collapsedFraction)
        header.onMeasured(360, 100)
        assertEquals("tetap tertutup setelah tinggi berubah", -260f, header.offsetPx)
        scroll(60f)
        header.onMeasured(300, 100)
        assertEquals(-200f, header.offsetPx)
        header.expand()
        assertEquals(0f, header.offsetPx)
    }

    @Test
    fun everyListRemembersItsOwnPlace() {
        val states = FeedScrollStates(mutableMapOf("FOOD" to LazyListState(7, 33)))
        assertEquals(7, states.of("FOOD").firstVisibleItemIndex)
        assertEquals(0, states.of("MALL").firstVisibleItemIndex)
        assertFalse("pertama kali tampil bukan penyusunan ulang", states.isRestarted("FOOD", 1))
        assertFalse(states.isRestarted("FOOD", 1))
        assertTrue(states.isRestarted("FOOD", 2))
        assertFalse("filter lain tidak ikut", states.isRestarted("MALL", 9))
    }
}
