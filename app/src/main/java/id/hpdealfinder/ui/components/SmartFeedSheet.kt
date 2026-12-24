package id.hpdealfinder.ui.components

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.notify.NotificationPrefs
import id.hpdealfinder.smartfeed.DealTopic
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.smartfeed.FeedEmphasis
import id.hpdealfinder.smartfeed.InterestProfile
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import id.hpdealfinder.ui.glasmio.GlasmioGroupedSection
import id.hpdealfinder.ui.glasmio.GlasmioSectionDivider
import id.hpdealfinder.ui.glasmio.GlasmioSwitchRow
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.location.SheetChip

/** Yang bisa diubah dari [SmartFeedSheet]. Setiap perubahan langsung berlaku. */
internal class SmartFeedActions(
    val onUpdatePrefs: ((SmartFeedPrefs) -> SmartFeedPrefs) -> Unit = {},
    val onUpdateNotifications: ((NotificationPrefs) -> NotificationPrefs) -> Unit = {},
    val onResetLearning: () -> Unit = {},
    val onUnhideAll: () -> Unit = {},
    val onOpenLocation: () -> Unit = {}
)

/** Kendali rekomendasi dan notifikasi: semua yang memengaruhi peringkat bisa dilihat dan diubah di sini. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SmartFeedSheet(
    prefs: SmartFeedPrefs,
    notifications: NotificationPrefs,
    /** Sakelar utama "Promo baru" di Pengaturan. */
    notificationsOn: Boolean,
    region: ActiveRegion,
    profile: InterestProfile,
    actions: SmartFeedActions,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlasmioTheme.colors.groupedBackground
    ) {
        SmartFeedSheetBody(prefs, notifications, notificationsOn, region, profile, actions)
    }
}

@Composable
internal fun SmartFeedSheetBody(
    prefs: SmartFeedPrefs,
    notifications: NotificationPrefs,
    notificationsOn: Boolean,
    region: ActiveRegion,
    profile: InterestProfile,
    actions: SmartFeedActions
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 30.dp)
            .testTag("smart_feed_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SheetTitle("Rekomendasi")
        ChipSection(
            title = "Utamakan",
            footer = prefs.emphasis.description + ".",
            options = FeedEmphasis.entries,
            label = { it.label },
            isSelected = { it == prefs.emphasis },
            tag = { "emphasis_${it.name}" }
        ) { picked -> actions.onUpdatePrefs { it.copy(emphasis = picked) } }

        ChipSection(
            title = "Kategori yang disukai",
            footer = "Naik lebih tinggi di For You. Boleh kosong.",
            options = FeedCategory.CONTENT,
            label = { it.label },
            isSelected = { it in prefs.preferredCategories },
            tag = { "prefer_${it.name}" }
        ) { picked ->
            // Satu kategori tidak bisa disukai dan dibisukan sekaligus.
            actions.onUpdatePrefs { it.copy(preferredCategories = it.preferredCategories.toggled(picked), mutedCategories = it.mutedCategories - picked) }
        }
        ChipSection(
            title = "Topik yang disukai",
            options = DealTopic.entries,
            label = { it.label },
            isSelected = { it in prefs.preferredTopics },
            tag = { "topic_${it.name}" }
        ) { picked -> actions.onUpdatePrefs { it.copy(preferredTopics = it.preferredTopics.toggled(picked)) } }

        ChipSection(
            title = "Bisukan di For You",
            footer = "Filternya sendiri tetap bisa dibuka.",
            options = FeedCategory.CONTENT,
            label = { it.label },
            isSelected = { it in prefs.mutedCategories },
            tag = { "mute_${it.name}" }
        ) { picked ->
            actions.onUpdatePrefs { it.copy(mutedCategories = it.mutedCategories.toggled(picked), preferredCategories = it.preferredCategories - picked) }
        }

        LearningSection(prefs, profile, actions)

        SheetTitle("Notifikasi promo")
        NotificationSection(notifications, notificationsOn, region, actions)
    }
}

private fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = GlasmioTheme.colors.content
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipSection(
    title: String,
    options: List<T>,
    label: (T) -> String,
    isSelected: (T) -> Boolean,
    tag: (T) -> String,
    footer: String? = null,
    onClick: (T) -> Unit
) {
    GlasmioGroupedSection(title = title, footer = footer) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            options.forEach { option -> SheetChip(label(option), isSelected(option), tag(option)) { onClick(option) } }
        }
    }
}

