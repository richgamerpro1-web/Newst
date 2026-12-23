package id.hpdealfinder.ui

import id.hpdealfinder.ui.music.MusicScreen
import id.hpdealfinder.ui.music.MiniPlayer
import id.hpdealfinder.music.MusicPlayer
import id.hpdealfinder.ui.motion.tabSlideIn
import id.hpdealfinder.ui.motion.AuroraBackdrop
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import id.hpdealfinder.ui.icons.MhIcons

import id.hpdealfinder.intel.GlobalRadarScreen
import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import id.hpdealfinder.ui.motion.MotionTokens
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import id.hpdealfinder.ui.reader.ArticleReader
import id.hpdealfinder.ui.calendar.PromoCalendarScreen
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
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoPeriod
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.LocalModelStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.R
import id.hpdealfinder.pixelworlds.PixelWorldsHost
import id.hpdealfinder.ui.components.AddManualSheet
import id.hpdealfinder.ui.components.AiChatbotSheet
import id.hpdealfinder.ui.components.CloudDegradedBanner
import id.hpdealfinder.ui.swipe.PromoSwipeDeckScreen
import id.hpdealfinder.ui.components.AiSettingsSheet
import id.hpdealfinder.ui.components.HeroSpot
import id.hpdealfinder.ui.components.HeroStageController
import id.hpdealfinder.ui.components.HeroStageEvent
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.PromoCard
import id.hpdealfinder.ui.components.SourceCodeExportDialog
import id.hpdealfinder.ui.components.ThreadsInAppBrowserDialog
import id.hpdealfinder.ui.components.desktop.DesktopHeroStage
import id.hpdealfinder.ui.components.heroSpot
import id.hpdealfinder.ui.components.heroStageTouch
import id.hpdealfinder.ui.glasmio.GlassPanelContent
import id.hpdealfinder.ui.glasmio.GlasmioBackdropHost
import id.hpdealfinder.ui.glasmio.GlasmioFloatingBottomBar
import id.hpdealfinder.ui.glasmio.GlasmioNavItem
import id.hpdealfinder.ui.glasmio.GlasmioPillSurface
import id.hpdealfinder.ui.glasmio.GlasmioSearchBar
import id.hpdealfinder.ui.glasmio.GlasmioSegmentedControl
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.glasmio.glasmioGlassSurface
import id.hpdealfinder.ui.theme.LocalMallHuntColors
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.discover.PixelFx
import id.hpdealfinder.ui.discover.PixelFxId
import id.hpdealfinder.ui.discover.QuickAction
import id.hpdealfinder.ui.tools.ToolIcons
import id.hpdealfinder.ui.tools.ToolsScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState

/** Tinggi jalur hero berjalan di atas bar bawah; setinggi tombol + di sebelahnya. */
private val HERO_LANE = 58.dp

/** Tinggi seluruh daerah hero di atas bar bawah: yang berjalan dan yang terbang di atas kepalanya. */
private val HERO_SKY = 150.dp

