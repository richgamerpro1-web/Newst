package id.newst.ui

import id.newst.ui.music.MusicScreen
import id.newst.ui.music.MiniPlayer
import id.newst.music.MusicPlayer
import id.newst.ui.motion.tabSlideIn
import id.newst.ui.motion.AuroraBackdrop
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import id.newst.ui.icons.MhIcons

import id.newst.intel.GlobalRadarScreen
import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import id.newst.ui.motion.MotionTokens
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.delay
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import id.newst.ui.motion.LocalAmbientPaused
import id.newst.ui.reader.ArticleReader
import id.newst.ui.calendar.PromoCalendarScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.newst.data.EffortLevel
import id.newst.data.KategoriPromo
import id.newst.data.MallHuntConstants
import id.newst.data.PromoPeriod
import id.newst.data.SortMode
import id.newst.data.StockStatus
import id.newst.data.ai.AiProviderId
import id.newst.data.ai.LocalModelStatus
import id.newst.data.local.PromoItem
import id.newst.R
import id.newst.location.LocationDetection
import id.newst.pixelworlds.PixelWorldsHost
import id.newst.smartfeed.FeedAction
import id.newst.discovery.MallBrowser
import id.newst.smartfeed.FeedCategory
import id.newst.ui.components.AddManualSheet
import id.newst.ui.components.AiChatbotSheet
import id.newst.ui.components.CardFeedback
import id.newst.ui.components.CloudDegradedBanner
import id.newst.ui.swipe.PromoSwipeDeckScreen
import id.newst.ui.components.AiSettingsSheet
import id.newst.ui.components.HeroSpot
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.HeroStageEvent
import id.newst.ui.components.FeedSignals
import id.newst.ui.components.HeroCue
import id.newst.ui.components.HeroCues
import id.newst.ui.components.press
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.PromoCard
import id.newst.ui.components.PromoTrustSection
import id.newst.ui.components.SmartFeedActions
import id.newst.ui.components.SmartFeedSheet
import id.newst.ui.components.SourceCodeExportDialog
import id.newst.ui.components.ThreadsInAppBrowserDialog
import id.newst.ui.components.desktop.DesktopHeroStage
import id.newst.ui.components.desktop.scene.HeroSceneHost
import id.newst.ui.components.heroSpot
import id.newst.ui.components.heroStageTouch
import id.newst.ui.glasmio.GlassPanelContent
import id.newst.ui.glasmio.GlasmioBackdropHost
import id.newst.ui.glasmio.GlasmioFloatingBottomBar
import id.newst.ui.glasmio.GlasmioNavItem
import id.newst.ui.glasmio.GlasmioPillSurface
import id.newst.ui.glasmio.GlasmioSearchBar
import id.newst.ui.glasmio.GlasmioSegmentedControl
import id.newst.ui.glasmio.GlasmioTheme
import id.newst.ui.glasmio.glasmioGlassSurface
import id.newst.ui.location.LocationActions
import id.newst.ui.location.LocationSheet
import id.newst.ui.mall.MallSheet
import id.newst.ui.mall.MallShelf
import id.newst.ui.theme.LocalMallHuntColors
import id.newst.ui.discover.CategoryStyles
import id.newst.ui.discover.PixelFx
import id.newst.ui.discover.PixelFxId
import id.newst.ui.discover.QuickAction
import id.newst.ui.tools.ToolIcons
import id.newst.ui.tools.ToolsScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import kotlinx.coroutines.launch

/** Tinggi jalur hero berjalan di atas bar bawah; setinggi tombol + di sebelahnya. */
private val HERO_LANE = 58.dp

/** Jeda sesudah sinkron selesai sebelum hasilnya dihitung. */
private const val SYNC_SETTLE_MS = 1_200L

/** Tinggi seluruh daerah hero di atas bar bawah: yang berjalan dan yang terbang di atas kepalanya. */
private val HERO_SKY = 150.dp

/** Lebar kolom tombol + dan chatbot di kanan bawah. */
private val FAB_COLUMN = 70.dp

/** Baris filter kategori: bagian header yang tetap menempel di atas saat feed digulir. */
private val STRIP_HEIGHT = 44.dp
private val STRIP_BOTTOM = 2.dp

/** Kata kunci pencarian luar untuk filter yang tidak punya tab sendiri di bar bawah. */
private val FeedCategory.searchTerm: String?
    get() = when (this) {
        FeedCategory.NEWS -> "berita hari ini"
        FeedCategory.SHOPPING -> "promo belanja"
        FeedCategory.GIVEAWAYS -> "giveaway"
        FeedCategory.VOUCHERS -> "voucher diskon"
        FeedCategory.FLASH_SALES -> "flash sale"
        else -> null
    }

