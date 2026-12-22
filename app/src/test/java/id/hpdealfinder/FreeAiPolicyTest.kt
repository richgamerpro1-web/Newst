package id.hpdealfinder

import id.hpdealfinder.data.ai.AiChatbotRepository
import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.CatalogModel
import id.hpdealfinder.data.ai.CostRoute
import id.hpdealfinder.data.ai.CostSignal
import id.hpdealfinder.data.ai.FreeAiConfig
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiHttp
import id.hpdealfinder.data.ai.FreeAiPolicy
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.ai.FreeOnlyViolationException
import id.hpdealfinder.data.ai.InMemoryFreeAiGuardStore
import id.hpdealfinder.data.ai.KeylessRateGate
import id.hpdealfinder.data.ai.LocalClassificationResult
import id.hpdealfinder.data.ai.NoFreeAiAvailableException
import id.hpdealfinder.data.ai.PollinationsCatalog
import id.hpdealfinder.data.ai.costRoute
import id.hpdealfinder.data.ai.usesDebugAppCheck
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.ui.components.ProviderBadge
import id.hpdealfinder.ui.components.providerBadge
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** Aturan final: AI cloud GRATIS saja. Semua tes di sini berjalan tanpa jaringan. */
class FreeAiPolicyTest {

    private val keyless = AiProviderId.entries.filter { it.costRoute == CostRoute.KEYLESS_NO_ACCOUNT }

    // ------------------------------------------------------------------ rute biaya

    @Test
    fun onlyFirebaseNeedsSparkAndEverythingElseIsKeyless() {
        assertEquals(CostRoute.FIREBASE_SPARK_ONLY, AiProviderId.AI_9.costRoute)
        assertEquals(8, keyless.size)
        assertNull(AiProviderId.AUTO.costRoute)
        assertNull(AiProviderId.AI_OFFLINE.costRoute)
    }

    /** Penilaian reCAPTCHA bisa ditagih di atas kuota, jadi APK harian ("cepat") tidak boleh memintanya. */
    @Test
    fun onlyReleaseBuildMayUseRecaptchaAppCheck() {
        assertTrue(usesDebugAppCheck("debug"))
        assertTrue(usesDebugAppCheck("cepat"))
        assertFalse(usesDebugAppCheck("release"))
    }

    @Test
    fun firebaseIsLockedByDefaultAndUnvalidatedModelsAreRejected() {
        val fresh = FreeAiGuardState()
        assertFalse(fresh.isUsable(AiProviderId.AI_9))
        assertFalse(fresh.firebaseAllowed())
        // Harga belum diketahui (katalog belum pernah dicek) → tidak ada yang boleh dipakai.
        assertTrue(fresh.usableProviders().isEmpty())
        assertEquals(keyless.toSet(), verifiedGuard(1L).usableProviders().toSet())
    }

    // ------------------------------------------------------------------ klasifikasi HTTP / error

    @Test
    fun http402WithoutFreeLimitMessageMeansPaymentRequired() {
        assertEquals(CostSignal.PAYMENT_REQUIRED, FreeAiPolicy.classifyHttp(402, "", keyless = true).signal)
        assertEquals(CostSignal.PAYMENT_REQUIRED, FreeAiPolicy.classifyHttp(402, "Payment Required", keyless = false).signal)
    }

    /** Jawaban asli Pollinations (dicek langsung 2026-12-20): HTTP 402 dipakai untuk batas gratis. */
    private val pollinationsFreeLimitBody =
        "Free limit reached: 1 reply every 45 seconds per network. Please wait 44 seconds or " +
            "[get unlimited replies](https://enter.pollinations.ai/?ref=text), then try again. " +
            "If you're using someone else's app, ask whoever runs it to switch to a Pollinations API key."

