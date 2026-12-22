package id.hpdealfinder.data

import id.hpdealfinder.data.ai.LocalClassificationResult
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.scraper.RawThreadPost
import java.util.Locale

/**
 * Penggolongan seketika di HP, sebelum (atau tanpa) AI cloud. Kata kunci menentukan jenisnya, [PostJudge] menentukan
 * apakah isinya memang penawaran. Obrolan yang kebetulan menyebut "promo" masuk Media Sosial, bukan Promo.
 */
object InstantClassifier {
    private val GIVEAWAY = listOf("giveaway", "undian", "lucky draw", "lucky dip", "spin wheel", "raffle", "menangkan")
    private val EVENT = listOf("grand opening", "soft opening", "bazaar", "bazar", "pop up", "pop-up", "pameran", "exhibition", "festival")
    private val PROMO = listOf(
        "promo", "diskon", "discount", "voucher", "kupon", "cashback", "b1g1", "beli 1 gratis 1", "buy 1 get 1", "tebus murah", "flash sale"
    )
    private val PURE_FREE = listOf("rp 0", "rp0", "no min spend", "tanpa minimal", "hibah", "dihibahkan", "ambil aja", "kelebihan tiket")
    private val NEEDS_REVIEW = listOf("google maps", "gmap", "gmaps", "review", "ulasan", "follow", "repost", "story")
    private val STILL_ON = listOf("tersedia", "masih ada", "ready", "berlaku", "hari ini", "minggu ini")

    /** Akun yang isinya memang pengumuman: pantauan pengguna, akun resmi terverifikasi, atau media. */
    fun isOfficialVoice(post: RawThreadPost): Boolean =
        post.sourceChannel == "CURATED" || post.sourceChannel == NewsFeed.CHANNEL || post.isAuthorVerified

    /** [forcePromo]: pengguna sendiri yang memasukkan teksnya, jadi tidak pernah dianggap obrolan. */
    fun classify(post: RawThreadPost, forcePromo: Boolean = false): LocalClassificationResult {
        val lower = post.text.lowercase(Locale.ROOT)
        val isAi = post.sourceChannel == "AI_FEED" || PostJudge.isAboutAi(post.text)
        val offer = PostJudge.offerScore(post.text, isOfficialVoice(post))

        val isGiveaway = GIVEAWAY.any { lower.contains(it) }
        val isMallEvent = EVENT.any { lower.contains(it) }
        val isFreebie = MallHuntConstants.FREE_SLANG_SYNONYMS.any { lower.contains(it) }
        val isPromo = PROMO.any { lower.contains(it) }
        val mentionsDeal = isGiveaway || isMallEvent || isFreebie || isPromo
        val isOffer = forcePromo || (mentionsDeal && offer >= PostJudge.OFFER_THRESHOLD)

        val caps = buildList {
            if (isAi) add("AI_TERDETEKSI")
            if (isOffer) {
                if (isMallEvent) add("EVENT_MALL_GRATIS")
                if (isFreebie) add("BARANG_GRATIS")
                if (isGiveaway) add("GIVEAWAY_HADIAH")
                if (isPromo) add("DISKON_TERSEMBUNYI")
                if (lower.contains("voucher") || lower.contains("cashback")) add("VOUCHER_CASHBACK")
                if (lower.contains("sampel") || lower.contains("tester")) add("SAMPEL_PRODUK")
            }
        }.distinct().ifEmpty { listOf("MEDIA_SOSIAL") }

        val category = when {
            isAi -> "AI"
            !isOffer -> "SOSIAL"
            isGiveaway -> "GIVEAWAY"
            isMallEvent -> "EVENT"
            isFreebie && !lower.contains("min spend") && !lower.contains("minimal belanja") && !lower.contains("diskon") -> "FREEBIES"
            isPromo -> "PROMO"
            else -> "FREEBIES"
        }

        val effort = when {
            isAi || category == "SOSIAL" -> "GRATIS_MURNI"
            PURE_FREE.any { lower.contains(it) } -> "GRATIS_MURNI"
            NEEDS_REVIEW.any { lower.contains(it) } -> "MODAL_REVIEW"
            isPromo -> "SYARAT_BELANJA"
            else -> "MODAL_REVIEW"
        }

        val hits = listOf(isAi, isFreebie, isPromo, isMallEvent, isGiveaway).count { it }
        val score = (40 + hits * 8 + offer.coerceIn(0, 8) * 4 + (if (post.likeCount > 20) 6 else 0)).coerceIn(40, 96)

        val validity = when {
            PostJudge.saysItIsOver(post.text) -> "KEDALUWARSA"
            STILL_ON.any { lower.contains(it) } || isAi || category == "SOSIAL" -> "AKTIF"
            else -> "PERLU_VERIFIKASI"
        }

        return LocalClassificationResult(
            modelId = "semantic-instant-v2",
            isPromo = isOffer,
            relevanceScore = score,
            bestCapability = caps.first(),
            category = category,
            effortLevel = effort,
            detectedCapabilities = caps,
            validityIntent = validity
        )
    }

    /**
     * Layak masuk feed? Halaman pencarian Threads mencampur balasan, obrolan, dan postingan negara lain. Milik akun
     * pengguna, akun pantauan, dan berita selalu masuk; sisanya harus soal promo/event/AI, atau memang yang dicari.
     */
    fun belongsInFeed(post: RawThreadPost, result: LocalClassificationResult, matchesSearch: Boolean): Boolean = when {
        post.sourceChannel != "PUBLIC" && post.sourceChannel != "AI_FEED" -> true
        result.category == "AI" -> true
        matchesSearch -> !PostJudge.isForeignScript(post.text)
        // Yang meragukan tetap masuk sebagai Media Sosial (urutan bawah, bisa dinilai ulang AI); obrolan murni tidak.
        else -> PostJudge.isForIndonesia(post.text) && mentionsDeal(post.text) &&
            PostJudge.offerScore(post.text, isOfficialVoice(post)) >= PostJudge.OFFER_THRESHOLD - 1
    }

    private fun mentionsDeal(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return PROMO.any { lower.contains(it) } || GIVEAWAY.any { lower.contains(it) } || EVENT.any { lower.contains(it) } ||
            MallHuntConstants.FREE_SLANG_SYNONYMS.any { lower.contains(it) }
    }
}
