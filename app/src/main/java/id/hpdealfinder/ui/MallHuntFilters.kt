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

// Strip filter chip feed (dipisah dari MallHuntApp.kt agar mudah dirawat).

/** Banyaknya filter yang mengubah isi feed dari keadaan bawaan. */
internal fun activeFilterCount(state: RadarScreenState): Int = listOf(
    state.sortMode != SortMode.NEWEST,
    state.onlyAllFree,
    state.onlyMyThreads,
    state.onlyJustUploaded,
    state.selectedEffort != null,
    state.prefs.hideSoldOut
).count { it }

/** Pilihan isi tab AI: berita AI atau kiriman referral Claude. */
@Composable
internal fun AiModeSwitch(
    mode: AiMode,
    newsCount: Int,
    referralCount: Int,
    onSelect: (AiMode) -> Unit,
    modifier: Modifier = Modifier
) {
    GlasmioSegmentedControl(
        items = AiMode.entries,
        selectedItem = mode,
        onItemSelected = onSelect,
        labelProvider = { "${it.label} (${if (it == AiMode.NEWS) newsCount else referralCount})" },
        modifier = modifier,
        itemTestTag = { "seg_ai_${it.name}" }
    )
}

/** Tombol buka/tutup panel urutan & filter; angka memberi tahu ada filter aktif walau panel tertutup. */
@Composable
internal fun FilterToggleButton(expanded: Boolean, activeCount: Int, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    BadgedBox(
        badge = {
            if (activeCount > 0) {
                Badge(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.surface) {
                    Text(activeCount.toString())
                }
            }
        }
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (expanded) colors.content else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (expanded) colors.elevatedBackground else colors.content,
            modifier = Modifier
                .size(44.dp)
                .testTag("btn_toggle_filters")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (expanded) MhIcons.Close else MhIcons.SwapVert,
                    contentDescription = if (expanded) "Tutup filter" else "Urutkan & filter, $activeCount aktif",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun FilterChipsStrip(
    activeTab: AppTab,
    sortMode: SortMode,
    onlyAllFree: Boolean,
    onlyMyThreads: Boolean,
    onlyJustUploaded: Boolean,
    selectedEffort: EffortLevel?,
    hideSoldOut: Boolean,
    onSortSelected: (SortMode) -> Unit,
    onToggleAllFree: () -> Unit,
    onToggleMyThreads: () -> Unit,
    onToggleJustUploaded: () -> Unit,
    onSelectEffort: (EffortLevel?) -> Unit,
    onToggleHideSoldOut: () -> Unit,
    onOpenCodeExport: () -> Unit,
    onOpenThreadsExternal: () -> Unit,
    onOpenThreadsInApp: () -> Unit,
    onOpenGoogleSearch: () -> Unit,
    onOpenPixelWorlds: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.onSurface,
        selectedLabelColor = MaterialTheme.colorScheme.background,
        selectedLeadingIconColor = MaterialTheme.colorScheme.background
    )

    val activeTabShort = when (activeTab) {
        AppTab.ALL -> "Semua"
        AppTab.MALL -> "Mall"
        AppTab.PROMO -> "Promo"
        AppTab.MAKAN -> "Makan"
        AppTab.GRATISAN -> "Gratis"
        AppTab.AI -> "AI"
        AppTab.SAVED -> "Simpan"
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = onlyJustUploaded,
                shape = CircleShape,
                colors = chipColors,
                onClick = onToggleJustUploaded,
                leadingIcon = {
                    Icon(
                        imageVector = MhIcons.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Baru <30m") },
                modifier = Modifier.testTag("chip_just_uploaded")
            )
        }

        item {
            FilterChip(
                selected = onlyMyThreads,
                shape = CircleShape,
                colors = chipColors,
                onClick = onToggleMyThreads,
                leadingIcon = {
                    Icon(
                        imageVector = MhIcons.Person,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Threads-ku") },
                modifier = Modifier.testTag("chip_my_threads")
            )
        }

        item {
            FilterChip(
                selected = onlyAllFree,
                shape = CircleShape,
                colors = chipColors,
                onClick = onToggleAllFree,
                leadingIcon = {
                    Icon(
                        imageVector = MhIcons.CardGiftcard,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Semua Gratis") },
                modifier = Modifier.testTag("chip_all_free")
            )
        }

        // Tautan pencarian luar dikumpulkan dalam satu chip supaya baris filter tidak ramai.
        item {
            Box {
                AssistChip(
                    onClick = { sortMenuExpanded = true },
                    shape = CircleShape,
                    leadingIcon = {
                        Icon(
                            imageVector = MhIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Cari di luar") },
                    modifier = Modifier.testTag("chip_search_outside")
                )
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Trend Threads (di aplikasi)") },
                        leadingIcon = { Icon(MhIcons.AccountCircle, contentDescription = null) },
                        onClick = { sortMenuExpanded = false; onOpenThreadsInApp() },
                        modifier = Modifier.testTag("chip_open_threads_inapp")
                    )
                    DropdownMenuItem(
                        text = { Text("Buka di Threads") },
                        leadingIcon = { Icon(MhIcons.OpenInNew, contentDescription = null) },
                        onClick = { sortMenuExpanded = false; onOpenThreadsExternal() },
                        modifier = Modifier.testTag("chip_open_threads")
                    )
                    DropdownMenuItem(
                        text = { Text("Cari di Google") },
                        leadingIcon = { Icon(MhIcons.Search, contentDescription = null) },
                        onClick = { sortMenuExpanded = false; onOpenGoogleSearch() },
                        modifier = Modifier.testTag("chip_open_google")
                    )
                }
            }
        }

        item {
            FilterChip(
                selected = selectedEffort == EffortLevel.GRATIS_MURNI,
                shape = CircleShape,
                colors = chipColors,
                onClick = { onSelectEffort(EffortLevel.GRATIS_MURNI) },
                label = { Text("Gratis Murni") },
                modifier = Modifier.testTag("chip_effort_gratis")
            )
        }
        item {
            FilterChip(
                selected = selectedEffort == EffortLevel.MODAL_REVIEW,
                shape = CircleShape,
                colors = chipColors,
                onClick = { onSelectEffort(EffortLevel.MODAL_REVIEW) },
                label = { Text("Modal Review") },
                modifier = Modifier.testTag("chip_effort_review")
            )
        }
        item {
            FilterChip(
                selected = hideSoldOut,
                shape = CircleShape,
                colors = chipColors,
                onClick = onToggleHideSoldOut,
                leadingIcon = {
                    Icon(
                        imageVector = MhIcons.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Sembunyikan Habis/Berakhir") },
                modifier = Modifier.testTag("chip_hide_sold_out")
            )
        }
    }
}
