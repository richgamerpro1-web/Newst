package id.hpdealfinder

import androidx.compose.ui.text.AnnotatedString
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.tools.DealInput
import id.hpdealfinder.ui.tools.ScratchGrid
import id.hpdealfinder.ui.tools.ThousandsTransformation
import id.hpdealfinder.ui.tools.computeDeal
import id.hpdealfinder.ui.tools.dealInsight
import id.hpdealfinder.ui.tools.dealShareText
import id.hpdealfinder.ui.tools.foodMatches
import id.hpdealfinder.ui.tools.moneyDigits
import id.hpdealfinder.ui.tools.nextSurprise
import id.hpdealfinder.ui.tools.percentText
import id.hpdealfinder.ui.tools.pointerBend
import id.hpdealfinder.ui.tools.rupiah
import id.hpdealfinder.ui.tools.surprisePool
import id.hpdealfinder.ui.tools.wheelIndex
import id.hpdealfinder.ui.tools.wheelLabel
import id.hpdealfinder.ui.tools.wheelSettle
import id.hpdealfinder.ui.tools.wheelTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Hitungan di menu Alat: kalkulator diskon, roda makan, dan kartu gosok. */
class ToolsMathTest {

    @Test
    fun `diskon bertingkat dihitung berurutan, bukan dijumlahkan`() {
        val d = DealInput(price = 300_000, percent = 50f, extra = 20f)
        val r = computeDeal(d)
        assertEquals(150_000L, r.first)
        assertEquals(30_000L, r.second)
        assertEquals(120_000L, r.pay)
        assertEquals(60f, r.savedPercent, 0.001f)
        assertEquals("50% + 20% itu setara 60%, bukan 70%.", dealInsight(d, r))
    }

    @Test
    fun `batas potongan membatasi hemat dan memberi tahu belanja paling pas`() {
        val d = DealInput(price = 100_000, percent = 50f, cap = 20_000)
        val r = computeDeal(d)
        assertEquals(80_000L, r.pay)
        assertEquals(30_000L, r.lostToCap)
        assertEquals(40_000L, r.sweetSpot)
        assertTrue(dealInsight(d, r)!!.contains("Rp40.000"))
        // Tepat di titik paling pas: diskonnya masih penuh.
        assertEquals(20_000L, computeDeal(d.copy(price = 40_000)).pay)
        assertEquals(0L, computeDeal(d.copy(price = 40_000)).lostToCap)
        assertNull(computeDeal(d.copy(cap = 0)).sweetSpot)
    }

    @Test
    fun `voucher, pajak resto, dan patungan`() {
        val r = computeDeal(DealInput(price = 200_000, percent = 25f, voucher = 50_000, restaurant = true, people = 3))
        assertEquals(5_000L, r.service)
        assertEquals(10_500L, r.tax)
        assertEquals(115_500L, r.pay)
        assertEquals("hemat tidak ikut berkurang karena pajak", 100_000L, r.saved)
        assertEquals(38_500L, r.perPerson)
        // Dibulatkan ke atas: jumlah patungan tidak pernah kurang dari tagihan.
        for (people in 2..20) for (price in listOf(1L, 999L, 33_333L, 1_234_567L)) {
            val one = computeDeal(DealInput(price, 0f, people = people))
            assertTrue(one.perPerson * people >= one.pay && one.perPerson * people - one.pay < 100L * people)
        }
    }

