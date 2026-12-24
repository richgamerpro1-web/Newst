package id.hpdealfinder

import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.CostSignal
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiHttp
import id.hpdealfinder.data.ai.FreeGateway
import id.hpdealfinder.data.ai.FreeTierValidator
import id.hpdealfinder.data.ai.GatewayModel
import id.hpdealfinder.data.ai.GatewayPolicy
import id.hpdealfinder.data.ai.GatewayState
import id.hpdealfinder.data.ai.InMemoryFreeAiGuardStore
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gerbang Kilo: diam sebelum disetujui, hanya model berharga nol, tanpa kredensial, dan jatahnya dibatasi sendiri. */
class FreeGatewayTest {

    private val now = TUESDAY_NOON

    private fun entry(
        id: String,
        isFree: Boolean = true,
        pricing: String? = """{"prompt":"0","completion":"0.0000000","request":"0"}""",
        parameters: String = """["temperature","response_format"]""",
        index: Int? = null,
        canSkipReasoning: Boolean = false,
        description: String = ""
    ) = buildString {
        append("""{"id":"$id","isFree":$isFree,"supported_parameters":$parameters,"description":"$description"""")
        if (pricing != null) append(""","pricing":$pricing""")
        if (index != null) append(""","preferredIndex":$index""")
        if (canSkipReasoning) append(""","opencode":{"variants":{"none":{"reasoning":{"enabled":false}}}}""")
        append('}')
    }

    private fun catalog(vararg entries: String) = """{"data":[${entries.joinToString(",")}]}"""

    private fun answer(text: String, cost: String = "0") =
        """{"choices":[{"message":{"content":${JSONObject.quote(text)}}}],"usage":{"cost":$cost}}"""

    private val twoModels = catalog(entry("maker/satu-free", canSkipReasoning = true), entry("maker/dua:free", index = 1))

    private fun store(accepted: Boolean) = InMemoryFreeAiGuardStore(FreeAiGuardState(gateway = GatewayState(accepted = accepted)))

    private fun gateway(store: InMemoryFreeAiGuardStore, server: RecordingServer) =
        FreeGateway(store, clock = { now }, client = FreeAiHttp.keylessClient(testResponder = server))

    private suspend fun FreeGateway.ask() = complete(JSONArray().put(JSONObject().put("role", "user").put("content", "halo")), maxTokens = 100, temperature = 0.2)

    // ------------------------------------------------------------------ katalog

    @Test
    fun onlyModelsWhoseEveryPriceIsZeroPass() {
        val models = GatewayPolicy.parseCatalog(
            catalog(
                entry("maker/gratis:free"),
                entry("maker/berbayar:free", pricing = """{"prompt":"0","completion":"0.000002"}"""),
                entry("maker/biaya-request:free", pricing = """{"prompt":"0","completion":"0","request":"0.01"}"""),
                entry("maker/harga-kosong:free", pricing = null),
                entry("maker/harga-aneh:free", pricing = """{"prompt":"0","completion":"gratis"}"""),
                entry("maker/tanpa-jawaban:free", pricing = """{"prompt":"0"}"""),
                entry("maker/tidak-ditandai:free", isFree = false),
                entry("maker/tanpa-akhiran"),
                entry("~maker/alias:free"),
                entry("stealth/rahasia:free"),
                entry("maker/masa-coba:free", description = "For trial use only"),
                entry("maker/kecil-3b:free"),
                entry("maker/bukan-percakapan:free", parameters = """["tools"]""")
            )
        )
        assertEquals(listOf("maker/gratis:free"), models!!.map { it.id })
        assertNull("halaman error bukan katalog", GatewayPolicy.parseCatalog("<html>maintenance</html>"))
        assertEquals(emptyList<GatewayModel>(), GatewayPolicy.parseCatalog(catalog()))
    }

    @Test
    fun fastModelsAreTriedFirst() {
        val models = GatewayPolicy.parseCatalog(
            catalog(entry("a/lambat:free", index = 1), entry("a/biasa:free"), entry("a/cepat-free", index = 9, canSkipReasoning = true))
        )!!
        assertEquals(listOf("a/cepat-free", "a/lambat:free", "a/biasa:free"), models.map { it.id })
        assertEquals("cepat", models.first().shortName)
    }

    // ------------------------------------------------------------------ persetujuan

    @Test
    fun nothingIsSentBeforeTheUserAgrees() = runBlocking {
        val server = RecordingServer { _, _ -> 200 to twoModels }
        val store = store(accepted = false)
        val gateway = gateway(store, server)
        assertFalse(gateway.refreshCatalogIfDue(force = true))
        assertEquals(FreeGateway.Reply.Skipped, gateway.ask())
        assertTrue(server.sent.isEmpty())
        assertFalse(FreeTierValidator.check(store.readGuard(), AiProviderId.AI_10, now).allowed)
        assertFalse("bawaan: belum setuju", GatewayState().accepted)
    }

    @Test
    fun afterAgreeingItAnswersWithoutAnyCredential() = runBlocking {
        val server = RecordingServer { path, _ -> 200 to if (path.endsWith("/models")) twoModels else answer("Halo juga") }
        val store = store(accepted = true)
        val gateway = gateway(store, server)
        assertEquals("katalog belum dicek", FreeGateway.Reply.Skipped, gateway.ask())
        assertTrue(gateway.refreshCatalogIfDue())

        val reply = gateway.ask() as FreeGateway.Reply.Text
        assertEquals("Halo juga", reply.text)
        assertEquals("maker/satu-free", reply.model.id)
        assertEquals(1, GatewayPolicy.callsThisHour(store.readGuard().gateway, now))
        server.sent.forEach { sent ->
            assertEquals(GatewayPolicy.HOST, sent.host)
            assertTrue(sent.headers.toString(), sent.headers.none { "auth" in it || "key" in it || "cookie" in it || "payment" in it })
        }
        // Dicabut lagi: langsung berhenti.
        store.updateGuard { it.copy(gateway = GatewayPolicy.setAccepted(it.gateway, accepted = false, nowMillis = now)) }
        val before = server.sent.size
        assertEquals(FreeGateway.Reply.Skipped, gateway.ask())
        assertEquals(before, server.sent.size)
    }

    // ------------------------------------------------------------------ gangguan dan batas

    @Test
    fun busyModelIsRestedAndTheNextOneAnswers() = runBlocking {
        val server = RecordingServer { path, body ->
            when {
                path.endsWith("/models") -> 200 to twoModels
                "maker/satu-free" in body -> 429 to """{"error":{"message":"rate-limited upstream"}}"""
                else -> 200 to answer("dari model kedua")
            }
        }
        val store = store(accepted = true)
        val gateway = gateway(store, server)
        gateway.refreshCatalogIfDue()
        assertEquals("maker/dua:free", (gateway.ask() as FreeGateway.Reply.Text).model.id)
        assertEquals(listOf("maker/dua:free"), GatewayPolicy.availableModels(store.readGuard().gateway, now).map { it.id })
        gateway.ask()
        assertEquals("model yang istirahat tidak dicoba lagi", 1, server.sent.count { "maker/satu-free" in it.body })
    }

    @Test
    fun answerThatCostsMoneyRemovesTheModel() = runBlocking {
        val server = RecordingServer { path, body ->
            when {
                path.endsWith("/models") -> 200 to twoModels
                "maker/satu-free" in body -> 200 to answer("mahal", cost = "0.002")
                else -> 200 to answer("gratis")
            }
        }
        val store = store(accepted = true)
        val gateway = gateway(store, server)
        gateway.refreshCatalogIfDue()
        assertEquals("gratis", (gateway.ask() as FreeGateway.Reply.Text).text)
        assertFalse("maker/satu-free" in GatewayPolicy.availableModels(store.readGuard().gateway, now + 20 * 3_600_000L).map { it.id })
    }

    @Test
    fun errorsMeanDifferentThings() {
        val upstream = GatewayPolicy.classify(429, """{"provider_name":"x"}""", now)
        assertFalse(upstream.isWholeGateway)
        assertTrue(upstream.pauseModelMs > 0)

        val hourly = GatewayPolicy.classify(429, "too many requests", now)
        assertTrue(hourly.isWholeGateway)
        assertEquals(CostSignal.RATE_LIMITED, hourly.verdict.signal)
        assertTrue(hourly.verdict.retryAfterMs!! in 1..3_605_000L)

        // Tiba-tiba butuh akun = bukan gratis tanpa akun lagi: seluruh gerbang ditutup.
        assertEquals(CostSignal.PAYMENT_REQUIRED, GatewayPolicy.classify(401, "", now).verdict.signal)
        assertTrue(GatewayPolicy.classify(401, "", now).isWholeGateway)
        assertFalse(GatewayPolicy.classify(402, "", now).isWholeGateway)
    }

    @Test
    fun ownHourlyLimitStopsBeforeSending() {
        var state = GatewayState(accepted = true, models = listOf(GatewayModel("maker/satu-free")))
        repeat(GatewayPolicy.HOURLY_CAP) {
            val (next, ok) = GatewayPolicy.reserveCall(state, now)
            assertTrue(ok)
            state = next
        }
        assertFalse(GatewayPolicy.reserveCall(state, now).second)
        val nextHour = GatewayPolicy.nextHourMillis(now)
        assertEquals(nextHour, GatewayPolicy.readyAtMillis(state, now))
        assertTrue(GatewayPolicy.reserveCall(state, nextHour).second)
        assertEquals(0L, GatewayPolicy.readyAtMillis(state, nextHour))
    }
}
