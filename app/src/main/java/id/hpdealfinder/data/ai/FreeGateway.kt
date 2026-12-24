package id.hpdealfinder.data.ai

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "FreeGateway"

/*
 * GERBANG KILO (ai-gateway.kilo.ai): banyak model dalam satu alamat, sebagian gratis tanpa akun dan tanpa API key.
 *
 * - Hanya model yang di katalognya ditandai gratis DAN semua harganya tertulis nol. Harga kosong, tidak terbaca, atau
 *   model "penyalur" (isinya bisa berganti ke model lain) ditolak.
 * - Tidak pernah membawa kredensial, jadi tidak ada akun yang bisa ditagih.
 * - Model gratisnya boleh memakai teks yang dikirim untuk melatih model. Karena itu tidak ada satu request pun ke sini
 *   sebelum pengguna menyetujuinya di aplikasi, dan postingan dari akun pribadi tidak pernah dikirim.
 * - Batas gratisnya per jaringan dan pulih tiap jam (UTC).
 */

/** Model gratis di gerbang yang semua harganya tertulis nol. */
@Serializable
data class GatewayModel(
    val id: String,
    /** Model bernalar yang bisa diminta langsung menjawab, jadi jauh lebih cepat. */
    val canSkipReasoning: Boolean = false,
    val jsonMode: Boolean = false
) {
    /** "upstage/solar-mini-4-5-free" → "solar-mini-4-5". */
    val shortName: String get() = id.substringAfterLast('/').removeSuffix(":free").removeSuffix("-free")
}

/** Status gerbang yang disimpan di HP bersama [FreeAiGuardState]. */
@Serializable
data class GatewayState(
    /** Pengguna setuju teks postingan publik dan pertanyaannya dikirim ke sini. Bawaan: belum. */
    val accepted: Boolean = false,
    val acceptedAtMillis: Long = 0L,
    /** Pengguna memilih "Nanti": kartu tawaran tidak muncul lagi, tetapi tetap bisa diaktifkan di Pengaturan. */
    val offerDismissed: Boolean = false,
    /** Model gratis hasil cek katalog terakhir, urut dari yang paling cocok. */
    val models: List<GatewayModel> = emptyList(),
    val lastCheckMillis: Long = 0L,
    val lastSuccessMillis: Long = 0L,
    val lastResult: String = "",
    /** Model bermasalah yang diistirahatkan sampai waktu tertentu (kunci = id model). */
    val pausedUntil: Map<String, Long> = emptyMap(),
    val hourKey: Long = 0L,
    val hourCount: Int = 0
)

/** Aturan gerbang. Tanpa API Android dan tanpa jaringan, jadi semuanya bisa diuji di JVM. */
object GatewayPolicy {
    const val HOST = "ai-gateway.kilo.ai"
    const val CATALOG_URL = "https://$HOST/api/v1/models"
    const val CHAT_URL = "https://$HOST/api/v1/chat/completions"
    const val TERMS_URL = "https://kilo.ai/terms"

    /** Batas sendiri, di bawah batas gratis gerbang, supaya jatah jaringan ini tidak pernah dihabiskan Newst. */
    const val HOURLY_CAP = 120

    /** Satu permintaan mencoba paling banyak sekian model, dan tidak memulai model lain setelah selama ini. */
    const val MAX_MODELS_PER_REQUEST = 3
    const val REQUEST_BUDGET_MS = 40_000L

    private const val HOUR_MS = 60L * 60 * 1000
    private const val MAX_MODELS = 6
    private const val MIN_BILLION_PARAMETERS = 8.0

    fun check(state: GatewayState, nowMillis: Long): TierCheck = when {
        !state.accepted -> TierCheck(false, "Menunggu persetujuanmu di Pengaturan AI")
        state.lastSuccessMillis == 0L -> TierCheck(false, "Status gratis belum divalidasi (katalog belum dicek)")
        nowMillis - state.lastSuccessMillis > FreeAiPolicy.CATALOG_MAX_AGE_MS ->
            TierCheck(false, "Validasi gratis kedaluwarsa, menunggu cek katalog")
        state.models.isEmpty() -> TierCheck(false, "Tidak ada model yang semua harganya nol")
        else -> TierCheck.OK
    }

