package id.hpdealfinder.data

import id.hpdealfinder.data.local.PromoItem
import java.util.Calendar
import java.util.Locale

/** Hari yang ditanyakan pengguna: "akhir pekan ini" = Sabtu sampai Minggu. */
data class DayWindow(val words: String, val startIso: String, val endIso: String) {
    /** "Sabtu 26 Des 2026 sampai Minggu 27 Des 2026". */
    val dates: String
        get() = listOf(startIso, endIso).distinct().mapNotNull(MallHuntConstants::parseIsoDateToWibStartMillis)
            .joinToString(" sampai ") { MallHuntConstants.formatDayWib(it) }

    /** Tanggal dan nama harinya, dihitung sekali untuk semua promo. */
    internal val days: List<Pair<String, Int>> by lazy {
        generateSequence(MallHuntConstants.parseIsoDateToWibStartMillis(startIso)?.let(PromoPeriod.Day::of)) { it.plusDays(1) }
            .take(MAX_DAYS).map { it.iso to it.dayOfWeek }.takeWhile { it.first <= endIso }.toList()
    }

    operator fun contains(iso: String): Boolean = iso in startIso..endIso

    private companion object {
        const val MAX_DAYS = 62
    }
}

/** Cocok tidaknya promo dengan hari yang ditanyakan, dari yang paling pas. */
enum class DayFit {
    /** Memang untuk hari itu: "setiap Selasa", atau acara yang cuma berlangsung beberapa hari. */
    MADE_FOR_IT,
    YES,

    /** Tidak tertulis kapan berlakunya, atau sudah mulai tanpa menyebut sampai kapan. */
    UNKNOWN,
    NO
}

/**
 * Hari apa yang ditanyakan, dan apakah sebuah promo bisa dipakai di hari itu. "Event akhir pekan ini" bukan acara
 * yang selesai besok, dan promo "24, 25, dan 31 Desember" tidak berlaku tanggal 26.
 */
object PromoDays {
    private const val MONTH =
        "(januari|january|jan|februari|february|feb|maret|march|mar|april|apr|mei|may|juni|june|jun|juli|july|jul|" +
            "agustus|august|agu|ags|agt|aug|september|sept|sep|oktober|october|okt|oct|november|nov|desember|december|des|dec)(?![a-z])"
    private const val TO = "(?:-|–|—|s/d|sd|sampai(?:\\s+dengan)?|hingga|until|to)"
    private const val DAY_NAME = "(?:senin|selasa|rabu|kamis|jum'?at|sabtu|minggu|ahad)"
    private const val LABEL = "(?:(?:pada|hari|tanggal|tgl\\.?|$DAY_NAME)[\\s,]*)*"
    private const val DAYS = "\\d{1,2}(?:\\s*$TO\\s*$LABEL\\d{1,2})?"

    /** "24-25 Desember", "24, 25, dan 31 Desember 2026", "22 Desember hingga Minggu, 3 Januari 2027". */
    private val DATES = Regex(
        "(?<![\\d.,/])(?<!(?:jam|pkl)\\s)(?<!pukul\\s)($DAYS(?:\\s*(?:,|&|dan)+\\s*(?:dan\\s+)?$LABEL$DAYS)*)\\s+$MONTH(?:\\s+(20\\d{2}))?" +
            "(?:\\s*$TO\\s*$LABEL(\\d{1,2})\\s+$MONTH(?:\\s+(20\\d{2}))?)?"
    )
    private val STARTS_HERE = Regex("(?<![a-z])(?:${PromoPeriod.START}|opening|launching|rilis|hadir)\\s*:?\\s*$LABEL$")
    private val ENDS_HERE = Regex("(?<![a-z])${PromoPeriod.END}\\s*:?\\s*$LABEL$")

    private const val WEEKLY_DAY = "(?:$DAY_NAME|weekend|akhir pekan|weekdays?|hari kerja)(?![a-z])"
    private const val NEXT_DAY = "\\s*(?:,|&|/|dan|$TO)\\s*(?:dan\\s+)?(?:hari\\s+)?$WEEKLY_DAY"

