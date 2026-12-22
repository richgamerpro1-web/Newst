package id.hpdealfinder.data.ai

import kotlinx.serialization.Serializable
import java.util.Locale

/*
 * AUTO FREE CLOUD RECOVERY — pemulihan otomatis AI cloud GRATIS.
 *
 * - Status tiap penyedia (kuota habis, batas kecepatan, autentikasi gagal, sukses terakhir) disimpan di HP
 *   dan dipakai bersama oleh sinkronisasi promo, chatbot, dan pekerja pemulihan.
 * - Jeda percobaan ulang naik eksponensial (x2 tiap kegagalan beruntun, ada batas atas). Pemeriksaan ulang
 *   memakai request NYATA berikutnya setelah jeda habis, bukan ping terpisah yang membuang kuota.
 * - Penyedia hanya dipakai bila lolos [FreeTierValidator] tepat sebelum request. Tidak pernah ada fallback
 *   ke layanan berbayar, billing otomatis, atau upgrade otomatis.
 * - Jika semua penyedia gratis tidak tersedia → Offline Degraded Mode ([CloudMode.DEGRADED_OFFLINE]).
 *
 * File ini tanpa API Android supaya seluruh skenario bisa diuji di JVM.
 */

/** Cache status pemulihan satu penyedia. */
@Serializable
data class ProviderHealth(
    /** [CostSignal.name] kegagalan terakhir ("" = sehat). */
    val lastSignal: String = "",
    val lastReason: String = "",
    /** Kegagalan beruntun; dasar backoff eksponensial. Kembali 0 setelah satu jawaban sukses. */
    val failures: Int = 0,
    /** Kapan penyedia mulai bermasalah (mis. kuota habis) dalam rangkaian kegagalan ini. */
    val firstFailureAtMillis: Long = 0L,
    val lastFailureAtMillis: Long = 0L,
    /** Jangan kirim request ke penyedia ini sebelum waktu ini. */
    val retryAtMillis: Long = 0L,
    val lastSuccessAtMillis: Long = 0L
) {
    val isHealthy: Boolean get() = failures == 0
}

/** Hasil Free Tier Validator. */
data class TierCheck(val allowed: Boolean, val reason: String) {
    companion object {
        val OK = TierCheck(true, "Gratis tervalidasi")
    }
}

/**
 * FREE TIER VALIDATOR: SEMUA penyedia lewat sini tepat sebelum request.
 * Harga tidak diketahui, butuh billing/akun, atau validasi kedaluwarsa → ditolak.
 */
object FreeTierValidator {
    fun check(state: FreeAiGuardState, provider: AiProviderId, nowMillis: Long): TierCheck {
        val route = provider.costRoute ?: return TierCheck(false, "Bukan penyedia AI cloud")
        state.blockFor(provider)?.let { return TierCheck(false, "Dinonaktifkan: ${it.reason}") }
        return when (route) {
            CostRoute.FIREBASE_SPARK_ONLY -> when {
                !state.firebaseNoBillingConfirmed ->
                    TierCheck(false, "Paket Spark (tanpa billing) belum dipastikan pemilik proyek")
                FreeAiPolicy.firebaseCallsUsedToday(state, nowMillis) >= FreeAiPolicy.FIREBASE_DAILY_CAP ->
                    TierCheck(false, "Batas aman harian Firebase tercapai, pulih tengah malam Pasifik")
                else -> TierCheck.OK
            }
            CostRoute.KEYLESS_GATEWAY -> GatewayPolicy.check(state.gateway, nowMillis)
            CostRoute.KEYLESS_NO_ACCOUNT -> {
                val fingerprint = state.catalogFingerprints[provider.modelId]
                when {
                    fingerprint == null ->
                        TierCheck(false, "Status gratis belum divalidasi (katalog belum dicek)")
                    !FreeAiPolicy.isFreeFingerprint(fingerprint) ->
                        TierCheck(false, "Harga/tier tidak diketahui atau berbayar ($fingerprint)")
                    nowMillis - state.lastCatalogSuccessMillis > FreeAiPolicy.CATALOG_MAX_AGE_MS ->
                        TierCheck(false, "Validasi gratis kedaluwarsa, menunggu cek katalog")
                    else -> TierCheck.OK
                }
            }
        }
    }

    /** Host request keyless yang sudah disetujui; selain ini ditolak sebelum keluar HP. */
    fun isFreeHost(host: String): Boolean = host.lowercase(Locale.ROOT) in FreeAiPolicy.KEYLESS_HOSTS
}

enum class CloudMode {
    /** Ada AI cloud gratis yang siap sekarang. */
    READY,