    @Test
    fun pollinationsFreeLimit402MeansWaitNotPay() {
        val verdict = FreeAiPolicy.classifyHttp(402, pollinationsFreeLimitBody, keyless = true)
        assertEquals(CostSignal.RATE_LIMITED, verdict.signal)
        assertEquals(45_000L, verdict.retryAfterMs)
        assertNull(FreeAiPolicy.blockSourceFor(verdict, AiProviderId.AI_1))
        assertEquals(45_000L, FreeAiPolicy.cooldownMs(verdict, AiProviderId.AI_1))
    }

    @Test
    fun waitTimeComesFromTextOrRetryAfterHeader() {
        assertEquals(31_000L, FreeAiPolicy.parseWaitMs("too many requests, retry in 30 seconds"))
        assertEquals(46_000L, FreeAiPolicy.parseWaitMs("1 reply every 45 seconds per network"))
        assertEquals(13_000L, FreeAiPolicy.parseWaitMs("slow down", retryAfterHeader = "12"))
        assertNull(FreeAiPolicy.parseWaitMs("slow down", retryAfterHeader = "Wed, 21 Oct 2026 07:28:00 GMT"))
        assertEquals(60L * 60 * 1000, FreeAiPolicy.parseWaitMs("please wait 99999 seconds"))
        val header = FreeAiPolicy.classifyHttp(429, "", keyless = true, retryAfterHeader = "20")
        assertEquals(21_000L, header.retryAfterMs)
    }

    @Test
    fun modelMissingFromFreeApiIsDisabledNotPaid() {
        val notOnClassic = FreeAiPolicy.classifyHttp(
            404,
            "Model \"mistral\" isn't on the Classic API. Free models: https://text.pollinations.ai/models.",
            keyless = true
        )
        assertEquals(CostSignal.MODEL_UNAVAILABLE, notOnClassic.signal)
        assertEquals(FreeAiPolicy.SOURCE_CATALOG, FreeAiPolicy.blockSourceFor(notOnClassic, AiProviderId.AI_6))

        val broken = FreeAiPolicy.classifyHttp(
            400,
            "{\"success\":false,\"error\":{\"message\":\"Invalid model or alias: \\\"openai/gpt-6-luna:classic\\\"\"}}",
            keyless = true
        )
        assertEquals(CostSignal.TRANSIENT, broken.signal)
        assertEquals(FreeAiPolicy.BROKEN_MODEL_RETRY_MS, broken.retryAfterMs)
        assertNull(FreeAiPolicy.blockSourceFor(broken, AiProviderId.AI_1))
    }

    @Test
    fun http429IsWaitingNotPaymentAndRateLimitDiffersFromQuota() {
        val rate = FreeAiPolicy.classifyHttp(429, "Too many requests. Upgrade your plan for more.", keyless = true)
        assertEquals(CostSignal.RATE_LIMITED, rate.signal)
        val quota = FreeAiPolicy.classifyHttp(429, "Daily quota exceeded for the free tier", keyless = true)
        assertEquals(CostSignal.FREE_QUOTA_EXHAUSTED, quota.signal)
    }

    @Test
    fun authenticationFailureIsNeitherQuotaNorBilling() {
        val appCheck = FreeAiPolicy.classifyError(
            "com.google.firebase.ai.type.ServerException",
            "PERMISSION_DENIED: App Check token is invalid"
        )
        assertEquals(CostSignal.AUTH_FAILED, appCheck.signal)
        assertNull(FreeAiPolicy.blockSourceFor(appCheck, AiProviderId.AI_9))
        // Billing tetap dikenali walau ada PERMISSION_DENIED.
        val billing = FreeAiPolicy.classifyError("x.ServerException", "PERMISSION_DENIED: billing account not enabled")
        assertEquals(CostSignal.PAYMENT_REQUIRED, billing.signal)
        // Tanpa akun: 401 berarti layanan kini butuh akun → bukan gratis lagi → diblokir.
        assertEquals(CostSignal.PAYMENT_REQUIRED, FreeAiPolicy.classifyHttp(401, "Unauthorized", keyless = true).signal)
    }

