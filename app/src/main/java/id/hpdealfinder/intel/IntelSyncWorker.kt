package id.hpdealfinder.intel

import android.content.Context
import android.net.ConnectivityManager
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
import java.util.concurrent.TimeUnit

/**
 * Sinkronisasi Radar Global lewat WorkManager: menghormati Doze, hanya saat ada jaringan
 * (atau Wi-Fi saja), baterai tidak lemah, dan penyimpanan tidak hampir penuh.
 * Tidak ada loop tanpa henti: setiap putaran mengambil sumber yang jatuh tempo lalu selesai.
 */
class IntelSyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val trigger = inputData.getString(KEY_TRIGGER) ?: TRIGGER_BACKGROUND
        val force = inputData.getBoolean(KEY_FORCE, false)
        val settings = IntelSettingsRepository(applicationContext).snapshot()
        if (trigger == TRIGGER_BACKGROUND && !settings.backgroundSync) return Result.success()

        val collector = IntelCollector(applicationContext)
        val summary = collector.syncDue(trigger, force)

        if (settings.translationMode == TranslationMode.AUTO) {
            val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val unmetered = cm?.isActiveNetworkMetered == false
            val translator = IntelTranslator()
            try {
                collector.translatePending(
                    translator = translator,
                    maxItems = if (trigger == TRIGGER_BACKGROUND) 60 else 120,
                    allowDownload = unmetered || !settings.effectiveModelWifiOnly,
                    wifiOnly = settings.effectiveModelWifiOnly
                )
            } finally {
                translator.close()
            }
        }
        if (settings.autoCleanup) collector.cleanup(settings)
        return Result.success(workDataOf(KEY_SUMMARY to summary.message))
    }

    companion object {
        const val UNIQUE_PERIODIC = "intel_periodic_sync"
        const val UNIQUE_NOW = "intel_sync_now"
        const val KEY_TRIGGER = "trigger"
        const val KEY_FORCE = "force"
        const val KEY_SUMMARY = "summary"
        const val TRIGGER_BACKGROUND = "BACKGROUND"
        const val TRIGGER_APP_OPEN = "APP_OPEN"
        const val TRIGGER_MANUAL = "MANUAL"

        private fun constraints(settings: IntelSettings, background: Boolean): Constraints =
            Constraints.Builder()
                .setRequiredNetworkType(if (settings.effectiveWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(background)
                .setRequiresStorageNotLow(true)
                .build()

        /** Jadwal latar belakang sesuai pengaturan (dipanggil saat app dibuka & saat pengaturan berubah). */
        fun schedule(context: Context, settings: IntelSettings) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!settings.backgroundSync) {
                wm.cancelUniqueWork(UNIQUE_PERIODIC)
                return
            }
            val request = PeriodicWorkRequestBuilder<IntelSyncWorker>(settings.effectiveIntervalHours.toLong(), TimeUnit.HOURS)
                .setConstraints(constraints(settings, background = true))
                .setInputData(workDataOf(KEY_TRIGGER to TRIGGER_BACKGROUND))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        /** Sinkron sekali sekarang (saat app dibuka atau tombol segarkan). Tidak menumpuk bila sedang jalan. */
        fun runNow(context: Context, settings: IntelSettings, trigger: String, force: Boolean) {
            val request = OneTimeWorkRequestBuilder<IntelSyncWorker>()
                .setConstraints(constraints(settings, background = false))
                .setInputData(workDataOf(KEY_TRIGGER to trigger, KEY_FORCE to force))
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_NOW, ExistingWorkPolicy.KEEP, request)
        }
    }
}
