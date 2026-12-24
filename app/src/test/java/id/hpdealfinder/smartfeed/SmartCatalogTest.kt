package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.location.LocationMode
import id.hpdealfinder.location.RegionCatalog
import id.hpdealfinder.location.RegionOrigin
import id.hpdealfinder.location.ResolvedRegion
import id.hpdealfinder.location.SavedLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Data wilayah, mall, dan sumber di aset, beserta pengenalan wilayah dari GPS dan dari teks. */
class SmartCatalogTest {
    private val regions = testCatalog.regions

    @Test
    fun katalogLolosPemeriksaan() {
        assertEquals(emptyList<String>(), testCatalog.problems())
        assertTrue(testCatalog.malls.malls.size >= 40)
    }

    @Test
    fun setiapMallAdaDiDalamPoligonWilayahnya() {
        testCatalog.malls.malls.forEach { mall ->
            val unit = regions.boundaries.locate(mall.lat, mall.lon)
            if (unit != null) assertEquals(mall.id, mall.regionId, unit.regionId)
            assertTrue("${mall.id} tanpa sumber alamat", mall.addressSource.isNotBlank())
            assertTrue(mall.id, mall.website.isBlank() || mall.website.startsWith("https://"))
        }
        // Mall yang batas wilayahnya ada di peta (Jakarta dan Bali) wajib benar-benar terperiksa.
        val checked = testCatalog.malls.malls.count { regions.boundaries.locate(it.lat, it.lon) != null }
        assertTrue("hanya $checked mall yang terperiksa", checked >= 38)
    }

    @Test
    fun wilayahUtamaDanMallContohTersedia() {
        listOf("jakarta-pusat", "jakarta-selatan", "jakarta-utara", "jakarta-timur", "jakarta-barat").forEach {
            assertTrue(it, regions.isWithin(it, "jakarta"))
            assertTrue("$it tanpa mall", testCatalog.malls.inRegions(setOf(it)).isNotEmpty())
        }
        listOf("kuta", "seminyak", "canggu", "jimbaran", "nusa-dua").forEach { assertTrue(it, regions.isWithin(it, "badung")) }
        assertEquals("jakarta-pusat", testCatalog.malls["grand-indonesia"]!!.regionId)
        assertEquals("jakarta-pusat", testCatalog.malls["plaza-indonesia"]!!.regionId)
        assertEquals("jakarta-barat", testCatalog.malls["central-park"]!!.regionId)
        assertEquals("jakarta-selatan", testCatalog.malls["kota-kasablanka"]!!.regionId)
        assertEquals("kuta", testCatalog.malls["beachwalk"]!!.regionId)
        assertEquals("kuta", testCatalog.malls["discovery-mall-bali"]!!.regionId)
    }

    @Test
    fun denpasarTidakPernahDianggapBadung() {
        assertFalse(regions.isWithin("denpasar", "badung"))
        assertTrue(regions.isWithin("denpasar", "bali"))
        listOf("icon-bali", "level-21", "living-world-denpasar", "plaza-renon", "trans-studio-mall-bali").forEach {
            assertEquals(it, "denpasar", testCatalog.malls[it]!!.regionId)
        }
        // Sanur dan Renon menempel ke Badung, tetapi administrasinya Kota Denpasar.
        assertEquals("denpasar", resolve(-8.6925, 115.2630))
        assertEquals("denpasar", resolve(-8.6705, 115.2340))
    }

    private fun resolve(lat: Double, lon: Double, accuracy: Float? = null) = testCatalog.resolver.resolve(lat, lon, accuracy)?.regionId

    @Test
    fun titikGpsMenjadiWilayahAdministratif() {
        assertEquals("jakarta-pusat", resolve(-6.1754, 106.8272)) // Monas
        assertEquals("jakarta-selatan", resolve(-6.2430, 106.7990)) // Blok M
        assertEquals("jakarta-barat", resolve(-6.1376, 106.8133)) // Kota Tua sisi barat
        assertEquals("jakarta-timur", resolve(-6.3024, 106.8951)) // TMII
        assertEquals("jakarta-utara", resolve(-6.1578, 106.9080)) // Kelapa Gading
        assertEquals("kuta", resolve(-8.7180, 115.1720))
        assertEquals("seminyak", resolve(-8.6880, 115.1600))
        assertEquals("canggu", resolve(-8.6500, 115.1380))
        assertEquals("nusa-dua", resolve(-8.8010, 115.2270))
        assertEquals("jimbaran", resolve(-8.7900, 115.1620))
    }

