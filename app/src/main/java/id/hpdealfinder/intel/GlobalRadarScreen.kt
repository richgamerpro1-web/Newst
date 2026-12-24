package id.hpdealfinder.intel

import id.hpdealfinder.ui.animation.liquid.LiquidSwipeTransition
import id.hpdealfinder.ui.icons.MhIcons

import androidx.activity.compose.BackHandler
import id.hpdealfinder.ui.pixel.PixelSprite
import id.hpdealfinder.ui.pixel.intelCategorySprite
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.hpdealfinder.data.MallHuntConstants
import kotlin.math.roundToInt

/** Layar penuh Radar Global: berita, dashboard, sumber, dan pengaturan hemat sumber daya. */
@Composable
fun GlobalRadarScreen(onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            GlobalRadarContent(onClose = onClose)
        }
    }
}

@Composable
private fun GlobalRadarContent(onClose: () -> Unit, vm: IntelViewModel = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val isSyncing by vm.isSyncing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    BackHandler(onBack = onClose)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("intel_close")) {
                    Icon(MhIcons.ArrowBack, contentDescription = "Kembali")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Radar Global", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "AI · Linux · GitHub · Keamanan · Teknologi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = vm::refreshNow, enabled = !isSyncing, modifier = Modifier.testTag("intel_refresh")) {
                    Icon(MhIcons.Refresh, contentDescription = "Sinkronkan sekarang")
                }
            }
            if (isSyncing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            TabRow(selectedTabIndex = tab) {
                listOf("Berita", "Dashboard", "Sumber", "Pengaturan").forEachIndexed { index, label ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
                }
            }
            when (tab) {
                0 -> NewsTab(vm)
                1 -> DashboardTab(vm)
                2 -> SourcesTab(vm)
                else -> SettingsTab(vm)
            }
        }
        message?.let { text ->
            LaunchedEffect(text) {
                kotlinx.coroutines.delay(3_500)
                vm.clearMessage()
            }
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) { Text(text) }
        }
    }
}

// ============================================================================ Berita

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewsTab(vm: IntelViewModel) {
    val filters by vm.filters.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val counts by vm.counts.collectAsStateWithLifecycle()
    val showTranslated by vm.showTranslated.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val selectedEventId by vm.selectedEventId.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val now = remember(events) { System.currentTimeMillis() }

    // Muat lebih banyak otomatis saat mendekati akhir daftar (tanpa batas 10 berita).
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 5
        }
    }
    LaunchedEffect(nearEnd, events.size) {
        if (nearEnd && events.size >= filters.limit) vm.loadMore()
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "filters") {
            Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = filters.query,
                    onValueChange = vm::setQuery,
                    placeholder = { Text("Cari judul atau sumber…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .testTag("intel_search")
                )
                ChipRow(DateWindow.entries, filters.window, { it.label }) { vm.setWindow(it) }
                ChipRow(listOf<IntelCategory?>(null) + IntelCategory.entries, filters.category, { it?.label ?: "Semua topik" }) {
                    vm.setCategory(it)
                }
                ChipRow(listOf<Reliability?>(null) + Reliability.entries, filters.reliability, { it?.label ?: "Semua sumber" }) {
                    vm.setReliability(it)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = if (filters.window == DateWindow.SAVED) {
                            "${events.size} berita tersimpan"
                        } else {
                            "${counts.first} peristiwa unik · ${counts.second} artikel dari semua sumber"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = vm::toggleTranslated) {
                        Icon(MhIcons.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showTranslated) "Indonesia" else "Bahasa asli")
                    }
                }
                HorizontalDivider()
            }
        }
        if (events.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = "Belum ada berita untuk filter ini. Tekan tombol segarkan di kanan atas; " +
                        "sumber baru diverifikasi saat sinkronisasi pertama.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
        items(events, key = { it.eventId + it.articleId }) { row ->
            EventCard(
                row = row,
                showTranslated = showTranslated,
                loadImages = settings.effectiveLoadImages,
                settings = settings,
                now = now,
                onClick = { vm.openEvent(row.eventId) }
            )
            HorizontalDivider()
        }
    }

    if (selectedEventId != null) {
        EventDetailSheet(vm = vm, showTranslated = showTranslated, events = events, settings = settings, onDismiss = vm::closeEvent)
    }
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        items(options.size) { index ->
            val option = options[index]
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
    }
}

