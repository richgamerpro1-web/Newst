package id.hpdealfinder.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.CostRoute
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeTierValidator
import id.hpdealfinder.data.ai.FreeAiRecovery
import id.hpdealfinder.data.ai.CostSignal
import id.hpdealfinder.data.ai.FreeAiPolicy
import id.hpdealfinder.data.ai.GatewayPolicy
import id.hpdealfinder.data.ai.costRoute
import id.hpdealfinder.ui.glasmio.GlasmioGroupedSection
import id.hpdealfinder.ui.glasmio.GlasmioSectionDivider
import id.hpdealfinder.ui.glasmio.GlasmioSwitch
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.FreeShieldBadge
import id.hpdealfinder.ui.motion.FreeShieldMood
import id.hpdealfinder.ui.motion.attentionPulse
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.staggeredEntrance

private val ColorOk = Color(0xFF30C26A)
private val ColorWait = Color(0xFFFF9F0A)
private val ColorBlocked = Color(0xFFFF453A)

/** Status satu penyedia di panel (murni dari [FreeAiGuardState], tanpa jaringan). */
internal enum class ProviderBadge(val label: String) {
    ACTIVE("Aktif · gratis"),
    RECOVERING("Pulih otomatis"),
    UNVERIFIED("Belum tervalidasi gratis"),
    LOCKED("Terkunci"),
    BLOCKED("Dinonaktifkan otomatis")
}

internal fun providerBadge(
    guard: FreeAiGuardState,
    provider: AiProviderId,
    nowMillis: Long = System.currentTimeMillis()
): ProviderBadge = when {
    guard.isBlocked(provider) -> ProviderBadge.BLOCKED
    provider.costRoute == CostRoute.FIREBASE_SPARK_ONLY && !guard.firebaseNoBillingConfirmed -> ProviderBadge.LOCKED
    provider.costRoute == CostRoute.KEYLESS_GATEWAY && !guard.gateway.accepted -> ProviderBadge.LOCKED
    provider.costRoute != CostRoute.FIREBASE_SPARK_ONLY && !FreeTierValidator.check(guard, provider, nowMillis).allowed ->
        ProviderBadge.UNVERIFIED
    nowMillis < FreeAiRecovery.readyAtMillis(guard, provider, nowMillis, 0L) -> ProviderBadge.RECOVERING
    else -> ProviderBadge.ACTIVE
}

private fun signalLabel(signal: String): String = when (signal) {
    CostSignal.FREE_QUOTA_EXHAUSTED.name -> "Kuota gratis habis"
    CostSignal.RATE_LIMITED.name -> "Batas kecepatan gratis"
    CostSignal.AUTH_FAILED.name -> "Autentikasi gagal"
    CostSignal.TRANSIENT.name -> "Gangguan sementara"
    else -> "Jeda"
}

