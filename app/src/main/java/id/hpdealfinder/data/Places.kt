package id.hpdealfinder.data

import java.util.Locale

/** Mall dan kota yang disebut di teks postingan. Tidak pernah menebak: yang tidak tertulis dibiarkan kosong. */
object Places {
    const val UNKNOWN_MALL = "Cek Sumber"
    const val NATIONWIDE = "Indonesia"

    private class Mall(val name: String, val city: String, vararg val aliases: String)

    private val MALLS = listOf(
        Mall("Grand Indonesia", "Jakarta Pusat", "grand indonesia"),
        Mall("Plaza Indonesia", "Jakarta Pusat", "plaza indonesia"),
        Mall("Senayan City", "Jakarta Pusat", "senayan city", "sency"),
        Mall("Plaza Senayan", "Jakarta Pusat", "plaza senayan"),
        Mall("Senayan Park", "Jakarta Pusat", "senayan park"),
        Mall("fX Sudirman", "Jakarta Pusat", "fx sudirman"),
        Mall("Kota Kasablanka", "Jakarta Selatan", "kota kasablanka", "kokas", "mall kasablanka"),
        Mall("Pacific Place", "Jakarta Selatan", "pacific place"),
        Mall("Gandaria City", "Jakarta Selatan", "gandaria city", "gancit"),
        Mall("Pondok Indah Mall", "Jakarta Selatan", "pondok indah mall", "pim 1", "pim 2", "pim 3", "pim"),
        Mall("Blok M Plaza", "Jakarta Selatan", "blok m plaza", "plaza blok m"),
        Mall("ASHTA District 8", "Jakarta Selatan", "ashta"),
        Mall("Lippo Mall Kemang", "Jakarta Selatan", "lippo mall kemang"),
        Mall("Lotte Shopping Avenue", "Jakarta Selatan", "lotte shopping avenue", "lotte avenue", "lotte mall jakarta"),
        Mall("Lotte Alley", "Jakarta Selatan", "lotte alley"),
        Mall("Mal Ambasador", "Jakarta Selatan", "mal ambasador", "mall ambasador", "mall ambassador"),
        Mall("AEON Mall Tanjung Barat", "Jakarta Selatan", "aeon mall tanjung barat", "aeon tanjung barat"),
        Mall("Mall Kelapa Gading", "Jakarta Utara", "mall kelapa gading", "mal kelapa gading", "mkg"),
        Mall("Mall of Indonesia", "Jakarta Utara", "mall of indonesia"),
        Mall("PIK Avenue", "Jakarta Utara", "pik avenue"),
        Mall("Emporium Pluit Mall", "Jakarta Utara", "emporium pluit"),
        Mall("Pluit Village", "Jakarta Utara", "pluit village"),
        Mall("Central Park Mall", "Jakarta Barat", "central park"),
        Mall("Neo Soho Mall", "Jakarta Barat", "neo soho"),
        Mall("Mall Taman Anggrek", "Jakarta Barat", "taman anggrek"),
        Mall("Mal Ciputra Jakarta", "Jakarta Barat", "mal ciputra jakarta", "mall ciputra jakarta", "citraland grogol"),
        Mall("Lippo Mall Puri", "Jakarta Barat", "lippo mall puri"),
        Mall("Puri Indah Mall", "Jakarta Barat", "puri indah mall"),
        Mall("Cibubur Junction", "Jakarta Timur", "cibubur junction"),
        Mall("AEON Mall Jakarta Garden City", "Jakarta Timur", "aeon mall jakarta garden city", "aeon jgc"),
        Mall("AEON Mall BSD City", "Tangerang & BSD", "aeon mall bsd", "aeon bsd"),
        Mall("The Breeze BSD", "Tangerang & BSD", "the breeze"),
        Mall("Summarecon Mall Serpong", "Tangerang & BSD", "summarecon mall serpong"),
        Mall("Living World Alam Sutera", "Tangerang & BSD", "living world alam sutera"),
        Mall("Bintaro Jaya Xchange", "Tangerang & BSD", "bintaro jaya xchange", "bintaro xchange"),
        Mall("Supermal Karawaci", "Tangerang & BSD", "supermal karawaci"),
        Mall("Tangcity Mall", "Tangerang & BSD", "tangcity"),
        Mall("Summarecon Mall Bekasi", "Bekasi", "summarecon mall bekasi", "smb bekasi"),
        Mall("Grand Metropolitan", "Bekasi", "grand metropolitan"),
        Mall("Pakuwon Mall Bekasi", "Bekasi", "pakuwon mall bekasi"),
        Mall("Trans Studio Cibubur", "Depok", "trans studio cibubur", "trans park cibubur"),
        Mall("Margo City", "Depok", "margo city"),
        Mall("Pesona Square", "Depok", "pesona square"),
        Mall("Botani Square", "Bogor", "botani square"),
        Mall("AEON Mall Sentul City", "Bogor", "aeon mall sentul", "aeon sentul"),
        Mall("Paris Van Java", "Bandung", "paris van java", "pvj"),
        Mall("23 Paskal Shopping Center", "Bandung", "23 paskal", "paskal 23"),
        Mall("Trans Studio Mall Bandung", "Bandung", "trans studio mall bandung", "tsm bandung"),
        Mall("Cihampelas Walk", "Bandung", "cihampelas walk", "ciwalk"),
        Mall("Summarecon Mall Bandung", "Bandung", "summarecon mall bandung"),
        Mall("Metro Indah Mall", "Bandung", "metro indah mall"),
        Mall("Festival Citylink", "Bandung", "festival citylink", "festival citilink"),
        Mall("Tunjungan Plaza", "Surabaya", "tunjungan plaza"),
        Mall("Pakuwon Mall Surabaya", "Surabaya", "pakuwon mall surabaya"),
        Mall("Galaxy Mall", "Surabaya", "galaxy mall"),
        Mall("Ciputra World Surabaya", "Surabaya", "ciputra world surabaya"),
        Mall("Royal Plaza Surabaya", "Surabaya", "royal plaza"),
        Mall("Plaza Surabaya", "Surabaya", "plaza surabaya"),
        Mall("Grand City Surabaya", "Surabaya", "grand city surabaya"),
        Mall("Malang Town Square", "Malang", "malang town square", "matos"),
        Mall("Mall Olympic Garden", "Malang", "olympic garden"),
        Mall("Pakuwon Mall Jogja", "Yogyakarta", "pakuwon mall jogja", "hartono mall"),
        Mall("Plaza Ambarrukmo", "Yogyakarta", "ambarrukmo plaza", "plaza ambarrukmo", "amplaz"),
        Mall("Jogja City Mall", "Yogyakarta", "jogja city mall"),
        Mall("Solo Paragon", "Solo", "solo paragon"),
        Mall("The Park Mall Solo", "Solo", "the park solo", "the park mall solo"),
        Mall("Paragon City Mall", "Semarang", "paragon mall semarang", "paragon city mall"),
        Mall("Queen City Mall", "Semarang", "queen city"),
        Mall("DP Mall", "Semarang", "dp mall"),
        Mall("Delipark Mall", "Medan", "delipark", "deli park"),
        Mall("Sun Plaza", "Medan", "sun plaza"),
        Mall("Centre Point Mall", "Medan", "centre point medan", "centre point mall"),
        Mall("Beachwalk Shopping Center", "Bali", "beachwalk"),
        Mall("Living World Denpasar", "Bali", "living world denpasar"),
        Mall("ICON Bali", "Bali", "icon bali", "icon mall bali"),
        Mall("Trans Studio Mall Bali", "Bali", "trans studio mall bali", "tsm bali"),
        Mall("Nipah Park", "Makassar", "nipah park", "nipah mall"),
        Mall("Trans Studio Mall Makassar", "Makassar", "trans studio mall makassar", "tsm makassar"),
        Mall("Mall Panakkukang", "Makassar", "panakkukang"),
        Mall("Palembang Icon", "Palembang", "palembang icon"),
        Mall("Grand Batam Mall", "Batam", "grand batam")
    )

