package id.hpdealfinder.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PromoDao {

    /**
     * Yang baru, ditambah promo lama yang tanggal berakhirnya tertulis dan belum lewat. "Belum disebutkan" bukan tanggal:
     * hurufnya selalu di atas '3', sedangkan tahun "20xx" di bawahnya. Batas umurnya tidak berlaku untuk situs resmi
     * (sourceId), karena promonya memang masih diterbitkan di sana.
     */
    @Query(
        """
        SELECT * FROM promos
        WHERE isInFeed = 1 AND (eventTimestampMillis >= :feedCutoffMillis OR (
              tanggalBerakhir >= :todayIso AND tanggalBerakhir < '3'
              AND (sourceId IS NOT NULL OR eventTimestampMillis >= :validCutoffMillis)))
        ORDER BY CASE WHEN statusStok = 'HABIS' THEN 1 ELSE 0 END ASC,
                 likeCount DESC,
                 eventTimestampMillis DESC,
                 updatedAtMillis DESC
        """
    )
    fun observeActiveFeed(feedCutoffMillis: Long, validCutoffMillis: Long, todayIso: String): Flow<List<PromoEntity>>

    @Query(
        """
        SELECT * FROM promos
        WHERE isSaved = 1 AND (expiresAtMillis IS NULL OR expiresAtMillis > :nowMillis)
        ORDER BY savedAtMillis DESC
        """
    )
    fun observeSavedPromos(nowMillis: Long): Flow<List<PromoEntity>>

    @Query("SELECT * FROM promos WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PromoEntity?

    @Query("SELECT id FROM promos WHERE id IN (:ids)")
    suspend fun getExistingIds(ids: List<String>): List<String>

    @Query("SELECT * FROM promos WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<PromoEntity>

    /** Promo tersimpan yang tanggal berakhirnya jatuh pada salah satu tanggal ISO yang diberikan. */
    @Query("SELECT * FROM promos WHERE isSaved = 1 AND tanggalBerakhir IN (:isoDates)")
    suspend fun getSavedEndingOn(isoDates: List<String>): List<PromoEntity>

    @Query("SELECT * FROM promos WHERE dedupSignature = :signature AND isInFeed = 1 LIMIT 1")
    suspend fun getByDedupSignature(signature: String): PromoEntity?

    @Query("SELECT id FROM promos WHERE isInFeed = 1 AND aiSourceLabel NOT LIKE '%AI Offline%'")
    suspend fun getRemoteAiEnrichedIds(): List<String>

    /** Baris lama dari sebelum versi 5 yang belum punya wilayah dan status verifikasi. */
    @Query("SELECT * FROM promos WHERE lastCheckedAtMillis = 0 LIMIT :limit")
    suspend fun getUnchecked(limit: Int): List<PromoEntity>

    /** Promo aktif yang baru masuk, untuk notifikasi. Semuanya dari database, tanpa GPS. */
    @Query(
        """
        SELECT * FROM promos
        WHERE isInFeed = 1 AND eventTimestampMillis >= :sinceMillis AND statusStok != 'HABIS'
        ORDER BY eventTimestampMillis DESC LIMIT :limit
        """
    )
    suspend fun getRecent(sinceMillis: Long, limit: Int): List<PromoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<PromoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PromoEntity)

    @Query("UPDATE promos SET statusStok = :statusStok, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateStockStatus(id: String, statusStok: String, updatedAtMillis: Long)

    @Query(
        """
        UPDATE promos
        SET isSaved = :isSaved,
            savedAtMillis = :savedAtMillis,
            expiresAtMillis = :expiresAtMillis,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :id
        """
    )
    suspend fun updateSavedState(
        id: String,
        isSaved: Boolean,
        savedAtMillis: Long?,
        expiresAtMillis: Long?,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM promos WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Kebalikan dari [observeActiveFeed]. */
    @Query(
        """
        UPDATE promos SET isInFeed = 0
        WHERE isInFeed = 1 AND eventTimestampMillis < :feedCutoffMillis
              AND NOT (tanggalBerakhir >= :todayIso AND tanggalBerakhir < '3'
              AND (sourceId IS NOT NULL OR eventTimestampMillis >= :validCutoffMillis))
        """
    )
    suspend fun expireOldFeedItems(feedCutoffMillis: Long, validCutoffMillis: Long, todayIso: String): Int

    /** Obrolan umum (bukan dari akun sendiri, tidak disimpan) lebih cepat dibuang daripada promo. */
    @Query(
        """
        UPDATE promos SET isInFeed = 0
        WHERE isInFeed = 1 AND isSaved = 0 AND cachedSection = 'SOSIAL' AND eventTimestampMillis < :cutoffMillis
              AND sourceChannel NOT IN ('PERSONAL_FEED', 'MY_PROFILE', 'FOLLOWING')
        """
    )
    suspend fun expireOldChatter(cutoffMillis: Long): Int

    @Query("DELETE FROM promos WHERE isSaved = 1 AND expiresAtMillis IS NOT NULL AND expiresAtMillis <= :nowMillis")
    suspend fun deleteExpiredSavedItems(nowMillis: Long): Int

    @Query("DELETE FROM promos WHERE isInFeed = 0 AND isSaved = 0")
    suspend fun deleteOrphanItems(): Int
}