    /** "Setiap Senin, Rabu, dan Jumat", "hanya berlaku pada hari Selasa–Kamis". Bukan "berlaku Kamis, 24 Desember". */
    private val WEEKLY = Regex(
        "(?<![a-z])(?:(?:setiap|tiap)\\s+(?:hari\\s+)?($WEEKLY_DAY(?:$NEXT_DAY)*+)|" +
            "(?:khusus|hanya|cuma|berlaku)(?:\\s+(?:di|pada|berlaku|untuk))*\\s+(?:hari\\s+)?(?:($WEEKLY_DAY(?:$NEXT_DAY)++)|($WEEKLY_DAY)(?!\\s*,?\\s*\\(?\\d))|" +
            "($DAY_NAME\\s*$TO\\s*$DAY_NAME)(?![a-z]))"
    )
    private val OPENING_HOURS = Regex("(?<![a-z])(?:jam|waktu)\\s+(?:buka|operasional)[^\\n]{0,60}")
    private val WEEKLY_PART = Regex("$WEEKLY_DAY|$TO")
    private val LIST_ENTRY = Regex("[•▪✅]|(?m)^\\s*(?:[-*]|\\d{1,2}[.)]\\s)")
    private const val LIST_ENTRIES = 3

    private const val ONE_DAY = "hari ini|malam ini|nanti malam|sekarang|saat ini|today|tonight|besok|tomorrow|lusa"
    private const val WEEKEND = "(?:akhir (?:pekan|minggu)|weekend)(?: ini| depan)?|sabtu(?: dan |-| - | )minggu"

    private const val AND = " ?(?:,|&|dan|sama|atau)(?: (?:dan|atau))? ?"
    private const val DAY_LIST = "$DAYS(?:$AND$DAYS)*"
    private const val NAMED_DAY = "(?:hari )?(?:senin|selasa|rabu|kamis|jum'?at(?! berkah)|sabtu|ahad)(?: (?:ini|depan|besok))?|hari minggu(?: (?:ini|depan|besok))?"

    /** Waktu di dalam pertanyaan: tanggal (1), "besok" atau "akhir pekan ini" (2), atau nama hari (terakhir). "Jumat berkah" bukan waktu. */
    private val ASKED = Regex(
        "(?<![\\p{L}\\p{N}])(?:((?:(?:tanggal|tgl\\.?) ?)?$DAY_LIST $MONTH(?: 20\\d{2})?(?: ?$TO ?\\d{1,2} $MONTH(?: 20\\d{2})?)?|(?:tanggal|tgl\\.?) ?$DAY_LIST)|" +
            "($WEEKEND|$ONE_DAY|(?:minggu|pekan|bulan) (?:ini|depan))|($NAMED_DAY))(?![\\p{L}\\p{N}])",
        RegexOption.IGNORE_CASE
    )

    /** "Hari ini dan besok", "Jumat sampai Minggu". */
    private val FROM_TO = Regex("(?<![\\p{L}\\p{N}])($ONE_DAY|$NAMED_DAY)(?:$AND| ?$TO ?)($ONE_DAY|$NAMED_DAY|minggu)(?![\\p{L}\\p{N}]| (?:ini|depan))", RegexOption.IGNORE_CASE)
    private val ONE_DAY_WORD = Regex(ONE_DAY)
    private val EITHER = Regex(" (?:sama|atau) ")
    private val SPACES = Regex("\\s+")
    private val DAY_PART = Regex(DAYS)
    private val DAY_NUMBER = Regex("\\d{1,2}")

    private const val FIRST_DAY = "0000-00-00"
    private const val LAST_DAY = "9999-12-31"

    /** "Setiap Senin, Rabu, dan Jumat" atau "26-28 Desember" masih istimewa; "Senin-Jumat" atau "1-31 Desember" tidak. */
    private const val FEW_DAYS = 3

