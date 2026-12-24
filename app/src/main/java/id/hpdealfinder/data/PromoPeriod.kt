package id.hpdealfinder.data

import id.hpdealfinder.data.local.PromoItem
import java.util.Calendar
import java.util.Locale

/**
 * Masa berlaku promo menurut teksnya, dibaca dari sudut pandang TANGGAL POSTINGAN, bukan hari ini.
 * "Terakhir besok" di postingan 16 Desember berarti 17 Desember, walau dibaca tanggal 22.
 *
 * Tanggal yang tertulis dibaca [PromoDateParser]; di sini ditambahkan yang tidak ia tangani: kata waktu relatif
 * (hari ini, besok, akhir pekan, akhir bulan), tanggal mulai, dan tanggal lampau yang bukan masa berlaku.
 */
object PromoPeriod {

    data class Period(val startIso: String?, val endIso: String?)

    internal const val END =
        "(?:s/d|s\\.d\\.?|sd|sampai(?:\\s+dengan)?|hingga|until|till|berakhir|terakhir|deadline|" +
            "batas(?:\\s*(?:nya|waktu(?:nya)?|akhir(?:nya)?))?|ends?|tutup)"
    internal const val START = "(?:(?:di)?mulai(?:\\s+(?:dari|pada))?|(?:di)?buka(?:\\s+pada)?|sejak|start(?:s|ing|ed)?|from|per|dari)"
    private const val DAY_NAME = "(?:senin|selasa|rabu|kamis|jum'?at|sabtu|minggu|ahad)"
    private const val NEAR = "hari\\s+ini|malam\\s+ini|nanti\\s+malam|today|tonight|besok|tomorrow"
    private const val THIS_PERIOD = "akhir\\s+pekan\\s+ini|weekend\\s+ini|(?:minggu|pekan)\\s+ini|bulan\\s+ini"
    private const val WHEN =
        "($NEAR|lusa|akhir\\s+pekan(?:\\s+ini)?|weekend(?:\\s+ini)?|(?:minggu|pekan)\\s+(?:ini|depan)|" +
            "akhir\\s+bulan(?:\\s+ini)?|bulan\\s+ini|akhir\\s+tahun(?:\\s+ini)?|(?:hari\\s+)?$DAY_NAME(?:\\s+(?:ini|besok|depan))?)"
    private const val DEAL =
        "(?:khusus|spesial|special|hanya|cuma|only|berlaku|promo|diskon|discount|disc|gratis|free|flash\\s*sale|sale|" +
            "cashback|voucher|potongan)"

    private val MONTH_NAMES = listOf(
        "januari", "februari", "maret", "april", "mei", "juni",
        "juli", "agustus", "september", "oktober", "november", "desember"
    )
    private val MONTH = MONTH_NAMES.joinToString("|", "(", ")")
    private const val DATE = "(?:20\\d{2}-\\d{1,2}-\\d{1,2}|\\d{1,2}[/.-]\\d{1,2}(?:[/.-]\\d{2,4})?|\\d{1,2}\\s+[a-z]{3,9}(?:\\s+20\\d{2})?)"

    /** "mulai 20 Desember": tanggal mulai, jangan terbaca sebagai tanggal berakhir. "Dari tgl 25-27 Desember" bukan tanggal 25 bulan 27. */
    private val START_DATE = Regex(
        "(?<![a-z])$START\\s*:?\\s*(?:hari\\s+)?(?:$DAY_NAME\\s*,?\\s*)?(?:tgl\\.?|tanggal)?\\s*($DATE)" +
            "(?!\\d|\\s*(?:-|–|—)\\s*\\d|\\s+(?:jan|feb|mar|apr|mei|may|jun|jul|agu|aug|sep|okt|oct|nov|des|dec))"
    )
    /** "Jam buka: 1-7 Des 15.00-24.00" adalah jadwal toko, bukan akhir promonya. */
    private val OPENING_HOURS = Regex("(?<![a-z])jam\\s+(?:buka|operasional)(?:nya)?\\s*:?\\s*\\d{1,2}\\s*(?:-|–|—)\\s*\\d{1,2}\\s+[a-z]{3,9}(?:\\s+20\\d{2})?")
    private val START_WHEN = Regex("(?<![a-z])$START\\s*:?\\s*$WHEN(?![a-z])")

