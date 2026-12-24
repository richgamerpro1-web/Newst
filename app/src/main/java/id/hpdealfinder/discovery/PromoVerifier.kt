package id.hpdealfinder.discovery

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed

enum class VerificationStatus(val label: String) {
    /** Diumumkan sumber resmi yang tautannya bisa dibuka, dan belum lewat tanggalnya. */
    VERIFIED("Sumber resmi"),
    UNVERIFIED("Belum terverifikasi"),
    EXPIRED("Kedaluwarsa"),
    UNAVAILABLE("Habis");

    /** Masih boleh direkomendasikan dan dinotifikasikan. */
    val isActive: Boolean get() = this == VERIFIED || this == UNVERIFIED

    companion object {
        fun fromCode(code: String?): VerificationStatus = entries.firstOrNull { it.name == code } ?: UNVERIFIED
    }
}

data class Verification(val status: VerificationStatus, val reason: String, val sourceId: String? = null)

/**
 * Aturan verifikasi yang pasti dan bisa dijelaskan. Jawaban AI TIDAK pernah menjadi bukti: AI hanya merapikan teks,
 * sedangkan status VERIFIED butuh sumber di daftar resmi dan tautan asli.
 */
object PromoVerifier {

    /** Berita (termasuk judul berita tentang promo) dan obrolan bukan penawaran, jadi tidak punya status verifikasi promo. */
    fun isDeal(item: PromoItem): Boolean =
        item.sourceChannel != NewsFeed.CHANNEL && item.kategori !in setOf(KategoriPromo.BERITA, KategoriPromo.AI, KategoriPromo.SOSIAL) &&
            item.cachedSection !in setOf("AI", "SOSIAL", "BERITA")

    fun verify(item: PromoItem, source: SourceMatch?, nowMillis: Long): Verification {
        closedStatus(item, nowMillis)?.let { return it.copy(sourceId = source?.id) }
        val hasLink = item.sourceLinks.any { it.url.startsWith("https://") }
        return when {
            source == null -> Verification(VerificationStatus.UNVERIFIED, "Akun sumbernya tidak ada di daftar resmi Newst")
            source.isCurator -> Verification(VerificationStatus.UNVERIFIED, "Dibagikan akun pengumpul promo, bukan pemilik promonya", source.id)
            !source.official -> Verification(VerificationStatus.UNVERIFIED, "Akun ini belum bisa dipastikan resmi", source.id)
            !hasLink -> Verification(VerificationStatus.UNVERIFIED, "Tautan sumber aslinya tidak ada", source.id)
            else -> Verification(VerificationStatus.VERIFIED, "Diumumkan ${source.name}", source.id)
        }
    }

    /** Status saat ini: yang tersimpan, tetapi promo yang lewat tanggal langsung EXPIRED tanpa menunggu sinkron. */
    fun currentStatus(item: PromoItem, nowMillis: Long): VerificationStatus =
        closedStatus(item, nowMillis)?.status ?: item.verification.takeIf { it.isActive } ?: VerificationStatus.UNVERIFIED

    private fun closedStatus(item: PromoItem, nowMillis: Long): Verification? = when {
        item.tanggalBerakhir != PromoDateParser.NOT_MENTIONED && PromoDateParser.isPast(item.tanggalBerakhir, nowMillis) ->
            Verification(VerificationStatus.EXPIRED, "Masa berlakunya berakhir ${item.tanggalBerakhir}")
        item.statusStok == StockStatus.HABIS -> Verification(VerificationStatus.UNAVAILABLE, "Stok atau kuotanya dinyatakan habis")
        item.validityStatus == PromoValidityStatus.KEDALUWARSA -> Verification(VerificationStatus.EXPIRED, "Sumbernya menyatakan promo sudah berakhir")
        else -> null
    }

    /** Hal yang tidak disebut sumber. Ditampilkan apa adanya, tidak pernah ditebak. */
    fun missingInfo(item: PromoItem): List<String> = buildList {
        if (item.freeItem.isBlank()) add("besaran promo")
        if (item.tanggalBerakhir == PromoDateParser.NOT_MENTIONED || item.tanggalBerakhir.isBlank()) add("tanggal berakhir")
        if (item.regionIds.isEmpty()) add("lokasi")
        if (item.sourceLinks.none { it.url.startsWith("https://") }) add("tautan sumber")
    }
}
