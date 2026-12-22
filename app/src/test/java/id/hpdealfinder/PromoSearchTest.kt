package id.hpdealfinder

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.search.PromoSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hasil pencarian harus soal yang diketik, bukan sekadar berbau promo. */
class PromoSearchTest {

    private fun find(query: String, vararg cards: id.hpdealfinder.data.local.PromoItem) = PromoSearch.find(cards.toList(), PromoSearch.parse(query))

    private val coffee = card("kopi", "Fore Coffee diskon 50%", benefit = "Diskon 50%")
    private val shoes = card("sepatu", "Promo sepatu lari Nike", benefit = "Diskon 30%")
    private val chat = card("obrolan", "Kopi susu buatan sendiri enak", section = "SOSIAL", kategori = KategoriPromo.SOSIAL)

    @Test
    fun namedThingIsRequiredAndDealWordOnlyOrders() {
        val hits = find("promo kopi", coffee, shoes, chat)
        assertEquals(setOf("kopi", "obrolan"), hits.tiers.keys)
        assertTrue("yang memang promo di atas", hits.tiers.getValue("kopi") < hits.tiers.getValue("obrolan"))
        assertFalse(hits.isPartial)
        // Tanpa kata khusus, kata promonya sendiri yang menyaring.
        assertEquals(setOf("kopi", "sepatu"), find("promo", coffee, shoes, chat).tiers.keys)
    }

    @Test
    fun timeWordsAndSmallTalkNeverRemoveResults() {
        val plain = find("promo kopi", coffee, shoes, chat)
        listOf("promo kopi terbaru", "ada promo kopi gak hari ini?", "PROMO KOPI 2026", "cariin promo kopi dong yang masih berlaku").forEach {
            assertEquals(it, plain, find(it, coffee, shoes, chat))
        }
        assertEquals("promo mcd", PromoSearch.parse("ada promo mcd gak hari ini?").keywords)
        assertTrue(PromoSearch.parse("yang terbaru hari ini").isEmpty)
    }

    @Test
    fun generalWordFindsItsKindsButNotTheOtherWayAround() {
        val iphone = card("iphone", "iPhone 17 cashback 1 juta")
        val samsung = card("samsung", "Samsung Galaxy hemat 500rb")
        assertEquals(setOf("iphone", "samsung"), find("hp", iphone, samsung, coffee).tiers.keys)
        assertEquals(setOf("iphone"), find("iphone", iphone, samsung, coffee).tiers.keys)
    }

    @Test
    fun shortWordsMustBeWholeAndHashtagsCount() {
        val back = card("balik", "Balik lagi promo sale akhir tahun")
        val bali = card("bali", "Pesta kembang api di Bali", city = "Bali")
        assertEquals(setOf("bali"), find("bali", back, bali).tiers.keys)
        val tagged = card("tagar", "Gas ke sini", text = "Gas ke sini #promokopi #jajan")
        assertEquals(setOf("tagar"), find("kopi", tagged, shoes).tiers.keys)
    }

    @Test
    fun typosAndUnfinishedWordsStillFindSomething() {
        val sbux = card("sbux", "Starbucks beli 1 gratis 1")
        val indomaret = card("indo", "Indomaret tebus murah")
        assertEquals(setOf("sbux"), find("starbuks", sbux, indomaret).tiers.keys)
        assertEquals(setOf("indo"), find("indomar", sbux, indomaret).tiers.keys)
        assertTrue(PromoSearch.isOneTypoAway("dikson", "diskon"))
        assertFalse(PromoSearch.isOneTypoAway("kopi", "topi"))
        assertTrue(find("zzzzzz", sbux, indomaret).tiers.isEmpty())
    }