    /** Selang tanggal, kedua ujungnya ikut. */
    internal data class Span(val start: String, val end: String) {
        val isShort: Boolean by lazy {
            val from = MallHuntConstants.parseIsoDateToWibStartMillis(start).takeIf { start != FIRST_DAY }
            val to = MallHuntConstants.parseIsoDateToWibStartMillis(end)
            from != null && to != null && to - from < FEW_DAYS * MallHuntConstants.MILLIS_PER_DAY
        }

        operator fun contains(iso: String): Boolean = iso in start..end
    }

    /** Kapan sebuah promo berlaku menurut tulisannya. [weekly] kosong berarti tidak dibatasi hari tertentu. */
    internal class Schedule(val posted: String, val spans: List<Span>, val weekly: Set<Int>)

    // ------------------------------------------------------------------ hari yang ditanyakan

    /** Waktu yang disebut di [question], dan pertanyaannya tanpa kata waktu itu. */
    fun split(question: String): Pair<String?, String> {
        val flat = question.replace(SPACES, " ")
        FROM_TO.find(flat)?.takeUnless { ASKED.matches(it.value) }?.let { return it.value.lowercase(Locale.ROOT) to ASKED.replace(flat.replaceRange(it.range, " "), " ") }
        val found = ASKED.findAll(flat).toList()
        // "Besok Sabtu 26 Desember": tanggalnya yang paling pasti, lalu nama harinya.
        val best = found.firstOrNull { it.groups[1] != null } ?: found.firstOrNull { it.groups[it.groups.size - 1] != null } ?: found.firstOrNull()
            ?: return null to question
        return best.value.lowercase(Locale.ROOT) to ASKED.replace(flat, " ")
    }

    /** [words] dari [split] sebagai tanggal, dilihat dari hari ini. */
    fun window(words: String, nowMillis: Long): DayWindow? {
        FROM_TO.matchEntire(words)?.takeUnless { ASKED.matches(words) }?.let { m ->
            val first = window(m.groupValues[1], nowMillis) ?: return null
            // "Senin sampai Jumat": Jumat sesudah Senin itu. "Hari ini dan besok" tetap dihitung dari hari ini.
            val to = m.groupValues[2].let { if (it == "minggu") "hari minggu" else it }
            val from = if (ONE_DAY_WORD.matches(to)) nowMillis else MallHuntConstants.parseIsoDateToWibStartMillis(first.startIso) ?: return null
            val last = window(to, from) ?: return null
            return DayWindow(words, minOf(first.startIso, last.startIso), maxOf(first.endIso, last.endIso))
        }
        val today = PromoPeriod.Day.of(nowMillis) ?: return null
        val sunday = today.nextOrSame(Calendar.SUNDAY)
        val isNext = words.endsWith("depan")
        val (start, end) = when {
            words.any(Char::isDigit) -> dated(words, today)?.let { return DayWindow(words, it.start, it.end) } ?: return null
            words.startsWith("besok") || words == "tomorrow" -> today.plusDays(1).let { it to it }
            words == "lusa" -> today.plusDays(2).let { it to it }
            words.startsWith("akhir ") || words.startsWith("weekend") || (words.startsWith("sabtu") && words.endsWith("minggu")) -> when {
                isNext -> sunday.plusDays(6) to sunday.plusDays(7)
                sunday.iso == today.iso -> today to today
                else -> sunday.plusDays(-1) to sunday
            }
            words.startsWith("minggu") || words.startsWith("pekan") -> if (isNext) sunday.plusDays(1) to sunday.plusDays(7) else today to sunday
            words == "bulan depan" -> today.endOfMonth().plusDays(1).let { it to it.endOfMonth() }
            words == "bulan ini" -> today to today.endOfMonth()
            else -> (today.weekday(words.removePrefix("hari ")) ?: today).let { it to it }
        }
        return DayWindow(words, start.iso, end.iso)
    }

