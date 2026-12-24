package id.hpdealfinder.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PlainText
import id.hpdealfinder.data.local.PromoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiChatbotRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val POLLINATIONS_CHAT_URL = "https://text.pollinations.ai/"

/** Banyaknya postingan yang dibaca AI per jawaban. Pollinations membatasi panjang request, jadi lebih sedikit. */
private const val KEYLESS_CONTEXT_ITEMS = 12
private const val GATEWAY_CONTEXT_ITEMS = 18
private const val FIREBASE_CONTEXT_ITEMS = 24
private const val KEYLESS_EXCERPT_CHARS = 280
private const val EXCERPT_CHARS = 420

/** Cukup untuk memahami "yang tadi"; percakapan yang lebih lama hanya mengaburkan pertanyaannya. */
private const val HISTORY_MESSAGES = 6
private const val HISTORY_CHARS = 900
private const val ANSWER_TOKENS = 1_000

data class ApkChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val modelUsed: String? = null,
    val isStreaming: Boolean = false
)

sealed interface ChatbotUiState {
    data object Idle : ChatbotUiState

    /** [step]: yang sedang dikerjakan, mis. mencari dulu di internet. Kosong = menunggu jawaban AI. */
    data class Loading(val step: String = "") : ChatbotUiState
    data object Streaming : ChatbotUiState
    data class Error(val message: String, val lastUserPrompt: String? = null) : ChatbotUiState

    /** Tidak ada AI cloud gratis yang siap: menunggu (tanpa jalur berbayar), lalu dicoba lagi otomatis. */
    data class WaitingForFreeAi(
        val startedAtMillis: Long,
        val untilMillis: Long,
        val reason: String,
        val lastUserPrompt: String
    ) : ChatbotUiState
}

/**
 * Tidak ada AI cloud gratis yang bisa dipakai sekarang.
 * @property retryAtMillis kapan penyedia gratis berikutnya siap; null = tidak ada yang bisa ditunggu.
 */
class NoFreeAiAvailableException(
    val retryAtMillis: Long?,
    val reason: String
) : Exception(reason)

/**
 * Chatbot yang meringkas/menjawab HANYA tentang data di APK ([ChatContext]), memakai AI cloud GRATIS saja:
 * - Gerbang Kilo ([FreeGateway]) bila pengguna sudah menyetujuinya.
 * - Gemini via Firebase hanya jika pengguna sudah memastikan proyeknya di paket Spark (tanpa billing),
 *   dengan jatah harian aman; setiap panggilan model memesan jatah lebih dulu.
 * - Selain itu model Pollinations tanpa akun/API key (klien dijaga [FreeOnlyInterceptor]).
 * - Sinyal berbayar → penyedia dinonaktifkan otomatis; kuota/gangguan → istirahat.
 * - Jika tidak ada yang siap, lempar [NoFreeAiAvailableException] agar UI menunggu, bukan membayar.
 */