    /** Sebutan di teks → nama kota di aplikasi. Yang lebih khusus ditulis dulu. */
    private val CITIES = listOf(
        "jakarta selatan" to "Jakarta Selatan", "jaksel" to "Jakarta Selatan", "tebet" to "Jakarta Selatan", "kemang" to "Jakarta Selatan",
        "blok m" to "Jakarta Selatan", "jakarta pusat" to "Jakarta Pusat", "jakpus" to "Jakarta Pusat", "senayan" to "Jakarta Pusat",
        "jakarta barat" to "Jakarta Barat", "jakbar" to "Jakarta Barat", "jakarta utara" to "Jakarta Utara", "jakut" to "Jakarta Utara",
        "kelapa gading" to "Jakarta Utara", "jakarta timur" to "Jakarta Timur", "jaktim" to "Jakarta Timur",
        "tmii" to "Jakarta Timur", "taman mini" to "Jakarta Timur", "ancol" to "Jakarta Utara", "dufan" to "Jakarta Utara",
        "pantai indah kapuk" to "Jakarta Utara", "pik 2" to "Jakarta Utara", "gbk" to "Jakarta Pusat", "gelora bung karno" to "Jakarta Pusat",
        "kemayoran" to "Jakarta Pusat", "jiexpo" to "Jakarta Pusat", "menteng" to "Jakarta Pusat", "cikini" to "Jakarta Pusat",
        "sarinah" to "Jakarta Pusat", "medan merdeka" to "Jakarta Pusat", "monas" to "Jakarta Pusat", "scbd" to "Jakarta Selatan", "ragunan" to "Jakarta Selatan", "kota tua" to "Jakarta Barat",
        "jakarta" to "Jakarta", "jkt" to "Jakarta",
        "bsd" to "Tangerang & BSD", "serpong" to "Tangerang & BSD", "bintaro" to "Tangerang & BSD", "tangsel" to "Tangerang & BSD",
        "alam sutera" to "Tangerang & BSD", "karawaci" to "Tangerang & BSD", "tangerang" to "Tangerang & BSD",
        "bekasi" to "Bekasi", "cikarang" to "Bekasi", "depok" to "Depok", "cibubur" to "Depok", "bogor" to "Bogor", "sentul" to "Bogor",
        "bandung" to "Bandung", "cimahi" to "Bandung", "dago" to "Bandung", "braga" to "Bandung", "surabaya" to "Surabaya", "sidoarjo" to "Surabaya",
        "semarang" to "Semarang", "yogyakarta" to "Yogyakarta", "jogjakarta" to "Yogyakarta", "jogja" to "Yogyakarta", "sleman" to "Yogyakarta",
        "malioboro" to "Yogyakarta",
        "medan" to "Medan", "bali" to "Bali", "denpasar" to "Bali", "canggu" to "Bali", "seminyak" to "Bali", "ubud" to "Bali", "makassar" to "Makassar", "palembang" to "Palembang",
        "batam" to "Batam", "malang" to "Malang", "solo" to "Solo", "surakarta" to "Solo", "balikpapan" to "Balikpapan",
        "samarinda" to "Samarinda", "banjarmasin" to "Banjarmasin", "pontianak" to "Pontianak", "pekanbaru" to "Pekanbaru",
        "padang" to "Padang", "lampung" to "Lampung", "manado" to "Manado", "cirebon" to "Cirebon", "kendari" to "Kendari",
        "purwokerto" to "Purwokerto", "jember" to "Jember", "kediri" to "Kediri", "jambi" to "Jambi",
        "cipete" to "Jakarta Selatan", "cilandak" to "Jakarta Selatan", "fatmawati" to "Jakarta Selatan", "senopati" to "Jakarta Selatan",
        "pondok indah" to "Jakarta Selatan", "gandaria" to "Jakarta Selatan", "lebak bulus" to "Jakarta Selatan", "pasar minggu" to "Jakarta Selatan",
        "pejaten" to "Jakarta Selatan", "kalibata" to "Jakarta Selatan", "kebayoran" to "Jakarta Selatan",
        "bundaran hi" to "Jakarta Pusat", "lapangan banteng" to "Jakarta Pusat", "tanah abang" to "Jakarta Pusat", "cempaka putih" to "Jakarta Pusat",
        "kebon jeruk" to "Jakarta Barat", "kalideres" to "Jakarta Barat", "cengkareng" to "Jakarta Barat", "meruya" to "Jakarta Barat",
        "tanjung duren" to "Jakarta Barat", "glodok" to "Jakarta Barat", "daan mogot" to "Jakarta Barat",
        "pluit" to "Jakarta Utara", "sunter" to "Jakarta Utara", "muara karang" to "Jakarta Utara",
        "rawamangun" to "Jakarta Timur", "duren sawit" to "Jakarta Timur", "cakung" to "Jakarta Timur", "kramat jati" to "Jakarta Timur",
        "ciputat" to "Tangerang & BSD", "pamulang" to "Tangerang & BSD", "cinere" to "Depok", "margonda" to "Depok",
        "lembang" to "Bandung", "buah batu" to "Bandung", "cihampelas" to "Bandung", "gubeng" to "Surabaya",
        "prambanan" to "Yogyakarta", "bantul" to "Yogyakarta", "jimbaran" to "Bali", "nusa dua" to "Bali", "sanur" to "Bali",
        "garut" to "Garut", "tasikmalaya" to "Tasikmalaya", "sukabumi" to "Sukabumi", "karawang" to "Karawang", "purwakarta" to "Purwakarta",
        "cianjur" to "Cianjur", "salatiga" to "Salatiga", "pekalongan" to "Pekalongan", "magelang" to "Magelang", "tegal" to "Tegal", "kudus" to "Kudus",
        "klaten" to "Klaten", "madiun" to "Madiun", "mojokerto" to "Mojokerto", "gresik" to "Gresik", "lamongan" to "Lamongan", "banyuwangi" to "Banyuwangi",
        "tulungagung" to "Tulungagung", "blitar" to "Blitar", "probolinggo" to "Probolinggo", "lombok" to "Lombok", "mataram" to "Lombok",
        "kupang" to "Kupang", "jayapura" to "Jayapura", "banda aceh" to "Banda Aceh", "bengkulu" to "Bengkulu", "gorontalo" to "Gorontalo", "cilegon" to "Cilegon"
    )