    @Test
    fun `hasil tidak pernah minus dan selalu cocok dijumlah`() {
        val random = Random(7)
        repeat(3_000) {
            val d = DealInput(
                price = random.nextLong(0, 9_999_999_999), percent = random.nextInt(0, 101).toFloat(), extra = random.nextInt(0, 101).toFloat(),
                cap = if (random.nextBoolean()) random.nextLong(0, 500_000) else 0, voucher = random.nextLong(0, 1_000_000), restaurant = random.nextBoolean(), people = random.nextInt(1, 20)
            )
            val r = computeDeal(d)
            assertTrue("$d", r.pay >= 0 && r.saved in 0..d.price && r.first >= 0 && r.second >= 0 && r.lostToCap >= 0)
            assertEquals("$d", d.price - r.first - r.second - r.voucher + r.service + r.tax, r.pay)
            if (d.cap > 0) assertTrue(r.first + r.second <= d.cap)
        }
        assertEquals(0L, computeDeal(DealInput(0, 50f)).pay)
        assertEquals(0L, computeDeal(DealInput(50_000, 0f, voucher = 90_000)).pay)
    }

    @Test
    fun `tulisan uang dan persen`() {
        assertEquals("Rp1.250.000", rupiah(1_250_000))
        assertEquals("Rp0", rupiah(0))
        assertEquals("33,3%", percentText(33.333f))
        assertEquals("50%", percentText(50f))
        assertEquals("125000", moneyDigits("Rp 0125.000"))
        assertEquals(10, moneyDigits("99999999999999").length)
        val share = dealShareText(DealInput(100_000, 20f, people = 2), computeDeal(DealInput(100_000, 20f, people = 2)))
        assertTrue(share, "Bayar: Rp80.000 (hemat Rp20.000)" in share && "Rp40.000 per orang" in share)
    }

    @Test
    fun `kursor tetap di angka yang benar saat titik ribuan muncul`() {
        for (n in 0..10) {
            val digits = "1234567890".take(n)
            val t = ThousandsTransformation.filter(AnnotatedString(digits))
            assertEquals(digits, t.text.text.replace(".", ""))
            var last = -1
            for (o in 0..n) {
                val shown = t.offsetMapping.originalToTransformed(o)
                assertTrue(shown in 0..t.text.length && shown > last)
                assertEquals(o, t.offsetMapping.transformedToOriginal(shown))
                last = shown
            }
            assertEquals(t.text.length, t.offsetMapping.originalToTransformed(n))
            for (o in 0..t.text.length) assertTrue(t.offsetMapping.transformedToOriginal(o) in 0..n)
        }
    }

    @Test
    fun `roda berhenti di potongan yang diundi dan undiannya adil`() {
        val random = Random(3)
        for (count in 2..12) for (index in 0 until count) {
            val from = random.nextFloat() * 5_000f
            val end = wheelTarget(from, index, count, turns = 4, inside = 0.15f + 0.7f * random.nextFloat())
            assertEquals("$count/$index", index, wheelIndex(end, count))
            assertTrue(end - from in 1_440f..1_800.1f)
            assertEquals(index, wheelIndex(wheelSettle(end, count), count))
        }
        // Berhenti hampir di garis: digeser sedikit, tetapi pemenangnya tidak berubah.
        for (count in 2..12) repeat(200) {
            val r = random.nextFloat() * 720f - 360f
            val settled = wheelSettle(r, count)
            assertEquals(wheelIndex(r, count), wheelIndex(settled, count))
            assertTrue(abs(settled - r) <= 360f / count * 0.121f)
        }
    }

    @Test
    fun `lidah penunjuk terdorong searah putaran lalu kembali tegak`() {
        val bends = (0 until 3600).map { pointerBend(it / 10f, 8, direction = 1f) }
        assertTrue(bends.all { it in 0f..1f } && bends.max() > 0.95f)
        assertTrue("lebih sering tegak", bends.count { it == 0f } > bends.size / 2)
        assertTrue((0 until 3600).all { pointerBend(-it / 10f, 8, direction = -1f) in -1f..0f })
    }

