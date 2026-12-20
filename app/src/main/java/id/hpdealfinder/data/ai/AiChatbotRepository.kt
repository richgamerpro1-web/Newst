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

/** Konteks lebih ringkas untuk AI tanpa akun (batas panjang request lebih ketat). */
private const val KEYLESS_CONTEXT_ITEMS = 28
private const val FIREBASE_CONTEXT_ITEMS = 45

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
    data object Loading : ChatbotUiState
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
 * Chatbot yang meringkas/menjawab HANYA tentang data di APK, memakai AI cloud GRATIS saja:
 * - Gemini via Firebase hanya jika pengguna sudah memastikan proyeknya di paket Spark (tanpa billing),
 *   dengan jatah harian aman; setiap panggilan model memesan jatah lebih dulu.
 * - Selain itu model Pollinations tanpa akun/API key (klien dijaga [FreeOnlyInterceptor]).
 * - Sinyal berbayar → penyedia dinonaktifkan otomatis; kuota/gangguan → istirahat.
 * - Jika tidak ada yang siap, lempar [NoFreeAiAvailableException] agar UI menunggu, bukan membayar.
 */
class AiChatbotRepository(
    private val guardStore: FreeAiGuardStore = InMemoryFreeAiGuardStore(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val client: OkHttpClient = FreeAiHttp.keylessClient(readTimeoutSeconds = 40, callTimeoutSeconds = 45)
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

        val history12 = history.filter { !it.isStreaming && it.text.isNotBlank() }.takeLast(12)
        // Ringkasan 30 hari (gaya skill last30days): konteks dibatasi 30 hari + statistik lokal sebagai dasar.
        val last30 = OfflineDigest.isLast30DaysRequest(userPrompt)
        val contextFeed = if (last30) OfflineDigest.withinWindow(allFeedItems, clock()) else allFeedItems
        val groundedPrompt = if (last30) {
            userPrompt + "\n\nSTATISTIK LOKAL 30 HARI (hitungan pasti dari APK, pakai sebagai dasar):\n" +
                OfflineDigest.last30Days(allFeedItems, savedItems, clock())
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

            val attempt = if (provider == AiProviderId.AI_9) {
                val systemPrompt = buildApkScopedSystemInstruction(contextFeed, savedItems, FIREBASE_CONTEXT_ITEMS)
                chatWithFirebase(systemPrompt, history12, groundedPrompt, onChunk)
            } else {
                val systemPrompt = buildApkScopedSystemInstruction(contextFeed, savedItems, KEYLESS_CONTEXT_ITEMS)
                chatWithKeyless(provider, systemPrompt, history12, groundedPrompt)
            }
            when (attempt) {
                // Jawaban keyless datang utuh (tanpa streaming); UI menampilkannya dengan efek mesin ketik.
                is ChatAttempt.Success -> {
                    val doneAt = clock()
                    guardStore.updateGuard {
                        AiAnswerCache.put(FreeAiRecovery.recordSuccess(it, provider, doneAt), userPrompt, attempt.text, attempt.modelLabel, doneAt)
                    }
                    return attempt.text to attempt.modelLabel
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
            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                history.forEach { msg ->
                    put(JSONObject().put("role", if (msg.isUser) "user" else "assistant").put("content", msg.text.take(1_500)))
                }
                put(JSONObject().put("role", "user").put("content", userPrompt.take(2_000)))
            }
            val payload = JSONObject().apply {
                put("model", model)
                put("temperature", 0.3)
                put("private", true)
                put("messages", messages)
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

    private fun buildApkScopedSystemInstruction(
        feedItems: List<PromoItem>,
        savedItems: List<PromoItem>,
        maxItems: Int
    ): String {
        val now = System.currentTimeMillis()
        val nowWib = MallHuntConstants.formatClockWib(now)

        val aiItems = feedItems.filter { it.cachedSection == "AI" }
        val mallItems = feedItems.filter { it.cachedSection == "MALL" }
        val promoItems = feedItems.filter { it.cachedSection == "PROMO" }
        val gratisItems = feedItems.filter { it.cachedSection == "GRATISAN" }
        val sosialItems = feedItems.filter { it.cachedSection == "SOSIAL" }

        val contextSlice = (
            aiItems.take(10) +
                promoItems.take(10) +
                mallItems.take(10) +
                gratisItems.take(10) +
                sosialItems.take(10) +
                savedItems.take(6)
            ).distinctBy { it.id }.take(maxItems)

        val serializedItems = if (contextSlice.isEmpty()) {
            "(Belum ada data hasil di APK. Sarankan pengguna menekan Sync untuk mengambil postingan media sosial & AI terbaru.)"
        } else {
            buildString {
                contextSlice.forEachIndexed { idx, item ->
                    val waktu = MallHuntConstants.formatExactAppearanceWib(item.eventTimestampMillis, now)
                    val srcUrl = item.sourceLinks.firstOrNull()?.url.orEmpty()
                    appendLine(
                        "${idx + 1}. [${item.cachedSection} | ${item.kategori.label}] ${item.authorHandle} · $waktu"
                    )
                    appendLine("   Judul: ${item.namaEvent}")
                    appendLine("   Inti/Benefit: ${item.freeItem}")
                    appendLine("   Ringkasan: ${item.ringkasan.take(220)}")
                    appendLine("   Lokasi/Platform: ${item.namaMall} (${item.kotaLokasi}) · Like ${item.likeCount}, Balasan ${item.replyCount}, Stok: ${item.statusStok.label}")
                    if (srcUrl.isNotBlank()) {
                        appendLine("   Tautan: $srcUrl")
                    }
                }
            }
        }

        return """
            Kamu adalah Asisten Chatbot resmi di dalam APK MallHunt AI.
            ATURAN WAJIB:
            1. Tugas utamamu adalah MERINGKAS dan MENJAWAB PERTANYAAN HANYA tentang data hasil yang sedang ada di APK ini saja.
            2. Gunakan Bahasa Indonesia yang ringkas, jelas, terstruktur (poin/bullet rapi), dan sebutkan @author, waktu muncul WIB, lokasi/platform, serta manfaat/topik inti saat meringkas.
            3. JANGAN mengarang promo, event, berita AI, atau tautan di luar DATA HASIL APK di bawah ini. Jika tidak ada dalam data APK, katakan jujur bahwa item tersebut belum ada di hasil APK saat ini dan sarankan menekan tombol Sync atau cari kata kunci di kolom pencarian APK.
            4. Waktu saat ini: $nowWib WIB.
            5. Statistik APK saat ini: Total Feed=${feedItems.size} item (AI Terkini=${aiItems.size}, Mall=${mallItems.size}, Promo=${promoItems.size}, Gratisan=${gratisItems.size}, Media Sosial Umum=${sosialItems.size}, Tersimpan=${savedItems.size}).

            DATA HASIL APK SAAT INI:
            $serializedItems
        """.trimIndent()
    }
}
