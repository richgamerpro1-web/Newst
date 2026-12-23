package id.hpdealfinder.data

import java.util.Locale

/**
 * Syarat dan cara klaim yang benar-benar tertulis di postingan. Kata yang cuma mirip tidak dihitung: "minuman" bukan
 * "minimal", "Toy Story" bukan ajakan membuat story.
 */
object ClaimSteps {
    private const val MONEY = "(?:rp\\.?\\s*\\d[\\d.,]*(?:\\s*(?:rb|ribu|k|jt|juta))?|\\d[\\d.,]*\\s*(?:rb|ribu|k|jt|juta))(?![a-z])"
    private const val PURCHASE = "(?:pembelian|pembelanjaan|belanja|transaksi|trx|order|spend|beli|purchase)"
    private const val PIECES = "\\d+\\s*(?:pcs|cup|item|produk|tiket|porsi|paket|gelas|orang)(?![a-z])"

    private val MINIMUM = Regex("(?<![a-z])(?:minimal|minimum|min\\.?)\\s*(?:$PURCHASE\\s*(?:sebesar|senilai)?\\s*(?:$MONEY|(?!1(?!\\d))\\d[\\d.,]*)|$MONEY|$PIECES)")
    private val CODE = Regex("(?<![A-Za-z])[Kk](?:ode|ODE)(?:\\s+(?:[Pp]romo|PROMO|[Vv]oucher|VOUCHER|[Kk]upon|KUPON))?\\s*[:=]?\\s*[\"“']?([A-Z][A-Z0-9]{3,19})(?![A-Za-z0-9])")
    private val PAYMENT = Regex(
        "(?<![a-z])(?:bayar(?:nya)?\\s+)?(?:pakai|pake|via|lewat)\\s+(qris(?:\\s+(?:bca|bri|bni|mandiri|gopay|dana|ovo|livin|shopeepay))?|gopay|shopeepay|shopee pay|ovo|linkaja|" +
            "kartu (?:kredit|debit)(?:\\s+(?:bca|bri|bni|mandiri|mega|cimb))?|mybca|livin|dana(?!\\s+(?:pribadi|sendiri|darurat|desa|pensiun|dari)))(?![a-z])"
    )
    private val REVIEW = Regex(
        "(?<![a-z])(?:google review|(?:kasih|beri|berikan|tulis|isi|tinggalkan|kirim)\\s+(?:review|ulasan|rating|bintang)|(?:review|ulasan|rating)\\s+(?:di\\s+)?(?:google|gmaps?|bintang))(?![a-z])"
    )
    private val SHOW = Regex(
        "(?<![a-z])(?:tunjuk(?:kan|in)|perlihatkan)\\s+(?:bukti|struk|kartu|aplikasi|apps?|kupon|voucher|e-?voucher|postingan|story|ktp|member|barcode|kode|qr|layar|halaman|ke (?:kasir|petugas|staff?|barista))"
    )
    private val EXCHANGE = Regex("(?<![a-z])(?:tukar(?:kan|in)?|redeem)\\s+(?:di |ke |dengan )?(?:voucher|kupon|poin|point|struk|kode)(?![a-z])")

    /** Aksi di media sosial → tulisan di kartu. Baru dianggap syarat bila disebut minimal dua. */
    private val SOCIAL = listOf(
        Regex("(?<![a-z])follow(?![a-z])") to "follow",
        Regex("(?<![a-z])like(?![a-z])") to "like",
        Regex("(?<![a-z])(?:repost|(?:share|bagikan)\\s+(?:post\\w*|ke|story|thread))(?![a-z])") to "repost",
        Regex("(?<![a-z])(?<!boleh )(?:komen|comment|komentar|reply|balas|jawab)(?![a-z])") to "komen",
        Regex("(?<![a-z])(?:tag|mention)(?![a-z])") to "tag teman"
    )

