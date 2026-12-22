package id.hpdealfinder.ui

import id.hpdealfinder.ui.icons.MhIcons

import androidx.compose.ui.semantics.clearAndSetSemantics
import id.hpdealfinder.ui.discover.PixelFx
import id.hpdealfinder.ui.discover.PixelFxId
import id.hpdealfinder.ui.discover.QuickAction
import id.hpdealfinder.ui.discover.QuickActionRow
import id.hpdealfinder.ui.discover.SpotlightCarousel
import id.hpdealfinder.ui.discover.pickSpotlight
import id.hpdealfinder.ui.components.FreeAiOfferCard
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.itemsIndexed
import id.hpdealfinder.ui.motion.AnimatedCount
import id.hpdealfinder.ui.motion.PromoCardSkeleton
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.pressTilt
import id.hpdealfinder.ui.motion.spinning
import id.hpdealfinder.ui.motion.staggeredEntrance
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.ui.discover.ReferralNotice
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.LocalModelStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.R
import id.hpdealfinder.pixelworlds.PixelWorldsHost
import id.hpdealfinder.ui.components.AddManualSheet
import id.hpdealfinder.ui.components.AiChatbotSheet
import id.hpdealfinder.ui.components.AiSettingsSheet
import id.hpdealfinder.ui.components.AssemblePixelStageOverlay
import id.hpdealfinder.ui.components.FeedCardRegistry
import id.hpdealfinder.ui.components.PromoCard
import id.hpdealfinder.ui.components.SourceCodeExportDialog
import id.hpdealfinder.ui.components.ThreadsInAppBrowserDialog
import id.hpdealfinder.ui.glasmio.GlasmioBackdropHost
import id.hpdealfinder.ui.glasmio.GlasmioFloatingBottomBar
import id.hpdealfinder.ui.glasmio.GlasmioNavItem
import id.hpdealfinder.ui.glasmio.GlasmioPillSurface
import id.hpdealfinder.ui.glasmio.GlasmioSearchBar
import id.hpdealfinder.ui.glasmio.GlasmioSegmentedControl
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.glasmio.glasmioGlassSurface
import id.hpdealfinder.ui.theme.LocalMallHuntColors

// Banner sinkronisasi, daftar feed, daftar tersimpan, dan tampilan kosong.

@Composable
internal fun SyncProgressBanner(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = MhIcons.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .size(15.dp)
                    .spinning()
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun SyncErrorBanner(
    message: String,
    onThreadsLogin: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onThreadsLogin,
                    modifier = Modifier.testTag("btn_error_login")
                ) {
                    Text("Login Threads")
                }
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("btn_error_settings")
                ) {
                    Text("Pengaturan")
                }
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("btn_retry_sync")
                ) {
                    Text("Coba Lagi")
                }
            }
        }
    }
}

