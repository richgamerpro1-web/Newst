package id.hpdealfinder.ui.tools

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoPeriod
import id.hpdealfinder.data.local.PromoItem
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Uang disimpan sebagai rupiah bulat; paling besar 9.999.999.999. */
internal const val MAX_MONEY_DIGITS = 10

internal fun groupThousands(digits: String): String = digits.reversed().chunked(3).joinToString(".").reversed()

internal fun rupiah(value: Long): String = (if (value < 0) "-Rp" else "Rp") + groupThousands(kotlin.math.abs(value).toString())

/** Isi kolom uang: hanya angka, tanpa nol di depan. */
internal fun moneyDigits(raw: String): String = raw.filter { it in '0'..'9' }.trimStart('0').take(MAX_MONEY_DIGITS)

internal fun percentText(value: Float): String {
    val tenth = (value * 10).roundToInt()
    return if (tenth % 10 == 0) "${tenth / 10}%" else "${tenth / 10},${tenth % 10}%"
}

/** Menampilkan 1250000 sebagai 1.250.000 selama diketik, tanpa mengubah isi kolomnya. */
internal object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val n = text.length
        val out = groupThousands(text.text)
        fun dotsBefore(offset: Int) = (1 until offset).count { (n - it) % 3 == 0 }
        return TransformedText(
            AnnotatedString(out),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = offset + dotsBefore(offset)
                override fun transformedToOriginal(offset: Int) = offset - out.take(offset).count { it == '.' }
            }
        )
    }
}

@Immutable
internal data class DealInput(
    val price: Long,
    /** Diskon pertama, 0..100. */
    val percent: Float,
    /** Diskon tambahan, dihitung dari harga yang sudah dipotong diskon pertama. */
    val extra: Float = 0f,
    /** "Maks. potongan" untuk kedua diskon di atas; 0 = tanpa batas. */
    val cap: Long = 0L,
    /** Voucher / cashback dalam rupiah. */
    val voucher: Long = 0L,
    /** Servis 5% lalu pajak restoran 10%, dihitung dari harga setelah potongan. */
    val restaurant: Boolean = false,
    val people: Int = 1
)

@Immutable
internal data class DealResult(
    val first: Long,
    val second: Long,
    /** Bagian potongan yang hangus karena batas maksimal. */
    val lostToCap: Long,
    val voucher: Long,
    val service: Long,
    val tax: Long,
    val pay: Long,
    val saved: Long,
    /** Potongan total dibanding harga awal, 0..100. */
    val savedPercent: Float,
    /** Bayar per orang, dibulatkan ke atas ke Rp100 supaya uangnya tidak kurang. */
    val perPerson: Long,
    /** Belanja terbesar yang masih mendapat diskon penuh; null bila tidak ada batas potongan. */
    val sweetSpot: Long?
)

internal fun computeDeal(d: DealInput): DealResult {
    val p1 = d.percent.coerceIn(0f, 100f) / 100.0
    val p2 = d.extra.coerceIn(0f, 100f) / 100.0
    val rawFirst = (d.price * p1).roundToLong()
    val rawSecond = ((d.price - rawFirst) * p2).roundToLong()
    val limit = if (d.cap > 0) d.cap else Long.MAX_VALUE
    val first = rawFirst.coerceAtMost(limit)
    val second = rawSecond.coerceAtMost(limit - first)
    val afterPercent = d.price - first - second
    val voucher = d.voucher.coerceAtMost(afterPercent)
    val net = afterPercent - voucher
    val service = if (d.restaurant) (net * 0.05).roundToLong() else 0L
    val tax = if (d.restaurant) ((net + service) * 0.10).roundToLong() else 0L
    val pay = net + service + tax
    val saved = d.price - net
    val rate = 1 - (1 - p1) * (1 - p2)
    return DealResult(
        first, second, rawFirst + rawSecond - first - second, voucher, service, tax, pay, saved,
        savedPercent = if (d.price > 0) (saved * 100.0 / d.price).toFloat() else 0f,
        perPerson = if (d.people > 1) ceil(pay / 100.0 / d.people).toLong() * 100 else pay,
        sweetSpot = if (d.cap > 0 && rate > 0) (d.cap / rate).toLong() else null
    )
}

/** Satu kalimat yang paling berguna dari hitungan ini, atau null. */
internal fun dealInsight(d: DealInput, r: DealResult): String? = when {
    d.price <= 0 -> null
    r.sweetSpot != null && r.lostToCap > 0 ->
        "Potongannya mentok di ${rupiah(d.cap)}. Paling pas belanja ${rupiah(r.sweetSpot)}, lebih dari itu bayar penuh."
    r.sweetSpot != null -> "Diskon penuh berlaku sampai belanja ${rupiah(r.sweetSpot)}."
    d.percent > 0 && d.extra > 0 -> {
        val real = (1 - (1 - d.percent / 100) * (1 - d.extra / 100)) * 100
        "${percentText(d.percent)} + ${percentText(d.extra)} itu setara ${percentText(real)}, bukan ${percentText(d.percent + d.extra)}."
    }
    else -> null
}

internal fun dealShareText(d: DealInput, r: DealResult): String = buildString {
    appendLine("Hitungan diskon")
    appendLine("Harga awal: ${rupiah(d.price)}")
    if (r.first > 0) appendLine("Diskon ${percentText(d.percent)}: -${rupiah(r.first)}")
    if (r.second > 0) appendLine("Diskon tambahan ${percentText(d.extra)}: -${rupiah(r.second)}")
    if (r.voucher > 0) appendLine("Voucher: -${rupiah(r.voucher)}")
    if (r.service + r.tax > 0) appendLine("Servis & pajak: +${rupiah(r.service + r.tax)}")
    appendLine("Bayar: ${rupiah(r.pay)} (hemat ${rupiah(r.saved)})")
    if (d.people > 1) appendLine("Dibagi ${d.people} orang: ${rupiah(r.perPerson)} per orang")
    append("— dihitung di MallHunt AI")
}