    @Test
    fun keyless401MeansProviderNowNeedsAccount() {
        assertEquals(CostSignal.PAYMENT_REQUIRED, FreeAiPolicy.classifyHttp(401, "", keyless = true).signal)
    }

    @Test
    fun forbiddenWithTierOrCreditsMessageIsPayment() {
        val tier = FreeAiPolicy.classifyHttp(403, """{"error":"Model requires seed tier. Sign up at enter.pollinations.ai"}""", keyless = true)
        assertEquals(CostSignal.PAYMENT_REQUIRED, tier.signal)
        val credits = FreeAiPolicy.classifyHttp(400, "Insufficient pollen balance", keyless = true)
        assertEquals(CostSignal.PAYMENT_REQUIRED, credits.signal)
    }

    @Test
    fun plainServerErrorsAreTransient() {
        assertEquals(CostSignal.TRANSIENT, FreeAiPolicy.classifyHttp(500, "Internal error", keyless = true).signal)
        assertEquals(CostSignal.TRANSIENT, FreeAiPolicy.classifyHttp(503, "", keyless = true).signal)
        assertEquals(CostSignal.TRANSIENT, FreeAiPolicy.classifyHttp(403, "Cloudflare: access denied", keyless = true).signal)
        assertEquals(CostSignal.NONE, FreeAiPolicy.classifyHttp(200, "payment required", keyless = true).signal)
    }

    @Test
    fun geminiFreeTier429IsQuotaEvenThoughItMentionsBilling() {
        val message = "[429] You exceeded your current quota, please check your plan and billing details."
        assertEquals(
            CostSignal.FREE_QUOTA_EXHAUSTED,
            FreeAiPolicy.classifyError("com.google.firebase.ai.type.ServerException", message).signal
        )
        assertEquals(
            CostSignal.FREE_QUOTA_EXHAUSTED,
            FreeAiPolicy.classifyError("com.google.firebase.ai.type.QuotaExceededException", null).signal
        )
    }

    @Test
    fun billingErrorsDisableFirebase() {
        val verdict = FreeAiPolicy.classifyError(
            "com.google.firebase.ai.type.ServerException",
            "This API method requires billing to be enabled. Please enable billing on project"
        )
        assertEquals(CostSignal.PAYMENT_REQUIRED, verdict.signal)
        assertEquals(CostSignal.TRANSIENT, FreeAiPolicy.classifyError("java.net.SocketTimeoutException", "timeout").signal)
    }

    @Test
    fun unusableShortPaymentNoticeIsPaymentButLongAnswersAreNot() {
        assertEquals(CostSignal.PAYMENT_REQUIRED, FreeAiPolicy.classifyUnusableAnswer("Insufficient pollen balance.").signal)
        assertEquals(CostSignal.TRANSIENT, FreeAiPolicy.classifyUnusableAnswer("maaf, server sibuk").signal)
        val longStory = "Promo kopi gratis. ".repeat(60) + "payment required di kasir"
        assertEquals(CostSignal.TRANSIENT, FreeAiPolicy.classifyUnusableAnswer(longStory).signal)
        assertTrue(FreeAiPolicy.looksLikePaymentNotice("Payment required to use this model"))
        assertFalse(FreeAiPolicy.looksLikePaymentNotice("Ada 3 promo gratis hari ini di Kota Kasablanka."))
    }

    @Test
    fun providerAdsAreStrippedFromAnswers() {
        val answer = "Ringkasan: 3 promo baru.\n\n---\n**Sponsor**\n🌸 Ad 🌸\nPowered by Pollinations.AI free text APIs."
        assertEquals("Ringkasan: 3 promo baru.", FreeAiPolicy.stripProviderNotices(answer))
        assertEquals("Tanpa iklan", FreeAiPolicy.stripProviderNotices("Tanpa iklan"))
    }

    // ------------------------------------------------------------------ penjaga request keyless