    /** Hanya bila sudah disetujui: sebelum itu tidak ada request apa pun ke gerbang. */
    fun isCatalogCheckDue(state: GatewayState, nowMillis: Long): Boolean = state.accepted &&
        nowMillis - state.lastSuccessMillis >= FreeAiPolicy.CATALOG_CHECK_INTERVAL_MS &&
        nowMillis - state.lastCheckMillis >= FreeAiPolicy.CATALOG_RETRY_AFTER_FAILURE_MS

    fun setAccepted(state: GatewayState, accepted: Boolean, nowMillis: Long): GatewayState = state.copy(
        accepted = accepted,
        acceptedAtMillis = if (accepted) nowMillis else 0L,
        offerDismissed = true
    )

    fun applyCatalog(state: GatewayState, models: List<GatewayModel>, nowMillis: Long): GatewayState = state.copy(
        models = models,
        lastCheckMillis = nowMillis,
        lastSuccessMillis = nowMillis,
        lastResult = if (models.isEmpty()) "Tidak ada model yang semua harganya nol" else "${models.size} model gratis lolos cek harga",
        pausedUntil = state.pausedUntil.filterValues { it > nowMillis }
    )

    fun catalogCheckFailed(state: GatewayState, nowMillis: Long): GatewayState =
        state.copy(lastCheckMillis = nowMillis, lastResult = "Katalog Kilo belum bisa dicek (tidak ada perubahan status)")

    fun availableModels(state: GatewayState, nowMillis: Long): List<GatewayModel> =
        state.models.filter { (state.pausedUntil[it.id] ?: 0L) <= nowMillis }

    fun pause(state: GatewayState, model: GatewayModel, untilMillis: Long): GatewayState =
        state.copy(pausedUntil = state.pausedUntil + (model.id to untilMillis))

    // ---------------------------------------------------------------- jatah per jam

    fun nextHourMillis(nowMillis: Long): Long = (nowMillis / HOUR_MS + 1) * HOUR_MS

    fun callsThisHour(state: GatewayState, nowMillis: Long): Int =
        if (state.hourKey == nowMillis / HOUR_MS) state.hourCount else 0

    /** Kapan gerbang siap lagi: jatah jam ini habis, atau semua model sedang diistirahatkan. */
    fun readyAtMillis(state: GatewayState, nowMillis: Long): Long = when {
        callsThisHour(state, nowMillis) >= HOURLY_CAP -> nextHourMillis(nowMillis)
        state.models.isNotEmpty() && availableModels(state, nowMillis).isEmpty() -> state.models.minOf { state.pausedUntil[it.id] ?: 0L }
        else -> 0L
    }

    /** Pesan satu jatah SEBELUM request dikirim. false = jatah jam ini habis. */
    fun reserveCall(state: GatewayState, nowMillis: Long): Pair<GatewayState, Boolean> {
        val used = callsThisHour(state, nowMillis)
        if (used >= HOURLY_CAP) return state to false
        return state.copy(hourKey = nowMillis / HOUR_MS, hourCount = used + 1) to true
    }

    // ---------------------------------------------------------------- arti jawaban server

    /** Akibat satu jawaban gagal: seluruh gerbang menunggu/dinonaktifkan ([gateway]), atau hanya modelnya istirahat. */
    data class Failure(val verdict: CostVerdict, val isWholeGateway: Boolean, val pauseModelMs: Long = 0L)

    /** Batas dari pembuat modelnya, bukan dari gerbang: model lain masih bisa dipakai. */
    private val UPSTREAM_LIMIT = Regex("rate-limited upstream|\"provider_name\"|upstream_provider")

