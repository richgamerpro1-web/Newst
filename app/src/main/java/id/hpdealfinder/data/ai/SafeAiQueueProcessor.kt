package id.hpdealfinder.data.ai

import id.hpdealfinder.data.local.PromoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Menjawab antrean permintaan AI aman saat AI cloud GRATIS pulih. Dipakai ViewModel (aplikasi terbuka) dan
 * [id.hpdealfinder.worker.FreeAiRecoveryWorker] (terjadwal). Tidak ada jalur berbayar: setiap jawaban lewat
 * [AiChatbotRepository] yang sama (Free Tier Validator + backoff + jatah 1 request/45 detik).
 */
class SafeAiQueueProcessor(
    private val guardStore: FreeAiGuardStore,
    private val chat: AiChatbotRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val sleeper: suspend (Long) -> Unit = { delay(it) }
) {
    data class RunResult(val answered: Int, val failed: Int, val remaining: Int, val nextRetryAtMillis: Long?)

    /**
     * Proses paling banyak [maxItems] permintaan. Menunggu jeda singkat (≤ [maxWaitMs]) antar request agar
     * tidak melanggar batas gratis; jeda yang lebih lama → berhenti dan biarkan jadwal berikutnya.
     */
    suspend fun process(
        feed: List<PromoItem>,
        saved: List<PromoItem>,
        maxItems: Int = 3,
        maxWaitMs: Long = 60_000L
    ): RunResult {
        var answered = 0
        var failed = 0
        var nextRetry: Long? = null
        var handled = 0
        while (handled < maxItems) {
            val item = SafeAiQueue.pending(guardStore.readGuard()).firstOrNull() ?: break
            try {
                val (text, label) = chat.streamApkSummaryReply(
                    userPrompt = item.prompt,
                    history = emptyList(),
                    allFeedItems = feed,
                    savedItems = saved,
                    preferredProvider = AiProviderId.AUTO
                ) { _, _ -> }
                guardStore.updateGuard { SafeAiQueue.markAnswered(it, item.id, text, label, clock()) }
                answered++
                handled++
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoFreeAiAvailableException) {
                val retryAt = e.retryAtMillis
                nextRetry = retryAt
                // Belum ada request yang terkirim: bukan "percobaan gagal". Tunggu sebentar atau berhenti.
                if (retryAt == null || retryAt - clock() > maxWaitMs) break
                sleeper((retryAt - clock()).coerceAtLeast(1_000L))
            } catch (e: Exception) {
                guardStore.updateGuard { SafeAiQueue.markAttemptFailed(it, item.id, e.message ?: "Gagal") }
                failed++
                handled++
            }
        }
        val remaining = SafeAiQueue.pending(guardStore.readGuard()).size
        return RunResult(answered, failed, remaining, nextRetry)
    }
}
