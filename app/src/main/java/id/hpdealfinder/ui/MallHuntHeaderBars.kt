package id.hpdealfinder.ui

import id.hpdealfinder.ui.icons.MhIcons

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
import androidx.compose.ui.graphics.Color
import id.hpdealfinder.ui.motion.popOnChange
import id.hpdealfinder.ui.motion.shakeOnChange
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
import androidx.compose.material3.CircularProgressIndicator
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
import id.hpdealfinder.R
import id.hpdealfinder.location.RegionOrigin
import id.hpdealfinder.pixelworlds.PixelWorldsHost
import id.hpdealfinder.ui.components.AddManualSheet
import id.hpdealfinder.ui.components.AiChatbotSheet
import id.hpdealfinder.ui.components.AiSettingsSheet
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
import id.hpdealfinder.ui.location.icon
import id.hpdealfinder.ui.location.shortLabel
import id.hpdealfinder.ui.theme.LocalMallHuntColors
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.motion.MotionTokens
import id.hpdealfinder.ui.motion.spinning
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush

// Header Threads & status model lokal (dipisah dari MallHuntApp.kt agar mudah dirawat).

@Composable
internal fun ThreadsHeaderBar(
    state: RadarScreenState,
    isSyncing: Boolean,
    onOpenLocation: () -> Unit,
    onAiProviderSelected: (AiProviderId) -> Unit,
    onOpenThreadsLogin: () -> Unit,
    onAddSecondAccount: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCodeExport: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenGlobalRadar: () -> Unit = {},
    onOpenPixelWorlds: () -> Unit = {},
    onOpenMusic: () -> Unit = {},
    onOpenSwipeDeck: () -> Unit = {},
    /** Lokasi otomatis sedang dibaca. */
    isLocating: Boolean = false
) {
    var aiMenuExpanded by remember { mutableStateOf(false) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    val semantic = LocalMallHuntColors.current
    val glassColors = GlasmioTheme.colors

    val hasOwnTab = state.activeTab.category == null || state.activeTab.category == state.category
    val sectionTitle = when (state.activeTab.takeIf { hasOwnTab }) {
        // Filter yang tidak punya tab sendiri di bawah: Berita, Belanja, Giveaway, Voucher, Flash Sale.
        null -> state.category.label
        AppTab.ALL -> "Media Sosial"
        AppTab.MALL -> "Event Mall"
        AppTab.PROMO -> "Promo"
        AppTab.MAKAN -> "Makan Hemat"
        AppTab.GRATISAN -> "Gratisan"
        AppTab.AI -> if (state.aiMode == AiMode.REFERRAL) "Referral Claude" else "News AI"
        AppTab.SAVED -> "Tersimpan"
    }

    val syncLabel = remember(
        state.prefs.lastSyncMillis,
        state.prefs.periodicSyncEnabled,
        state.prefs.liveRefreshSeconds,
        state.isLiveAutoSyncing,
        state.nowMillis
    ) {
        val base = when {
            state.isLiveAutoSyncing -> "Live menyegarkan..."
            state.prefs.lastSyncMillis <= 0L -> "Threads Live · AI cloud gratis saja"
            else -> MallHuntConstants.formatRelativeTimeWib(state.prefs.lastSyncMillis, state.nowMillis)
        }
        val secs = state.prefs.liveRefreshSeconds
        val freqLabel = if (secs >= 60) "Auto ${secs / 60}m" else "Auto ${secs}d"
        if (state.prefs.periodicSyncEnabled) "$base · $freqLabel" else base
    }

    val freeGuard = state.prefs.freeAiGuard
    val aiShortLabel = when (state.prefs.preferredAiProvider) {
        AiProviderId.AUTO -> "AI Auto"
        AiProviderId.AI_OFFLINE -> "Offline"
        else -> state.prefs.preferredAiProvider.label.substringBefore(":")
    }

    val activeHandleLabel = state.prefs.activeAccount?.handle
        ?: if (state.isThreadsLoggedIn) "Akun ✓" else "Login Threads"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                val tabStyle = if (hasOwnTab) CategoryStyles.of(state.activeTab) else CategoryStyles.of(state.category)
                val emblemStart by animateColorAsState(tabStyle.start, tween(MotionTokens.DURATION_LONG), label = "emblemA")
                val emblemEnd by animateColorAsState(tabStyle.end, tween(MotionTokens.DURATION_LONG), label = "emblemB")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .drawBehind { drawRect(Brush.linearGradient(listOf(emblemStart, emblemEnd))) }
                ) {
                    Icon(
                        imageVector = tabStyle.icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(23.dp)
                            .popOnChange(state.feedKey)
                    )
                }
                Column {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = glassColors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.secondaryContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.activeTab != AppTab.SAVED) {
                    GlasmioPillSurface(
                        onClick = onSyncClick,
                        enabled = !isSyncing,
                        prominent = true,
                        tintColor = glassColors.accent,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("btn_sync_ai")
                    ) {
                        Icon(
                            imageVector = MhIcons.Refresh,
                            contentDescription = "Sync Promo Threads",
                            modifier = Modifier
                                .size(20.dp)
                                .spinning(isSyncing)
                        )
                    }
                }

                // Fitur yang jarang dipakai dikumpulkan di satu menu supaya header tidak penuh ikon.
                Box {
                    IconButton(
                        onClick = { moreMenuExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_header_more")
                    ) {
                        Icon(
                            imageVector = MhIcons.MoreHoriz,
                            contentDescription = "Menu lainnya",
                            tint = glassColors.content
                        )
                    }
                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = { moreMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Mode Swipe 3D") },
                            leadingIcon = { Icon(MhIcons.AutoAwesome, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenSwipeDeck() },
                            modifier = Modifier.testTag("btn_open_swipe_deck")
                        )
                        DropdownMenuItem(
                            text = { Text("Musik") },
                            leadingIcon = { Icon(MhIcons.MusicNote, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenMusic() },
                            modifier = Modifier.testTag("btn_open_music")
                        )
                        DropdownMenuItem(
                            text = { Text("Radar Global") },
                            leadingIcon = { Icon(MhIcons.Public, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenGlobalRadar() },
                            modifier = Modifier.testTag("btn_open_global_radar")
                        )
                        DropdownMenuItem(
                            text = { Text("Pengaturan") },
                            leadingIcon = { Icon(MhIcons.Settings, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenSettings() },
                            modifier = Modifier.testTag("btn_open_settings")
                        )
                        DropdownMenuItem(
                            text = { Text("Pixel Worlds") },
                            leadingIcon = { Icon(MhIcons.AutoAwesome, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenPixelWorlds() }
                        )
                        DropdownMenuItem(
                            text = { Text("Salin kode") },
                            leadingIcon = { Icon(MhIcons.Code, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenCodeExport() },
                            modifier = Modifier.testTag("chip_open_code_export")
                        )
                    }
                }
            }
        }

        // Row 2: Wilayah + pilihan AI + Multi-Account Threads-ku Switcher + Live count badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onOpenLocation,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .height(32.dp)
                    .testTag("btn_city_picker")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isLocating) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = glassColors.content, modifier = Modifier.size(14.dp))
                    } else {
                        Icon(
                            imageVector = state.region.origin.icon,
                            contentDescription = "Wilayah. ${state.region.describe(state.nowMillis)}",
                            modifier = Modifier.size(14.dp),
                            tint = if (state.region.origin == RegionOrigin.CURRENT) glassColors.switchOnGreen else glassColors.content
                        )
                    }
                    Text(
                        text = state.region.shortLabel(),
                        style = MaterialTheme.typography.labelMedium,
                        color = glassColors.content,
                        maxLines = 1
                    )
                }
            }

            Box {
                GlasmioPillSurface(
                    onClick = { aiMenuExpanded = true },
                    modifier = Modifier
                        .height(32.dp)
                        .shakeOnChange(freeGuard.lastAutoDisableMillis)
                        .testTag("btn_ai_switch")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val anyBlocked = freeGuard.blocks.isNotEmpty()
                        Icon(
                            imageVector = if (anyBlocked) MhIcons.ShieldAlert else MhIcons.ShieldCheck,
                            contentDescription = if (anyBlocked) {
                                "Pilih AI gratis (ada penyedia yang dinonaktifkan otomatis)"
                            } else {
                                "Pilih AI gratis (terkunci gratis saja)"
                            },
                            modifier = Modifier
                                .size(15.dp)
                                .popOnChange(anyBlocked),
                            tint = if (anyBlocked) Color(0xFFFF9F0A) else glassColors.switchOnGreen
                        )
                        Text(
                            text = aiShortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = glassColors.content,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = MhIcons.ArrowDropDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = glassColors.secondaryContent
                        )
                    }
                }

                DropdownMenu(
                    expanded = aiMenuExpanded,
                    onDismissRequest = { aiMenuExpanded = false }
                ) {
                    AiProviderId.entries.forEach { provider ->
                        val isSelected = state.prefs.preferredAiProvider == provider
                        val status = when {
                            freeGuard.isBlocked(provider) -> "Dinonaktifkan otomatis (tanda berbayar)"
                            provider == AiProviderId.AI_9 && !freeGuard.firebaseNoBillingConfirmed ->
                                "Terkunci: konfirmasi paket Spark di Pengaturan"
                            provider == AiProviderId.AI_10 && !freeGuard.gateway.accepted ->
                                "Belum dinyalakan di Pengaturan AI"
                            provider == AiProviderId.AUTO -> "Hanya AI gratis yang aktif"
                            else -> null
                        }
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = if (isSelected) "✓ ${provider.label}" else provider.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (status != null) {
                                        Text(
                                            text = status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glassColors.secondaryContent
                                        )
                                    }
                                }
                            },
                            onClick = {
                                onAiProviderSelected(provider)
                                aiMenuExpanded = false
                            }
                        )
                        if (provider == AiProviderId.AUTO || provider == AiProviderId.AI_8) {
                            HorizontalDivider()
                        }
                    }
                }
            }

            Box {
                Surface(
                    onClick = {
                        if (state.prefs.threadsAccounts.isEmpty()) {
                            onOpenThreadsLogin()
                        } else {
                            accountMenuExpanded = true
                        }
                    },
                    shape = CircleShape,
                    color = if (state.isThreadsLoggedIn) semantic.freeBg else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("btn_threads_login")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isThreadsLoggedIn) MhIcons.CheckCircleFilled else MhIcons.AccountCircle,
                            contentDescription = "Akun Threads-ku",
                            modifier = Modifier.size(15.dp),
                            tint = if (state.isThreadsLoggedIn) semantic.freeText else glassColors.content
                        )
                        Text(
                            text = activeHandleLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.isThreadsLoggedIn) semantic.freeText else glassColors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.prefs.threadsAccounts.isNotEmpty()) {
                            Icon(
                                imageVector = MhIcons.ArrowDropDown,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = if (state.isThreadsLoggedIn) semantic.freeText else glassColors.secondaryContent
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = accountMenuExpanded,
                    onDismissRequest = { accountMenuExpanded = false }
                ) {
                    state.prefs.threadsAccounts.forEach { acc ->
                        val isActive = acc.id == state.prefs.activeAccount?.id
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isActive) "✓ ${acc.handle} (Aktif)" else acc.handle,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (state.prefs.threadsAccounts.size > 1) {
                                {
                                    IconButton(
                                        onClick = {
                                            onRemoveAccount(acc.id)
                                            accountMenuExpanded = false
                                        }
                                    ) {
                                        Icon(
                                            imageVector = MhIcons.DeleteOutline,
                                            contentDescription = "Hapus ${acc.handle}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else null,
                            onClick = {
                                onSwitchAccount(acc.id)
                                accountMenuExpanded = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("+ Tambah Akun Threads Ke-2") },
                        leadingIcon = { Icon(MhIcons.Add, contentDescription = null) },
                        onClick = {
                            accountMenuExpanded = false
                            onAddSecondAccount()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Buka Browser Threads-ku") },
                        leadingIcon = { Icon(MhIcons.AccountCircle, contentDescription = null) },
                        onClick = {
                            accountMenuExpanded = false
                            onOpenThreadsLogin()
                        }
                    )
                }
            }

            val countBadge = when {
                state.uploadsLast30sCount > 0 -> "${state.uploadsLast30sCount} dlm 30d · ${state.totalFeedCount} unik"
                state.uploadsLast1mCount > 0 -> "${state.uploadsLast1mCount} dlm 1m · ${state.totalFeedCount} unik"
                else -> "${state.totalFeedCount} unik"
            }

            if (state.uploadsLast30sCount > 0) {
                // Threads DESIGN.md yellow trending highlight for live <30s drops
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(semantic.trendingBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = countBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.trendingText,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = countBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.uploadsLast1mCount > 0) semantic.freeText else glassColors.secondaryContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun TransformersModelStatusBar(
    status: LocalModelStatus,
    onPreloadClick: () -> Unit
) {
    when (status) {
        is LocalModelStatus.Downloading -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = MhIcons.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp)
                )
                LinearProgressIndicator(
                    progress = { (status.percent.coerceIn(0, 100)) / 100f },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${status.percent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        is LocalModelStatus.Processing -> {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }
        is LocalModelStatus.Error -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = MhIcons.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "AI Offline Cepat Aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onPreloadClick,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text("Siapkan Lokal", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        is LocalModelStatus.Ready, LocalModelStatus.Idle -> Unit
    }
}
