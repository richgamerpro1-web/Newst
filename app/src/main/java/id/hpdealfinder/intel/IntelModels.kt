package id.hpdealfinder.intel

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Bagian/topik Radar Global. */
enum class IntelCategory(val label: String) {
    AI("AI"),
    LINUX("Linux & FOSS"),
    GITHUB("GitHub"),
    SECURITY("Keamanan"),
    MOBILE("Android & iOS"),
    HARDWARE("Hardware"),
    DEV("Programming"),
    SCIENCE("Sains & Riset"),
    GAMING("Gaming"),
    TECH("Teknologi"),

    /** Dua kategori feed utama. Datanya dikoleksi mesin yang sama, tetapi tidak dicampur ke layar Radar Global. */
    LOCAL_NEWS("Berita Indonesia"),
    LOCAL_DEALS("Promo resmi");

    val isLocal: Boolean get() = this == LOCAL_NEWS || this == LOCAL_DEALS

    companion object {
        val RADAR: List<IntelCategory> = entries.filterNot { it.isLocal }

        fun fromName(name: String?): IntelCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: TECH
    }
}

enum class SourceType(val label: String) {
    RSS("RSS / Atom"),
    GITHUB_RELEASES("Rilis GitHub"),
    GITHUB_NEW_REPOS("Repo baru GitHub"),
    GITHUB_ADVISORIES("Advisori keamanan GitHub"),
    REDDIT("Subreddit (API resmi)");

    companion object {
        fun fromName(name: String?): SourceType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: RSS
    }
}

enum class SourceStatus(val label: String) {
    VERIFIED("Terverifikasi"),
    PENDING("Menunggu verifikasi"),
    FAILED("Gagal"),
    DISABLED("Nonaktif"),
    NEEDS_CREDENTIAL("Butuh kredensial");

    companion object {
        fun fromName(name: String?): SourceStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PENDING
    }
}

/** Tingkat keandalan sumber: sumber resmi tidak pernah ditimpa sumber komunitas. */
enum class Reliability(val rank: Int, val label: String) {
    OFFICIAL(3, "Resmi"),
    MEDIA(2, "Media"),
    COMMUNITY(1, "Diskusi komunitas");

    companion object {
        fun fromName(name: String?): Reliability =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIA
    }
}

enum class TranslationState { PENDING, DONE, NOT_NEEDED, FAILED, SKIPPED }

enum class SyncOutcome { OK, NOT_MODIFIED, ERROR, SKIPPED_ROBOTS, NEEDS_CREDENTIAL }

@Entity(tableName = "intel_sources")
data class IntelSource(
    @PrimaryKey val id: String,
    val name: String,
    /** URL feed, "owner/repo" untuk rilis GitHub, atau nama subreddit untuk Reddit. */
    val url: String,
    val type: String,
    val category: String,
    val reliability: String,
    val enabled: Boolean = true,
    val status: String = SourceStatus.PENDING.name,
    val intervalMinutes: Int = 180,
    val isBuiltIn: Boolean = false,
    val etag: String? = null,
    val lastModified: String? = null,
    val lastAttemptMillis: Long = 0L,
    val lastSuccessMillis: Long = 0L,
    val lastError: String? = null,
    val consecutiveFailures: Int = 0,
    val nextAllowedMillis: Long = 0L,
    val totalCollected: Int = 0
)

@Entity(
    tableName = "intel_articles",
    indices = [
        Index(value = ["publishedMillis"]),
        Index(value = ["eventId"]),
        Index(value = ["sourceId"]),
        Index(value = ["fetchedMillis"]),
        Index(value = ["isBookmarked"])
    ]
)
data class IntelArticle(
    /** Hash dari URL kanonik: URL yang sama tidak pernah tersimpan dua kali. */
    @PrimaryKey val id: String,
    val sourceId: String,
    val sourceName: String,
    val category: String,
    val reliability: String,
    val url: String,
    val canonicalUrl: String,
    val titleOriginal: String,
    val summaryOriginal: String,
    val language: String? = null,
    val titleId: String? = null,
    val summaryId: String? = null,
    val translationState: String = TranslationState.PENDING.name,
    val publishedMillis: Long,
    /** false jika sumber tidak mencantumkan tanggal (dipakai waktu pengambilan). */
    val hasRealDate: Boolean,
    val fetchedMillis: Long,
    val updatedMillis: Long,
    val author: String? = null,
    val imageUrl: String? = null,
    val eventId: String,
    val entityKeys: String = "",
    val titleTokens: String = "",
    val isBookmarked: Boolean = false
)

@Entity(
    tableName = "intel_events",
    indices = [Index(value = ["lastUpdatedMillis"]), Index(value = ["category", "lastUpdatedMillis"])]
)
data class IntelEvent(
    @PrimaryKey val id: String,
    val category: String,
    val primaryArticleId: String,
    val firstSeenMillis: Long,
    val lastUpdatedMillis: Long,
    val sourceCount: Int,
    val titleTokens: String,
    val entityKeys: String
)

@Entity(tableName = "intel_sync_logs", indices = [Index(value = ["startedMillis"])])
data class IntelSyncLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceId: String,
    val sourceName: String,
    val trigger: String,
    val startedMillis: Long,
    val finishedMillis: Long,
    val outcome: String,
    val newCount: Int,
    val updatedCount: Int,
    val duplicateCount: Int,
    val message: String? = null
)

@Entity(tableName = "intel_robots")
data class RobotsRecord(
    @PrimaryKey val host: String,
    val body: String,
    val httpStatus: Int,
    val fetchedMillis: Long
)

/** Baris daftar event (event + artikel utamanya). */
data class EventRow(
    val eventId: String,
    val category: String,
    val sourceCount: Int,
    val firstSeenMillis: Long,
    val lastUpdatedMillis: Long,
    val articleId: String,
    val titleOriginal: String,
    val titleId: String?,
    val summaryOriginal: String,
    val summaryId: String?,
    val language: String?,
    val url: String,
    val sourceName: String,
    val reliability: String,
    val publishedMillis: Long,
    val hasRealDate: Boolean,
    val translationState: String,
    val isBookmarked: Boolean,
    val imageUrl: String?
)

/** Statistik dashboard — semua angka dihitung langsung dari database. */
data class IntelStats(
    val totalArticles: Int,
    val newToday: Int,
    val eventsToday: Int,
    val activeSources: Int,
    val failedSources: Int,
    val credentialSources: Int,
    val mergedReports: Int,
    val duplicateUrls: Int,
    val translated: Int,
    val githubUpdates: Int,
    val lastSuccessMillis: Long?,
    val errorsToday: Int
)