    @Test
    fun lokasiYangTidakPastiTidakDipaksakan() {
        // Lingkaran akurasi 3 km di perbatasan Kuta dan Denpasar mencakup keduanya: naik ke induk bersama.
        assertEquals("bali", resolve(-8.7000, 115.1900, 3_000f))
        // Akurasi buruk di dalam Jakarta tetap di Jakarta, tetapi tidak mengaku tahu kota administrasinya.
        assertEquals("jakarta", resolve(-6.2000, 106.8230, 5_000f))
        val bandung = testCatalog.resolver.resolve(-6.9175, 107.6191)!!
        assertEquals("bandung", bandung.regionId)
        assertTrue(bandung.approximate)
        assertNull(testCatalog.resolver.resolve(1.3521, 103.8198 - 5)) // laut lepas
    }

    @Test
    fun wilayahDibacaDariKataUtuh() {
        val tagger = testCatalog.tagger
        assertEquals(emptyList<String>(), tagger.regionsIn("Promo kembali hadir untuk pembalian barang"))
        assertEquals(listOf("bali"), tagger.regionsIn("Diskon 50% khusus Bali"))
        assertEquals(listOf("seminyak"), tagger.regionsIn("Brunch gratis di Seminyak, Bali"))
        assertEquals(emptyList<String>(), tagger.regionsIn("Event di Kuta Mandalika").filter { it == "kuta" })
        assertFalse("medan" in tagger.regionsIn("Car free day di Medan Merdeka"))
        assertEquals(listOf("jakarta"), tagger.regionsIn("cek info #promojakarta"))
        assertEquals(listOf(RegionCatalog.NATIONAL), tagger.regionsIn("Berlaku di seluruh outlet Jakarta dan Bandung, semua cabang"))
        assertEquals(setOf("jakarta-selatan", "bandung"), tagger.regionsIn("Hadir di Jaksel dan Bandung").toSet())
        assertEquals(emptyList<String>(), tagger.regionsIn("Gratis kopi hari ini"))
    }

    @Test
    fun filterKotaLamaTetapPunyaPadanan() {
        MallHuntConstants.CITY_FILTERS.filterNot { it == SavedLocation.ALL_CITIES }.forEach { city ->
            val saved = SavedLocation.fromLegacyCity(city)
            assertEquals(city, LocationMode.MANUAL, saved.mode)
            assertNotNull("$city tidak ada di katalog", regions[saved.regionId])
            assertEquals(city, regions[saved.regionId]!!.city)
        }
        assertEquals(LocationMode.OFF, SavedLocation.fromLegacyCity(SavedLocation.ALL_CITIES).mode)
    }

    @Test
    fun labelLokasiTidakPernahMengakuTahuPosisiSekarang() {
        val saved = SavedLocation(mode = LocationMode.AUTO).withDetected(ResolvedRegion("kuta", "Kuta"), NOW - 5 * HOUR)
        val reopened = ActiveRegion.of(saved, regions, detectedThisSession = false)
        assertEquals(RegionOrigin.LAST_KNOWN, reopened.origin)
        assertEquals("Terakhir diketahui 5 jam lalu, bukan posisi sekarang", reopened.describe(NOW))
        assertEquals(RegionOrigin.CURRENT, ActiveRegion.of(saved, regions, detectedThisSession = true).origin)

        val manual = ActiveRegion.of(saved.copy(mode = LocationMode.MANUAL, manualRegionId = "jakarta-pusat"), regions, detectedThisSession = true)
        assertEquals("jakarta-pusat", manual.regionId)
        assertEquals("Dipilih manual, tanpa GPS", manual.describe(NOW))
        assertNull("kecamatan hasil GPS tidak boleh menempel di pilihan manual", manual.district)
        assertFalse(ActiveRegion.of(SavedLocation(), regions, false).isSet)
    }
}