    /** "20/12 - 31/12" tanpa tahun: tanggal kedua adalah akhir. */
    private val NUMERIC_RANGE = Regex("(?<![\\d/])(\\d{1,2})/(\\d{1,2})\\s*(?:-|–|—|s/d|sd|sampai|hingga)\\s*(\\d{1,2})/(\\d{1,2})(?![/\\d])")
    private val DAY_RANGE = Regex("(?<!\\d)(\\d{1,2})\\s*(?:-|–|—|s/d|sd|sampai|hingga)\\s*(\\d{1,2})\\s+([a-z]{3,9})(?:\\s+(20\\d{2}))?")
    private val DATE_RANGE = Regex("($DATE)\\s*(?:-|–|—|s/d|sd|sampai|hingga)\\s*($DATE)")
    private const val WORD_DATE =
        "\\d{1,2}\\s+(?:jan|feb|mar|apr|mei|may|jun|jul|agu|ags|agt|aug|sep|okt|oct|nov|des|dec)[a-z]*(?:\\s+20\\d{2})?"

    /** "24-25 Desember 2026 dan 3 Januari 2027": tanggal 3 berlaku lagi, jadi belum habis tanggal 25. */
    private val DATE_LIST = Regex(
        "$WORD_DATE(?:(?:\\s*(?:,|&|dan|serta))+\\s*(?:(?:pada|tanggal|tgl\\.?|$DAY_NAME)[\\s,]*)*(?:\\d{1,2}\\s*(?:-|–|—)\\s*)?$WORD_DATE)+"
    )
    private val ONE_WORD_DATE = Regex(WORD_DATE)
    private val END_WITH_DATE = Regex("(?<![a-z])$END\\s*:?\\s*(?:hari\\s+)?(?:$DAY_NAME\\s*,?\\s*)?(?:pada|tgl\\.?|tanggal)?\\s*\\d{1,4}(?:[/.-]\\d|\\s+[a-z]{3,9})")

    private val END_WHEN = Regex("(?<![a-z])$END\\s*:?\\s*(?:di\\s+|pada\\s+)?$WHEN(?![a-z])")
    private val WHEN_IS_LAST = Regex("(?<![a-z])$WHEN\\s+(?:adalah\\s+|jadi\\s+)?(?:hari\\s+)?terakhir(?![a-z])")
    private val LAST_DAY = Regex("(?:(\\d+|beberapa|sepuluh|tujuh|tiga|dua)\\s+)?hari\\s+terakhir(?![a-z])|(?<![a-z])last\\s+day(?![a-z])")
    private val DAYS_LEFT = listOf(
        Regex("(?<![a-z])(?:tinggal|sisa|kurang)\\s+(\\d{1,2})\\s+hari(?![a-z])"),
        Regex("(?<!\\d)(\\d{1,2})\\s+hari\\s+lagi\\s+(?:berakhir|habis|selesai|tutup|hangus)"),
        Regex("(?<![a-z])(?:berakhir|habis|tutup|selesai|hangus)\\s+(?:dalam\\s+)?(\\d{1,2})\\s+hari(?![a-z])")
    )
    private val COUNTDOWN_TO_START = Regex("(?<![a-z])(?:menuju|opening|launching|dibuka|buka|mulai|dimulai|rilis)(?![a-z])")
    private val END_OF_MONTH = Regex(
        "(?<![a-z])(?:sepanjang|selama|sampai(?:\\s+akhir)?|hingga(?:\\s+akhir)?|s/d(?:\\s+akhir)?|akhir|promo|khusus|spesial)" +
            "\\s+(?:bulan\\s+)?$MONTH(?:\\s+(20\\d{2}))?(?![a-z])"
    )

    private val DEAL_THEN_WHEN = Regex("(?<![a-z])$DEAL(?![a-z])([^\\n]{0,30}?)(?<![a-z])($NEAR|$THIS_PERIOD)(?![a-z])")
    private val WHEN_THEN_DEAL = Regex("(?<![a-z])($NEAR|$THIS_PERIOD)\\s+(?:lagi\\s+)?(?:ada\\s+)?$DEAL(?![a-z])(?!\\s+(?:di)?mulai)")
    private val WHEN_ONLY = Regex("(?<![a-z])($NEAR|$THIS_PERIOD)\\s+(?:aja|saja|doang|only)(?![a-z])")
    private val OTHER_CUE = Regex("(?<![a-z])(?:$START|$END|setiap|tiap)(?![a-z])")
    private val ENDS_WITH_START = Regex("(?<![a-z])$START\\s*$")
    private val RECURRING = Regex("(?<![a-z])(?:setiap|tiap|every|everyday)(?:\\s+(?:hari|day|week|weekend|pekan|bulan|month|$DAY_NAME))?(?![a-z])")
    private val CLAUSE_BREAK = Regex("[.!?;•|\\n]+")

    fun endDateIso(text: String?, postedAtMillis: Long): String? = read(text, postedAtMillis).endIso

