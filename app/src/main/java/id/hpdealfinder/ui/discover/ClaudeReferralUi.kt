package id.hpdealfinder.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.ui.icons.MhIcons

/** Tombol buka dan salin untuk satu link referral. */
@Composable
fun ReferralActions(url: String, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        Button(
            onClick = { onOpen(url) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = CategoryStyles.Ai.start, contentColor = Color.White),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_open_referral")
        ) {
            Icon(MhIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
            Text("Buka link referral", modifier = Modifier.padding(start = 8.dp), maxLines = 1)
        }
        OutlinedButton(
            onClick = {
                clipboard.setText(AnnotatedString(url))
                android.widget.Toast.makeText(context, "Link referral disalin", android.widget.Toast.LENGTH_SHORT).show()
            },
            shape = CircleShape,
            modifier = Modifier
                .height(48.dp)
                .testTag("btn_copy_referral")
        ) {
            Icon(MhIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
            Text("Salin", modifier = Modifier.padding(start = 6.dp), maxLines = 1)
        }
    }
}

/** Syarat guest pass yang perlu diketahui sebelum memakai kode orang lain. */
@Composable
fun ReferralNotice(modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp)
            .testTag("referral_notice")
    ) {
        Text(
            "Coba Claude Pro 7 hari",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        ClaudeReferral.RULES.forEach {
            Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "Kode dibagikan orang di media sosial. Aplikasi tidak bisa memastikan kodenya masih aktif.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