/** Letak ikon tab di bar bawah: 0 = paling kiri, 1 = paling kanan. */
private val AppTab.barPosition: Float get() = (ordinal + 0.5f) / AppTab.entries.size

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MallHuntApp(viewModel: RadarViewModel) {
    val liveState by viewModel.screenState.collectAsStateWithLifecycle()
    val modelStatus by viewModel.modelStatus.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val manualState by viewModel.manualState.collectAsStateWithLifecycle()
    val selectedPromo by viewModel.selectedPromo.collectAsStateWithLifecycle()
    // Selama artikel dibaca, feed di belakang memakai data yang dibekukan; datanya menyusul saat layar baca ditutup.
    var readerClosing by remember { mutableStateOf(false) }
    val readerOpen = selectedPromo != null && !readerClosing
    val frozenState = remember(readerOpen) { if (readerOpen) liveState else null }
    val state = frozenState ?: liveState
    var readerCovers by remember { mutableStateOf(false) }
    var scrollTargets by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(selectedPromo == null) { if (selectedPromo == null) readerClosing = false }
    val showAddSheet by viewModel.showAddSheet.collectAsStateWithLifecycle()
    val showSettingsSheet by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val showCodeExportDialog by viewModel.showCodeExportDialog.collectAsStateWithLifecycle()
    var showGlobalRadar by rememberSaveable { mutableStateOf(false) }
    val showChatbotSheet by viewModel.showChatbotSheet.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatbotState by viewModel.chatbotState.collectAsStateWithLifecycle()
    val cloudStatus by viewModel.cloudStatus.collectAsStateWithLifecycle()
    val threadsBrowserRequest by viewModel.threadsBrowserRequest.collectAsStateWithLifecycle()
    val sharedDraftText by viewModel.sharedDraftText.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val density = LocalDensity.current
    val semantic = LocalMallHuntColors.current
    val glassColors = GlasmioTheme.colors

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val hiddenNotice by viewModel.smart.hiddenNotice.collectAsStateWithLifecycle()
    LaunchedEffect(hiddenNotice) {
        hiddenNotice?.let { notice ->
            val result = snackbarHostState.showSnackbar(notice.message, actionLabel = "Urungkan", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) viewModel.smart.undoHide(notice)
            viewModel.smart.clearHiddenNotice()
        }
    }

    var showLocation by rememberSaveable { mutableStateOf(false) }
    var showSmartFeed by rememberSaveable { mutableStateOf(false) }
    var showMalls by rememberSaveable { mutableStateOf(false) }
    var openMallId by rememberSaveable { mutableStateOf<String?>(null) }
    /** Artikel dibuka dari halaman mall: halaman itu muncul lagi saat artikelnya ditutup. */
    var returnToMalls by remember { mutableStateOf(false) }
    val detection by viewModel.smart.detection.collectAsStateWithLifecycle()
    val feedTail by viewModel.feedTail.collectAsStateWithLifecycle()
    var showPixelWorlds by rememberSaveable { mutableStateOf(false) }
    var showMusic by rememberSaveable { mutableStateOf(false) }
    var showSwipeDeck by rememberSaveable { mutableStateOf(false) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var showTools by rememberSaveable { mutableStateOf(false) }
    // Promo di tanggal yang sama dengan artikel yang dibuka dari kalender; null = dibuka dari feed.
    var calendarNeighbors by remember { mutableStateOf<List<PromoItem>?>(null) }
    val musicState by MusicPlayer.state.collectAsStateWithLifecycle()
    val musicContext = LocalContext.current
    // Sambungkan lagi ke sesi musik bila pengguna pernah memutar lagu, supaya mini player langsung muncul.
    LaunchedEffect(Unit) { MusicPlayer.connectIfUsed(musicContext) }
    if (showPixelWorlds) {
        PixelWorldsHost(
            onExit = { showPixelWorlds = false }
        )
        return
    }

    // Header, posisi gulir, dan arah geser tiap daftar.
    val header = remember { CollapsingHeader() }
    val scrollStates = rememberSaveable(saver = FeedScrollStates.Saver) { FeedScrollStates() }
    val navigation = remember { FeedNavigation() }
    val scope = rememberCoroutineScope()
    val openTab: (AppTab) -> Unit = { tab ->
        navigation.isFromStrip = false
        viewModel.selectTab(tab)
    }
    val openCategory: (FeedCategory) -> Unit = { category ->
        if (category == state.category) {
            // Menekan filter yang sedang aktif = kembali ke atas.
            header.expand()
            scope.launch { scrollStates.of(state.feedKey).animateScrollToItem(0) }
        } else {
            navigation.isFromStrip = true
            viewModel.selectCategory(category)
        }
    }

    if ((state.activeTab != AppTab.ALL || state.category != FeedCategory.FOR_YOU) &&
        selectedPromo == null &&
        !showLocation &&
        !showSmartFeed &&
        !showMalls &&
        !showAddSheet &&
        !showSettingsSheet &&
        !showCodeExportDialog &&
        !showChatbotSheet &&
        threadsBrowserRequest == null
    ) {
        BackHandler {
            openTab(AppTab.ALL)
        }
    }

    val catalog by viewModel.smart.catalog.collectAsStateWithLifecycle()
    // Jumlah info dihitung dari yang memang tampil di filter Mall, bukan dari seluruh database.
    val mallShelf = remember(catalog, state.region, state.prefs.smartFeed, state.filteredFeed, state.category) {
        catalog?.takeIf { state.category == FeedCategory.MALL }?.let {
            val counts = state.filteredFeed.mapNotNull { item -> item.mallId }.groupingBy { id -> id }.eachCount()
            MallShelf(
                malls = MallBrowser.inReach(it, state.region.regionId, state.region.district, state.prefs.smartFeed, counts),
                onOpen = { id ->
                    openMallId = id
                    showMalls = true
                },
                onOpenAll = {
                    openMallId = null
                    showMalls = true
                }
            )
        }
    }

    val openExternalUrl: (String) -> Unit = { url ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show()
        }
    }

    val destinations = remember(
        state.totalFeedCount,
        state.mallCount,
        state.promoCount,
        state.foodCount,
        state.gratisanCount,
        state.aiCount,
        state.totalSavedCount
    ) {
        listOf(
            GlasmioNavItem(
                tab = AppTab.ALL,
                label = "Semua",
                selectedIcon = MhIcons.PublicFilled,
                unselectedIcon = MhIcons.Public,
                count = state.totalFeedCount,
                testTag = "nav_tab_all"
            ),
            GlasmioNavItem(
                tab = AppTab.MALL,
                label = "Mall",
                selectedIcon = MhIcons.StorefrontFilled,
                unselectedIcon = MhIcons.Storefront,
                count = state.mallCount,
                testTag = "nav_tab_mall"
            ),
            GlasmioNavItem(
                tab = AppTab.PROMO,
                label = "Promo",
                selectedIcon = MhIcons.LocalOfferFilled,
                unselectedIcon = MhIcons.LocalOffer,
                count = state.promoCount,
                testTag = "nav_tab_promo"
            ),
            GlasmioNavItem(
                tab = AppTab.MAKAN,
                label = "Makan",
                selectedIcon = MhIcons.RestaurantFilled,
                unselectedIcon = MhIcons.Restaurant,
                count = state.foodCount,
                testTag = "nav_tab_makan"
            ),
            GlasmioNavItem(
                tab = AppTab.GRATISAN,
                label = "Gratis",
                selectedIcon = MhIcons.CardGiftcardFilled,
                unselectedIcon = MhIcons.CardGiftcard,
                count = state.gratisanCount,
                testTag = "nav_tab_gratisan"
            ),
            GlasmioNavItem(
                tab = AppTab.AI,
                label = "AI",
                selectedIcon = MhIcons.AutoAwesomeFilled,
                unselectedIcon = MhIcons.AutoAwesome,
                count = state.aiCount,
                testTag = "nav_tab_ai"
            ),
            GlasmioNavItem(
                tab = AppTab.SAVED,
                label = "Simpan",
                selectedIcon = MhIcons.BookmarkFilled,
                unselectedIcon = MhIcons.Bookmark,
                count = state.totalSavedCount,
                testTag = "nav_tab_saved"
            )
        )
    }

    val quickActions = remember {
        listOf(
            QuickAction("Swipe", MhIcons.LocalFireDepartmentFilled, CategoryStyles.Promo, "quick_swipe") { showSwipeDeck = true },
            QuickAction("Kalender", MhIcons.CalendarMonth, CategoryStyles.Gratis, "quick_calendar") { showCalendar = true },
            QuickAction("Musik", MhIcons.MusicNote, CategoryStyles.Ai, "quick_music") { showMusic = true },
            QuickAction("Alat", ToolIcons.Calculator, CategoryStyles.Makan, "quick_tools") { showTools = true },
            QuickAction("Radar", MhIcons.Public, CategoryStyles.Mall, "quick_radar") { showGlobalRadar = true },
            QuickAction("Pixel", MhIcons.AutoAwesome, CategoryStyles.Saved, "quick_pixel") { showPixelWorlds = true }
        )
    }

    val stripSearchTerm = state.category.searchTerm.takeIf { state.activeTab.category != null }

    // Urutan & filter disembunyikan di balik satu tombol supaya feed mendapat ruang.
    var filtersOpen by rememberSaveable { mutableStateOf(false) }

    // Konfeti pixel tiap kali promo benar-benar bertambah di Tersimpan.
    var confettiKey by remember { mutableIntStateOf(0) }
    val headerHeightDp: Dp = with(density) { header.heightPx.toDp() }
    // Filter kategori tidak dipakai di tab AI dan Tersimpan; di sana header boleh hilang seluruhnya.
    val hasStrip = state.activeTab.category != null
    val pinnedHeight = if (hasStrip) WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + STRIP_HEIGHT + STRIP_BOTTOM else 0.dp
    val pinnedPx = with(density) { pinnedHeight.roundToPx() }
    // Dijalankan sebelum daftar baru diukur, jadi tidak ada kedipan di posisi yang salah.
    DisposableEffect(state.feedKey, state.sessionId) {
        val list = scrollStates.of(state.feedKey)
        val restarted = scrollStates.isRestarted(state.feedKey, state.sessionId) && state.activeTab != AppTab.SAVED
        if (restarted) list.requestScrollToItem(0)
        if (navigation.isFromStrip) header.align(list) else header.expand()
        navigation.isFromStrip = false
        onDispose { }
    }
    LaunchedEffect(state.feedKey, state.sessionId, state.visibleFeed.size) {
        if (state.visibleFeed.isEmpty()) {
            header.expand()
        } else {
            withFrameNanos { }
            header.closeGap(scrollStates.of(state.feedKey))
        }
    }
    val feedActions = remember(viewModel) {
        FeedListActions(
            onLoadMore = viewModel::loadMoreFeed,
            onRetry = viewModel::retryFeedTail,
            onTouched = { viewModel.screenState.value.let { viewModel.smart.touch(it.feedKey, it.sessionId) } },
            onSeen = { ids -> viewModel.smart.markSeen(viewModel.screenState.value.sessionId, ids) },
            onOpenLocation = { showLocation = true },
            onSourceOpened = { viewModel.smart.record(it, FeedAction.SOURCE_CLICK) },
            feedback = CardFeedback(
                onHide = viewModel.smart::hide,
                onLessLikeThis = viewModel.smart::lessLikeThis,
                onReport = viewModel.smart::report,
                onOpenPreferences = { showSmartFeed = true }
            )
        )
    }
    // Tab Tersimpan muncul dengan pudar; feed yang memudar tetap memakai isi terakhirnya, bukan daftar kosong.
    val lastFeed = remember { arrayOf(state) }
    if (state.activeTab != AppTab.SAVED) lastFeed[0] = state
    val covered = readerCovers || showSwipeDeck || showCalendar || showTools
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Panggung hero di feed ikut bereaksi pada kejadian feed (lihat HeroStageController).
    // 3 detik pertama diabaikan: angka awal masih 0 lalu terisi dari database, bukan aksi pengguna.
    val heroStage = remember { HeroStageController() }
    val heroStageReadyAt = remember { SystemClock.uptimeMillis() + 3_000L }
    var lastSavedCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.totalSavedCount) {
        if (lastSavedCount >= 0 && state.totalSavedCount > lastSavedCount && SystemClock.uptimeMillis() > heroStageReadyAt) {
            heroStage.emit(HeroStageEvent.PromoSaved(AppTab.SAVED.barPosition))
            confettiKey++
        } else if (state.totalSavedCount < lastSavedCount && SystemClock.uptimeMillis() > heroStageReadyAt) {
            heroStage.emit(HeroStageEvent.Cue(HeroCue.UNSAVED))
        }
        lastSavedCount = state.totalSavedCount
    }
    var lastFeedCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.totalFeedCount) {
        val added = state.totalFeedCount - lastFeedCount
        if (lastFeedCount >= 0 && added > 0 && SystemClock.uptimeMillis() > heroStageReadyAt) {
            heroStage.emit(HeroStageEvent.NewItems(added))
        }
        lastFeedCount = state.totalFeedCount
    }
    var lastHeroTab by remember { mutableStateOf<AppTab?>(null) }
    LaunchedEffect(state.activeTab) {
        val previous = lastHeroTab
        if (previous != null && previous != state.activeTab) heroStage.emit(HeroStageEvent.TabChanged(state.activeTab.name, state.activeTab.barPosition))
        lastHeroTab = state.activeTab
    }
    val isSyncing = syncState is OperationUiState.Loading
    val syncFailed by rememberUpdatedState(syncState is OperationUiState.Error)
    val infoCount by rememberUpdatedState(state.totalFeedCount)
    var countAtSync by remember { mutableIntStateOf(-1) }
    LaunchedEffect(isSyncing) {
        if (isSyncing) {
            countAtSync = infoCount
            heroStage.emit(HeroStageEvent.SyncStarted)
        } else if (countAtSync >= 0) {
            delay(SYNC_SETTLE_MS) // hasilnya ditulis ke database sesaat sesudah status sinkronnya selesai
            if (syncFailed) heroStage.emit(HeroStageEvent.Cue(HeroCue.SYNC_FAILED))
            else if (infoCount <= countAtSync) heroStage.emit(HeroStageEvent.Cue(HeroCue.SYNC_SAME))
            countAtSync = -1
        }
    }
    HeroCues(
        heroStage, heroStageReadyAt,
        FeedSignals(
            tab = state.activeTab.name, category = state.category.name, sort = state.sortMode.name,
            // Dari pilihan pengguna, bukan dari wilayah feed: mencari "kopi bandung" tidak memindahkannya.
            place = state.prefs.location.let { "${it.regionId}/${it.district}" },
            filtersOpen = filtersOpen, hidden = hiddenNotice, reading = readerCovers, atEnd = {
                val list = scrollStates.of(state.feedKey)
                state.visibleFeed.isNotEmpty() && feedTail.key == state.feedKey && feedTail.status == FeedTail.Status.END &&
                    list.canScrollBackward && !list.canScrollForward
            },
            hasMusic = musicState.hasMedia, musicPlaying = musicState.isPlaying, song = musicState.currentMediaId,
        ),
    )
    // Black Widow dilepas di atas kartu: tunggu denyut Widow's Bite, lalu buka detail kartu itu.
    val feedForScan by rememberUpdatedState(state.filteredFeed)
    LaunchedEffect(heroStage) {
        heroStage.scanRequests.collect { id ->
            delay(HeroStageMath.SCAN_OPEN_DELAY_MS)
            feedForScan.firstOrNull { it.id == id }?.let { viewModel.openDetail(it) }
        }
    }

    CompositionLocalProvider(LocalAmbientPaused provides (covered || showMusic || heroStage.scene != null)) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Tertutup penuh oleh layar baca / Swipe 3D: jangan digambar dan jangan dibacakan TalkBack.
            .drawWithContent { if (!covered) drawContent() }
            .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(header.scrollConnection)
            .nestedScroll(heroStage.scrollConnection)
            .heroStageTouch(heroStage)
    ) {
        val useRail = maxWidth >= 600.dp
        val railWidthOffset = if (useRail) 84.dp else 0.dp
        val miniPlayerSpace = if (musicState.hasMedia) 68.dp else 0.dp
        // Tepi atas bar bawah (atau pemutar musik di atasnya) = lantai tempat hero berjalan.
        val heroFloor = (if (useRail) 14.dp else 78.dp) + navBottomInset + miniPlayerSpace
        // Kartu terakhir bisa digulir sampai di atas semua hero, termasuk yang terbang.
        val feedBottomPadding = heroFloor + HERO_SKY

        // GlasmioBackdropHost records the scrolling feed layer so the floating glass header,
        // glass search bar, and floating glass bottom tab bar sample real blurred/refracted pixels!
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = railWidthOffset),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // Aksen aurora di belakang header kaca (dibiaskan oleh kaca, bukan warna utama baru).
                    val tabStyle = if (hasStrip) CategoryStyles.of(state.category) else CategoryStyles.of(state.activeTab)
                    val glow by animateColorAsState(tabStyle.glow, tween(700), label = "tabGlow")
                    AuroraBackdrop(
                        tint = glow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(headerHeightDp + 220.dp)
                    )
                    // Threads DESIGN.md 640px centered feed column
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .tabSlideIn(navigation.positionOf(state.activeTab, state.category))
                    ) {
                        Crossfade(
                            targetState = state.activeTab == AppTab.SAVED,
                            animationSpec = tween(MotionTokens.DURATION_MEDIUM),
                            label = "savedTabCrossfade"
                        ) { showSaved ->
                        if (!showSaved) {
                            val pullRefreshState = rememberPullToRefreshState()
                            val isManualRefreshing = syncState is OperationUiState.Loading
                            PullToRefreshBox(
                                isRefreshing = isManualRefreshing,
                                onRefresh = {
                                    val customQuery = state.searchQuery.takeIf { it.isNotBlank() }
                                    viewModel.triggerSync(customKeyword = customQuery)
                                },
                                state = pullRefreshState,
                                indicator = {
                                    PullToRefreshDefaults.Indicator(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = headerHeightDp + 6.dp)
                                            .testTag("pull_to_refresh_indicator"),
                                        isRefreshing = isManualRefreshing,
                                        state = pullRefreshState,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("pull_to_refresh_box")
                            ) {
                                val feed = lastFeed[0]
                                RadarFeedList(
                                    activeTab = feed.activeTab,
                                    aiMode = feed.aiMode,
                                    listState = scrollStates.of(feed.feedKey),
                                    scrollTo = scrollTargets,
                                    onScrolled = { scrollTargets = emptyList() },
                                    sortMode = feed.sortMode,
                                    items = feed.visibleFeed,
                                    nowMillis = state.nowMillis,
                                    isSyncing = isManualRefreshing,
                                    topContentPadding = headerHeightDp,
                                    bottomContentPadding = feedBottomPadding,
                                    onSyncClick = {
                                        val customQuery = state.searchQuery.takeIf { it.isNotBlank() }
                                        viewModel.triggerSync(customKeyword = customQuery)
                                    },
                                    onThreadsLoginClick = viewModel::openThreadsLogin,
                                    onCardClick = viewModel::openDetail,
                                    onToggleSave = viewModel::toggleSave,
                                    onUpdateStock = viewModel::updateStockStatus,
                                    onOpenSource = openExternalUrl,
                                    cardRegistry = heroStage.cards,
                                    quickActions = if (feed.searchQuery.isBlank() && feed.feedKey == FeedCategory.FOR_YOU.name) quickActions else emptyList(),
                                    showSpotlight = feed.searchQuery.isBlank() && feed.activeTab != AppTab.AI && feed.category != FeedCategory.NEWS,
                                    category = feed.category.takeIf { feed.activeTab.category != null },
                                    totalCount = feed.filteredFeed.size,
                                    spotlightFrom = feed.filteredFeed,
                                    region = feed.region,
                                    reasons = feed.reasons,
                                    tail = feedTail.takeIf { it.key == feed.feedKey } ?: FeedTail(feed.feedKey),
                                    sessionId = feed.sessionId,
                                    isReady = feed.isFeedReady,
                                    actions = feedActions,
                                    malls = mallShelf.takeIf { feed.feedKey == FeedCategory.MALL.name && feed.searchQuery.isBlank() },
                                    // Hero yang terbang lewat tidak boleh merebut ketukan ke kartu mall.
                                    mallRowModifier = Modifier.heroSpot(heroStage, HeroSpot.MALL_ROW),
                                    searchQuery = feed.searchQuery,
                                    isSearchingOnline = feed.isSearchingOnline,
                                    searchNote = feed.searchNote,
                                    onClearSearch = { viewModel.updateSearchQuery("") },
                                    showFreeAiOffer = feed.offersFreeAiInFeed,
                                    onAcceptFreeAi = { viewModel.setGatewayAccepted(true) },
                                    onDismissFreeAi = viewModel::dismissGatewayOffer
                                )
                            }
                        } else {
                            SavedSummaryList(
                                items = state.filteredSaved,
                                listState = scrollStates.of("SAVED"),
                                scrollTo = scrollTargets,
                                onScrolled = { scrollTargets = emptyList() },
                                nowMillis = state.nowMillis,
                                topContentPadding = headerHeightDp,
                                bottomContentPadding = feedBottomPadding,
                                onCardClick = viewModel::openDetail,
                                onDeleteSaved = viewModel::deleteSaved,
                                onUpdateStock = viewModel::updateStockStatus,
                                onOpenSource = openExternalUrl,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        }
                    }
                }
            },
            overlayContent = {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Left Liquid Glass Navigation Rail on Medium/Expanded screens
                    if (useRail) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .heroSpot(heroStage, HeroSpot.RAIL)
                                .padding(start = 10.dp)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .clip(RoundedCornerShape(28.dp))
                                .glasmioGlassSurface(
                                    shape = RoundedCornerShape(28.dp),
                                    cornerRadiusHint = 28.dp,
                                    blurRadius = 22.dp,
                                    refractionStrength = 8.dp
                                )
                        ) {
                            NavigationRail(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(modifier = Modifier.height(16.dp))
                                destinations.forEach { dest ->
                                    val selected = state.activeTab == dest.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { openTab(dest.tab) },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (dest.count > 0) {
                                                        Badge {
                                                            Text(dest.count.toString())
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            }
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag("rail_${dest.testTag}")
                                    )
                                }
                            }
                        }
                    }

                    // Top Floating Liquid Glass Header Chrome (samples feed underneath!)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(start = railWidthOffset)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val headerShape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)
                        FreshContentPill(
                            count = state.freshCount,
                            onClick = { viewModel.smart.restart(state.feedKey) },
                            modifier = Modifier.offset { IntOffset(0, (header.heightPx + header.offsetPx + 8.dp.toPx()).roundToInt()) }
                        )
                        Column(
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                                .offset { IntOffset(0, header.offsetPx.roundToInt()) }
                                .onSizeChanged { header.onMeasured(it.height, pinnedPx) }
                                .heroSpot(heroStage, HeroSpot.HEADER)
                                .glasmioGlassSurface(
                                    shape = headerShape,
                                    cornerRadiusHint = 26.dp,
                                    blurRadius = 22.dp,
                                    refractionStrength = 7.dp,
                                    elevationShadow = true
                                )
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(bottom = if (hasStrip) STRIP_BOTTOM else 6.dp)
                        ) {
                            // Memudar selagi menyingkir, supaya tidak tersisa di belakang jam saat tinggal filternya.
                            Column(
                                modifier = if (hasStrip) {
                                    Modifier.graphicsLayer {
                                        alpha = 1f - header.collapsedFraction
                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                    }
                                } else {
                                    Modifier
                                }
                            ) {
                            GlassPanelContent {
                                ThreadsHeaderBar(
                                    state = state,
                                    isSyncing = syncState is OperationUiState.Loading,
                                    isLocating = detection is LocationDetection.Detecting,
                                    onOpenLocation = { showLocation = true },
                                    onAiProviderSelected = viewModel::selectAiProvider,
                                    onOpenThreadsLogin = viewModel::openThreadsLogin,
                                    onAddSecondAccount = viewModel::openThreadsAddSecondAccount,
                                    onSwitchAccount = viewModel::switchThreadsAccount,
                                    onRemoveAccount = viewModel::removeThreadsAccount,
                                    onOpenSettings = viewModel::openSettingsSheet,
                                    onOpenCodeExport = viewModel::openCodeExportDialog,
                                    onSyncClick = {
                                        val customQuery = state.searchQuery.takeIf { it.isNotBlank() }
                                        viewModel.triggerSync(customKeyword = customQuery)
                                    },
                                    onOpenGlobalRadar = { showGlobalRadar = true },
                                    onOpenPixelWorlds = { showPixelWorlds = true },
                                    onOpenMusic = { showMusic = true },
                                    onOpenSwipeDeck = { showSwipeDeck = true }
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                GlassPanelContent {
                                    GlasmioSearchBar(
                                        query = state.searchQuery,
                                        onQueryChange = viewModel::updateSearchQuery,
                                        placeholder = "Cari promo, mall, @akun",
                                        modifier = Modifier.weight(1f),
                                        onSearch = {
                                            heroStage.emit(HeroStageEvent.Cue(HeroCue.SEARCH))
                                            viewModel.submitSearch()
                                        }
                                    )
                                }
                                if (state.activeTab != AppTab.SAVED) {
                                    FilterToggleButton(
                                        expanded = filtersOpen,
                                        activeCount = activeFilterCount(state),
                                        onClick = { filtersOpen = !filtersOpen }
                                    )
                                }
                            }

                            if (state.activeTab == AppTab.AI) {
                                AiModeSwitch(
                                    mode = state.aiMode,
                                    newsCount = state.aiCount - state.referralCount,
                                    referralCount = state.referralCount,
                                    onSelect = viewModel::selectAiMode,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            TransformersModelStatusBar(
                                status = modelStatus,
                                onPreloadClick = { viewModel.preloadLocalModel() }
                            )

                            // Tawaran AI gratis di atas feed sudah menjelaskan keadaannya, dan sekaligus jalan keluarnya.
                            if (!state.offersFreeAiInFeed) CloudDegradedBanner(status = cloudStatus)

                            if (syncState is OperationUiState.Loading) {
                                SyncProgressBanner(
                                    message = (syncState as OperationUiState.Loading).stepMessage
                                )
                            } else if (syncState is OperationUiState.Error) {
                                SyncErrorBanner(
                                    message = (syncState as OperationUiState.Error).message,
                                    onThreadsLogin = viewModel::openThreadsLogin,
                                    onOpenSettings = viewModel::openSettingsSheet,
                                    onRetry = {
                                        val customQuery = state.searchQuery.takeIf { it.isNotBlank() }
                                        viewModel.triggerSync(customKeyword = customQuery)
                                    }
                                )
                            }

                            AnimatedVisibility(visible = filtersOpen && state.activeTab != AppTab.SAVED) {
                                Column {
                                Spacer(modifier = Modifier.height(6.dp))
                                GlasmioSegmentedControl(
                                    items = SortMode.entries,
                                    selectedItem = state.sortMode,
                                    onItemSelected = viewModel::selectSortMode,
                                    labelProvider = { it.shortLabel },
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    itemTestTag = { "seg_sort_${it.name}" }
                                )

                                FilterChipsStrip(
                                    activeTab = state.activeTab,
                                    sortMode = state.sortMode,
                                    onlyAllFree = state.onlyAllFree,
                                    onlyMyThreads = state.onlyMyThreads,
                                    onlyJustUploaded = state.onlyJustUploaded,
                                    selectedEffort = state.selectedEffort,
                                    hideSoldOut = state.prefs.hideSoldOut,
                                    onSortSelected = viewModel::selectSortMode,
                                    onToggleAllFree = viewModel::toggleAllFreeFilter,
                                    onToggleMyThreads = viewModel::toggleMyThreadsFilter,
                                    onToggleJustUploaded = viewModel::toggleJustUploadedFilter,
                                    onSelectEffort = viewModel::selectEffort,
                                    onToggleHideSoldOut = viewModel::toggleHideSoldOut,
                                    onOpenCodeExport = viewModel::openCodeExportDialog,
                                    onOpenThreadsExternal = {
                                        val q = state.searchQuery.ifBlank {
                                            stripSearchTerm ?: when (state.activeTab) {
                                                AppTab.ALL, AppTab.PROMO, AppTab.SAVED -> "promo hari ini"
                                                AppTab.MALL -> "grand opening"
                                                AppTab.MAKAN -> "kuliner"
                                                AppTab.GRATISAN -> "giveaway"
                                                AppTab.AI -> if (state.aiMode == AiMode.REFERRAL) "claude referral" else "chatgpt"
                                            }
                                        }
                                        openExternalUrl("https://www.threads.com/search?q=${Uri.encode(q)}&serp_type=default")
                                    },
                                    onOpenThreadsInApp = {
                                        val q = state.searchQuery.ifBlank {
                                            stripSearchTerm ?: when (state.activeTab) {
                                                AppTab.ALL, AppTab.PROMO, AppTab.SAVED -> "promo hari ini"
                                                AppTab.MALL -> "grand opening"
                                                AppTab.MAKAN -> "kuliner"
                                                AppTab.GRATISAN -> "giveaway"
                                                AppTab.AI -> if (state.aiMode == AiMode.REFERRAL) "claude referral" else "chatgpt"
                                            }
                                        }
                                        viewModel.openThreadsInApp(
                                            url = "https://www.threads.com/search?q=${Uri.encode(q)}&serp_type=default",
                                            title = "Threads: $q"
                                        )
                                    },
                                    onOpenGoogleSearch = {
                                        val base = state.searchQuery.trim().ifBlank {
                                            stripSearchTerm ?: when (state.activeTab) {
                                                AppTab.ALL -> "media sosial viral indonesia terbaru"
                                                AppTab.MALL -> "event mall grand opening bazaar"
                                                AppTab.PROMO -> "promo diskon voucher cashback mall"
                                                AppTab.MAKAN -> "promo diskon makanan minuman restoran"
                                                AppTab.GRATISAN -> "gratis freebie hibah sampel giveaway mall"
                                                AppTab.AI -> if (state.aiMode == AiMode.REFERRAL) "claude referral guest pass" else "berita update ai gemini chatgpt claude terbaru"
                                                AppTab.SAVED -> "promo gratis mall"
                                            }
                                        }
                                        val googleQ = if (state.activeTab == AppTab.AI) {
                                            "$base ai terbaru hari ini"
                                        } else if (state.activeTab == AppTab.ALL && stripSearchTerm == null) {
                                            "$base threads instagram x"
                                        } else {
                                            "$base (gratis OR freebie OR diskon OR voucher OR mall) indonesia"
                                        }
                                        openExternalUrl("https://www.google.com/search?q=${Uri.encode(googleQ)}")
                                    },
                                    onOpenPixelWorlds = { showPixelWorlds = true }
                                )
                                }
                            }
                            }

                            if (hasStrip) {
                                FeedCategoryStrip(
                                    selected = state.category,
                                    onSelect = openCategory,
                                    modifier = Modifier.height(STRIP_HEIGHT).clip(headerShape)
                                )
                            }
                        }
                    }

                    // Mini player musik: tepat di atas bar bawah; hero pindah berjalan di atasnya.
                    if (musicState.hasMedia) {
                        MiniPlayer(
                            state = musicState,
                            onOpen = { showMusic = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(
                                    start = 12.dp + railWidthOffset,
                                    end = 12.dp + FAB_COLUMN,
                                    bottom = if (useRail) 14.dp else 78.dp
                                )
                                .widthIn(max = 430.dp)
                                .fillMaxWidth()
                                .heroSpot(heroStage, HeroSpot.PLAYER)
                        )
                    }

                    // Stacked Bottom-Right Liquid Glass Action Buttons:
                    // Chatbot Icon directly ABOVE the + FAB
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(
                                end = 16.dp,
                                bottom = if (useRail) 20.dp else 86.dp
                            )
                    ) {
                        GlasmioPillSurface(
                            onClick = {
                                heroStage.press(HeroSpot.CHAT, HeroCue.CHAT)
                                viewModel.openChatbotSheet()
                            },
                            prominent = true,
                            tintColor = glassColors.content,
                            modifier = Modifier
                                .size(52.dp)
                                .heroSpot(heroStage, HeroSpot.CHAT)
                                .testTag("fab_ai_chatbot")
                        ) {
                            Icon(
                                imageVector = MhIcons.Forum,
                                contentDescription = "Chat Bot Ringkas Hasil APK",
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        GlasmioPillSurface(
                            onClick = {
                                heroStage.press(HeroSpot.ADD, HeroCue.ADD)
                                viewModel.openAddSheet()
                            },
                            prominent = true,
                            tintColor = glassColors.accent,
                            modifier = Modifier
                                .size(54.dp)
                                .heroSpot(heroStage, HeroSpot.ADD)
                                .testTag("fab_add_manual")
                        ) {
                            Icon(
                                imageVector = MhIcons.Add,
                                contentDescription = "Posting atau Ringkas Link Threads",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Floating Liquid Glass Bottom Tab Bar with draggable lens
                    if (!useRail) {
                        GlasmioFloatingBottomBar(
                            items = destinations,
                            selectedTab = state.activeTab,
                            onSelectTab = { tab ->
                                heroStage.emit(HeroStageEvent.Press(HeroSpot.BAR, tab.barPosition))
                                openTab(tab)
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                            selectedBrush = CategoryStyles.of(state.activeTab).brush,
                            pillModifier = Modifier.heroSpot(heroStage, HeroSpot.BAR)
                        )
                    }

                    // Hero pixel "desktop pet": lapisan bening di atas bar, tombol, dan feed yang asli.
                    DesktopHeroStage(
                        controller = heroStage,
                        hasBottomBar = !useRail,
                        dockPadding = PaddingValues(
                            start = 12.dp + railWidthOffset,
                            bottom = (if (useRail) 20.dp else 86.dp) + navBottomInset + miniPlayerSpace
                        ),
                        onOpenPixelWorlds = { showPixelWorlds = true },
                        active = !showMusic && !showGlobalRadar && heroStage.scene == null
                    )

                    // Snackbar di atas kepala hero yang berjalan dan di depan hero yang terbang, supaya selalu terbaca
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = 16.dp + railWidthOffset,
                                end = 16.dp + FAB_COLUMN,
                                bottom = heroFloor + HERO_LANE
                            )
                            .heroSpot(heroStage, HeroSpot.SNACKBAR)
                    )

                    // Hanya digambar (tidak menangkap sentuhan) dan dibuang begitu selesai.
                    var confettiDone by remember { mutableIntStateOf(0) }
                    if (confettiKey > confettiDone) {
                        PixelFx(
                            id = PixelFxId.CONFETTI,
                            playKey = confettiKey,
                            onFinished = { confettiDone = confettiKey },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                                .height(320.dp)
                                .testTag("save_confetti")
                        )
                    }
                }
            }
        )
    }
    }

    HeroSceneHost(heroStage)

    if (showCalendar) {
        val promos by viewModel.calendarPromos.collectAsStateWithLifecycle()
        PromoCalendarScreen(
            items = promos,
            nowMillis = state.nowMillis,
            onClose = { showCalendar = false },
            onOpen = { item, sameDay ->
                calendarNeighbors = sameDay
                viewModel.openDetail(item)
            },
            modifier = if (readerCovers) Modifier.clearAndSetSemantics { } else Modifier
        )
    }

    if (showTools) {
        val promos by viewModel.calendarPromos.collectAsStateWithLifecycle()
        CompositionLocalProvider(LocalAmbientPaused provides readerCovers) {
            ToolsScreen(
                promos = promos,
                onClose = { showTools = false },
                onOpenPromo = { item, others ->
                    calendarNeighbors = others
                    viewModel.openDetail(item)
                },
                onFindFood = { food ->
                    showTools = false
                    openTab(AppTab.MAKAN)
                    viewModel.updateSearchQuery(food)
                },
                modifier = if (readerCovers) Modifier.clearAndSetSemantics { } else Modifier
            )
        }
    }

    val recheck by viewModel.recheck.collectAsStateWithLifecycle()
    selectedPromo?.let { promo ->
        key(promo.id) {
            ArticleReader(
                initial = promo,
                items = calendarNeighbors ?: if (liveState.activeTab == AppTab.SAVED) liveState.filteredSaved else liveState.filteredFeed,
                onCoverChange = { readerCovers = it },
                onClosing = { targets ->
                    readerClosing = true
                    if (targets.isNotEmpty() && calendarNeighbors == null) {
                        header.expand()
                        viewModel.revealUpTo(targets.first())
                        scrollTargets = targets
                    }
                },
                onClosed = {
                    viewModel.closeDetail()
                    calendarNeighbors = null
                    if (returnToMalls) {
                        returnToMalls = false
                        showMalls = true
                    }
                },
                onToggleSave = viewModel::toggleSave,
                onDeleteSaved = viewModel::deleteSaved,
                onUpdateStock = viewModel::updateStockStatus,
                onOpenSource = openExternalUrl,
                onOpenInAppThreads = { item, url -> viewModel.openThreadsInApp(url = url, title = item.namaEvent) },
                onInteract = viewModel.smart::record,
                rechecked = recheck.updated,
                trustSection = { item ->
                    val history by remember(item.id) { viewModel.smart.repository.observeVerifications(item.id) }
                        .collectAsStateWithLifecycle(emptyList())
                    PromoTrustSection(item, history, recheck, onRecheck = { viewModel.recheckPromo(item) })
                }
            )
        }
    }

    if (showAddSheet) {
        AddManualSheet(
            initialText = sharedDraftText,
            manualState = manualState,
            onDismiss = viewModel::closeAddSheet,
            onSubmit = { rawTextOrUrl, autoSave ->
                viewModel.analyzeManualInput(rawTextOrUrl, autoSave)
            }
        )
    }

    if (showSettingsSheet) {
        AiSettingsSheet(
            currentPrefs = state.prefs,
            modelStatus = modelStatus,
            onDismiss = viewModel::closeSettingsSheet,
            onPreloadModel = { modelId -> viewModel.preloadLocalModel(modelId) },
            onOpenCodeExport = {
                viewModel.closeSettingsSheet()
                viewModel.openCodeExportDialog()
            },
            onSaveSettings = viewModel::saveAiAndScraperSettings,
            onConfirmFirebaseNoBilling = viewModel::setFirebaseNoBillingConfirmed,
            onReenableProvider = viewModel::reenableAiProvider,
            onCheckFreeAiNow = viewModel::checkFreeAiCatalogNow,
            onOpenSmartFeed = { showSmartFeed = true },
            onGatewayChange = viewModel::setGatewayAccepted
        )
    }

    if (showSmartFeed) {
        val profile by viewModel.smart.profile.collectAsStateWithLifecycle()
        val smart = viewModel.smart
        SmartFeedSheet(
            prefs = liveState.prefs.smartFeed,
            notifications = liveState.prefs.notifications,
            notificationsOn = liveState.prefs.notifyNewPromos,
            region = liveState.region,
            profile = profile,
            actions = remember(smart) {
                SmartFeedActions(
                    onUpdatePrefs = smart::updatePrefs,
                    onUpdateNotifications = smart::updateNotifications,
                    onResetLearning = smart::resetLearning,
                    onUnhideAll = smart::unhideAll,
                    onOpenLocation = { showLocation = true }
                )
            },
            onDismiss = { showSmartFeed = false }
        )
    }

    if (showMalls) {
        val offers by viewModel.mallOffers.collectAsStateWithLifecycle()
        catalog?.let {
            MallSheet(
                catalog = it,
                offers = offers,
                mallId = openMallId,
                homeRegionId = state.region.regionId,
                nowMillis = state.nowMillis,
                onSelect = { id -> openMallId = id },
                onOpenOffer = { item, others ->
                    calendarNeighbors = others
                    showMalls = false
                    returnToMalls = true
                    viewModel.openDetail(item)
                },
                onOpenLink = openExternalUrl,
                onDismiss = { showMalls = false }
            )
        }
    }

    if (showLocation) {
        val smart = viewModel.smart
        catalog?.let {
            LocationSheet(
                regions = it.regions,
                saved = liveState.prefs.location,
                active = liveState.region,
                prefs = liveState.prefs.smartFeed,
                detection = detection,
                hasPermission = smart::hasLocationPermission,
                actions = remember(smart) {
                    LocationActions(
                        onUseAutomatic = smart::useAutomaticLocation,
                        onUseLastKnown = smart::useLastKnownLocation,
                        onSelectRegion = smart::selectRegion,
                        onClear = smart::clearRegion,
                        onUpdatePrefs = smart::updatePrefs
                    )
                },
                onDismiss = { showLocation = false }
            )
        }
    }

    if (showMusic) {
        MusicScreen(onClose = { showMusic = false })
    }

    if (showSwipeDeck) {
        val today = MallHuntConstants.currentWibDateIso(state.nowMillis)
        PromoSwipeDeckScreen(
            // Kartu geser hanya untuk promo dan konten; berita dibaca di feed.
            // Yang sudah lewat tidak ditawarkan; di tab Tersimpan tetap ada, karena pengguna sendiri yang menyimpannya.
            items = remember(state.activeTab, state.filteredSaved, state.filteredFeed, today) {
                val source = if (state.activeTab == AppTab.SAVED) state.filteredSaved else state.filteredFeed.filterNot { PromoPeriod.hasEnded(it, today) }
                source.filter { it.kategori != KategoriPromo.BERITA }
            },
            onClose = { showSwipeDeck = false },
            // Geser kanan hanya MENYIMPAN (tidak membatalkan simpanan yang sudah ada).
            onSave = { item -> if (!item.isSaved) viewModel.toggleSave(item) },
            onOpen = { item -> showSwipeDeck = false; viewModel.openDetail(item) }
        )
    }

    if (showGlobalRadar) {
        GlobalRadarScreen(onClose = { showGlobalRadar = false })
    }

    if (showCodeExportDialog) {
        SourceCodeExportDialog(
            onDismiss = viewModel::closeCodeExportDialog,
            onShowMessage = { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showChatbotSheet) {
        AiChatbotSheet(
            messages = chatMessages,
            chatState = chatbotState,
            totalApkItems = state.totalFeedCount + state.totalSavedCount,
            aiItemsCount = state.aiCount,
            onDismiss = viewModel::closeChatbotSheet,
            onSendMessage = viewModel::sendChatMessage,
            onResetChat = viewModel::resetChatbot,
            onCancelWait = viewModel::cancelChatWait,
            cloudStatus = cloudStatus,
            showFreeAiOffer = state.offersFreeAi,
            onAcceptFreeAi = { viewModel.setGatewayAccepted(true) },
            onDismissFreeAi = viewModel::dismissGatewayOffer
        )
    }

    threadsBrowserRequest?.let { req ->
        ThreadsInAppBrowserDialog(
            initialUrl = req.url,
            title = req.title,
            isLoggedInInitially = state.isThreadsLoggedIn,
            isAddingNewAccount = req.isAddingNewAccount,
            savedAccounts = state.prefs.threadsAccounts,
            activeAccountId = state.prefs.activeAccountId,
            onDismiss = viewModel::closeThreadsBrowser,
            onLoginDetected = viewModel::onThreadsLoginDetected,
            onSwitchAccount = viewModel::switchThreadsAccount,
            onAddAnotherAccount = viewModel::openThreadsAddSecondAccount,
            onRemoveAccount = viewModel::removeThreadsAccount,
            onLogoutThreads = viewModel::logoutThreads,
            onOpenExternal = openExternalUrl
        )
    }
}
