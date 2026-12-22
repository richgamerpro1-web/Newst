package id.hpdealfinder.data.ai

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/*
 * ATURAN FINAL NEWST: AI cloud GRATIS saja.
 *
 * - Tidak ada pembayaran otomatis, upgrade otomatis, request berbayar, atau fallback ke layanan berbayar.
 * - Penyedia yang terdeteksi berubah jadi berbayar (HTTP 402, butuh akun/tier, error billing, katalog
 *   berubah) dinonaktifkan otomatis dan tetap mati sampai pengguna sendiri mengaktifkannya lagi.
 * - Jika tidak ada penyedia gratis yang siap, AI menunggu; tidak pernah pindah ke jalur berbayar.
 *
 * File ini sengaja tanpa API Android supaya seluruh aturannya bisa diuji di JVM.
 */

/** Cara sebuah penyedia AI cloud dijamin tidak menagih pengguna. */
enum class CostRoute(val label: String) {
    /** Tanpa akun, tanpa API key, tanpa metode bayar: secara teknis tidak bisa menagih siapa pun. */
    KEYLESS_NO_ACCOUNT("Tanpa akun & API key"),

    /** Gerbang Kilo: tanpa akun, dan hanya model yang semua harganya tertulis nol di katalognya. */
    KEYLESS_GATEWAY("Tanpa akun, model berharga Rp 0"),

    /** Gemini lewat Firebase: gratis HANYA jika proyek Firebase di paket Spark (tanpa akun billing). */
    FIREBASE_SPARK_ONLY("Hanya paket Spark (tanpa billing)")
}

/** null untuk AUTO dan AI Offline (bukan penyedia cloud). */
val AiProviderId.costRoute: CostRoute?
    get() = when {
        !isRemote -> null
        this == AiProviderId.AI_9 -> CostRoute.FIREBASE_SPARK_ONLY
        this == AiProviderId.AI_10 -> CostRoute.KEYLESS_GATEWAY
        else -> CostRoute.KEYLESS_NO_ACCOUNT
    }

enum class CostSignal {
    /** Jawaban normal. */
    NONE,

    /** Penyedia meminta pembayaran/upgrade/akun: dinonaktifkan otomatis. */
    PAYMENT_REQUIRED,

    /** Kuota gratis (harian/bulanan) habis: tunggu sampai kuota pulih, jangan pindah ke layanan berbayar. */
    FREE_QUOTA_EXHAUSTED,

    /** Batas kecepatan gratis (mis. 1 jawaban/45 detik): tunggu sebentar sesuai permintaan server. */
    RATE_LIMITED,

    /** Autentikasi gagal (App Check/kunci proyek Firebase tidak valid): bukan tagihan, coba lagi jauh nanti. */
    AUTH_FAILED,

    /** Gangguan sementara (timeout, 5xx, jawaban rusak): istirahat sebentar. */
    TRANSIENT,

    /** Model tidak ditawarkan gratis tanpa akun (mis. HTTP 404 "isn't on the Classic API"): dinonaktifkan. */
    MODEL_UNAVAILABLE
}

/**
 * @property retryAfterMs jeda yang diminta penyedia (mis. "Please wait 44 seconds" / header Retry-After).
 */
data class CostVerdict(
    val signal: CostSignal,
    val reason: String = "",
    val retryAfterMs: Long? = null
) {
    companion object {
        val OK = CostVerdict(CostSignal.NONE)
    }
}

@Serializable
data class ProviderBlock(
    val reason: String,
    val atMillis: Long,
    /** [FreeAiPolicy.SOURCE_RUNTIME], [FreeAiPolicy.SOURCE_CATALOG] atau [FreeAiPolicy.SOURCE_BILLING]. */
    val source: String
)

/**
 * Status pengunci "AI cloud gratis saja" yang disimpan di HP (DataStore).
 * Semua field punya nilai bawaan agar data lama/baru tetap terbaca.
 */
