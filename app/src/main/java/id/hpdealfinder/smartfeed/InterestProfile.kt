package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.MallHuntConstants
import kotlin.math.abs
import kotlin.math.pow

/** Yang dilakukan pengguna pada sebuah item. [weight] positif = suka, negatif = tidak suka, 0 = netral. */
enum class FeedAction(val weight: Float) {
    SEEN(0f),
    OPEN(1f),
    SOURCE_CLICK(2f),
    SHARE(3f),
    SAVE(3f),
    UNSAVE(-1f),
    DISMISS(-2f),
    LESS_LIKE_THIS(-4f),
    REPORT(0f);

    companion object {
        fun fromCode(code: String?): FeedAction? = entries.firstOrNull { it.name == code }
    }
}

/** Satu kejadian yang tercatat di HP. Tidak pernah dikirim keluar. */
data class FeedEvent(
    val itemId: String,
    val action: FeedAction,
    val category: FeedCategory?,
    val topics: Set<DealTopic>,
    val sourceKey: String,
    val atMillis: Long
)

/**
 * Minat yang dipelajari dari riwayat di HP. Selama interaksi positifnya belum cukup, [isLearned] false dan
 * semua nilai null: mesin peringkat melewati faktor minat dan UI tidak mengaku sudah mengenal selera pengguna.
 */
class InterestProfile private constructor(
    private val categoryScore: Map<FeedCategory, Float>,
    private val topicScore: Map<DealTopic, Float>,
    private val sourceScore: Map<String, Float>,
    val positiveCount: Int,
    val requiredCount: Int
) {
    val isLearned: Boolean get() = positiveCount >= requiredCount

    /** 0..1 dengan 0,5 = netral. null = belum cukup data. */
    fun interestIn(labels: ContentLabels): Float? {
        if (!isLearned) return null
        val category = blend(labels.categories, categoryScore)
        // Topik lebih khusus daripada kategori: suka promo elektronik tidak berarti suka promo sepatu.
        return if (labels.topics.isEmpty()) category else category * 0.4f + blend(labels.topics, topicScore) * 0.6f
    }

    /** Yang disukai menaikkan, yang ditolak menurunkan, yang belum pernah disentuh sedikit di bawah netral. */
    private fun <K> blend(keys: Set<K>, scores: Map<K, Float>): Float {
        val known = keys.mapNotNull(scores::get)
        return if (known.isEmpty()) UNTOUCHED else (known.max() + known.min()) / 2
    }

    /** Riwayat pengguna dengan sumber ini. Penolakan langsung berlaku, tanpa menunggu [isLearned]. */
    fun affinityTo(sourceKey: String): Float? = sourceScore[sourceKey]?.takeIf { isLearned || it < 0.5f }

    /** Minat teratas untuk ditampilkan di pengaturan. Kosong bila belum cukup data. */
    fun topInterests(max: Int = 4): List<String> {
        if (!isLearned) return emptyList()
        return (categoryScore.entries.map { it.key.label to it.value } + topicScore.entries.map { it.key.label to it.value })
            .filter { it.second > 0.6f }.sortedByDescending { it.second }.map { it.first }.distinct().take(max)
    }

    companion object {
        val EMPTY = InterestProfile(emptyMap(), emptyMap(), emptyMap(), 0, Int.MAX_VALUE)
        private const val UNTOUCHED = 0.4f

        fun from(events: List<FeedEvent>, config: RankingConfig, nowMillis: Long): InterestProfile {
            if (events.isEmpty()) return InterestProfile(emptyMap(), emptyMap(), emptyMap(), 0, config.minInteractionsToLearn)
            val categories = HashMap<FeedCategory, Float>()
            val topics = HashMap<DealTopic, Float>()
            val sources = HashMap<String, Float>()
            for (event in events) {
                if (event.action.weight == 0f) continue
                val ageDays = (nowMillis - event.atMillis).coerceAtLeast(0L).toDouble() / MallHuntConstants.MILLIS_PER_DAY
                val value = event.action.weight * 0.5.pow(ageDays / config.interestHalfLifeDays).toFloat()
                event.category?.let { categories.merge(it, value, Float::plus) }
                event.topics.forEach { topics.merge(it, value, Float::plus) }
                if (event.sourceKey.isNotBlank()) sources.merge(event.sourceKey, value, Float::plus)
            }
            return InterestProfile(
                categories.normalized(), topics.normalized(), sources.normalized(),
                positiveCount = events.count { it.action.weight > 0f },
                requiredCount = config.minInteractionsToLearn
            )
        }

        /** Jumlah poin -> 0..1, 0,5 = netral, makin banyak makin mendekati ujungnya. */
        private fun <K> Map<K, Float>.normalized(): Map<K, Float> = mapValues { (_, v) -> 0.5f + 0.5f * v / (abs(v) + 4f) }
    }
}
