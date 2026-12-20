package id.hpdealfinder

import id.hpdealfinder.data.ai.AiAnswerCache
import id.hpdealfinder.data.ai.AiChatbotRepository
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.CloudMode
import id.hpdealfinder.data.ai.CostRoute
import id.hpdealfinder.data.ai.CostSignal
import id.hpdealfinder.data.ai.CostVerdict
import id.hpdealfinder.data.ai.EnqueueResult
import id.hpdealfinder.data.ai.FreeAiConfig
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiHttp
import id.hpdealfinder.data.ai.FreeAiPolicy
import id.hpdealfinder.data.ai.FreeAiRecovery
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.FreeOnlyViolationException
import id.hpdealfinder.data.ai.FreeTierValidator
import id.hpdealfinder.data.ai.InMemoryFreeAiGuardStore
import id.hpdealfinder.data.ai.KeylessRateGate
import id.hpdealfinder.data.ai.LocalClassificationResult
import id.hpdealfinder.data.ai.NoFreeAiAvailableException
import id.hpdealfinder.data.ai.OfflineDigest
import id.hpdealfinder.data.ai.ProviderHealth
import id.hpdealfinder.data.ai.SafeAiQueue
import id.hpdealfinder.data.ai.SafeAiQueueProcessor
import id.hpdealfinder.data.ai.costRoute
import id.hpdealfinder.data.scraper.RawThreadPost
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * AUTO FREE CLOUD RECOVERY — skenario wajib, tanpa jaringan sungguhan:
 * penyedia A kuota habis, penyedia B kena rate limit, semua penyedia tidak tersedia, penyedia gratis pulih,
 * dan penyedia berubah jadi berbayar. Setiap request dicatat untuk membuktikan TIDAK ADA request berbayar.
 */
class FreeAiRecoveryTest {

    private val t0 = 1_797_700_000_000L
    private var now = t0

    /** Server palsu di BELAKANG FreeOnlyInterceptor: request yang lolos ke sini sudah diperiksa penjaga. */
    private class FakeFreeServer : Interceptor {
        data class Sent(val host: String, val method: String, val path: String, val model: String?, val headers: Set<String>)

        val sent = mutableListOf<Sent>()
        var catalog: String = ""
        val replies = mutableMapOf<String, ArrayDeque<Triple<Int, String, String?>>>()
        var fallback: Triple<Int, String, String?> = Triple(503, "busy", null)

