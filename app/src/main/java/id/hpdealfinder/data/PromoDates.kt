package id.hpdealfinder.data

import id.hpdealfinder.core.NewstCore
import java.util.Calendar
import java.util.Locale

/**
 * Pengenal tanggal promo berbahasa Indonesia (tanpa java.time supaya aman di minSdk 24).
 *
 * Contoh yang dikenali:
 *  - "berlaku s/d 31 Desember 2026", "sampai 5 Jan", "hingga 25/12"
 *  - "20-27 Des", "1 - 31 Desember", "20 Des - 5 Jan"
 *  - "2026-12-31", "31/12/2026", "31-12-26"
 *
 * Fungsi publik memakai implementasi Rust (`rust/newst-core/src/dates.rs`) bila `libnewst.so`
 * termuat, dan implementasi Kotlin di bawah (`kotlin*`) sebagai cadangan. Keduanya diuji setara
 * di `RustParityTest`.
 */
object PromoDateParser {

    const val NOT_MENTIONED = "Belum disebutkan"

    private val MONTHS: Map<String, Int> = mapOf(
        "jan" to 1, "januari" to 1, "january" to 1,
        "feb" to 2, "febr" to 2, "februari" to 2, "pebruari" to 2, "february" to 2,
        "mar" to 3, "maret" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "mei" to 5, "may" to 5,
        "jun" to 6, "juni" to 6, "june" to 6,
        "jul" to 7, "juli" to 7, "july" to 7,
        "agu" to 8, "agt" to 8, "ags" to 8, "agus" to 8, "agustus" to 8, "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "okt" to 10, "oktober" to 10, "oct" to 10, "october" to 10,
        "nov" to 11, "nop" to 11, "november" to 11, "nopember" to 11,
        "des" to 12, "desember" to 12, "dec" to 12, "december" to 12
    )

    private const val END_CUE =
        "(?:s/d|s\\.d\\.?|sd|sampai(?:\\s+dengan)?|hingga|until|till|berakhir(?:\\s+(?:pada|tanggal|tgl))?|deadline|batas(?:\\s+waktu)?|terakhir|tutup|ends?)"

    private val ISO_REGEX = Regex("\\b(20\\d{2})-(\\d{1,2})-(\\d{1,2})\\b")
    private val NUMERIC_WITH_YEAR_REGEX = Regex("\\b(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{2}|\\d{4})\\b")
    private val NUMERIC_AFTER_CUE_REGEX =
        Regex("(?<![a-z])$END_CUE\\s*:?\\s*(?:tgl\\.?|tanggal)?\\s*(\\d{1,2})/(\\d{1,2})(?![/\\d])")
    private val DAY_MONTH_REGEX =
        Regex("\\b(\\d{1,2})(?:\\s*(?:-|–|—|s/d|sd|sampai|hingga)\\s*(\\d{1,2}))?\\s+([a-z]{3,9})\\.?(?:\\s+(20\\d{2}))?\\b")
    private val CUE_REGEX = Regex("(?<![a-z])$END_CUE(?![a-z])")
    private val RANGE_JOINER_REGEX = Regex("(-|–|—|s/d|sampai|hingga)")

    private data class Found(val millis: Long, val start: Int, val end: Int, val afterCue: Boolean)

    /** Ubah tanggal bebas (ISO / dd/MM/yyyy / "25 Des 2026") menjadi "yyyy-MM-dd", atau null. */
    fun normalizeToIso(raw: String?, referenceMillis: Long = System.currentTimeMillis()): String? {
        if (raw == null) return null
        return NewstCore.viaRust(
            native = { NewstCore.nativeNormalizeDate(raw, referenceMillis) },
            kotlin = { kotlinNormalizeToIso(raw, referenceMillis) }
        )
    }

    internal fun kotlinNormalizeToIso(raw: String?, referenceMillis: Long): String? {
        val text = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (text.isEmpty()) return null
        if (text.startsWith("belum") || text.startsWith("tidak")) return null
        val all = findAllDates(text, referenceMillis)
        val best = all.maxByOrNull { it.millis } ?: return null
        return toIso(best.millis)
    }

    /**
     * Cari tanggal berakhir di teks postingan. Tanggal setelah kata kunci ("s/d", "sampai", "hingga",
     * "berakhir", ...) diutamakan; jika tidak ada, tanggal paling akhir yang disebut dipakai.
     */
    fun extractEndDateIso(text: String?, referenceMillis: Long = System.currentTimeMillis()): String? {
        if (text == null) return null
        return NewstCore.viaRust(
            native = { NewstCore.nativeExtractEndDate(text, referenceMillis) },
            kotlin = { kotlinExtractEndDateIso(text, referenceMillis) }
        )
    }

    internal fun kotlinExtractEndDateIso(text: String?, referenceMillis: Long): String? {
        val lower = text?.lowercase(Locale.ROOT).orEmpty()
        if (lower.isBlank()) return null
        val all = findAllDates(lower, referenceMillis)
        if (all.isEmpty()) return null
        val cued = all.filter { it.afterCue }
        val chosen = (cued.ifEmpty { all }).maxByOrNull { it.millis } ?: return null
        return toIso(chosen.millis)
    }

