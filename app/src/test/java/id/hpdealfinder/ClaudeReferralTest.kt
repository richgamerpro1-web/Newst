package id.hpdealfinder

import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.ai.LocalClassificationResult
import id.hpdealfinder.data.SyncFocus
import id.hpdealfinder.data.ai.FreeAiRouter
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.ui.swipe.SwipeDeckMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaudeReferralTest {
    private val router = FreeAiRouter()
    private val scraper = ThreadsScraperService(context = null)

    private fun local(category: String) = LocalClassificationResult(
        modelId = "test", isPromo = true, relevanceScore = 80, bestCapability = "MEDIA_SOSIAL", category = category,
        effortLevel = "SYARAT_BELANJA", detectedCapabilities = listOf("MEDIA_SOSIAL"), validityIntent = "AKTIF"
    )

    private fun post(id: String, text: String, reply: String? = null) = RawThreadPost(
        postId = id, author = "@u$id", text = text, postUrl = "https://www.threads.com/@u$id/post/$id",
        publishedAtIso = "2026-12-22", sourceMethod = "test", takenAtMillis = System.currentTimeMillis(), authorReplyNote = reply
    )

    @Test
    fun readsOfficialLinksInEveryForm() {
        val want = listOf("https://claude.ai/referral/AbC_12-x")
        assertEquals(want, ClaudeReferral.links("cek https://claude.ai/referral/AbC_12-x."))
        assertEquals(want, ClaudeReferral.links("claude.ai/referral/AbC_12-x?s=1"))
        assertEquals(want, ClaudeReferral.links("https:\\/\\/claude.ai\\/referral\\/AbC_12-x"))
        assertEquals(want, ClaudeReferral.links("https://l.threads.com/?u=https%3A%2F%2Fclaude.ai%2Freferral%2FAbC_12-x%3Fs%3D1&e=z"))
    }

    @Test
    fun rejectsFakeAndTruncatedLinks() {
        listOf(
            "https://claude.ai.evil.com/referral/AbC123", "https://evil-claude.ai/referral/AbC123",
            "https://my.claude.ai/referral/AbC123", "https://claude.ai/referral/AbC123…",
            "https://claude.ai/referral/AbC123...", "https://claude.ai/settings", "kode referral claude dong"
        ).forEach { assertEquals(it, emptyList<String>(), ClaudeReferral.links(it)) }
    }

    @Test
    fun postWithLinkBecomesOpenableReferral() {
        val inPost = router.extractOfflineInstant(post("a1", "Bagi guest pass Claude Code gratis\nhttps://claude.ai/referral/KODE111"), local("PROMO"))
        val inReply = router.extractOfflineInstant(post("a2", "Bagi guest pass Claude Code gratis", "ini https://claude.ai/referral/KODE222"), local("AI"))
        assertEquals(listOf("https://claude.ai/referral/KODE111"), ClaudeReferral.linksOf(inPost))
        assertEquals(listOf("https://claude.ai/referral/KODE222"), ClaudeReferral.linksOf(inReply))
        assertEquals("AI", inPost.cachedSection)
        assertEquals(KategoriPromo.AI, inPost.kategori)
        assertTrue(inPost.effortLevel != id.hpdealfinder.data.EffortLevel.GRATIS_MURNI)
        // Postingan asli tetap sumber pertama, dan kalimat sama dengan kode beda tidak boleh digabung.
        assertTrue(inPost.sourceLinks.first().url.contains("threads.com"))
        assertTrue(inPost.dedupSignature != inReply.dedupSignature)
        assertFalse(ClaudeReferral.isReferral(router.extractOfflineInstant(post("a3", "Claude rilis model baru hari ini"), local("AI"))))
    }

    @Test
    fun aPostThatIsOnlyALinkStillGetsAReadableTitle() {
        fun titleOf(text: String) = router.extractOfflineInstant(post("t", text), local("AI")).namaEvent
        assertEquals("Referral Claude", titleOf("https://claude.ai/referral/KODE333"))
        assertEquals("Co-work", titleOf("Co-work [ https://claude.ai/referral/KODE444?s=cowork ]"))
    }

    @Test
    fun scraperKeepsSameTextWithDifferentCodes() {
        val t = "Bagi guest pass Claude Code gratis buat yang mau coba"
        val kept = scraper.deduplicatePosts(
            listOf(post("1", "$t https://claude.ai/referral/KODE111"), post("2", "$t https://claude.ai/referral/KODE222"), post("3", "$t https://claude.ai/referral/KODE111"))
        )
        assertEquals(2, kept.size)
    }

    @Test
    fun foodTabOnlyTakesFoodWithADeal() {
        val food = router.extractOfflineInstant(post("f1", "Diskon 50% ayam geprek hari ini di Kota Kasablanka"), local("PROMO"))
        val fashion = router.extractOfflineInstant(post("f2", "Diskon 50% sepatu lari di Kota Kasablanka"), local("PROMO"))
        val chat = router.extractOfflineInstant(post("f3", "Tadi siang makan bakso sama teman"), local("SOSIAL"))
        assertEquals(listOf(true, false, false), listOf(food, fashion, chat).map(SwipeDeckMath::isFoodDeal))
    }

    @Test
    fun focusedSyncUsesAllItsQueriesAndNormalSyncStaysLight() {
        assertEquals(SyncFocus.FOOD.queries, SyncFocus.queriesFor(SyncFocus.FOOD, 0L))
        assertEquals(SyncFocus.entries.size, SyncFocus.queriesFor(null, 123_456_789L).size)
    }
}