    /**
     * Juga kata biasa atau nama masakan ("nasib malang", "solo leveling", "nasi padang", "medan perang", "soto lamongan",
     * "malam kudus"): baru dihitung kota bila konteksnya tempat.
     */
    private val AMBIGUOUS = setOf(
        "malang", "solo", "padang", "medan", "braga", "garut", "cianjur", "tegal", "kudus", "madiun", "gresik", "lamongan", "banyuwangi", "blitar", "lombok"
    )
    private const val PLACE_CUE =
        "(?:di|ke|dari|area|kota|cabang|gerai|outlet|store|toko|mall|mal|plaza|hotel|daerah|sekitar|se|warga+|khusus|wilayah|domisili|anak|orang|asli|hypermart|promo|event|kol)"

    /** "Nasi padang", "nasib malang", "main solo": bukan tempat walau berada di akhir kalimat. */
    private const val NOT_A_PLACE_AFTER =
        "(?<!(?:nasi|nasib|masakan|makan|sate|rendang|bumbu|kari|soto|pecel|lele|dodol|tahu|bubur|rujak|ayam|bebek|malam|roh|" +
            "main|debut|album|penyanyi|artis|mode|rank|player|traveling|travelling|vs|lawan) )"

    /** "Di Medan Merdeka Barat" ada di Jakarta. */
    private const val NOT_A_PLACE_BEFORE = "(?![a-z]|\\s+(?:merdeka|perang|magnet))"

