package id.hpdealfinder.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Interaksi pengguna untuk menghitung minat. Bisa dihapus kapan saja dari pengaturan. */
@Entity(tableName = "recommendation_events", indices = [Index(value = ["atMillis"])])
data class RecommendationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val itemId: String,
    val action: String,
    val category: String,
    val topics: String,
    val sourceKey: String,
    val atMillis: Long
)

/** Keadaan satu konten bagi pengguna: sudah tampil, dibuka, disembunyikan, atau dilaporkan. */
@Entity(tableName = "content_states")
data class ContentStateEntity(
    @PrimaryKey val itemId: String,
    val seenCount: Int = 0,
    val openedCount: Int = 0,
    val hidden: Boolean = false,
    val reported: Boolean = false,
    val reportReason: String = "",
    val updatedAtMillis: Long
)

/** Notifikasi yang sudah terkirim. [key] unik per kejadian, jadi promo yang sama tidak dikirim dua kali. */
@Entity(tableName = "notification_history", indices = [Index(value = ["sentAtMillis"])])
data class NotificationHistoryEntity(
    @PrimaryKey val key: String,
    val itemId: String,
    val type: String,
    val sentAtMillis: Long
)

@Dao
interface ActivityDao {

    // ------------------------------------------------------------------ interaksi
    @Insert
    suspend fun insertEvent(event: RecommendationEventEntity)

    @Query("SELECT * FROM recommendation_events WHERE atMillis >= :sinceMillis ORDER BY atMillis DESC LIMIT :limit")
    fun observeEvents(sinceMillis: Long, limit: Int): Flow<List<RecommendationEventEntity>>

    @Query("DELETE FROM recommendation_events WHERE atMillis < :cutoffMillis")
    suspend fun deleteOldEvents(cutoffMillis: Long): Int

    @Query("DELETE FROM recommendation_events")
    suspend fun clearEvents()

    // ------------------------------------------------------------------ keadaan konten
    @Query("SELECT * FROM content_states")
    fun observeStates(): Flow<List<ContentStateEntity>>

    @Query("SELECT * FROM content_states WHERE itemId IN (:ids)")
    suspend fun statesOf(ids: List<String>): List<ContentStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStates(states: List<ContentStateEntity>)

    @Transaction
    suspend fun updateStates(ids: Collection<String>, nowMillis: Long, transform: (ContentStateEntity) -> ContentStateEntity) {
        ids.distinct().chunked(400).forEach { chunk ->
            val known = statesOf(chunk).associateBy { it.itemId }
            upsertStates(
                chunk.map { id ->
                    transform(known[id] ?: ContentStateEntity(itemId = id, updatedAtMillis = nowMillis)).copy(updatedAtMillis = nowMillis)
                }
            )
        }
    }

    /** Konten lama tidak akan muncul lagi, jadi keadaannya tidak perlu disimpan. */
    @Query("DELETE FROM content_states WHERE updatedAtMillis < :cutoffMillis")
    suspend fun deleteOldStates(cutoffMillis: Long): Int

    @Query("UPDATE content_states SET seenCount = 0, openedCount = 0")
    suspend fun clearHistoryCounts()

    @Query("UPDATE content_states SET hidden = 0 WHERE hidden = 1")
    suspend fun unhideAll(): Int

    // ------------------------------------------------------------------ riwayat notifikasi
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotifications(rows: List<NotificationHistoryEntity>)

    @Query("SELECT * FROM notification_history WHERE sentAtMillis >= :sinceMillis")
    suspend fun notificationsSince(sinceMillis: Long): List<NotificationHistoryEntity>

    @Query("DELETE FROM notification_history WHERE sentAtMillis < :cutoffMillis")
    suspend fun deleteOldNotifications(cutoffMillis: Long): Int
}

/**
 * Riwayat aktivitas pengguna, sengaja terpisah dari database promo: berkasnya dikecualikan dari backup Google dan
 * pindah perangkat (`res/xml/backup_rules.xml`), jadi riwayat ini benar-benar hanya ada di HP ini.
 */
@Database(
    entities = [RecommendationEventEntity::class, ContentStateEntity::class, NotificationHistoryEntity::class],
    version = 1,
    exportSchema = true
)
abstract class ActivityDatabase : RoomDatabase() {
    abstract fun dao(): ActivityDao

    companion object {
        const val FILE_NAME = "newst_activity.db"

        @Volatile
        private var INSTANCE: ActivityDatabase? = null

        fun getInstance(context: Context): ActivityDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, ActivityDatabase::class.java, FILE_NAME)
                .build()
                .also { INSTANCE = it }
        }
    }
}