    @Test
    fun keylessRequestsMustTargetKnownFreeHostWithoutCredentials() {
        assertNull(FreeAiPolicy.keylessRequestViolation("text.pollinations.ai", listOf("Content-Type", "Accept"), listOf("model", "json", "private")))
        assertNotNull(FreeAiPolicy.keylessRequestViolation("gen.pollinations.ai", emptyList(), emptyList()))
        assertNotNull(FreeAiPolicy.keylessRequestViolation("text.pollinations.ai", listOf("Authorization"), emptyList()))
        assertNotNull(FreeAiPolicy.keylessRequestViolation("text.pollinations.ai", emptyList(), listOf("token")))
        assertNotNull(FreeAiPolicy.keylessRequestViolation("text.pollinations.ai", emptyList(), listOf("referrer")))
    }

    @Test
    fun interceptorBlocksOtherHostsAndCredentialsBeforeAnyNetworkCall() {
        val client = FreeAiHttp.keylessClient()
        val offHost = Request.Builder().url("https://api.openai.com/v1/chat/completions").build()
        val withKey = Request.Builder().url("https://text.pollinations.ai/models").header("Authorization", "Bearer x").build()
        listOf(offHost, withKey).forEach { request ->
            try {
                client.newCall(request).execute().close()
                fail("Request seharusnya ditolak: ${request.url}")
            } catch (expected: FreeOnlyViolationException) {
                // Ditolak sebelum keluar dari HP.
            }
        }
    }

    // ------------------------------------------------------------------ antrean

    @Test
    fun blockedProvidersLeaveTheQueueAndOfflineMeansNoCloud() {
        val state = FreeAiPolicy.block(verifiedGuard(1L), AiProviderId.AI_1, "HTTP 402", FreeAiPolicy.SOURCE_RUNTIME, 1L)
        val queue = FreeAiPolicy.freeQueue(AiProviderId.AUTO, state)
        assertFalse(AiProviderId.AI_1 in queue)
        assertFalse(AiProviderId.AI_9 in queue)
        assertEquals(AiProviderId.AI_2, queue.first())
        assertTrue(FreeAiPolicy.freeQueue(AiProviderId.AI_OFFLINE, state).isEmpty())
        // Penyedia pilihan yang diblokir tidak "dipaksa": antrean tetap hanya yang gratis.
        assertEquals(queue, FreeAiPolicy.freeQueue(AiProviderId.AI_1, state))
    }

    @Test
    fun chatQueuePutsConfirmedFirebaseFirstOtherwiseKeylessOnly() {
        val verified = verifiedGuard(1L)
        val locked = FreeAiPolicy.chatQueue(AiProviderId.AUTO, verified)
        assertEquals(AiProviderId.AI_1, locked.first())
        assertFalse(AiProviderId.AI_9 in locked)
        val confirmed = FreeAiPolicy.chatQueue(AiProviderId.AUTO, verified.copy(firebaseNoBillingConfirmed = true))
        assertEquals(AiProviderId.AI_9, confirmed.first())
        assertEquals(AiProviderId.AI_4, FreeAiPolicy.chatQueue(AiProviderId.AI_4, verified).first())
    }

    @Test
    fun nextFreeSlotWaitsForEarliestCooldownOrReportsNothingToWaitFor() {
        val now = 1_000_000L
        val cooldowns = mapOf(AiProviderId.AI_1 to now + 60_000L, AiProviderId.AI_2 to now + 30_000L)
        assertEquals(
            now + 30_000L,
            FreeAiPolicy.nextFreeSlotAt(listOf(AiProviderId.AI_1, AiProviderId.AI_2), { cooldowns[it] ?: 0L }, now)
        )
        assertEquals(now, FreeAiPolicy.nextFreeSlotAt(listOf(AiProviderId.AI_3), { 0L }, now))
        assertNull(FreeAiPolicy.nextFreeSlotAt(emptyList(), { 0L }, now))
    }