@Serializable
data class FreeAiGuardState(
    /** Penyedia yang dinonaktifkan otomatis, kunci = [AiProviderId.name]. */
    val blocks: Map<String, ProviderBlock> = emptyMap(),
    /** Sidik katalog terakhir per model Pollinations (tier|paid). Dipakai untuk mendeteksi perubahan. */
    val catalogFingerprints: Map<String, String> = emptyMap(),
    /** Sidik katalog yang sudah diterima pengguna saat mengaktifkan ulang (kunci = nama penyedia). */
    val userOverrides: Map<String, String> = emptyMap(),
    /** Nama model resmi di katalog untuk tiap modelId/alias (mis. "openai" → "openai-fast"). */
    val catalogCanonicalNames: Map<String, String> = emptyMap(),
    val lastCatalogCheckMillis: Long = 0L,
    val lastCatalogResult: String = "",
    /** Pengguna menyatakan proyek Firebase di paket Spark (tanpa billing). Bawaan: belum. */
    val firebaseNoBillingConfirmed: Boolean = false,
    val firebaseConfirmedAtMillis: Long = 0L,
    /** Penghitung panggilan Firebase per hari (zona Pasifik, sama dengan reset kuota Gemini gratis). */
    val firebaseDayKey: String = "",
    val firebaseDayCount: Int = 0,
    /** Waktu penonaktifan otomatis terakhir (memicu animasi peringatan di UI). */
    val lastAutoDisableMillis: Long = 0L,
    /** Terakhir kali katalog gratis berhasil dibaca. Validasi gratis kedaluwarsa setelah [FreeAiPolicy.CATALOG_MAX_AGE_MS]. */
    val lastCatalogSuccessMillis: Long = 0L,
    /** Cache status pemulihan per penyedia (kunci = [AiProviderId.name]): kuota habis, backoff, sukses terakhir. */
    val health: Map<String, ProviderHealth> = emptyMap(),
    /** Permintaan AI aman yang menunggu AI cloud gratis pulih (Offline Degraded Mode). */
    val aiQueue: List<QueuedAiRequest> = emptyList(),
    /** Cache jawaban AI cloud terakhir, dipakai saat semua AI cloud gratis tidak tersedia. */
    val answerCache: List<CachedAiAnswer> = emptyList(),
    /** Gerbang AI gratis Kilo: persetujuan pengguna, model yang lolos cek harga, dan jatah per jam. */
    val gateway: GatewayState = GatewayState()
) {
    fun healthFor(provider: AiProviderId): ProviderHealth = health[provider.name] ?: ProviderHealth()

    fun blockFor(provider: AiProviderId): ProviderBlock? = blocks[provider.name]

    fun isBlocked(provider: AiProviderId): Boolean = blocks.containsKey(provider.name)

    /** Gemini lewat Firebase hanya boleh dipakai setelah pengguna memastikan proyeknya tanpa billing. */
    fun firebaseAllowed(): Boolean = firebaseNoBillingConfirmed && !isBlocked(AiProviderId.AI_9)

    /**
     * Lolos aturan gratis menurut status tersimpan (belum memperhitungkan jeda, kedaluwarsa katalog,
     * dan jatah harian — itu diperiksa [FreeTierValidator] tepat sebelum request).
     * Model tanpa akun hanya boleh dipakai bila katalog TERAKHIR menyatakan gratis tanpa akun:
     * harga/tier yang tidak diketahui selalu ditolak.
     */
    fun isUsable(provider: AiProviderId): Boolean {
        val route = provider.costRoute ?: return false
        if (isBlocked(provider)) return false
        return when (route) {
            CostRoute.FIREBASE_SPARK_ONLY -> firebaseNoBillingConfirmed
            CostRoute.KEYLESS_NO_ACCOUNT -> FreeAiPolicy.isFreeFingerprint(catalogFingerprints[provider.modelId])
            CostRoute.KEYLESS_GATEWAY -> gateway.accepted && gateway.models.isNotEmpty()
        }
    }

    fun usableProviders(): List<AiProviderId> = AiProviderId.REMOTE_PRIORITY_QUEUE.filter { isUsable(it) }

    /** Nama model yang dikirim ke penyedia keyless: nama resmi katalog bila ada. */
    fun requestModelFor(provider: AiProviderId): String = catalogCanonicalNames[provider.modelId] ?: provider.modelId
}

/** Penyimpanan status pengunci. Implementasi aplikasi memakai DataStore; test memakai memori. */
interface FreeAiGuardStore {
    suspend fun readGuard(): FreeAiGuardState

    /** Baca-ubah-tulis secara atomik; mengembalikan status baru. */
    suspend fun updateGuard(transform: (FreeAiGuardState) -> FreeAiGuardState): FreeAiGuardState
}

class InMemoryFreeAiGuardStore(initial: FreeAiGuardState = FreeAiGuardState()) : FreeAiGuardStore {
    private val mutex = Mutex()

    @Volatile
    private var state: FreeAiGuardState = initial

    override suspend fun readGuard(): FreeAiGuardState = state

    override suspend fun updateGuard(transform: (FreeAiGuardState) -> FreeAiGuardState): FreeAiGuardState =
        mutex.withLock { transform(state).also { state = it } }
}

/** Satu entri katalog model Pollinations. */
data class CatalogModel(
    val names: Set<String>,
    val tier: String?,
    val paidFlag: Boolean,
    /** Nama utama (field "name") yang dipakai saat request. */
    val primaryName: String = names.firstOrNull().orEmpty()
) {
    /**
     * Gratis tanpa akun: tidak ditandai berbayar DAN tier tertulis jelas anonymous/free.
     * Tier kosong/tidak dikenal = harga tidak diketahui = ditolak.
     */
    val isKeylessFree: Boolean
        get() = !paidFlag && tier in FreeAiPolicy.FREE_TIERS

    val fingerprint: String
        get() = "${tier?.ifBlank { null } ?: "-"}|${if (paidFlag) "paid" else "free"}"
}

