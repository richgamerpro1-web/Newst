package id.newst.data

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
        "(?:\\d+(?:[.,]\\d+)?\\s*(?:%|persen)|rp\\.?\\s*\\d|\\d{1,3}(?:\\.\\d{3})+|\\d+(?:[.,]\\d+)?\\s*(?:rb|ribu+|ribuan|rebu(?:an)?|k|jt|juta)(?![a-z]))"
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
    /** "Bagi-bagi pintu masuk sesuai kategori" membagi tugas atau tempat, tidak ada yang diberikan. */
    private val PRIZE = Regex(
        "(?<![a-z])(?:hadiah|berhadiah|menangkan|dapatkan|dapetin|bagi2|" +
            "bagi[- ]?bagi(?! (?:pintu|gate|jalur|jatah|tugas|kelompok|tim|waktu|shift|zona|cerita|info|tips|ilmu|pengalaman)(?![a-z])))(?![a-z])"
    )
    private val PERIOD = Regex(
        "(?<![a-z])(?:periode|berlaku|s/d|s\\.d|valid until|hari terakhir|hanya hari ini|khusus hari ini)(?![a-z])|" +
            "\\d{1,2}\\s*(?:-|–|—|s/d|sampai)\\s*\\d{1,2}\\s+$MONTH|(?<![a-z])(?:sampai|hingga|sampe|until|mulai)\\s+(?:tanggal\\s+|tgl\\.?\\s*)?\\d{1,2}\\s+$MONTH"
    )
    private val ONGOING = Regex("(?<![a-z])(?:lagi|sedang|masih)\\s+(?:ada\\s+|banyak\\s+)?(?:promo|diskon|disc|sale|bazar|bazaar|event|b1g1)(?![a-z])")
    /** "Senyum seolah sedang promo film", "kayak toko cat yang lagi promo cuci gudang": perumpamaan, bukan promo. */
    private val AS_IF_ON_SALE = Regex(
        "(?<![a-z])(?:seolah(?:[- ]olah)?|seakan(?:[- ]akan)?|ibarat|bagaikan|layaknya|kayak|seperti)(?![a-z]| (?:gini|gitu|begini|begitu|ini|itu)(?![a-z]))[^.,:!?\\n]{0,60}(?<![a-z])(?:lagi|sedang)\\s+(?:promo|diskon|sale|obral)(?![a-z])"
    )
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
    /** "Kode: 18McNuggetsCola": kodenya sendiri dibagikan. Kode referral untuk keuntungan penulisnya tidak dihitung. */
    private val SHARED_CODE = Regex("(?<![a-z])(?:kode|code)(?:nya)?(?: (?:promo|voucher|kupon|kuponnya|vouchernya))?\\s*[:=]\\s*[\"“']?[a-z0-9]{5,}")
    private val GIVEAWAY_RULE = Regex("(?<![a-z])(?:follow|like|repost|komen|comment|mention|tag|share|absen)(?![a-z])")
    private val PLACE = Regex("(?<![a-z])(?:mall|mal|plaza|square|city|outlet|gerai|cabang|store|toko|booth|resto|restoran|cafe|kafe|lantai|lt\\.?\\s*\\d)(?![a-z])")

    private val PRIVATE_SALE = Regex(
        "(?<![a-z])(?:wts|wtb|wtt|dijual|ku ?jual|(?:aku|saya|gue|gua|gw) jual|jual (?:voucher|tiket|akun|kupon|rugi|murah)|(?<!harga )jual \\d[\\d.,]*(?: ?(?:rb|ribu|k|jt|juta))?|jastip(?:an)?|titip|nitip|open po|" +
            // "Diskon hotel 40%, minat DM", "check in dulu baru tf": diskonnya dijual perorangan, bukan dari hotelnya.
            "minat (?:dm|chat|wa|pm|hub(?:ungi)?)|(?:dm|chat|wa|pm) (?:kalau|kalo|klo|bila|jika) (?:minat|berminat)|(?:baru|tinggal) tf|tf dulu|(?:nomor|nomer|no) (?:aku|saya|gue|gw)|" +
            "ready\\s?(?:stock|voucher|tiket)|restock|cod|disewakan|di sewa|sewa|nego|for sale|slot kosong|akun private|preloved(?! (?:market|bazaa?r|fest))|second|bekas|jasdor|joki|" +
            "kosan|kost|slot (?:bazaar|bazar|tenant|\\d+ hari)|jaga stand)(?![a-z])"
    )
    /** "Klik langsung ya, bisa dapat voucher" dengan tautan afiliasi: isinya cuma pancingan, promonya tidak disebut. */
    private val AFFILIATE_LINK = Regex("(?<![a-z0-9])(?:shp\\.ee|s\\.shopee|shope\\.ee|tokopedia\\.link|vt\\.tokopedia|[cs]\\.lazada|lzd\\.co|invol\\.co|atid\\.me)")
    private const val TEASER_LETTERS = 70
    /** "Klaim Voucher 100% milikmu", "udah pakai Shopee VIP belum?": naskah ajakan afiliasi yang disalin ratusan akun. */
    private val VOUCHER_BAIT = Regex(
        "(?<![a-z])(?:100 ?% milik(?:mu|kamu| kamu| kalian)|(?:apk|aplikasi) shopee[^.]{0,80}(?:coba|gratis) (?:gratis )?3 ?(?:bulan|bln|bl)|" +
            "shopee ?vip[^.]{0,60}(?:grati+s+|free|3 ?(?:bulan|bln|bl))|(?:yang|yg) (?:belum|blm) (?:klaim|claim) voucher|(?:di )?etalase ?(?:ku|aku|saya|gue|gw))(?![a-z])"
    )
    /** "Aku: Bu, yang ini lagi promo / Cust: berapa?": percakapan lucu, bukan promo. */
    private val SPEAKER_LINE = Regex("(?m)^\\W*(?:aku|gue|gw|saya|me|cust(?:omer)?|kasir|pembeli|penjual|temen|teman|mama|ibu|bapak|suami|istri|anak|bos|dia|orang)\\s*:")
    private val JOKE = Regex("(?<![a-z])(?:asbun|(?:draft|rencana|ide) promo|promo (?:khayalan|imajinasi|bohongan))(?![a-z])")

    /** Iklan rumah, tanah, dan kendaraan sering memakai kata "promo", tetapi bukan yang dicari pembaca Newst. */
    private val PROPERTY = Regex(
        "(?<![a-z])(?:kpr|kavling|perumahan|properti|property|cluster|shm|akad(?! nikah)|type \\d{2,3}(?:/\\d+)?|tipe \\d{2,3}/\\d+|luas (?:tanah|bangunan)|" +
            "(?:free|tanpa|bebas|subsidi) dp|dp (?:ringan|murah|0|\\d+ ?(?:jt|juta))|rumah (?:\\d lantai|dijual|subsidi|minimalis|mewah|siap huni)|leasing|test drive)(?![a-z])"
    )
    /** Mencari pekerja, penyewa stan, atau rekan promosi. Lengkap dengan tanggal dan lokasi, tetapi bukan untuk pengunjung. */
    private val RECRUITING = Regex(
        "(?<![a-z])(?:loker|lowongan|lamaran|recruitment|rekrut(?:men)?|hiring|kol|barter|content creators?|(?:ber)?kolaborasi|collab(?:oration)?s?|volunteer|freelancer?|" +
            "(?:cari|mencari|nyari|need|butuh|dicari|dibutuhkan|membutuhkan)(?: nih)? (?:\\d+ )?(?:orang )?(?:tenants?|talent|reseller|customer|spg|spb|usher|crew|kru|mc|host|kasir|barista|waiter|" +
            "waitress|karyawan(?:ti)?|staff?|penjaga|vendor)|open (?:tenant|booth|stand|reseller|volunteer|part[- ]?time)|event crew|jaga(?:in)? (?:booth|stand|stan|tenant)|" +
            "(?:tenant|booth|stand|stan) (?:masih )?(?:tersedia|available|kosong|terbatas)|sewa (?:tenant|booth|stand|stan)|owner (?:brand|umkm)|slot tenant|(?:calling|looking)(?: for| all| local)* (?:tenant|brand)s?|(?:buat|khusus|para) (?:\\d+ )?tenants?|buka+ tenant|" +
            "business owners?|(?:drop|isi|kirim|komen|tulis) (?:nama )?brand|join tenan[a-z]*|(?:mau|buat|untuk) brand (?:kamu|kalian|anda)|(?:kamu|kalian) punya brand|(?:dapat|dapet|ada) tenant|tenant fee|" +
            "(?:silah?kan|bebas|boleh) promo(?:kan|in|sikan)? (?:jualan|usaha|dagangan|produk|toko)|promo(?:kan|in|sikan) (?:jualan|usaha|dagangan|produk|toko)|drop link)(?![a-z])"
    )
    /** Bantuan sosial dan layanan pemerintah memang gratis, tetapi penerimanya sudah ditentukan. */
    private val SOCIAL_AID = Regex(
        "(?<![a-z])(?:bansos|baksos|bakti sosial|bantuan (?:sosial|pangan|tunai|langsung|pemerintah)|(?:khitan|sunat)an massal|nikah massal|santunan|anak yatim|" +
            "dhuafa|kurang mampu|korban (?:banjir|gempa|bencana|kebakaran)|seragam (?:sekolah )?gratis|adminduk|bupati|wabup|wali ?kota|pemkab|pemkot|polres|" +
            "polresta|polsek|kodim|koramil|baznas|dinsos|kemensos)(?![a-z])"
    )
    private val POLITICS = Regex(
        "(?<![a-z])(?:presiden|wapres|gubernur|menteri|dpr|pemerintah|prabowo|gibran|jokowi|oligarki|rezim|mbg|anggaran|korupsi|triliun|negara (?:kita|maju|ini)|partai)(?![a-z])"
    )
    private val WINNER_OR_THANKS = Regex(
        "(?<![a-z])(?:selamat (?:untuk|kepada|buat|ya|kak)|congrats|congratulations|pemenang(?:nya)? (?:giveaway|adalah|kita)|" +
            "(?:jadi|sebagai|menang) (?:pemenang|giveaway)|aku menang|terima ?kasih|makasih|makasi|thanks|thank you)(?![a-z])"
    )
    /** "Apalagi kalo ada promo 55%": berandai-andai, tidak ada promo yang dibagikan. */
    private val HYPOTHETICAL = Regex(
        "(?<![a-z])(?:kalo|kalau|klo|nunggu|nungguin|tunggu|semoga|andai(?:kan)?|coba|misal(?:nya)?)(?: pas| lagi| ada| dapat| dapet| nemu)* (?:promo|diskon|voucher|(?:flash )?sale)(?! lain)(?![a-z])"
    )
    private val PLEA = Regex(
        "(?<![a-z])(?:ada yang (?:punya|tau|tahu|jual|mau)|siapa yang|infokan|info(?:nya)? (?:dong|donk|pls|please)|(?:share|minta|mintanya|bagi)[^.\\n]{0,24}(?:dong|donk|pls|please|min|kak|kooh)|" +
            "mau tanya|pengen nanya|pengen tanya|nanya|gimana|kenapa|kok bisa|emang(?:nya)?|cari info)(?![a-z])"
    )
    private val STORY = Regex(
        "(?<![a-z])(?:aku|gue|gw|gua|saya|suami(?:ku)?|istri(?:ku)?|mama(?:ku)?|anakku|tadi|barusan|kemarin|dulu|dlu|ternyata|jujur|sumpah|kecewa|curhat|kesel|" +
            "katanya|kayaknya|wkwk\\w*|haha\\w*|awokwok)(?![a-z])"
    )
    private val COMPLAINT = Regex(
        "(?<![a-z])(?:(?:ga|gak|nggak|tidak) (?:terima|jelas|sesuai)|jangan gitu|bohong|nipu|penipuan|ketipu|zonk|kapok|komplain|protes|ngeselin|php|katanya promo|(?:cuma|utk|untuk) marketing)(?![a-z])"
    )
    private val REPLY_OPENING = Regex("^(?:@[a-z0-9._]+\\s+)?(?:kak|iy+a*h?|oh|ohh|wah|betul|be?ne?r|sama|haha\\w*|wkwk\\w*|bisa|udah|belum|ga|gak|nggak|ini mah|oke|ok|dapat|pakai|beli lewat)(?![a-z])")
    /** "Festival Citylink" nama mall, bukan festival. */
    private const val FESTIVAL = "festival(?! cit[iy] ?link)|fest"
    private val EVENT_NOUN = Regex("(?<![a-z])(?:bazaa?r|$FESTIVAL|pameran|expo|grand opening|soft opening|pop[- ]?up|konser|workshop|exhibition|launching|opening)(?![a-z])")
    private val MALL_EVENT = Regex("(?<![a-z])(?:(?:grand|soft) opening|bazaa?r|pop[- ]?up|pameran|exhibition|expo|$FESTIVAL)(?![a-z])")
    private val CITY_EVENT = Regex(
        "(?<![a-z])(?:event|acara|konser|karnaval|parade|pawai|pesta kembang api|car free (?:day|night)|cfd|pertunjukan|pentas|hiburan|museum|wisata|workshop|" +
            "pasar malam|night market|meet and greet|tahun baruan|perayaan|malam tahun baru|countdown|christmas carol)(?![a-z])"
    )

    /** Pembukaan gerai, bazar, pameran, atau festival. */
    fun isMallEvent(text: String): Boolean = MALL_EVENT.containsMatchIn(PlainText.unstyle(text).lowercase(Locale.ROOT))

    /** Juga konser, museum, dan hiburan kota. Hanya untuk judul berita: di postingan orang, "konser" hampir selalu cerita. */
    fun isCityEvent(headline: String): Boolean = isMallEvent(headline) || CITY_EVENT.containsMatchIn(headline.lowercase(Locale.ROOT))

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
        val isFigurative = !hasAmount && !hasBogo && !hasPeriod && AS_IF_ON_SALE.containsMatchIn(t)
        val isOngoing = !isFigurative && ONGOING.containsMatchIn(t)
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
        if (SHARED_CODE.containsMatchIn(t) && "referral" !in t && "undangan" !in t) score += 2
        if (PLACE.containsMatchIn(t)) score += 1
        if (EVENT_NOUN.containsMatchIn(t) && hasWhen) score += 2
        if (isOfficial) score += 2

        if (PRIVATE_SALE.containsMatchIn(t)) score -= 4
        if (!isOfficial && VOUCHER_BAIT.containsMatchIn(t)) score -= 6
        if (SPEAKER_LINE.findAll(t).take(2).count() == 2 || JOKE.containsMatchIn(t)) score -= 6
        val isTeaser = PlainText.withoutLinks(t).count(Char::isLetter) < TEASER_LETTERS
        if (!hasWhen && isTeaser && AFFILIATE_LINK.containsMatchIn(t)) score -= 4
        // "BAGI-BAGI KADO DI MALL!!": apa, di mana, dan sampai kapan cuma ada di fotonya. Judul berita dan akun toko memang singkat.
        val isVague = isTeaser && !hasAmount && !hasBogo && !hasPeriod && !hasAction
        if (isVague && !isOfficial) score -= 2
        if (isVague && isOfficial && PRIZE.containsMatchIn(t) && !hasWhen && !FREE_THING.containsMatchIn(t)) score -= 1
        if (PROPERTY.containsMatchIn(t)) score -= 7
        score -= when (RECRUITING.findAll(t).take(2).count()) { 0 -> 0; 1 -> 6; else -> 9 }
        if (SOCIAL_AID.containsMatchIn(t)) score -= 4
        if (POLITICS.containsMatchIn(t)) score -= 4
        if (WINNER_OR_THANKS.containsMatchIn(t) && !hasRules) score -= 3
        // "Ada promo B1G1 tanpa aplikasi ga ya?" menyebut promonya, tetapi yang menulis justru sedang mencari.
        if (isAsking(t) && !hasAction && !hasRules && !hasPeriod) score -= 4 else if (PLEA.containsMatchIn(t) && !hasAmount) score -= 2
        if (t.endsWith("?") && t.length < 160 && !hasBogo) score -= 2
        if (REPLY_OPENING.containsMatchIn(t) && t.length < 160) score -= 3
        if (COMPLAINT.containsMatchIn(t)) score -= 3
        if (HYPOTHETICAL.containsMatchIn(t) || isFigurative) score -= 2
        // Orang yang membagikan promo juga sering bercerita; ceritanya baru mencurigakan bila tidak ada isi promonya.
        val story = STORY.findAll(t).count()
        val hasSubstance = hasAmount || hasBogo || hasPeriod
        if (story >= 2) score -= if (hasSubstance) 1 else 2
        if (story >= 4 && !hasSubstance) score -= 2
        if (t.length < 40 && !hasAmount && !hasBogo) score -= 1
        return score
    }

    /** "Raffles City" bukan undian (raffle). */
    private val GIVEAWAY = Regex("(?<![a-z])(?:give ?aways?|(?:peng)?undian|lucky ?draw|lucky ?dip|spin ?wheel|(?:di|me)?menangkan|raffles?(?! (?:city|place|hotel|hospital|institution|residence)|[a-z]))")

    fun isGiveaway(text: String): Boolean = GIVEAWAY.containsMatchIn(PlainText.unstyle(text).lowercase(Locale.ROOT))

    private val PURCHASE = Regex(
        "(?<![a-z])(?:tebus murah|(?<!tanpa )(?<!no )min(?:imal|imum|\\.)? ?(?:belanja|pembelian|pembelanjaan|transaksi|trx|order|spend)|" +
            "(?:setiap|tiap|dengan|untuk|khusus|per) (?:pembelian|pembelanjaan|belanja|transaksi)|beli \\d+[^.\\n]{0,24} (?:gratis|dapat|dapet|free))(?![a-z])"
    )
    private val FREE_WORD = Regex("(?<![a-z])(?:gratis\\w*|free|freebies?|hibah|dihibahkan|bagi[- ]bagi|cuma[- ]cuma|rp ?0|sampel|tester|tanpa bayar|traktir)(?![a-z0-9])")
    private val FREE_FEE = Regex("(?<![a-z])(?:gratis|free|bebas)\\s+(?:biaya\\s+)?(?:ongkir|ongkos kirim|shipping|delivery|pengiriman|admin|cicilan|bunga|parkir)(?![a-z])")

    /** Harus beli sesuatu dulu ("beli 1 gratis 1", "setiap pembelian", "min. belanja"). */
    fun needsPurchase(text: String): Boolean {
        val t = PlainText.unstyle(text).lowercase(Locale.ROOT)
        return BUY_ONE_GET_ONE.containsMatchIn(t) || PURCHASE.containsMatchIn(t)
    }

    /** Benar-benar gratis: ada barang atau acara yang gratis, bukan cuma gratis ongkir, dan tidak perlu beli apa-apa dulu. */
    fun isTrulyFree(text: String): Boolean =
        FREE_WORD.containsMatchIn(FREE_FEE.replace(PlainText.unstyle(text).lowercase(Locale.ROOT), " ")) && !needsPurchase(text)

    /** Baris yang memuat waktu, harga, atau syarat: keterangan yang tidak boleh hilang saat teksnya diringkas. */
    fun hasDetails(line: String): Boolean {
        val t = PlainText.unstyle(line).lowercase(Locale.ROOT)
        return PERIOD.containsMatchIn(t) || DAY_OR_HOUR.containsMatchIn(t) || BENEFIT_WITH_AMOUNT.containsMatchIn(t) || CONDITIONS.containsMatchIn(t) || BUY_ONE_GET_ONE.containsMatchIn(t)
    }

    private val ASKING = Regex(
        "(?<![a-z])(?:(?:ada|adakah) (?:promo|diskon|voucher|yang|yg|info)[^.\\n?]{0,60}(?<![a-z])(?:ga|gak|nggak|ngga|gk|kah|enggak)(?:(?: ya+| sih| kak| min| kk| guys)* *(?:\\?|$))|" +
            "(?:ada|siapa|warga) (?:yang|yg) (?:punya|tau|tahu|jual|mau|ngasih|pernah)|infokan|info(?:nya|in)? [^.\\n]{0,40}(?:do+ng[a-z]*|donk|pls|please)|" +
            "(?:spill|bagi|share|kasih|minta)(?:in)? [^.\\n]{0,40}(?:dong|donk|pls|please)|(?:mau|pengen|numpang|izin) (?:tanya|nanya)|apa a?ja ya|drop di ?sini|" +
            "(?:minta|bantu|mohon) (?:info+|rekomendasi|reco)|cari info|(?:please|pls|plis|tolong) (?:info(?:in|kan)?|spill|kasih ?tau)|" +
            "butuh (?:yang|yg) (?:bisa|punya|jual))(?![a-z])"
    )
    private val ENDS_ASKING = Regex("\\?[^\\p{L}\\p{N}]*$")
    private const val ONE_REMARK_CHARS = 200

    /** Bertanya atau meminta info ("ada promo iphone 15 gak?"), bukan membagikan promo. */
    fun isAsking(text: String): Boolean {
        val t = PlainText.unstyle(text).lowercase(Locale.ROOT).trim()
        val hasSubstance = BENEFIT_WITH_AMOUNT.containsMatchIn(t) || BUY_ONE_GET_ONE.containsMatchIn(t) || PERIOD.containsMatchIn(t)
        if (ENDS_ASKING.containsMatchIn(t) && t.length < ONE_REMARK_CHARS && !hasSubstance) return true
        return ASKING.containsMatchIn(t) && (t.length < ONE_REMARK_CHARS || !hasSubstance)
    }

    /** Balasan pendek untuk orang lain: "iya kak, kemarin aku dapat juga". */
    fun isReply(text: String): Boolean = text.length < ONE_REMARK_CHARS && REPLY_OPENING.containsMatchIn(PlainText.unstyle(text).lowercase(Locale.ROOT).trim())

    fun isRealOffer(text: String, isOfficial: Boolean): Boolean = offerScore(text, isOfficial) >= OFFER_THRESHOLD

    // Titik di dalam angka ("Rp35.000") dan setelah satu huruf ("J.CO", "s.d.") bukan akhir kalimat.
    private val SENTENCE_BREAK = Regex("[!?\\n•]+|(?<!(?<!\\p{L})\\p{L})\\.(?!\\d)")
    private val DEAL_WORD = Regex("(?<![a-z])(?:promo(?!tor|si)|diskon|disc|discount|voucher|kupon|cashback|gratis|free|sale|hemat|hadiah|giveaway|bagi[- ]?bagi)")

    /** "Promo", "diskon", "gratis", dan sejenisnya tertulis di teksnya. */
    fun namesDeal(text: String): Boolean = DEAL_WORD.containsMatchIn(PlainText.unstyle(text).lowercase(Locale.ROOT))

    /**
     * Kalimat yang paling jelas menyebut keuntungannya, untuk ditampilkan di kartu. null bila tidak ada. Dalam daftar promo,
     * baris yang [isOver] mengalah pada baris yang masih berlaku dan sama-sama menyebut angkanya.
     */
    fun offerSentence(text: String, isOver: (String) -> Boolean = { false }): String? = PlainText.withoutLinks(PlainText.unstyle(text)).replace("?", "$ASKED?").split(SENTENCE_BREAK)
        .map { it.trim().trimStart('-', '*', ' ') }
        // Deretan tagar ("#promo #gratis #bandung") bukan kalimat.
        .filter { lettersIn(it) >= 6 }
        // "Promo Natal ga ada min?" lalu "Diskon es krim sampai 31 Des": jawabannya yang berisi, bukan pertanyaannya.
        .map { it.removeSuffix(ASKED) to clarity(it) * 2 - (if (it.endsWith(ASKED)) 1 else 0) }
        .filter { it.second > 0 }
        .let { found -> found.filter { it.second >= NAMES_AMOUNT && !isOver(it.first) }.ifEmpty { found } }
        .maxByOrNull { it.second }?.first

    private const val ASKED = "\u0001"
    /** [clarity] kalimat yang menyebut potongan, harga, atau beli 1 gratis 1, dikali dua. */
    private const val NAMES_AMOUNT = 8
    private val PART_START = Regex(",\\s+(?=\\p{L})|\\s+(?=(?:dan|jadi|trus|terus|tapi) )|\\s[-–—]\\s")

    /**
     * Memendekkan [sentence] tanpa kehilangan keuntungannya: "Nemuin bakso baru di Surabaya, uratnya melimpah, dan ada promo
     * beli 1 gratis 1" yang terpotong di tengah justru membuang promonya.
     */
    fun shortBenefit(sentence: String, limit: Int): String {
        val short = PlainText.excerpt(sentence, limit)
        val whole = clarity(sentence)
        if (short.length >= sentence.length || clarity(short) >= whole) return short
        val start = PART_START.findAll(sentence).map { it.range.last + 1 }.lastOrNull { clarity(sentence.substring(it)) == whole } ?: return short
        return "…" + PlainText.excerpt(sentence.substring(start), limit - 1)
    }

    private fun clarity(sentence: String): Int {
        val lower = sentence.lowercase(Locale.ROOT)
        return (if (BUY_ONE_GET_ONE.containsMatchIn(lower)) 4 else 0) + (if (BENEFIT_WITH_AMOUNT.containsMatchIn(lower)) 4 else 0) +
            (if (FREE_THING.containsMatchIn(lower)) 2 else 0) + (if (DEAL_WORD.containsMatchIn(lower)) 1 else 0)
    }

    private val CLAUSE_BREAK = Regex("\\s*[:;!?]\\s+|\\s+[-–—|]\\s+|,\\s+")

    /**
     * "Promo Alfamart 16-31 Desember: Potongan Harga hingga Cashback" → "Potongan Harga hingga Cashback". null bila judul
     * beritanya tidak punya bagian seperti itu; judulnya sendiri sudah tampil di kartu.
     */
    fun headlineBenefit(headline: String): String? {
        val starts = CLAUSE_BREAK.findAll(headline).map { it.range.last + 1 }.toList()
        val start = starts.filter { start -> clarity(headline.substring(start).split(CLAUSE_BREAK).first()) > 0 }
            // Bagian sesudahnya ikut: "Diskon Buku, Tas hingga Alat Tulis" satu daftar yang sama.
            .maxByOrNull { start -> clarity(headline.substring(start).split(CLAUSE_BREAK).first()) }
            ?: PRICED_PART.find(headline)?.range?.first?.takeIf { it > 0 }
        return start?.let { headline.substring(it).trim() }?.takeIf { lettersIn(it) >= 10 }
    }

    /** "Promo Indomaret 23 Desember 2026 Diskon 40 Persen" → "Diskon 40 Persen". */
    private val PRICED_PART = Regex("(?<!\\p{L})(?:diskon|potongan|cashback|hemat|mulai|cuma|hanya|serba)(?!\\p{L})[^.\\n]{0,28}?$AMOUNT", RegexOption.IGNORE_CASE)

    private val GREETING = Regex(
        "^\\P{L}*(?:selamat |good )?(?:pagi|siang|sore|malam|morning|afternoon|evening|night|halo+|hai+|hi+|hello|hey+|hola|assalam\\p{L}*|permisi|guys+|gaes+|gais+)(?![a-z])[^\\n]{0,28}$"
    )
    private const val HEADLINE_CHARS = 75

    /** Judul bila postingannya cuma berisi tautan. */
    const val NO_HEADLINE = "Info Promo Threads"

    /** Judul kartu: baris pertama yang ada isinya. Sapaan ("Malam warga!") dan baris berisi emoji atau tagar saja dilewati. */
    fun headline(text: String): String {
        val lines = PlainText.withoutLinks(PlainText.unstyle(text)).lines().map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        val meaningful = lines.filter { line -> isDealLine(line) || (lettersIn(line) >= 4 && !GREETING.containsMatchIn(line.lowercase(Locale.ROOT))) }
        // "DORRR 💥" lalu "CEK KODE PROMO": baris pertama yang sangat pendek mengalah pada baris yang menyebut promonya.
        val line = meaningful.firstOrNull()?.takeIf { lettersIn(it) >= 12 || isDealLine(it) }
            ?: meaningful.firstOrNull(::isDealLine) ?: meaningful.firstOrNull() ?: lines.firstOrNull() ?: return NO_HEADLINE
        // "Daftar promo hari ini:" baru berarti bersama baris berikutnya.
        val next = if (line.endsWith(':') && line.length < HEADLINE_CHARS / 2) lines.getOrNull(lines.indexOf(line) + 1) else null
        return shortenHeadline(if (next == null) line else "$line $next")
    }

    private fun shortenHeadline(line: String): String {
        if (line.length <= HEADLINE_CHARS) return line
        val cut = line.take(HEADLINE_CHARS - 3)
        return (if (cut.lastIndexOf(' ') > HEADLINE_CHARS / 2) cut.substringBeforeLast(' ') else cut).trimEnd(' ', ',', '-', ':') + "..."
    }

    private fun isDealLine(line: String): Boolean = namesDeal(line) && lettersIn(line) >= 6

    private fun lettersIn(line: String): Int = line.split(' ')
        .filterNot { it.startsWith("#") || it.startsWith("@") || it.startsWith("http") }.sumOf { word -> word.count(Char::isLetterOrDigit) }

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

    /** "Novel ini AI-free" menjual karya buatan manusia. */
    private val WITHOUT_AI = Regex("(?<![a-z])(?:ai[- ]free|(?:no|non|not|without|tanpa|bebas|bukan)[- ]ai)(?![a-z])", RegexOption.IGNORE_CASE)
    private val GEMINI_AI = Regex("(?<![a-z])(?:google|ai|pro|flash|chatgpt|gpt|claude|prompt|nano banana|veo|foto|video|edit|langganan|model|antigravity|flow)(?![a-z])")

    /** Menyebut ChatGPT, Gemini, dan sejenisnya, bukan cuma kata "AI". */
    fun namesAiProduct(text: String): Boolean = MallHuntConstants.isAiTopicText(BARE_AI.replace(PlainText.unstyle(text).lowercase(Locale.ROOT), " "))

    /** Benar soal kecerdasan buatan, bukan menyapa akun @meta.ai, zodiak Gemini, atau kata "ai" bahasa lain. */
    fun isAboutAi(text: String): Boolean {
        if (isForeignScript(text)) return false
        val plain = WITHOUT_AI.replace(MENTION.replace(PlainText.unstyle(text), " "), " ")
        if (!MallHuntConstants.isAiTopicText(plain)) return false
        val lower = plain.lowercase(Locale.ROOT)
        if (DEVICE_SPEC.containsMatchIn(lower) && !MallHuntConstants.isAiTopicText(BARE_AI.replace(lower, " "))) return false
        if (!lower.contains("gemini")) return true
        return if (ZODIAC.containsMatchIn(lower)) false else GEMINI_AI.containsMatchIn(lower.replace("gemini", " ")) || lower.length > 200
    }
}