    private class City(val name: String, val pattern: Regex)

    private val CITY_PATTERNS = CITIES.map { (alias, name) ->
        val pattern = if (alias in AMBIGUOUS) {
            "(?<![a-z])$PLACE_CUE\\s+$alias$NOT_A_PLACE_BEFORE|(?:^|[\\n,/(📍&-])\\s*$alias(?![a-z ])|(?<![a-z])$NOT_A_PLACE_AFTER$alias\\s*(?:,|/|📍|$)"
        } else {
            "(?<![a-z])$alias(?![a-z])"
        }
        City(name, Regex(pattern))
    }

    private val MALL_PATTERNS = MALLS.flatMap { mall -> mall.aliases.map { alias -> mall to Regex("(?<![a-z0-9])${Regex.escape(alias)}(?![a-z0-9])") } }

    private const val WORD = "[A-Z0-9][A-Za-z0-9&'’.]*"
    private const val KIND = "(?:Mall|MALL|Mal|MAL|Plaza|PLAZA|Square|SQUARE|Citywalk|CITYWALK|Supermal|Supermall)"
    private val NAME_BEFORE = Regex("((?:$WORD[ ]+){1,3})($KIND)(?![A-Za-z])")
    private val NAME_AFTER = Regex("(?<![A-Za-z])((?:Mall|MALL|Mal|MAL|Plaza|PLAZA|Supermal|Supermall)(?:[ ]+$WORD){1,3})")
    private val NOT_A_NAME = setOf(
        "di", "ke", "dari", "ada", "lagi", "yuk", "ayo", "run", "buruan", "gas", "gass", "gasss", "sekarang", "khusus", "promo", "diskon", "event",
        "opening", "grand", "semua", "seluruh", "setiap", "tiap", "area", "dalam", "satu", "atau", "dan", "the", "at", "in", "to", "of", "all",
        "warga", "guys", "gaes", "guyss", "info", "hari", "ini", "juga", "yang", "dekat", "cari", "mau", "aku", "gratis", "free", "sale", "cabang",
        "store", "outlet", "toko", "booth", "lantai", "lt", "jangan", "lupa", "banyak", "masih", "sampai", "mulai"
    )

