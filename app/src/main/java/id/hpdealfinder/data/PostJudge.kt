package id.hpdealfinder.data

import java.util.Locale

/**
 * Penilaian postingan tanpa AI: ditujukan ke orang Indonesia atau bukan, dan benar-benar penawaran atau cuma obrolan.
 *
 * Kata "promo", "voucher", atau "giveaway" saja tidak cukup. Di pencarian Threads yang paling baru, sebagian besar
 * postingan yang memuat kata itu adalah komentar, keluhan, pengumuman pemenang, atau orang menjual vouchernya sendiri.
 * Penawaran sungguhan menyebut keuntungannya (angka, harga, beli 1 gratis 1), waktunya, atau cara mendapatkannya.
 */
object PostJudge {

    /** Mulai nilai ini dianggap penawaran sungguhan. */
    const val OFFER_THRESHOLD = 3

    private const val AMOUNT =
        "(?:\\d+(?:[.,]\\d+)?\\s*(?:%|persen)|rp\\.?\\s*\\d|\\d{1,3}(?:\\.\\d{3})+|\\d+(?:[.,]\\d+)?\\s*(?:rb|ribu+|ribuan|k|jt|juta)(?![a-z]))"
    private const val CUT = "(?:diskon|disc|discount|potongan|cashback|hemat|off|sale|promo|voucher|voucer|kupon|harga|cuma|hanya|only|mulai|jadi|seharga)"
    private const val MONTH = "(?:jan|feb|mar|apr|mei|jun|jul|agu|ags|agt|sep|okt|nov|des)[a-z]*"

    private val BENEFIT_WITH_AMOUNT = Regex("(?<![a-z])$CUT(?![a-z])[^.\\n]{0,28}?$AMOUNT|$AMOUNT\\s*(?:off|diskon|cashback|dapat|dapet|dpt|aja|saja|doang|only)(?![a-z])")
    private val BUY_ONE_GET_ONE = Regex(
        "(?<![a-z])(?:beli|buy)\\s*(?:\\d|satu|one)\\s*(?:gratis|get|free|dapat|dapet)\\s*(?:\\d|satu|one)|(?<![a-z0-9])(?:b1g1|bogo|b2g1)(?![a-z0-9])"
    )
    private val FREE_THING = Regex("(?<![a-z])(?:gratis|free)\\s+(?!ongkir|kok|sih|aja|ya|nih|dong|kak|banget|to\\b|of\\b)[a-z]{3,}")
    private val FREE_QUANTITY = Regex(
        "\\d+\\s*(?:cup|porsi|pcs|paket|tiket|tumbler|produk|kupon|voucher)[^.\\n]{0,20}(?:gratis|free)(?![a-z])|" +
            "(?<![a-z])(?:gratis|free)[^.\\n]{0,20}\\d+\\s*(?:cup|porsi|pcs|paket|tiket|tumbler|produk)"
    )
    private val PRIZE = Regex("(?<![a-z])(?:hadiah|berhadiah|menangkan|dapatkan|dapetin|bagi[- ]?bagi|bagi2)(?![a-z])")
    private val PERIOD = Regex(
        "(?<![a-z])(?:periode|berlaku|s/d|s\\.d|valid until|hari terakhir|hanya hari ini|khusus hari ini)(?![a-z])|" +
            "\\d{1,2}\\s*(?:-|–|—|s/d|sampai)\\s*\\d{1,2}\\s+$MONTH|(?<![a-z])(?:sampai|hingga|sampe|until|mulai)\\s+(?:tanggal\\s+|tgl\\.?\\s*)?\\d{1,2}\\s+$MONTH"
    )
    private val ONGOING = Regex("(?<![a-z])(?:lagi|sedang|masih)\\s+(?:ada\\s+|banyak\\s+)?(?:promo|diskon|disc|sale|bazar|bazaar|event|b1g1)(?![a-z])")
    private val MARKER = Regex("[📍🗓📅📆⏰🕒🎟]")
    private val DAY_OR_HOUR = Regex("(?<!\\d)\\d{1,2}\\s+$MONTH|(?<![a-z])(?:jam|pukul)\\s*\\d|(?<!\\d)\\d{1,2}[.:]\\d{2}(?!\\d)|(?<![a-z])(?:hari ini|besok|weekend ini|akhir pekan)(?![a-z])")
    private val CALL_TO_ACTION = Regex(
        "(?<![a-z])(?:yuk|yuks|buruan|langsung|segera|jangan (?:sampai )?(?:ke)?lewat(?:kan)?|klaim|claim|dapatkan|dapetin|nikmati|serbu|" +
            "catat|kunjungi|datang|mampir|scan|tunjukkan|tunjukin|tukarkan|redeem|pakai kode|kode promo|kode voucher|link di bio|cek bio|cek slide|swipe|daftar)(?![a-z])"
    )
    private val CONDITIONS = Regex(
        "(?<![a-z])(?:syarat|s&k|snk|t&c|minimal (?:belanja|transaksi|pembelian|order)|minimum|min\\.? ?(?:belanja|spend|trx|transaksi|order|pembelian)|" +
            "maksimal|kuota|selama persediaan|selama stok|khusus (?:member|pengguna|pembelian)|cara(?:nya)? (?:klaim|ikut(?:an)?|dapat)|caranya|pakai (?:qris|shopeepay|gopay|ovo|dana))(?![a-z])"
    )
    private val GIVEAWAY_RULE = Regex("(?<![a-z])(?:follow|like|repost|komen|comment|mention|tag|share|absen)(?![a-z])")
    private val PLACE = Regex("(?<![a-z])(?:mall|mal|plaza|square|city|outlet|gerai|cabang|store|toko|booth|resto|restoran|cafe|kafe|lantai|lt\\.?\\s*\\d)(?![a-z])")