    /** Semua sedang jeda singkat (≤ [FreeAiPolicy.MAX_CHAT_WAIT_MS]); AI menunggu. */
    WAITING,

    /** Semua AI cloud gratis tidak tersedia: aplikasi tetap jalan tanpa AI generatif. */
    DEGRADED_OFFLINE,

    /** Pengguna sendiri memilih AI Offline. */
    OFFLINE_BY_CHOICE
}

data class CloudStatus(
    val mode: CloudMode,
    val readyProviders: List<AiProviderId>,
    /** Kapan paling cepat ada penyedia gratis yang boleh dicoba lagi (null = tidak ada yang bisa ditunggu). */
    val nextRetryAtMillis: Long?,
    val message: String
)

object FreeAiRecovery {

    /** Batas atas jeda per jenis sinyal (backoff eksponensial tidak melewati ini, kecuali server minta lebih lama). */
    fun maxBackoffMs(signal: CostSignal): Long = when (signal) {
        CostSignal.RATE_LIMITED -> 10L * 60 * 1000
        CostSignal.FREE_QUOTA_EXHAUSTED -> 6L * 60 * 60 * 1000
        CostSignal.TRANSIENT -> 30L * 60 * 1000
        CostSignal.AUTH_FAILED -> 12L * 60 * 60 * 1000
        else -> 0L
    }

    /**
     * Jeda sebelum penyedia boleh dicoba lagi setelah kegagalan ke-[failures] (1 = pertama).
     * Kuota harian Gemini gratis pulih tengah malam Pasifik, jadi langsung menunggu sampai saat itu.
     */
    fun backoffMs(verdict: CostVerdict, provider: AiProviderId, failures: Int, nowMillis: Long): Long {
        if (verdict.signal == CostSignal.FREE_QUOTA_EXHAUSTED && provider.costRoute == CostRoute.FIREBASE_SPARK_ONLY) {
            return FreeAiPolicy.nextPacificMidnightMillis(nowMillis) - nowMillis
        }
        val base = FreeAiPolicy.cooldownFor(verdict.signal, provider)
        if (base <= 0L) return 0L
        val exponent = (failures - 1).coerceIn(0, 16)
        val cap = maxBackoffMs(verdict.signal)
        val exponential = (base shl exponent).coerceAtMost(cap).coerceAtLeast(base)
        val serverWait = verdict.retryAfterMs ?: 0L
        return maxOf(exponential, serverWait)
    }

    /**
     * Catat kegagalan. Sinyal biaya/model tidak tersedia → blokir (zero payment protection).
     * Sinyal tunggu → catat waktu mulai bermasalah dan jadwal coba lagi dengan backoff eksponensial.
     */
    fun recordFailure(
        state: FreeAiGuardState,
        provider: AiProviderId,
        verdict: CostVerdict,
        nowMillis: Long
    ): FreeAiGuardState {
        FreeAiPolicy.blockSourceFor(verdict, provider)?.let { source ->
            return FreeAiPolicy.block(state, provider, verdict.reason, source, nowMillis)
        }
        if (verdict.signal == CostSignal.NONE) return state
        val previous = state.healthFor(provider)
        val failures = previous.failures + 1
        val next = previous.copy(
            lastSignal = verdict.signal.name,
            lastReason = verdict.reason.take(160),
            failures = failures,
            firstFailureAtMillis = if (previous.failures == 0) nowMillis else previous.firstFailureAtMillis,
            lastFailureAtMillis = nowMillis,
            retryAtMillis = nowMillis + backoffMs(verdict, provider, failures, nowMillis)
        )
        return state.copy(health = state.health + (provider.name to next))
    }

    /** Jawaban gratis berhasil: penyedia pulih, backoff direset. */
    fun recordSuccess(state: FreeAiGuardState, provider: AiProviderId, nowMillis: Long): FreeAiGuardState =
        state.copy(health = state.health + (provider.name to ProviderHealth(lastSuccessAtMillis = nowMillis)))

    /**
     * Kapan penyedia boleh dicoba (jeda tersimpan, jatah bersama keyless, batas harian Firebase).
     * [keylessGateAtMillis] = [KeylessRateGate.nextAllowedAtMillis].
     */
    fun readyAtMillis(state: FreeAiGuardState, provider: AiProviderId, nowMillis: Long, keylessGateAtMillis: Long): Long {
        var at = state.healthFor(provider).retryAtMillis
        when (provider.costRoute) {
            CostRoute.KEYLESS_NO_ACCOUNT -> at = maxOf(at, keylessGateAtMillis)
            CostRoute.KEYLESS_GATEWAY -> at = maxOf(at, GatewayPolicy.readyAtMillis(state.gateway, nowMillis))
            CostRoute.FIREBASE_SPARK_ONLY ->
                if (FreeAiPolicy.firebaseCallsUsedToday(state, nowMillis) >= FreeAiPolicy.FIREBASE_DAILY_CAP) {
                    at = maxOf(at, FreeAiPolicy.nextPacificMidnightMillis(nowMillis))
                }
            null -> Unit
        }
        return at
    }

