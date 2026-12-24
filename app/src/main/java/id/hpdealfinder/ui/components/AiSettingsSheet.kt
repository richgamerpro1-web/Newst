package id.hpdealfinder.ui.components

import id.hpdealfinder.ui.icons.MhIcons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.LocalModelOption
import id.hpdealfinder.data.ai.LocalModelStatus
import id.hpdealfinder.data.local.UserPrefs
import id.hpdealfinder.location.SavedLocation
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import id.hpdealfinder.ui.glasmio.GlasmioDiffusionSlider
import id.hpdealfinder.ui.glasmio.GlasmioGroupedSection
import id.hpdealfinder.ui.glasmio.GlasmioSectionDivider
import id.hpdealfinder.ui.glasmio.GlasmioSegmentedControl
import id.hpdealfinder.ui.glasmio.GlasmioSwitchRow
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.glasmio.glasmioGlassSurface
import id.hpdealfinder.ui.theme.AppThemeMode
import id.hpdealfinder.ui.theme.LocalMallHuntColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiSettingsSheet(
    currentPrefs: UserPrefs,
    modelStatus: LocalModelStatus,
    onDismiss: () -> Unit,
    onPreloadModel: (String) -> Unit,
    onOpenCodeExport: () -> Unit,
    onSaveSettings: (UserPrefs) -> Unit,
    onConfirmFirebaseNoBilling: (Boolean) -> Unit = {},
    onReenableProvider: (AiProviderId) -> Unit = {},
    onCheckFreeAiNow: () -> Unit = {},
    /** Buka kendali rekomendasi dan jenis notifikasi. */
    onOpenSmartFeed: () -> Unit = {},
    onGatewayChange: (Boolean) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalMallHuntColors.current
    val glassColors = GlasmioTheme.colors

    // Status pengunci AI gratis berubah di latar (sinkronisasi, cek katalog). Jangan sampai perubahan itu
    // mereset isian pengaturan yang sedang diedit: kunci remember memakai prefs TANPA status pengunci.
    // Begitu juga pilihan di sheet rekomendasi dan wilayah, yang langsung tersimpan sendiri.
    val editablePrefs = currentPrefs.copy(
        freeAiGuard = FreeAiGuardState(),
        smartFeed = SmartFeedPrefs(),
        notifications = NotificationPrefs(),
        location = SavedLocation()
    )

    var localModelId by remember(editablePrefs) { mutableStateOf(currentPrefs.localModelId) }
    var preferredProvider by remember(editablePrefs) { mutableStateOf(currentPrefs.preferredAiProvider) }
    var monitoredHandlesCsv by remember(editablePrefs) { mutableStateOf(currentPrefs.monitoredHandlesCsv) }
    var liveRefreshSeconds by remember(editablePrefs) { mutableIntStateOf(currentPrefs.liveRefreshSeconds) }
    var periodicSyncEnabled by remember(editablePrefs) { mutableStateOf(currentPrefs.periodicSyncEnabled) }
    var periodicIntervalHours by remember(editablePrefs) { mutableIntStateOf(currentPrefs.periodicIntervalHours) }
    var forYouSortMode by remember(editablePrefs) { mutableStateOf(currentPrefs.forYouSortMode) }
    var mallSortMode by remember(editablePrefs) { mutableStateOf(currentPrefs.mallSortMode) }
    var promoSortMode by remember(editablePrefs) { mutableStateOf(currentPrefs.promoSortMode) }
    var gratisanSortMode by remember(editablePrefs) { mutableStateOf(currentPrefs.gratisanSortMode) }
    var aiSortMode by remember(editablePrefs) { mutableStateOf(currentPrefs.aiSortMode) }

    // Glasmio Liquid Glass & DESIGN.md appearance controls
    var liquidGlassEnabled by remember(editablePrefs) { mutableStateOf(currentPrefs.liquidGlassEnabled) }
    var reduceTransparency by remember(editablePrefs) { mutableStateOf(currentPrefs.reduceTransparency) }
    var autoLiteMode by remember(editablePrefs) { mutableStateOf(currentPrefs.autoLiteMode) }
    var glassDiffusion by remember(editablePrefs) { mutableFloatStateOf(currentPrefs.glassDiffusion) }
    var themeMode by remember(editablePrefs) { mutableStateOf(currentPrefs.themeMode) }

    // Sumber Threads resmi & notifikasi
    var threadsApiToken by remember(editablePrefs) { mutableStateOf(currentPrefs.threadsApiToken) }
    var scraperBridgeUrl by remember(editablePrefs) { mutableStateOf(currentPrefs.scraperBridgeUrl) }
    var notifyNewPromos by remember(editablePrefs) { mutableStateOf(currentPrefs.notifyNewPromos) }
    var notifyExpiringSaved by remember(editablePrefs) { mutableStateOf(currentPrefs.notifyExpiringSaved) }

    BackHandler(onBack = onDismiss)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glassColors.groupedBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Pengaturan Glasmio, Urutan & AI",
                style = MaterialTheme.typography.titleLarge,
                color = glassColors.content
            )

            // 0. Glasmio Liquid Glass & Theme Appearance
            SectionHeader(
                icon = MhIcons.BlurOn,
                title = "Tampilan Liquid Glass (Glasmio)"
            )
            GlasmioGroupedSection(
                footer = "Efek refraksi AGSL aktif di Android 13+, RenderEffect blur di Android 12+, dan mode fallback otomatis untuk perangkat lama."
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tema Aplikasi",
                        style = MaterialTheme.typography.labelMedium,
                        color = glassColors.secondaryContent
                    )
                    GlasmioSegmentedControl(
                        items = AppThemeMode.entries,
                        selectedItem = themeMode,
                        onItemSelected = { themeMode = it },
                        labelProvider = { it.label },
                        itemTestTag = { "segment_theme_${it.name}" }
                    )
                }
                GlasmioSectionDivider()
                GlasmioSwitchRow(
                    title = "Liquid Glass Refraction",
                    subtitle = "Pembiasan tepi optik & kilau spekular di bar mengambang",
                    checked = liquidGlassEnabled,
                    onCheckedChange = { liquidGlassEnabled = it },
                    switchTag = "switch_liquid_glass"
                )
                GlasmioSectionDivider()
                GlasmioSwitchRow(
                    title = "Kurangi Transparansi",
                    subtitle = "Permukaan lebih solid untuk keterbacaan maksimal",
                    checked = reduceTransparency,
                    onCheckedChange = { reduceTransparency = it },
                    switchTag = "switch_reduce_transparency"
                )
                GlasmioSectionDivider()
                GlasmioSwitchRow(
                    title = "Mode Ringan Otomatis",
                    subtitle = "Matikan blur dan hiasan feed bila HP ini terukur tersendat",
                    checked = autoLiteMode,
                    onCheckedChange = { autoLiteMode = it },
                    switchTag = "switch_auto_lite"
                )
                GlasmioSectionDivider()
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlasmioDiffusionSlider(
                        value = glassDiffusion,
                        onValueChange = { glassDiffusion = it },
                        enabled = !reduceTransparency
                    )
                    // Live Glass Sample Pill
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .glasmioGlassSurface(
                                shape = CircleShape,
                                cornerRadiusHint = 21.dp,
                                blurRadius = 18.dp,
                                refractionStrength = if (liquidGlassEnabled) 8.dp else 0.dp,
                                elevationShadow = false
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = MhIcons.AutoAwesome,
                                contentDescription = null,
                                tint = glassColors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (reduceTransparency) "Pratinjau: Mode Solid"
                                else if (liquidGlassEnabled) "Pratinjau: Liquid Glass ${(glassDiffusion * 100).toInt()}%"
                                else "Pratinjau: Frosted Blur ${(glassDiffusion * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = glassColors.content
                            )
                        }
                    }
                }
            }

            // 1. Per-Category Ranking Setting (#1 Paling Baru vs Like & Komen Terbanyak)
            SectionHeader(
                icon = MhIcons.SwapHoriz,
                title = "1. Pengaturan Nomor 1 Tiap Kategori"
            )
            GlasmioGroupedSection(
                footer = "Pilih prioritas peringkat paling atas (No.1) secara terpisah untuk tiap tab kategori."
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategorySortRow(
                        categoryTitle = "For You, Berita & Belanja",
                        selected = forYouSortMode,
                        tagPrefix = "for_you",
                        onSelect = { forYouSortMode = it }
                    )
                    GlasmioSectionDivider()
                    CategorySortRow(
                        categoryTitle = "Kategori Mall",
                        selected = mallSortMode,
                        tagPrefix = "mall",
                        onSelect = { mallSortMode = it }
                    )
                    GlasmioSectionDivider()
                    CategorySortRow(
                        categoryTitle = "Kategori Promo",
                        selected = promoSortMode,
                        tagPrefix = "promo",
                        onSelect = { promoSortMode = it }
                    )
                    GlasmioSectionDivider()
                    CategorySortRow(
                        categoryTitle = "Kategori Gratisan",
                        selected = gratisanSortMode,
                        tagPrefix = "gratisan",
                        onSelect = { gratisanSortMode = it }
                    )
                    GlasmioSectionDivider()
                    CategorySortRow(
                        categoryTitle = "Kategori AI Terkini",
                        selected = aiSortMode,
                        tagPrefix = "ai",
                        onSelect = { aiSortMode = it }
                    )
                }
                GlasmioSectionDivider()
                SettingsLinkRow(
                    title = "Atur rekomendasi",
                    subtitle = "Kategori dan topik yang disukai, yang dibisukan, dan riwayat minat",
                    tag = "btn_open_smart_feed",
                    onClick = onOpenSmartFeed
                )
            }

            // 2. AI cloud GRATIS saja (pengunci biaya)
            SectionHeader(
                icon = MhIcons.ShieldCheck,
                title = "2. AI Cloud Gratis Saja"
            )
            FreeOnlyAiPanel(
                guard = currentPrefs.freeAiGuard,
                preferredProvider = preferredProvider,
                onSelectProvider = { preferredProvider = it },
                onConfirmFirebaseNoBilling = onConfirmFirebaseNoBilling,
                onReenableProvider = onReenableProvider,
                onCheckNow = onCheckFreeAiNow,
                onGatewayChange = onGatewayChange
            )

            // 3. Per-30s / Per-Minute / Per-Hour Live Auto-Refresh
            SectionHeader(
                icon = MhIcons.Schedule,
                title = "3. Live Update Per 30 Detik & Per Menit"
            )
            GlasmioGroupedSection {
                GlasmioSwitchRow(
                    title = "Aktifkan Auto-Update Realtime",
                    subtitle = "Otomatis menarik unggahan terbaru & memfilter duplikat yang persis sama",
                    checked = periodicSyncEnabled,
                    onCheckedChange = { periodicSyncEnabled = it },
                    switchTag = "switch_periodic_sync"
                )
                if (periodicSyncEnabled) {
                    GlasmioSectionDivider()
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Kecepatan refresh saat app terbuka:",
                            style = MaterialTheme.typography.labelMedium,
                            color = glassColors.secondaryContent
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60, 300, 900).forEach { secs ->
                                val label = if (secs < 60) "Tiap $secs detik" else "Tiap ${secs / 60} menit"
                                FilterChip(
                                    selected = liveRefreshSeconds == secs,
                                    onClick = { liveRefreshSeconds = secs },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("chip_live_${secs}s")
                                )
                            }
                        }
                        Text(
                            text = "Sinkronisasi latar belakang (WorkManager):",
                            style = MaterialTheme.typography.labelMedium,
                            color = glassColors.secondaryContent
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 6, 12, 24).forEach { hrs ->
                                FilterChip(
                                    selected = periodicIntervalHours == hrs,
                                    onClick = { periodicIntervalHours = hrs },
                                    label = { Text("Tiap $hrs jam") },
                                    modifier = Modifier.testTag("chip_interval_${hrs}h")
                                )
                            }
                        }
                    }
                }
            }

            // 4. Public Threads Accounts
            SectionHeader(
                icon = MhIcons.SettingsEthernet,
                title = "4. Daftar Akun Threads (Tanpa Batas)"
            )
            GlasmioGroupedSection {
                OutlinedTextField(
                    value = monitoredHandlesCsv,
                    onValueChange = { monitoredHandlesCsv = it },
                    label = { Text("Akun @Threads (pisahkan koma)") },
                    placeholder = { Text("katalogpromosi, uniqloindonesia, kotakasablanka") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .testTag("input_monitored_handles")
                )
            }

            // 4b. Sumber Threads resmi (opsional)
            SectionHeader(
                icon = MhIcons.VpnKey,
                title = "4b. Threads API Resmi & Scraper Bridge (Opsional)"
            )
            GlasmioGroupedSection(
                footer = "Token Threads API (izin threads_keyword_search) membuat pencarian jauh lebih stabil " +
                    "dibanding membaca halaman web. Token hanya disimpan di perangkat ini."
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = threadsApiToken,
                        onValueChange = { threadsApiToken = it.trim() },
                        label = { Text("Token Threads Graph API") },
                        placeholder = { Text("THAA...") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_threads_api_token")
                    )
                    OutlinedTextField(
                        value = scraperBridgeUrl,
                        onValueChange = { scraperBridgeUrl = it.trim() },
                        label = { Text("URL Scraper Bridge (https://)") },
                        placeholder = { Text("https://contoh.com/api/threads") },
                        singleLine = true,
                        isError = scraperBridgeUrl.isNotBlank() && !scraperBridgeUrl.startsWith("https://"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_scraper_bridge_url")
                    )
                }
            }

            // 4c. Notifikasi
            SectionHeader(
                icon = MhIcons.Notifications,
                title = "4c. Notifikasi"
            )
            GlasmioGroupedSection(
                footer = "Notifikasi promo baru dikirim setelah sinkronisasi latar belakang dan mengikuti wilayah yang tersimpan, tanpa GPS. " +
                    "Pengingat dikirim H-1 dan hari terakhir untuk promo tersimpan yang tanggal berakhirnya diketahui."
            ) {
                GlasmioSwitchRow(
                    title = "Promo baru",
                    subtitle = "Kabari saat ada promo Mall, Promo, atau Gratisan baru",
                    checked = notifyNewPromos,
                    onCheckedChange = { notifyNewPromos = it },
                    switchTag = "switch_notify_new"
                )
                GlasmioSectionDivider()
                SettingsLinkRow(
                    title = "Jenis promo, jam tenang, dan batas per hari",
                    subtitle = "Pilih yang ingin dikabarkan",
                    tag = "btn_open_notify_prefs",
                    onClick = onOpenSmartFeed
                )
                GlasmioSectionDivider()
                GlasmioSwitchRow(
                    title = "Pengingat promo tersimpan",
                    subtitle = "Ingatkan sebelum promo tersimpan berakhir",
                    checked = notifyExpiringSaved,
                    onCheckedChange = { notifyExpiringSaved = it },
                    switchTag = "switch_notify_expiring"
                )
            }

            // 5. Local Transformers.js Browser Engine
            SectionHeader(
                icon = MhIcons.Memory,
                title = "5. Model Klasifikasi Lokal (Transformers.js)"
            )
            GlasmioGroupedSection {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocalModelOption.entries.forEach { option ->
                        val selected = localModelId == option.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) glassColors.accent else semantic.cardBorder
                            ),
                            color = if (selected) glassColors.accent.copy(alpha = 0.10f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { localModelId = option.id }
                                .testTag("radio_model_${option.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { localModelId = option.id }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glassColors.content
                                    )
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glassColors.secondaryContent
                                    )
                                }
                            }
                        }
                    }

                    when (modelStatus) {
                        is LocalModelStatus.Downloading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Mengunduh ${modelStatus.fileName} (${modelStatus.percent}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glassColors.accent
                                )
                                LinearProgressIndicator(
                                    progress = { (modelStatus.percent.coerceIn(0, 100)) / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        is LocalModelStatus.Processing -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is LocalModelStatus.Ready -> {
                            Text(
                                text = "Status: Model lokal siap (${modelStatus.modelId.substringAfterLast('/')})",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.freeText
                            )
                        }
                        is LocalModelStatus.Error -> {
                            Text(
                                text = "Model lokal akan diunduh ulang otomatis saat online.",
                                style = MaterialTheme.typography.bodySmall,
                                color = glassColors.secondaryContent
                            )
                        }
                        LocalModelStatus.Idle -> Unit
                    }

                    OutlinedButton(
                        onClick = { onPreloadModel(localModelId) },
                        enabled = modelStatus !is LocalModelStatus.Downloading && modelStatus !is LocalModelStatus.Processing,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_preload_model")
                    ) {
                        Icon(
                            imageVector = MhIcons.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Unduh / Siapkan Model Lokal")
                    }
                }
            }

            // 6. Export / Copy Full Project Source Code
            SectionHeader(
                icon = MhIcons.Code,
                title = "6. Salin / Simpan PDF Semua Kode"
            )
            GlasmioGroupedSection(
                footer = "Salin semua kode proyek ke clipboard, simpan sebagai file .txt, atau cetak ke PDF."
            ) {
                OutlinedButton(
                    onClick = onOpenCodeExport,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .height(48.dp)
                        .testTag("btn_settings_open_code_export")
                ) {
                    Icon(
                        imageVector = MhIcons.Code,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Buka Salin / Ekspor Semua Kode")
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onSaveSettings(
                        currentPrefs.copy(
                            localModelId = localModelId,
                            preferredAiProvider = preferredProvider,
                            monitoredHandlesCsv = monitoredHandlesCsv.trim(),
                            liveRefreshSeconds = liveRefreshSeconds,
                            periodicSyncEnabled = periodicSyncEnabled,
                            periodicIntervalHours = periodicIntervalHours,
                            forYouSortMode = forYouSortMode,
                            mallSortMode = mallSortMode,
                            promoSortMode = promoSortMode,
                            gratisanSortMode = gratisanSortMode,
                            aiSortMode = aiSortMode,
                            liquidGlassEnabled = liquidGlassEnabled,
                            reduceTransparency = reduceTransparency,
                            autoLiteMode = autoLiteMode,
                            glassDiffusion = glassDiffusion,
                            themeMode = themeMode,
                            threadsApiToken = threadsApiToken.trim(),
                            scraperBridgeUrl = scraperBridgeUrl.trim(),
                            notifyNewPromos = notifyNewPromos,
                            notifyExpiringSaved = notifyExpiringSaved
                        )
                    )
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_save_settings")
            ) {
                Text("Simpan Pengaturan")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySortRow(
    categoryTitle: String,
    selected: SortMode,
    tagPrefix: String,
    onSelect: (SortMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = categoryTitle,
            style = MaterialTheme.typography.labelMedium,
            color = GlasmioTheme.colors.content
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SortMode.entries.forEach { mode ->
                FilterChip(
                    selected = selected == mode,
                    onClick = { onSelect(mode) },
                    label = { Text(mode.shortLabel) },
                    modifier = Modifier.testTag("chip_sort_${tagPrefix}_${mode.name}")
                )
            }
        }
    }
}

@Composable
private fun SettingsLinkRow(title: String, subtitle: String, tag: String, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.content)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryContent)
        }
        Icon(MhIcons.ExpandMore, contentDescription = null, tint = colors.secondaryContent, modifier = Modifier.size(20.dp).rotate(-90f))
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = GlasmioTheme.colors.accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = GlasmioTheme.colors.content
        )
    }
}