    private val PRIVATE_SALE = Regex(
        "(?<![a-z])(?:wts|wtb|wtt|dijual|kujual|aku jual|saya jual|jual (?:voucher|tiket|akun|kupon|rugi|murah)|jastip|titip|nitip|open po|" +
            "ready\\s?stock|restock|cod|disewakan|di sewa|sewa|nego|for sale|slot kosong|akun private|preloved|second|bekas|jasdor|joki|" +
            "kosan|kost|slot (?:bazaar|bazar|tenant|\\d+ hari)|jaga stand)(?![a-z])"
    )
    /** Iklan rumah, tanah, dan kendaraan sering memakai kata "promo", tetapi bukan yang dicari pembaca Newst. */
    private val PROPERTY = Regex(
        "(?<![a-z])(?:kpr|kavling|perumahan|properti|property|cluster|shm|akad(?! nikah)|type \\d{2,3}(?:/\\d+)?|tipe \\d{2,3}/\\d+|luas (?:tanah|bangunan)|" +
            "(?:free|tanpa|bebas|subsidi) dp|dp (?:ringan|murah|0|\\d+ ?(?:jt|juta))|rumah (?:\\d lantai|dijual|subsidi|minimalis|mewah|siap huni)|leasing|test drive)(?![a-z])"
    )
    private val RECRUITING = Regex(
        "(?<![a-z])(?:loker|lowongan|lamaran|recruitment|rekrut|hiring|kol|barter|content creators?|kolaborasi|collab|volunteer|cari (?:tenant|talent|reseller|customer))(?![a-z])"
    )
    private val POLITICS = Regex(
        "(?<![a-z])(?:presiden|wapres|gubernur|menteri|dpr|pemerintah|prabowo|gibran|jokowi|oligarki|rezim|mbg|anggaran|korupsi|triliun|negara (?:kita|maju|ini)|partai)(?![a-z])"
    )
    private val WINNER_OR_THANKS = Regex(
        "(?<![a-z])(?:selamat (?:untuk|kepada|buat|ya|kak)|congrats|congratulations|pemenang(?:nya)? (?:giveaway|adalah|kita)|" +
            "(?:jadi|sebagai|menang) (?:pemenang|giveaway)|aku menang|terima ?kasih|makasih|makasi|thanks|thank you)(?![a-z])"
    )
    private val PLEA = Regex(
        "(?<![a-z])(?:ada yang (?:punya|tau|tahu|jual|mau)|siapa yang|infokan|info(?:nya)? (?:dong|donk|pls|please)|(?:share|minta|mintanya|bagi)[^.\\n]{0,24}(?:dong|donk|pls|please|min|kak|kooh)|" +
            "mau tanya|pengen nanya|pengen tanya|nanya|gimana|kenapa|kok bisa|emang(?:nya)?|cari info)(?![a-z])"
    )
    private val STORY = Regex(
        "(?<![a-z])(?:aku|gue|gw|gua|saya|suami(?:ku)?|istri(?:ku)?|mama(?:ku)?|anakku|tadi|barusan|kemarin|dulu|dlu|ternyata|jujur|sumpah|kecewa|curhat|kesel|" +
            "katanya|kayaknya|wkwk\\w*|haha\\w*|awokwok)(?![a-z])"
    )
    private val REPLY_OPENING = Regex("^(?:@[a-z0-9._]+\\s+)?(?:kak|iya|iyaa+|oh|ohh|wah|betul|bener|sama|haha\\w*|wkwk\\w*|bisa|udah|belum|ga|gak|nggak|ini mah|oke|ok|dapat|pakai|beli lewat)(?![a-z])")
    private val EVENT_NOUN = Regex("(?<![a-z])(?:bazaar|bazar|festival|pameran|expo|grand opening|soft opening|pop[- ]?up|konser|workshop|exhibition|launching|opening)(?![a-z])")

