package id.hpdealfinder.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import id.hpdealfinder.core.TextCore
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.InstantClassifier
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.PostJudge
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.PromoPeriod
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.SourceLink
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.data.search.PromoSearch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "FreeAiRouter"
private const val POLLINATIONS_POST_URL = "https://text.pollinations.ai/"

/** Model Gemini lewat Firebase AI Logic (sama dengan model cadangan chatbot). */
private const val FIREBASE_EXTRACTION_MODEL = "gemini-3.5-flash-lite"
private const val FIREBASE_TIMEOUT_MS = 20_000L

/** Maksimal penyedia AI cloud yang dicoba per permintaan sebelum jatuh ke AI Offline. */
private const val MAX_REMOTE_ATTEMPTS = 3

/** Batas total waktu per permintaan agar sinkronisasi tidak macet saat semua AI lambat. */
private const val REQUEST_BUDGET_MS = 60_000L

/** Jatah jawaban per postingan; satu entri JSON lengkap sekitar 200-300 token. */
private const val TOKENS_PER_POST = 330

/** Setelah sekian kegagalan jaringan beruntun, AI jarak jauh diistirahatkan sebentar. */
private const val CIRCUIT_FAILURE_THRESHOLD = 6
private const val CIRCUIT_OPEN_MS = 120_000L

/** Paling banyak sekian postingan per permintaan AI. */
internal const val MAX_BATCH = 6

/** Cuplikan teks asli di kartu; layar detail menampilkannya utuh. */
private const val MAX_EXCERPT_CHARS = 500

private const val OFFLINE_BADGE = "Dijawab oleh AI Offline v1.0"

enum class AiProviderId(
    val modelId: String,
    val label: String,
    val isRemote: Boolean
) {
    AUTO(
        modelId = "auto",
        label = "AI: Auto (Gratis)",
        isRemote = false
    ),
    AI_1(
        modelId = "openai",
        label = "AI-1: OpenAI Fast",
        isRemote = true
    ),
    AI_2(
        modelId = "gemini",
        label = "AI-2: Gemini (Pollinations)",
        isRemote = true
    ),
    AI_3(
        modelId = "qwen",
        label = "AI-3: Qwen",
        isRemote = true
    ),
    AI_4(
        modelId = "deepseek",
        label = "AI-4: DeepSeek",
        isRemote = true
    ),
    AI_5(
        modelId = "llama",
        label = "AI-5: Llama",
        isRemote = true
    ),
    AI_6(
        modelId = "mistral",
        label = "AI-6: Mistral",
        isRemote = true
    ),
    AI_7(
        modelId = "openai-large",
        label = "AI-7: OpenAI Large",
        isRemote = true
    ),
    AI_8(
        modelId = "searchgpt",
        label = "AI-8: SearchGPT",
        isRemote = true
    ),
    AI_9(
        modelId = "firebase-gemini",
        label = "AI-9: Gemini Cloud (Firebase)",
        isRemote = true
    ),
    AI_10(
        modelId = "kilo-gateway",
        label = "AI-10: Kilo Gratis",
        isRemote = true
    ),
    AI_OFFLINE(
        modelId = "offline",
        label = "AI Offline (Lokal)",
        isRemote = false
    );

    companion object {
        /**
         * Urutan dasar Auto: gerbang Kilo (jatah per jamnya paling longgar, hanya bila disetujui pengguna), dua model
         * Pollinations tercepat, lalu Gemini via Firebase (hanya jika pengguna sudah memastikan proyeknya tanpa
         * billing), lalu sisa model Pollinations.
         * Antrean nyata selalu disaring [FreeAiPolicy.freeQueue].
         */
        val REMOTE_PRIORITY_QUEUE = listOf(AI_10, AI_1, AI_2, AI_9, AI_3, AI_4, AI_5, AI_6, AI_7, AI_8)

        fun fromName(name: String?): AiProviderId {
            if (name.isNullOrBlank()) return AUTO
            entries.firstOrNull { it.name == name || it.modelId == name || it.label == name }?.let { return it }
            return when (name.uppercase(Locale.ROOT)) {
                "POLLINATIONS" -> AUTO
                "LOCAL_ONLY" -> AI_OFFLINE
                else -> AUTO
            }
        }
    }
}

data class FreeAiConfig(
    val preferredProvider: AiProviderId = AiProviderId.AUTO
)

/** Postingan yang sudah digolongkan di HP dan siap dibaca AI. */
data class ClassifiedPost(val post: RawThreadPost, val local: LocalClassificationResult)

data class ExtractionOutcome(
    val item: PromoItem,
    val providerUsed: String
)