/**
 * Panel pengaturan "AI cloud GRATIS saja": pilihan mode AI, status setiap penyedia, kunci Spark
 * untuk Gemini via Firebase, dan deteksi perubahan katalog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreeOnlyAiPanel(
    guard: FreeAiGuardState,
    preferredProvider: AiProviderId,
    onSelectProvider: (AiProviderId) -> Unit,
    onConfirmFirebaseNoBilling: (Boolean) -> Unit,
    onReenableProvider: (AiProviderId) -> Unit,
    onCheckNow: () -> Unit,
    nowMillis: Long = System.currentTimeMillis(),
    onGatewayChange: (Boolean) -> Unit = {}
) {
    val glassColors = GlasmioTheme.colors
    val remoteProviders = remember { AiProviderId.entries.filter { it.isRemote } }
    val usableCount = remoteProviders.count { guard.isUsable(it) }
    val blockedCount = guard.blocks.size
    val mood = when {
        blockedCount > 0 -> FreeShieldMood.ALERT
        usableCount == 0 -> FreeShieldMood.WAITING
        else -> FreeShieldMood.PROTECTED
    }
    var showSparkDialog by remember { mutableStateOf(false) }
    var reenableTarget by remember { mutableStateOf<AiProviderId?>(null) }

    // Kartu utama: perisai + aturan final.
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = glassColors.elevatedBackground,
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(ColorOk.copy(alpha = 0.7f), Color(0xFF2997FF).copy(alpha = 0.5f), Color(0xFF8B5CF6).copy(alpha = 0.6f)))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("free_ai_shield_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FreeShieldBadge(mood = mood, alertKey = guard.lastAutoDisableMillis)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Terkunci: AI cloud gratis saja",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = glassColors.content
                    )
                    Text(
                        text = "$usableCount dari ${remoteProviders.size} AI cloud siap" +
                            if (blockedCount > 0) " · $blockedCount dinonaktifkan otomatis" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (blockedCount > 0) ColorBlocked else glassColors.secondaryContent
                    )
                }
            }
            Text(
                text = "Tidak ada pembayaran otomatis, upgrade otomatis, request berbayar, atau fallback ke layanan berbayar. " +
                    "Penyedia yang terdeteksi berubah jadi berbayar langsung dimatikan. Jika tidak ada AI gratis yang siap, AI menunggu.",
                style = MaterialTheme.typography.bodySmall,
                color = glassColors.secondaryContent
            )
        }
    }

    // Izin gerbang Kilo: bawaannya mati, karena teksnya boleh dipakai penyedia untuk melatih model.
    GlasmioGroupedSection(footer = GATEWAY_CONSENT_TEXT) {
        val gateway = guard.gateway
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = "AI gratis Kilo", style = MaterialTheme.typography.titleSmall, color = glassColors.content)
                Text(
                    text = when {
                        !gateway.accepted -> "Mati. Nyalakan supaya promo dirapikan dan chat dijawab AI."
                        gateway.models.isEmpty() -> gateway.lastResult.ifBlank { "Menunggu daftar model gratis" }
                        else -> "${gateway.models.size} model gratis · jam ini ${GatewayPolicy.callsThisHour(gateway, nowMillis)}/${GatewayPolicy.HOURLY_CAP} permintaan"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.secondaryContent
                )
            }
            GlasmioSwitch(
                checked = gateway.accepted,
                onCheckedChange = onGatewayChange,
                contentDesc = "AI gratis Kilo",
                modifier = Modifier.testTag("switch_free_gateway")
            )
        }
    }

    // Mode AI
    GlasmioGroupedSection(
        footer = "Auto hanya memakai AI yang berstatus Aktif. Maksimal 3 AI dicoba per permintaan; yang kuotanya habis diistirahatkan, bukan diganti layanan berbayar."
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            listOf(AiProviderId.AUTO, AiProviderId.AI_OFFLINE).forEach { provider ->
                FilterChip(
                    selected = preferredProvider == provider,
                    onClick = { onSelectProvider(provider) },
                    label = { Text(provider.label) },
                    modifier = Modifier.testTag("chip_ai_${provider.name}")
                )
            }
        }
    }

    // Status per penyedia
    GlasmioGroupedSection(
        footer = "Ketuk baris untuk menjadikannya prioritas pertama. Penyedia yang dimatikan otomatis hanya aktif lagi jika kamu sendiri mengaktifkannya."
    ) {
        Column {
            remoteProviders.forEachIndexed { index, provider ->
                if (index > 0) GlasmioSectionDivider()
                ProviderStatusRow(
                    provider = provider,
                    guard = guard,
                    selected = preferredProvider == provider,
                    nowMillis = nowMillis,
                    onSelect = { onSelectProvider(provider) },
                    onReenable = { reenableTarget = provider },
                    modifier = Modifier.staggeredEntrance(index = index, animate = true)
                )
            }
        }
    }

    // Kunci Spark untuk Gemini via Firebase
    GlasmioGroupedSection(
        footer = "Gemini via Firebase hanya gratis jika proyek Firebase di paket Spark (tanpa akun Cloud Billing). " +
            "Status billing tidak bisa dibaca dari aplikasi, jadi AI-9 terkunci sampai kamu memastikannya sendiri. " +
            "Setelah dibuka: maks ${FreeAiPolicy.FIREBASE_DAILY_CAP} panggilan/hari dan berhenti otomatis bila ada tanda billing."
    ) {
        val used = FreeAiPolicy.firebaseCallsUsedToday(guard, nowMillis)
        val resetClock = MallHuntConstants.formatClockWib(FreeAiPolicy.nextPacificMidnightMillis(nowMillis))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Proyek Firebase saya di paket Spark (tanpa billing)",
                    style = MaterialTheme.typography.titleSmall,
                    color = glassColors.content
                )
                Text(
                    text = if (guard.firebaseNoBillingConfirmed) {
                        "AI-9 dibuka · jatah aman hari ini $used/${FreeAiPolicy.FIREBASE_DAILY_CAP} · reset $resetClock WIB"
                    } else {
                        "AI-9 & chatbot Gemini terkunci (bawaan aman)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.secondaryContent
                )
            }
            GlasmioSwitch(
                checked = guard.firebaseNoBillingConfirmed,
                onCheckedChange = { wantOn ->
                    if (wantOn) showSparkDialog = true else onConfirmFirebaseNoBilling(false)
                },
                contentDesc = "Konfirmasi paket Spark tanpa billing",
                modifier = Modifier.testTag("switch_firebase_spark")
            )
        }
    }

    // Deteksi perubahan katalog
    GlasmioGroupedSection(
        footer = "Katalog model AI tanpa akun (dan Kilo, bila dinyalakan) dicek otomatis tiap ${FreeAiPolicy.CATALOG_CHECK_INTERVAL_MS / 3_600_000} jam. " +
            "Model yang berubah jadi butuh tier/akun/bayar langsung dinonaktifkan."
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Deteksi perubahan berbayar",
                    style = MaterialTheme.typography.titleSmall,
                    color = glassColors.content
                )
                Text(
                    text = if (guard.lastCatalogCheckMillis <= 0L) {
                        "Belum pernah dicek"
                    } else {
                        "${MallHuntConstants.formatRelativeTimeWib(guard.lastCatalogCheckMillis, nowMillis)} · ${guard.lastCatalogResult}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.secondaryContent,
                    maxLines = 2
                )
            }
            OutlinedButton(
                onClick = onCheckNow,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .pressScale()
                    .testTag("btn_check_free_ai")
            ) {
                Icon(MhIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("  Cek sekarang", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showSparkDialog) {
        AlertDialog(
            onDismissRequest = { showSparkDialog = false },
            icon = { Icon(MhIcons.ShieldAlert, contentDescription = null, tint = ColorWait) },
            title = { Text("Pastikan dulu: paket Spark") },
            text = {
                Text(
                    "Buka Firebase Console → proyek aplikasi ini → Usage and billing. Buka kunci hanya jika paketnya " +
                        "Spark (No-cost) dan TIDAK ada akun Cloud Billing yang tertaut.\n\n" +
                        "Di paket Blaze, Gemini bisa ditagih. Newst tetap membatasi ${FreeAiPolicy.FIREBASE_DAILY_CAP} " +
                        "panggilan/hari dan mematikan AI-9 otomatis bila muncul tanda billing, tetapi tidak bisa membaca status billing proyekmu."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSparkDialog = false
                        onConfirmFirebaseNoBilling(true)
                    },
                    modifier = Modifier.testTag("btn_confirm_spark")
                ) { Text("Ya, proyek di Spark") }
            },
            dismissButton = {
                TextButton(onClick = { showSparkDialog = false }) { Text("Batal") }
            }
        )
    }

    reenableTarget?.let { provider ->
        val block = guard.blockFor(provider)
        AlertDialog(
            onDismissRequest = { reenableTarget = null },
            title = { Text("Aktifkan lagi ${provider.label}?") },
            text = {
                Text(
                    "Dinonaktifkan otomatis karena: ${block?.reason ?: "tanda berbayar"}.\n\n" +
                        if (provider.costRoute == CostRoute.FIREBASE_SPARK_ONLY) {
                            "Aktifkan hanya jika kamu sudah memastikan proyek Firebase tetap di paket Spark tanpa billing."
                        } else {
                            "Model ini dipanggil tanpa akun & API key, jadi tidak bisa menagihmu. Ia akan dimatikan lagi bila tanda berbayar muncul lagi."
                        }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    reenableTarget = null
                    onReenableProvider(provider)
                }) { Text("Aktifkan lagi") }
            },
            dismissButton = {
                TextButton(onClick = { reenableTarget = null }) { Text("Biarkan mati") }
            }
        )
    }
}

@Composable
private fun ProviderStatusRow(
    provider: AiProviderId,
    guard: FreeAiGuardState,
    selected: Boolean,
    nowMillis: Long,
    onSelect: () -> Unit,
    onReenable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = GlasmioTheme.colors
    val badge = providerBadge(guard, provider, nowMillis)
    val dotColor by animateColorAsState(
        targetValue = when (badge) {
            ProviderBadge.ACTIVE -> ColorOk
            ProviderBadge.RECOVERING, ProviderBadge.LOCKED, ProviderBadge.UNVERIFIED -> ColorWait
            ProviderBadge.BLOCKED -> ColorBlocked
        },
        animationSpec = tween(400),
        label = "providerDot"
    )
    val subtitle = when (badge) {
        ProviderBadge.ACTIVE -> provider.costRoute?.label.orEmpty()
        ProviderBadge.LOCKED ->
            if (provider.costRoute == CostRoute.KEYLESS_GATEWAY) "Nyalakan sakelar AI gratis Kilo di atas" else "Terkunci sampai paket Spark dikonfirmasi"
        ProviderBadge.UNVERIFIED -> FreeTierValidator.check(guard, provider, nowMillis).reason
        ProviderBadge.RECOVERING -> {
            val health = guard.healthFor(provider)
            val retryAt = FreeAiRecovery.readyAtMillis(guard, provider, nowMillis, 0L)
            val since = health.firstFailureAtMillis.takeIf { it > 0 }
                ?.let { " sejak ${formatRetryWib(it)}" }.orEmpty()
            "${signalLabel(health.lastSignal)}$since · dicek lagi ±${formatRetryWib(retryAt)} WIB" +
                if (health.failures > 1) " (percobaan ke-${health.failures})" else ""
        }
        ProviderBadge.BLOCKED -> guard.blockFor(provider)?.let { block ->
            "${block.reason} · ${MallHuntConstants.formatRelativeTimeWib(block.atMillis, nowMillis)}"
        }.orEmpty()
    }
    // "Aktifkan lagi" hanya bila penyedia lolos Free Tier Validator setelahnya (harga tidak diketahui = tetap ditolak).
    val canReenable = badge == ProviderBadge.BLOCKED && (
        provider.costRoute == CostRoute.FIREBASE_SPARK_ONLY ||
            FreeTierValidator.check(FreeAiPolicy.reenable(guard, provider), provider, nowMillis).allowed
        )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("row_ai_${provider.name}")
    ) {
        RadioButton(selected = selected, onClick = onSelect, modifier = Modifier.testTag("chip_ai_${provider.name}"))
        Box(
            modifier = Modifier
                .size(9.dp)
                .attentionPulse(enabled = badge == ProviderBadge.ACTIVE && selected)
                .clip(CircleShape)
                .background(dotColor)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = provider.label,
                style = MaterialTheme.typography.titleSmall,
                color = glassColors.content
            )
            Text(
                text = "${badge.label}${if (subtitle.isNotBlank()) " · $subtitle" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = if (badge == ProviderBadge.BLOCKED) ColorBlocked else glassColors.secondaryContent,
                maxLines = 3
            )
        }
        if (canReenable) {
            TextButton(
                onClick = onReenable,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("btn_reenable_${provider.name}")
            ) { Text("Aktifkan lagi") }
        }
    }
}