    /**
     * Nilai "penawaran sungguhan". [isOfficial]: akun pantauan atau terverifikasi, yang memang isinya pengumuman.
     * Di bawah [OFFER_THRESHOLD] berarti kemungkinan besar obrolan.
     */
    fun offerScore(text: String, isOfficial: Boolean): Int {
        val t = PlainText.unstyle(text).lowercase(Locale.ROOT).replace(Regex("[ \\t]+"), " ").trim()
        if (t.isEmpty()) return 0
        val hasAmount = BENEFIT_WITH_AMOUNT.containsMatchIn(t)
        val hasBogo = BUY_ONE_GET_ONE.containsMatchIn(t)
        val hasPeriod = PERIOD.containsMatchIn(t)
        val isOngoing = ONGOING.containsMatchIn(t)
        val hasWhen = hasPeriod || isOngoing || DAY_OR_HOUR.containsMatchIn(t)
        val hasRules = GIVEAWAY_RULE.findAll(t).map { it.value }.distinct().count() >= 2
        val hasAction = CALL_TO_ACTION.containsMatchIn(t)

        var score = 0
        if (hasAmount) score += 3
        if (hasBogo) score += 3
        if (FREE_QUANTITY.containsMatchIn(t)) score += 2 else if (FREE_THING.containsMatchIn(t)) score += 1
        if (PRIZE.containsMatchIn(t)) score += 1
        if (hasPeriod) score += 2 else if (hasWhen) score += 1
        if (isOngoing) score += 1
        if (MARKER.containsMatchIn(t)) score += 1
        if (hasAction) score += 1
        if (CONDITIONS.containsMatchIn(t)) score += 1
        if (hasRules) score += 2
        if (PLACE.containsMatchIn(t)) score += 1
        if (EVENT_NOUN.containsMatchIn(t) && hasWhen) score += 2
        if (isOfficial) score += 2

        if (PRIVATE_SALE.containsMatchIn(t)) score -= 4
        if (PROPERTY.containsMatchIn(t)) score -= 7
        if (RECRUITING.containsMatchIn(t)) score -= 4
        if (POLITICS.containsMatchIn(t)) score -= 4
        if (WINNER_OR_THANKS.containsMatchIn(t) && !hasRules) score -= 3
        if (PLEA.containsMatchIn(t) && !hasAmount) score -= 2
        if (t.endsWith("?") && t.length < 160 && !hasBogo) score -= 2
        if (REPLY_OPENING.containsMatchIn(t) && t.length < 160) score -= 3
        // Orang yang membagikan promo juga sering bercerita; ceritanya baru mencurigakan bila tidak ada isi promonya.
        val story = STORY.findAll(t).count()
        val hasSubstance = hasAmount || hasBogo || hasPeriod
        if (story >= 2) score -= if (hasSubstance) 1 else 2
        if (story >= 4 && !hasSubstance) score -= 2
        if (t.length < 40 && !hasAmount && !hasBogo) score -= 1
        return score
    }

