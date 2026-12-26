package id.newst.data

import id.newst.data.ai.LocalClassificationResult
import id.newst.data.scraper.NewsFeed
import id.newst.data.scraper.PromoCatalog
import id.newst.data.scraper.RawThreadPost
import java.util.Locale

/**
 * Penggolongan seketika di HP, sebelum (atau tanpa) AI cloud. Kata kunci menentukan jenisnya, [PostJudge] menentukan
 * apakah isinya memang penawaran, dan [AiNewsJudge] apakah kabar AI-nya layak dibaca. Obrolan yang kebetulan menyebut
 * "promo" atau "ChatGPT" masuk Media Sosial.
 */
object InstantClassifier {
    /** "Promotor konser" dan "promosi jabatan" bukan promo. */
    private val PROMO = Regex("promo(?!tor|si)|diskon|discount|voucher|kupon|cashback|b1g1|beli 1 gratis 1|buy 1 get 1|tebus murah|flash sale")
    private val PURE_FREE = listOf("rp 0", "rp0", "no min spend", "tanpa minimal", "hibah", "dihibahkan", "ambil aja", "kelebihan tiket")
    private val NEEDS_REVIEW = listOf("google maps", "gmap", "gmaps", "review", "ulasan", "follow", "repost", "story")
    private val STILL_ON = listOf("tersedia", "masih ada", "ready", "berlaku", "hari ini", "minggu ini")

    /** Akun yang isinya memang pengumuman: pantauan pengguna, akun resmi terverifikasi, katalog promo, atau media. */
    fun isOfficialVoice(post: RawThreadPost): Boolean =
        post.sourceChannel == "CURATED" || post.sourceChannel == NewsFeed.CHANNEL || post.sourceChannel == PromoCatalog.CHANNEL || post.isAuthorVerified

    /** Nilai [PostJudge.offerScore] menurut sumbernya. Judul berita pendek: kata promonya sendiri sudah satu petunjuk. */
    fun offerScore(post: RawThreadPost): Int {
        val isHeadline = post.sourceChannel == NewsFeed.CHANNEL && (PostJudge.namesDeal(post.text) || PostJudge.isCityEvent(post.text))
        return PostJudge.offerScore(post.text, isOfficialVoice(post)) + if (isHeadline) 1 else 0
    }

    /** Kabar AI yang layak masuk tab AI. Berita dan akun pantauan sudah disaring sumbernya. */
    fun isAiNews(post: RawThreadPost): Boolean = PostJudge.isAboutAi(post.text) && when (post.sourceChannel) {
        // "Festival Film Surabaya, film AI pelajar jadi sorotan" tetap berita festival.
        NewsFeed.CHANNEL -> !PostJudge.isMallEvent(post.text) || PostJudge.namesAiProduct(post.text)
        "CURATED" -> true
        else -> AiNewsJudge.isWorthReading(post.text, post.isAuthorVerified)
    }

    /** [forcePromo]: pengguna sendiri yang memasukkan teksnya, jadi tidak pernah dianggap obrolan. */
    fun classify(post: RawThreadPost, forcePromo: Boolean = false): LocalClassificationResult {
        val isNews = post.sourceChannel == NewsFeed.CHANNEL
        val isCatalog = post.sourceChannel == PromoCatalog.CHANNEL
        // Syarat katalog sering menyebut hal lain: "tidak berlaku di toko yang sedang grand opening".
        val text = if (isCatalog) PromoCatalog.subjectOf(post.text) else post.text
        val lower = text.lowercase(Locale.ROOT)
        val isAi = !isCatalog && (isAiNews(post) || (forcePromo && PostJudge.isAboutAi(text)))
        val offer = offerScore(post)

        val isGiveaway = PostJudge.isGiveaway(text)
        val isMallEvent = PostJudge.isMallEvent(text)
        val isCityEvent = isNews && PostJudge.isCityEvent(text)
        val isEvent = isMallEvent || isCityEvent || post.sourceMethod == PromoCatalog.EVENT
        val isFreebie = MallHuntConstants.FREE_SLANG_SYNONYMS.any { lower.contains(it) }
        val isPromo = PROMO.containsMatchIn(lower)
        val mentionsDeal = isGiveaway || isEvent || isFreebie || isPromo
        // Berita acara kota sudah disaring NewsFeed, dan sering menyebut pemkot atau gubernur yang bukan soal politik.
        val isAiBait = !isAi && !isOfficialVoice(post) && PostJudge.isAboutAi(text) && AiNewsJudge.isBaitOrSale(text)
        val isOffer = forcePromo || isCatalog || isCityEvent || (mentionsDeal && !isAiBait && offer >= PostJudge.OFFER_THRESHOLD)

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
            PostJudge.isTrulyFree(text) && !lower.contains("diskon") -> "FREEBIES"
            isEvent && !isPromo -> "EVENT"
            else -> "PROMO"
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
     * pengguna, akun pantauan, dan katalog selalu masuk; sisanya harus soal promo, acara, atau kabar AI.
     */
    fun belongsInFeed(post: RawThreadPost, result: LocalClassificationResult, matchesSearch: Boolean): Boolean = when {
        post.sourceChannel == NewsFeed.CHANNEL -> result.isPromo || result.category == "AI"
        post.sourceChannel != "PUBLIC" && post.sourceChannel != "AI_FEED" -> true
        result.category == "AI" -> true
        !PostJudge.isForIndonesia(post.text) || !mentionsDeal(post.text) -> false
        // Yang dicari pengguna cukup menyebut promonya, asal bukan sedang bertanya atau membalas orang.
        matchesSearch -> result.isPromo || (offerScore(post) > 0 && !PostJudge.isAsking(post.text) && !PostJudge.isReply(post.text))
        // Yang meragukan tetap masuk sebagai Media Sosial (urutan bawah, bisa dinilai ulang AI); obrolan murni tidak.
        else -> offerScore(post) >= PostJudge.OFFER_THRESHOLD - 1
    }

    /** Jawaban bot @meta.ai untuk orang lain: pertanyaannya tidak ikut terambil, dan isinya karangan AI. */
    fun isBotReply(post: RawThreadPost): Boolean =
        (post.sourceChannel == "PUBLIC" || post.sourceChannel == "AI_FEED") && post.author.trimStart('@').equals("meta.ai", ignoreCase = true)

    /** Obrolan yang masih pantas ditampilkan bila pencarian hampir tidak menemukan penawaran. */
    fun isReadableChatter(post: RawThreadPost): Boolean =
        !PostJudge.isAsking(post.text) && !PostJudge.isReply(post.text) &&
            (PostJudge.isForIndonesia(post.text) || (PostJudge.isAboutAi(post.text) && !PostJudge.isForeignScript(post.text)))

    private fun mentionsDeal(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return PROMO.containsMatchIn(lower) || PostJudge.isGiveaway(text) || PostJudge.isMallEvent(text) ||
            MallHuntConstants.FREE_SLANG_SYNONYMS.any { lower.contains(it) }
    }
}