    fun classify(code: Int, body: String, nowMillis: Long): Failure = when (code) {
        429 -> if (UPSTREAM_LIMIT.containsMatchIn(body)) {
            Failure(CostVerdict(CostSignal.TRANSIENT, "HTTP 429: model sedang ramai"), false, 5L * 60 * 1000)
        } else {
            Failure(
                CostVerdict(
                    CostSignal.RATE_LIMITED,
                    "HTTP 429: jatah gratis jam ini habis, menunggu jam berikutnya",
                    nextHourMillis(nowMillis) - nowMillis + 5_000L
                ),
                isWholeGateway = true
            )
        }
        // Seharusnya tidak butuh akun. Kalau kini diminta, berarti sudah bukan gratis tanpa akun.
        401 -> Failure(
            CostVerdict(CostSignal.PAYMENT_REQUIRED, "HTTP 401: Kilo kini butuh akun/API key"),
            isWholeGateway = true
        )
        // Model ini tidak gratis lagi: dicoret, dan baru dipakai lagi bila katalog berikutnya menyatakan nol.
        402 -> Failure(CostVerdict(CostSignal.TRANSIENT, "HTTP 402: model tidak gratis lagi, dicoret"), false, 24 * HOUR_MS)
        404 -> Failure(CostVerdict(CostSignal.TRANSIENT, "HTTP 404: model sudah tidak ada"), false, 12 * HOUR_MS)
        400, 413, 422 -> Failure(CostVerdict(CostSignal.TRANSIENT, "HTTP $code: request ditolak model"), false, 6 * HOUR_MS)
        else -> Failure(CostVerdict(CostSignal.TRANSIENT, "HTTP $code"), false, 10L * 60 * 1000)
    }

    /** Jawaban datang tetapi kosong atau bukan format yang diminta. */
    val UNUSABLE = Failure(CostVerdict(CostSignal.TRANSIENT, "Jawaban AI tidak bisa dipakai"), false, 5L * 60 * 1000)
    val TOO_SLOW = Failure(CostVerdict(CostSignal.TRANSIENT, "Model terlalu lambat"), false, 15L * 60 * 1000)

    // ---------------------------------------------------------------- katalog

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val MODEL_SIZE = Regex("-(\\d+(?:\\.\\d+)?)b(?![a-z0-9])")

