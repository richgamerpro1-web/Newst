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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.ui.discover.ReferralNotice
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.LocalModelStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.R
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.pixelworlds.PixelWorldsHost
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.ui.components.AddManualSheet
import id.hpdealfinder.ui.components.AiChatbotSheet
import id.hpdealfinder.ui.components.AiSettingsSheet
import id.hpdealfinder.ui.components.FeedCardRegistry
import id.hpdealfinder.ui.components.PromoCard
import id.hpdealfinder.ui.components.SourceCodeExportDialog
import id.hpdealfinder.ui.components.ThreadsInAppBrowserDialog
import id.hpdealfinder.ui.components.rememberPhotoPrefetcher
import id.hpdealfinder.ui.glasmio.GlasmioBackdropHost
import id.hpdealfinder.ui.glasmio.GlasmioFloatingBottomBar
import id.hpdealfinder.ui.glasmio.GlasmioNavItem
import id.hpdealfinder.ui.glasmio.GlasmioPillSurface
import id.hpdealfinder.ui.glasmio.GlasmioSearchBar
import id.hpdealfinder.ui.glasmio.GlasmioSegmentedControl
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.glasmio.glasmioGlassSurface
import id.hpdealfinder.ui.location.icon
import id.hpdealfinder.ui.mall.MallRow
import id.hpdealfinder.ui.mall.MallShelf
import id.hpdealfinder.ui.theme.LocalMallHuntColors
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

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
    /** Filter aktif, atau null di tab AI dan Tersimpan. */
    category: FeedCategory? = activeTab.category,
    /** Banyak konten seluruhnya; [items] hanya halaman yang sudah terbuka. */
    totalCount: Int = items.size,
    /** Sumber korsel "Paling panas": seluruh feed, bukan hanya halaman yang terbuka. */
    spotlightFrom: List<PromoItem> = items,
    region: ActiveRegion = ActiveRegion(),
    /** Alasan peringkat per id, dari mesin rekomendasi. */
    reasons: Map<String, List<String>> = emptyMap(),
    /** null = tanpa baris penutup. */
    tail: FeedTail? = null,
    sessionId: Int = 0,
    /** false hanya sebelum data pertama selesai dibaca dari database. */
    isReady: Boolean = true,
    actions: FeedListActions = FeedListActions.NONE,
    /** Baris mall di puncak filter Mall; null di filter lain. */
    malls: MallShelf? = null,
    mallRowModifier: Modifier = Modifier,
    /** Isi kotak cari; kosong = tidak sedang mencari. */
    searchQuery: String = "",
    isSearchingOnline: Boolean = false,
    /** Kenapa hasilnya bukan persis yang dicari; null = sudah persis. */
    searchNote: String? = null,
    onClearSearch: () -> Unit = {},
    showFreeAiOffer: Boolean = false,
    onAcceptFreeAi: () -> Unit = {},
    onDismissFreeAi: () -> Unit = {}
) {
    val isSearch = searchQuery.isNotBlank()
    val isReferral = activeTab == AppTab.AI && aiMode == AiMode.REFERRAL
    val semantic = LocalMallHuntColors.current

    if (items.isEmpty() && (isSyncing || isSearchingOnline || !isReady) && activeTab != AppTab.SAVED) {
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
                "atau buka tab Semua, matikan filter, dan pilih semua wilayah.",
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
        val copy = emptyCopy(activeTab, category, isReferral, region)
        val density = LocalDensity.current
        var mallRowHeight by remember { mutableStateOf(0.dp) }
        // Mall tetap bisa dibuka walau belum ada promonya.
        if (malls != null) {
            MallRow(
                malls,
                modifier = mallRowModifier
                    .padding(top = topContentPadding + 12.dp)
                    .zIndex(1f)
                    .onSizeChanged { mallRowHeight = with(density) { it.height.toDp() } }
            )
        }
        EmptyStateView(
            title = copy.title,
            subtitle = copy.subtitle,
            actionLabel = copy.action,
            secondaryActionLabel = copy.secondaryAction,
            onActionClick = onSyncClick,
            onSecondaryActionClick = {
                when {
                    isReferral -> onOpenSource(ClaudeReferral.SEARCH_URL)
                    copy.isAboutRegion -> actions.onOpenLocation()
                    else -> onThreadsLoginClick()
                }
            },
            topPadding = topContentPadding + if (malls != null) mallRowHeight + 12.dp else 0.dp,
            bottomPadding = bottomContentPadding,
            modifier = Modifier.fillMaxSize(),
            fxId = if (activeTab == AppTab.AI) PixelFxId.HOLOGRAM else PixelFxId.GEM
        )
        return
    }

    // ID yang sudah pernah tampil, agar animasi masuk tidak diulang saat scroll.
    val seenIds = remember { mutableSetOf<String>() }
    val today = MallHuntConstants.currentWibDateIso(nowMillis)
    val spotlight = remember(spotlightFrom, showSpotlight, today) {
        if (showSpotlight) pickSpotlight(spotlightFrom.filter { it.kategori != KategoriPromo.BERITA }, todayWibIso = today) else emptyList()
    }

    // Baris sebelum kartu pertama: pintasan, info referral, korsel, dan ringkasan urutan.
    val headerRows = 1 + listOf(
        showFreeAiOffer, quickActions.isNotEmpty(), malls != null, isReferral, spotlight.size >= 3, searchNote != null
    ).count { it }
    ScrollToArticle(scrollTo, items, headerRows, listState, onScrolled, mayGrow = totalCount > items.size)

    // Hanya saat guliran dimulai dan berhenti, bukan di setiap frame.
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(listState, sessionId) {
        snapshotFlow { listState.isScrollInProgress }.drop(1).collect { scrolling ->
            currentActions.onSeen(listState.layoutInfo.readableKeys().filter { it !in HEADER_KEYS })
            if (scrolling) currentActions.onTouched()
        }
    }
    val loadAheadIndex = (items.size - LOAD_AHEAD).coerceAtLeast(0)
    val photos = rememberPhotoPrefetcher()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = topContentPadding + 12.dp, bottom = bottomContentPadding),
        modifier = Modifier
            .fillMaxSize()
            .testTag("feed_list")
    ) {
        if (showFreeAiOffer) {
            item(key = "free_ai_offer", contentType = "free_ai_offer") {
                FreeAiOfferCard(onAcceptFreeAi, onDismissFreeAi, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp))
            }
        }
        if (quickActions.isNotEmpty()) {
            item(key = "quick_actions", contentType = "quick_actions") {
                QuickActionRow(quickActions, modifier = Modifier.padding(bottom = 18.dp))
            }
        }
        if (malls != null) {
            item(key = "mall_row", contentType = "mall_row") {
                MallRow(malls, modifier = mallRowModifier.padding(bottom = 16.dp))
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
        if (searchNote != null) {
            item(key = "search_partial", contentType = "notice") {
                Text(
                    text = searchNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp).testTag("search_partial_hint")
                )
            }
        }
        item(key = "sort_summary_header", contentType = "header") {
            val headerIcon = when {
                activeTab == AppTab.AI || sortMode == SortMode.RECOMMENDED -> MhIcons.AutoAwesome
                sortMode == SortMode.NEWEST -> MhIcons.Bolt
                else -> MhIcons.FavoriteFilled
            }
            val headerTint = when {
                activeTab == AppTab.AI || sortMode == SortMode.RECOMMENDED -> GlasmioTheme.colors.accent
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
                    value = totalCount,
                    suffix = when {
                        isSearch -> " postingan"
                        isReferral -> " link referral"
                        activeTab == AppTab.AI -> " info AI"
                        category == FeedCategory.NEWS -> " berita"
                        category == FeedCategory.FOOD -> " promo makan"
                        category == null || category == FeedCategory.FOR_YOU || category == FeedCategory.MALL -> " konten"
                        else -> " promo"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (region.isSet && category != null) RegionLine(region, nowMillis, onClick = actions.onOpenLocation)
        }

        itemsIndexed(
            items = items,
            key = { _, promo -> promo.id },
            contentType = { _, _ -> "promo_thread" }
        ) { index, promo ->
            // Halaman berikutnya dibuka oleh kartu yang tampil, jadi tidak ada kerja di setiap piksel guliran.
            if (index == loadAheadIndex && tail != null) LaunchedEffect(items.size, totalCount) { actions.onLoadMore() }
            if (photos != null) LaunchedEffect(promo.id) { photos.prefetch(items, from = index + 1) }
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
                onOpenSource = { url ->
                    actions.onSourceOpened(promo)
                    onOpenSource(url)
                },
                reasons = reasons[promo.id].orEmpty(),
                feedback = actions.feedback,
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

        if (tail != null) {
            item(key = "feed_tail", contentType = "feed_tail") {
                FeedTailRow(tail, hasMore = totalCount > items.size, canWiden = region.isSet && category != null, actions = actions)
            }
        }
    }
}

/** Baris bukan kartu di daftar feed; tidak ikut dihitung sebagai konten yang sudah dilihat. */
private val HEADER_KEYS = setOf(
    "free_ai_offer", "quick_actions", "mall_row", "referral_notice", "spotlight", "search_partial", "sort_summary_header", "feed_tail"
)

/** Halaman berikutnya dibuka saat sisa kartu di bawah tinggal sebanyak ini. */
private const val LOAD_AHEAD = 6

private const val PAGE_WAIT_MS = 600L

/** Wilayah yang dipakai menyusun feed, dan dari mana asalnya, supaya deteksi dan pilihan manual tidak tertukar. */
@Composable
private fun RegionLine(region: ActiveRegion, nowMillis: Long, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Ubah wilayah", onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .testTag("feed_region_line")
    ) {
        Icon(
            imageVector = region.origin.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "${region.name} · ${region.describe(nowMillis)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private class EmptyCopy(
    val title: String,
    val subtitle: String,
    val action: String,
    val secondaryAction: String,
    val isAboutRegion: Boolean = false
)

private fun emptyCopy(tab: AppTab, category: FeedCategory?, isReferral: Boolean, region: ActiveRegion): EmptyCopy {
    if (isReferral) {
        return EmptyCopy(
            "Belum ada link referral Claude",
            "Tekan Cari Referral, atau tempel link claude.ai/referral lewat tombol + di bawah.",
            "Cari Referral",
            "Lihat di Threads"
        )
    }
    val title = when (category) {
        null -> if (tab == AppTab.AI) "Belum ada update AI terdeteksi" else "Belum ada ringkasan tersimpan"
        FeedCategory.FOR_YOU -> "Belum ada postingan media sosial"
        FeedCategory.NEWS -> "Belum ada berita"
        FeedCategory.SHOPPING -> "Belum ada promo belanja"
        FeedCategory.PROMOTIONS -> "Belum ada Promo & Diskon aktif"
        FeedCategory.MALL -> "Belum ada Event Mall aktif"
        FeedCategory.FOOD -> "Belum ada promo makanan"
        FeedCategory.FREEBIES -> "Belum ada info Gratisan aktif"
        FeedCategory.GIVEAWAYS -> "Belum ada giveaway"
        FeedCategory.VOUCHERS -> "Belum ada voucher atau cashback"
        FeedCategory.FLASH_SALES -> "Belum ada flash sale"
    }
    val action = if (category == FeedCategory.FOOD) "Cari Promo Makan" else "Sync Sosial & AI Sekarang"
    if (region.isSet && category != null) {
        return EmptyCopy(
            title,
            "Tidak ada yang cocok untuk ${region.name} saat ini. Perluas jangkauan, pilih wilayah lain, atau cari lagi.",
            action,
            "Ubah wilayah",
            isAboutRegion = true
        )
    }
    return EmptyCopy(
        title,
        if (category == FeedCategory.FOOD) {
            "Tekan Cari Promo Makan untuk mengambil diskon makanan dan minuman terbaru."
        } else {
            "Tarik ke bawah untuk refresh atau tekan Sync guna menyinkronkan semua postingan media sosial (Threads, X, Instagram, TikTok) & update AI terbaru."
        },
        action,
        "Hubungkan Akun Threads"
    )
}

/**
 * Menggulir sekali ke artikel terakhir yang dibaca; langsung, tanpa menyusun semua kartu di antaranya.
 * [mayGrow]: halaman yang memuat artikel itu mungkin baru saja dibuka, jadi ditunggu sebentar.
 */
@Composable
private fun ScrollToArticle(
    targets: List<String>,
    items: List<PromoItem>,
    headerRows: Int,
    listState: LazyListState,
    onScrolled: () -> Unit,
    mayGrow: Boolean = false
) {
    val currentItems by rememberUpdatedState(items)
    LaunchedEffect(targets) {
        val latest = targets.firstOrNull() ?: return@LaunchedEffect
        if (mayGrow) withTimeoutOrNull(PAGE_WAIT_MS) { snapshotFlow { currentItems }.first { page -> page.any { it.id == latest } } }
        val positions = currentItems.withIndex().associate { (i, item) -> item.id to i }
        targets.firstNotNullOfOrNull { positions[it] }?.let { listState.scrollToItem(headerRows + it) }
        onScrolled()
    }
}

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
                PixelFx(id = fxId, modifier = Modifier.size(sceneHeight).clearAndSetSemantics { })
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
