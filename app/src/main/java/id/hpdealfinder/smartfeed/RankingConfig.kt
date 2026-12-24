package id.hpdealfinder.smartfeed

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Bobot tiap faktor. Faktor yang datanya tidak ada (mis. belum ada riwayat minat) dilewati, bukan dianggap nol. */
@Serializable
data class RankingWeights(
    val location: Float = 0.22f,
    val freshness: Float = 0.20f,
    val interest: Float = 0.16f,
    val quality: Float = 0.12f,
    val popularity: Float = 0.10f,
    val category: Float = 0.08f,
    val validity: Float = 0.08f,
    val engagement: Float = 0.04f
)

/** Semua angka mesin peringkat. Dibaca dari `assets/smartfeed/ranking.json`, jadi bisa disetel tanpa mengubah kode. */
@Serializable
data class RankingConfig(
    val version: Int = 1,
    val weights: RankingWeights = RankingWeights(),
    /** Umur (jam) saat nilai kebaruan tinggal separuh. */
    val newsHalfLifeHours: Double = 10.0,
    val dealHalfLifeHours: Double = 36.0,
    val eventHalfLifeHours: Double = 60.0,
    /** Promo resmi yang masih berlaku tidak dianggap basi sepenuhnya. */
    val activeDealFreshnessFloor: Float = 0.35f,
    /** Pengali untuk item yang sudah pernah tampil, dibuka, atau disimpan pada kunjungan sebelumnya. */
    val seenPenalty: Float = 0.72f,
    val seenPenaltyFloor: Float = 0.40f,
    val openedPenalty: Float = 0.55f,
    val savedPenalty: Float = 0.70f,
    /** Interaksi positif minimum sebelum minat dipelajari dari riwayat. */
    val minInteractionsToLearn: Int = 8,
    val interestHalfLifeDays: Double = 14.0,
    /** Keragaman: berapa item berurutan yang boleh dari sumber atau kategori yang sama. */
    val maxSameSourceInRow: Int = 1,
    val maxSameCategoryInRow: Int = 2,
    val diversityLookahead: Int = 24,
    val pageSize: Int = 20,
    val prefetchDistance: Int = 6
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Berkas yang rusak tidak boleh mematikan feed: kembali ke nilai bawaan. */
        fun parse(raw: String?): RankingConfig =
            raw?.let { runCatching { json.decodeFromString<RankingConfig>(it) }.getOrNull() } ?: RankingConfig()
    }
}

/** Pilihan pengguna untuk menekankan satu hal. Bobot lain tetap dihitung. */
enum class FeedEmphasis(val label: String, val description: String) {
    BALANCED("Seimbang", "Semua faktor memakai bobot bawaan"),
    NEARBY("Terdekat", "Promo di wilayahmu naik lebih tinggi"),
    NEWEST("Terbaru", "Yang baru muncul naik lebih tinggi"),
    POPULAR("Populer", "Yang banyak disukai naik lebih tinggi");

    fun adjust(w: RankingWeights): RankingWeights = when (this) {
        BALANCED -> w
        NEARBY -> w.copy(location = w.location * 2.2f)
        NEWEST -> w.copy(freshness = w.freshness * 2.4f)
        POPULAR -> w.copy(popularity = w.popularity * 3f)
    }

    companion object {
        fun fromName(name: String?): FeedEmphasis = entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

/** Jangkauan dari wilayah terpilih. [km] null = seluruh Indonesia. */
enum class LocationRadius(val label: String, val km: Double?) {
    REGION_ONLY("Hanya wilayah ini", 0.0),
    KM_5("5 km", 5.0),
    KM_10("10 km", 10.0),
    KM_25("25 km", 25.0),
    KM_50("50 km", 50.0),
    ALL("Seluruh Indonesia", null);

    companion object {
        fun fromName(name: String?): LocationRadius = entries.firstOrNull { it.name == name } ?: KM_25
    }
}