object FreeAiPolicy {
    const val SOURCE_RUNTIME = "RUNTIME"
    const val SOURCE_CATALOG = "CATALOG"
    const val SOURCE_BILLING = "BILLING"

    /** Batas aman panggilan Gemini via Firebase per hari, jauh di bawah kuota gratis harian. */
    const val FIREBASE_DAILY_CAP = 100

    const val CATALOG_CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000

    /** Validasi "gratis" dari katalog dianggap kedaluwarsa setelah ini: penyedia ditolak sampai dicek ulang. */
    const val CATALOG_MAX_AGE_MS = 36L * 60 * 60 * 1000

    /** Tier katalog yang berarti gratis tanpa akun. Selain ini (termasuk kosong) = tidak diketahui = ditolak. */
    val FREE_TIERS: Set<String> = setOf("anonymous", "free")

    fun isFreeFingerprint(fingerprint: String?): Boolean =
        fingerprint != null && FREE_TIERS.any { fingerprint == "$it|free" }

    const val CATALOG_RETRY_AFTER_FAILURE_MS = 30L * 60 * 1000
    const val TRANSIENT_COOLDOWN_MS = 45_000L
    const val QUOTA_COOLDOWN_MS = 5L * 60 * 1000
    const val AUTH_COOLDOWN_MS = 10L * 60 * 1000

    /**
     * Batas gratis AI tanpa akun (Pollinations, dicek langsung 20 Des 2026): 1 jawaban per 45 detik
     * per jaringan, untuk SEMUA model sekaligus. Request dijatah agar batas ini tidak terpicu.
     */
    const val KEYLESS_MIN_INTERVAL_MS = 45_000L

    /** Model gratis yang ada di katalog tetapi sedang error di server: coba lagi nanti, bukan diblokir. */
    const val BROKEN_MODEL_RETRY_MS = 30L * 60 * 1000

    /** Chatbot menunggu AI gratis paling lama sekian, lalu berhenti (tetap tanpa jalur berbayar). */
    const val MAX_CHAT_WAIT_MS = 3L * 60 * 1000

    /** Satu-satunya host AI cloud yang boleh dihubungi tanpa kredensial. */
    val KEYLESS_HOSTS: Set<String> = setOf("text.pollinations.ai", GatewayPolicy.HOST)

    const val POLLINATIONS_CATALOG_URL = "https://text.pollinations.ai/models"

    private val QUOTA_PHRASES = listOf(
        "quota", "rate limit", "ratelimit", "rate-limit", "rate limited", "too many requests",
        "resource_exhausted", "resource exhausted", "exceeded your current", "slow down",
        "queue full", "try again later",
        // Pollinations memakai HTTP 402 untuk batas gratis: "Free limit reached: 1 reply every 45 seconds
        // per network. Please wait 44 seconds or [get unlimited replies](...)". Itu tanda MENUNGGU.
        "free limit reached", "limit reached", "reply every", "replies every", "per network", "please wait"
    )

    /** Bagian dari [QUOTA_PHRASES] yang berarti kuota (harian/bulanan) habis, bukan sekadar batas kecepatan. */
    private val DAILY_QUOTA_PHRASES = listOf(
        "quota", "exceeded your current", "resource_exhausted", "resource exhausted", "daily limit",
        "per day", "per-day", "for today", "monthly limit", "per month"
    )

    /** Autentikasi gagal (bukan tagihan): App Check/kunci proyek tidak valid. */
    private val AUTH_PHRASES = listOf(
        "unauthenticated", "permission_denied", "permission denied", "api key not valid", "invalid api key",
        "api_key_invalid", "app check", "appcheck", "invalid token", "token expired", "forbidden"
    )

    /** Model tidak ada di jalur gratis tanpa akun. */
    private val UNAVAILABLE_PHRASES = listOf(
        "isn't on the classic api", "is not on the classic api", "not on the classic api",
        "model not found", "unknown model", "no such model", "not available on the free",
        "model is not available"
    )

    private val WAIT_SECONDS = Regex("(?:wait|retry in|try again in|retry after)\\s+(\\d{1,5})\\s*(?:s|sec|secs|second|seconds)\\b")
    private val EVERY_SECONDS = Regex("every\\s+(\\d{1,5})\\s*(?:s|sec|secs|second|seconds)\\b")

    private val PAYMENT_PHRASES = listOf(
        "payment required", "requires payment", "insufficient balance", "insufficient credit",
        "insufficient funds", "insufficient pollen", "not enough pollen", "pollen balance",
        "out of credits", "no credits", "credits exhausted", "buy credits", "add credits",
        "top up", "top-up", "upgrade your", "upgrade to", "upgrade plan", "paid plan",
        "paid tier", "requires a paid", "subscription required", "billing", "blaze plan",
        "pay-as-you-go", "pay as you go", "credit card"
    )

