package id.hpdealfinder.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.ai.CloudMode
import id.hpdealfinder.data.ai.CloudStatus
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.breathing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Teks jam WIB singkat untuk jadwal pemulihan. */
internal fun formatRetryWib(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("Asia/Jakarta") }.format(Date(millis))

/**
 * Pemberitahuan jujur OFFLINE DEGRADED MODE: semua AI cloud gratis sedang tidak tersedia. Aplikasi tetap
 * berguna (berita tersimpan, cache AI, terjemahan ML Kit, AI Offline), dan tidak pernah memakai jalur berbayar.
 */
@Composable
fun CloudDegradedBanner(status: CloudStatus, modifier: Modifier = Modifier) {
    val glass = GlasmioTheme.colors
    val amber = Color(0xFFFF9F0A)
    var expanded by rememberSaveable { mutableStateOf(false) }
    AnimatedVisibility(
        visible = status.mode == CloudMode.DEGRADED_OFFLINE,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            onClick = { expanded = !expanded },
            shape = RoundedCornerShape(16.dp),
            color = amber.copy(alpha = 0.10f),
            border = BorderStroke(0.8.dp, amber.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("banner_cloud_degraded")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = MhIcons.ShieldAlert,
                    contentDescription = null,
                    tint = amber,
                    modifier = Modifier.size(22.dp).breathing()
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Mode Offline · AI cloud gratis tidak tersedia",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.content,
                        maxLines = if (expanded) 3 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val retry = status.nextRetryAtMillis?.let { " Dicek lagi otomatis ±${formatRetryWib(it)} WIB." }.orEmpty()
                    if (expanded) Text(
                        text = "Berita tersimpan, cache AI, terjemahan ML Kit & AI Offline tetap jalan. " +
                            "Pertanyaan AI disimpan di antrean, tanpa biaya.$retry",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.secondaryContent
                    )
                }
                Icon(
                    imageVector = if (expanded) MhIcons.ExpandLess else MhIcons.ExpandMore,
                    contentDescription = if (expanded) "Ringkas penjelasan" else "Lihat penjelasan",
                    tint = glass.secondaryContent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
