package id.hpdealfinder.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.hpdealfinder.data.PromoRepository
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.LocalTransformersEngine
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.UserPrefsRepository
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.notify.PromoNotifier
import java.util.concurrent.TimeUnit

class PromoSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val prefs = UserPrefsRepository(applicationContext)
        val localEngine = LocalTransformersEngine.getInstance(applicationContext)
        // Pengunci "AI cloud gratis saja" yang sama dengan aplikasi (disimpan di DataStore).
        val router = FreeAiRouter(guardStore = prefs)
        val scraper = ThreadsScraperService(applicationContext)
        val repo = PromoRepository(db.promoDao(), prefs, localEngine, router, scraper)

        repo.purgeExpiredRecords()
        val syncResult = repo.syncFromThreads(searchKeyword = null) {}

        syncResult.onSuccess { outcome ->
            runCatching {
                val snapshot = prefs.getSnapshot()
                if (snapshot.notifyNewPromos) {
                    val notifiable = PromoNotifier.selectNotifiable(outcome.newItems, snapshot.selectedCity)
                    PromoNotifier.notifyNewPromos(applicationContext, notifiable)
                }
            }.onFailure { Log.w(TAG, "Gagal mengirim notifikasi promo baru", it) }
        }

        return when {
            syncResult.isSuccess -> Result.success()
            // Jangan ulangi tanpa batas: setelah 3 kali gagal, tunggu jadwal berikutnya.
            runAttemptCount >= 3 -> Result.success()
            else -> Result.retry()
        }
    }

    companion object {
        private const val TAG = "PromoSyncWorker"
        private const val WORK_NAME = "mallhunt_periodic_threads_sync"

        fun schedule(context: Context, enabled: Boolean, intervalHours: Int) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val safeHours = intervalHours.coerceAtLeast(1).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<PromoSyncWorker>(safeHours, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
