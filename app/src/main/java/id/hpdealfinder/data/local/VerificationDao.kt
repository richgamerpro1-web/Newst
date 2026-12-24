package id.hpdealfinder.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Jejak pemeriksaan sebuah promo: status, alasan, sumber, dan kapan. Dicatat hanya saat hasilnya berubah. */
@Entity(tableName = "promotion_verifications", indices = [Index(value = ["promoId", "checkedAtMillis"])])
data class PromotionVerificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val promoId: String,
    val status: String,
    val reason: String,
    val sourceId: String?,
    val sourceUrl: String,
    val checkedAtMillis: Long
)

@Dao
interface VerificationDao {
    @Insert
    suspend fun insertAll(rows: List<PromotionVerificationEntity>)

    @Query("SELECT * FROM promotion_verifications WHERE promoId = :promoId ORDER BY checkedAtMillis DESC, id DESC LIMIT :limit")
    fun observe(promoId: String, limit: Int): Flow<List<PromotionVerificationEntity>>

    @Query("DELETE FROM promotion_verifications WHERE checkedAtMillis < :cutoffMillis OR promoId NOT IN (SELECT id FROM promos)")
    suspend fun deleteOld(cutoffMillis: Long): Int
}