    /** "Semua gerai kecuali Ancol dan bandara": yang dikecualikan justru bukan tempatnya. */
    private val EXCEPT = Regex("(?<![a-z])(?:kecuali|tidak berlaku|tdk berlaku|(?:dengan )?pengecualian)(?![a-z])[^.;!?\\n]{0,160}", RegexOption.IGNORE_CASE)

    /** "Berlaku di Jawa, Bali & Lombok" berarti hampir di mana saja, bukan khusus Bali. */
    private val REGION = Regex("(?<![a-z])jawa(?:\\s*(?:,|-|–|&|/|dan)?\\s*(?:bali|madura|sumatera|sumatra|lombok|batam|kalimantan|sulawesi)(?![a-z]))+", RegexOption.IGNORE_CASE)

    /** Nama mall dan kota, atau ([UNKNOWN_MALL], [NATIONWIDE]) bila tidak disebut. */
    fun mallAndCity(text: String): Pair<String, String> {
        val plain = REGION.replace(EXCEPT.replace(PlainText.unstyle(text), " "), " ")
        val lower = plain.lowercase(Locale.ROOT)
        MALL_PATTERNS.firstOrNull { (_, pattern) -> pattern.containsMatchIn(lower) }?.let { (mall, _) -> return mall.name to mall.city }
        return (unknownMallIn(plain) ?: UNKNOWN_MALL) to (cityIn(plain) ?: NATIONWIDE)
    }

    /** Semua kota yang disebut, langsung atau lewat nama mall-nya. */
    fun citiesIn(text: String): Set<String> {
        val lower = PlainText.unstyle(text).lowercase(Locale.ROOT)
        val direct = CITY_PATTERNS.filter { it.pattern.containsMatchIn(lower) }.map { it.name }
        val throughMall = MALL_PATTERNS.filter { (_, pattern) -> pattern.containsMatchIn(lower) }.map { (mall, _) -> mall.city }
        return (direct + throughMall).toSet()
    }

    private val ORIGIN = Regex("(?<![a-z])(?:dari|asal|khas) $")