@Composable
private fun LearningSection(prefs: SmartFeedPrefs, profile: InterestProfile, actions: SmartFeedActions) {
    val colors = GlasmioTheme.colors
    GlasmioGroupedSection(footer = "Riwayatnya hanya ada di HP ini dan tidak ikut dicadangkan.") {
        GlasmioSwitchRow(
            title = "Belajar dari yang kubuka",
            subtitle = "Memakai artikel yang kamu buka, simpan, bagikan, atau sembunyikan.",
            checked = prefs.learnFromActivity,
            onCheckedChange = { on -> actions.onUpdatePrefs { it.copy(learnFromActivity = on) } },
            switchTag = "switch_learn"
        )
        GlasmioSectionDivider()
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            val interests = profile.topInterests()
            Text(
                text = when {
                    !prefs.learnFromActivity -> "Tidak mencatat apa pun."
                    !profile.isLearned -> "Belum cukup data untuk mengenali minatmu" +
                        (if (profile.requiredCount in 1..1_000) " (${profile.positiveCount} dari ${profile.requiredCount} interaksi)." else ".")
                    interests.isEmpty() -> "Belum ada minat yang menonjol."
                    else -> "Yang paling sering kamu pilih: ${interests.joinToString(", ")}."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.content,
                modifier = Modifier.testTag("learning_status")
            )
            TextButton(onClick = actions.onResetLearning, modifier = Modifier.testTag("btn_reset_learning")) { Text("Hapus riwayat minat") }
            TextButton(onClick = actions.onUnhideAll, modifier = Modifier.testTag("btn_unhide_all")) { Text("Tampilkan lagi yang disembunyikan") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationSection(prefs: NotificationPrefs, isOn: Boolean, region: ActiveRegion, actions: SmartFeedActions) {
    val colors = GlasmioTheme.colors
    val context = LocalContext.current
    if (!isOn) {
        Text(
            text = "Sedang mati. Nyalakan \"Promo baru\" di Pengaturan, bagian Notifikasi.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.content,
            modifier = Modifier.testTag("notifications_off")
        )
        return
    }
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) BlockedByAndroid(context)

    GlasmioGroupedSection(footer = "GPS tetap mati saat Newst ditutup. Yang dipakai hanya wilayah yang tersimpan.") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Wilayah: ${region.name}", style = MaterialTheme.typography.titleSmall, color = colors.content)
                Text(region.describe(System.currentTimeMillis()), style = MaterialTheme.typography.bodySmall, color = colors.secondaryContent)
            }
            TextButton(onClick = actions.onOpenLocation, modifier = Modifier.testTag("btn_notify_region")) { Text("Ubah") }
        }
    }

    GlasmioGroupedSection(title = "Jenis yang dikabarkan") {
        val types = listOf(
            NotifyType("Belanja & voucher", "shopping", prefs.shopping) { p, on -> p.copy(shopping = on) },
            NotifyType("Makanan & minuman", "food", prefs.food) { p, on -> p.copy(food = on) },
            NotifyType("Barang gratis & sampel", "freebies", prefs.freebies) { p, on -> p.copy(freebies = on) },
            NotifyType("Giveaway", "giveaways", prefs.giveaways) { p, on -> p.copy(giveaways = on) },
            NotifyType("Promo & acara mall", "mall", prefs.mall) { p, on -> p.copy(mall = on) },
            NotifyType("Flash sale", "flash", prefs.flashSales) { p, on -> p.copy(flashSales = on) },
            NotifyType("Berita", "news", prefs.news) { p, on -> p.copy(news = on) }
        )
        types.forEachIndexed { index, type ->
            if (index > 0) GlasmioSectionDivider()
            GlasmioSwitchRow(
                title = type.title,
                checked = type.isOn,
                onCheckedChange = { on -> actions.onUpdateNotifications { type.update(it, on) } },
                switchTag = "notify_${type.tag}"
            )
        }
    }

    GlasmioGroupedSection {
        GlasmioSwitchRow(
            title = "Hanya dari sumber resmi",
            subtitle = "Promo yang belum terverifikasi tetap ada di feed, tetapi tidak dikabarkan.",
            checked = prefs.verifiedOnly,
            onCheckedChange = { on -> actions.onUpdateNotifications { it.copy(verifiedOnly = on) } },
            switchTag = "notify_verified_only"
        )
        GlasmioSectionDivider()
        GlasmioSwitchRow(
            title = "Jam tenang",
            subtitle = "Tidak ada notifikasi promo pada jam ini (WIB).",
            checked = prefs.quietHours,
            onCheckedChange = { on -> actions.onUpdateNotifications { it.copy(quietHours = on) } },
            switchTag = "notify_quiet"
        )
        if (prefs.quietHours) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            ) {
                HourButton(prefs.quietStartHour, "btn_quiet_start") { hour -> actions.onUpdateNotifications { it.copy(quietStartHour = hour) } }
                Text("sampai", style = MaterialTheme.typography.bodyMedium, color = colors.content)
                HourButton(prefs.quietEndHour, "btn_quiet_end") { hour -> actions.onUpdateNotifications { it.copy(quietEndHour = hour) } }
            }
        }
        GlasmioSectionDivider()
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("Paling banyak per hari", style = MaterialTheme.typography.titleSmall, color = colors.content)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NotificationPrefs.DAILY_LIMITS.forEach { limit ->
                    SheetChip("$limit", prefs.maxPerDay == limit, "notify_limit_$limit") { actions.onUpdateNotifications { it.copy(maxPerDay = limit) } }
                }
            }
        }
    }
}

private class NotifyType(
    val title: String,
    val tag: String,
    val isOn: Boolean,
    val update: (NotificationPrefs, Boolean) -> NotificationPrefs
)

@Composable
private fun BlockedByAndroid(context: Context) {
    GlasmioGroupedSection {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(16.dp)
                .testTag("notifications_blocked")
        ) {
            Text(
                text = "Izin notifikasi Newst sedang mati di Android, jadi tidak ada yang bisa dikabarkan.",
                style = MaterialTheme.typography.bodyMedium,
                color = GlasmioTheme.colors.content
            )
            OutlinedButton(
                onClick = {
                    val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    } else {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
                    }
                    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
                shape = CircleShape
            ) { Text("Buka pengaturan notifikasi") }
        }
    }
}

@Composable
private fun HourButton(hour: Int, tag: String, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun label(h: Int) = "${h.toString().padStart(2, '0')}.00"
    Box {
        OutlinedButton(onClick = { open = true }, shape = CircleShape, modifier = Modifier.testTag(tag)) { Text(label(hour)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (0..23).forEach { h ->
                DropdownMenuItem(
                    text = { Text(label(h)) },
                    onClick = {
                        open = false
                        onPick(h)
                    }
                )
            }
        }
    }
}
