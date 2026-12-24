package id.hpdealfinder.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import id.hpdealfinder.data.PromoRepository
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.LocalTransformersEngine
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.UserPrefsRepository
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.discovery.CatalogUpdater
import id.hpdealfinder.notify.DealNotifier
import id.hpdealfinder.smartfeed.SmartFeedRepository
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class PromoSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (inputData.getBoolean(OFFICIAL_ONLY, false)) return checkOfficial()
        val db = AppDatabase.getInstance(applicationContext)
        val prefs = UserPrefsRepository(applicationContext)
        val localEngine = LocalTransformersEngine.getInstance(applicationContext)
        // Pengunci "AI cloud gratis saja" yang sama dengan aplikasi (disimpan di DataStore).
        val router = FreeAiRouter(guardStore = prefs)
        val scraper = ThreadsScraperService(applicationContext)
        val smartFeed = SmartFeedRepository(applicationContext)
        val repo = PromoRepository(db.promoDao(), prefs, localEngine, router, scraper, smartFeed)

        repo.purgeExpiredRecords()
        runCatching { smartFeed.cleanup() }
        // Paling sering sekali sehari, dan hanya berkas yang berubah yang diunduh.
        CatalogUpdater(applicationContext).updateIfDue()
        // Dua sumber yang berdiri sendiri: bila Threads gagal, promo dari situs resmi tetap masuk.
        runCatching { smartFeed.syncOfficialFeeds() }
            .onFailure { if (it is CancellationException) throw it else Log.w(TAG, "Feed resmi gagal disinkronkan", it) }
        val syncResult = repo.syncFromThreads(searchKeyword = null) {}

        notifyNewDeals(smartFeed, prefs)

        return when {
            syncResult.isSuccess -> Result.success()
            // Jangan ulangi tanpa batas: setelah 3 kali gagal, tunggu jadwal berikutnya.
            runAttemptCount >= 3 -> Result.success()
            else -> Result.retry()
        }
    }

    /** Dipicu pesan push: hanya situs resmi yang diperiksa, tanpa Threads dan tanpa AI. */
    private suspend fun checkOfficial(): Result {
        val smartFeed = SmartFeedRepository(applicationContext)
        val synced = try {
            smartFeed.syncOfficialFeeds(maxAgeMinutes = PUSH_MAX_AGE_MINUTES)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Pemeriksaan setelah push gagal", e)
            false
        }
        if (synced) notifyNewDeals(smartFeed, UserPrefsRepository(applicationContext))
        // Gagal tidak diulang: jadwal berkala tetap memeriksa lagi.
        return Result.success()
    }

    /** Notifikasi memakai wilayah tersimpan. Pekerjaan latar ini tidak pernah menyalakan GPS. */
    private suspend fun notifyNewDeals(smartFeed: SmartFeedRepository, prefs: UserPrefsRepository) {
        runCatching { DealNotifier(applicationContext, smartFeed).run(prefs.getSnapshot()) }
            .onFailure { if (it is CancellationException) throw it else Log.w(TAG, "Gagal mengirim notifikasi promo baru", it) }
    }

    companion object {
        private const val TAG = "PromoSyncWorker"
        internal const val PUSH_WORK_NAME = "newst_push_check"
        private const val OFFICIAL_ONLY = "official_only"
        private const val PUSH_MAX_AGE_MINUTES = 30
        private const val PUSH_SPREAD_MINUTES = 15L

        /** Jedanya diacak supaya semua HP tidak membuka situs mall pada detik yang sama. */
        fun checkOfficialSoon(context: Context) {
            val request = OneTimeWorkRequestBuilder<PromoSyncWorker>()
                .setInputData(workDataOf(OFFICIAL_ONLY to true))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(Random.nextLong(TimeUnit.MINUTES.toSeconds(PUSH_SPREAD_MINUTES)), TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(PUSH_WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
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
