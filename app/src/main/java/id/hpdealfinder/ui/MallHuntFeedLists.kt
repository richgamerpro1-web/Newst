package id.hpdealfinder.ui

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
import id.hpdealfinder.ui.motion.breathing
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.spinning
import id.hpdealfinder.ui.motion.staggeredEntrance
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.LocalModelStatus
import id.hpdealfinder.data.local.PromoItem
import androidx.compose.material.icons.filled.AutoAwesome
import id.hpdealfinder.R
import id.hpdealfinder.pixelworlds.PixelWorldsHost
import id.hpdealfinder.ui.components.AddManualSheet
import id.hpdealfinder.ui.components.AiChatbotSheet
import id.hpdealfinder.ui.components.AiSettingsSheet
import id.hpdealfinder.ui.components.AssemblePixelStageOverlay
import id.hpdealfinder.ui.components.PromoCard
import id.hpdealfinder.ui.components.PromoDetailSheet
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
                imageVector = Icons.Outlined.AutoAwesome,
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
    onOpenSource: (String) -> Unit
) {
    val semantic = LocalMallHuntColors.current
    val emptyTitle = when (activeTab) {
        AppTab.ALL -> if (isSyncing) "Mengambil semua postingan media sosial..." else "Belum ada postingan media sosial"
        AppTab.MALL -> if (isSyncing) "Mengambil event mall terbaru..." else "Belum ada Event Mall aktif"
        AppTab.PROMO -> if (isSyncing) "Mengambil promo & diskon..." else "Belum ada Promo & Diskon aktif"
        AppTab.GRATISAN -> if (isSyncing) "Mengambil gratisan & giveaway..." else "Belum ada info Gratisan aktif"
        AppTab.AI -> if (isSyncing) "Mencari info AI yang muncul saat ini..." else "Belum ada update AI terdeteksi"
        AppTab.SAVED -> "Belum ada ringkasan tersimpan"
    }

    if (items.isEmpty() && isSyncing && activeTab != AppTab.SAVED) {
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
                HorizontalDivider(color = semantic.hairline, thickness = 0.6.dp)
            }
        }
        return
    }

    if (items.isEmpty()) {
        EmptyStateView(
            title = emptyTitle,
            subtitle = "Tarik ke bawah untuk refresh atau tekan Sync guna menyinkronkan semua postingan media sosial (Threads, X, Instagram, TikTok) & update AI terbaru.",
            actionLabel = if (!isSyncing) "Sync Sosial & AI Sekarang" else null,
            secondaryActionLabel = if (!isSyncing) "Hubungkan Akun Threads" else null,
            onActionClick = onSyncClick,
            onSecondaryActionClick = onThreadsLoginClick,
            topPadding = topContentPadding,
            bottomPadding = bottomContentPadding,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    // ID yang sudah pernah tampil, agar animasi masuk tidak diulang saat scroll.
    val seenIds = remember { mutableSetOf<String>() }

    LazyColumn(
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "sort_summary_header", contentType = "header") {
            val headerIcon = when {
                activeTab == AppTab.AI -> Icons.Outlined.AutoAwesome
                sortMode == SortMode.NEWEST -> Icons.Outlined.Bolt
                else -> Icons.Filled.Favorite
            }
            val headerTint = when {
                activeTab == AppTab.AI -> GlasmioTheme.colors.accent
                sortMode == SortMode.NEWEST -> MaterialTheme.colorScheme.onSurface
                else -> semantic.likeRed
            }
            val headerLabel = if (activeTab == AppTab.AI) {
                "AI Muncul di Waktu Ini · ${MallHuntConstants.formatClockWib(nowMillis)} WIB ·"
            } else {
                "${sortMode.label} •"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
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
                    suffix = if (activeTab == AppTab.AI) " info AI" else " postingan media sosial",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = semantic.hairline, thickness = 0.6.dp)
        }

        itemsIndexed(
            items = items,
            key = { _, promo -> promo.id },
            contentType = { _, _ -> "promo_thread" }
        ) { index, promo ->
            val isNew = seenIds.add(promo.id)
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
            )
        }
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
    modifier: Modifier = Modifier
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
            modifier = modifier
        )
        return
    }

    val seenIds = remember { mutableSetOf<String>() }

    LazyColumn(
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
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .padding(top = topPadding, bottom = bottomPadding)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(62.dp)
                    .breathing()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "@",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.background
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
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