    /** true jika tanggal ISO sudah lewat (berdasarkan akhir hari WIB). */
    fun isPast(isoDate: String?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isoDate == null) return false
        return NewstCore.viaRust(
            native = { NewstCore.nativeIsPast(isoDate, nowMillis) },
            kotlin = { kotlinIsPast(isoDate, nowMillis) }
        )
    }

    internal fun kotlinIsPast(isoDate: String?, nowMillis: Long): Boolean {
        val endOfDay = endOfDayMillis(isoDate) ?: return false
        return endOfDay < nowMillis
    }

    /** Sisa hari kalender WIB sampai tanggal ISO (0 = hari ini, 1 = besok, negatif = lewat). */
    fun daysUntil(isoDate: String?, nowMillis: Long = System.currentTimeMillis()): Int? {
        if (isoDate == null) return null
        return NewstCore.viaRust(
            native = { NewstCore.nativeDaysUntil(isoDate, nowMillis).takeIf { it != NewstCore.NONE_INT } },
            kotlin = { kotlinDaysUntil(isoDate, nowMillis) }
        )
    }

    internal fun kotlinDaysUntil(isoDate: String?, nowMillis: Long): Int? {
        val target = MallHuntConstants.parseIsoDateToWibStartMillis(isoDate) ?: return null
        val today = MallHuntConstants.parseIsoDateToWibStartMillis(MallHuntConstants.currentWibDateIso(nowMillis))
            ?: return null
        val diffDays = (target - today).toDouble() / MallHuntConstants.MILLIS_PER_DAY.toDouble()
        return Math.round(diffDays).toInt()
    }

    fun endOfDayMillis(isoDate: String?): Long? {
        val start = MallHuntConstants.parseIsoDateToWibStartMillis(isoDate) ?: return null
        return start + MallHuntConstants.MILLIS_PER_DAY - 1
    }

    private fun findAllDates(lower: String, referenceMillis: Long): List<Found> {
        val out = mutableListOf<Found>()
        val cuePositions = CUE_REGEX.findAll(lower).map { it.range.last }.toList()

        fun isAfterCue(start: Int): Boolean = cuePositions.any { cueEnd -> start > cueEnd && start - cueEnd <= 14 }

        ISO_REGEX.findAll(lower).forEach { m ->
            val (y, mo, d) = m.destructured
            buildDate(y.toInt(), mo.toInt(), d.toInt())?.let {
                out.add(Found(it, m.range.first, m.range.last + 1, isAfterCue(m.range.first)))
            }
        }
        NUMERIC_WITH_YEAR_REGEX.findAll(lower).forEach { m ->
            if (ISO_REGEX.containsMatchIn(m.value)) return@forEach
            val (d, mo, yRaw) = m.destructured
            val y = if (yRaw.length == 2) 2000 + yRaw.toInt() else yRaw.toInt()
            buildDate(y, mo.toInt(), d.toInt())?.let {
                out.add(Found(it, m.range.first, m.range.last + 1, isAfterCue(m.range.first)))
            }
        }
        NUMERIC_AFTER_CUE_REGEX.findAll(lower).forEach { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            inferYear(d, mo, referenceMillis)?.let { out.add(Found(it, m.range.first, m.range.last + 1, true)) }
        }
        DAY_MONTH_REGEX.findAll(lower).forEach { m ->
            val month = MONTHS[m.groupValues[3]] ?: return@forEach
            val firstDay = m.groupValues[1].toInt()
            val rangeEndDay = m.groupValues[2].toIntOrNull()
            val explicitYear = m.groupValues[4].toIntOrNull()
            val day = rangeEndDay ?: firstDay
            val millis = if (explicitYear != null) {
                buildDate(explicitYear, month, day)
            } else {
                inferYear(day, month, referenceMillis)
            } ?: return@forEach
            val afterCue = isAfterCue(m.range.first) || rangeEndDay != null
            out.add(Found(millis, m.range.first, m.range.last + 1, afterCue))
        }

        // Rentang "20 Des - 5 Jan": tanggal kedua dianggap tanggal akhir.
        val sorted = out.sortedBy { it.start }
        val result = sorted.toMutableList()
        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val cur = sorted[i]
            if (cur.start <= prev.end) continue
            val between = lower.substring(prev.end, cur.start)
            if (between.length <= 12 && RANGE_JOINER_REGEX.containsMatchIn(between)) {
                result[i] = cur.copy(afterCue = true)
            }
        }

        val minAllowed = referenceMillis - 120L * MallHuntConstants.MILLIS_PER_DAY
        val maxAllowed = referenceMillis + 400L * MallHuntConstants.MILLIS_PER_DAY
        return result.filter { it.millis in minAllowed..maxAllowed }
    }

    private fun inferYear(day: Int, month: Int, referenceMillis: Long): Long? {
        val cal = Calendar.getInstance(MallHuntConstants.WIB_TIME_ZONE, Locale.US)
        cal.timeInMillis = referenceMillis
        val refYear = cal.get(Calendar.YEAR)
        val candidate = buildDate(refYear, month, day) ?: return null
        // "5 Jan" yang ditulis pada bulan Desember berarti tahun depan.
        return if (candidate < referenceMillis - 60L * MallHuntConstants.MILLIS_PER_DAY) {
            buildDate(refYear + 1, month, day)
        } else {
            candidate
        }
    }

    private fun buildDate(year: Int, month: Int, day: Int): Long? {
        if (month !in 1..12 || day !in 1..31 || year !in 2000..2100) return null
        return try {
            val cal = Calendar.getInstance(MallHuntConstants.WIB_TIME_ZONE, Locale.US)
            cal.isLenient = false
            cal.clear()
            cal.set(year, month - 1, day, 0, 0, 0)
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    private fun toIso(millis: Long): String = MallHuntConstants.currentWibDateIso(millis)
}
