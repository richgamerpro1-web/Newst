package id.newst.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.newst.data.MallHuntConstants
import id.newst.data.PromoDateParser
import id.newst.data.StockStatus
import id.newst.data.local.AppDatabase
import id.newst.data.local.UserPrefsRepository
import id.newst.data.local.toDomain
import id.newst.notify.PromoNotifier
import java.util.concurrent.TimeUnit

/**
 * Cek promo tersimpan yang berakhir hari ini atau besok, lalu kirim pengingat
 * (sekali per promo per tanggal). Tidak butuh internet.
 */
class ExpiryReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPrefsRepository(applicationContext).getSnapshot()
        if (!prefs.notifyExpiringSaved) return Result.success()
        if (!PromoNotifier.canPostNotifications(applicationContext)) return Result.success()

        val now = System.currentTimeMillis()
        val today = MallHuntConstants.currentWibDateIso(now)
        val tomorrow = MallHuntConstants.wibDateIsoOffsetDays(1, now)
        val dao = AppDatabase.getInstance(applicationContext).promoDao()
        val ending = dao.getSavedEndingOn(listOf(today, tomorrow)).map { it.toDomain() }
            .filter { it.statusStok != StockStatus.HABIS }

        val store = applicationContext.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)
        val alreadySent = store.getStringSet(KEY_SENT, emptySet()).orEmpty().toMutableSet()
        var changed = false

        ending.forEach { item ->
            val key = "${item.id}|${item.tanggalBerakhir}|${if (item.tanggalBerakhir == today) 0 else 1}"
            if (key in alreadySent) return@forEach
            val daysLeft = PromoDateParser.daysUntil(item.tanggalBerakhir, now) ?: return@forEach
            PromoNotifier.notifyExpiringSaved(applicationContext, item, daysLeft)
            alreadySent.add(key)
            changed = true
        }

        if (changed) {
            // Simpan maksimal 300 penanda terbaru agar SharedPreferences tidak membengkak.
            val trimmed = alreadySent.toList().takeLast(300).toSet()
            store.edit().putStringSet(KEY_SENT, trimmed).apply()
        }
        return Result.success()
    }

    companion object {
        internal const val WORK_NAME = "mallhunt_saved_expiry_reminder"
        private const val STORE_NAME = "mallhunt_expiry_reminders"
        private const val KEY_SENT = "sent_keys"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ExpiryReminderWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                // Jadwal lama menyimpan nama kelasnya; UPDATE menggantinya setelah nama paket berubah, tanpa mengulang hitungan jamnya.
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
