package id.hpdealfinder.intel

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

@Dao
interface IntelDao {

    // ------------------------------------------------------------------ sumber
    @Query("SELECT * FROM intel_sources ORDER BY category, name")
    fun observeSources(): Flow<List<IntelSource>>

    @Query("SELECT * FROM intel_sources WHERE enabled = 1")
    suspend fun enabledSources(): List<IntelSource>

    @Query("SELECT * FROM intel_sources")
    suspend fun allSources(): List<IntelSource>

    @Query("SELECT * FROM intel_sources WHERE id = :id LIMIT 1")
    suspend fun getSource(id: String): IntelSource?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSourcesIgnore(sources: List<IntelSource>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSource(source: IntelSource)

    @Update
    suspend fun updateSource(source: IntelSource)

    @Query("DELETE FROM intel_sources WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomSource(id: String)

    /** Sumber feed utama yang sudah dihapus dari katalog. */
    @Query("DELETE FROM intel_sources WHERE isBuiltIn = 1 AND category IN ('LOCAL_NEWS', 'LOCAL_DEALS') AND id NOT IN (:keepIds)")
    suspend fun deleteRetiredLocalSources(keepIds: List<String>)

    // ------------------------------------------------------------------ artikel
    @Query("SELECT * FROM intel_articles WHERE id = :id LIMIT 1")
    suspend fun getArticle(id: String): IntelArticle?

    /** Berita atau promo resmi terbaru untuk feed utama. */
    @Query("SELECT * FROM intel_articles WHERE category = :category AND publishedMillis >= :sinceMillis ORDER BY publishedMillis DESC LIMIT :limit")
    fun observeLocal(category: String, sinceMillis: Long, limit: Int): Flow<List<IntelArticle>>

    @Query("SELECT * FROM intel_articles WHERE category = :category AND updatedMillis >= :sinceMillis ORDER BY publishedMillis DESC LIMIT :limit")
    suspend fun localSeenSince(category: String, sinceMillis: Long, limit: Int): List<IntelArticle>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArticle(article: IntelArticle): Long

    @Update
    suspend fun updateArticle(article: IntelArticle)

    @Query("SELECT * FROM intel_articles WHERE eventId = :eventId ORDER BY publishedMillis ASC")
    fun observeEventArticles(eventId: String): Flow<List<IntelArticle>>

    @Query("SELECT * FROM intel_articles WHERE eventId = :eventId ORDER BY publishedMillis ASC")
    suspend fun eventArticles(eventId: String): List<IntelArticle>

    @Query(
        "SELECT * FROM intel_articles WHERE translationState = 'PENDING' " +
            "ORDER BY publishedMillis DESC LIMIT :limit"
    )
    suspend fun pendingTranslation(limit: Int): List<IntelArticle>

    @Query("UPDATE intel_articles SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setBookmarked(id: String, bookmarked: Boolean)

    @Query(
        "UPDATE intel_articles SET translationState = 'PENDING', titleId = NULL, summaryId = NULL " +
            "WHERE eventId = :eventId"
    )
    suspend fun resetTranslationForEvent(eventId: String)

    @Query("SELECT COUNT(*) FROM intel_articles")
    suspend fun countArticles(): Int

    /** Hapus artikel lama (bookmark TIDAK pernah dihapus). */
    @Query("DELETE FROM intel_articles WHERE isBookmarked = 0 AND publishedMillis < :cutoff AND category != 'LOCAL_DEALS'")
    suspend fun deleteOldArticles(cutoff: Long): Int

    /** Promo mall bisa berlaku berminggu-minggu, jadi disimpan lebih lama daripada berita. */
    @Query("DELETE FROM intel_articles WHERE isBookmarked = 0 AND publishedMillis < :cutoff AND category = 'LOCAL_DEALS'")
    suspend fun deleteOldLocalDeals(cutoff: Long): Int

    /** Batasi jumlah artikel (perkiraan ukuran cache); yang paling lama dibuang lebih dulu. */
    @Query(
        "DELETE FROM intel_articles WHERE isBookmarked = 0 AND id IN (" +
            "SELECT id FROM intel_articles WHERE isBookmarked = 0 ORDER BY publishedMillis DESC LIMIT -1 OFFSET :keep)"
    )
    suspend fun trimArticles(keep: Int): Int

    @Query("DELETE FROM intel_events WHERE id NOT IN (SELECT DISTINCT eventId FROM intel_articles)")
    suspend fun deleteOrphanEvents(): Int

    // ------------------------------------------------------------------ event
    @Query("SELECT * FROM intel_events WHERE lastUpdatedMillis >= :since ORDER BY lastUpdatedMillis DESC LIMIT :limit")
    suspend fun recentEvents(since: Long, limit: Int): List<IntelEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: IntelEvent)

    @Query("SELECT * FROM intel_events WHERE id = :id LIMIT 1")
    suspend fun getEvent(id: String): IntelEvent?

    @Query(
        """
        SELECT e.id AS eventId, e.category AS category, e.sourceCount AS sourceCount,
               e.firstSeenMillis AS firstSeenMillis, e.lastUpdatedMillis AS lastUpdatedMillis,
               a.id AS articleId, a.titleOriginal AS titleOriginal, a.titleId AS titleId,
               a.summaryOriginal AS summaryOriginal, a.summaryId AS summaryId, a.language AS language,
               a.url AS url, a.sourceName AS sourceName, a.reliability AS reliability,
               a.publishedMillis AS publishedMillis, a.hasRealDate AS hasRealDate,
               a.translationState AS translationState, a.isBookmarked AS isBookmarked, a.imageUrl AS imageUrl
        FROM intel_events e
        INNER JOIN intel_articles a ON a.id = e.primaryArticleId
        WHERE e.lastUpdatedMillis >= :fromMillis AND e.lastUpdatedMillis < :toMillis
          AND ((:category = '' AND e.category NOT IN ('LOCAL_NEWS', 'LOCAL_DEALS')) OR e.category = :category)
          AND (:reliability = '' OR a.reliability = :reliability)
          AND (:query = '' OR a.titleOriginal LIKE '%' || :query || '%'
               OR IFNULL(a.titleId, '') LIKE '%' || :query || '%'
               OR a.sourceName LIKE '%' || :query || '%')
        ORDER BY e.lastUpdatedMillis DESC
        LIMIT :limit
        """
    )
    fun observeEvents(
        fromMillis: Long,
        toMillis: Long,
        category: String,
        reliability: String,
        query: String,
        limit: Int
    ): Flow<List<EventRow>>

    @Query(
        """
        SELECT COUNT(*) FROM intel_events e
        INNER JOIN intel_articles a ON a.id = e.primaryArticleId
        WHERE e.lastUpdatedMillis >= :fromMillis AND e.lastUpdatedMillis < :toMillis
          AND ((:category = '' AND e.category NOT IN ('LOCAL_NEWS', 'LOCAL_DEALS')) OR e.category = :category)
          AND (:reliability = '' OR a.reliability = :reliability)
          AND (:query = '' OR a.titleOriginal LIKE '%' || :query || '%'
               OR IFNULL(a.titleId, '') LIKE '%' || :query || '%'
               OR a.sourceName LIKE '%' || :query || '%')
        """
    )
    fun observeEventCount(
        fromMillis: Long,
        toMillis: Long,
        category: String,
        reliability: String,
        query: String
    ): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM intel_articles
        WHERE publishedMillis >= :fromMillis AND publishedMillis < :toMillis
          AND ((:category = '' AND category NOT IN ('LOCAL_NEWS', 'LOCAL_DEALS')) OR category = :category)
        """
    )
    fun observeArticleCount(fromMillis: Long, toMillis: Long, category: String): Flow<Int>

    @Query(
        """
        SELECT e.id AS eventId, e.category AS category, e.sourceCount AS sourceCount,
               e.firstSeenMillis AS firstSeenMillis, e.lastUpdatedMillis AS lastUpdatedMillis,
               a.id AS articleId, a.titleOriginal AS titleOriginal, a.titleId AS titleId,
               a.summaryOriginal AS summaryOriginal, a.summaryId AS summaryId, a.language AS language,
               a.url AS url, a.sourceName AS sourceName, a.reliability AS reliability,
               a.publishedMillis AS publishedMillis, a.hasRealDate AS hasRealDate,
               a.translationState AS translationState, a.isBookmarked AS isBookmarked, a.imageUrl AS imageUrl
        FROM intel_articles a
        INNER JOIN intel_events e ON e.id = a.eventId
        WHERE a.isBookmarked = 1
        ORDER BY a.publishedMillis DESC
        LIMIT :limit
        """
    )
    fun observeBookmarks(limit: Int): Flow<List<EventRow>>

    // ------------------------------------------------------------------ log & statistik
    @Insert
    suspend fun insertLog(log: IntelSyncLog)

    @Query("SELECT * FROM intel_sync_logs ORDER BY startedMillis DESC LIMIT :limit")
    fun observeLogs(limit: Int): Flow<List<IntelSyncLog>>

    @Query("DELETE FROM intel_sync_logs WHERE startedMillis < :cutoff")
    suspend fun deleteOldLogs(cutoff: Long): Int

    @Query(
        """
        SELECT
          (SELECT COUNT(*) FROM intel_articles) AS totalArticles,
          (SELECT COUNT(*) FROM intel_articles WHERE fetchedMillis >= :todayStart) AS newToday,
          (SELECT COUNT(*) FROM intel_events WHERE lastUpdatedMillis >= :todayStart) AS eventsToday,
          (SELECT COUNT(*) FROM intel_sources WHERE enabled = 1 AND status = 'VERIFIED') AS activeSources,
          (SELECT COUNT(*) FROM intel_sources WHERE enabled = 1 AND status = 'FAILED') AS failedSources,
          (SELECT COUNT(*) FROM intel_sources WHERE enabled = 1 AND status = 'NEEDS_CREDENTIAL') AS credentialSources,
          (SELECT COALESCE(SUM(sourceCount - 1), 0) FROM intel_events) AS mergedReports,
          (SELECT COALESCE(SUM(duplicateCount), 0) FROM intel_sync_logs) AS duplicateUrls,
          (SELECT COUNT(*) FROM intel_articles WHERE translationState = 'DONE') AS translated,
          (SELECT COUNT(*) FROM intel_articles WHERE category = 'GITHUB') AS githubUpdates,
          (SELECT MAX(finishedMillis) FROM intel_sync_logs WHERE outcome IN ('OK', 'NOT_MODIFIED')) AS lastSuccessMillis,
          (SELECT COUNT(*) FROM intel_sync_logs WHERE outcome = 'ERROR' AND startedMillis >= :todayStart) AS errorsToday
        """
    )
    fun observeStats(todayStart: Long): Flow<IntelStats>

    // ------------------------------------------------------------------ robots.txt
    @Query("SELECT * FROM intel_robots WHERE host = :host LIMIT 1")
    suspend fun getRobots(host: String): RobotsRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRobots(record: RobotsRecord)

    @Query("DELETE FROM intel_robots")
    suspend fun clearRobots()
}

/**
 * Database Radar Global, terpisah dari database promo (mallhunt_ai.db) supaya fitur lama
 * tidak tersentuh. Perubahan skema berikutnya WAJIB lewat [ALL_MIGRATIONS].
 */
@Database(
    entities = [IntelSource::class, IntelArticle::class, IntelEvent::class, IntelSyncLog::class, RobotsRecord::class],
    version = IntelDatabase.VERSION,
    exportSchema = true
)
abstract class IntelDatabase : RoomDatabase() {
    abstract fun dao(): IntelDao

    companion object {
        const val VERSION = 1
        internal val ALL_MIGRATIONS: Array<Migration> = arrayOf()

        @Volatile
        private var INSTANCE: IntelDatabase? = null

        fun getInstance(context: Context): IntelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IntelDatabase::class.java,
                    "mallhunt_intel.db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
