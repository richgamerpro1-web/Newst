package id.hpdealfinder.ui.location

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.location.LocationDetection
import id.hpdealfinder.location.LocationMode
import id.hpdealfinder.location.RegionCatalog
import id.hpdealfinder.location.RegionOrigin
import id.hpdealfinder.location.SavedLocation
import id.hpdealfinder.smartfeed.LocationRadius
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import id.hpdealfinder.ui.glasmio.GlasmioGroupedSection
import id.hpdealfinder.ui.glasmio.GlasmioSectionDivider
import id.hpdealfinder.ui.glasmio.GlasmioSwitchRow
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.icons.MhIcons

/** Ikon yang membedakan deteksi sekarang, lokasi terakhir, dan pilihan sendiri. */
internal val RegionOrigin.icon: ImageVector
    get() = when (this) {
        RegionOrigin.NONE -> MhIcons.Public
        RegionOrigin.CURRENT -> MhIcons.LocationOnFilled
        RegionOrigin.LAST_KNOWN -> MhIcons.Schedule
        RegionOrigin.MANUAL -> MhIcons.LocationOn
    }

/** Teks pendek untuk tombol di header. */
internal fun ActiveRegion.shortLabel(): String = when (origin) {
    RegionOrigin.NONE -> "Pilih wilayah"
    RegionOrigin.LAST_KNOWN -> "$name · terakhir"
    RegionOrigin.CURRENT, RegionOrigin.MANUAL -> name
}

/** Yang bisa dilakukan dari sheet lokasi. */
internal class LocationActions(
    val onUseAutomatic: () -> Unit = {},
    val onUseLastKnown: () -> Unit = {},
    val onSelectRegion: (String) -> Unit = {},
    val onClear: () -> Unit = {},
    val onUpdatePrefs: ((SmartFeedPrefs) -> SmartFeedPrefs) -> Unit = {}
)

private val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocationSheet(
    regions: RegionCatalog,
    saved: SavedLocation,
    active: ActiveRegion,
    prefs: SmartFeedPrefs,
    detection: LocationDetection,
    hasPermission: () -> Boolean,
    actions: LocationActions,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlasmioTheme.colors.groupedBackground
    ) {
        LocationSheetBody(regions, saved, active, prefs, detection, hasPermission, actions)
    }
}

@Composable
internal fun LocationSheetBody(
    regions: RegionCatalog,
    saved: SavedLocation,
    active: ActiveRegion,
    prefs: SmartFeedPrefs,
    detection: LocationDetection,
    hasPermission: () -> Boolean,
    actions: LocationActions,
    nowMillis: Long = System.currentTimeMillis()
) {
    val colors = GlasmioTheme.colors
    val context = LocalContext.current
    var explaining by rememberSaveable { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        explaining = false
        // Dibaca dari sistem, bukan dari hasilnya: pengguna boleh memberi izin "perkiraan" saja.
        if (hasPermission()) {
            denied = false
            actions.onUseAutomatic()
        } else {
            denied = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 30.dp)
            .testTag("location_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Wilayah",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.content
        )
        ActiveRegionCard(active, nowMillis)

        GlasmioGroupedSection(
            title = "Cara menentukan wilayah",
            footer = "Yang disimpan di HP hanya nama wilayah dan waktunya, bukan koordinat. Newst tidak pernah membaca lokasi saat ditutup."
        ) {
            ModeRow(
                title = LocationMode.AUTO.label,
                subtitle = "Baca lokasi HP sekali setiap Newst dibuka, lalu GPS dimatikan lagi.",
                selected = saved.mode == LocationMode.AUTO,
                tag = "location_mode_auto",
                onClick = {
                    denied = false
                    if (hasPermission()) actions.onUseAutomatic() else explaining = true
                }
            )
            DetectionStatus(detection, saved.mode, onRetry = { if (hasPermission()) actions.onUseAutomatic() else explaining = true })
            if (explaining) {
                PermissionExplanation(
                    onContinue = { askPermission.launch(LOCATION_PERMISSIONS) },
                    onCancel = { explaining = false }
                )
            }
            if (denied) PermissionDenied(context)
            GlasmioSectionDivider()
            val hasLastKnown = regions[saved.detectedRegionId] != null
            ModeRow(
                title = LocationMode.LAST_KNOWN.label,
                subtitle = if (hasLastKnown) {
                    "${regions.nameOf(saved.detectedRegionId)}. Tidak membaca lokasi baru."
                } else {
                    "Belum ada. Muncul setelah lokasi otomatis pernah berhasil."
                },
                selected = saved.mode == LocationMode.LAST_KNOWN,
                enabled = hasLastKnown,
                tag = "location_mode_last",
                onClick = actions.onUseLastKnown
            )
            GlasmioSectionDivider()
            ModeRow(
                title = LocationMode.OFF.label,
                subtitle = "Tidak memakai wilayah sama sekali.",
                selected = saved.mode == LocationMode.OFF,
                tag = "location_mode_off",
                onClick = actions.onClear
            )
        }

        Text(
            text = "${LocationMode.MANUAL.label} (tanpa GPS)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.content
        )
        regions.file.groups.forEach { group ->
            RegionChips(
                title = group.name,
                ids = regions.inGroup(group.id).map { it.id },
                regions = regions,
                isSelected = { saved.mode == LocationMode.MANUAL && saved.manualRegionId == it },
                tagPrefix = "region",
                onClick = actions.onSelectRegion
            )
        }

        if (active.isSet) {
            RadiusSection(active, prefs, actions)
            FollowedRegions(regions, active, prefs, actions)
        }
    }
}

