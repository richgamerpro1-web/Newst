package id.hpdealfinder.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.local.PromoItem

/** Teks ringkas untuk dibagikan ke WhatsApp, Telegram, Instagram, dll. */
fun buildPromoShareText(item: PromoItem): String = buildString {
    appendLine("🛍️ ${item.namaEvent}")
    if (item.freeItem.isNotBlank()) appendLine("🎁 ${item.freeItem}")
    val isPlace = item.kategori != KategoriPromo.AI && item.kategori != KategoriPromo.SOSIAL
    if (isPlace && item.namaMall.isNotBlank() && item.namaMall != "Cek Sumber") {
        appendLine("📍 ${item.namaMall} (${item.kotaLokasi})")
    }
    if (item.tanggalBerakhir != PromoDateParser.NOT_MENTIONED && item.tanggalBerakhir.isNotBlank()) {
        appendLine("⏰ Berlaku s/d ${item.tanggalBerakhir}")
    }
    val steps = item.syaratKlaim.take(3)
    if (steps.isNotEmpty()) {
        appendLine("Cara klaim:")
        steps.forEach { appendLine("• $it") }
    }
    item.sourceLinks.firstOrNull()?.url?.takeIf { it.isNotBlank() }?.let { appendLine("Sumber: $it") }
    ClaudeReferral.linksOf(item).forEach { appendLine("Referral Claude: $it") }
    append("— dibagikan dari MallHunt AI")
}

fun sharePromo(context: Context, item: PromoItem) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, item.namaEvent)
        putExtra(Intent.EXTRA_TEXT, buildPromoShareText(item))
    }
    val chooser = Intent.createChooser(send, "Bagikan promo").apply {
        if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Tidak ada aplikasi untuk berbagi.", Toast.LENGTH_SHORT).show()
    }
}