@Composable
internal fun RadarFeedList(
    activeTab: AppTab,
    sortMode: SortMode,
    items: List<PromoItem>,
    nowMillis: Long,
    isSyncing: Boolean,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onSyncClick: () -> Unit,
    onThreadsLoginClick: () -> Unit,
    onCardClick: (PromoItem) -> Unit,
    onToggleSave: (PromoItem) -> Unit,
    onUpdateStock: (PromoItem, StockStatus) -> Unit,
    onOpenSource: (String) -> Unit,
    /** Bila diisi, tiap kartu melaporkan posisinya (dipakai Black Widow dari panggung hero untuk memindai kartu). */
    cardRegistry: FeedCardRegistry? = null,
    /** Pintasan fitur di puncak feed; kosong = tidak ditampilkan. */
    quickActions: List<QuickAction> = emptyList(),
    /** Korsel "Paling panas"; dimatikan saat mencari supaya hasil langsung terlihat. */
    showSpotlight: Boolean = false,
    aiMode: AiMode = AiMode.NEWS,
    listState: LazyListState = rememberLazyListState(),
    /** Id tujuan gulir sekali jalan (yang pertama ditemukan dipakai); kosong = tidak ada. */
    scrollTo: List<String> = emptyList(),
    onScrolled: () -> Unit = {},
    /** Isi kotak cari; kosong = tidak sedang mencari. */
    searchQuery: String = "",
    isSearchingOnline: Boolean = false,
    searchIsPartial: Boolean = false,
    onClearSearch: () -> Unit = {},
    showFreeAiOffer: Boolean = false,
    onAcceptFreeAi: () -> Unit = {},
    onDismissFreeAi: () -> Unit = {}
) {
    val isSearch = searchQuery.isNotBlank()
    val isReferral = activeTab == AppTab.AI && aiMode == AiMode.REFERRAL
    val semantic = LocalMallHuntColors.current
    val emptyTitle = when (activeTab) {
        AppTab.ALL -> if (isSyncing) "Mengambil semua postingan media sosial..." else "Belum ada postingan media sosial"
        AppTab.MALL -> if (isSyncing) "Mengambil event mall terbaru..." else "Belum ada Event Mall aktif"
        AppTab.PROMO -> if (isSyncing) "Mengambil promo & diskon..." else "Belum ada Promo & Diskon aktif"
        AppTab.GRATISAN -> if (isSyncing) "Mengambil gratisan & giveaway..." else "Belum ada info Gratisan aktif"
        AppTab.MAKAN -> if (isSyncing) "Mengambil promo makanan..." else "Belum ada promo makanan"
        AppTab.AI -> if (isReferral) {
            if (isSyncing) "Mencari link referral Claude..." else "Belum ada link referral Claude"
        } else if (isSyncing) "Mencari info AI yang muncul saat ini..." else "Belum ada update AI terdeteksi"
        AppTab.SAVED -> "Belum ada ringkasan tersimpan"
    }

    if (items.isEmpty() && (isSyncing || isSearchingOnline) && activeTab != AppTab.SAVED) {
        // Kerangka kartu berkilau selama data pertama diambil, bukan layar kosong statis.
        LazyColumn(
            contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
            userScrollEnabled = false,
            modifier = Modifier
                .fillMaxSize()
                .testTag("feed_skeleton")
        ) {
            items(count = 4, key = { "skeleton_$it" }) {
                PromoCardSkeleton()
            }
        }
        return
    }

    if (items.isEmpty() && isSearch) {
        EmptyStateView(
            title = "Belum ada hasil untuk \"${searchQuery.trim().take(40)}\"",
            subtitle = "Sudah dicari di HP dan di Threads. Coba kata yang lebih pendek, misalnya nama mereknya saja, " +
                "atau buka tab Semua dan matikan filter.",
            actionLabel = "Cari lagi",
            secondaryActionLabel = "Hapus pencarian",
            onActionClick = onSyncClick,
            onSecondaryActionClick = onClearSearch,
            topPadding = topContentPadding,
            bottomPadding = bottomContentPadding,
            modifier = Modifier.fillMaxSize().testTag("search_empty")
        )
        return
    }

    if (items.isEmpty()) {
        EmptyStateView(
            title = emptyTitle,
            subtitle = when {
                isReferral -> "Tekan Cari Referral, atau tempel link claude.ai/referral lewat tombol + di bawah."
                activeTab == AppTab.MAKAN -> "Tekan Cari Promo Makan untuk mengambil diskon makanan dan minuman terbaru."
                else -> "Tarik ke bawah untuk refresh atau tekan Sync guna menyinkronkan semua postingan media sosial (Threads, X, Instagram, TikTok) & update AI terbaru."
            },
            actionLabel = when {
                isSyncing -> null
                isReferral -> "Cari Referral"
                activeTab == AppTab.MAKAN -> "Cari Promo Makan"
                else -> "Sync Sosial & AI Sekarang"
            },
            secondaryActionLabel = when {
                isSyncing -> null
                isReferral -> "Lihat di Threads"
                else -> "Hubungkan Akun Threads"
            },
            onActionClick = onSyncClick,
            onSecondaryActionClick = { if (isReferral) onOpenSource(ClaudeReferral.SEARCH_URL) else onThreadsLoginClick() },
            topPadding = topContentPadding,
            bottomPadding = bottomContentPadding,
            modifier = Modifier.fillMaxSize(),
            fxId = if (activeTab == AppTab.AI) PixelFxId.HOLOGRAM else PixelFxId.GEM
        )
        return
    }

    // ID yang sudah pernah tampil, agar animasi masuk tidak diulang saat scroll.
    val seenIds = remember { mutableSetOf<String>() }
    val spotlight = remember(items, showSpotlight) { if (showSpotlight) pickSpotlight(items) else emptyList() }

    // Baris sebelum kartu pertama: pintasan, info referral, korsel, dan ringkasan urutan.
    val headerRows = 1 + listOf(showFreeAiOffer, quickActions.isNotEmpty(), isReferral, spotlight.size >= 3, searchIsPartial).count { it }
    ScrollToArticle(scrollTo, items, headerRows, listState, onScrolled)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = topContentPadding + 12.dp, bottom = bottomContentPadding),
        modifier = Modifier.fillMaxSize()
    ) {
        if (showFreeAiOffer) {
            item(key = "free_ai_offer", contentType = "free_ai_offer") {
                FreeAiOfferCard(onAcceptFreeAi, onDismissFreeAi, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp))
            }
        }
        if (quickActions.isNotEmpty()) {
            item(key = "quick_actions", contentType = "quick_actions") {
                QuickActionRow(quickActions, modifier = Modifier.padding(bottom = 18.dp))
            }
        }
        if (isReferral) {
            item(key = "referral_notice", contentType = "referral_notice") {
                ReferralNotice(modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        // Satu-dua promo tidak perlu disorot dua kali; korsel baru berguna saat daftarnya panjang.
        if (spotlight.size >= 3) {
            item(key = "spotlight", contentType = "spotlight") {
                SpotlightCarousel(spotlight, onOpen = onCardClick, modifier = Modifier.padding(bottom = 14.dp))
            }
        }
        if (searchIsPartial) {
            item(key = "search_partial", contentType = "notice") {
                Text(
                    text = "Tidak ada yang cocok dengan semua katanya. Ini yang paling mendekati.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp).testTag("search_partial_hint")
                )
            }
        }
        item(key = "sort_summary_header", contentType = "header") {
            val headerIcon = when {
                activeTab == AppTab.AI -> MhIcons.AutoAwesome
                sortMode == SortMode.NEWEST -> MhIcons.Bolt
                else -> MhIcons.FavoriteFilled
            }
            val headerTint = when {
                activeTab == AppTab.AI -> GlasmioTheme.colors.accent
                sortMode == SortMode.NEWEST -> MaterialTheme.colorScheme.onSurface
                else -> semantic.likeRed
            }
            val headerLabel = if (isSearch) {
                if (isSearchingOnline) "Mencari yang terbaru di Threads..." else "Hasil pencarian •"
            } else if (isReferral) {
                "${sortMode.label} •"
            } else if (activeTab == AppTab.AI) {
                "AI Muncul di Waktu Ini · ${MallHuntConstants.formatClockWib(nowMillis)} WIB ·"
            } else {
                "${sortMode.label} •"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = headerIcon,
                    contentDescription = null,
                    tint = headerTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedCount(
                    value = items.size,
                    suffix = when {
                        isSearch -> " postingan"
                        isReferral -> " link referral"
                        activeTab == AppTab.AI -> " info AI"
                        activeTab == AppTab.MAKAN -> " promo makan"
                        else -> " postingan media sosial"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        itemsIndexed(
            items = items,
            key = { _, promo -> promo.id },
            contentType = { _, _ -> "promo_thread" }
        ) { index, promo ->
            val isNew = seenIds.add(promo.id)
            if (cardRegistry != null) {
                DisposableEffect(promo.id) {
                    onDispose { cardRegistry.remove(promo.id) }
                }
            }
            PromoCard(
                item = promo,
                isSavedTab = false,
                nowMillis = nowMillis,
                onCardClick = { onCardClick(promo) },
                onToggleSave = { onToggleSave(promo) },
                onUpdateStock = { status -> onUpdateStock(promo, status) },
                onOpenSource = onOpenSource,
                // Kartu bergeser halus saat urutan/filter berubah, muncul berurutan, dan memantul saat ditekan.
                modifier = Modifier
                    .animateItem()
                    .staggeredEntrance(index = if (index < 10) index else 0, animate = isNew)
                    .pressScale()
                    .pressTilt(maxDegrees = 3.5f)
                    .then(
                        if (cardRegistry != null) {
                            Modifier.onGloballyPositioned { cardRegistry.update(promo.id, it.boundsInRoot()) }
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

/** Menggulir sekali ke artikel terakhir yang dibaca; langsung, tanpa menyusun semua kartu di antaranya. */
@Composable
private fun ScrollToArticle(
    targets: List<String>,
    items: List<PromoItem>,
    headerRows: Int,
    listState: LazyListState,
    onScrolled: () -> Unit
) {
    LaunchedEffect(targets) {
        if (targets.isEmpty()) return@LaunchedEffect
        val positions = items.withIndex().associate { (i, item) -> item.id to i }
        targets.firstNotNullOfOrNull { positions[it] }?.let { listState.scrollToItem(headerRows + it) }
        onScrolled()
    }
}

/** Posisi gulir tiap tab disimpan terpisah, dan bertahan saat layar diputar. */
internal val TabListStatesSaver: Saver<MutableMap<String, LazyListState>, Any> = listSaver(
    save = { map -> map.flatMap { (key, s) -> listOf<Any>(key, s.firstVisibleItemIndex, s.firstVisibleItemScrollOffset) } },
    restore = { flat ->
        flat.chunked(3).associateTo(mutableMapOf()) { (key, index, offset) -> key as String to LazyListState(index as Int, offset as Int) }
    }
)

@Composable
internal fun SavedSummaryList(
    items: List<PromoItem>,
    nowMillis: Long,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onCardClick: (PromoItem) -> Unit,
    onDeleteSaved: (PromoItem) -> Unit,
    onUpdateStock: (PromoItem, StockStatus) -> Unit,
    onOpenSource: (String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    scrollTo: List<String> = emptyList(),
    onScrolled: () -> Unit = {}
) {
    if (items.isEmpty()) {
        EmptyStateView(
            title = "Belum ada ringkasan tersimpan",
            subtitle = "Tekan ikon bookmark pada kartu di tab Mall, Promo, atau Gratisan untuk menyimpannya (auto-hapus setelah 14 hari).",
            actionLabel = null,
            secondaryActionLabel = null,
            onActionClick = {},
            onSecondaryActionClick = {},
            topPadding = topContentPadding,
            bottomPadding = bottomContentPadding,
            modifier = modifier,
            fxId = PixelFxId.CAMPFIRE
        )
        return
    }

    val seenIds = remember { mutableSetOf<String>() }

    ScrollToArticle(scrollTo, items, headerRows = 1, listState, onScrolled)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
        modifier = modifier.fillMaxSize()
    ) {
        item(key = "saved_info_banner", contentType = "banner") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Ringkasan yang disimpan bertahan 14 hari lalu otomatis terhapus agar HP tetap ringan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        itemsIndexed(
            items = items,
            key = { _, promo -> "saved_${promo.id}" },
            contentType = { _, _ -> "promo_saved" }
        ) { index, promo ->
            val isNew = seenIds.add(promo.id)
            PromoCard(
                item = promo,
                isSavedTab = true,
                nowMillis = nowMillis,
                onCardClick = { onCardClick(promo) },
                onToggleSave = {},
                onDeleteSaved = { onDeleteSaved(promo) },
                onUpdateStock = { status -> onUpdateStock(promo, status) },
                onOpenSource = onOpenSource,
                modifier = Modifier
                    .animateItem()
                    .staggeredEntrance(index = if (index < 10) index else 0, animate = isNew)
                    .pressScale()
                    .pressTilt(maxDegrees = 3.5f)
            )
        }
    }
}

@Composable
internal fun EmptyStateView(
    title: String,
    subtitle: String,
    actionLabel: String?,
    secondaryActionLabel: String?,
    onActionClick: () -> Unit,
    onSecondaryActionClick: () -> Unit,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
    fxId: String = PixelFxId.GEM
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val visibleHeight = maxHeight
        // Scroll di dalam BoxWithConstraints supaya maxHeight = tinggi layar yang benar-benar terlihat.
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = visibleHeight)
                .padding(top = topPadding, bottom = bottomPadding)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Ruang di antara header dan panggung bawah bisa sempit (mis. saat banner error muncul):
            // ilustrasi mengecil atau disembunyikan supaya tombol aksi tidak tertutup.
            val freeHeight = visibleHeight - topPadding - bottomPadding
            if (freeHeight >= 300.dp) {
                val sceneHeight = if (freeHeight >= 440.dp) 144.dp else 92.dp
                // Cahaya efek pixel dibuat untuk latar gelap, jadi selalu diberi panggung malam sendiri.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(sceneHeight)
                        .clip(RoundedCornerShape(sceneHeight * 0.3f))
                        .background(Brush.verticalGradient(listOf(Color(0xFF1B1F33), Color(0xFF0A0B12))))
                        .clearAndSetSemantics { }
                ) {
                    PixelFx(id = fxId, modifier = Modifier.fillMaxSize())
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onActionClick,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_empty_sync")
                ) {
                    Text(actionLabel)
                }
            }
            if (secondaryActionLabel != null) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onSecondaryActionClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}