@Composable
private fun ActiveRegionCard(active: ActiveRegion, nowMillis: Long) {
    val colors = GlasmioTheme.colors
    GlasmioGroupedSection {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Icon(active.origin.icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = listOfNotNull(active.name, active.district?.let { "Kec. $it" }).joinToString(" · "),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.content,
                    modifier = Modifier.testTag("active_region_name")
                )
                Text(
                    text = active.describe(nowMillis) + if (active.approximate) ". Perkiraan, karena lokasi HP kurang akurat." else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryContent,
                    modifier = Modifier.testTag("active_region_origin")
                )
            }
        }
    }
}

@Composable
private fun ModeRow(title: String, subtitle: String, selected: Boolean, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(tag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) colors.content else colors.secondaryContent
            )
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryContent)
        }
        if (selected) Icon(MhIcons.CheckCircleFilled, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun DetectionStatus(detection: LocationDetection, mode: LocationMode, onRetry: () -> Unit) {
    if (mode != LocationMode.AUTO) return
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, bottom = 8.dp)
            .testTag("location_detection")
    ) {
        if (detection is LocationDetection.Detecting) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        Text(
            text = when (detection) {
                LocationDetection.Detecting -> "Membaca lokasi, paling lama 20 detik."
                is LocationDetection.Failed -> detection.message
                is LocationDetection.Found, LocationDetection.Idle -> "GPS sudah dimatikan."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (detection is LocationDetection.Failed) MaterialTheme.colorScheme.error else colors.secondaryContent,
            modifier = Modifier.weight(1f)
        )
        if (detection !is LocationDetection.Detecting) {
            TextButton(onClick = onRetry, modifier = Modifier.testTag("btn_detect_again")) { Text("Deteksi ulang") }
        }
    }
}

/** Ditampilkan sebelum dialog izin Android, supaya pengguna tahu persis untuk apa izinnya. */
@Composable
private fun PermissionExplanation(onContinue: () -> Unit, onCancel: () -> Unit) {
    val colors = GlasmioTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("location_permission_explanation")
    ) {
        Text(
            text = "Android akan menanyakan izin lokasi. Newst memakainya hanya selama terbuka, untuk mengetahui kota dan kecamatanmu. " +
                "Pilihan \"Perkiraan\" sudah cukup. Koordinatnya tidak disimpan dan tidak dikirim ke mana pun.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.content
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onContinue, shape = CircleShape, modifier = Modifier.testTag("btn_permission_continue")) { Text("Lanjutkan") }
            TextButton(onClick = onCancel) { Text("Nanti saja") }
        }
    }
}