// ---- Roda ----

/** Potongan yang berada di bawah penunjuk (tepat di atas) saat roda diputar [rotation] derajat searah jarum jam. */
internal fun wheelIndex(rotation: Float, count: Int): Int =
    ((-rotation).mod(360f) / (360f / count)).toInt().coerceIn(0, count - 1)

/** Sudut akhir supaya potongan [index] berhenti di penunjuk setelah [turns] putaran. [inside] 0..1 = letaknya di dalam potongan itu. */
internal fun wheelTarget(from: Float, index: Int, count: Int, turns: Int, inside: Float): Float {
    val wanted = (-(index + inside) * (360f / count)).mod(360f)
    return from + turns * 360f + (wanted - from.mod(360f)).mod(360f)
}

/** Berhenti persis di garis batas membingungkan: geser sedikit ke dalam potongan yang sedang ditunjuk. */
internal fun wheelSettle(rotation: Float, count: Int, margin: Float = 0.12f): Float {
    val slice = 360f / count
    val at = (-rotation).mod(360f) / slice
    val inside = at - floor(at)
    return rotation - (inside.coerceIn(margin, 1f - margin) - inside) * slice
}

/**
 * Kemiringan lidah penunjuk (-1..1). Paku di garis batas mendorongnya searah putaran, lalu lidahnya lepas dan kembali tegak.
 */
internal fun pointerBend(rotation: Float, count: Int, direction: Float): Float {
    val slice = 360f / count
    val zone = minOf(5f, slice * 0.2f)
    val inside = ((-rotation).mod(360f) / slice).let { it - floor(it) } * slice
    val past = if (direction >= 0) slice - inside else inside
    return if (past < zone) past / zone * (if (direction >= 0) 1f else -1f) else 0f
}

// ---- Gosok ----

/** Mencatat bagian kartu yang sudah tergosok dengan petak kecil, jadi tidak perlu membaca piksel. */
internal class ScratchGrid(private val cols: Int = 24, private val rows: Int = 24) {
    private val done = BooleanArray(cols * rows)
    private var count = 0

    val fraction: Float get() = count / done.size.toFloat()

    fun clear() { done.fill(false); count = 0 }

    /** Gosokan lurus dari satu titik ke titik lain; koordinat dan [radius] dalam piksel. */
    fun rub(x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, width: Float, height: Float) {
        val cw = width / cols; val ch = height / rows
        val steps = (hypot(x1 - x0, y1 - y0) / (radius * 0.5f)).toInt().coerceIn(1, 64)
        for (s in 0..steps) {
            val x = x0 + (x1 - x0) * s / steps
            val y = y0 + (y1 - y0) * s / steps
            for (r in ((y - radius) / ch).toInt().coerceAtLeast(0)..((y + radius) / ch).toInt().coerceAtMost(rows - 1)) {
                for (c in ((x - radius) / cw).toInt().coerceAtLeast(0)..((x + radius) / cw).toInt().coerceAtMost(cols - 1)) {
                    val i = r * cols + c
                    if (!done[i] && hypot((c + 0.5f) * cw - x, (r + 0.5f) * ch - y) <= radius) { done[i] = true; count++ }
                }
            }
        }
    }
}

/** Promo yang pantas jadi kejutan: masih bisa diambil, dan memang promo (bukan berita AI atau obrolan sosial). */
internal fun surprisePool(items: List<PromoItem>, todayWibIso: String = MallHuntConstants.currentWibDateIso()): List<PromoItem> =
    items.filter { it.cachedSection != "AI" && it.cachedSection != "SOSIAL" && !PromoPeriod.hasEnded(it, todayWibIso) }

/** Kejutan berikutnya tanpa mengulang sebelum semuanya kebagian. */
internal fun nextSurprise(pool: List<PromoItem>, seen: Set<String>, random: kotlin.random.Random): PromoItem? {
    if (pool.isEmpty()) return null
    return pool.filter { it.id !in seen }.ifEmpty { pool }.random(random)
}

/** Judul promo sering panjang; di roda hanya muat beberapa kata pertama. */
internal fun wheelLabel(title: String, max: Int = 16): String {
    val clean = title.replace(Regex("[^\\p{L}\\p{N}%&+.,' -]"), " ").replace(Regex("\\s+"), " ").trim()
    if (clean.length <= max) return clean
    val cut = clean.take(max)
    return (if (clean[max] == ' ') cut else cut.substringBeforeLast(' ', cut)).trimEnd(' ', ',', '-', '&', '+', '.') + "…"
}

/** Promo yang benar-benar menyebut menu [name]: semua katanya ada utuh, jadi "Soto" tidak ikut mengambil "Sotong". */
internal fun foodMatches(items: List<PromoItem>, name: String): List<PromoItem> {
    val words = name.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.map { Regex("(?<![\\p{L}\\p{N}])${Regex.escape(it)}(?![\\p{L}\\p{N}])") }
    if (words.isEmpty()) return emptyList()
    return items.filter { item ->
        val text = "${item.namaEvent} ${item.freeItem} ${item.ringkasan} ${item.tags.joinToString(" ")}".lowercase()
        words.all { it.containsMatchIn(text) }
    }
}