    @Test
    fun nearMatchesAreMarkedAndNeverFromTheWrongCity() {
        val anywhere = card("semua", "Kopi Kenangan beli 1 gratis 1")
        val surabaya = card("sby", "Promo kopi 10rb", city = "Surabaya")
        val shoesBandung = card("sepatu_bdg", "Promo sepatu", city = "Bandung")
        val hits = find("promo kopi bandung", anywhere, surabaya, shoesBandung)
        assertTrue(hits.isPartial)
        assertEquals(setOf("semua"), hits.tiers.keys)

        val exact = card("bdg", "Promo kopi 8rb", city = "Bandung")
        val found = find("promo kopi bandung", anywhere, surabaya, shoesBandung, exact)
        assertFalse(found.isPartial)
        assertEquals(setOf("bdg"), found.tiers.keys)

        // "Gratisan bandung": gratisan yang berlaku di mana saja masih mendekati, sepatu diskon di Bandung tidak.
        val free = card("gratis", "Es krim gratis", kategori = KategoriPromo.FREEBIES, section = "GRATISAN")
        assertEquals(setOf("gratis"), find("gratisan bandung", free, surabaya).tiers.keys)
    }

    @Test
    fun eitherOneIsEnoughAfterAtau() {
        val bag = card("tas", "Promo tas ransel 99rb")
        assertEquals(setOf("sepatu", "tas"), find("promo sepatu atau tas", shoes, bag, coffee).tiers.keys)
        assertTrue(find("sepatu tas", shoes, bag, coffee).isPartial)
        assertEquals(listOf("promo sepatu", "promo tas"), PromoSearch.parse("promo sepatu atau tas").alternatives)
        assertEquals(
            listOf("kopi jakarta", "kopi blok m"),
            PromoSearch.parse("kopi di jakarta atau blok m").alternatives
        )
        assertEquals(listOf("promo kopi"), PromoSearch.parse("promo kopi terbaru").alternatives)

        val free = card("gratis", "Tote bag gratis", kategori = KategoriPromo.FREEBIES, section = "GRATISAN")
        assertEquals(setOf("gratis", "sepatu"), find("diskon atau gratisan", free, card("sepatu", "Sepatu diskon 30%"), chat).tiers.keys)
        // Kalimat yang dipahami bisa dipahami lagi dengan arti yang sama.
        val once = PromoSearch.parse("ada promo sepatu atau tas di bandung gak?")
        assertEquals("promo sepatu atau tas bandung", once.keywords)
        assertEquals(once.terms, PromoSearch.parse(once.keywords).terms)
    }

    @Test
    fun placesAreToldApartFromThings() {
        assertTrue(PromoSearch.parse("kokas").terms.single().isPlace)
        assertTrue(PromoSearch.parse("bandung").terms.single().isPlace)
        listOf("liburan", "kopi", "mall").forEach { assertFalse(it, PromoSearch.parse(it).terms.single().isPlace) }
    }

    @Test
    fun accountNamesAndBestFirstOrder() {
        val official = card("mcd", "Menu baru", author = "@mcdonaldsid")
        assertEquals(setOf("mcd"), find("@mcdonaldsid", official, coffee).tiers.keys)

        val old = card("lama", "Promo kopi 10rb", ageHours = 30)
        val fresh = card("baru", "Promo kopi 12rb", ageHours = 1)
        val mention = card("sebut", "Bazaar akhir tahun", text = "Ada stan kopi juga", ageHours = 0)
        assertEquals(listOf("baru", "lama", "sebut"), PromoSearch.ranked(listOf(mention, old, fresh), PromoSearch.parse("promo kopi")).map { it.id })
    }

    @Test
    fun wordsAtTheEndOfALongPostStayFindable() {
        val text = "Promo akhir tahun. " + "Isi panjang sekali. ".repeat(80) + "Ada juga matcha latte dan Starbucks."
        val words = PromoSearch.keywordsIn(text)
        assertTrue(words.toString(), "matcha" in words && "starbucks" in words)
        val truncated = card("panjang", "Promo akhir tahun", text = text.take(200), tags = words)
        assertEquals(setOf("panjang"), find("matcha", truncated, shoes).tiers.keys)
    }
}