    fun isRealOffer(text: String, isOfficial: Boolean): Boolean = offerScore(text, isOfficial) >= OFFER_THRESHOLD

    // Titik di dalam angka ("Rp35.000") bukan akhir kalimat.
    private val SENTENCE_BREAK = Regex("[!?\\n•]+|\\.(?!\\d)")
    private val DEAL_WORD = Regex("(?<![a-z])(?:promo|diskon|disc|discount|voucher|kupon|cashback|gratis|free|sale|hemat|hadiah|giveaway|bagi[- ]?bagi)")

    /** Kalimat yang paling jelas menyebut keuntungannya, untuk ditampilkan di kartu. null bila tidak ada. */
    fun offerSentence(text: String): String? = PlainText.unstyle(text).split(SENTENCE_BREAK)
        .map { it.trim().trimStart('-', '*', ' ') }
        .filter { it.length >= 6 }
        .map { sentence ->
            val lower = sentence.lowercase(Locale.ROOT)
            val clarity = (if (BUY_ONE_GET_ONE.containsMatchIn(lower)) 4 else 0) + (if (BENEFIT_WITH_AMOUNT.containsMatchIn(lower)) 4 else 0) +
                (if (FREE_THING.containsMatchIn(lower)) 2 else 0) + (if (DEAL_WORD.containsMatchIn(lower)) 1 else 0)
            sentence to clarity
        }
        .filter { it.second > 0 }
        .maxByOrNull { it.second }?.first

    private val ONLY_IF = Regex("(?<![a-z])(?:kalau|kalo|klo|klau|jika|bila|apabila|sebelum|sblm|sampai|sampe|hingga|selama|keburu|takut|biar|supaya|agar)(?![a-z])")

    /** Dinyatakan habis atau berakhir. "Kalau nggak bisa, berarti kuotanya sudah habis" bukan pernyataan habis. */
    fun saysItIsOver(text: String): Boolean = MallHuntConstants.looksSoldOutOrEnded(text) &&
        text.split(SENTENCE_BREAK).any { MallHuntConstants.looksSoldOutOrEnded(it) && !ONLY_IF.containsMatchIn(it.lowercase(Locale.ROOT)) }

    // ------------------------------------------------------------------ untuk orang Indonesia atau bukan

    private val INDONESIAN = Regex(
        "(?<![a-z])(?:yang|yg|dan|di|ke|dari|dr|untuk|utk|buat|dengan|dgn|ini|itu|ada|aku|kamu|kalian|gue|gw|lu|lo|kita|kami|bisa|udah|udh|sudah|aja|saja|" +
            "ga|gak|nggak|tidak|tdk|beli|gratis|hari|kak|banget|bgt|nih|dong|juga|lagi|mau|semua|cuma|hanya|sampai|sampe|harga|diskon|belanja|syarat|" +
            "berlaku|periode|tanggal|tgl|jam|bagi|yuk|kode|promo|makan|kopi|toko|gerai|setiap|tiap|akhir|tahun|bulan|minggu|desember|januari|juta|ribu|rb)(?![a-z])"
    )
    private val MALAY = Regex(
        "(?<![a-z])(?:percuma|korang|nak|tak|dekat|esok|petang|sahaja|ringgit|awak|kat|macam|jom|tengok|cuti|kedai|baucar|tawaran|tempah|lepas ni|dapatkannya|sikit|bukak)(?![a-z])"
    )
    private val RUPIAH = Regex("(?<![A-Za-z])(?:Rp\\.?|IDR)\\s*\\d", RegexOption.IGNORE_CASE)
    private val MALAYSIA = Regex(
        "(?<![a-z])(?:malaysia|kuala lumpur|melaka|johor|selangor|penang|pulau pinang|putrajaya|ipoh|taiping|sabah|sarawak|shah alam|petaling|klang|perak|kedah|pahang|kelantan|terengganu)(?![a-z])"
    )
    private val FOREIGN_MONEY = Regex("(?<![A-Za-z])[Rr][Mm]\\s*\\d|[₱฿₫₹₩¥€£]|(?<![A-Za-z])(?:PHP|SGD|MYR|THB|VND|INR|USD)\\s*\\d|(?<![A-Za-z])pesos?(?![A-Za-z])|S\\$\\s*\\d|(?<![A-Za-z$])\\$\\s*\\d")