@Composable
private fun PermissionDenied(context: Context) {
    // Setelah ditolak permanen, Android tidak menampilkan dialognya lagi; satu-satunya jalan lewat pengaturan.
    val canAskAgain = context.findActivity()?.let { activity ->
        LOCATION_PERMISSIONS.any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
    } ?: false
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("location_permission_denied")
    ) {
        Text(
            text = "Izin lokasi tidak diberikan. Tidak apa-apa, pilih wilayahmu di bawah.",
            style = MaterialTheme.typography.bodyMedium,
            color = GlasmioTheme.colors.content
        )
        if (!canAskAgain) {
            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
                shape = CircleShape
            ) { Text("Buka pengaturan aplikasi") }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegionChips(
    title: String,
    ids: List<String>,
    regions: RegionCatalog,
    isSelected: (String) -> Boolean,
    tagPrefix: String,
    onClick: (String) -> Unit
) {
    if (ids.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (title.isNotEmpty()) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = GlasmioTheme.colors.secondaryContent)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ids.forEach { id -> SheetChip(regions.nameOf(id), isSelected(id), "${tagPrefix}_$id") { onClick(id) } }
        }
    }
}

@Composable
internal fun SheetChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.onSurface,
            selectedLabelColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier.testTag(tag)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadiusSection(active: ActiveRegion, prefs: SmartFeedPrefs, actions: LocationActions) {
    GlasmioGroupedSection(
        title = "Jangkauan dari ${active.name}",
        footer = "Jaraknya dihitung dari pusat wilayah, bukan dari posisimu."
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            LocationRadius.entries.forEach { radius ->
                SheetChip(radius.label, prefs.radius == radius, "radius_${radius.name}") { actions.onUpdatePrefs { it.copy(radius = radius) } }
            }
        }
        GlasmioSectionDivider()
        GlasmioSwitchRow(
            title = "Tampilkan promo tanpa lokasi",
            subtitle = "Untuk promo yang sumbernya tidak menyebut tempat. Peringkatnya lebih rendah.",
            checked = prefs.showUnknownLocation,
            onCheckedChange = { shown -> actions.onUpdatePrefs { it.copy(showUnknownLocation = shown) } },
            switchTag = "switch_unknown_location"
        )
    }
}

/** Wilayah tambahan yang ikut tampil, mis. kota keluarga. Dibuka bila perlu saja karena daftarnya panjang. */
@Composable
private fun FollowedRegions(regions: RegionCatalog, active: ActiveRegion, prefs: SmartFeedPrefs, actions: LocationActions) {
    val colors = GlasmioTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val followed = prefs.preferredRegionIds
    GlasmioGroupedSection {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { open = !open }
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("followed_regions")
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Ikuti wilayah lain juga", style = MaterialTheme.typography.titleSmall, color = colors.content)
                Text(
                    text = if (followed.isEmpty()) "Belum ada" else followed.joinToString(", ") { regions.nameOf(it) },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryContent
                )
            }
            Icon(
                imageVector = if (open) MhIcons.ExpandLess else MhIcons.ExpandMore,
                contentDescription = if (open) "Tutup" else "Buka",
                tint = colors.secondaryContent,
                modifier = Modifier.size(20.dp)
            )
        }
        if (open) {
            Box(Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp)) {
                RegionChips(
                    title = "",
                    ids = regions.regions.map { it.id }.filter { it != active.regionId },
                    regions = regions,
                    isSelected = { it in followed },
                    tagPrefix = "follow",
                    onClick = { id ->
                        actions.onUpdatePrefs {
                            it.copy(preferredRegionIds = if (id in it.preferredRegionIds) it.preferredRegionIds - id else it.preferredRegionIds + id)
                        }
                    }
                )
            }
        }
    }
}