    /** "Caranya:" lalu satu langkah per baris. */
    private val LIST_HEADER = Regex(
        "^\\P{L}*(?:syarat(?:nya)?(?: (?:&|dan) ketentuan(?:nya)?)?|s ?& ?k|snk|cara(?:nya)?(?: (?:klaim|ikut(?:an)?|dapat(?:in|kan)?|pakai|join|order))?(?:nya)?)\\s*:?\\P{L}*$"
    )
    private val LIST_ITEM = Regex("^(?:[-–•*·▪✅☑✔👉🔹🔸]\\uFE0F?|\\d{1,2}(?:[.)]|\\uFE0F?\\u20E3))\\s*(\\S.{6,${MAX_STEP_CHARS - 1}})$")
    private const val MAX_STEP_CHARS = 150
    private const val MAX_LISTED = 4

    const val SEE_SOURCE = "Buka tautan sumbernya untuk cek cara klaim lengkap"

    fun from(text: String): List<String> {
        val plain = PlainText.unstyle(text).replace(Regex("[ \\t]+"), " ")
        val lower = plain.lowercase(Locale.ROOT)
        val steps = listedIn(plain).toMutableList()
        if (steps.isNotEmpty()) {
            promoCode(plain)?.takeIf { code -> steps.none { code in it } }?.let { steps.add("Pakai kode $it") }
            return steps
        }
        MINIMUM.find(lower)?.let { match -> steps.add(plain.substring(match.range).trim(' ', '.', ',').replaceFirstChar(Char::uppercase)) }
        promoCode(plain)?.let { steps.add("Pakai kode $it") }
        PAYMENT.find(lower)?.let { match -> steps.add("Bayar pakai ${paymentName(match.groupValues[1])}") }
        val social = SOCIAL.filter { (pattern, _) -> pattern.containsMatchIn(lower) }.map { it.second }
        if (social.size >= 2) steps.add("${social.joinToString(", ").replaceFirstChar(Char::uppercase)} sesuai aturan di postingannya")
        if (REVIEW.containsMatchIn(lower)) steps.add("Beri ulasan di Google Maps")
        if (SHOW.containsMatchIn(lower)) steps.add("Tunjukkan buktinya ke petugas atau kasir")
        if (EXCHANGE.containsMatchIn(lower)) steps.add("Tukarkan voucher atau poinnya sesuai ketentuan")
        return steps.ifEmpty { listOf(SEE_SOURCE) }
    }

    private fun promoCode(plain: String): String? = CODE.findAll(plain).map { it.groupValues[1] }.firstOrNull { it.lowercase(Locale.ROOT) !in BRANDS }

    /** Langkah yang memang ditulis sebagai daftar oleh penulisnya; kosong bila tidak ada. */
    private fun listedIn(plain: String): List<String> {
        val lines = plain.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val header = lines.indexOfFirst { LIST_HEADER.matches(it.lowercase(Locale.ROOT)) }
        if (header < 0) return emptyList()
        return lines.drop(header + 1).map { LIST_ITEM.matchEntire(it)?.groupValues?.get(1)?.trim() }.takeWhile { it != null }.filterNotNull()
            .take(MAX_LISTED).map { it.replaceFirstChar(Char::uppercase) }
    }

    private val PAYMENT_NAMES = mapOf(
        "qris" to "QRIS", "gopay" to "GoPay", "shopeepay" to "ShopeePay", "ovo" to "OVO", "linkaja" to "LinkAja", "dana" to "DANA", "bca" to "BCA",
        "bri" to "BRI", "bni" to "BNI", "mybca" to "myBCA", "mandiri" to "Mandiri", "livin" to "Livin", "cimb" to "CIMB", "mega" to "Mega"
    )

    /** "KODE PROMO GOPAY" menyebut mereknya, bukan kodenya. */
    private val BRANDS = PAYMENT_NAMES.keys + setOf("shopee", "tokopedia", "gojek", "gofood", "grab", "grabfood", "alfamart", "indomaret", "promo", "voucher", "diskon", "berikut")

    private fun paymentName(raw: String): String =
        raw.replace("shopee pay", "shopeepay").split(' ').filter { it.isNotEmpty() }.joinToString(" ") { PAYMENT_NAMES[it] ?: it }
}