/**
 * Router ekstraksi Multi-AI, dikunci ke AI cloud GRATIS saja.
 * - AI-1..AI-8: Pollinations tanpa akun/API key (hanya POST JSON, tanpa cadangan GET). Klien HTTP-nya
 *   dijaga [FreeOnlyInterceptor]: hanya host gratis, tanpa kredensial, redirect ke host lain diputus.
 *   Semua request tanpa akun berbagi [KeylessRateGate] (1 per 45 detik, batas gratis per jaringan).
 * - Model yang tidak ada di katalog gratis tanpa akun, atau dijawab "model tidak tersedia" (404),
 *   dinonaktifkan otomatis dan aktif sendiri lagi bila katalog kembali mencantumkannya gratis.
 * - AI-10: gerbang Kilo ([FreeGateway]), HANYA setelah pengguna menyetujui teks postingan publik dikirim ke sana, dan
 *   hanya model yang semua harganya tertulis nol.
 * - AI-9: Gemini lewat Firebase, HANYA setelah pengguna memastikan proyek Firebase di paket Spark
 *   (tanpa billing) dan maksimal [FreeAiPolicy.FIREBASE_DAILY_CAP] panggilan per hari.
 * - Sinyal berbayar (HTTP 402, butuh akun, error billing, katalog berubah, redirect aneh) →
 *   penyedia dinonaktifkan otomatis dan disimpan; hanya pengguna yang bisa mengaktifkannya lagi.
 * - Kuota gratis habis ("Free limit reached", HTTP 402/429) / gangguan → menunggu sesuai waktu yang
 *   disebut server (cooldown), BUKAN dianggap tagihan. Tidak ada fallback berbayar:
 *   jika tidak ada AI gratis yang siap, postingan memakai AI Offline dan diperkaya ulang nanti.
 * - Beberapa postingan dibaca dalam satu permintaan ([PromoReader]), dan setiap jawaban dicocokkan ke teks aslinya.
 * - Postingan dari akun pribadi pengguna (beranda, yang diikuti, profil) dan berita tidak pernah dikirim ke AI cloud.
 * - Maksimal [MAX_REMOTE_ATTEMPTS] penyedia per permintaan dan batas waktu [REQUEST_BUDGET_MS].
 */