    private val ACCOUNT_PHRASES = listOf(
        "api key", "apikey", "api_key", "token required", "authentication required",
        "requires authentication", "unauthorized", "sign up", "sign in", "register",
        "login required", "requires tier", "tier required", "seed tier", "flower tier",
        "nectar tier", "higher tier"
    )

    /**
     * Frasa yang pasti berarti "bayar dulu". Hanya dipakai untuk jawaban HTTP 200 yang TIDAK bisa
     * dipakai (bukan JSON ekstraksi / jawaban kosong), supaya isi promo biasa tidak salah dibaca.
     */
    private val STRONG_PAYMENT_PHRASES = listOf(
        "payment required", "insufficient pollen", "not enough pollen", "pollen balance",
        "insufficient balance", "insufficient credit", "out of credits"
    )

    /** Penanda iklan/pemberitahuan yang ditempel penyedia keyless di akhir jawaban. */
    private val NOTICE_MARKERS = listOf(
        "powered by pollinations", "pollinations.ai/redirect", "\uD83C\uDF38 ad \uD83C\uDF38",
        "enter.pollinations.ai", "pollinations.ai free text api"
    )

    private val CREDENTIAL_HEADERS = setOf(
        "authorization", "x-api-key", "api-key", "x-goog-api-key", "cookie",
        // Protokol bayar-otomatis HTTP 402 (x402): Newst tidak pernah mengirim bukti pembayaran.
        "x-payment", "payment", "payment-signature", "x-payment-signature"
    )
    private val CREDENTIAL_PARAMS = setOf(
        "key", "apikey", "api_key", "token", "access_token", "auth", "secret", "referrer", "referer"
    )

    // ---------------------------------------------------------------- deteksi sinyal biaya

    /**
     * Klasifikasi jawaban HTTP. [keyless] = penyedia yang seharusnya bisa dipakai tanpa akun.
     * HTTP 2xx selalu [CostVerdict.OK]; bila isinya ternyata tidak terpakai, pakai [classifyUnusableAnswer].
     */
    fun classifyHttp(code: Int, body: String?, keyless: Boolean, retryAfterHeader: String? = null): CostVerdict {
        val text = body.orEmpty().take(4_000).lowercase(Locale.ROOT)
        val waitMs = parseWaitMs(text, retryAfterHeader)
        return when {
            code in 200..299 -> CostVerdict.OK
            // Batas gratis didahulukan dari 402: menunggu tidak pernah mengeluarkan uang.
            code == 429 || hasAny(text, QUOTA_PHRASES) -> if (hasAny(text, DAILY_QUOTA_PHRASES)) {
                CostVerdict(CostSignal.FREE_QUOTA_EXHAUSTED, "HTTP $code: kuota gratis habis, menunggu pulih", waitMs)
            } else {
                CostVerdict(CostSignal.RATE_LIMITED, "HTTP $code: batas kecepatan gratis, menunggu", waitMs)
            }
            code == 404 || hasAny(text, UNAVAILABLE_PHRASES) -> CostVerdict(
                CostSignal.MODEL_UNAVAILABLE,
                "HTTP $code: model tidak tersedia gratis tanpa akun"
            )
            code == 400 && text.contains("invalid model") -> CostVerdict(
                CostSignal.TRANSIENT,
                "HTTP 400: model gratis sedang error di server",
                BROKEN_MODEL_RETRY_MS
            )
            code == 402 -> CostVerdict(CostSignal.PAYMENT_REQUIRED, "HTTP 402: penyedia meminta pembayaran")
            code == 401 && keyless -> CostVerdict(
                CostSignal.PAYMENT_REQUIRED,
                "HTTP 401: penyedia kini butuh akun/API key (bukan gratis tanpa akun lagi)"
            )
            (code == 401 || code == 403) && (hasAny(text, PAYMENT_PHRASES) || hasAny(text, ACCOUNT_PHRASES)) ->
                CostVerdict(CostSignal.PAYMENT_REQUIRED, "HTTP $code: ${firstMatch(text)}")
            code == 401 || (code == 403 && !keyless && hasAny(text, AUTH_PHRASES)) ->
                CostVerdict(CostSignal.AUTH_FAILED, "HTTP $code: autentikasi gagal")
            code in 400..499 && hasAny(text, PAYMENT_PHRASES) ->
                CostVerdict(CostSignal.PAYMENT_REQUIRED, "HTTP $code: ${firstMatch(text)}")
            else -> CostVerdict(CostSignal.TRANSIENT, "HTTP $code", waitMs)
        }
    }