    @Test
    fun cooldownsWaitInsteadOfSwitchingToPaid() {
        assertEquals(FreeAiPolicy.QUOTA_COOLDOWN_MS, FreeAiPolicy.cooldownFor(CostSignal.FREE_QUOTA_EXHAUSTED, AiProviderId.AI_1))
        assertEquals(FreeAiPolicy.QUOTA_COOLDOWN_MS * 2, FreeAiPolicy.cooldownFor(CostSignal.FREE_QUOTA_EXHAUSTED, AiProviderId.AI_9))
        assertEquals(FreeAiPolicy.TRANSIENT_COOLDOWN_MS, FreeAiPolicy.cooldownFor(CostSignal.TRANSIENT, AiProviderId.AI_3))
    }

    // ------------------------------------------------------------------ katalog: perubahan terdeteksi

    @Test
    fun catalogParserReadsPollinationsShapes() {
        val array = """[
            {"name":"openai","tier":"anonymous","aliases":"gpt-4.1-mini"},
            {"name":"openai-large","tier":"flower"},
            {"name":"searchgpt","tier":"seed","requiresKey":false},
            {"name":"mistral","paid":true},
            "llama"
        ]"""
        val models = PollinationsCatalog.parse(array)!!
        assertEquals(5, models.size)
        assertTrue(models.first { "openai" in it.names }.isKeylessFree)
        assertTrue("gpt-4.1-mini" in models.first { "openai" in it.names }.names)
        assertFalse(models.first { "openai-large" in it.names }.isKeylessFree)
        assertFalse(models.first { "mistral" in it.names }.isKeylessFree)
        // Tanpa tier tertulis = harga tidak diketahui = ditolak.
        assertFalse(models.first { "llama" in it.names }.isKeylessFree)

        assertEquals(1, PollinationsCatalog.parse("""{"models":[{"id":"qwen","tier":"anonymous"}]}""")!!.size)
        assertNull(PollinationsCatalog.parse("<html>maintenance</html>"))
        assertNull(PollinationsCatalog.parse("[]"))
    }

    @Test
    fun liveCatalogKeepsOnlyListedFreeModelAndUsesItsOfficialName() {
        // Isi asli GET text.pollinations.ai/models pada 2026-12-20: hanya satu model gratis tanpa akun.
        val live = """[{"name":"openai-fast","description":"no reasoning","tier":"anonymous",
            "aliases":["openai","gpt-oss","gpt-oss-20b","ovh-reasoning"],"input_modalities":["text"]}]"""
        val models = PollinationsCatalog.parse(live)!!
        val state = FreeAiPolicy.applyCatalog(FreeAiGuardState(), models, 100L)

        assertFalse(state.isBlocked(AiProviderId.AI_1))
        assertEquals("openai-fast", state.requestModelFor(AiProviderId.AI_1))
        val missing = keyless - AiProviderId.AI_1
        assertTrue(missing.all { state.isBlocked(it) })
        assertTrue(missing.all { state.blockFor(it)!!.source == FreeAiPolicy.SOURCE_CATALOG })
        assertEquals(listOf(AiProviderId.AI_1), FreeAiPolicy.freeQueue(AiProviderId.AUTO, state))
        assertEquals(100L, state.lastAutoDisableMillis)

        // Model tanpa catatan katalog tetap memakai id bawaannya.
        assertEquals("mistral", FreeAiGuardState().requestModelFor(AiProviderId.AI_6))
    }

