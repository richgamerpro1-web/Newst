package id.hpdealfinder.discovery

import id.hpdealfinder.data.local.PromoDao
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.PromotionVerificationEntity
import id.hpdealfinder.data.local.VerificationDao
import id.hpdealfinder.data.local.toDomain
import id.hpdealfinder.data.local.toEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Satu-satunya jalan menulis promo ke database: setiap item dilengkapi wilayah dan status verifikasi lebih dulu. */
class PromoStore(
    private val dao: PromoDao,
    private val verifications: VerificationDao,
    private val catalog: suspend () -> SmartCatalog
) {
    /** [texts] teks asli per id item. Status yang berubah dicatat di riwayat verifikasi. */
    suspend fun save(
        items: List<PromoItem>,
        texts: Map<String, String> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<PromoItem> {
        if (items.isEmpty()) return emptyList()
        val annotator = catalog().annotator
        val annotated = withContext(Dispatchers.Default) { items.map { it to annotator.annotate(it, nowMillis, texts[it.id]) } }
        dao.upsertAll(annotated.map { it.second.item.toEntity() })
        verifications.insertAll(
            annotated.filter { (before, after) ->
                PromoVerifier.isDeal(after.item) &&
                    (before.lastCheckedAtMillis == 0L || before.verification != after.verification.status)
            }.map { (_, after) -> rowOf(after, nowMillis) }
        )
        return annotated.map { it.second.item }
    }

    /** Catat hasil pemeriksaan ulang yang diminta pengguna, walaupun statusnya tidak berubah. */
    suspend fun recheck(item: PromoItem, text: String?, nowMillis: Long = System.currentTimeMillis()): AnnotatedPromo {
        val result = catalog().annotator.annotate(item, nowMillis, text)
        dao.upsert(result.item.toEntity())
        verifications.insertAll(listOf(rowOf(result, nowMillis)))
        return result
    }

    /** Isi wilayah dan status untuk promo yang tersimpan sebelum versi 5. */
    suspend fun annotateOldRows() {
        while (true) {
            val rows = dao.getUnchecked(BATCH)
            if (rows.isEmpty()) return
            save(rows.map { it.toDomain() })
            if (rows.size < BATCH) return
        }
    }

    private fun rowOf(result: AnnotatedPromo, nowMillis: Long) = PromotionVerificationEntity(
        promoId = result.item.id,
        status = result.verification.status.name,
        reason = result.verification.reason,
        sourceId = result.verification.sourceId,
        sourceUrl = result.item.sourceLinks.firstOrNull()?.url.orEmpty(),
        checkedAtMillis = nowMillis
    )

    private companion object {
        const val BATCH = 200
    }
}