    @Test
    fun `gosokan dihitung sesuai luas yang benar-benar tersentuh`() {
        val g = ScratchGrid()
        g.rub(0f, 500f, 1000f, 500f, radius = 100f, width = 1000f, height = 1000f)
        assertEquals("satu garis mendatar setebal 200 dari 1000", 0.2f, g.fraction, 0.04f)
        val once = g.fraction
        g.rub(0f, 500f, 1000f, 500f, 100f, 1000f, 1000f)
        assertEquals("menggosok tempat yang sama tidak menambah", once, g.fraction, 0f)
        for (y in 0..1000 step 100) g.rub(-50f, y.toFloat(), 1050f, y.toFloat(), 100f, 1000f, 1000f)
        assertEquals(1f, g.fraction, 0f)
        g.clear()
        assertEquals(0f, g.fraction, 0f)
    }

    private fun promo(id: String, section: String = "PROMO", stock: StockStatus = StockStatus.TERSEDIA) = PromoItem(
        id = id, namaEvent = "Promo $id", freeItem = "", ringkasan = "", syaratKlaim = emptyList(), namaMall = "Mall", kotaLokasi = "Jakarta",
        kategori = KategoriPromo.PROMO, effortLevel = EffortLevel.SYARAT_BELANJA, tanggalMulai = "", tanggalBerakhir = "", periodeTeks = "", kuotaInfo = "",
        statusStok = stock, sourceLinks = emptyList(), tags = emptyList(), cachedSection = section, eventTimestampMillis = 0, isInFeed = true, isSaved = false,
        savedAtMillis = null, expiresAtMillis = null, updatedAtMillis = 0
    )

    @Test
    fun `kejutan hanya promo yang masih bisa diambil dan tidak berulang`() {
        val pool = surprisePool(listOf(promo("a"), promo("b"), promo("c", section = "AI"), promo("d", stock = StockStatus.HABIS), promo("e", section = "MALL")))
        assertEquals(listOf("a", "b", "e"), pool.map { it.id })
        val seen = mutableSetOf<String>()
        repeat(3) { seen += nextSurprise(pool, seen, Random(it))!!.id }
        assertEquals(3, seen.size)
        assertTrue(nextSurprise(pool, seen, Random(1))!!.id in seen)
        assertNull(nextSurprise(emptyList(), emptySet(), Random(1)))
    }

    @Test
    fun `roda dan kartu gosok tidak menawarkan promo yang tanggalnya sudah lewat`() {
        val items = listOf(promo("lewat").copy(tanggalBerakhir = "2026-12-22"), promo("terakhir").copy(tanggalBerakhir = "2026-12-23"))
        assertEquals(listOf("terakhir"), surprisePool(items, todayWibIso = "2026-12-23").map { it.id })
    }

    @Test
    fun `judul panjang dipotong di batas kata`() {
        assertEquals("Kopi Susu", wheelLabel("Kopi Susu"))
        assertEquals("Beli 1 Gratis 1…", wheelLabel("Beli 1 Gratis 1 Kopi Susu Gula Aren"))
        assertEquals("Diskon 50%", wheelLabel("🔥 Diskon 50% 🔥"))
        assertTrue(wheelLabel("Superkalifragilistikekspialidosis").length <= 17)
    }

    @Test
    fun `promo menu dicari per kata utuh`() {
        val items = listOf(
            promo("soto").copy(namaEvent = "Soto Betawi Rp15.000"), promo("sotong").copy(namaEvent = "Sotong bakar"),
            promo("padang").copy(namaEvent = "Makan siang", freeItem = "Paket NASI PADANG diskon 20%"), promo("nasi").copy(namaEvent = "Nasi goreng", ringkasan = "Dekat stasiun"),
            promo("tag").copy(namaEvent = "Promo akhir tahun", tags = listOf("mie", "ayam"))
        )
        assertEquals(listOf("soto"), foodMatches(items, "Soto").map { it.id })
        assertEquals(listOf("padang"), foodMatches(items, "Nasi Padang").map { it.id })
        assertEquals(listOf("tag"), foodMatches(items, "Mie Ayam").map { it.id })
        assertTrue(foodMatches(items, "  ").isEmpty())
        assertTrue(foodMatches(items, "(a+)+$").isEmpty())
    }
}