    @Test
    fun keylessGateAllowsOneRequestPer45SecondsAndHonoursServerWait() {
        KeylessRateGate.resetForTest()
        try {
            assertTrue(KeylessRateGate.tryAcquire(1_000L))
            assertFalse(KeylessRateGate.tryAcquire(1_000L + 44_999L))
            assertEquals(46_000L, KeylessRateGate.nextAllowedAtMillis())
            assertTrue(KeylessRateGate.tryAcquire(46_000L))

            // Server minta tunggu lebih lama → semua request keyless ikut tertahan.
            KeylessRateGate.holdUntil(200_000L)
            assertFalse(KeylessRateGate.tryAcquire(150_000L))
            // Hold lebih pendek tidak memajukan jadwal.
            KeylessRateGate.holdUntil(10L)
            assertEquals(200_000L, KeylessRateGate.nextAllowedAtMillis())
            assertTrue(KeylessRateGate.tryAcquire(200_000L))
        } finally {
            KeylessRateGate.resetForTest()
        }
    }

    @Test
    fun catalogChangeToPaidTierAutoDisablesProvider() {
        val freeCatalog = listOf(CatalogModel(setOf("openai-large"), "anonymous", false))
        val first = FreeAiPolicy.applyCatalog(FreeAiGuardState(), freeCatalog, 10L)
        assertFalse(first.isBlocked(AiProviderId.AI_7))

        val paidCatalog = listOf(CatalogModel(setOf("openai-large"), "flower", false))
        val changed = FreeAiPolicy.applyCatalog(first, paidCatalog, 20L)
        assertTrue(changed.isBlocked(AiProviderId.AI_7))
        val block = changed.blockFor(AiProviderId.AI_7)!!
        assertEquals(FreeAiPolicy.SOURCE_CATALOG, block.source)
        assertTrue(block.reason.startsWith("Perubahan terdeteksi"))
        assertEquals(20L, changed.lastAutoDisableMillis)

        // Kembali gratis di katalog → aktif lagi otomatis (blokir dari katalog saja).
        val back = FreeAiPolicy.applyCatalog(changed, freeCatalog, 30L)
        assertFalse(back.isBlocked(AiProviderId.AI_7))
    }

    @Test
    fun userReenableIsRespectedUntilCatalogChangesAgain() {
        val paid = listOf(CatalogModel(setOf("searchgpt"), "seed", false))
        val blocked = FreeAiPolicy.applyCatalog(FreeAiGuardState(), paid, 1L)
        assertTrue(blocked.isBlocked(AiProviderId.AI_8))

        val reenabled = FreeAiPolicy.reenable(blocked, AiProviderId.AI_8)
        assertFalse(reenabled.isBlocked(AiProviderId.AI_8))
        // Katalog sama → tetap aktif sesuai keputusan pengguna.
        assertFalse(FreeAiPolicy.applyCatalog(reenabled, paid, 2L).isBlocked(AiProviderId.AI_8))
        // Katalog berubah lagi → dimatikan lagi.
        val nectar = listOf(CatalogModel(setOf("searchgpt"), "nectar", false))
        assertTrue(FreeAiPolicy.applyCatalog(reenabled, nectar, 3L).isBlocked(AiProviderId.AI_8))
    }

    @Test
    fun runtimePaymentBlocksSurviveFreeCatalog() {
        val blocked = FreeAiPolicy.block(FreeAiGuardState(), AiProviderId.AI_1, "HTTP 402", FreeAiPolicy.SOURCE_RUNTIME, 5L)
        val free = listOf(CatalogModel(setOf("openai"), "anonymous", false))
        assertTrue(FreeAiPolicy.applyCatalog(blocked, free, 6L).isBlocked(AiProviderId.AI_1))
    }

    @Test
    fun catalogRefusalBlocksEveryKeylessModelAndFailureChangesNothing() {
        val refused = FreeAiPolicy.blockAllKeyless(FreeAiGuardState(), "Katalog: HTTP 402", 7L)
        assertTrue(keyless.all { refused.isBlocked(it) })
        assertTrue(refused.usableProviders().isEmpty())

        val failed = FreeAiPolicy.catalogCheckFailed(FreeAiGuardState(), 1_000_000_000L)
        assertTrue(failed.blocks.isEmpty())
        assertFalse(FreeAiPolicy.isCatalogCheckDue(failed, 1_000_000_000L))
        assertTrue(FreeAiPolicy.isCatalogCheckDue(failed, 1_000_000_000L + FreeAiPolicy.CATALOG_RETRY_AFTER_FAILURE_MS))
    }