    /**
     * false bila jelas bukan untuk orang Indonesia (bahasa/mata uang lain). Teks pendek atau meragukan dianggap true:
     * lebih baik satu postingan asing lolos daripada promo lokal berbahasa Inggris hilang.
     */
    fun isForIndonesia(text: String): Boolean {
        if (isForeignScript(text)) return false
        if (RUPIAH.containsMatchIn(text)) return true
        if (FOREIGN_MONEY.containsMatchIn(text)) return false
        val lower = PlainText.unstyle(text).lowercase(Locale.ROOT)
        val indonesian = INDONESIAN.findAll(lower).count()
        val malay = MALAY.findAll(lower).count()
        if (malay >= 2 && (malay * 2 >= indonesian || MALAYSIA.containsMatchIn(lower))) return false
        val words = WORD.findAll(lower).count()
        return words < 6 || indonesian >= 2 || (indonesian == 1 && words < 14)
    }

    private val WORD = Regex("[a-z]{2,}")

    /** Aksara selain Latin, atau bahasa Vietnam (di sana "ai" berarti "siapa"). */
    fun isForeignScript(text: String): Boolean {
        var letters = 0
        var other = 0
        var vietnamese = 0
        for (c in text) {
            if (!c.isLetter()) continue
            letters++
            when {
                c in '\u1EA0'..'\u1EF9' || c == 'đ' || c == 'Đ' || c == 'ơ' || c == 'ư' || c == 'Ơ' || c == 'Ư' -> vietnamese++
                c.code > 0x024F && c.code < 0xD800 && c !in '\u1E00'..'\u1EFF' -> other++
            }
        }
        return letters > 0 && (other * 4 > letters || vietnamese >= 3)
    }

    // ------------------------------------------------------------------ topik AI

    private val MENTION = Regex("@[A-Za-z0-9._]+")
    private val ZODIAC = Regex(
        "(?<![a-z])(?:zodiak|zodiac|horoscope|horoskop|ramalan|tarot|aries|taurus|virgo|libra|scorpio|sagittarius|sagitarius|capricorn|aquarius|pisces|fourth|norawit)(?![a-z])|[♈-♓]"
    )
    /** "Kamera 50MP AI" di iklan HP bukan berita AI. */
    private val DEVICE_SPEC = Regex("(?<![a-z])\\d[\\d.]*\\s*(?:mah|mp|hz|watt|w|inci|gb ram)(?![a-z])|snapdragon|mediatek|dimensity|helio")
    private val BARE_AI = Regex("(?<![a-z])(?:ai|a\\.i\\.)(?![a-z])")
    private val GEMINI_AI = Regex("(?<![a-z])(?:google|ai|pro|flash|chatgpt|gpt|claude|prompt|nano banana|veo|foto|video|edit|langganan|model|antigravity|flow)(?![a-z])")

    /** Benar soal kecerdasan buatan, bukan menyapa akun @meta.ai, zodiak Gemini, atau kata "ai" bahasa lain. */
    fun isAboutAi(text: String): Boolean {
        if (isForeignScript(text)) return false
        val plain = MENTION.replace(PlainText.unstyle(text), " ")
        if (!MallHuntConstants.isAiTopicText(plain)) return false
        val lower = plain.lowercase(Locale.ROOT)
        if (DEVICE_SPEC.containsMatchIn(lower) && !MallHuntConstants.isAiTopicText(BARE_AI.replace(lower, " "))) return false
        if (!lower.contains("gemini")) return true
        return if (ZODIAC.containsMatchIn(lower)) false else GEMINI_AI.containsMatchIn(lower.replace("gemini", " ")) || lower.length > 200
    }
}
