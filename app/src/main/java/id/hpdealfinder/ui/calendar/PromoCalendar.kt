package id.hpdealfinder.ui.calendar

import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.PromoItem
import java.time.LocalDate

/** Promo yang mulai dan berakhir pada satu tanggal. */
data class PromoDay(val ending: List<PromoItem> = emptyList(), val starting: List<PromoItem> = emptyList())

/** Pengelompokan promo per tanggal (WIB) untuk layar kalender. */
object PromoCalendar {

    fun today(nowMillis: Long): LocalDate = LocalDate.parse(MallHuntConstants.currentWibDateIso(nowMillis))

    /** null bila teksnya bukan tanggal ("Belum disebutkan" dan sejenisnya). */
    fun dateOf(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.trim().take(10)) }.getOrNull()

    /**
     * Tanggal mulai yang benar-benar disebut. Bila postingan tidak menyebutnya, aplikasi mengisi tanggal posting;
     * itu bukan jadwal promo, jadi tidak dimasukkan ke kalender.
     */
    fun startOf(item: PromoItem): LocalDate? =
        dateOf(item.tanggalMulai)?.takeIf { it != today(item.eventTimestampMillis) }

    fun build(items: List<PromoItem>): Map<LocalDate, PromoDay> {
        val ending = items.groupBy { dateOf(it.tanggalBerakhir) }
        val starting = items.filter { dateOf(it.tanggalBerakhir) != startOf(it) }.groupBy { startOf(it) }
        return (ending.keys + starting.keys).filterNotNull().associateWith {
            PromoDay(ending[it].orEmpty(), starting[it].orEmpty())
        }
    }

    /** Tanggal terdekat mulai hari ini yang ada isinya; hari ini bila tidak ada. */
    fun nearest(days: Map<LocalDate, PromoDay>, today: LocalDate): LocalDate =
        days.keys.filter { it >= today }.minOrNull() ?: today

    private val MONTHS = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    fun monthName(month: Int): String = MONTHS[month - 1]
    fun label(date: LocalDate): String = "${date.dayOfMonth} ${monthName(date.monthValue)} ${date.year}"
}