    /** Lolos validator DAN tidak sedang jeda. */
    fun isReady(state: FreeAiGuardState, provider: AiProviderId, nowMillis: Long, keylessGateAtMillis: Long): Boolean =
        FreeTierValidator.check(state, provider, nowMillis).allowed &&
            nowMillis >= readyAtMillis(state, provider, nowMillis, keylessGateAtMillis)

    /**
     * Penyedia yang tervalidasi gratis (abaikan jeda), urut antrean. Firebase yang hanya terkena batas
     * harian tetap dihitung karena pulih sendiri tengah malam Pasifik.
     */
    fun validatedQueue(queue: List<AiProviderId>, state: FreeAiGuardState, nowMillis: Long): List<AiProviderId> =
        queue.filter { provider ->
            val dailyCapOnly = provider.costRoute == CostRoute.FIREBASE_SPARK_ONLY && state.firebaseAllowed()
            dailyCapOnly || FreeTierValidator.check(state, provider, nowMillis).allowed
        }

    fun nextRetryAt(queue: List<AiProviderId>, state: FreeAiGuardState, nowMillis: Long, keylessGateAtMillis: Long): Long? =
        validatedQueue(queue, state, nowMillis)
            .minOfOrNull { maxOf(nowMillis, readyAtMillis(state, it, nowMillis, keylessGateAtMillis)) }

    /** Ringkasan untuk UI dan keputusan Offline Degraded Mode. Murah: tanpa jaringan. */
    fun cloudStatus(
        state: FreeAiGuardState,
        selected: AiProviderId,
        nowMillis: Long,
        keylessGateAtMillis: Long
    ): CloudStatus {
        if (selected == AiProviderId.AI_OFFLINE) {
            return CloudStatus(CloudMode.OFFLINE_BY_CHOICE, emptyList(), null, "AI Offline dipilih: AI cloud tidak dipakai.")
        }
        val queue = FreeAiPolicy.freeQueue(selected, state)
        val ready = queue.filter { isReady(state, it, nowMillis, keylessGateAtMillis) }
        if (ready.isNotEmpty()) {
            return CloudStatus(CloudMode.READY, ready, nowMillis, "AI cloud gratis siap (${ready.size}).")
        }
        val next = nextRetryAt(queue, state, nowMillis, keylessGateAtMillis)
        return if (next != null && next - nowMillis <= FreeAiPolicy.MAX_CHAT_WAIT_MS) {
            CloudStatus(CloudMode.WAITING, emptyList(), next, "AI cloud gratis sedang jeda singkat.")
        } else {
            CloudStatus(
                CloudMode.DEGRADED_OFFLINE,
                emptyList(),
                next,
                "AI cloud gratis sedang tidak tersedia. Berita tersimpan, cache AI, dan terjemahan ML Kit tetap jalan; " +
                    "permintaan AI disimpan di antrean tanpa biaya."
            )
        }
    }
}

// ---------------------------------------------------------------- antrean permintaan AI yang aman

@Serializable
data class QueuedAiRequest(
    val id: String,
    val prompt: String,
    val createdAtMillis: Long,
    val attempts: Int = 0,
    val answer: String = "",
    val answeredBy: String = "",
    val answeredAtMillis: Long = 0L,
    val failedReason: String = ""
) {
    val isPending: Boolean get() = answer.isBlank() && failedReason.isBlank()
    val isAnswered: Boolean get() = answer.isNotBlank()
}

sealed interface EnqueueResult {
    data class Queued(val state: FreeAiGuardState, val request: QueuedAiRequest) : EnqueueResult
    data class AlreadyQueued(val request: QueuedAiRequest) : EnqueueResult
    data class Rejected(val reason: String) : EnqueueResult
}

/**
 * Antrean permintaan AI "aman": hanya teks pertanyaan singkat, tanpa kredensial, dibatasi jumlah, umur,
 * dan jumlah percobaan. Diproses hanya saat AI cloud gratis pulih.
 */