    /** Jeda yang diminta penyedia, dari teks ("wait 44 seconds", "every 45 seconds") atau header Retry-After. */
    fun parseWaitMs(lowerText: String, retryAfterHeader: String? = null): Long? {
        val seconds = WAIT_SECONDS.find(lowerText)?.groupValues?.get(1)?.toLongOrNull()
            ?: retryAfterHeader?.trim()?.toLongOrNull()
            ?: EVERY_SECONDS.find(lowerText)?.groupValues?.get(1)?.toLongOrNull()
            ?: return null
        // +1 detik agar tidak mengetuk tepat sebelum batas dibuka.
        return ((seconds + 1) * 1000L).coerceIn(1_000L, 60L * 60 * 1000)
    }

    /**
     * Klasifikasi error SDK (mis. Firebase AI). Kuota didahulukan karena pesan 429 Gemini gratis
     * juga menyebut kata "billing" ("check your plan and billing details").
     */
    fun classifyError(errorType: String, message: String?): CostVerdict {
        val type = errorType.lowercase(Locale.ROOT)
        val text = message.orEmpty().take(4_000).lowercase(Locale.ROOT)
        val waitMs = parseWaitMs(text)
        return when {
            "quota" in type || hasAny(text, QUOTA_PHRASES) || Regex("\\b429\\b").containsMatchIn(text) ->
                if ("quota" in type || hasAny(text, DAILY_QUOTA_PHRASES)) {
                    CostVerdict(CostSignal.FREE_QUOTA_EXHAUSTED, "Kuota gratis habis sementara", waitMs)
                } else {
                    CostVerdict(CostSignal.RATE_LIMITED, "Batas kecepatan gratis", waitMs)
                }
            Regex("\\b402\\b").containsMatchIn(text) || hasAny(text, PAYMENT_PHRASES) ->
                CostVerdict(CostSignal.PAYMENT_REQUIRED, "Butuh billing/berbayar: ${firstMatch(text)}")
            "unauthenticated" in type || "permission" in type || hasAny(text, AUTH_PHRASES) ||
                Regex("\\b(401|403)\\b").containsMatchIn(text) ->
                CostVerdict(CostSignal.AUTH_FAILED, "Autentikasi Firebase gagal (bukan tagihan)")
            else -> CostVerdict(CostSignal.TRANSIENT, errorType.substringAfterLast('.').ifBlank { "Error" })
        }
    }

    /**
     * Jawaban HTTP 200 yang tidak bisa dipakai (bukan hasil ekstraksi / kosong setelah iklan dibuang).
     * Jika isinya permintaan bayar → nonaktifkan; selain itu dianggap gangguan sementara.
     */
    fun classifyUnusableAnswer(body: String?): CostVerdict {
        val text = stripProviderNotices(body.orEmpty().take(4_000)).lowercase(Locale.ROOT)
        // Hanya jawaban pendek: teks panjang hampir pasti jawaban model biasa, bukan tagihan.
        return if (text.length < 600 && hasAny(text, STRONG_PAYMENT_PHRASES)) {
            CostVerdict(CostSignal.PAYMENT_REQUIRED, "Jawaban berisi permintaan pembayaran")
        } else {
            CostVerdict(CostSignal.TRANSIENT, "Jawaban AI tidak bisa dipakai")
        }
    }

    /** Jawaban pendek yang isinya hanya pemberitahuan bayar (bukan jawaban sungguhan). */
    fun looksLikePaymentNotice(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return lower.length < 400 && hasAny(lower, STRONG_PAYMENT_PHRASES)
    }

    private fun hasAny(text: String, phrases: List<String>): Boolean = phrases.any { text.contains(it) }

    private fun firstMatch(text: String): String =
        (PAYMENT_PHRASES + ACCOUNT_PHRASES).firstOrNull { text.contains(it) } ?: "perubahan syarat penyedia"

    /** Judul blok iklan yang berdiri sendiri, mis. "**Sponsor**" atau "🌸 Ad 🌸". */
    private val NOTICE_HEADING = Regex("^[\\W_]*(sponsor|sponsored|ad|ads|iklan)[\\W_]*$")

    /**
     * Buang iklan/pemberitahuan penyedia di akhir jawaban (termasuk garis pemisah sebelumnya).
     * Hanya bagian ekor yang diperiksa supaya isi jawaban yang kebetulan memuat kata serupa tidak terpotong.
     */
    fun stripProviderNotices(text: String): String {
        val lines = text.lines()
        val tailStart = (lines.size - 12).coerceAtLeast(0)
        val cut = (tailStart until lines.size).firstOrNull { index ->
            val lower = lines[index].lowercase(Locale.ROOT).trim()
            NOTICE_MARKERS.any { lower.contains(it) } || NOTICE_HEADING.matches(lower)
        } ?: -1
        val kept = (if (cut >= 0) lines.take(cut) else lines).toMutableList()
        while (kept.isNotEmpty() && kept.last().trim().let { it.isEmpty() || it.all { c -> c == '-' || c == '*' || c == '_' || c == '—' } }) {
            kept.removeAt(kept.lastIndex)
        }
        return kept.joinToString("\n").trim()
    }

