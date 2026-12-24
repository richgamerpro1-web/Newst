package id.hpdealfinder.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.PromoAnnotator
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.theme.LocalMallHuntColors

/** Umpan balik dari menu "..." di kartu. */
@Immutable
class CardFeedback(
    val onHide: (PromoItem) -> Unit,
    val onLessLikeThis: (PromoItem) -> Unit,
    val onReport: (PromoItem, String) -> Unit,
    val onOpenPreferences: () -> Unit = {}
)

internal val REPORT_REASONS = listOf(
    "Promonya sudah berakhir",
    "Harga atau diskonnya salah",
    "Lokasinya salah",
    "Bukan promo atau mencurigakan"
)

/** Tempat yang benar-benar disebut sumber, atau null. Nilai pengganti dari ekstraktor tidak pernah tampil sebagai tempat. */
internal fun placeOf(item: PromoItem): String? =
    listOf(item.namaMall, item.kotaLokasi).filterNot(PromoAnnotator::isUnknownPlace).distinct().joinToString(" · ").ifEmpty { null }

/** Dari RSS resmi, bukan postingan media sosial: tidak ada jumlah suka atau balasan yang bisa ditampilkan. */
internal val PromoItem.isFromFeed: Boolean get() = sourceId != null

@Composable
internal fun VerificationBadge(status: VerificationStatus, modifier: Modifier = Modifier) {
    val semantic = LocalMallHuntColors.current
    val (background, content) = when (status) {
        VerificationStatus.VERIFIED -> semantic.freeBg to semantic.freeText
        VerificationStatus.UNVERIFIED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        VerificationStatus.EXPIRED, VerificationStatus.UNAVAILABLE -> semantic.soldOutBg to semantic.soldOutText
    }
    PillBadge(text = status.label, bgColor = background, textColor = content, modifier = modifier.testTag("verification_${status.name}"))
}

/** Menu "..." di kartu: alasan kemunculannya dan pilihan untuk mengatur feed. */
@Composable
internal fun CardMenu(item: PromoItem, reasons: List<String>, feedback: CardFeedback) {
    var open by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    fun close(action: () -> Unit = {}) {
        open = false
        reporting = false
        action()
    }
    Box {
        IconButton(
            onClick = { open = true },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("btn_card_menu_${item.id}")
        ) {
            Icon(
                imageVector = MhIcons.MoreHoriz,
                contentDescription = "Atur konten ini",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { close() }) {
            if (reporting) {
                MenuCaption("Apa yang tidak akurat?")
                REPORT_REASONS.forEach { reason ->
                    DropdownMenuItem(
                        text = { Text(reason) },
                        onClick = { close { feedback.onReport(item, reason) } }
                    )
                }
                return@DropdownMenu
            }
            if (reasons.isNotEmpty()) {
                MenuCaption("Kenapa ini muncul", reasons)
                HorizontalDivider()
            }
            DropdownMenuItem(
                text = { Text("Sembunyikan") },
                leadingIcon = { Icon(MhIcons.VisibilityOff, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = { close { feedback.onHide(item) } },
                modifier = Modifier.testTag("menu_hide")
            )
            DropdownMenuItem(
                text = { Text("Kurangi yang seperti ini") },
                leadingIcon = { Icon(MhIcons.ExpandMore, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = { close { feedback.onLessLikeThis(item) } },
                modifier = Modifier.testTag("menu_less")
            )
            DropdownMenuItem(
                text = { Text("Atur rekomendasi") },
                leadingIcon = { Icon(MhIcons.Settings, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = { close(feedback.onOpenPreferences) },
                modifier = Modifier.testTag("menu_preferences")
            )
            if (PromoVerifier.isDeal(item)) {
                DropdownMenuItem(
                    text = { Text("Tandai tidak akurat") },
                    leadingIcon = { Icon(MhIcons.ShieldAlert, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = { reporting = true },
                    modifier = Modifier.testTag("menu_report")
                )
            }
        }
    }
}

@Composable
private fun MenuCaption(title: String, lines: List<String> = emptyList()) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .widthIn(max = 260.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        lines.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface) }
    }
}