    /** "25 Desember", "tanggal 25": bulan yang tidak disebut berarti tanggal 25 yang terdekat. */
    private fun dated(words: String, today: PromoPeriod.Day): Span? {
        // "24, 25, dan 26 Desember" satu rentang; "tanggal 24, 3 orang" cuma tanggal 24.
        fun List<Span>.fromFirstToLast() = reduceOrNull { all, next -> if (next.start > all.end) Span(all.start, next.end) else all }
        val list = words.replace(EITHER, " dan ")
        spansIn(list, today.iso).fromFirstToLast()?.let { return it }
        val day = DAY_NUMBER.find(words)?.value?.toIntOrNull() ?: return null
        val month = if (day >= today.iso.takeLast(2).toInt()) today else today.endOfMonth().plusDays(1)
        return spansIn("$list ${MONTHS[month.iso.substring(5, 7).toInt() - 1]}", month.iso).fromFirstToLast()
    }

    // ------------------------------------------------------------------ bisa dipakai di hari itu?

    fun fit(item: PromoItem, window: DayWindow): DayFit {
        val schedule = item.schedule
        val (spans, weekly) = schedule.spans to schedule.weekly
        val unknown = if (schedule.posted in window) DayFit.YES else DayFit.UNKNOWN
        if (spans.isEmpty() && weekly.isEmpty()) return unknown
        val isWeeklySpecial = weekly.size in 1..FEW_DAYS
        var best = DayFit.NO
        for ((iso, dayOfWeek) in window.days) {
            val current = spans.filter { iso in it }
            if (weekly.isNotEmpty() && dayOfWeek !in weekly || spans.isNotEmpty() && current.isEmpty()) continue
            val thatDay = when {
                isWeeklySpecial || current.any { it.isShort } -> return DayFit.MADE_FOR_IT
                spans.isEmpty() || current.any { it.end != LAST_DAY } -> DayFit.YES
                // "Mulai 22 Desember" tanpa tanggal akhir: sudah jalan, tetapi belum tentu masih ada.
                else -> unknown
            }
            best = minOf(best, thatDay)
        }
        return best
    }

    /** Dibaca sekali per promo dan disimpan di [PromoItem.schedule]. Untuk kabar dan obrolan, yang dilihat hari terbitnya saja. */
    internal fun scheduleOf(item: PromoItem): Schedule {
        val posted = MallHuntConstants.currentWibDateIso(item.eventTimestampMillis)
        if (item.cachedSection == "AI" || item.cachedSection == "SOSIAL") return Schedule(posted, emptyList(), emptySet())
        val text = "${item.namaEvent}\n${item.freeItem}\n${item.ringkasan}\n${item.syaratKlaim.joinToString("\n")}".lowercase(Locale.ROOT)
        return Schedule(posted, periodsOf(item, text, posted), weeklyDays(text))
    }

    /** Tanggal yang tertulis, ditambah masa berlaku di kartunya bila itu lebih panjang ("sampai akhir tahun"). */
    private fun periodsOf(item: PromoItem, text: String, posted: String): List<Span> {
        fun iso(date: String) = date.takeIf { it.length == 10 && it[4] == '-' && it[0].isDigit() }
        val end = iso(item.tanggalBerakhir)
        val start = iso(item.tanggalMulai)?.takeIf { it != posted }
        // Tanggal sebelum postingannya dibuat adalah cerita masa lalu.
        val written = spansIn(text, posted).filter { it.end >= posted }
            .map { if (it.end == LAST_DAY && end != null && end >= it.start) it.copy(end = end) else it }
        val isCovered = end == null && start == null || written.any { it.end >= (end ?: LAST_DAY) }
        return if (isCovered) written else written + Span(start ?: FIRST_DAY, end ?: LAST_DAY)
    }

