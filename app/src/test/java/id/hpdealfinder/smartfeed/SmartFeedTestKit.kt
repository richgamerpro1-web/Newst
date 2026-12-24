package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.SourceLink
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.SmartCatalog
import java.io.File
import java.time.Instant

/** Katalog asli dari aset aplikasi, supaya kesalahan data ikut tertangkap tes. */
val testCatalog: SmartCatalog by lazy { SmartCatalog.from { name -> File("src/main/assets/smartfeed/$name").takeIf { it.isFile }?.readText() } }

/** Kamis 24 Desember 2026, 10.00 WIB. */
val NOW: Long = Instant.parse("2026-12-24T03:00:00Z").toEpochMilli()
const val HOUR = 3_600_000L
const val DAY = 24 * HOUR

fun promo(
    id: String,
    title: String = "Promo $id",
    text: String = "",
    free: String = "",
    section: String = "PROMO",
    kategori: KategoriPromo = if (section == "PROMO") KategoriPromo.PROMO else KategoriPromo.FREEBIES,
    ageHours: Long = 1,
    regions: List<String> = emptyList(),
    mallId: String? = null,
    mall: String = "Cek Sumber",
    city: String = "Indonesia",
    handle: String = "@akun_$id",
    verified: Boolean = false,
    sourceId: String? = null,
    url: String = "https://www.threads.com/$handle/post/$id",
    likes: Int = 0,
    end: String = PromoDateParser.NOT_MENTIONED,
    stock: StockStatus = StockStatus.TERSEDIA,
    tags: List<String> = emptyList(),
    signature: String = "",
    channel: String = "PUBLIC"
) = PromoItem(
    id = id, namaEvent = title, freeItem = free, ringkasan = text, syaratKlaim = emptyList(), namaMall = mall, kotaLokasi = city,
    kategori = kategori, effortLevel = EffortLevel.GRATIS_MURNI, tanggalMulai = PromoDateParser.NOT_MENTIONED, tanggalBerakhir = end,
    periodeTeks = end, kuotaInfo = "", statusStok = stock, sourceLinks = listOf(SourceLink("Sumber", url)), tags = tags, likeCount = likes,
    authorHandle = handle, isAuthorVerified = verified, dedupSignature = signature, cachedSection = section,
    eventTimestampMillis = NOW - ageHours * HOUR, isInFeed = true, isSaved = false, savedAtMillis = null, expiresAtMillis = null,
    updatedAtMillis = NOW - ageHours * HOUR, regionIds = regions, mallId = mallId, sourceId = sourceId, sourceChannel = channel
)

fun news(id: String, title: String = "Berita $id", ageHours: Long = 1, regions: List<String> = listOf("nasional")) =
    promo(id, title, section = "BERITA", kategori = KategoriPromo.BERITA, ageHours = ageHours, regions = regions, sourceId = "berita_antara",
        url = "https://www.antaranews.com/berita/$id")
