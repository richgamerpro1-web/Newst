package id.hpdealfinder.smartfeed

import kotlinx.serialization.Serializable

/** Preferensi rekomendasi yang diatur pengguna sendiri. Disimpan di HP saja. */
@Serializable
data class SmartFeedPrefs(
    val preferredCategories: Set<FeedCategory> = emptySet(),
    val mutedCategories: Set<FeedCategory> = emptySet(),
    val preferredTopics: Set<DealTopic> = emptySet(),
    /** Wilayah lain yang juga ingin dilihat, di luar wilayah utama. */
    val preferredRegionIds: Set<String> = emptySet(),
    val radius: LocationRadius = LocationRadius.KM_25,
    /** Tampilkan (lebih rendah) promo yang sumbernya tidak menyebut lokasi. */
    val showUnknownLocation: Boolean = true,
    val emphasis: FeedEmphasis = FeedEmphasis.BALANCED,
    /** Belajar dari yang dibuka/disimpan. Mati = hanya memakai pilihan di atas. */
    val learnFromActivity: Boolean = true
)
