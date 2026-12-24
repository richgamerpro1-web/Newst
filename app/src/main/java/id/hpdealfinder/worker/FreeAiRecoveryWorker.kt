package id.hpdealfinder.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.hpdealfinder.data.PromoRepository
import id.hpdealfinder.data.ai.AiChatbotRepository
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.LocalTransformersEngine
import id.hpdealfinder.data.ai.SafeAiQueue
import id.hpdealfinder.data.ai.SafeAiQueueProcessor
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.UserPrefsRepository
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.smartfeed.SmartFeedRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Pemulihan AI cloud gratis terjadwal (bukan polling). Hanya dijadwalkan saat ada permintaan AI di antrean,
 * hanya jalan saat ada internet dan baterai tidak lemah, dan membatalkan dirinya bila antrean kosong.
 */
class FreeAiRecoveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPrefsRepository(applicationContext)
        if (SafeAiQueue.pending(prefs.readGuard()).isEmpty()) return Result.success()

        val router = FreeAiRouter(guardStore = prefs)
        runCatching { router.refreshCatalogIfDue() }

        val db = AppDatabase.getInstance(applicationContext)
        val repo = PromoRepository(
            db.promoDao(), prefs, LocalTransformersEngine.getInstance(applicationContext), router,
            ThreadsScraperService(applicationContext), SmartFeedRepository(applicationContext)
        )
        val feed = repo.observeActiveFeed().first()
        val saved = repo.observeSavedPromos().first()
        val result = SafeAiQueueProcessor(prefs, AiChatbotRepository(guardStore = prefs)).process(feed, saved)
        Log.i(TAG, "Antrean AI: ${result.answered} dijawab, ${result.failed} gagal, ${result.remaining} tersisa")

        if (result.remaining > 0) {
            // Antrean kedaluwarsa sendiri setelah 7 hari; tanpa penyedia yang bisa ditunggu → cek lagi 6 jam lagi.
            schedule(applicationContext, result.nextRetryAtMillis ?: (System.currentTimeMillis() + MAX_DELAY_MS), chain = true)
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "FreeAiRecovery"
        private const val WORK_NAME = "newst_free_ai_recovery"
        private const val MIN_DELAY_MS = 2L * 60 * 1000
        private const val MAX_DELAY_MS = 6L * 60 * 60 * 1000

        /** Jadwalkan satu pemeriksaan saat penyedia gratis berikutnya diperkirakan pulih. */
        fun schedule(context: Context, notBeforeMillis: Long?, chain: Boolean = false) {
            val now = System.currentTimeMillis()
            val delay = ((notBeforeMillis ?: (now + 30L * 60 * 1000)) - now).coerceIn(MIN_DELAY_MS, MAX_DELAY_MS)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = OneTimeWorkRequestBuilder<FreeAiRecoveryWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_NAME,
                if (chain) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP,
                request
            )
        }

        /** Antrean kosong: tidak ada yang butuh hasil, jadi jangan jalankan pemulihan. */
        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