    /** Kota yang disebut paling awal. null bila tidak ada, atau bila lebih dari dua kota (promo nasional). */
    fun cityIn(text: String): String? {
        val lower = PlainText.unstyle(text).lowercase(Locale.ROOT)
        val mentioned = CITY_PATTERNS.mapNotNull { city -> city.pattern.find(lower)?.let { it.range.first to city.name } }
        // "Toko kue dari Bandung buka cabang di Tebet": asalnya bukan tempat promonya.
        val found = mentioned.filterNot { (start, _) -> ORIGIN.containsMatchIn(lower.substring(maxOf(0, start - 8), start)) }.ifEmpty { mentioned }
        val areas = found.map { it.second.substringBefore(' ') }.distinct()
        if (areas.isEmpty() || areas.size > 2) return null
        // "Jakarta Selatan" dan "Jakarta" ada di tempat yang sama; ambil yang lebih khusus.
        return found.sortedWith(compareBy({ it.first }, { -it.second.length })).first().second
    }

    /** "bandung", "blok m", "pim": nama kota atau mall, bukan nama barang. */
    fun isPlaceName(phrase: String): Boolean = cityIn(phrase) != null || MALL_PATTERNS.any { (_, pattern) -> pattern.matches(phrase.lowercase(Locale.ROOT)) }

    /** Cocok dengan kota pilihan pengguna? Promo nasional dan "Jakarta" tanpa keterangan wilayah ikut tampil. */
    fun matchesFilter(city: String, mall: String, filter: String): Boolean {
        if (filter.isBlank() || filter == "Semua Kota") return true
        val place = city.lowercase(Locale.ROOT)
        if (place.isBlank() || listOf("indonesia", "nasional", "semua cabang").any { it in place }) return true
        val wanted = filter.lowercase(Locale.ROOT)
        val location = "$place ${mall.lowercase(Locale.ROOT)}"
        return when (filter) {
            "Tangerang & BSD" -> listOf("tangerang", "bsd", "serpong", "bintaro").any { it in location }
            "Yogyakarta" -> "yogyakarta" in location || "jogja" in location
            else -> wanted in location || (place == "jakarta" && wanted.startsWith("jakarta"))
        }
    }

    /** true bila [city] (jawaban AI) memang disebut di [text], termasuk lewat singkatannya. */
    fun isCityMentioned(city: String, text: String): Boolean {
        val lower = PlainText.unstyle(text).lowercase(Locale.ROOT)
        val wanted = city.lowercase(Locale.ROOT).trim()
        if (wanted.length < 3) return false
        return CITY_PATTERNS.any { it.name.equals(city.trim(), ignoreCase = true) && it.pattern.containsMatchIn(lower) } ||
            Regex("(?<![a-z])${Regex.escape(wanted)}(?![a-z])").containsMatchIn(lower)
    }

    /** Mall di luar daftar, hanya bila namanya ditulis dengan huruf besar ("Lippo Plaza Jember", "ICON MALL BALI"). */
    private fun unknownMallIn(text: String): String? {
        val before = NAME_BEFORE.findAll(text).firstNotNullOfOrNull { match ->
            val name = match.groupValues[1].trim().split(Regex("\\s+")).takeLastWhile { it.lowercase(Locale.ROOT) !in NOT_A_NAME }
            if (name.isEmpty() || name.all { word -> word.none(Char::isLetter) }) null else (name + match.groupValues[2]).joinToString(" ")
        }
        val name = before ?: NAME_AFTER.findAll(text).firstNotNullOfOrNull { match ->
            val words = match.groupValues[1].trim().split(Regex("\\s+"))
            val tail = words.drop(1).takeWhile { it.lowercase(Locale.ROOT) !in NOT_A_NAME }
            if (tail.isEmpty() || tail.all { word -> word.none(Char::isLetter) }) null else (words.take(1) + tail).joinToString(" ")
        } ?: return null
        val clean = name.trim('.', ',', '\'', '’', ' ')
        return if (clean.any { it.isLowerCase() }) clean else clean.split(' ').joinToString(" ") { it.lowercase(Locale.ROOT).replaceFirstChar(Char::uppercase) }
    }
}
