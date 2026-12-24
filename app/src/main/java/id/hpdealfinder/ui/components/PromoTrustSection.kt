package id.hpdealfinder.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.PromotionVerificationEntity
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.ui.glasmio.GlasmioGroupedSection
import id.hpdealfinder.ui.glasmio.GlasmioTheme

/** Pemeriksaan ulang yang diminta pengguna untuk satu promo. */
data class RecheckState(
    val itemId: String = "",
    val isRunning: Boolean = false,
    val message: String = "",
    /** Isi terbarunya. Promo yang ternyata sudah berakhir hilang dari feed, jadi halaman detail membacanya dari sini. */
    val updated: PromoItem? = null
)

/**
 * Seberapa bisa dipercaya promo ini: status dan alasannya, hal yang tidak disebut sumber, kapan terakhir diperiksa,
 * dan riwayat perubahannya.
 */
@Composable
internal fun PromoTrustSection(
    item: PromoItem,
    /** Pemeriksaan terbaru lebih dulu. */
    history: List<PromotionVerificationEntity>,
    recheck: RecheckState,
    onRecheck: () -> Unit,
    nowMillis: Long = System.currentTimeMillis()
) {
    val colors = GlasmioTheme.colors
    val status = PromoVerifier.currentStatus(item, nowMillis)
    // Alasan tersimpan hanya dipakai bila masih menjelaskan status sekarang.
    val reason = history.firstOrNull()?.takeIf { it.status == status.name }?.reason
    val missing = PromoVerifier.missingInfo(item)
    GlasmioGroupedSection(title = "Verifikasi Promo") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .testTag("promo_trust_section"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VerificationBadge(status)
            Text(
                text = reason ?: when (status) {
                    VerificationStatus.VERIFIED -> "Diumumkan sumber resmi yang tautannya bisa dibuka."
                    VerificationStatus.UNVERIFIED -> "Belum bisa dipastikan berasal dari sumber resmi. Cek dulu sebelum berangkat."
                    VerificationStatus.EXPIRED -> "Masa berlakunya sudah lewat."
                    VerificationStatus.UNAVAILABLE -> "Stok atau kuotanya dinyatakan habis."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.content
            )
            if (missing.isNotEmpty()) {
                Text(
                    text = "Tidak disebutkan sumber: ${missing.joinToString(", ")}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.content
                )
            }
            Text(
                text = if (item.lastCheckedAtMillis <= 0L) "Belum pernah diperiksa" else "Terakhir diperiksa ${checkedAt(item.lastCheckedAtMillis, nowMillis).replaceFirstChar { it.lowercase() }}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryContent
            )
            history.drop(1).forEach { row ->
                Text(
                    text = "${checkedAt(row.checkedAtMillis, nowMillis)}: ${VerificationStatus.fromCode(row.status).label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryContent
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val isMine = recheck.itemId == item.id
                OutlinedButton(
                    onClick = onRecheck,
                    enabled = !recheck.isRunning,
                    shape = CircleShape,
                    modifier = Modifier.testTag("btn_recheck_promo")
                ) {
                    if (isMine && recheck.isRunning) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text("Cek ulang")
                    }
                }
                if (isMine && recheck.message.isNotEmpty()) {
                    Text(
                        text = recheck.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryContent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("recheck_message")
                    )
                }
            }
        }
    }
}

private fun checkedAt(millis: Long, nowMillis: Long) = MallHuntConstants.formatRelativeTimeWib(millis, nowMillis)