    // ---------------------------------------------------------------- penjaga request keyless

    /**
     * Alasan request ditolak, atau null jika aman. Jalur keyless hanya boleh ke host gratis yang
     * dikenal dan tidak boleh membawa kredensial apa pun (supaya tidak pernah terikat akun berbayar).
     */
    fun keylessRequestViolation(host: String, headerNames: Collection<String>, queryParamNames: Collection<String>): String? {
        if (host.lowercase(Locale.ROOT) !in KEYLESS_HOSTS) {
            return "Host $host tidak ada di daftar AI cloud gratis"
        }
        if (headerNames.any { it.lowercase(Locale.ROOT) in CREDENTIAL_HEADERS }) {
            return "Kredensial tidak boleh dikirim ke AI tanpa akun"
        }
        if (queryParamNames.any { it.lowercase(Locale.ROOT) in CREDENTIAL_PARAMS }) {
            return "Parameter kredensial tidak boleh dikirim ke AI tanpa akun"
        }
        return null
    }

    // ---------------------------------------------------------------- antrean & menunggu

    /** Antrean penyedia gratis untuk ekstraksi: urutan Auto/pilihan pengguna, lalu disaring aturan gratis. */
    fun freeQueue(selected: AiProviderId, state: FreeAiGuardState): List<AiProviderId> {
        if (selected == AiProviderId.AI_OFFLINE) return emptyList()
        val base = if (selected == AiProviderId.AUTO || !selected.isRemote) {
            AiProviderId.REMOTE_PRIORITY_QUEUE
        } else {
            listOf(selected) + AiProviderId.REMOTE_PRIORITY_QUEUE.filter { it != selected }
        }
        return base.filter { state.isUsable(it) }
    }

    /**
     * Antrean chatbot: Gemini via Firebase lebih dulu hanya jika sudah dipastikan tanpa billing, lalu gerbang
     * Kilo bila disetujui pengguna, lalu model keyless yang cepat untuk percakapan.
     */
    fun chatQueue(selected: AiProviderId, state: FreeAiGuardState): List<AiProviderId> {
        if (selected == AiProviderId.AI_OFFLINE) return emptyList()
        val preferred = listOf(
            AiProviderId.AI_9, AiProviderId.AI_10, AiProviderId.AI_1, AiProviderId.AI_6, AiProviderId.AI_5,
            AiProviderId.AI_3, AiProviderId.AI_2, AiProviderId.AI_4
        )
        val ordered = if (selected.isRemote) listOf(selected) + preferred.filter { it != selected } else preferred
        return ordered.filter { state.isUsable(it) }
    }

    /**
     * Kapan penyedia gratis berikutnya siap. null = tidak ada yang bisa ditunggu
     * (semua dinonaktifkan/terkunci), jadi menunggu pun tidak akan membantu.
     */
    fun nextFreeSlotAt(queue: List<AiProviderId>, cooldownUntil: (AiProviderId) -> Long, nowMillis: Long): Long? {
        if (queue.isEmpty()) return null
        return queue.minOf { maxOf(nowMillis, cooldownUntil(it)) }
    }

    /** Jeda dasar (percobaan gagal pertama); [FreeAiRecovery.backoffMs] menggandakannya tiap kegagalan beruntun. */
    fun cooldownFor(signal: CostSignal, provider: AiProviderId): Long = when (signal) {
        CostSignal.FREE_QUOTA_EXHAUSTED ->
            if (provider.costRoute == CostRoute.FIREBASE_SPARK_ONLY) QUOTA_COOLDOWN_MS * 2 else QUOTA_COOLDOWN_MS
        CostSignal.RATE_LIMITED -> KEYLESS_MIN_INTERVAL_MS
        CostSignal.TRANSIENT -> TRANSIENT_COOLDOWN_MS
        CostSignal.AUTH_FAILED -> AUTH_COOLDOWN_MS
        CostSignal.PAYMENT_REQUIRED, CostSignal.MODEL_UNAVAILABLE, CostSignal.NONE -> 0L
    }

    /** Jeda nyata: pakai permintaan penyedia bila ada, selain itu bawaan per sinyal. */
    fun cooldownMs(verdict: CostVerdict, provider: AiProviderId): Long =
        verdict.retryAfterMs ?: cooldownFor(verdict.signal, provider)