    /**
     * Urutan kepercayaan: tanggal akhir yang tertulis jelas ("s/d 31 Des", "20-27 Des"), lalu akhir relatif
     * ("sampai besok"), lalu tanggal tunggal tanpa keterangan, terakhir promo yang harinya disebut ("promo hari ini").
     */
    fun read(text: String?, postedAtMillis: Long): Period {
        if (text.isNullOrBlank()) return Period(null, null)
        val lower = PlainText.unstyle(text).lowercase(Locale.ROOT)
            .replace(Regex("(?<![a-z])(?:sampe|smpe|smp)(?![a-z])"), "sampai")
            .replace(OPENING_HOURS, " ")
        val posted = Day.of(postedAtMillis) ?: return Period(null, null)

        val withoutStart = START_DATE.replace(lower, " ")
        val normalized = NUMERIC_RANGE.replace(withoutStart) { m -> " s/d ${m.groupValues[3]}/${m.groupValues[4]} " }
        val written = PromoDateParser.extractEndDateIso(normalized, postedAtMillis)
        val hasClearEnd = END_WITH_DATE.containsMatchIn(normalized) || DAY_RANGE.containsMatchIn(normalized) ||
            DATE_RANGE.containsMatchIn(normalized)

        val clauses = lower.split(CLAUSE_BREAK).map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }
        val end = if (written != null && hasClearEnd) {
            lastInSameList(written, normalized, postedAtMillis)
        } else {
            relativeEnd(clauses, posted)
                // Tanggal sebelum postingan dibuat tanpa kata "sampai" adalah cerita masa lalu, bukan masa berlaku.
                ?: written?.takeIf { it >= posted.iso }
                ?: dayOfOffer(clauses, lower, posted)
        }
        val start = startIso(lower, postedAtMillis, posted)?.takeIf { end == null || it <= end }
        return Period(start, end)
    }

    /** Sudah tidak bisa diklaim: habis, dinyatakan berakhir, atau tanggal berakhirnya lewat. */
    fun hasEnded(item: PromoItem, todayWibIso: String): Boolean =
        item.statusStok == StockStatus.HABIS ||
            item.validityStatus == PromoValidityStatus.KEDALUWARSA ||
            isBeforeToday(item.tanggalBerakhir, todayWibIso)

    /** Kedua tanggal "yyyy-MM-dd" cukup dibandingkan sebagai teks: jauh lebih murah daripada mengurai tanggal per kartu. */
    private fun isBeforeToday(iso: String, todayWibIso: String): Boolean =
        iso.length == 10 && iso[4] == '-' && iso[0].isDigit() && iso < todayWibIso

    // ---------------------------------------------------------------- bagian-bagian pembacaan

    private fun lastInSameList(endIso: String, text: String, postedAtMillis: Long): String = DATE_LIST.findAll(text)
        .map { list -> ONE_WORD_DATE.findAll(list.value).mapNotNull { PromoDateParser.normalizeToIso(it.value, postedAtMillis) }.toList() }
        .filter { endIso in it }.mapNotNull { it.maxOrNull() }.maxOrNull() ?: endIso

    private fun relativeEnd(clauses: List<String>, posted: Day): String? {
        val found = mutableListOf<Day>()
        for (clause in clauses) {
            END_WHEN.findAll(clause).forEach { m -> posted.resolve(m.groupValues[1])?.let(found::add) }
            WHEN_IS_LAST.findAll(clause).forEach { m -> posted.resolve(m.groupValues[1])?.let(found::add) }
            if (LAST_DAY.findAll(clause).any { it.groupValues[1].isEmpty() } && found.isEmpty()) found.add(posted)
            if (!COUNTDOWN_TO_START.containsMatchIn(clause)) {
                DAYS_LEFT.forEach { pattern ->
                    pattern.findAll(clause).forEach { m -> found.add(posted.plusDays(m.groupValues[1].toInt())) }
                }
            }
            END_OF_MONTH.findAll(clause).forEach { m ->
                posted.endOfNamedMonth(MONTH_NAMES.indexOf(m.groupValues[1]), m.groupValues[2].toIntOrNull())?.let(found::add)
            }
        }
        return found.maxByOrNull { it.startMillis }?.iso
    }

    private fun dayOfOffer(clauses: List<String>, lower: String, posted: Day): String? {
        // "Tiap Jumat gratis": berulang, jadi tidak berakhir hari ini.
        if (RECURRING.containsMatchIn(lower)) return null
        val found = mutableListOf<Day>()
        for (clause in clauses) {
            DEAL_THEN_WHEN.findAll(clause).forEach { m ->
                val between = m.groupValues[1]
                val farApart = ',' in between && "besok" in m.groupValues[2]
                if (!farApart && !OTHER_CUE.containsMatchIn(between)) posted.resolve(m.groupValues[2])?.let(found::add)
            }
            (WHEN_THEN_DEAL.findAll(clause) + WHEN_ONLY.findAll(clause)).forEach { m ->
                if (!ENDS_WITH_START.containsMatchIn(clause.substring(0, m.range.first))) {
                    posted.resolve(m.groupValues[1])?.let(found::add)
                }
            }
        }
        return found.maxByOrNull { it.startMillis }?.iso
    }

    private fun startIso(lower: String, postedAtMillis: Long, posted: Day): String? {
        DATE_RANGE.find(lower)?.let { m ->
            PromoDateParser.normalizeToIso(m.groupValues[1], postedAtMillis)?.let { return it }
        }
        DAY_RANGE.find(lower)?.let { m ->
            val (first, last, month, year) = m.destructured
            if (first.toInt() <= last.toInt()) {
                PromoDateParser.normalizeToIso("$first $month $year".trim(), postedAtMillis)?.let { return it }
            }
        }
        START_DATE.find(lower)?.let { m ->
            PromoDateParser.normalizeToIso(m.groupValues[1], postedAtMillis)?.let { return it }
        }
        return START_WHEN.find(lower)?.let { posted.resolve(it.groupValues[1])?.iso }
    }

    /** Satu hari kalender WIB (UTC+7, tanpa jam musim panas, jadi cukup ditambah kelipatan 24 jam). */
    internal class Day(val startMillis: Long) {
        val iso: String get() = MallHuntConstants.currentWibDateIso(startMillis)
        val dayOfWeek: Int get() = calendar().get(Calendar.DAY_OF_WEEK)

        private fun calendar(): Calendar =
            Calendar.getInstance(MallHuntConstants.WIB_TIME_ZONE, Locale.US).apply { timeInMillis = startMillis }

        fun plusDays(days: Int) = Day(startMillis + days * MallHuntConstants.MILLIS_PER_DAY)

        /** Hari [dayOfWeek] terdekat, termasuk hari ini. */
        fun nextOrSame(dayOfWeek: Int): Day = plusDays((dayOfWeek - this.dayOfWeek + 7) % 7)

        fun endOfMonth(): Day {
            val cal = calendar()
            return plusDays(cal.getActualMaximum(Calendar.DAY_OF_MONTH) - cal.get(Calendar.DAY_OF_MONTH))
        }

        fun endOfNamedMonth(monthIndex: Int, year: Int?): Day? {
            if (monthIndex < 0) return null
            val cal = calendar()
            val currentMonth = cal.get(Calendar.MONTH)
            // "Promo Januari" yang ditulis bulan Desember berarti tahun depan.
            val targetYear = year ?: (cal.get(Calendar.YEAR) + if (currentMonth - monthIndex > 5) 1 else 0)
            cal.set(targetYear, monthIndex, 1)
            return Day(cal.timeInMillis).endOfMonth().takeIf { it.startMillis >= startMillis }
        }

        fun resolve(phrase: String): Day? {
            val p = phrase.replace(Regex("\\s+"), " ").trim()
            return when {
                p.startsWith("hari ini") || p.startsWith("malam ini") || p == "nanti malam" || p == "today" || p == "tonight" -> this
                p == "besok" || p == "tomorrow" -> plusDays(1)
                p == "lusa" -> plusDays(2)
                p.startsWith("akhir pekan") || p.startsWith("weekend") || p == "minggu ini" || p == "pekan ini" -> nextOrSame(Calendar.SUNDAY)
                p == "minggu depan" || p == "pekan depan" -> nextOrSame(Calendar.SUNDAY).plusDays(7)
                p.startsWith("akhir bulan") || p == "bulan ini" -> endOfMonth()
                p.startsWith("akhir tahun") -> endOfNamedMonth(11, calendar().get(Calendar.YEAR))
                else -> weekday(p.removePrefix("hari "))
            }
        }

        /** "Sabtu ini" → Sabtu terdekat, "Sabtu depan" → seminggu setelahnya. */
        fun weekday(phrase: String): Day? {
            val nearest = nextOrSame(dayOfWeek(phrase.substringBefore(' ')) ?: return null)
            return if (phrase.endsWith("depan")) nearest.plusDays(7) else nearest
        }

        companion object {
            fun dayOfWeek(name: String): Int? = when (name.replace("'", "")) {
                "senin" -> Calendar.MONDAY
                "selasa" -> Calendar.TUESDAY
                "rabu" -> Calendar.WEDNESDAY
                "kamis" -> Calendar.THURSDAY
                "jumat" -> Calendar.FRIDAY
                "sabtu" -> Calendar.SATURDAY
                "minggu", "ahad" -> Calendar.SUNDAY
                else -> null
            }

            fun of(millis: Long): Day? =
                MallHuntConstants.parseIsoDateToWibStartMillis(MallHuntConstants.currentWibDateIso(millis))?.let(::Day)
        }
    }
}
