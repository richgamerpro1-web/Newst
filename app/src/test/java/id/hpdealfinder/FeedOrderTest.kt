package id.hpdealfinder

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.ui.RadarViewModel
import id.hpdealfinder.ui.components.withTappableLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Urutan yang dilihat pengguna: yang masih berlaku dan paling baru di atas. */
class FeedOrderTest {

    private fun sort(vararg cards: id.hpdealfinder.data.local.PromoItem, mode: SortMode = SortMode.NEWEST, tiers: Map<String, Int> = emptyMap(), me: String? = null) =
        RadarViewModel.sortFeedItems(cards.toList(), mode, TUESDAY_NOON, me, tiers).map { it.id }

    @Test
    fun newestValidOffersComeFirstAndEndedOnesLast() {
        val order = sort(
            card("lama", "Promo A", ageHours = 48),
            card("lewat", "Promo B", ends = "2026-12-21", ageHours = 0),
            card("habis", "Promo C", stock = StockStatus.HABIS, ageHours = 0),
            card("obrolan", "Cerita", section = "SOSIAL", kategori = KategoriPromo.SOSIAL, ageHours = 0, likes = 5_000),
            card("hariini", "Promo D", ends = "2026-12-22", ageHours = 5),
            card("baru", "Promo E", ageHours = 1)
        )
        assertEquals(listOf("baru", "hariini", "lama", "obrolan"), order.take(4))
        assertEquals(setOf("lewat", "habis"), order.drop(4).toSet())
    }

    @Test
    fun searchPutsTheBestMatchFirstThenTheNewest() {
        val cards = arrayOf(
            card("sebut", "Bazaar akhir tahun", text = "Ada stan kopi juga", ageHours = 0),
            card("kopilama", "Promo kopi 10rb", ageHours = 30),
            card("kopibaru", "Promo kopi 12rb", ageHours = 2)
        )
        val tiers = PromoSearch.find(cards.toList(), PromoSearch.parse("promo kopi"), TUESDAY_NOON).tiers
        assertEquals(listOf("kopibaru", "kopilama", "sebut"), sort(*cards, tiers = tiers))
        assertEquals("tanpa pencarian: murni yang terbaru", listOf("sebut", "kopibaru", "kopilama"), sort(*cards))
    }

    @Test
    fun ownPostsAreNotTreatedAsChatter() {
        val mine = card("aku", "Cerita hari ini", section = "SOSIAL", kategori = KategoriPromo.SOSIAL, author = "@saya", ageHours = 0)
        val offer = card("promo", "Promo A", ageHours = 3)
        assertEquals(listOf("aku", "promo"), sort(offer, mine, me = "@saya"))
        assertEquals(listOf("promo", "aku"), sort(offer, mine))
    }

    @Test
    fun longLinksInChatBecomeShortAndTappable() {
        val url = linkOf("abc", "@gerai.kopi")
        val text = withTappableLinks("• Kopi 10rb\n$url\n\nLihat juga https://contoh.id/promo.", Color.Blue)
        assertEquals("• Kopi 10rb\nBuka postingan @gerai.kopi\n\nLihat juga Buka tautannya.", text.text)
        val links = text.getLinkAnnotations(0, text.length).map { (it.item as LinkAnnotation.Url).url }
        assertEquals(listOf(url, "https://contoh.id/promo"), links)
        assertTrue(withTappableLinks("Halo", Color.Blue).getLinkAnnotations(0, 4).isEmpty())
    }
}