    /** Sumber blokir untuk sinyal yang menonaktifkan penyedia (null = sinyal ini hanya menunggu). */
    fun blockSourceFor(verdict: CostVerdict, provider: AiProviderId): String? = when (verdict.signal) {
        CostSignal.PAYMENT_REQUIRED ->
            if (provider.costRoute == CostRoute.FIREBASE_SPARK_ONLY) SOURCE_BILLING else SOURCE_RUNTIME
        // Bisa aktif lagi otomatis saat katalog kembali mencantumkannya sebagai gratis.
        CostSignal.MODEL_UNAVAILABLE -> SOURCE_CATALOG
        else -> null
    }

    // ---------------------------------------------------------------- perubahan status

    fun block(
        state: FreeAiGuardState,
        provider: AiProviderId,
        reason: String,
        source: String,
        nowMillis: Long
    ): FreeAiGuardState = state.copy(
        blocks = state.blocks + (provider.name to ProviderBlock(reason.take(160), nowMillis, source)),
        userOverrides = state.userOverrides - provider.name,
        health = state.health - provider.name,
        lastAutoDisableMillis = nowMillis
    )

    /**
     * Pengguna mengaktifkan lagi penyedia setelah memeriksanya. Sidik katalog saat ini dicatat,
     * sehingga penyedia hanya dinonaktifkan lagi bila katalog BERUBAH lagi atau muncul HTTP 402.
     */
    fun reenable(state: FreeAiGuardState, provider: AiProviderId): FreeAiGuardState {
        val fingerprint = state.catalogFingerprints[provider.modelId]
        return state.copy(
            blocks = state.blocks - provider.name,
            userOverrides = if (fingerprint != null) state.userOverrides + (provider.name to fingerprint) else state.userOverrides
        )
    }

    fun setFirebaseNoBillingConfirmed(state: FreeAiGuardState, confirmed: Boolean, nowMillis: Long): FreeAiGuardState =
        state.copy(
            firebaseNoBillingConfirmed = confirmed,
            firebaseConfirmedAtMillis = if (confirmed) nowMillis else 0L,
            blocks = if (confirmed) state.blocks - AiProviderId.AI_9.name else state.blocks
        )

    /** Sidik untuk model yang tidak ada di katalog gratis. */
    const val MISSING_FINGERPRINT = "tidak-ada|-"

    /**
     * Terapkan katalog model gratis Pollinations: model yang kini butuh tier/akun/bayar, atau hilang dari
     * katalog gratis, dinonaktifkan; model yang kembali gratis diaktifkan lagi (khusus blokir dari katalog).
     */
    fun applyCatalog(state: FreeAiGuardState, models: List<CatalogModel>, nowMillis: Long): FreeAiGuardState {
        var next = state
        val fingerprints = state.catalogFingerprints.toMutableMap()
        val canonical = state.catalogCanonicalNames.toMutableMap()
        AiProviderId.entries
            .filter { it.costRoute == CostRoute.KEYLESS_NO_ACCOUNT }
            .forEach { provider ->
                val model = models.firstOrNull { provider.modelId.lowercase(Locale.ROOT) in it.names }
                val fingerprint = model?.fingerprint ?: MISSING_FINGERPRINT
                val previous = fingerprints[provider.modelId]
                fingerprints[provider.modelId] = fingerprint
                if (model != null && model.primaryName.isNotBlank()) {
                    canonical[provider.modelId] = model.primaryName
                } else {
                    canonical.remove(provider.modelId)
                }
                val existing = next.blocks[provider.name]
                val free = model?.isKeylessFree == true
                if (!free) {
                    val acceptedByUser = next.userOverrides[provider.name] == fingerprint
                    if (!acceptedByUser && existing == null) {
                        val why = when {
                            previous != null && previous != fingerprint ->
                                "Perubahan terdeteksi di katalog ($previous → $fingerprint)"
                            model == null -> "Tidak ada di katalog AI gratis tanpa akun"
                            else -> "Katalog: model butuh tier '${model.tier ?: "?"}' atau berbayar"
                        }
                        next = block(next, provider, why, SOURCE_CATALOG, nowMillis)
                    }
                } else if (existing?.source == SOURCE_CATALOG) {
                    // Model kembali gratis menurut katalog: aktif lagi otomatis.
                    next = next.copy(blocks = next.blocks - provider.name)
                }
            }
        val freeCount = models.count { it.isKeylessFree }
        return next.copy(
            catalogFingerprints = fingerprints,
            catalogCanonicalNames = canonical,
            lastCatalogCheckMillis = nowMillis,
            lastCatalogSuccessMillis = nowMillis,
            lastCatalogResult = "Katalog dicek: $freeCount model gratis tanpa akun"
        )
    }

    /**
     * Katalog sendiri menolak tanpa akun (HTTP 402/401) atau dialihkan: layanan keyless berubah,
     * jadi semua model keyless dinonaktifkan. Aktif lagi otomatis saat katalog kembali gratis.
     */
    fun blockAllKeyless(state: FreeAiGuardState, reason: String, nowMillis: Long): FreeAiGuardState {
        var next = state
        AiProviderId.entries
            .filter { it.costRoute == CostRoute.KEYLESS_NO_ACCOUNT && !next.isBlocked(it) }
            .forEach { next = block(next, it, reason, SOURCE_CATALOG, nowMillis) }
        return next.copy(lastCatalogCheckMillis = nowMillis, lastCatalogResult = reason.take(160))
    }