class AiChatbotRepository(
    private val guardStore: FreeAiGuardStore = InMemoryFreeAiGuardStore(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val client: OkHttpClient = FreeAiHttp.keylessClient(readTimeoutSeconds = 40, callTimeoutSeconds = 45),
    private val gateway: FreeGateway = FreeGateway(guardStore, clock)
) {

    /** Firebase tidak terkonfigurasi di build ini: jangan dicoba lagi selama sesi. */
    @Volatile
    private var firebaseUnavailable = false

    private sealed interface ChatAttempt {
        data class Success(val text: String, val modelLabel: String) : ChatAttempt
        data class Failed(val verdict: CostVerdict) : ChatAttempt
        data object Skipped : ChatAttempt
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel {
        return Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(systemPrompt)
            }
        )
    }

    suspend fun streamApkSummaryReply(
        userPrompt: String,
        history: List<ApkChatMessage>,
        allFeedItems: List<PromoItem>,
        savedItems: List<PromoItem>,
        preferredProvider: AiProviderId = AiProviderId.AUTO,
        onChunk: (accumulatedText: String, modelName: String) -> Unit
    ): Pair<String, String> {
        val finished = history.filter { !it.isStreaming && it.text.isNotBlank() }
        OfflineDigest.answerAboutWithheld(userPrompt, finished, allFeedItems, savedItems, clock())?.let { return it to OfflineDigest.PHONE_BADGE }
        if (preferredProvider == AiProviderId.AI_OFFLINE) {
            throw NoFreeAiAvailableException(
                retryAtMillis = null,
                reason = "Mode AI Offline dipilih, jadi chatbot cloud tidak dipakai. Pilih Auto (Gratis) untuk mengaktifkannya."
            )
        }
        val queue = FreeAiPolicy.chatQueue(preferredProvider, guardStore.readGuard())
        if (queue.isEmpty()) {
            throw NoFreeAiAvailableException(
                retryAtMillis = null,
                reason = "Semua AI cloud gratis sedang nonaktif. Cek status di Pengaturan AI."
            )
        }

        // Jawaban offline bisa memuat postingan akun pribadi pengguna, jadi isinya tidak ikut dikirim sebagai riwayat.
        val shareable = finished.takeLast(HISTORY_MESSAGES)
            .map { it.copy(text = if (OfflineDigest.isFromPhone(it.modelUsed)) "(dijawab dari data di HP, tanpa AI)" else AiHeadlines.removeFrom(it.text)) }
        // Ringkasan 30 hari (gaya skill last30days): bahannya dibatasi 30 hari, hitungan pastinya dari HP.
        val isLast30 = OfflineDigest.isLast30DaysRequest(userPrompt)
        val askedAt = clock()
        val contextFeed = if (isLast30) OfflineDigest.withinWindow(allFeedItems, askedAt) else allFeedItems
        val groundedPrompt = if (isLast30) {
            userPrompt + "\n\nHITUNGAN PASTI DARI APLIKASI (pakai angka ini):\n" +
                OfflineDigest.last30Days(allFeedItems.filter(ChatContext::isShareable), savedItems.filter(ChatContext::isShareable), askedAt, countsOnly = true)
        } else {
            userPrompt
        }
        var lastReason = ""
        for (provider in queue) {
            if (provider == AiProviderId.AI_9 && firebaseUnavailable) continue
            val now = clock()
            val guard = guardStore.readGuard()
            // FREE TIER VALIDATOR + jeda pemulihan tersimpan, tepat sebelum request.
            val check = FreeTierValidator.check(guard, provider, now)
            if (!check.allowed) {
                lastReason = "${provider.label}: ${check.reason}"
                continue
            }
            if (now < FreeAiRecovery.readyAtMillis(guard, provider, now, KeylessRateGate.nextAllowedAtMillis())) continue

            val material = ChatContext.select(
                userPrompt, finished, contextFeed, savedItems, now,
                maxItems = when (provider.costRoute) {
                    CostRoute.FIREBASE_SPARK_ONLY -> FIREBASE_CONTEXT_ITEMS
                    CostRoute.KEYLESS_GATEWAY -> GATEWAY_CONTEXT_ITEMS
                    else -> KEYLESS_CONTEXT_ITEMS
                }
            )
            val excerptChars = if (provider.costRoute == CostRoute.KEYLESS_NO_ACCOUNT) KEYLESS_EXCERPT_CHARS else EXCERPT_CHARS
            val systemPrompt = ChatContext.systemPrompt(material, contextFeed.size, now, excerptChars)
            val recent = ChatContext.historyFor(shareable, material).map { it.copy(text = PlainText.excerpt(it.text, HISTORY_CHARS)) }
            val attempt = when (provider.costRoute) {
                CostRoute.FIREBASE_SPARK_ONLY -> chatWithFirebase(systemPrompt, recent, groundedPrompt, onChunk)
                CostRoute.KEYLESS_GATEWAY -> chatWithGateway(systemPrompt, recent, groundedPrompt)
                else -> chatWithKeyless(provider, systemPrompt, recent, groundedPrompt)
            }
            when (attempt) {
                // Jawaban keyless datang utuh (tanpa streaming); UI menampilkannya dengan efek mesin ketik.
                is ChatAttempt.Success -> {
                    val doneAt = clock()
                    val answer = ChatContext.finish(attempt.text, material, doneAt, shown = "$systemPrompt\n$groundedPrompt")
                    val isReusable = ChatContext.isSelfContained(userPrompt, finished)
                    guardStore.updateGuard {
                        val healthy = FreeAiRecovery.recordSuccess(it, provider, doneAt)
                        if (isReusable) AiAnswerCache.put(healthy, userPrompt, answer, attempt.modelLabel, doneAt) else healthy
                    }
                    return AiHeadlines.appendTo(answer, material, MallHuntConstants.currentWibDateIso(doneAt)) to attempt.modelLabel
                }
                is ChatAttempt.Failed -> {
                    applyVerdict(provider, attempt.verdict)
                    lastReason = "${provider.label}: ${attempt.verdict.reason}"
                }
                ChatAttempt.Skipped -> Unit
            }
        }

        val waitQueue = FreeAiPolicy.chatQueue(preferredProvider, guardStore.readGuard())
            .filterNot { it == AiProviderId.AI_9 && firebaseUnavailable }
        val nextAt = FreeAiRecovery.nextRetryAt(waitQueue, guardStore.readGuard(), clock(), KeylessRateGate.nextAllowedAtMillis())
        throw NoFreeAiAvailableException(
            retryAtMillis = nextAt?.takeIf { it < Long.MAX_VALUE },
            reason = lastReason.ifBlank { "Semua AI cloud gratis sedang istirahat" }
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

    private fun messagesFor(systemPrompt: String, history: List<ApkChatMessage>, userPrompt: String): JSONArray = JSONArray().apply {
        put(JSONObject().put("role", "system").put("content", systemPrompt))
        history.forEach { put(JSONObject().put("role", if (it.isUser) "user" else "assistant").put("content", it.text)) }
        put(JSONObject().put("role", "user").put("content", userPrompt.take(2_500)))
    }

    // ---------------------------------------------------------------- gerbang Kilo (hanya bila disetujui)

    private suspend fun chatWithGateway(systemPrompt: String, history: List<ApkChatMessage>, userPrompt: String): ChatAttempt =
        when (val reply = gateway.complete(messagesFor(systemPrompt, history, userPrompt), ANSWER_TOKENS, temperature = 0.3)) {
            is FreeGateway.Reply.Text ->
                if (FreeAiPolicy.looksLikePaymentNotice(reply.text)) {
                    ChatAttempt.Failed(CostVerdict(CostSignal.PAYMENT_REQUIRED, "Jawaban berisi permintaan pembayaran"))
                } else {
                    ChatAttempt.Success(reply.text, "${AiProviderId.AI_10.label} · ${reply.model.shortName}")
                }
            is FreeGateway.Reply.Failed -> ChatAttempt.Failed(reply.verdict)
            FreeGateway.Reply.Skipped -> ChatAttempt.Skipped
        }

    // ---------------------------------------------------------------- AI tanpa akun (Pollinations)

    private suspend fun chatWithKeyless(
        provider: AiProviderId,
        systemPrompt: String,
        history: List<ApkChatMessage>,
        userPrompt: String
    ): ChatAttempt = withContext(Dispatchers.IO) {
        // Satu jatah gratis per 45 detik per jaringan, dibagi dengan sinkronisasi promo.
        val guard = guardStore.readGuard()
        if (!FreeTierValidator.check(guard, provider, clock()).allowed) return@withContext ChatAttempt.Skipped
        if (!KeylessRateGate.tryAcquire(clock())) return@withContext ChatAttempt.Skipped
        val model = guard.requestModelFor(provider)
        try {
            val payload = JSONObject().apply {
                put("model", model)
                put("temperature", 0.3)
                put("private", true)
                put("messages", messagesFor(systemPrompt, history, userPrompt))
            }
            val req = Request.Builder()
                .url(POLLINATIONS_CHAT_URL)
                .header("Content-Type", "application/json")
                .header("Accept", "text/plain, application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@use ChatAttempt.Failed(
                        FreeAiPolicy.classifyHttp(resp.code, body, keyless = true, retryAfterHeader = resp.header("Retry-After"))
                    )
                }
                val text = extractChatText(body)
                when {
                    text.isBlank() -> ChatAttempt.Failed(FreeAiPolicy.classifyUnusableAnswer(body))
                    FreeAiPolicy.looksLikePaymentNotice(text) ->
                        ChatAttempt.Failed(CostVerdict(CostSignal.PAYMENT_REQUIRED, "Jawaban berisi permintaan pembayaran"))
                    else -> ChatAttempt.Success(text, provider.label)
                }
            }
        } catch (e: FreeOnlyViolationException) {
            ChatAttempt.Failed(CostVerdict(CostSignal.PAYMENT_REQUIRED, e.message.orEmpty()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "${provider.label} chat error: ${e.message}")
            ChatAttempt.Failed(CostVerdict(CostSignal.TRANSIENT, e.javaClass.simpleName.ifBlank { "Jaringan" }))
        }
    }

    // ---------------------------------------------------------------- Gemini via Firebase (Spark saja)

    private suspend fun chatWithFirebase(
        systemPrompt: String,
        history: List<ApkChatMessage>,
        userPrompt: String,
        onChunk: (accumulatedText: String, modelName: String) -> Unit
    ): ChatAttempt {
        if (runCatching { FirebaseApp.getInstance() }.isFailure) {
            firebaseUnavailable = true
            return ChatAttempt.Skipped
        }
        val sdkHistory: List<Content> = history.map { msg ->
            content(role = if (msg.isUser) "user" else "model") { text(msg.text) }
        }

        var lastVerdict: CostVerdict? = null
        for ((modelName, level, timeout) in listOf(
            Triple(PRIMARY_MODEL, ThinkingLevel.LOW, PRIMARY_TIMEOUT_MS),
            Triple(FALLBACK_MODEL, ThinkingLevel.MINIMAL, FALLBACK_TIMEOUT_MS)
        )) {
            if (!reserveFirebaseCall()) {
                return lastVerdict?.let { ChatAttempt.Failed(it) } ?: ChatAttempt.Skipped
            }
            val label = "Gemini $modelName (Firebase · Spark)"
            try {
                val model = buildModel(modelName, level, systemPrompt)
                val finalText = withTimeout(timeout) {
                    val chat = model.startChat(history = sdkHistory)
                    val sb = StringBuilder()
                    chat.sendMessageStream(userPrompt).collect { chunk ->
                        val part = chunk.text
                        if (!part.isNullOrEmpty()) {
                            sb.append(part)
                            onChunk(sb.toString(), label)
                        }
                    }
                    sb.toString().trim()
                }
                if (finalText.isNotEmpty()) return ChatAttempt.Success(finalText, label)
                lastVerdict = CostVerdict(CostSignal.TRANSIENT, "Respons kosong")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "$modelName timeout; mencoba model cadangan gratis")
                lastVerdict = CostVerdict(CostSignal.TRANSIENT, "Timeout")
            } catch (e: CancellationException) {
                throw e
            } catch (e: QuotaExceededException) {
                Log.w(TAG, "$modelName kuota gratis habis", e)
                lastVerdict = CostVerdict(CostSignal.FREE_QUOTA_EXHAUSTED, "Kuota gratis Gemini habis")
            } catch (e: Exception) {
                val verdict = FreeAiPolicy.classifyError(e::class.java.name, e.message)
                Log.w(TAG, "$modelName error (${verdict.signal}): ${e.message}")
                // Sinyal billing: berhenti total, jangan coba model lain di proyek yang sama.
                if (verdict.signal == CostSignal.PAYMENT_REQUIRED) return ChatAttempt.Failed(verdict)
                lastVerdict = verdict
            }
        }
        return ChatAttempt.Failed(lastVerdict ?: CostVerdict(CostSignal.TRANSIENT, "Gagal"))
    }

    private suspend fun reserveFirebaseCall(): Boolean {
        val now = clock()
        var reserved = false
        guardStore.updateGuard { state ->
            val (next, ok) = FreeAiPolicy.reserveFirebaseCall(state, now)
            reserved = ok
            next
        }
        // Tidak terpesan = terkunci atau batas harian; FreeAiRecovery menunggu sampai tengah malam Pasifik.
        return reserved
    }

    /** Teks jawaban dari POST Pollinations: teks biasa, atau JSON gaya OpenAI. Iklan penyedia dibuang. */
    internal fun extractChatText(body: String): String {
        val trimmed = body.trim()
        val fromJson = if (trimmed.startsWith("{")) {
            runCatching {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                    ?: obj.optString("content").takeIf { it.isNotBlank() }
                    ?: obj.optString("text").takeIf { it.isNotBlank() }
                    ?: ""
            }.getOrNull()
        } else {
            null
        }
        return FreeAiPolicy.stripProviderNotices(fromJson ?: trimmed)
    }
}