    /** null = bukan katalog (format berubah atau halaman error); daftar kosong = tidak ada yang lolos. */
    fun parseCatalog(body: String): List<GatewayModel>? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return null
        val entries = root["data"] as? JsonArray ?: return null
        return entries.mapNotNull { it as? JsonObject }
            .mapNotNull { entry -> freeModel(entry)?.let { it to (entry["preferredIndex"] as? JsonPrimitive)?.intOrNull } }
            .sortedWith(
                compareByDescending<Pair<GatewayModel, Int?>> { it.first.canSkipReasoning }
                    .thenBy { it.second ?: Int.MAX_VALUE }
                    .thenByDescending { it.first.jsonMode }
            )
            .map { it.first }
            .take(MAX_MODELS)
    }

    private fun freeModel(entry: JsonObject): GatewayModel? {
        val id = (entry["id"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val parameters = (entry["supported_parameters"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        val description = (entry["description"] as? JsonPrimitive)?.contentOrNull.orEmpty().lowercase(Locale.ROOT)
        val size = MODEL_SIZE.find(id.lowercase(Locale.ROOT))?.groupValues?.get(1)?.toDoubleOrNull()
        val isAllowed = (entry["isFree"] as? JsonPrimitive)?.booleanOrNull == true &&
            hasOnlyZeroPrices(entry["pricing"] as? JsonObject) &&
            // Nama tanpa penanda "free", alias (~), dan penyalur bisa berganti isi atau harga tanpa pemberitahuan.
            (id.endsWith(":free") || id.endsWith("-free")) && !id.startsWith("~") &&
            !id.startsWith("stealth/") &&
            // Tanpa "temperature" berarti bukan model percakapan (mis. pemanggil fungsi).
            "temperature" in parameters &&
            "trial use" !in description &&
            (size == null || size >= MIN_BILLION_PARAMETERS)
        if (!isAllowed) return null
        val variants = ((entry["opencode"] as? JsonObject)?.get("variants") as? JsonObject).orEmpty()
        val canSkipReasoning = variants.values.any { variant ->
            val reasoning = (variant as? JsonObject)?.get("reasoning") as? JsonObject
            (reasoning?.get("enabled") as? JsonPrimitive)?.booleanOrNull == false
        }
        return GatewayModel(id, canSkipReasoning, jsonMode = "response_format" in parameters)
    }

    /** Harga prompt dan jawaban wajib tertulis; satu saja harga yang bukan nol atau tidak terbaca = ditolak. */
    private fun hasOnlyZeroPrices(pricing: JsonObject?): Boolean {
        if (pricing == null || "prompt" !in pricing || "completion" !in pricing) return false
        return pricing.values.all { price -> (price as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull() == 0.0 }
    }
}

/** Jawaban HTTP yang sudah dibaca habis. */
internal class HttpText(val code: Int, val body: String)

/** Panggilan yang langsung diputus saat coroutine dibatalkan (mis. pengguna menutup chat atau mencari hal lain). */
internal suspend fun OkHttpClient.awaitText(request: Request): HttpText = suspendCancellableCoroutine { continuation ->
    val call = newCall(request)
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            val result = runCatching { response.use { HttpText(it.code, it.body?.string().orEmpty()) } }
            if (!continuation.isActive) return
            result.fold({ continuation.resume(it) }, { continuation.resumeWithException(it) })
        }
    })
}

/** Panggilan ke gerbang, dipakai bersama oleh perapian promo dan chatbot. */
class FreeGateway(
    private val guardStore: FreeAiGuardStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val client: OkHttpClient = FreeAiHttp.keylessClient(readTimeoutSeconds = 40, callTimeoutSeconds = 45)
) {
    sealed interface Reply {
        data class Text(val text: String, val model: GatewayModel) : Reply
        data class Failed(val verdict: CostVerdict) : Reply

        /** Tidak ada request yang dikirim. */
        data object Skipped : Reply
    }

    private val catalogCheckInFlight = AtomicBoolean(false)

    /** @return true bila katalog berhasil dibaca. Tanpa persetujuan pengguna tidak ada request. */
    suspend fun refreshCatalogIfDue(force: Boolean = false): Boolean {
        val gateway = guardStore.readGuard().gateway
        if (!gateway.accepted || (!force && !GatewayPolicy.isCatalogCheckDue(gateway, clock()))) return false
        if (!catalogCheckInFlight.compareAndSet(false, true)) return false
        return try {
            val models = try {
                val request = Request.Builder().url(GatewayPolicy.CATALOG_URL).header("Accept", "application/json").get().build()
                client.awaitText(request).takeIf { it.code in 200..299 }?.let { GatewayPolicy.parseCatalog(it.body) }
            } catch (e: IOException) {
                Log.w(TAG, "Katalog Kilo belum bisa dicek: ${e.message}")
                null
            }
            val now = clock()
            guardStore.updateGuard { state ->
                state.copy(
                    gateway = if (models != null) GatewayPolicy.applyCatalog(state.gateway, models, now)
                    else GatewayPolicy.catalogCheckFailed(state.gateway, now)
                )
            }
            models != null
        } finally {
            catalogCheckInFlight.set(false)
        }
    }

    /**
     * Kirim [messages] ke model gratis terbaik yang sedang sehat; bila gagal karena modelnya, coba model berikutnya.
     * [accept] menentukan jawaban yang bisa dipakai (mis. JSON-nya lengkap).
     */
    suspend fun complete(
        messages: JSONArray,
        maxTokens: Int,
        temperature: Double,
        wantJson: Boolean = false,
        accept: (String) -> Boolean = { it.isNotBlank() }
    ): Reply {
        var last: Reply = Reply.Skipped
        val tried = HashSet<String>()
        val startedAt = clock()
        repeat(GatewayPolicy.MAX_MODELS_PER_REQUEST) {
            val guard = guardStore.readGuard()
            val now = clock()
            if (now - startedAt > GatewayPolicy.REQUEST_BUDGET_MS) return last
            if (!FreeTierValidator.check(guard, AiProviderId.AI_10, now).allowed) return last
            val model = GatewayPolicy.availableModels(guard.gateway, now).firstOrNull { it.id !in tried } ?: return last
            tried += model.id
            if (!reserveCall()) return last

            val failure = when (val outcome = send(model, messages, maxTokens, temperature, wantJson)) {
                is Outcome.Answer -> if (accept(outcome.text)) return Reply.Text(outcome.text, model) else GatewayPolicy.UNUSABLE
                is Outcome.Error -> outcome.failure
                // Jaringan HP yang bermasalah: bukan salah modelnya, dan model lain juga tidak akan bisa.
                Outcome.NoNetwork -> return Reply.Failed(CostVerdict(CostSignal.TRANSIENT, "Jaringan"))
            }
            Log.w(TAG, "${model.id}: ${failure.verdict.reason}")
            last = Reply.Failed(failure.verdict)
            if (failure.isWholeGateway) return last
            if (failure.pauseModelMs > 0) {
                guardStore.updateGuard { it.copy(gateway = GatewayPolicy.pause(it.gateway, model, clock() + failure.pauseModelMs)) }
            }
        }
        return last
    }

    private suspend fun reserveCall(): Boolean {
        val now = clock()
        var reserved = false
        guardStore.updateGuard { state ->
            val (next, ok) = GatewayPolicy.reserveCall(state.gateway, now)
            reserved = ok
            state.copy(gateway = next)
        }
        return reserved
    }

    private sealed interface Outcome {
        class Answer(val text: String) : Outcome
        class Error(val failure: GatewayPolicy.Failure) : Outcome
        data object NoNetwork : Outcome
    }

    private suspend fun send(model: GatewayModel, messages: JSONArray, maxTokens: Int, temperature: Double, wantJson: Boolean): Outcome {
        val payload = JSONObject().apply {
            put("model", model.id)
            put("messages", messages)
            put("temperature", temperature)
            // Model yang tetap bernalar menghabiskan sebagian jatah tokennya sebelum menulis jawaban.
            put("max_tokens", if (model.canSkipReasoning) maxTokens else maxTokens + 2_500)
            if (model.canSkipReasoning) put("reasoning", JSONObject().put("enabled", false))
            if (wantJson && model.jsonMode) put("response_format", JSONObject().put("type", "json_object"))
        }
        val request = Request.Builder()
            .url(GatewayPolicy.CHAT_URL)
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return try {
            val response = client.awaitText(request)
            if (response.code !in 200..299) {
                Outcome.Error(GatewayPolicy.classify(response.code, response.body, clock()))
            } else {
                readAnswer(response.body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FreeOnlyViolationException) {
            Outcome.Error(GatewayPolicy.Failure(CostVerdict(CostSignal.PAYMENT_REQUIRED, e.message.orEmpty()), isWholeGateway = true))
        } catch (e: InterruptedIOException) {
            Outcome.Error(GatewayPolicy.TOO_SLOW)
        } catch (e: IOException) {
            Log.w(TAG, "Jaringan: ${e.message}")
            Outcome.NoNetwork
        }
    }

    private fun readAnswer(body: String): Outcome {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return Outcome.Error(GatewayPolicy.UNUSABLE)
        // Sabuk pengaman terakhir: jawaban yang mencantumkan biaya berarti modelnya tidak gratis lagi.
        if ((root.optJSONObject("usage")?.optDouble("cost", 0.0) ?: 0.0) > 0.0) {
            return Outcome.Error(GatewayPolicy.classify(402, body, clock()))
        }
        val text = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
        return Outcome.Answer(if (text == "null") "" else text.trim())
    }
}
