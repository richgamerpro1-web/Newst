package id.hpdealfinder.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.hpdealfinder.MainActivity
import id.hpdealfinder.R
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.local.PromoItem

/**
 * Notifikasi lokal MallHunt AI: promo baru dari sinkronisasi latar belakang dan
 * pengingat promo tersimpan yang akan berakhir.
 */
object PromoNotifier {

    const val CHANNEL_NEW_PROMOS = "promo_baru"
    const val CHANNEL_EXPIRING = "promo_berakhir"

    private const val NOTIF_ID_NEW_PROMOS = 41_001
    private const val NOTIF_ID_EXPIRING_BASE = 42_000
    private const val GROUP_EXPIRING = "id.hpdealfinder.EXPIRING"

    /** Bagian feed yang layak dikabari (AI & media sosial umum terlalu ramai untuk notifikasi). */
    private val NOTIFIABLE_SECTIONS = setOf("MALL", "PROMO", "GRATISAN")

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_NEW_PROMOS,
                "Promo baru",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Promo, gratisan, dan event mall baru dari sinkronisasi otomatis" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_EXPIRING,
                "Pengingat promo tersimpan",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Pengingat sebelum promo yang kamu simpan berakhir" }
        )
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Pilih item yang pantas dikabari: bagian Mall/Promo/Gratisan, belum kedaluwarsa, cocok kota. */
    fun selectNotifiable(items: List<PromoItem>, selectedCity: String): List<PromoItem> {
        return items
            .filter { it.cachedSection in NOTIFIABLE_SECTIONS }
            .filter { it.validityStatus != PromoValidityStatus.KEDALUWARSA }
            .filter { matchesCity(it, selectedCity) }
            .sortedByDescending { it.relevanceScore * 10 + it.likeCount }
    }

    internal fun matchesCity(item: PromoItem, selectedCity: String): Boolean {
        if (selectedCity.isBlank() || selectedCity == "Semua Kota") return true
        val loc = "${item.kotaLokasi} ${item.namaMall}".lowercase()
        if (loc.contains("indonesia") || loc.contains("nasional") || loc.contains("semua cabang")) return true
        return when (selectedCity) {
            "Tangerang & BSD" -> listOf("tangerang", "bsd", "serpong", "bintaro").any { loc.contains(it) }
            "Yogyakarta" -> loc.contains("yogyakarta") || loc.contains("jogja")
            else -> loc.contains(selectedCity.lowercase())
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyNewPromos(context: Context, items: List<PromoItem>) {
        if (items.isEmpty() || !canPostNotifications(context)) return
        ensureChannels(context)

        val top = items.take(5)
        val title = if (items.size == 1) {
            "Promo baru: ${top.first().namaEvent}"
        } else {
            "${items.size} promo baru di MallHunt AI"
        }
        val firstLine = top.first().let { "${it.freeItem} · ${it.namaMall}" }
        val style = NotificationCompat.InboxStyle().setBigContentTitle(title)
        top.forEach { style.addLine("${it.namaEvent} — ${it.namaMall}") }
        if (items.size > top.size) style.setSummaryText("+${items.size - top.size} lainnya")

        val notification = NotificationCompat.Builder(context, CHANNEL_NEW_PROMOS)
            .setSmallIcon(R.drawable.ic_stat_mallhunt)
            .setContentTitle(title)
            .setContentText(firstLine)
            .setStyle(style)
            .setNumber(items.size)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, requestCode = NOTIF_ID_NEW_PROMOS))
            .build()

        if (!canPostNotifications(context)) return
        NotificationManagerCompat.from(context).notify(NOTIF_ID_NEW_PROMOS, notification)
    }

    @SuppressLint("MissingPermission")
    fun notifyExpiringSaved(context: Context, item: PromoItem, daysLeft: Int) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val whenText = if (daysLeft <= 0) "berakhir HARI INI" else "berakhir besok"
        val notificationId = NOTIF_ID_EXPIRING_BASE + (item.id.hashCode() and 0x0FFF)
        val notification = NotificationCompat.Builder(context, CHANNEL_EXPIRING)
            .setSmallIcon(R.drawable.ic_stat_mallhunt)
            .setContentTitle("Promo tersimpan $whenText")
            .setContentText("${item.namaEvent} · ${item.namaMall}")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "${item.namaEvent}\n${item.freeItem}\nLokasi: ${item.namaMall} (${item.kotaLokasi})\n" +
                        "Berakhir: ${item.tanggalBerakhir}"
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setGroup(GROUP_EXPIRING)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, requestCode = notificationId))
            .build()

        if (!canPostNotifications(context)) return
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    private fun openAppIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