        fun reply(model: String, code: Int, body: String, retryAfter: String? = null) {
            replies.getOrPut(model) { ArrayDeque() }.addLast(Triple(code, body, retryAfter))
        }

        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            val bodyText = req.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() }
            val model = bodyText?.let { runCatching { JSONObject(it).optString("model") }.getOrNull() }
            sent += Sent(req.url.host, req.method, req.url.encodedPath, model, req.headers.names().map { it.lowercase() }.toSet())
            val (code, body, retryAfter) = if (req.url.encodedPath == "/models") {
                Triple(200, catalog, null)
            } else {
                replies[model]?.let { if (it.size > 1) it.removeFirst() else it.first() } ?: fallback
            }
            return Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("fake")
                .apply { if (retryAfter != null) header("Retry-After", retryAfter) }
                .body(body.toResponseBody("text/plain".toMediaType()))
                .build()
        }
    }

    private val server = FakeFreeServer()
    private val client = FreeAiHttp.keylessClient(testResponder = server)

    private val extractionJson =
        """{"nama_event":"Es kopi gratis","free_item":"Es kopi","nama_mall":"Kota Kasablanka","kota_lokasi":"Jakarta",""" +
            """"kategori":"FREEBIES","ringkasan":"Es kopi gratis hari ini","syarat_klaim":["Datang"]}"""

    private val local = LocalClassificationResult(
        modelId = "semantic-instant-v1",
        isPromo = true,
        relevanceScore = 80,
        bestCapability = "BARANG_GRATIS",
        category = "FREEBIES",
        effortLevel = "GRATIS_MURNI",
        detectedCapabilities = listOf("BARANG_GRATIS"),
        validityIntent = "AKTIF"
    )

    private fun post(id: String) = RawThreadPost(
        postId = id,
        author = "@promomall",
        text = "GRATIS es kopi di Kota Kasablanka hari ini",
        postUrl = "https://www.threads.com/@promomall/post/$id",
        publishedAtIso = "2026-12-20",
        sourceMethod = "test",
        takenAtMillis = t0
    )

    @Before
    fun resetGate() = KeylessRateGate.resetForTest()

    @After
    fun proveNoPaidRequestWasEverSent() {
        KeylessRateGate.resetForTest()
        server.sent.forEach { s ->
            assertTrue("Hanya host gratis: ${s.host}", FreeTierValidator.isFreeHost(s.host))
            assertTrue("Tanpa kredensial/bukti bayar: ${s.headers}", s.headers.none {
                it == "authorization" || it.contains("payment") || it.contains("api-key") || it == "cookie"
            })
        }
    }

    private fun router(store: InMemoryFreeAiGuardStore) = FreeAiRouter(guardStore = store, clock = { now }, client = client)

    private fun requestsFor(model: String) = server.sent.count { it.model == model }

    // ------------------------------------------------------------------ 1 & 2: A kuota habis, B rate limit

    @Test
    fun providerAQuotaExhaustedProviderBRateLimitedThenNextFreeProviderAnswers() = runBlocking {
        val store = InMemoryFreeAiGuardStore(verifiedGuard(t0))
        server.reply("openai", 429, "Daily quota exceeded for the free tier")                       // A = AI-1
        server.reply("gemini", 402, "Free limit reached: 1 reply every 45 seconds per network. Please wait 44 seconds") // B = AI-2
        server.reply("qwen", 200, extractionJson)                                                     // C = AI-3
        val r = router(store)

        // A: kuota habis → dicatat, tunggu (bukan bayar). Jatah keyless 1/45 detik → postingan ini pakai AI Offline.
        assertEquals("Dijawab oleh AI Offline v1.0", r.extractStructuredPromo(post("p1"), local, FreeAiConfig()).providerUsed)
        val a = store.readGuard().healthFor(AiProviderId.AI_1)
        assertEquals(CostSignal.FREE_QUOTA_EXHAUSTED.name, a.lastSignal)
        assertEquals(t0, a.firstFailureAtMillis)
        assertEquals(t0 + FreeAiPolicy.QUOTA_COOLDOWN_MS, a.retryAtMillis)
        assertFalse(store.readGuard().isBlocked(AiProviderId.AI_1))

        // B: rate limit (HTTP 402 "Free limit reached") → menunggu 45 detik, TIDAK diblokir sebagai tagihan.
        now += 46_000L
        r.extractStructuredPromo(post("p2"), local, FreeAiConfig())
        val b1 = store.readGuard().healthFor(AiProviderId.AI_2)
        assertEquals(CostSignal.RATE_LIMITED.name, b1.lastSignal)
        assertEquals(1, b1.failures)
        assertFalse(store.readGuard().isBlocked(AiProviderId.AI_2))

        // B dicoba lagi setelah jedanya habis dan masih dibatasi → backoff eksponensial (x2).
        now += 46_000L
        r.extractStructuredPromo(post("p3"), local, FreeAiConfig())
        val b2 = store.readGuard().healthFor(AiProviderId.AI_2)
        assertEquals(2, b2.failures)
        assertEquals(now + 90_000L, b2.retryAtMillis)

        // A dan B masih jeda → pilih penyedia GRATIS berikutnya (C).
        now += 46_000L
        val outcome = r.extractStructuredPromo(post("p4"), local, FreeAiConfig())
        assertEquals("Dijawab oleh AI-3: Qwen", outcome.providerUsed)
        assertTrue(store.readGuard().healthFor(AiProviderId.AI_3).isHealthy)

        // Pemeriksaan tidak berulang selama jeda: A hanya disentuh sekali, B dua kali.
        assertEquals(1, requestsFor("openai"))
        assertEquals(2, requestsFor("gemini"))
        assertEquals(1, requestsFor("qwen"))
        // AI-9 (Firebase) terkunci tanpa konfirmasi Spark; model lain di luar daftar tidak pernah dipanggil.
        assertTrue(server.sent.all { it.model in setOf("openai", "gemini", "qwen") })
    }

    // ------------------------------------------------------------------ 3: semua tidak tersedia

    @Test
    fun allProvidersUnavailableMeansDegradedOfflineModeQueueAndNoRequests() = runBlocking {
        val coolingAll = verifiedGuard(t0).let { g ->
            g.copy(health = AiProviderId.entries.filter { it.costRoute == CostRoute.KEYLESS_NO_ACCOUNT }
                .associate { it.name to ProviderHealth(CostSignal.FREE_QUOTA_EXHAUSTED.name, "kuota", 3, t0 - 60_000L, t0, t0 + 2 * 3_600_000L) })
        }
        val store = InMemoryFreeAiGuardStore(coolingAll)

        // Ekstraksi tetap jalan (AI Offline) tanpa satu pun request.
        assertEquals("Dijawab oleh AI Offline v1.0", router(store).extractStructuredPromo(post("p1"), local, FreeAiConfig()).providerUsed)
        assertTrue(server.sent.isEmpty())

        // UI: Offline Degraded Mode, dengan jadwal cek ulang (bukan polling).
        val status = FreeAiRecovery.cloudStatus(store.readGuard(), AiProviderId.AUTO, now, 0L)
        assertEquals(CloudMode.DEGRADED_OFFLINE, status.mode)
        assertEquals(t0 + 2 * 3_600_000L, status.nextRetryAtMillis)

        // Chatbot jujur: tidak berpura-pura AI generatif bekerja.
        val chat = AiChatbotRepository(guardStore = store, clock = { now }, client = client)
        try {
            chat.streamApkSummaryReply("Promo kopi gratis?", emptyList(), emptyList(), emptyList()) { _, _ -> }
            fail("Tidak boleh ada jawaban AI saat semua penyedia gratis tidak tersedia")
        } catch (e: NoFreeAiAvailableException) {
            assertEquals(t0 + 2 * 3_600_000L, e.retryAtMillis)
        }
        assertTrue(server.sent.isEmpty())

        // Permintaan aman masuk antrean; duplikat & data sensitif ditolak.
        val queued = SafeAiQueue.enqueue(store.readGuard(), "Promo kopi gratis?", now, "q1")
        assertTrue(queued is EnqueueResult.Queued)
        val afterQueue = (queued as EnqueueResult.Queued).state
        assertTrue(SafeAiQueue.enqueue(afterQueue, "  promo KOPI gratis? ", now, "q2") is EnqueueResult.AlreadyQueued)
        assertTrue(SafeAiQueue.enqueue(afterQueue, "password: rahasia123 tolong simpan", now, "q3") is EnqueueResult.Rejected)
        assertTrue(SafeAiQueue.enqueue(afterQueue, "bayar pakai 4111 1111 1111 1111", now, "q4") is EnqueueResult.Rejected)

        // Jawaban offline diberi label jelas "bukan AI generatif".
        assertTrue(OfflineDigest.BADGE.contains("bukan AI generatif"))
        assertTrue(OfflineDigest.answer("ringkas 30 hari", emptyList(), emptyList(), now).contains("Belum ada postingan"))
    }

    // ------------------------------------------------------------------ 4: penyedia gratis kembali tersedia

    @Test
    fun freeProviderComesBackAndQueuedQuestionIsAnsweredOnce() = runBlocking {
        val waiting = verifiedGuard(t0).copy(
            health = mapOf(
                AiProviderId.AI_1.name to ProviderHealth(CostSignal.FREE_QUOTA_EXHAUSTED.name, "kuota", 2, t0 - 600_000L, t0 - 60_000L, t0 + 60_000L)
            )
        )
        val queued = SafeAiQueue.enqueue(waiting, "Ada promo kopi gratis?", t0, "q1") as EnqueueResult.Queued
        val store = InMemoryFreeAiGuardStore(queued.state)
        server.reply("openai", 200, "Ada 1 promo kopi gratis di Kota Kasablanka.")
        val chat = AiChatbotRepository(guardStore = store, clock = { now }, client = client)
        var slept = 0L
        val processor = SafeAiQueueProcessor(store, chat, clock = { now }, sleeper = { slept += it; now += it })

        // Masih jeda: AI-1 belum boleh dicek. Model lain sengaja tidak ada → 503 → jeda juga.
        server.fallback = Triple(503, "busy", null)
        now = t0 + 61_000L
        val result = processor.process(emptyList(), emptyList(), maxItems = 3, maxWaitMs = 60_000L)

        assertEquals(1, result.answered)
        assertEquals(0, result.remaining)
        val guard = store.readGuard()
        assertTrue(guard.healthFor(AiProviderId.AI_1).isHealthy)          // aktif kembali otomatis
        assertEquals(now, guard.healthFor(AiProviderId.AI_1).lastSuccessAtMillis)
        assertTrue(guard.aiQueue.single().isAnswered)
        assertNotNull(AiAnswerCache.lookup(guard, "ada promo kopi gratis", now)) // cache untuk mode offline berikutnya
        assertEquals(1, requestsFor("openai-fast") + requestsFor("openai"))
        assertEquals(CloudMode.READY, FreeAiRecovery.cloudStatus(guard, AiProviderId.AUTO, now + 46_000L, 0L).mode)
    }

    // ------------------------------------------------------------------ 5: penyedia berubah jadi berbayar

    @Test
    fun providerSwitchingToPaidIsBlockedAndNeverCalledAgain() = runBlocking {
        val store = InMemoryFreeAiGuardStore(verifiedGuard(t0))
        val r = router(store)

        // a) Katalog berubah: AI-1 kini butuh tier "seed" → diblokir otomatis sebelum request apa pun.
        server.catalog = allKeylessFreeCatalog.joinToString(",", "[", "]") { m ->
            val tier = if (m.primaryName == "openai") "seed" else "anonymous"
            """{"name":"${m.primaryName}","tier":"$tier"}"""
        }
        now += FreeAiPolicy.CATALOG_CHECK_INTERVAL_MS
        assertTrue(r.refreshCatalogIfDue())
        assertTrue(store.readGuard().isBlocked(AiProviderId.AI_1))
        assertEquals(FreeAiPolicy.SOURCE_CATALOG, store.readGuard().blockFor(AiProviderId.AI_1)!!.source)

        // b) Saat dipakai, AI-2 meminta pembayaran (HTTP 402 x402 tanpa pesan batas gratis) → diblokir.
        server.reply("gemini", 402, """{"error":"Payment Required"}""")
        server.reply("qwen", 200, extractionJson)
        r.extractStructuredPromo(post("p1"), local, FreeAiConfig())
        assertTrue(store.readGuard().isBlocked(AiProviderId.AI_2))
        assertEquals(FreeAiPolicy.SOURCE_RUNTIME, store.readGuard().blockFor(AiProviderId.AI_2)!!.source)
        assertFalse(FreeTierValidator.check(store.readGuard(), AiProviderId.AI_2, now).allowed)

        // Pemakaian berikutnya: penyedia yang diblokir tidak pernah dipanggil lagi; jawaban dari penyedia gratis.
        now += 46_000L
        assertEquals("Dijawab oleh AI-3: Qwen", r.extractStructuredPromo(post("p2"), local, FreeAiConfig()).providerUsed)
        now += 46_000L
        r.extractStructuredPromo(post("p3"), local, FreeAiConfig())
        assertEquals(0, requestsFor("openai"))
        assertEquals(1, requestsFor("gemini"))
    }

    // ------------------------------------------------------------------ penjaga & validator

    @Test
    fun x402PaymentHeadersAreRejectedBeforeLeavingThePhone() {
        val request = Request.Builder().url("https://text.pollinations.ai/").header("X-PAYMENT", "signed").get().build()
        try {
            client.newCall(request).execute().close()
            fail("Bukti pembayaran tidak boleh pernah dikirim")
        } catch (expected: FreeOnlyViolationException) {
            assertTrue(server.sent.isEmpty())
        }
    }

    @Test
    fun freeTierValidatorRejectsUnknownPriceStaleValidationAndBilling() {
        val fresh = FreeAiGuardState()
        assertFalse(FreeTierValidator.check(fresh, AiProviderId.AI_1, t0).allowed) // belum divalidasi
        val verified = verifiedGuard(t0)
        assertTrue(FreeTierValidator.check(verified, AiProviderId.AI_1, t0).allowed)
        assertFalse(FreeTierValidator.check(verified, AiProviderId.AI_1, t0 + FreeAiPolicy.CATALOG_MAX_AGE_MS + 1).allowed)
        val unknownTier = FreeAiPolicy.applyCatalog(fresh, listOf(id.hpdealfinder.data.ai.CatalogModel(setOf("openai"), null, false)), t0)
        assertFalse(FreeTierValidator.check(unknownTier, AiProviderId.AI_1, t0).allowed)
        assertFalse(FreeTierValidator.check(verified, AiProviderId.AI_9, t0).allowed) // butuh konfirmasi Spark
        assertFalse(FreeTierValidator.check(verified, AiProviderId.AUTO, t0).allowed)
    }

    @Test
    fun exponentialBackoffIsCappedAndRespectsServerWait() {
        val rate = CostVerdict(CostSignal.RATE_LIMITED, "x")
        assertEquals(45_000L, FreeAiRecovery.backoffMs(rate, AiProviderId.AI_1, 1, t0))
        assertEquals(90_000L, FreeAiRecovery.backoffMs(rate, AiProviderId.AI_1, 2, t0))
        assertEquals(180_000L, FreeAiRecovery.backoffMs(rate, AiProviderId.AI_1, 3, t0))
        assertEquals(10L * 60 * 1000, FreeAiRecovery.backoffMs(rate, AiProviderId.AI_1, 20, t0))
        assertEquals(15L * 60 * 1000, FreeAiRecovery.backoffMs(rate.copy(retryAfterMs = 15L * 60 * 1000), AiProviderId.AI_1, 1, t0))
        val quota = CostVerdict(CostSignal.FREE_QUOTA_EXHAUSTED, "x")
        assertEquals(6L * 60 * 60 * 1000, FreeAiRecovery.backoffMs(quota, AiProviderId.AI_1, 30, t0))
        // Kuota Gemini gratis pulih tengah malam Pasifik.
        assertEquals(FreeAiPolicy.nextPacificMidnightMillis(t0) - t0, FreeAiRecovery.backoffMs(quota, AiProviderId.AI_9, 1, t0))
        // Sinyal biaya tidak pernah "ditunggu": langsung blokir.
        val paid = FreeAiRecovery.recordFailure(verifiedGuard(t0), AiProviderId.AI_1, CostVerdict(CostSignal.PAYMENT_REQUIRED, "402"), t0)
        assertTrue(paid.isBlocked(AiProviderId.AI_1))
        assertNull(paid.health[AiProviderId.AI_1.name])
    }
}