object SafeAiQueue {
    const val MAX_PENDING = 10
    const val MAX_PROMPT_CHARS = 1_000
    const val MAX_ATTEMPTS = 4
    const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    private val SECRET_PATTERNS = listOf(
        Regex("(?i)\\b(password|passwd|kata ?sandi|pin|otp|cvv|api[_ -]?key|token|secret)\\b\\s*[:=]"),
        Regex("\\b(?:\\d[ -]?){13,19}\\b"), // nomor kartu
        Regex("(?i)\\b(sk|pk|ghp|gho|xox[bp])[-_][A-Za-z0-9]{12,}"),
        Regex("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}")
    )

    fun looksSensitive(prompt: String): Boolean = SECRET_PATTERNS.any { it.containsMatchIn(prompt) }

    private fun normalize(prompt: String): String =
        prompt.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()

    fun enqueue(state: FreeAiGuardState, prompt: String, nowMillis: Long, id: String): EnqueueResult {
        val clean = prompt.trim()
        if (clean.isBlank()) return EnqueueResult.Rejected("Pertanyaan kosong")
        if (clean.length > MAX_PROMPT_CHARS) return EnqueueResult.Rejected("Pertanyaan terlalu panjang untuk antrean")
        if (looksSensitive(clean)) return EnqueueResult.Rejected("Pertanyaan berisi data sensitif, tidak disimpan")
        val pruned = prune(state.aiQueue, nowMillis)
        pruned.firstOrNull { it.isPending && normalize(it.prompt) == normalize(clean) }
            ?.let { return EnqueueResult.AlreadyQueued(it) }
        if (pruned.count { it.isPending } >= MAX_PENDING) return EnqueueResult.Rejected("Antrean penuh ($MAX_PENDING)")
        val request = QueuedAiRequest(id = id, prompt = clean, createdAtMillis = nowMillis)
        return EnqueueResult.Queued(state.copy(aiQueue = pruned + request), request)
    }

    fun prune(queue: List<QueuedAiRequest>, nowMillis: Long): List<QueuedAiRequest> =
        queue.filter { nowMillis - it.createdAtMillis <= MAX_AGE_MS }

    fun pending(state: FreeAiGuardState): List<QueuedAiRequest> = state.aiQueue.filter { it.isPending }

    fun markAnswered(state: FreeAiGuardState, id: String, answer: String, by: String, nowMillis: Long): FreeAiGuardState =
        state.copy(aiQueue = state.aiQueue.map {
            if (it.id == id) it.copy(answer = answer, answeredBy = by, answeredAtMillis = nowMillis, attempts = it.attempts + 1) else it
        })

    fun markAttemptFailed(state: FreeAiGuardState, id: String, reason: String): FreeAiGuardState =
        state.copy(aiQueue = state.aiQueue.map {
            if (it.id != id) {
                it
            } else {
                val attempts = it.attempts + 1
                it.copy(attempts = attempts, failedReason = if (attempts >= MAX_ATTEMPTS) reason.ifBlank { "Gagal" } else "")
            }
        })

    /** Hapus entri yang sudah ditampilkan ke pengguna. */
    fun remove(state: FreeAiGuardState, ids: Set<String>): FreeAiGuardState =
        state.copy(aiQueue = state.aiQueue.filterNot { it.id in ids })
}

// ---------------------------------------------------------------- cache jawaban AI

@Serializable
data class CachedAiAnswer(
    val key: String,
    val prompt: String,
    val answer: String,
    val provider: String,
    val atMillis: Long
)

/** Cache jawaban AI cloud. Saat cloud tidak tersedia, jawaban lama ditampilkan JUJUR sebagai jawaban tersimpan. */
object AiAnswerCache {
    const val MAX_ENTRIES = 30
    const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
    const val MAX_ANSWER_CHARS = 4_000

    fun key(prompt: String): String =
        prompt.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    fun lookup(state: FreeAiGuardState, prompt: String, nowMillis: Long): CachedAiAnswer? {
        val k = key(prompt)
        if (k.isBlank()) return null
        return state.answerCache.lastOrNull { it.key == k && nowMillis - it.atMillis <= MAX_AGE_MS }
    }

    fun put(state: FreeAiGuardState, prompt: String, answer: String, provider: String, nowMillis: Long): FreeAiGuardState {
        val k = key(prompt)
        if (k.isBlank() || answer.isBlank() || SafeAiQueue.looksSensitive(prompt)) return state
        val entry = CachedAiAnswer(k, prompt.take(SafeAiQueue.MAX_PROMPT_CHARS), answer.take(MAX_ANSWER_CHARS), provider, nowMillis)
        val kept = state.answerCache.filter { it.key != k && nowMillis - it.atMillis <= MAX_AGE_MS }
        return state.copy(answerCache = (kept + entry).takeLast(MAX_ENTRIES))
    }
}