    private fun spansIn(lower: String, postedIso: String): List<Span> = DATES.findAll(lower).flatMap { m ->
        val (days, month, year, lastDay, lastMonth, lastYear) = m.destructured
        val endMonth = if (lastMonth.isEmpty()) null else monthIndex(lastMonth)
        val endYear = endMonth?.let { lastYear.toIntOrNull() ?: nearestYear(it, postedIso) }
        val firstMonth = monthIndex(month)
        // "28 Desember - 3 Januari 2027" dimulai tahun 2026.
        val firstYear = year.toIntOrNull() ?: if (endMonth != null && endYear != null) endYear - (if (firstMonth > endMonth) 1 else 0) else nearestYear(firstMonth, postedIso)
        val spans = DAY_PART.findAll(days).mapNotNull { part ->
            val numbers = DAY_NUMBER.findAll(part.value).map { it.value.toInt() }.toList()
            if (numbers.any { it !in 1..31 }) return@mapNotNull null
            val last = isoOf(firstYear, firstMonth, numbers.last())
            Span(if (numbers.first() <= numbers.last()) isoOf(firstYear, firstMonth, numbers.first()) else FIRST_DAY, last)
        }.toList()
        val only = spans.singleOrNull()
        val before = lower.substring(maxOf(0, m.range.first - 48), m.range.first)
        when {
            spans.isEmpty() -> emptyList()
            endMonth != null && endYear != null -> spans.dropLast(1) + Span(spans.last().start, isoOf(endYear, endMonth, lastDay.toInt()))
            only == null || only.start != only.end -> spans
            ENDS_HERE.containsMatchIn(before) -> listOf(Span(FIRST_DAY, only.end))
            STARTS_HERE.containsMatchIn(before) -> listOf(Span(only.start, LAST_DAY))
            else -> spans
        }
    }.toList()

    /** Hari dalam seminggu yang disyaratkan. Kosong bila tidak ada, atau bila postingannya memuat daftar banyak promo. */
    private fun weeklyDays(text: String): Set<Int> {
        if (LIST_ENTRY.findAll(text).count() >= LIST_ENTRIES) return emptySet()
        val days = mutableSetOf<Int>()
        WEEKLY.findAll(OPENING_HOURS.replace(text, " ")).forEach { m ->
            val list = m.groupValues.drop(1).first { it.isNotEmpty() }
            // "Setiap minggu" bisa berarti tiap pekan.
            if (list == "minggu" && !m.value.contains("hari minggu")) return@forEach
            var previous: Int? = null
            var isRange = false
            WEEKLY_PART.findAll(list).map { it.value }.forEach { word ->
                val named = when {
                    word.startsWith("weekend") || word == "akhir pekan" -> listOf(Calendar.SATURDAY, Calendar.SUNDAY)
                    word.startsWith("weekday") || word == "hari kerja" -> (Calendar.MONDAY..Calendar.FRIDAY).toList()
                    else -> listOfNotNull(PromoPeriod.Day.dayOfWeek(word))
                }
                if (named.isEmpty()) isRange = true
                named.singleOrNull()?.let { day ->
                    if (isRange) previous?.let { from -> generateSequence(from) { it % 7 + 1 }.takeWhile { it != day }.forEach(days::add) }
                    previous = day
                    isRange = false
                }
                days.addAll(named)
            }
        }
        return days
    }

    private val MONTHS = listOf("januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus", "september", "oktober", "november", "desember")

    private fun monthIndex(name: String): Int = when (name.take(3)) {
        "jan" -> 0
        "feb" -> 1
        "mar" -> 2
        "apr" -> 3
        "mei", "may" -> 4
        "jun" -> 5
        "jul" -> 6
        "agu", "ags", "agt", "aug" -> 7
        "sep" -> 8
        "okt", "oct" -> 9
        "nov" -> 10
        else -> 11
    }

    /** "3 Januari" di postingan bulan Desember berarti tahun depan. */
    private fun nearestYear(month: Int, postedIso: String): Int {
        val year = postedIso.take(4).toInt()
        val ahead = month - (postedIso.substring(5, 7).toInt() - 1)
        return if (ahead < -6) year + 1 else if (ahead > 6) year - 1 else year
    }

    private fun isoOf(year: Int, month: Int, day: Int): String = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day)
}