    // ------------------------------------------------------------------ Firebase: Spark + jatah harian

    @Test
    fun firebaseNeedsConfirmationAndStopsAtDailyCap() {
        val now = 1_766_200_000_000L
        val (lockedState, lockedOk) = FreeAiPolicy.reserveFirebaseCall(FreeAiGuardState(), now)
        assertFalse(lockedOk)
        assertEquals(0, lockedState.firebaseDayCount)

        var state = FreeAiPolicy.setFirebaseNoBillingConfirmed(FreeAiGuardState(), true, now)
        repeat(3) {
            val (next, ok) = FreeAiPolicy.reserveFirebaseCall(state, now, dailyCap = 3)
            assertTrue(ok)
            state = next
        }
        val (capped, ok) = FreeAiPolicy.reserveFirebaseCall(state, now, dailyCap = 3)
        assertFalse(ok)
        assertEquals(3, FreeAiPolicy.firebaseCallsUsedToday(capped, now))

        // Hari kuota berikutnya (tengah malam Pasifik) → jatah kembali.
        val tomorrow = FreeAiPolicy.nextPacificMidnightMillis(now) + 1
        assertEquals(0, FreeAiPolicy.firebaseCallsUsedToday(capped, tomorrow))
        assertTrue(FreeAiPolicy.reserveFirebaseCall(capped, tomorrow, dailyCap = 3).second)
    }

    @Test
    fun billingBlockLocksFirebaseUntilUserConfirmsAgain() {
        val now = 50L
        val confirmed = FreeAiPolicy.setFirebaseNoBillingConfirmed(FreeAiGuardState(), true, now)
        val blocked = FreeAiPolicy.block(confirmed, AiProviderId.AI_9, "Butuh billing", FreeAiPolicy.SOURCE_BILLING, now)
        assertFalse(blocked.firebaseAllowed())
        assertFalse(FreeAiPolicy.reserveFirebaseCall(blocked, now).second)
        val reconfirmed = FreeAiPolicy.setFirebaseNoBillingConfirmed(blocked, true, now + 1)
        assertTrue(reconfirmed.firebaseAllowed())
        val revoked = FreeAiPolicy.setFirebaseNoBillingConfirmed(reconfirmed, false, now + 2)
        assertFalse(revoked.isUsable(AiProviderId.AI_9))
    }

    @Test
    fun pacificDayKeyMatchesGeminiQuotaReset() {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(2026, Calendar.DECEMBER, 20, 7, 59, 0) // 23:59 PST tanggal 19
        val beforeReset = utc.timeInMillis
        assertEquals("2026-12-19", FreeAiPolicy.pacificDayKey(beforeReset))
        assertEquals("2026-12-20", FreeAiPolicy.pacificDayKey(beforeReset + 60_000L))
        assertEquals(beforeReset + 60_000L, FreeAiPolicy.nextPacificMidnightMillis(beforeReset))
    }

    // ------------------------------------------------------------------ simpan & UI

    @Test
    fun guardStateSurvivesJsonRoundTripAndOldDataLoads() {
        val json = Json { ignoreUnknownKeys = true }
        val state = FreeAiPolicy.block(
            FreeAiPolicy.setFirebaseNoBillingConfirmed(FreeAiGuardState(), true, 9L),
            AiProviderId.AI_3, "HTTP 402", FreeAiPolicy.SOURCE_RUNTIME, 10L
        )
        val restored = json.decodeFromString<FreeAiGuardState>(json.encodeToString(state))
        assertEquals(state, restored)
        assertEquals(FreeAiGuardState(), json.decodeFromString<FreeAiGuardState>("{}"))
        assertFalse(json.decodeFromString<FreeAiGuardState>("""{"futureField":1}""").firebaseNoBillingConfirmed)
    }

