package id.hpdealfinder.discovery

import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.location.RegionCatalog
import id.hpdealfinder.location.RegionTagger

data class AnnotatedPromo(val item: PromoItem, val verification: Verification)

/** Melengkapi item dengan wilayah, mall, sumber, dan status verifikasi. Tidak mengubah isi promonya. */
class PromoAnnotator(
    private val regions: RegionCatalog,
    private val malls: MallDirectory,
    private val sources: SourceRegistry,
    private val tagger: RegionTagger
) {
    /** [sourceText] teks asli lengkap bila ada; ringkasan di item sering terpotong. */
    fun annotate(item: PromoItem, nowMillis: Long, sourceText: String? = null): AnnotatedPromo {
        val source = sources.match(item)
        val feed = sources.feed(item.sourceId)
        val spoken = listOfNotNull(item.namaEvent, item.freeItem, item.ringkasan, sourceText, item.syaratKlaim.joinToString(" "))
            .joinToString("\n")
        val mall = malls[feed?.mallId]
            ?: malls.mentionedIn(spoken)
            ?: malls.mentionedIn(item.namaMall)
            ?: malls[source?.mallId]
            ?: malls[item.mallId]
        val regionIds = when {
            mall != null -> listOf(mall.regionId)
            feed?.kind == FeedKind.NEWS -> newsRegions(item, feed)
            else -> tagger.regionsIn(spoken)
                .ifEmpty { statedCity(item) }
                .ifEmpty { source?.regionIds.orEmpty() }
                .ifEmpty { item.regionIds }
        }
        val tagged = item.copy(
            regionIds = regionIds,
            mallId = mall?.id,
            namaMall = mall?.name ?: item.namaMall,
            kotaLokasi = regionIds.firstOrNull()?.takeIf { mall != null || isUnknownPlace(item.kotaLokasi) }?.let(regions::nameOf)
                ?: item.kotaLokasi
        )
        val verification = if (PromoVerifier.isDeal(tagged)) {
            PromoVerifier.verify(tagged, source, nowMillis)
        } else {
            Verification(VerificationStatus.UNVERIFIED, "Bukan penawaran, jadi tidak diverifikasi", source?.id)
        }
        return AnnotatedPromo(tagged.copy(verification = verification.status, lastCheckedAtMillis = nowMillis), verification)
    }

    /** Alasan status saat ini, untuk halaman detail. */
    fun explain(item: PromoItem, nowMillis: Long): Verification = PromoVerifier.verify(item, sources.match(item), nowMillis)

    /**
     * Berita nasional sering menyebut "Jakarta" hanya sebagai tempat wawancara, jadi untuk kanal nasional wilayahnya
     * dibaca dari judul saja. Kanal daerah dibaca dari judul dan ringkasan.
     */
    private fun newsRegions(item: PromoItem, feed: SourceFeed): List<String> {
        if (RegionCatalog.NATIONAL in feed.regionIds) {
            return tagger.regionsIn(item.namaEvent).ifEmpty { listOf(RegionCatalog.NATIONAL) }
        }
        val found = tagger.regionsIn("${item.namaEvent}\n${item.ringkasan}").filter { it != RegionCatalog.NATIONAL }
        val home = feed.regionIds.filter { own -> found.none { regions.isWithin(it, own) } }
        return found + home
    }

    /**
     * Kota hasil ekstraksi AI dari teks lengkap. Ekstraksi offline tidak dipakai di sini karena sumbernya teks yang
     * sama dengan yang sudah diperiksa [RegionTagger].
     */
    private fun statedCity(item: PromoItem): List<String> =
        if (item.aiSourceLabel.contains("AI Offline", ignoreCase = true)) emptyList() else tagger.regionsIn(item.kotaLokasi)

    companion object {
        /** Nilai pengganti dari ekstraktor saat sumber tidak menyebut tempat. Bukan nama tempat. */
        fun isUnknownPlace(name: String): Boolean =
            name.isBlank() || name.equals("Indonesia", ignoreCase = true) || name.equals("Cek Sumber", ignoreCase = true) ||
                name.startsWith("Lokasi tidak", ignoreCase = true) || name.startsWith("Tidak disebut", ignoreCase = true)
    }
}
