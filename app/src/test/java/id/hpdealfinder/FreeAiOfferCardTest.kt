package id.hpdealfinder

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.components.FreeAiOfferCard
import id.hpdealfinder.ui.components.GATEWAY_CONSENT_TEXT
import id.hpdealfinder.ui.theme.MallHuntTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tawaran AI gratis: ringkas di beranda, dan tidak bisa disetujui sebelum terbaca apa saja yang dikirim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class FreeAiOfferCardTest {
    @get:Rule
    val compose = createComposeRule()

    private var accepted = 0
    private var later = 0

    private fun show(startsOpen: Boolean = false) = compose.setContent {
        MallHuntTheme { FreeAiOfferCard({ accepted++ }, { later++ }, startsOpen = startsOpen) }
    }

    @Test
    fun oneLineUntilOpened() {
        show()
        val card = compose.onNodeWithTag("card_free_ai_offer")
        val bounds = card.getUnclippedBoundsInRoot()
        assertTrue("tinggi ${bounds.bottom - bounds.top}", bounds.bottom - bounds.top <= 64.dp)
        card.assertHeightIsAtLeast(40.dp)
        listOf("btn_free_ai_accept", "btn_free_ai_later").forEach { compose.onNodeWithTag(it).assertDoesNotExist() }

        card.performClick()
        compose.onNodeWithText(GATEWAY_CONSENT_TEXT).assertIsDisplayed()
        assertEquals("membuka penjelasan belum menyetujui apa pun", 0, accepted)
        compose.onNodeWithTag("btn_free_ai_accept").performClick()
        assertEquals(1 to 0, accepted to later)
    }

    @Test
    fun chatShowsTheExplanationRightAway() {
        show(startsOpen = true)
        compose.onNodeWithText(GATEWAY_CONSENT_TEXT).assertIsDisplayed()
        compose.onNodeWithTag("btn_free_ai_later").performClick()
        assertEquals(0 to 1, accepted to later)
    }
}