    @Test
    fun settingsBadgesFollowGuardState() {
        val state = FreeAiPolicy.block(verifiedGuard(1L), AiProviderId.AI_2, "HTTP 402", FreeAiPolicy.SOURCE_RUNTIME, 1L)
        assertEquals(ProviderBadge.ACTIVE, providerBadge(state, AiProviderId.AI_1, 2L))
        assertEquals(ProviderBadge.BLOCKED, providerBadge(state, AiProviderId.AI_2, 2L))
        assertEquals(ProviderBadge.LOCKED, providerBadge(state, AiProviderId.AI_9, 2L))
        assertEquals(ProviderBadge.UNVERIFIED, providerBadge(FreeAiGuardState(), AiProviderId.AI_1, 2L))
    }

    // ------------------------------------------------------------------ router & chatbot tanpa jaringan

    private val promoLocal = LocalClassificationResult(
        modelId = "semantic-instant-v1",
        isPromo = true,
        relevanceScore = 80,
        bestCapability = "BARANG_GRATIS",
        category = "FREEBIES",
        effortLevel = "GRATIS_MURNI",
        detectedCapabilities = listOf("BARANG_GRATIS"),
        validityIntent = "AKTIF"
    )

    private fun allBlockedButCatalogFresh(): FreeAiGuardState {
        val now = System.currentTimeMillis()
        return FreeAiPolicy.blockAllKeyless(FreeAiGuardState(), "test", now).copy(lastCatalogCheckMillis = now)
    }

    @Test
    fun routerWaitsWithOfflineAnswerWhenNoFreeProviderIsLeft() = runBlocking {
        val router = FreeAiRouter(guardStore = InMemoryFreeAiGuardStore(allBlockedButCatalogFresh()))
        val post = RawThreadPost(
            postId = "p1",
            author = "@promomall",
            text = "GRATIS es kopi di Kota Kasablanka hari ini",
            postUrl = "https://www.threads.com/@promomall/post/FREEONLY1",
            publishedAtIso = "2026-12-20",
            sourceMethod = "test",
            takenAtMillis = System.currentTimeMillis()
        )
        val outcome = router.extractStructuredPromo(post, promoLocal, FreeAiConfig(AiProviderId.AUTO))
        assertEquals("Dijawab oleh AI Offline v1.0", outcome.providerUsed)
        assertNull(router.nextFreeSlotAt(AiProviderId.AUTO))
    }

    @Test
    fun chatbotRefusesToRunWithoutAFreeProvider() = runBlocking {
        val repo = AiChatbotRepository(guardStore = InMemoryFreeAiGuardStore(allBlockedButCatalogFresh()))
        try {
            repo.streamApkSummaryReply("Ringkas", emptyList(), emptyList(), emptyList()) { _, _ -> }
            fail("Tanpa AI gratis chatbot harus menunggu, bukan menjawab lewat jalur lain")
        } catch (e: NoFreeAiAvailableException) {
            assertNull(e.retryAtMillis)
        }
        val offline = AiChatbotRepository()
        try {
            offline.streamApkSummaryReply("Ringkas", emptyList(), emptyList(), emptyList(), AiProviderId.AI_OFFLINE) { _, _ -> }
            fail("Mode AI Offline tidak boleh memanggil AI cloud")
        } catch (e: NoFreeAiAvailableException) {
            assertTrue(e.reason.contains("Offline"))
        }
    }

    @Test
    fun chatTextParserHandlesPlainTextOpenAiShapeAndAds() {
        val repo = AiChatbotRepository()
        assertEquals("Halo!", repo.extractChatText("Halo!\n\n---\nPowered by Pollinations.AI"))
        assertEquals("Ringkas", repo.extractChatText("""{"choices":[{"message":{"content":"Ringkas"}}]}"""))
        assertEquals("", repo.extractChatText("   "))
    }
}