@Composable
private fun ReliabilityBadge(reliability: String) {
    val r = Reliability.fromName(reliability)
    val color = when (r) {
        Reliability.OFFICIAL -> Color(0xFF1B7F3B)
        Reliability.MEDIA -> MaterialTheme.colorScheme.primary
        Reliability.COMMUNITY -> Color(0xFFB26A00)
    }
    Text(
        text = r.label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .padding(horizontal = 2.dp)
    )
}

@Composable
private fun EventCard(
    row: EventRow,
    showTranslated: Boolean,
    loadImages: Boolean,
    settings: IntelSettings,
    now: Long,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val title = if (showTranslated && !row.titleId.isNullOrBlank()) row.titleId else row.titleOriginal
    val summary = if (showTranslated && !row.summaryId.isNullOrBlank()) row.summaryId else row.summaryOriginal
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Buka detail peristiwa", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelSprite(
                    spec = intelCategorySprite(IntelCategory.fromName(row.category).name),
                    playing = false,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = IntelCategory.fromName(row.category).label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                ReliabilityBadge(row.reliability)
                if (row.sourceCount > 1) {
                    Text(
                        text = "${row.sourceCount} sumber",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (row.isBookmarked) {
                    Icon(MhIcons.BookmarkFilled, contentDescription = "Tersimpan", modifier = Modifier.size(14.dp))
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (summary.isNotBlank()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = buildString {
                    append(row.sourceName).append(" · ")
                    append(MallHuntConstants.formatRelativeTimeWib(row.publishedMillis, now))
                    if (!row.hasRealDate) append(" (tanpa tanggal terbit)")
                    if (showTranslated && row.titleId == null && row.language != null && row.language != "id") {
                        append(" · belum diterjemahkan")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (loadImages && !row.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = row.imageUrl,
                contentDescription = null,
                imageLoader = IntelImages.loader(context, settings),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventDetailSheet(
    vm: IntelViewModel,
    showTranslated: Boolean,
    events: List<EventRow>,
    settings: IntelSettings,
    onDismiss: () -> Unit
) {
    val translating by vm.translatingEvent.collectAsStateWithLifecycle()
    val eventId by vm.selectedEventId.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val index = events.indexOfFirst { it.eventId == eventId }
    val current = events.getOrNull(index)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        if (current == null) {
            // Peristiwa tidak ada di daftar yang sedang difilter: tampilkan tanpa navigasi geser.
            eventId?.let { EventPage(vm, it, null, showTranslated, translating, settings) }
        } else {
            // Geser kiri/kanan untuk pindah ke berita berikut/sebelumnya dengan gelombang cair.
            LiquidSwipeTransition(
                current = current,
                previous = events.getOrNull(index - 1),
                next = events.getOrNull(index + 1),
                pageKey = { it.eventId },
                onCommit = { vm.openEvent(it.eventId) },
                pageBackground = MaterialTheme.colorScheme.surfaceContainerLow,
                waveTint = MaterialTheme.colorScheme.primary,
                nextLabel = "Berita berikutnya",
                previousLabel = "Berita sebelumnya",
                // Tinggi tetap: lembarnya tidak melompat saat berita berikutnya lebih pendek atau lebih panjang.
                modifier = Modifier.fillMaxSize()
            ) { row ->
                EventPage(vm, row.eventId, row, showTranslated, translating && row.eventId == eventId, settings)
            }
        }
    }
}

@Composable
private fun EventPage(
    vm: IntelViewModel,
    eventId: String,
    row: EventRow?,
    showTranslated: Boolean,
    translating: Boolean,
    settings: IntelSettings
) {
    val articles by remember(eventId) { vm.articlesFor(eventId) }.collectAsStateWithLifecycle(emptyList())
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val now = remember(articles) { System.currentTimeMillis() }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (row != null) {
                    if (settings.effectiveLoadImages && !row.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = row.imageUrl,
                            contentDescription = null,
                            imageLoader = IntelImages.loader(context, settings),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    Text(
                        IntelCategory.fromName(row.category).label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (showTranslated && !row.titleId.isNullOrBlank()) row.titleId else row.titleOriginal,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        row.sourceName + " · " + MallHuntConstants.formatRelativeTimeWib(row.publishedMillis, now),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Dilaporkan ${articles.size} sumber",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Urut dari laporan pertama. Laporan komunitas ditandai terpisah dari sumber resmi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (translating) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { vm.retranslate(eventId) }, enabled = !translating) {
                    Icon(MhIcons.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Terjemahkan ulang")
                }
            }
        }
            items(articles, key = { it.id }) { article ->
                val title = if (showTranslated && !article.titleId.isNullOrBlank()) article.titleId else article.titleOriginal
                val summary = if (showTranslated && !article.summaryId.isNullOrBlank()) article.summaryId else article.summaryOriginal
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(article.sourceName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    ReliabilityBadge(article.reliability)
                                }
                                Text(
                                    MallHuntConstants.formatRelativeTimeWib(article.publishedMillis, now) +
                                        (article.language?.let { " · bahasa: $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { vm.toggleBookmark(article.id, article.isBookmarked) }) {
                                Icon(
                                    if (article.isBookmarked) MhIcons.BookmarkFilled else MhIcons.Bookmark,
                                    contentDescription = if (article.isBookmarked) "Hapus dari tersimpan" else "Simpan"
                                )
                            }
                            IconButton(onClick = { runCatching { uriHandler.openUri(article.url) } }) {
                                Icon(MhIcons.OpenInNew, contentDescription = "Buka sumber asli")
                            }
                        }
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (summary.isNotBlank()) {
                            Text(summary, style = MaterialTheme.typography.bodySmall)
                        }
                        if (showTranslated && !article.titleId.isNullOrBlank()) {
                            Text(
                                "Judul asli: ${article.titleOriginal}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            article.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
    }
}

// ============================================================================ Dashboard

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardTab(vm: IntelViewModel) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val now = remember(logs) { System.currentTimeMillis() }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "stats") {
            val s = stats
            if (s == null) {
                Text("Memuat statistik…")
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Total artikel", s.totalArticles.toString())
                    StatTile("Baru hari ini", s.newToday.toString())
                    StatTile("Peristiwa unik hari ini", s.eventsToday.toString())
                    StatTile("Sumber aktif", s.activeSources.toString())
                    StatTile("Sumber gagal", s.failedSources.toString())
                    StatTile("Butuh kredensial", s.credentialSources.toString())
                    StatTile("Laporan digabung", s.mergedReports.toString())
                    StatTile("Duplikat URL (log 7 hr)", s.duplicateUrls.toString())
                    StatTile("Diterjemahkan", s.translated.toString())
                    StatTile("Update GitHub", s.githubUpdates.toString())
                    StatTile("Error hari ini", s.errorsToday.toString())
                    StatTile(
                        "Sinkron sukses terakhir",
                        s.lastSuccessMillis?.let { MallHuntConstants.formatRelativeTimeWib(it, now) } ?: "Belum pernah"
                    )
                }
            }
        }
        item(key = "logs_header") {
            Text("Log sinkronisasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (logs.isEmpty()) {
            item(key = "logs_empty") { Text("Belum ada log. Tekan segarkan untuk sinkron pertama.") }
        }
        items(logs, key = { it.id }) { log ->
            Column {
                Text(
                    "${log.sourceName} · ${outcomeLabel(log.outcome)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (log.outcome == SyncOutcome.ERROR.name) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    buildString {
                        append(MallHuntConstants.formatRelativeTimeWib(log.startedMillis, now))
                        append(" · ").append(log.trigger.lowercase())
                        append(" · ").append(log.finishedMillis - log.startedMillis).append(" ms")
                        append(" · baru ").append(log.newCount).append(", diperbarui ").append(log.updatedCount)
                        append(", duplikat ").append(log.duplicateCount)
                        log.message?.let { append(" · ").append(it) }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun outcomeLabel(outcome: String): String = when (outcome) {
    SyncOutcome.OK.name -> "berhasil"
    SyncOutcome.NOT_MODIFIED.name -> "tidak berubah (304)"
    SyncOutcome.ERROR.name -> "gagal"
    SyncOutcome.SKIPPED_ROBOTS.name -> "dilewati (robots.txt)"
    SyncOutcome.NEEDS_CREDENTIAL.name -> "butuh kredensial"
    else -> outcome
}

@Composable
private fun StatTile(label: String, value: String) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ============================================================================ Sumber

@Composable
private fun SourcesTab(vm: IntelViewModel) {
    val sources by vm.sources.collectAsStateWithLifecycle()
    val testing by vm.testingSourceId.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    val now = remember(sources) { System.currentTimeMillis() }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "add") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    "${sources.count { it.enabled }} aktif dari ${sources.size} sumber",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { showAdd = true }, modifier = Modifier.testTag("intel_add_source")) {
                    Icon(MhIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
            HorizontalDivider()
        }
        items(sources, key = { it.id }) { source ->
            SourceRow(
                source = source,
                now = now,
                isTesting = testing == source.id,
                onToggle = { vm.setSourceEnabled(source, it) },
                onTest = { vm.testSource(source.id) },
                onCycleInterval = { vm.cycleSourceInterval(source) },
                onDelete = { vm.deleteSource(source) }
            )
            HorizontalDivider()
        }
    }

    if (showAdd) {
        AddSourceDialog(
            onDismiss = { showAdd = false },
            onAdd = { name, url, type, category, reliability ->
                val error = vm.addSource(name, url, type, category, reliability)
                if (error == null) showAdd = false
                error
            }
        )
    }
}

@Composable
private fun SourceRow(
    source: IntelSource,
    now: Long,
    isTesting: Boolean,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onCycleInterval: () -> Unit,
    onDelete: () -> Unit
) {
    val status = SourceStatus.fromName(source.status)
    val statusColor = when (status) {
        SourceStatus.VERIFIED -> Color(0xFF1B7F3B)
        SourceStatus.FAILED -> MaterialTheme.colorScheme.error
        SourceStatus.NEEDS_CREDENTIAL -> Color(0xFFB26A00)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(source.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "${SourceType.fromName(source.type).label} · ${IntelCategory.fromName(source.category).label} · " +
                        Reliability.fromName(source.reliability).label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = source.enabled, onCheckedChange = onToggle)
        }
        Text(
            buildString {
                append(status.label)
                append(" · ").append(source.totalCollected).append(" artikel")
                if (source.lastSuccessMillis > 0) {
                    append(" · sukses ").append(MallHuntConstants.formatRelativeTimeWib(source.lastSuccessMillis, now))
                }
            },
            style = MaterialTheme.typography.labelSmall,
            color = statusColor
        )
        source.lastError?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onTest, enabled = !isTesting) { Text(if (isTesting) "Mengetes…" else "Tes") }
            TextButton(onClick = onCycleInterval) { Text("Tiap ${formatInterval(source.intervalMinutes)}") }
            if (!source.isBuiltIn) {
                IconButton(onClick = onDelete) {
                    Icon(MhIcons.DeleteOutline, contentDescription = "Hapus sumber")
                }
            }
        }
    }
}

private fun formatInterval(minutes: Int): String = if (minutes < 60) "$minutes mnt" else "${minutes / 60} jam"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddSourceDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, SourceType, IntelCategory, Reliability) -> String?
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(SourceType.RSS) }
    var category by remember { mutableStateOf(IntelCategory.TECH) }
    var reliability by remember { mutableStateOf(Reliability.MEDIA) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah sumber") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(SourceType.RSS, SourceType.GITHUB_RELEASES, SourceType.REDDIT).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") }, singleLine = true)
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = {
                        Text(
                            when (type) {
                                SourceType.GITHUB_RELEASES -> "Repo (pemilik/nama)"
                                SourceType.REDDIT -> "Subreddit (tanpa r/)"
                                else -> "URL feed RSS/Atom (https://)"
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                Text("Topik", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IntelCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                Text("Keandalan", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Reliability.entries.forEach { r ->
                        FilterChip(selected = reliability == r, onClick = { reliability = r }, label = { Text(r.label) })
                    }
                }
                Text(
                    "Sumber baru langsung dites. Jika gagal, statusnya \"Gagal\" dan tidak dipakai sampai berhasil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium) }
            }
        },
        confirmButton = {
            Button(onClick = { error = onAdd(name, url, type, category, reliability) }) { Text("Tambah & tes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

// ============================================================================ Pengaturan

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsTab(vm: IntelViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var githubToken by remember(s.githubToken) { mutableStateOf(s.githubToken) }
    var redditClientId by remember(s.redditClientId) { mutableStateOf(s.redditClientId) }
    var interval by remember(s.intervalHours) { mutableFloatStateOf(s.intervalHours.toFloat()) }
    var cacheMb by remember(s.maxCacheMb) { mutableFloatStateOf(s.maxCacheMb.toFloat()) }
    var retention by remember(s.retentionDays) { mutableFloatStateOf(s.retentionDays.toFloat()) }
    var threshold by remember(s.dedupThreshold) { mutableFloatStateOf(s.dedupThreshold) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SectionTitle("Sinkronisasi")
        SettingSwitch("Sinkron saat aplikasi dibuka", "Hanya sumber yang sudah jatuh tempo", s.autoSyncOnOpen) { v ->
            vm.updateSettings { it.copy(autoSyncOnOpen = v) }
        }
        SettingSwitch("Sinkron latar belakang", "Lewat WorkManager, menghormati mode Doze", s.backgroundSync) { v ->
            vm.updateSettings { it.copy(backgroundSync = v) }
        }
        SettingSwitch("Hanya lewat Wi-Fi", "Tidak memakai kuota seluler untuk sinkronisasi", s.wifiOnly) { v ->
            vm.updateSettings { it.copy(wifiOnly = v) }
        }
        Text("Frekuensi latar belakang: tiap ${interval.roundToInt()} jam", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = interval,
            onValueChange = { interval = it },
            valueRange = 1f..24f,
            steps = 22,
            onValueChangeFinished = { vm.updateSettings { it.copy(intervalHours = interval.roundToInt()) } }
        )

        SectionTitle("Hemat data & penyimpanan")
        SettingSwitch("Mode hemat data", "Tanpa gambar, model terjemahan hanya via Wi-Fi, sinkron min. tiap 6 jam", s.dataSaver) { v ->
            vm.updateSettings { it.copy(dataSaver = v) }
        }
        SettingSwitch("Tampilkan gambar", "Gambar diunduh hanya saat terlihat", s.loadImages) { v ->
            vm.updateSettings { it.copy(loadImages = v) }
        }
        Text("Batas cache: ${cacheMb.roundToInt()} MB (≈${s.copy(maxCacheMb = cacheMb.roundToInt()).maxArticles} artikel)", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = cacheMb,
            onValueChange = { cacheMb = it },
            valueRange = 20f..500f,
            onValueChangeFinished = { vm.updateSettings { it.copy(maxCacheMb = cacheMb.roundToInt()) } }
        )
        Text("Simpan berita selama ${retention.roundToInt()} hari", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = retention,
            onValueChange = { retention = it },
            valueRange = 3f..60f,
            onValueChangeFinished = { vm.updateSettings { it.copy(retentionDays = retention.roundToInt()) } }
        )
        SettingSwitch("Bersihkan otomatis", "Hapus berita lama setelah sinkron (bookmark aman)", s.autoCleanup) { v ->
            vm.updateSettings { it.copy(autoCleanup = v) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::clearTemporaryCache) { Text("Bersihkan cache sementara") }
            OutlinedButton(onClick = vm::cleanupNow) { Text("Hapus berita lama") }
        }

        SectionTitle("Terjemahan ke Bahasa Indonesia")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TranslationMode.entries.forEach { mode ->
                FilterChip(
                    selected = s.translationMode == mode,
                    onClick = { vm.updateSettings { it.copy(translationMode = mode) } },
                    label = { Text(mode.label) }
                )
            }
        }
        Text(s.translationMode.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingSwitch(
            "Unduh model bahasa hanya via Wi-Fi",
            "Terjemahan berjalan di HP (Google ML Kit, gratis & offline). Tiap bahasa ±30 MB, diunduh sekali.",
            s.modelDownloadWifiOnly
        ) { v -> vm.updateSettings { it.copy(modelDownloadWifiOnly = v) } }

        SectionTitle("Deteksi duplikat")
        Text("Kemiripan judul minimal: ${(threshold * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = threshold,
            onValueChange = { threshold = it },
            valueRange = 0.4f..0.9f,
            onValueChangeFinished = { vm.updateSettings { it.copy(dedupThreshold = threshold) } }
        )
        Text(
            "Makin tinggi, makin jarang berita digabung. CVE, rilis repo@versi, dan URL yang sama selalu digabung.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionTitle("Kredensial (opsional, tidak wajib)")
        Text(
            "Semua sumber berjalan otomatis tanpa token. Rilis GitHub diambil dari feed publik resmi " +
                "yang tidak memakai kuota. Isi di bawah hanya jika Anda punya sendiri.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = githubToken,
            onValueChange = { githubToken = it.trim() },
            label = { Text("Token GitHub (opsional)") },
            supportingText = { Text("Tidak diperlukan. Hanya menambah kuota untuk repo baru & advisori keamanan.") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = redditClientId,
            onValueChange = { redditClientId = it.trim() },
            label = { Text("Client ID Reddit (installed app)") },
            supportingText = {
                Text(
                    "Reddit hanya bisa diakses lewat Data API resmi dengan Client ID yang disetujui Reddit. " +
                        "Tanpa ini sumber Reddit otomatis nonaktif; setelah diisi, otomatis menyala."
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { vm.updateSettings { it.copy(githubToken = githubToken, redditClientId = redditClientId) } },
            modifier = Modifier.testTag("intel_save_credentials")
        ) { Text("Simpan kredensial") }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
    )
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = title) { onChange(!checked) }
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
