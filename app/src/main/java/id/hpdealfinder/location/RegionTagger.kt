package id.hpdealfinder.location

/**
 * Mencari wilayah yang DISEBUT di teks promo. Hanya mencocokkan kata utuh: "kembali" bukan "Bali",
 * dan "Kuta Mandalika" bukan Kuta di Badung. Tidak menebak bila tidak ada yang disebut.
 */
class RegionTagger(private val catalog: RegionCatalog) {

    private val regionByKeyword: Map<String, String> = buildMap {
        catalog.regions.forEach { region -> region.keywords.forEach { put(RegionCatalog.normalize(it), region.id) } }
    }
    private val keywordRegex = wordRegex(regionByKeyword.keys)
    private val excludeRegex = wordRegex(catalog.regions.flatMap { it.exclude }.map(RegionCatalog::normalize))
    private val nationalRegex = wordRegex(catalog.file.national.map(RegionCatalog::normalize))
    private val onlineRegex = wordRegex(catalog.file.online.map(RegionCatalog::normalize))

    /** Nama kota yang cukup panjang untuk dikenali di dalam tagar, mis. "#promojakarta". */
    private val hashtagKeywords = regionByKeyword.keys.filter { it.length >= 6 && ' ' !in it }

    /** Wilayah yang disebut, paling spesifik saja (Seminyak + Bali = Seminyak). Kosong bila tidak disebut. */
    fun regionsIn(text: String): List<String> {
        val lower = clean(text)
        val spoken = keywordRegex?.findAll(lower)?.mapNotNull { regionByKeyword[it.value] }?.toList().orEmpty()
        val found = (spoken + HASHTAG.findAll(lower).mapNotNull { hashtagRegion(it.groupValues[1]) }).distinct()
        val specific = found.filter { id -> found.none { other -> other != id && catalog.isWithin(other, id) } }
        val everywhere = nationalRegex?.containsMatchIn(lower) == true
        if (everywhere) return listOf(RegionCatalog.NATIONAL)
        if (specific.isEmpty() && onlineRegex?.containsMatchIn(lower) == true) return listOf(RegionCatalog.NATIONAL)
        return specific.take(MAX_REGIONS)
    }

    private fun hashtagRegion(tag: String): String? {
        hashtagKeywords.firstOrNull { tag.startsWith(it) || tag.endsWith(it) }?.let { return regionByKeyword[it] }
        return regionByKeyword["bali"].takeIf { tag.endsWith("bali") && !tag.endsWith("kembali") }
    }

    private fun clean(text: String): String {
        val lower = RegionCatalog.normalize(text)
        return excludeRegex?.replace(lower, " ") ?: lower
    }

    companion object {
        private const val MAX_REGIONS = 6
        private val HASHTAG = Regex("#([\\p{L}\\p{N}_]+)")

        /** Kata terpanjang dicoba lebih dulu supaya "jakarta selatan" menang atas "jakarta". */
        internal fun wordRegex(words: Collection<String>): Regex? {
            if (words.isEmpty()) return null
            val body = words.distinct().sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
            return Regex("(?<![\\p{L}\\p{N}])(?:$body)(?![\\p{L}\\p{N}])")
        }
    }
}
