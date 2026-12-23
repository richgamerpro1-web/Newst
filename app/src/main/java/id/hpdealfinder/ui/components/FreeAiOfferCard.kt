package id.hpdealfinder.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.ai.GatewayPolicy
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.icons.MhIcons

/** Yang perlu diketahui pengguna sebelum mengizinkan; dipakai kartu tawaran dan Pengaturan AI supaya bunyinya sama. */
internal const val GATEWAY_CONSENT_TEXT =
    "Yang dikirim: teks postingan publik, judul dan fakta singkat promo dari katalog, teks yang kamu tempel sendiri, dan pertanyaan chat-mu. Kilo dan pembuat modelnya boleh " +
        "menyimpan teks itu dan memakainya untuk melatih AI, jadi jangan tulis data pribadi di chat. Postingan dari akun Threads-mu " +
        "tidak dikirim. Khusus 18 tahun ke atas."

/**
 * Tawaran sekali saja untuk menyalakan AI gratis Kilo. Tanpa persetujuan di sini tidak ada satu request pun ke Kilo.
 * Tertutup, tingginya satu baris supaya promonya tetap terlihat; tombolnya baru ada setelah penjelasannya terbuka.
 */
@Composable
fun FreeAiOfferCard(onAccept: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier, startsOpen: Boolean = false) {
    val glass = GlasmioTheme.colors
    var isOpen by rememberSaveable { mutableStateOf(startsOpen) }
    Surface(
        onClick = { isOpen = !isOpen },
        shape = RoundedCornerShape(16.dp),
        color = glass.elevatedBackground,
        border = BorderStroke(1.dp, glass.accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_free_ai_offer")
    ) {
        Column(modifier = Modifier.animateContentSize().padding(horizontal = 14.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(MhIcons.AutoAwesome, contentDescription = null, tint = glass.accent, modifier = Modifier.size(20.dp))
                Text(
                    text = "Nyalakan AI gratis untuk promo & chat",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.content,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (isOpen) MhIcons.ExpandLess else MhIcons.ExpandMore,
                    contentDescription = if (isOpen) "Ringkas penjelasan" else "Lihat penjelasan",
                    tint = glass.secondaryContent,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (isOpen) OfferDetails(onAccept, onLater)
        }
    }
}

@Composable
private fun OfferDetails(onAccept: () -> Unit, onLater: () -> Unit) {
    val glass = GlasmioTheme.colors
    val uriHandler = LocalUriHandler.current
    Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "AI dari Kilo membaca tiap promo, lalu merapikan judul, masa berlaku, dan syaratnya. Chatbot juga jadi menjawab " +
                "pakai AI. Gratis, tanpa akun. Kalau tidak dinyalakan, aplikasi tetap jalan dengan data di HP.",
            style = MaterialTheme.typography.bodyMedium,
            color = glass.content
        )
        Text(text = GATEWAY_CONSENT_TEXT, style = MaterialTheme.typography.bodySmall, color = glass.secondaryContent)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = onAccept,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                modifier = Modifier.testTag("btn_free_ai_accept")
            ) { Text("Nyalakan") }
            TextButton(onClick = onLater, modifier = Modifier.testTag("btn_free_ai_later")) { Text("Nanti") }
            TextButton(onClick = { runCatching { uriHandler.openUri(GatewayPolicy.TERMS_URL) } }) { Text("Ketentuan Kilo") }
        }
    }
}
