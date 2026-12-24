package id.hpdealfinder

import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.ui.music.MiniPlayer
import id.hpdealfinder.ui.animation.liquid.LiquidSwipeTransition
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.SourceLink
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.EmptyStateView
import id.hpdealfinder.ui.components.PromoCard
import id.hpdealfinder.ui.theme.AppThemeMode
import id.hpdealfinder.ui.theme.MallHuntTheme
import id.hpdealfinder.ui.motion.staggeredEntrance
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.ApkChatMessage
import id.hpdealfinder.data.ai.CatalogModel
import id.hpdealfinder.data.ai.ChatbotUiState
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiPolicy
import id.hpdealfinder.data.ai.OfflineDigest
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.ui.components.ChatMessageBubble
import id.hpdealfinder.ui.components.FreeAiWaitingCard
import id.hpdealfinder.ui.components.FreeOnlyAiPanel
import id.hpdealfinder.ui.intro.NewstIntro
import id.hpdealfinder.ui.swipe.DeckFilter
import id.hpdealfinder.ui.swipe.PromoSwipeDeckScreen
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.ui.AiMode
import id.hpdealfinder.ui.AiModeSwitch
import id.hpdealfinder.ui.AppTab
import id.hpdealfinder.ui.RadarFeedList
import id.hpdealfinder.ui.RadarScreenState
import id.hpdealfinder.ui.ThreadsHeaderBar
import id.hpdealfinder.ui.components.PromoDetailBody
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.discover.QuickAction
import id.hpdealfinder.ui.glasmio.GlasmioBackdropHost
import id.hpdealfinder.ui.glasmio.GlasmioFloatingBottomBar
import id.hpdealfinder.ui.glasmio.GlasmioNavItem
import id.hpdealfinder.ui.glasmio.glasmioGlassSurface
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.AuroraBackdrop
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import id.hpdealfinder.ui.reader.ArticleReader
import id.hpdealfinder.ui.calendar.PromoCalendarScreen
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.local.PromotionVerificationEntity
import id.hpdealfinder.discovery.MallBrowser
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.location.LocationDetection
import id.hpdealfinder.location.LocationMode
import id.hpdealfinder.location.SavedLocation
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.smartfeed.DealTopic
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.smartfeed.InterestProfile
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import id.hpdealfinder.smartfeed.testCatalog
import id.hpdealfinder.ui.FeedCategoryStrip
import id.hpdealfinder.ui.FeedListActions
import id.hpdealfinder.ui.FeedTail
import id.hpdealfinder.ui.FreshContentPill
import id.hpdealfinder.ui.components.CardFeedback
import id.hpdealfinder.ui.components.PromoTrustSection
import id.hpdealfinder.ui.components.RecheckState
import id.hpdealfinder.ui.components.SmartFeedActions
import id.hpdealfinder.ui.components.SmartFeedSheetBody
import id.hpdealfinder.ui.location.LocationActions
import id.hpdealfinder.ui.location.LocationSheetBody
import id.hpdealfinder.ui.mall.MallSheetBody
import id.hpdealfinder.ui.mall.MallShelf
import id.hpdealfinder.ui.tab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Memotret UI di JVM (Robolectric native graphics) supaya tampilan bisa diperiksa tanpa HP.
 * Hasil: file PNG di app/build/ui-shots. Tes ini tidak pernah menggagalkan build; kegagalan hanya dicetak.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class UiScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val outDir = File("build/ui-shots").apply { mkdirs() }
    private val now = 1_797_700_000_000L


    private fun shoot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        runCatching {
            // Animasi tak berujung (shimmer, salju) membuat Compose tidak pernah "idle": jam dimajukan manual.
            compose.mainClock.autoAdvance = false
            compose.setContent {
                MallHuntTheme(themeMode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT) {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) { content() }
                }
            }
            compose.mainClock.advanceTimeBy(1_500)
            compose.onRoot().captureRoboImage(
                filePath = File(outDir, "$name.png").path,
                roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)
            )
            println("UI-SHOT saved $name")
        }.onFailure { println("UI-SHOT gagal $name: " + it.stackTraceToString().lines().take(40).joinToString(" | ")) }
    }

    private fun sample(id: String, title: String, mall: String, kategori: KategoriPromo, effort: EffortLevel,
                       stock: StockStatus, ageMin: Long, saved: Boolean, likes: Int) = PromoItem(
        id = id,
        namaEvent = title,
        freeItem = "Tumbler eksklusif",
        ringkasan = "Gratis tumbler untuk 100 pengunjung pertama yang menunjukkan aplikasi di kasir lantai dasar.",
        syaratKlaim = listOf("Follow akun resmi", "Tunjukkan aplikasi di kasir"),
        namaMall = mall,
        kotaLokasi = "Jakarta",
        kategori = kategori,
        effortLevel = effort,
        tanggalMulai = "2026-12-20",
        tanggalBerakhir = "2026-12-27",
        periodeTeks = "20–27 Des 2026",
        kuotaInfo = "100 orang pertama",
        statusStok = stock,
        relevanceScore = 80,
        sourceLinks = listOf(SourceLink("Threads", "https://www.threads.net/@contoh/post/1")),
        tags = listOf("gratis", "natal"),
        likeCount = likes,
        replyCount = 12,
        repostCount = 4,
        authorHandle = "@promojakarta",
        isAuthorVerified = true,
        eventTimestampMillis = now - ageMin * 60_000L,
        isInFeed = true,
        isSaved = saved,
        savedAtMillis = null,
        expiresAtMillis = now + 6L * 86_400_000L,
        updatedAtMillis = now
    )

    private val items = listOf(
        sample("a", "Natal Ceria: Tumbler Gratis", "Grand Indonesia", KategoriPromo.FREEBIES, EffortLevel.GRATIS_MURNI,
            StockStatus.TERSEDIA, 12, false, 248),
        sample("b", "Buy 1 Get 1 Kopi Susu", "Pakuwon Mall", KategoriPromo.PROMO, EffortLevel.SYARAT_BELANJA,
            StockStatus.BELUM_TERVERIFIKASI, 190, true, 57),
        sample("c", "Giveaway Voucher 100rb", "Senayan City", KategoriPromo.GIVEAWAY, EffortLevel.MODAL_REVIEW,
            StockStatus.HABIS, 2_000, false, 9)
    )

    @Composable
    private fun Feed() {
        items.forEach {
            PromoCard(item = it, isSavedTab = false, nowMillis = now, onCardClick = {}, onToggleSave = {},
                onUpdateStock = {}, onOpenSource = {})
        }
    }

    /** Beberapa frame animasi masuk kartu + api "Hot" + denyut "Baru", untuk dirangkai jadi GIF. */
    @Test fun feedMotionFrames() {
        runCatching {
            compose.mainClock.autoAdvance = false
            compose.setContent {
                MallHuntTheme(themeMode = AppThemeMode.LIGHT) {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
                        items.forEachIndexed { i, it ->
                            PromoCard(item = it, isSavedTab = false, nowMillis = now, onCardClick = {}, onToggleSave = {},
                                onUpdateStock = {}, onOpenSource = {}, modifier = Modifier.staggeredEntrance(i, true))
                        }
                    }
                }
            }
            for (f in 0 until 12) {
                compose.onRoot().captureRoboImage(
                    filePath = File(outDir, "motion-%02d.png".format(f)).path,
                    roborazziOptions = RoborazziOptions(
                        taskType = RoborazziTaskType.Record,
                        recordOptions = RoborazziOptions.RecordOptions(resizeScale = 0.4)
                    )
                )
                compose.mainClock.advanceTimeBy(90)
            }
            println("UI-SHOT saved motion frames")
        }.onFailure { println("UI-SHOT gagal motion: " + it.stackTraceToString().lines().take(12).joinToString(" | ")) }
    }

    /** Frame tengah liquid swipe: promo berikutnya muncul dari kanan dengan gelombang + riak. */
    @Test fun liquidSwipeFrame() = shoot("liquid-swipe", dark = false) {
        Box(Modifier.fillMaxWidth().height(560.dp)) {
            LiquidSwipeTransition(
                current = items[0],
                previous = null,
                next = items[1],
                pageKey = { it.id },
                onCommit = {},
                pageBackground = MaterialTheme.colorScheme.background,
                waveTint = Color(0xFF2997FF),
                previewProgress = 0.42f,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                PromoCard(item = page, isSavedTab = false, nowMillis = now, onCardClick = {}, onToggleSave = {},
                    onUpdateStock = {}, onOpenSource = {})
            }
        }
    }

    @Test fun miniPlayer() = shoot("mini-player", dark = false) {
        MiniPlayer(
            state = MusicUiState(connected = true, hasMedia = true, isPlaying = true, title = "Evaluasi",
                artist = "Hindia", positionMs = 74_000, durationMs = 213_000),
            onOpen = {},
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )
    }

    /** Status AI gratis seperti hasil cek katalog asli 20 Des 2026: hanya AI-1 tersisa, AI-9 terkunci. */
    private fun liveFreeAiGuard(): FreeAiGuardState = FreeAiPolicy.applyCatalog(
        FreeAiGuardState(),
        listOf(CatalogModel(setOf("openai-fast", "openai"), "anonymous", false, "openai-fast")),
        now - 5 * 60_000L
    )

    @Composable
    private fun FreeAiPanelShot() {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            FreeOnlyAiPanel(
                guard = liveFreeAiGuard(),
                preferredProvider = AiProviderId.AUTO,
                onSelectProvider = {},
                onConfirmFirebaseNoBilling = {},
                onReenableProvider = {},
                onCheckNow = {},
                nowMillis = now
            )
        }
    }

    @Test fun freeAiPanelLight() = shoot("free-ai-panel-light", dark = false) { FreeAiPanelShot() }
    @Test fun freeAiPanelDark() = shoot("free-ai-panel-dark", dark = true) { FreeAiPanelShot() }

    @Test fun chatWaitingForFreeAi() = shoot("chat-waiting-free-ai", dark = true) {
        Box(Modifier.padding(16.dp)) {
            FreeAiWaitingCard(
                state = ChatbotUiState.WaitingForFreeAi(
                    startedAtMillis = System.currentTimeMillis(),
                    untilMillis = System.currentTimeMillis() + 45_000L,
                    reason = "AI-1: OpenAI Fast: HTTP 402: batas gratis tercapai, menunggu",
                    lastUserPrompt = "Promo gratis hari ini?"
                ),
                onCancel = {}
            )
        }
    }

    /** Jawaban pembuka chat tanpa AI cloud: yang untuk hari ini dulu, lalu berita AI yang ditulis HP. */
    @Composable
    private fun ChatOpening() {
        val noon = now + 12 * 3_600_000L
        fun posted(id: String, title: String, text: String, hoursAgo: Long) = sample(id, title, "Mall Uji", KategoriPromo.PROMO, EffortLevel.GRATIS_MURNI, StockStatus.TERSEDIA, (hoursAgo - 12) * 60, false, 40)
            .copy(freeItem = text, ringkasan = text, cachedSection = "PROMO", authorHandle = "@$id", sourceLinks = listOf(SourceLink("Threads", "https://www.threads.com/@$id/post/A1")))
        fun news(id: String, title: String, hoursAgo: Long) = posted(id, title, title, hoursAgo).copy(
            kategori = KategoriPromo.AI, cachedSection = "AI", sourceChannel = NewsFeed.CHANNEL, namaMall = NewsFeed.LABEL, kotaLokasi = Places.NATIONWIDE,
            authorHandle = "Media $id", sourceLinks = listOf(SourceLink("Google Berita", "https://news.google.com/rss/articles/$id"))
        )
        val feed = listOf(
            posted("kedaiuji", "Kopi susu cuma 10 ribu", "Khusus setiap hari Minggu selama Desember 2026", 9),
            posted("tokotas", "Diskon tas sampai 40%", "Diskon 40% untuk semua tas ransel", 1),
            news("Satu", "Claude versi baru resmi hadir, ini yang berubah", 2),
            news("Dua", "Gemini dipakai di layar mobil listrik", 3)
        )
        val question = "Ringkas yang terbaru hari ini"
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChatMessageBubble(ApkChatMessage("u", true, question, noon), animateEntrance = false, typewriter = false)
            ChatMessageBubble(ApkChatMessage("a", false, OfflineDigest.answer(question, feed, emptyList(), noon), noon, OfflineDigest.BADGE), animateEntrance = false, typewriter = false)
        }
    }

    @Test fun chatOpeningLight() = shoot("chat-opening-light", dark = false) { ChatOpening() }
    @Test fun chatOpeningDark() = shoot("chat-opening-dark", dark = true) { ChatOpening() }

    @Test fun swipeDeck() = shoot("swipe-deck-3d", dark = true) {
        Box(Modifier.height(820.dp)) {
            PromoSwipeDeckScreen(items = items, onClose = {}, onSave = {}, onOpen = {}, initialFilter = DeckFilter.ALL)
        }
    }

    /** Beberapa bingkai intro pembuka pada waktu tertentu. */
    @Test fun introFrames() {
        runCatching {
            compose.mainClock.autoAdvance = false
            compose.setContent {
                MallHuntTheme(themeMode = AppThemeMode.DARK) {
                    Box(Modifier.height(820.dp).fillMaxWidth().background(Color(0xFFF4F1EA))) { NewstIntro(onFinished = {}) }
                }
            }
            var t = 0L
            listOf(250L, 700L, 1_200L, 1_650L).forEach { at ->
                compose.mainClock.advanceTimeBy(at - t)
                t = at
                compose.onRoot().captureRoboImage(
                    filePath = File(outDir, "intro-${at}ms.png").path,
                    roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)
                )
            }
            println("UI-SHOT saved intro frames")
        }.onFailure { println("UI-SHOT gagal intro: " + it.stackTraceToString().lines().take(30).joinToString(" | ")) }
    }

    /** Beranda utuh: header kaca, pintasan, korsel, kartu, dan navigasi seperti di HP. */
    @Composable
    private fun Home(tab: AppTab, aiMode: AiMode = AiMode.NEWS, offersFreeAi: Boolean = false) {
        val feed = if (aiMode == AiMode.REFERRAL) {
            listOf("Bagi guest pass Claude Code, sisa 2 slot" to "CONTOH-kode01", "Yang mau coba Claude Pro gratis 7 hari" to "CONTOH-kode02").mapIndexed { i, (t, c) ->
                ClaudeReferral.tag(
                    sample("ref$i", t, "Threads", KategoriPromo.AI, EffortLevel.GRATIS_MURNI, StockStatus.BELUM_TERVERIFIKASI, 20L + i, false, 14)
                        .copy(ringkasan = "Siapa cepat dia dapat ya, tinggal klik linknya.", tanggalBerakhir = "Tidak disebutkan"),
                    "https://claude.ai/referral/$c"
                )
            }
        } else if (tab == AppTab.MAKAN) {
            listOf(Triple("Ayam Geprek Diskon 50%", "Diskon 50% ayam geprek", 310), Triple("Beli 1 Gratis 1 Kopi Susu", "Kopi susu kedua gratis", 180), Triple("Ramen Hemat Rp25.000", "Ramen + ocha Rp25.000", 95))
                .mapIndexed { i, (t, b, likes) ->
                    sample("m$i", t, "Grand Indonesia", KategoriPromo.PROMO, EffortLevel.SYARAT_BELANJA, StockStatus.TERSEDIA, 12L * (i + 1), false, likes)
                        .copy(freeItem = b, ringkasan = "Berlaku untuk makan di tempat, selama persediaan masih ada.")
                }
        } else items + sample("d", "Festival Kuliner Akhir Tahun", "Kota Kasablanka", KategoriPromo.EVENT,
            EffortLevel.GRATIS_MURNI, StockStatus.TERSEDIA, 45, false, 91)
        val style = CategoryStyles.of(tab)
        val quick = listOf(
            QuickAction("Swipe", MhIcons.LocalFireDepartmentFilled, CategoryStyles.Promo, "q1") {},
            QuickAction("Kalender", MhIcons.CalendarMonth, CategoryStyles.Gratis, "d") {},
                    QuickAction("Musik", MhIcons.MusicNote, CategoryStyles.Ai, "q2") {},
                    QuickAction("Alat", id.hpdealfinder.ui.tools.ToolIcons.Calculator, CategoryStyles.Makan, "q6") {},
            QuickAction("Radar", MhIcons.Public, CategoryStyles.Mall, "q3") {},
            QuickAction("Pixel", MhIcons.AutoAwesome, CategoryStyles.Saved, "q5") {}
        )
        Box(Modifier.fillMaxWidth().height(860.dp)) {
            GlasmioBackdropHost(
                modifier = Modifier.fillMaxSize(),
                sampledContent = {
                    AuroraBackdrop(Modifier.fillMaxWidth().height(360.dp), tint = style.glow)
                    RadarFeedList(
                        activeTab = tab, aiMode = aiMode, sortMode = SortMode.NEWEST, items = feed, nowMillis = now, isSyncing = false,
                        topContentPadding = if (tab == AppTab.AI) 160.dp else 128.dp, bottomContentPadding = 90.dp, onSyncClick = {}, onThreadsLoginClick = {},
                        onCardClick = {}, onToggleSave = {}, onUpdateStock = { _, _ -> }, onOpenSource = {},
                        quickActions = if (tab == AppTab.ALL) quick else emptyList(), showSpotlight = tab != AppTab.AI, showFreeAiOffer = offersFreeAi
                    )
                },
                overlayContent = {
                    Column(Modifier.fillMaxWidth().glasmioGlassSurface(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))) {
                        ThreadsHeaderBar(
                            state = RadarScreenState(activeTab = tab, aiMode = aiMode, totalFeedCount = 4, nowMillis = now), isSyncing = false,
                            onOpenLocation = {}, onAiProviderSelected = {}, onOpenThreadsLogin = {}, onAddSecondAccount = {},
                            onSwitchAccount = {}, onRemoveAccount = {}, onOpenSettings = {}, onOpenCodeExport = {}, onSyncClick = {}
                        )
                        if (tab == AppTab.AI) AiModeSwitch(aiMode, 4, 2, onSelect = {}, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    }
                    GlasmioFloatingBottomBar(
                        items = AppTab.entries.map {
                            val c = CategoryStyles.of(it)
                            GlasmioNavItem(it, c.label.take(6), c.icon, c.icon, 4, "nav_$it")
                        },
                        selectedTab = tab, onSelectTab = {}, modifier = Modifier.align(Alignment.BottomCenter),
                        selectedBrush = style.brush
                    )
                }
            )
        }
    }

    /** Layar baca di tengah geseran: kartu atas miring, kartu berikutnya naik. */
    private fun reader(name: String, dark: Boolean, drag: Float) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MallHuntTheme(themeMode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT) {
                ArticleReader(items[0], items, {}, {}, {}, {}, {}, { _, _ -> }, {}, { _, _ -> })
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        if (drag != 0f) compose.onNodeWithTag("reader_card").performTouchInput {
            down(center); repeat(10) { moveBy(Offset(drag / 10f, 0f)) }
        }
        compose.mainClock.advanceTimeBy(100)
        compose.onRoot().captureRoboImage(
            filePath = File(outDir, "$name.png").path,
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)
        )
    }

    @Test fun readerLight() { runCatching { reader("reader-light", false, 0f) }.onFailure { println("UI-SHOT gagal reader-light $it") } }
    @Test fun readerSwipe() { runCatching { reader("reader-swipe", false, -520f) }.onFailure { println("UI-SHOT gagal reader-swipe $it") } }
    @Test fun readerSwipeDark() { runCatching { reader("reader-swipe-dark", true, -520f) }.onFailure { println("UI-SHOT gagal reader-swipe-dark $it") } }
    private fun calendarItems() = items + items.mapIndexed { i, it ->
        it.copy(id = "k$i", tanggalMulai = "2026-12-2${4 + i}", tanggalBerakhir = if (i == 2) "Belum disebutkan" else "2026-12-3$i")
    }
    @Test fun calendarLight() = shoot("calendar-light", dark = false) { PromoCalendarScreen(calendarItems(), now, {}, { _, _ -> }) }
    @Test fun calendarDark() = shoot("calendar-dark", dark = true) { PromoCalendarScreen(calendarItems(), now, {}, { _, _ -> }) }
    @Test fun homeMakanLight() = shoot("home-makan", dark = false) { Home(AppTab.MAKAN) }
    @Test fun homeReferralLight() = shoot("home-referral", dark = false) { Home(AppTab.AI, AiMode.REFERRAL) }
    @Test fun homeReferralDark() = shoot("home-referral-dark", dark = true) { Home(AppTab.AI, AiMode.REFERRAL) }
    @Test fun homeLight() = shoot("home-light", dark = false) { Home(AppTab.ALL) }
    @Test fun homeFreeAiOffer() = shoot("home-free-ai-offer", dark = false) { Home(AppTab.ALL, offersFreeAi = true) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun homeNarrow() = shoot("home-narrow", dark = false) { Home(AppTab.ALL) }
    @Test fun homeDark() = shoot("home-dark", dark = true) { Home(AppTab.ALL) }
    @Test fun homeGratisDark() = shoot("home-gratis-dark", dark = true) { Home(AppTab.GRATISAN) }

    /** API 30: tanpa RuntimeShader dan blur, jadi latar cair harus jatuh ke gradien biasa. */
    @Test @Config(sdk = [30]) fun homeOldAndroid() = shoot("home-api30", dark = false) { Home(AppTab.PROMO) }

    @Test fun detailLight() = shoot("detail-light", dark = false) {
        PromoDetailBody(items[0], onToggleSave = {}, onDeleteSaved = {}, onUpdateStock = {}, onOpenSource = {}, onOpenInAppThreads = {})
    }

    /** Header penuh dengan baris filter, wilayah terakhir diketahui, dan daftar dari sumber resmi. */
    @Test fun smartFeedLight() = shoot("smart-feed-light", dark = false) { SmartFeed() }
    @Test fun smartFeedDark() = shoot("smart-feed-dark", dark = true) { SmartFeed() }

    @Test @Config(qualifiers = "w400dp-h2300dp-xhdpi") fun locationSheet() = shoot("location-sheet", dark = false) {
        LocationSheetBody(
            regions = testCatalog.regions, saved = lastKnown, active = ActiveRegion.of(lastKnown, testCatalog.regions, false),
            prefs = SmartFeedPrefs(preferredRegionIds = setOf("jakarta-selatan")), detection = LocationDetection.Idle,
            hasPermission = { true }, actions = LocationActions(), nowMillis = now
        )
    }
    @Test @Config(qualifiers = "w400dp-h2700dp-xhdpi") fun smartFeedSheet() = shoot("smart-feed-sheet", dark = true) {
        SmartFeedSheetBody(
            prefs = SmartFeedPrefs(preferredCategories = setOf(FeedCategory.FOOD), preferredTopics = setOf(DealTopic.BEAUTY), mutedCategories = setOf(FeedCategory.NEWS)),
            notifications = NotificationPrefs(), notificationsOn = true, region = ActiveRegion.of(lastKnown, testCatalog.regions, false),
            profile = InterestProfile.from(emptyList(), testCatalog.ranking, now), actions = SmartFeedActions()
        )
    }
    private fun mallPage(name: String, dark: Boolean, mallId: String?, offers: Map<String, List<PromoItem>> = emptyMap()) =
        shoot(name, dark) { MallSheetBody(testCatalog, offers, mallId, "", now, {}, { _, _ -> }, {}) }

    @Test fun mallList() = mallPage("mall-list", dark = false, mallId = null)
    @Test fun mallTenants() = mallPage("mall-tenants", dark = true, mallId = "mal-bali-galeria")
    @Test fun mallOffers() = mallPage("mall-offers", dark = false, mallId = "beachwalk", offers = mapOf("beachwalk" to listOf(official, items[0])))
    @Test fun smartMallRow() = shoot("smart-mall-row", dark = false) { SmartFeed(FeedCategory.MALL) }
    @Test fun smartMallEmpty() = shoot("smart-mall-empty", dark = false) { SmartFeed(FeedCategory.MALL, isEmpty = true) }

    @Test @Config(qualifiers = "w400dp-h1500dp-xhdpi") fun detailOfficial() = shoot("detail-official", dark = false) {
        PromoDetailBody(official, {}, {}, {}, {}, {}, trustSection = {
            PromoTrustSection(official, listOf(checked("VERIFIED", 1), checked("UNVERIFIED", 26)), RecheckState(official.id, message = "Sudah diperiksa: Sumber resmi."), {}, now)
        })
    }

    private val lastKnown = SavedLocation(mode = LocationMode.LAST_KNOWN, detectedRegionId = "kuta", detectedDistrict = "Kuta", detectedAtMillis = now - 5 * 3_600_000L)
    private fun checked(status: String, hoursAgo: Int) =
        PromotionVerificationEntity(0, official.id, status, "Diumumkan di situs resmi", "contoh", "https://example.com", now - hoursAgo * 3_600_000L)

    /** Contoh dari RSS resmi: tanpa besaran diskon, tanpa tanggal, tanpa jumlah suka. */
    private val official: PromoItem by lazy {
        items[0].copy(
            id = "resmi", namaEvent = "Voucher tenant minggu ini", freeItem = "", ringkasan = "", syaratKlaim = emptyList(), namaMall = "Beachwalk Shopping Center",
            kotaLokasi = "Kuta & Legian", tanggalMulai = PromoDateParser.NOT_MENTIONED, tanggalBerakhir = PromoDateParser.NOT_MENTIONED,
            periodeTeks = PromoDateParser.NOT_MENTIONED, kuotaInfo = "", likeCount = 0, replyCount = 0, repostCount = 0, authorHandle = "Beachwalk Bali",
            sourceId = "contoh", verification = VerificationStatus.VERIFIED, lastCheckedAtMillis = now - 3_600_000L, regionIds = listOf("kuta"), mallId = "beachwalk",
            aiSourceLabel = "Langsung dari situs resmi, tanpa AI", sourceLinks = listOf(SourceLink("beachwalkbali.com", "https://beachwalkbali.com/"))
        )
    }

    @Composable
    private fun SmartFeed(category: FeedCategory = FeedCategory.VOUCHERS, isEmpty: Boolean = false) {
        val news = official.copy(id = "berita", namaEvent = "Judul berita contoh dari kanal daerah", ringkasan = "Ringkasan pendek dari RSS media.",
            kategori = KategoriPromo.BERITA, namaMall = "", kotaLokasi = "Badung", authorHandle = "Media Contoh", mallId = null)
        val feed = if (isEmpty) emptyList() else listOf(official, news) + items
        val malls = if (category != FeedCategory.MALL) null else MallShelf(
            MallBrowser.inReach(testCatalog, "kuta", null, SmartFeedPrefs(), if (isEmpty) emptyMap() else mapOf("beachwalk" to 1)), {}, {}
        )
        val region = ActiveRegion.of(lastKnown, testCatalog.regions, false)
        Box(Modifier.fillMaxWidth().height(860.dp)) {
            GlasmioBackdropHost(
                modifier = Modifier.fillMaxSize(),
                sampledContent = {
                    AuroraBackdrop(Modifier.fillMaxWidth().height(360.dp), tint = CategoryStyles.of(category).glow)
                    RadarFeedList(
                        activeTab = category.tab, sortMode = SortMode.RECOMMENDED, items = feed, nowMillis = now, isSyncing = false,
                        topContentPadding = 172.dp, bottomContentPadding = 90.dp, onSyncClick = {}, onThreadsLoginClick = {},
                        onCardClick = {}, onToggleSave = {}, onUpdateStock = { _, _ -> }, onOpenSource = {}, category = category,
                        region = region, reasons = feed.associate { it.id to listOf("Sumber resmi", "Di Kuta & Legian") }, tail = FeedTail(category.name),
                        actions = FeedListActions(feedback = CardFeedback({}, {}, { _, _ -> })), malls = malls
                    )
                },
                overlayContent = {
                    if (malls == null) FreshContentPill(3, {}, Modifier.align(Alignment.TopCenter).padding(top = 186.dp))
                    Column(Modifier.fillMaxWidth().glasmioGlassSurface(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))) {
                        ThreadsHeaderBar(
                            state = RadarScreenState(activeTab = category.tab, category = category, region = region, nowMillis = now), isSyncing = false,
                            onOpenLocation = {}, onAiProviderSelected = {}, onOpenThreadsLogin = {}, onAddSecondAccount = {},
                            onSwitchAccount = {}, onRemoveAccount = {}, onOpenSettings = {}, onOpenCodeExport = {}, onSyncClick = {}
                        )
                        FeedCategoryStrip(category, {})
                    }
                }
            )
        }
    }

    @Test fun feedLight() = shoot("feed-light", dark = false) { Feed() }
    @Test fun feedDark() = shoot("feed-dark", dark = true) { Feed() }

    /** Hasil pencarian yang bukan persis yang diminta: catatannya harus terbaca di atas kartu. */
    @Composable
    private fun SearchResults() {
        Box(Modifier.fillMaxWidth().height(620.dp)) {
            RadarFeedList(
                activeTab = AppTab.ALL, sortMode = SortMode.NEWEST, items = items, nowMillis = now, isSyncing = false,
                topContentPadding = 16.dp, bottomContentPadding = 16.dp, onSyncClick = {}, onThreadsLoginClick = {},
                onCardClick = {}, onToggleSave = {}, onUpdateStock = { _, _ -> }, onOpenSource = {}, searchQuery = "event besok",
                searchNote = "Belum ada yang tanggalnya pas untuk besok. Yang di hari lain ada di bawah."
            )
        }
    }

    @Test fun searchNoteLight() = shoot("search-note-light", dark = false) { SearchResults() }
    @Test fun searchNoteDark() = shoot("search-note-dark", dark = true) { SearchResults() }

    @Test fun emptyLight() = shoot("empty-light", dark = false) {
        Column(Modifier.height(560.dp)) {
            EmptyStateView(
                title = "Belum ada promo di kota ini",
                subtitle = "Tarik untuk memuat ulang atau ganti kota di atas.",
                actionLabel = "Cari promo sekarang",
                secondaryActionLabel = "Ganti kota",
                onActionClick = {},
                onSecondaryActionClick = {},
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Layar penuh aplikasi asli (MainActivity). Bisa gagal di JVM bila layanan Google tidak tersedia. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class UiFullAppScreenshotTest {
    @get:Rule(order = 0)
    val offline = OfflineRule()

    @get:Rule(order = 1)
    val app = createAndroidComposeRule<MainActivity>()

    @Test fun fullApp() {
        runCatching {
            app.mainClock.autoAdvance = false
            repeat(20) {
                app.mainClock.advanceTimeBy(200)
                shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS)
            }
            val out = File("build/ui-shots").apply { mkdirs() }
            app.onRoot().captureRoboImage(
                filePath = File(out, "app-full.png").path,
                roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)
            )
            println("UI-SHOT saved app-full")
        }.onFailure { println("UI-SHOT gagal app-full: " + it.stackTraceToString().lines().take(40).joinToString(" | ")) }
    }
}