    fun catalogCheckFailed(state: FreeAiGuardState, nowMillis: Long): FreeAiGuardState = state.copy(
        // Coba lagi setelah [CATALOG_RETRY_AFTER_FAILURE_MS], tanpa mengubah status penyedia.
        lastCatalogCheckMillis = nowMillis,
        lastCatalogResult = "Katalog belum bisa dicek (tidak ada perubahan status)"
    )

    /**
     * Cek katalog terjadwal (bukan polling): 12 jam setelah cek sukses terakhir, dan setelah gagal/ditolak
     * paling cepat tiap 30 menit — hanya saat ada yang butuh AI (sinkronisasi/chat/antrean).
     */
    fun isCatalogCheckDue(state: FreeAiGuardState, nowMillis: Long): Boolean =
        nowMillis - state.lastCatalogSuccessMillis >= CATALOG_CHECK_INTERVAL_MS &&
            nowMillis - state.lastCatalogCheckMillis >= CATALOG_RETRY_AFTER_FAILURE_MS

    // ---------------------------------------------------------------- kuota harian Firebase

    /** Hari kuota Gemini gratis (reset tengah malam waktu Pasifik). */
    fun pacificDayKey(nowMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"), Locale.ROOT)
        cal.timeInMillis = nowMillis
        return String.format(
            Locale.ROOT, "%04d-%02d-%02d",
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun nextPacificMidnightMillis(nowMillis: Long): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"), Locale.ROOT)
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }

    fun firebaseCallsUsedToday(state: FreeAiGuardState, nowMillis: Long): Int =
        if (state.firebaseDayKey == pacificDayKey(nowMillis)) state.firebaseDayCount else 0

    /** Pesan satu jatah panggilan Firebase hari ini. false = jangan panggil (terkunci/batas harian). */
    fun reserveFirebaseCall(
        state: FreeAiGuardState,
        nowMillis: Long,
        dailyCap: Int = FIREBASE_DAILY_CAP
    ): Pair<FreeAiGuardState, Boolean> {
        if (!state.firebaseAllowed()) return state to false
        val key = pacificDayKey(nowMillis)
        val used = if (state.firebaseDayKey == key) state.firebaseDayCount else 0
        if (used >= dailyCap) return state.copy(firebaseDayKey = key, firebaseDayCount = used) to false
        return state.copy(firebaseDayKey = key, firebaseDayCount = used + 1) to true
    }
}

/** Pengurai katalog model Pollinations (format bisa berubah, jadi dibaca longgar). */
object PollinationsCatalog {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val PAID_FLAGS = listOf(
        "paid", "premium", "requiresKey", "requires_key", "requiresAuth", "requires_auth",
        "requiresPayment", "requires_payment", "loginRequired", "login_required"
    )

    /** null jika bentuk jawaban tidak dikenali (tidak ada keputusan yang diambil). */
    fun parse(body: String): List<CatalogModel>? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return null
        val array: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> (root["models"] ?: root["data"]) as? JsonArray ?: return null
            else -> return null
        }
        val models = array.mapNotNull { element -> parseEntry(element) }
        return models.takeIf { it.isNotEmpty() }
    }

    private fun parseEntry(element: JsonElement): CatalogModel? = when (element) {
        is JsonPrimitive -> element.contentOrNull
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?.let { CatalogModel(setOf(it), tier = null, paidFlag = false) }
        is JsonObject -> {
            val names = buildSet {
                listOf("name", "id", "model").forEach { key ->
                    (element[key] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase(Locale.ROOT)
                        ?.takeIf { it.isNotEmpty() }?.let { add(it) }
                }
                when (val aliases = element["aliases"]) {
                    is JsonPrimitive -> aliases.contentOrNull.orEmpty().split(',')
                        .map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.forEach { add(it) }
                    is JsonArray -> aliases.forEach { alias ->
                        (alias as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase(Locale.ROOT)
                            ?.takeIf { it.isNotEmpty() }?.let { add(it) }
                    }
                    else -> Unit
                }
            }
            if (names.isEmpty()) {
                null
            } else {
                val tier = (element["tier"] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase(Locale.ROOT)
                val paid = PAID_FLAGS.any { key -> (element[key] as? JsonPrimitive)?.booleanOrNull == true }
                val primary = listOf("name", "id", "model").firstNotNullOfOrNull { key ->
                    (element[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                } ?: names.first()
                CatalogModel(names, tier, paid, primary)
            }
        }
        else -> null
    }
}