/** Lebar kolom tombol + dan chatbot di kanan bawah. */
private val FAB_COLUMN = 70.dp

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

    if (state.activeTab != AppTab.ALL &&
        selectedPromo == null &&
        !showAddSheet &&
        !showSettingsSheet &&
        !showCodeExportDialog &&
        !showChatbotSheet &&
        threadsBrowserRequest == null
    ) {
        BackHandler {
            viewModel.selectTab(AppTab.ALL)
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

    // Urutan & filter disembunyikan di balik satu tombol supaya feed mendapat ruang.
    var filtersOpen by rememberSaveable { mutableStateOf(false) }

    // Konfeti pixel tiap kali promo benar-benar bertambah di Tersimpan.
    var confettiKey by remember { mutableIntStateOf(0) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp: Dp = with(density) { headerHeightPx.toDp() }
    // Header kaca menyingkir saat feed digulir ke bawah dan kembali saat digulir ke atas
    // (seperti aplikasi Threads), jadi ruang baca jauh lebih lega.
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }
    val collapseHeader = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val limit = headerHeightPx.toFloat()
                if (limit > 0f) headerOffsetPx = (headerOffsetPx + available.y).coerceIn(-limit, 0f)
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(state.activeTab, state.aiMode) { headerOffsetPx = 0f }
    val tabListStates = rememberSaveable(saver = TabListStatesSaver) { mutableMapOf() }
    fun listStateOf(tab: AppTab) =
        tabListStates.getOrPut(if (tab == AppTab.AI) "${tab.name}_${state.aiMode.name}" else tab.name) { LazyListState() }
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
    LaunchedEffect(isSyncing) {
        if (isSyncing) heroStage.emit(HeroStageEvent.SyncStarted)
    }
    // Black Widow dilepas di atas kartu: tunggu denyut Widow's Bite, lalu buka detail kartu itu.
    val feedForScan by rememberUpdatedState(state.filteredFeed)
    LaunchedEffect(heroStage) {
        heroStage.scanRequests.collect { id ->
            delay(HeroStageMath.SCAN_OPEN_DELAY_MS)
            feedForScan.firstOrNull { it.id == id }?.let { viewModel.openDetail(it) }
        }
    }

    CompositionLocalProvider(LocalAmbientPaused provides (covered || showMusic)) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Tertutup penuh oleh layar baca / Swipe 3D: jangan digambar dan jangan dibacakan TalkBack.
            .drawWithContent { if (!covered) drawContent() }
            .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(collapseHeader)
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
                    val tabStyle = CategoryStyles.of(state.activeTab)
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
                            .tabSlideIn(state.activeTab.ordinal)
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
                                    listState = listStateOf(feed.activeTab),
                                    scrollTo = scrollTargets,
                                    onScrolled = { scrollTargets = emptyList() },
                                    sortMode = feed.sortMode,
                                    items = feed.filteredFeed,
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
                                    quickActions = if (feed.searchQuery.isBlank() && feed.activeTab == AppTab.ALL) quickActions else emptyList(),
                                    showSpotlight = feed.searchQuery.isBlank() && feed.activeTab != AppTab.AI,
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
                                listState = listStateOf(AppTab.SAVED),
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
                                        onClick = { viewModel.selectTab(dest.tab) },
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
                        Column(
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                                .offset { IntOffset(0, headerOffsetPx.roundToInt()) }
                                .onSizeChanged { headerHeightPx = it.height }
                                .heroSpot(heroStage, HeroSpot.HEADER)
                                .glasmioGlassSurface(
                                    shape = headerShape,
                                    cornerRadiusHint = 26.dp,
                                    blurRadius = 22.dp,
                                    refractionStrength = 7.dp,
                                    elevationShadow = true
                                )
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(bottom = 6.dp)
                        ) {
                            GlassPanelContent {
                                ThreadsHeaderBar(
                                    state = state,
                                    isSyncing = syncState is OperationUiState.Loading,
                                    onCitySelected = viewModel::selectCity,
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
                                        onSearch = viewModel::submitSearch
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
                                            when (state.activeTab) {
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
                                            when (state.activeTab) {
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
                                            when (state.activeTab) {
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
                                        } else if (state.activeTab == AppTab.ALL) {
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
                            onClick = { viewModel.openChatbotSheet() },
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
                            onClick = { viewModel.openAddSheet() },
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
                            onSelectTab = viewModel::selectTab,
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
                        active = !showMusic && !showGlobalRadar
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
                    viewModel.selectTab(AppTab.MAKAN)
                    viewModel.updateSearchQuery(food)
                },
                modifier = if (readerCovers) Modifier.clearAndSetSemantics { } else Modifier
            )
        }
    }

    selectedPromo?.let { promo ->
        key(promo.id) {
            ArticleReader(
                initial = promo,
                items = calendarNeighbors ?: if (liveState.activeTab == AppTab.SAVED) liveState.filteredSaved else liveState.filteredFeed,
                onCoverChange = { readerCovers = it },
                onClosing = { targets ->
                    readerClosing = true
                    if (targets.isNotEmpty() && calendarNeighbors == null) {
                        headerOffsetPx = 0f
                        scrollTargets = targets
                    }
                },
                onClosed = {
                    viewModel.closeDetail()
                    calendarNeighbors = null
                },
                onToggleSave = viewModel::toggleSave,
                onDeleteSaved = viewModel::deleteSaved,
                onUpdateStock = viewModel::updateStockStatus,
                onOpenSource = openExternalUrl,
                onOpenInAppThreads = { item, url -> viewModel.openThreadsInApp(url = url, title = item.namaEvent) }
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
            onGatewayChange = viewModel::setGatewayAccepted
        )
    }

    if (showMusic) {
        MusicScreen(onClose = { showMusic = false })
    }

    if (showSwipeDeck) {
        val today = MallHuntConstants.currentWibDateIso(state.nowMillis)
        PromoSwipeDeckScreen(
            // Yang sudah lewat tidak ditawarkan; di tab Tersimpan tetap ada, karena pengguna sendiri yang menyimpannya.
            items = if (state.activeTab == AppTab.SAVED) {
                state.filteredSaved
            } else {
                remember(state.filteredFeed, today) { state.filteredFeed.filterNot { PromoPeriod.hasEnded(it, today) } }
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