class FreeAiRouter(
    private val guardStore: FreeAiGuardStore = InMemoryFreeAiGuardStore(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** Klien keyless yang dijaga [FreeOnlyInterceptor]. Tes menyisipkan penjawab palsu DI BELAKANG penjaga. */
    private val client: OkHttpClient = FreeAiHttp.keylessClient(),
    private val gateway: FreeGateway = FreeGateway(guardStore, clock)
) {

    /** Firebase tidak terkonfigurasi di build ini: jangan dicoba lagi selama sesi. */
    @Volatile
    private var firebaseUnavailable = false
    private val consecutiveFailures = AtomicInteger(0)
    private val remoteBlockedUntil = AtomicLong(0L)
    private val catalogCheckInFlight = AtomicBoolean(false)

    suspend fun extractStructuredPromo(
        rawPost: RawThreadPost,
        localClassification: LocalClassificationResult,
        config: FreeAiConfig,
        allowRemoteAi: Boolean = true
    ): ExtractionOutcome {
        val answered = if (allowRemoteAi) extractBatch(listOf(ClassifiedPost(rawPost, localClassification)), config) else emptyList()
        return answered.firstOrNull() ?: offlineOutcome(rawPost, localClassification)
    }

    /** Berapa postingan dibaca sekaligus. Pollinations membatasi panjang jawabannya, jadi lebih sedikit. */
    private fun batchSize(provider: AiProviderId): Int = if (provider.costRoute == CostRoute.KEYLESS_NO_ACCOUNT) 3 else MAX_BATCH

    /**
     * Baca beberapa postingan dalam satu permintaan AI. Yang dikembalikan hanya yang benar-benar dibaca AI; sisanya
     * tetap memakai hasil AI Offline dan dicoba lagi pada sinkronisasi berikutnya.
     */
    suspend fun extractBatch(posts: List<ClassifiedPost>, config: FreeAiConfig): List<ExtractionOutcome> = withContext(Dispatchers.IO) {
        val sendable = posts.filterNot { isPrivate(it.post) }
        if (sendable.isEmpty() || config.preferredProvider == AiProviderId.AI_OFFLINE) return@withContext emptyList()

        refreshCatalogIfDue()
        val queue = buildPriorityQueue(config.preferredProvider, guardStore.readGuard())
        if (queue.isEmpty()) {
            Log.i(TAG, "Tidak ada AI cloud gratis yang aktif; memakai AI Offline sambil menunggu")
            return@withContext emptyList()
        }

        val startedAt = clock()
        var attempts = 0
        val remoteBlocked = startedAt < remoteBlockedUntil.get()
        if (remoteBlocked) {
            Log.i(TAG, "AI jarak jauh sedang diistirahatkan; memakai AI Offline")
        }
        for (provider in if (remoteBlocked) emptyList() else queue) {
            val now = clock()
            if (attempts >= MAX_REMOTE_ATTEMPTS) break
            if (now - startedAt > REQUEST_BUDGET_MS) break
            // FREE TIER VALIDATOR + jeda pemulihan, dibaca ulang tiap penyedia (status bisa berubah di tengah sinkronisasi).
            val guard = guardStore.readGuard()
            if (!FreeTierValidator.check(guard, provider, now).allowed) continue
            if (now < FreeAiRecovery.readyAtMillis(guard, provider, now, KeylessRateGate.nextAllowedAtMillis())) continue

            val batch = sendable.take(batchSize(provider))
            val result = when (provider.costRoute) {
                CostRoute.FIREBASE_SPARK_ONLY -> callFirebaseGemini(provider, batch)
                CostRoute.KEYLESS_GATEWAY -> callGateway(batch)
                else -> callKeyless(provider, batch)
            }
            if (result.skipped) continue
            attempts++

            if (result.entries.isNotEmpty()) {
                consecutiveFailures.set(0)
                guardStore.updateGuard { FreeAiRecovery.recordSuccess(it, provider, clock()) }
                val badge = "Dijawab oleh ${provider.label}"
                return@withContext result.entries.mapNotNull { (number, entry) ->
                    batch.getOrNull(number - 1)?.let { (post, local) ->
                        ExtractionOutcome(buildItem(post, local, PromoReader.facts(entry, post), badge), badge)
                    }
                }
            }

            applyVerdict(provider, result.verdict)
            if (result.verdict.signal == CostSignal.TRANSIENT &&
                consecutiveFailures.incrementAndGet() >= CIRCUIT_FAILURE_THRESHOLD
            ) {
                remoteBlockedUntil.set(clock() + CIRCUIT_OPEN_MS)
                consecutiveFailures.set(0)
                Log.w(TAG, "Terlalu banyak kegagalan AI beruntun; jeda ${CIRCUIT_OPEN_MS / 1000} detik")
                break
            }
        }
        emptyList()
    }

    /** Beranda, yang diikuti, dan profil bisa memuat postingan akun terkunci; berita hanya boleh ditampilkan. */
    private fun isPrivate(post: RawThreadPost): Boolean =
        post.sourceChannel in MallHuntConstants.PERSONAL_CHANNELS || post.sourceChannel == NewsFeed.CHANNEL

    /** Antrean penyedia yang boleh dipakai menurut aturan gratis (bawaan: AI-9 terkunci). */
    fun buildPriorityQueue(
        selected: AiProviderId,
        guard: FreeAiGuardState = FreeAiGuardState()
    ): List<AiProviderId> = FreeAiPolicy.freeQueue(selected, guard)

    fun extractOfflineInstant(
        rawPost: RawThreadPost,
        localClassification: LocalClassificationResult
    ): PromoItem {
        return extractLocallyWithoutExternalApi(rawPost, localClassification)
            .copy(aiSourceLabel = OFFLINE_BADGE)
    }

    /** Waktu siap tercepat penyedia gratis tervalidasi (null = tidak ada yang bisa ditunggu). */
    suspend fun nextFreeSlotAt(selected: AiProviderId): Long? {
        val guard = guardStore.readGuard()
        val queue = buildPriorityQueue(selected, guard)
            .filterNot { it == AiProviderId.AI_9 && firebaseUnavailable }
        return FreeAiRecovery.nextRetryAt(queue, guard, clock(), KeylessRateGate.nextAllowedAtMillis())
    }

    private fun offlineOutcome(rawPost: RawThreadPost, local: LocalClassificationResult): ExtractionOutcome {
        val offlineItem = extractLocallyWithoutExternalApi(rawPost, local)
        return ExtractionOutcome(
            item = offlineItem.copy(aiSourceLabel = OFFLINE_BADGE),
            providerUsed = OFFLINE_BADGE
        )
    }

    private suspend fun applyVerdict(provider: AiProviderId, verdict: CostVerdict) {
        val now = clock()
        val after = guardStore.updateGuard { FreeAiRecovery.recordFailure(it, provider, verdict, now) }
        if (after.isBlocked(provider)) {
            Log.w(TAG, "${provider.label} dinonaktifkan otomatis: ${verdict.reason}")
            return
        }
        // Batas kecepatan gratis keyless berlaku per JARINGAN untuk semua model: semua ikut menunggu selama
        // waktu yang diminta server. (Backoff eksponensial penyedia ini sendiri tersimpan di healthFor.)
        if (provider.costRoute == CostRoute.KEYLESS_NO_ACCOUNT && verdict.signal == CostSignal.RATE_LIMITED) {
            KeylessRateGate.holdUntil(now + (verdict.retryAfterMs ?: FreeAiPolicy.KEYLESS_MIN_INTERVAL_MS))
        }
    }

    // ---------------------------------------------------------------- katalog (deteksi perubahan)

    /**
     * Cek katalog model Pollinations dan Kilo paling sering tiap [FreeAiPolicy.CATALOG_CHECK_INTERVAL_MS].
     * Model yang berubah jadi butuh tier/akun/bayar dinonaktifkan otomatis.
     * @return true jika ada katalog yang berhasil dibaca dan diterapkan.
     */
    suspend fun refreshCatalogIfDue(force: Boolean = false): Boolean {
        val gatewayRead = gateway.refreshCatalogIfDue(force)
        return refreshPollinationsCatalog(force) || gatewayRead
    }

    private suspend fun refreshPollinationsCatalog(force: Boolean): Boolean {
        if (!force && !FreeAiPolicy.isCatalogCheckDue(guardStore.readGuard(), clock())) return false
        if (!catalogCheckInFlight.compareAndSet(false, true)) return false
        return try {
            val fetched = withContext(Dispatchers.IO) { fetchCatalog() }
            val now = clock()
            guardStore.updateGuard { state ->
                when (fetched) {
                    is CatalogFetch.Models -> FreeAiPolicy.applyCatalog(state, fetched.models, now)
                    is CatalogFetch.Refused -> FreeAiPolicy.blockAllKeyless(state, fetched.reason, now)
                    CatalogFetch.Unavailable -> FreeAiPolicy.catalogCheckFailed(state, now)
                }
            }
            fetched is CatalogFetch.Models
        } finally {
            catalogCheckInFlight.set(false)
        }
    }

    private sealed interface CatalogFetch {
        data class Models(val models: List<CatalogModel>) : CatalogFetch
        data class Refused(val reason: String) : CatalogFetch
        data object Unavailable : CatalogFetch
    }

    private fun fetchCatalog(): CatalogFetch = try {
        val req = Request.Builder()
            .url(FreeAiPolicy.POLLINATIONS_CATALOG_URL)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) {
                PollinationsCatalog.parse(body)?.let { CatalogFetch.Models(it) } ?: CatalogFetch.Unavailable
            } else {
                val verdict = FreeAiPolicy.classifyHttp(resp.code, body, keyless = true)
                if (verdict.signal == CostSignal.PAYMENT_REQUIRED) {
                    CatalogFetch.Refused("Katalog: ${verdict.reason}")
                } else {
                    CatalogFetch.Unavailable
                }
            }
        }
    } catch (e: FreeOnlyViolationException) {
        CatalogFetch.Refused("Katalog dialihkan: ${e.message}")
    } catch (e: Exception) {
        Log.w(TAG, "Katalog AI gratis belum bisa dicek: ${e.message}")
        CatalogFetch.Unavailable
    }

    // ---------------------------------------------------------------- panggilan penyedia

    private data class RemoteResult(
        /** Entri per nomor postingan (mulai 1). */
        val entries: Map<Int, JSONObject> = emptyMap(),
        val verdict: CostVerdict = CostVerdict.OK,
        /** Tidak ada request yang dikirim (terkunci/batas harian): tidak dihitung sebagai percobaan. */
        val skipped: Boolean = false
    )

    /**
     * Satu request POST ke AI tanpa akun. Tidak ada cadangan GET: prompt tidak pernah ditaruh di URL,
     * dan batas gratis (1 jawaban/45 detik per jaringan) tidak dihabiskan dua kali.
     */
    private suspend fun callKeyless(provider: AiProviderId, batch: List<ClassifiedPost>): RemoteResult {
        val guard = guardStore.readGuard()
        if (!FreeTierValidator.check(guard, provider, clock()).allowed) return RemoteResult(skipped = true)
        if (!KeylessRateGate.tryAcquire(clock())) {
            // Jatah gratis bersama sedang dipakai: postingan ini menunggu sinkronisasi berikutnya.
            return RemoteResult(skipped = true)
        }
        val model = guard.requestModelFor(provider)
        return tryPostPollinations(provider, model, promptFor(batch), batch.size)
    }

    private fun promptFor(batch: List<ClassifiedPost>): String = PromoReader.userPrompt(batch.map { it.post }, clock())

    private suspend fun callGateway(batch: List<ClassifiedPost>): RemoteResult {
        val reply = gateway.complete(
            messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", PromoReader.SYSTEM_PROMPT))
                .put(JSONObject().put("role", "user").put("content", promptFor(batch))),
            maxTokens = 250 + TOKENS_PER_POST * batch.size,
            temperature = 0.1,
            wantJson = true,
            accept = { PromoReader.parse(it, batch.size).isNotEmpty() }
        )
        return when (reply) {
            is FreeGateway.Reply.Text -> RemoteResult(entries = PromoReader.parse(reply.text, batch.size))
            is FreeGateway.Reply.Failed -> RemoteResult(verdict = reply.verdict)
            FreeGateway.Reply.Skipped -> RemoteResult(skipped = true)
        }
    }

    /**
     * Cadangan di luar Pollinations: Gemini lewat Firebase AI Logic. Hanya jalan jika Firebase
     * terkonfigurasi, pengguna sudah memastikan paket Spark (tanpa billing), dan jatah harian aman
     * masih ada. Jatah dipesan SEBELUM request dikirim.
     */
    private suspend fun callFirebaseGemini(provider: AiProviderId, batch: List<ClassifiedPost>): RemoteResult {
        if (firebaseUnavailable) return RemoteResult(skipped = true)
        val firebaseReady = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (!firebaseReady) {
            // Tanpa konfigurasi Firebase, jangan coba lagi selama sesi ini.
            firebaseUnavailable = true
            return RemoteResult(skipped = true)
        }
        val now = clock()
        var reserved = false
        val after = guardStore.updateGuard { state ->
            val (next, ok) = FreeAiPolicy.reserveFirebaseCall(state, now)
            reserved = ok
            next
        }
        if (!reserved) {
            // Terkunci atau batas aman harian tercapai (pulih tengah malam Pasifik, lihat FreeAiRecovery).
            Log.i(TAG, "${provider.label} dilewati: ${FreeTierValidator.check(after, provider, now).reason}")
            return RemoteResult(skipped = true)
        }

        return try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = FIREBASE_EXTRACTION_MODEL,
                generationConfig = generationConfig {
                    temperature = 0.1f
                    maxOutputTokens = 250 + TOKENS_PER_POST * batch.size
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(PromoReader.SYSTEM_PROMPT) }
            )
            val response = withTimeout(FIREBASE_TIMEOUT_MS) { model.generateContent(promptFor(batch)) }
            val entries = PromoReader.parse(response.text.orEmpty(), batch.size)
            if (entries.isNotEmpty()) {
                RemoteResult(entries = entries)
            } else {
                RemoteResult(verdict = CostVerdict(CostSignal.TRANSIENT, "Jawaban Gemini tidak bisa dipakai"))
            }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "${provider.label} timeout")
            RemoteResult(verdict = CostVerdict(CostSignal.TRANSIENT, "Timeout"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededException) {
            Log.w(TAG, "${provider.label} kuota gratis habis", e)
            RemoteResult(verdict = CostVerdict(CostSignal.FREE_QUOTA_EXHAUSTED, "Kuota gratis Gemini habis"))
        } catch (e: Exception) {
            Log.w(TAG, "${provider.label} error: ${e.message}")
            RemoteResult(verdict = FreeAiPolicy.classifyError(e::class.java.name, e.message))
        }
    }

    private fun tryPostPollinations(provider: AiProviderId, model: String, prompt: String, count: Int): RemoteResult {
        return try {
            val payload = JSONObject().apply {
                put("model", model)
                put("jsonMode", true)
                put("temperature", 0.1)
                // Jangan tampilkan isi postingan pengguna di feed publik penyedia.
                put("private", true)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", PromoReader.SYSTEM_PROMPT)
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    })
                })
            }

            val req = Request.Builder()
                .url(POLLINATIONS_POST_URL)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/plain")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp -> readPollinationsResponse(provider, count, resp) }
        } catch (e: FreeOnlyViolationException) {
            RemoteResult(verdict = CostVerdict(CostSignal.PAYMENT_REQUIRED, e.message.orEmpty()))
        } catch (e: java.io.IOException) {
            Log.w(TAG, "${provider.label} POST network error: ${e.message}")
            RemoteResult(verdict = CostVerdict(CostSignal.TRANSIENT, "Jaringan"))
        } catch (e: Exception) {
            Log.w(TAG, "${provider.label} POST error: ${e.message}")
            RemoteResult(verdict = CostVerdict(CostSignal.TRANSIENT, e.javaClass.simpleName))
        }
    }

    private fun readPollinationsResponse(provider: AiProviderId, count: Int, resp: okhttp3.Response): RemoteResult {
        val rawBody = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
            val verdict = FreeAiPolicy.classifyHttp(resp.code, rawBody, keyless = true, retryAfterHeader = resp.header("Retry-After"))
            Log.w(TAG, "${provider.label} HTTP ${resp.code} → ${verdict.signal}")
            return RemoteResult(verdict = verdict)
        }
        val entries = PromoReader.parse(rawBody, count)
        return if (entries.isNotEmpty()) {
            RemoteResult(entries = entries)
        } else {
            RemoteResult(verdict = FreeAiPolicy.classifyUnusableAnswer(rawBody))
        }
    }

    // ---------------------------------------------------------------- menyusun kartu

    /** Kartu dari bacaan AI. Yang tidak dibuktikan AI ([PromoFacts] kosong) diisi hasil bacaan aturan di HP. */
    private fun buildItem(raw: RawThreadPost, local: LocalClassificationResult, facts: PromoFacts, providerBadge: String): PromoItem {
        val isAi = isAiPost(raw, local)
        val isChatter = !isAi && !facts.isOffer && !looksCertain(raw)
        // AI bisa menemukan penawaran yang diragukan aturan HP, dan sebaliknya menurunkan obrolan yang lolos saringan.
        val classification = when {
            isChatter -> local.copy(isPromo = false, category = "SOSIAL", detectedCapabilities = listOf("MEDIA_SOSIAL"), bestCapability = "MEDIA_SOSIAL", effortLevel = "GRATIS_MURNI")
            !isAi && !local.isPromo -> InstantClassifier.classify(raw, forcePromo = true)
            else -> local
        }
        val base = extractLocallyWithoutExternalApi(raw, classification)
        val kategori = facts.kategori?.takeIf { !isAi && !isChatter && it != KategoriPromo.AI } ?: base.kategori
        val isInformational = kategori == KategoriPromo.AI || kategori == KategoriPromo.SOSIAL

        val (knownMall, knownCity) = Places.mallAndCity(raw.text)
        val mall = if (isInformational || knownMall != Places.UNKNOWN_MALL) base.namaMall else facts.place ?: base.namaMall
        val city = if (knownCity != Places.NATIONWIDE) knownCity else facts.city ?: base.kotaLokasi

        val end = if (isInformational) null else facts.endIso
        val start = facts.startIso ?: base.tanggalMulai
        val stock = if (base.statusStok == StockStatus.HABIS || (facts.isSoldOut && !isInformational)) StockStatus.HABIS else base.statusStok
        val validity = when {
            stock == StockStatus.HABIS || PromoDateParser.isPast(end, clock()) -> PromoValidityStatus.KEDALUWARSA
            end != null -> PromoValidityStatus.AKTIF
            else -> base.validityStatus
        }
        val title = facts.title ?: base.namaEvent
        val benefit = if (isInformational) base.freeItem else facts.benefit ?: base.freeItem
        val summary = facts.summary ?: base.ringkasan
        return base.copy(
            namaEvent = title,
            freeItem = benefit,
            ringkasan = summary,
            syaratKlaim = if (isInformational) base.syaratKlaim else facts.requirements.ifEmpty { base.syaratKlaim },
            namaMall = mall,
            kotaLokasi = city,
            kategori = kategori,
            tanggalMulai = start,
            tanggalBerakhir = end ?: PromoDateParser.NOT_MENTIONED,
            periodeTeks = periodText(start, end),
            kuotaInfo = facts.quota ?: base.kuotaInfo,
            statusStok = stock,
            validityStatus = validity,
            aiSourceLabel = providerBadge,
            dedupSignature = buildDedupSignature(title, benefit, mall, raw.text),
            cachedSection = computeCachedSection(
                kategori = kategori,
                effort = base.effortLevel,
                namaEvent = title,
                freeItem = benefit,
                ringkasan = summary,
                namaMall = mall,
                detectedCaps = classification.detectedCapabilities
            )
        )
    }

    /** Penawaran yang buktinya lengkap (angka, waktu, cara klaim) tidak diturunkan hanya karena AI ragu. */
    private fun looksCertain(raw: RawThreadPost): Boolean =
        PostJudge.offerScore(raw.text, InstantClassifier.isOfficialVoice(raw)) >= PostJudge.OFFER_THRESHOLD * 2 + 1

    private fun periodText(startIso: String, endIso: String?): String = if (endIso != null) "$startIso s/d $endIso" else startIso

    private fun extractLocallyWithoutExternalApi(
        raw: RawThreadPost,
        local: LocalClassificationResult
    ): PromoItem {
        val now = clock()
        val postTimestamp = if (raw.takenAtMillis > 0L) raw.takenAtMillis.coerceAtMost(now) else now
        val (mallRaw, city) = Places.mallAndCity(raw.text)
        val headline = extractHeadline(raw.text)
        val combinedText = "${raw.text}\n${raw.authorReplyNote.orEmpty()}"
        val lower = combinedText.lowercase(Locale.ROOT)
        val kategori = inferCategoryLocally(combinedText, local, raw)
        val platformLabel = detectSocialPlatformLabel(raw)
        val mall = if (mallRaw == "Cek Sumber" && (kategori == KategoriPromo.AI || kategori == KategoriPromo.SOSIAL)) {
            platformLabel
        } else {
            mallRaw
        }
        val freeBenefit = when (kategori) {
            KategoriPromo.AI -> "AI Muncul ${MallHuntConstants.formatClockWib(postTimestamp)} WIB · ${extractAiHighlight(raw.text)}"
            KategoriPromo.SOSIAL -> "Media Sosial ($platformLabel) · ${MallHuntConstants.formatClockWib(postTimestamp)} WIB"
            else -> extractFreeBenefitLocally(raw.text, local.bestCapability)
        }
        val steps = if (kategori == KategoriPromo.AI || kategori == KategoriPromo.SOSIAL) {
            listOf("Buka postingan asli ($platformLabel) untuk membaca detail dan konteks lengkap")
        } else {
            extractClaimStepsLocally(raw.text)
        }

        val stock = when {
            PostJudge.saysItIsOver(combinedText) -> StockStatus.HABIS
            listOf("masih ada", "tersedia", "ready", "yuk merapat", "masih banyak", "selama persediaan", "sampai stok habis", "selama stok").any { lower.contains(it) } -> StockStatus.TERSEDIA
            else -> StockStatus.BELUM_TERVERIFIKASI
        }
        // Masa berlaku dihitung dari hari postingnya: "besok" di postingan kemarin berarti hari ini.
        val period = if (kategori == KategoriPromo.AI || kategori == KategoriPromo.SOSIAL) null else PromoPeriod.read(combinedText, postTimestamp)
        val tglIso = period?.startIso ?: MallHuntConstants.currentWibDateIso(postTimestamp)
        val tglAkhir = period?.endIso ?: PromoDateParser.NOT_MENTIONED
        val validity = when {
            stock == StockStatus.HABIS || local.validityIntent == "KEDALUWARSA" -> PromoValidityStatus.KEDALUWARSA
            PromoDateParser.isPast(tglAkhir, now) -> PromoValidityStatus.KEDALUWARSA
            stock == StockStatus.TERSEDIA || local.validityIntent == "AKTIF" -> PromoValidityStatus.AKTIF
            else -> PromoValidityStatus.PERLU_VERIFIKASI
        }
        val effort = if (kategori == KategoriPromo.AI || kategori == KategoriPromo.SOSIAL) {
            EffortLevel.GRATIS_MURNI
        } else {
            inferEffortLevel(raw.text, local.effortLevel)
        }
        val tags = buildList {
            if (kategori == KategoriPromo.AI) add("ai")
            if (kategori == KategoriPromo.SOSIAL) add("media sosial")
            MallHuntConstants.FREE_SLANG_SYNONYMS.forEach { syn ->
                if (lower.contains(syn)) add(syn)
            }
            local.detectedCapabilities.forEach { add(it.lowercase(Locale.ROOT).replace('_', ' ')) }
        }.distinct().take(6).let { shown ->
            // Kata kunci dari teks lengkap, supaya isi yang terpotong di kartu tetap bisa dicari.
            (shown + PromoSearch.keywordsIn(raw.text)).distinct()
        }

        val ringkasan = raw.text.replace(Regex("\\s+"), " ").trim().take(MAX_EXCERPT_CHARS)
        val canonicalId = buildCanonicalItemId(raw)
        val dedupSig = buildDedupSignature(headline, freeBenefit, mall, raw.text)
        val section = computeCachedSection(
            kategori = kategori,
            effort = effort,
            namaEvent = headline,
            freeItem = freeBenefit,
            ringkasan = ringkasan,
            namaMall = mall,
            detectedCaps = local.detectedCapabilities
        )

        return PromoItem(
            id = canonicalId,
            namaEvent = headline,
            freeItem = freeBenefit,
            ringkasan = ringkasan,
            syaratKlaim = steps,
            namaMall = mall,
            kotaLokasi = city,
            kategori = kategori,
            effortLevel = effort,
            tanggalMulai = tglIso,
            tanggalBerakhir = tglAkhir,
            periodeTeks = periodText(tglIso, period?.endIso),
            kuotaInfo = extractQuotaLocally(raw.text),
            statusStok = stock,
            validityStatus = validity,
            relevanceScore = local.relevanceScore,
            detectedCapabilities = local.detectedCapabilities,
            aiSourceLabel = OFFLINE_BADGE,
            sourceLinks = buildSources(raw),
            tags = tags,
            likeCount = raw.likeCount,
            replyCount = raw.replyCount,
            repostCount = raw.repostCount,
            imageUrls = raw.imageUrls,
            videoUrl = raw.videoUrl,
            authorHandle = raw.author.ifBlank { "@threads" },
            authorAvatarUrl = raw.authorAvatarUrl,
            isAuthorVerified = raw.isAuthorVerified,
            sourceChannel = raw.sourceChannel,
            dedupSignature = dedupSig,
            cachedSection = section,
            authorReplyNote = raw.authorReplyNote,
            eventTimestampMillis = postTimestamp,
            isInFeed = true,
            isSaved = false,
            savedAtMillis = null,
            expiresAtMillis = null,
            updatedAtMillis = now
        ).let { ClaudeReferral.tag(it, "${raw.text}\n${raw.authorReplyNote.orEmpty()}") }
    }

    private fun inferCategoryLocally(text: String, local: LocalClassificationResult, raw: RawThreadPost): KategoriPromo {
        val lower = text.lowercase(Locale.ROOT)
        val defaultCode = local.category
        return when {
            isAiPost(raw, local) -> KategoriPromo.AI
            // Sudah dinilai cuma obrolan: kata "promo" atau "gratis" di dalamnya tidak mengubahnya jadi penawaran.
            !local.isPromo && defaultCode.equals("SOSIAL", ignoreCase = true) -> KategoriPromo.SOSIAL
            listOf("giveaway", "undian", "lucky draw", "lucky dip", "spin wheel", "raffle").any { lower.contains(it) } -> KategoriPromo.GIVEAWAY
            listOf("grand opening", "soft opening", "bazaar", "bazar", "pop up", "pop-up", "pameran", "exhibition", "festival").any { lower.contains(it) } -> KategoriPromo.EVENT
            listOf("free", "freebie", "gratis", "hibah", "dihibahkan", "bagi-bagi", "cuma-cuma", "rp 0", "rp0", "tester", "sampel").any { lower.contains(it) } &&
                !listOf("b1g1", "beli 1 gratis 1", "tebus murah", "min spend", "minimal belanja").any { lower.contains(it) } -> KategoriPromo.FREEBIES
            listOf("promo", "diskon", "discount", "voucher", "cashback", "b1g1", "beli 1 gratis 1", "tebus murah").any { lower.contains(it) } -> KategoriPromo.PROMO
            defaultCode.equals("SOSIAL", ignoreCase = true) -> KategoriPromo.SOSIAL
            else -> KategoriPromo.fromCode(defaultCode)
        }
    }

    private fun isAiPost(raw: RawThreadPost, local: LocalClassificationResult): Boolean =
        local.category.equals("AI", ignoreCase = true) || raw.sourceChannel == "AI_FEED" || PostJudge.isAboutAi(raw.text)

    private fun detectSocialPlatformLabel(raw: RawThreadPost): String {
        val url = raw.postUrl.lowercase(Locale.ROOT)
        return when {
            url.contains("x.com/") || url.contains("twitter.com/") -> "X (Twitter)"
            url.contains("instagram.com/") -> "Instagram"
            url.contains("tiktok.com/") -> "TikTok"
            url.contains("threads.com/") || url.contains("threads.net/") -> "Threads"
            raw.sourceMethod.isNotBlank() -> raw.sourceMethod
            else -> "Media Sosial"
        }
    }

    private fun extractAiHighlight(text: String): String {
        val cleaned = text.replace(Regex("\\s+"), " ").trim()
        val matchedBrand = MallHuntConstants.AI_BRAND_AND_TECH_TERMS.firstOrNull {
            cleaned.lowercase(Locale.ROOT).contains(it)
        }
        return if (matchedBrand != null) {
            matchedBrand.replaceFirstChar { it.uppercase() }
        } else {
            cleaned.take(64).ifEmpty { "Update AI Terbaru" }
        }
    }

    private fun inferEffortLevel(text: String, fallbackCode: String): EffortLevel {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            listOf("rp 0", "rp0", "no min spend", "tanpa minimal", "tanpa syarat", "ambil aja", "dihibahkan", "hibah", "kelebihan tiket").any { lower.contains(it) } ->
                EffortLevel.GRATIS_MURNI
            listOf("google maps", "gmap", "gmaps", "review", "ulasan", "follow", "repost", "story", "komen").any { lower.contains(it) } ->
                EffortLevel.MODAL_REVIEW
            listOf("b1g1", "beli 1 gratis 1", "min ", "minimal belanja", "tebus murah", "diskon").any { lower.contains(it) } ->
                EffortLevel.SYARAT_BELANJA
            else -> EffortLevel.fromCode(fallbackCode)
        }
    }

    private fun buildSources(raw: RawThreadPost): List<SourceLink> {
        val list = mutableListOf<SourceLink>()
        if (raw.postUrl.isNotBlank()) {
            val platform = if (raw.sourceChannel == NewsFeed.CHANNEL) "Berita" else detectSocialPlatformLabel(raw)
            val label = if (raw.author.isNotBlank()) "$platform ${raw.author}" else "Sumber $platform"
            list.add(SourceLink(title = label, url = raw.postUrl))
        }
        return list
    }

    /**
     * Canonical stable ID anchored on Threads post URL/code so Stage 1 Offline and
     * Stage 2 Multi-AI ALWAYS update the exact same Room row (zero duplicate cards).
     */
    private fun buildCanonicalItemId(raw: RawThreadPost): String {
        val urlClean = raw.postUrl.substringBefore('?').trim()
        val codeMatch = Regex("/post/([A-Za-z0-9_-]+)").find(urlClean)?.groupValues?.getOrNull(1)
        if (!codeMatch.isNullOrBlank()) {
            return "post_${codeMatch.take(48)}"
        }
        if (raw.postId.isNotBlank() && !raw.postId.startsWith("th_") && !raw.postId.startsWith("og_")) {
            val safeId = raw.postId.replace(Regex("[^A-Za-z0-9_-]"), "").take(48)
            if (safeId.isNotEmpty()) return "post_$safeId"
        }
        val textNorm = raw.text.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim().take(120)
        return "post_${textNorm.hashCode().toUInt()}"
    }

    /**
     * Semantic cross-account repost deduplication signature anchored strictly on
     * normalized caption core words (ignoring @mentions, #hashtags, links, punctuation).
     * Guarantees distinct posts from 20 different accounts never collide while identical reposts merge cleanly.
     */
    private fun buildDedupSignature(event: String, item: String, mall: String, rawText: String): String =
        TextCore.dedupSignature(event, item, mall, rawText)

    private fun computeCachedSection(
        kategori: KategoriPromo,
        effort: EffortLevel,
        namaEvent: String,
        freeItem: String,
        ringkasan: String,
        namaMall: String,
        detectedCaps: List<String>
    ): String {
        if (kategori == KategoriPromo.AI || detectedCaps.contains("AI_TERDETEKSI")) return "AI"
        if (kategori == KategoriPromo.SOSIAL) return "SOSIAL"

        val textBlob = "$namaEvent $freeItem $ringkasan $namaMall".lowercase(Locale.ROOT)
        val isMallEvent = kategori == KategoriPromo.EVENT ||
            detectedCaps.contains("EVENT_MALL_GRATIS") ||
            (namaMall != "Cek Sumber" &&
                namaMall != "Lokasi tidak disebutkan" &&
                listOf(
                    "grand opening", "soft opening", "bazaar", "bazar", "pop-up", "pop up",
                    "pameran", "exhibition", "kotakasablanka", "gandariacity", "mallofindonesia",
                    "tunjungan", "pondok indah", "grand indonesia", "senayan city", "central park", "aeon"
                ).any { textBlob.contains(it) })
        if (isMallEvent) return "MALL"

        val isPromo = kategori == KategoriPromo.PROMO ||
            detectedCaps.firstOrNull() in listOf("DISKON_TERSEMBUNYI", "VOUCHER_CASHBACK") ||
            effort == EffortLevel.SYARAT_BELANJA
        return if (isPromo) "PROMO" else "GRATISAN"
    }

    private fun extractHeadline(text: String): String {
        val firstLine = text.lines().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        return if (firstLine.length > 75) firstLine.take(72) + "..." else firstLine.ifEmpty { "Info Promo Threads" }
    }

    private fun extractFreeBenefitLocally(text: String, capability: String): String {
        PostJudge.offerSentence(text)?.let { return if (it.length > 110) it.take(107).trimEnd() + "..." else it }
        return when (capability) {
            "MAKANAN_MINUMAN_GRATIS" -> "Makanan / Minuman Gratis"
            "GIVEAWAY_HADIAH" -> "Giveaway / Hadiah"
            "VOUCHER_CASHBACK" -> "Voucher / Cashback"
            "DISKON_TERSEMBUNYI" -> "Promo / Diskon Tersembunyi"
            "EVENT_MALL_GRATIS" -> "Event Gratis di Mall"
            "SAMPEL_PRODUK" -> "Sampel Produk Gratis"
            else -> "Barang Gratis / Hibah"
        }
    }

    private fun extractClaimStepsLocally(text: String): List<String> {
        val lower = text.lowercase(Locale.ROOT)
        val steps = mutableListOf<String>()
        if (lower.contains("google maps") || lower.contains("gmap") || lower.contains("review") || lower.contains("ulasan")) {
            steps.add("Beri ulasan/review di Google Maps")
        }
        if (lower.contains("follow") || lower.contains("repost") || lower.contains("story")) {
            steps.add("Follow akun atau bagikan postingan sesuai ketentuan")
        }
        if (lower.contains("kasir") || lower.contains("booth") || lower.contains("tunjukkan") || lower.contains("tukar")) {
            steps.add("Tunjukkan bukti ke kasir atau petugas booth")
        }
        if (lower.contains("min") && (lower.contains("belanja") || lower.contains("spend") || lower.contains("beli"))) {
            steps.add("Perhatikan ketentuan minimal pembelian")
        }
        if (steps.isEmpty()) {
            steps.add("Buka tautan sumber Threads untuk cek cara klaim lengkap")
        }
        return steps
    }

    private fun extractQuotaLocally(text: String): String {
        val regex = Regex("(?i)(\\d+\\s*(?:orang|pengunjung|voucher|tiket|cup|pcs|porsi|slot|pembeli)[^.,\\n]*)")
        return regex.find(text)?.value?.trim() ?: "Tidak disebutkan"
    }
}
