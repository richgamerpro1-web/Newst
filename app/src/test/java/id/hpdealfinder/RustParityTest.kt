package id.hpdealfinder

import id.hpdealfinder.core.NewstCore
import id.hpdealfinder.core.TextCore
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDateParser
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.util.Random

/**
 * Memastikan implementasi Rust (libnewst) memberi hasil IDENTIK dengan implementasi Kotlin
 * untuk ribuan input acak + kasus nyata. Di CI (NEWST_REQUIRE_RUST=true) test ini wajib jalan;
 * di lingkungan tanpa Rust (mis. AI Studio) test dilewati karena aplikasi memakai Kotlin.
 */
class RustParityTest {

    @Before
    fun requireRustLibrary() {
        if (System.getProperty("newst.requireRust") == "true") {
            assertTrue("libnewst.so harus termuat di CI", NewstCore.isLoaded)
        } else {
            assumeTrue("libnewst tidak tersedia; implementasi Kotlin dipakai", NewstCore.isLoaded)
        }
    }

    private val references = longArrayOf(
        1_797_735_600_000L, // 2026-12-20 10:00 WIB
        1_800_000_000_000L, // 2027-01-15
        1_835_000_000_000L, // 2028-02-24 (tahun kabisat)
        1_767_225_600_000L  // 2026-01-01 07:00 WIB
    )

    private val fragments = listOf(
        "s/d", "s.d.", "s.d", "sd", "sampai", "sampai dengan", "hingga", "until", "till", "berakhir",
        "berakhir pada", "berakhir tgl", "deadline", "batas waktu", "terakhir", "tutup", "end", "ends",
        "tgl", "tgl.", "tanggal", ":", "-", "–", "—", "/", ".", " ", "  ", "\n", ",", "!",
        "1", "5", "9", "12", "20", "25", "29", "30", "31", "32", "123", "2026", "2027", "2099", "26", "00",
        "des", "desember", "jan", "januari", "feb", "februari", "mei", "agustus", "agt", "okt", "nov",
        "sept", "december", "orang", "harga", "jam", "promo", "gratis", "kopi", "di", "mall",
        "habis", "sudah habis", "udah habis", "stok habis", "stoknya udah habis", "sold out", "soldout",
        "kehabisan", "jangan sampai kehabisan", "sampai stok habis", "selama stok", "ludes", "expired",
        "sudah berakhir", "kuota habis", "tiket sudah habis", "menghabiskan", "habis terjual",
        "https://t.co/abc", "http://x.com/a?b=1", "@kopi.kenangan", "#diskon", "_", "50%", "Rp0",
        "🎉", "PROMO", "Des", "SAMPAI", "yang", "dan", "ini", "itu", "ya", "a", "b2", "kota kasablanka"
    )

    private fun randomText(rnd: Random): String {
        val count = 1 + rnd.nextInt(10)
        return buildString {
            repeat(count) {
                append(fragments[rnd.nextInt(fragments.size)])
                if (rnd.nextInt(3) != 0) append(' ')
            }
        }
    }

    private val realCases = listOf(
        "Promo berlaku s/d 31 Desember 2026 ya!",
        "Gratis kopi, sampai tanggal 25 Des",
        "Bazaar 20-27 Des di Kokas",
        "Periode 20 Des - 5 Jan",
        "Berlaku hingga 25/12",
        "jam 10.00-22.00 tgl 31/12/2026",
        "Diskon 1/2 harga untuk 2 orang",
        "12.12 sale besar-besaran",
        "GRATIS es kopi di Kota Kasablanka berlaku s/d 31 Desember 2099",
        "Udah habis guys, makasih",
        "Berlaku sampai stok habis!",
        "Event 1 - 3 Januari 2027, deadline daftar 28 des",
        "s/d 🎉 25 des",
        "",
        "   ",
        "Belum disebutkan"
    )

    private fun <T> assertParity(name: String, inputs: List<String>, kotlin: (String) -> T, rust: (String) -> T) {
        val mismatches = mutableListOf<String>()
        for (input in inputs) {
            val k = kotlin(input)
            val r = rust(input)
            if (k != r) mismatches.add("[$name] input=\"${input.replace("\n", "\\n")}\" kotlin=$k rust=$r")
        }
        assertTrue(
            "${mismatches.size} beda hasil Kotlin vs Rust:\n" + mismatches.take(15).joinToString("\n"),
            mismatches.isEmpty()
        )
    }

    private fun corpus(seed: Long, size: Int): List<String> {
        val rnd = Random(seed)
        return realCases + List(size) { randomText(rnd) }
    }

    @Test
    fun extractEndDateMatchesKotlin() {
        for (ref in references) {
            assertParity(
                "extractEndDate@$ref",
                corpus(ref, 2500),
                kotlin = { PromoDateParser.kotlinExtractEndDateIso(it, ref) },
                rust = { NewstCore.nativeExtractEndDate(it, ref) }
            )
        }
    }

    @Test
    fun normalizeDateMatchesKotlin() {
        for (ref in references) {
            assertParity(
                "normalizeDate@$ref",
                corpus(ref + 1, 2500),
                kotlin = { PromoDateParser.kotlinNormalizeToIso(it, ref) },
                rust = { NewstCore.nativeNormalizeDate(it, ref) }
            )
        }
    }

    @Test
    fun daysUntilAndIsPastMatchKotlin() {
        val isoInputs = listOf(
            "2026-12-19", "2026-12-20", "2026-12-21", "2027-01-05", "2028-02-29", "2026-02-29",
            "2026-13-01", "2026-1-5", " 2026-12-25 ", "Belum disebutkan", "", "abcd", "2026-12-31T10:00",
            "0000-01-01", "2026-00-10"
        )
        for (now in references) {
            assertParity(
                "daysUntil@$now", isoInputs,
                kotlin = { PromoDateParser.kotlinDaysUntil(it, now) },
                rust = { NewstCore.nativeDaysUntil(it, now).takeIf { v -> v != NewstCore.NONE_INT } }
            )
            assertParity(
                "isPast@$now", isoInputs,
                kotlin = { PromoDateParser.kotlinIsPast(it, now) },
                rust = { NewstCore.nativeIsPast(it, now) }
            )
        }
    }

    @Test
    fun soldOutMatchesKotlin() {
        assertParity(
            "looksSoldOut",
            corpus(42L, 6000),
            kotlin = { MallHuntConstants.kotlinLooksSoldOutOrEnded(it) },
            rust = { NewstCore.nativeLooksSoldOut(it) }
        )
    }

    @Test
    fun dedupSignatureAndTokensMatchKotlin() {
        val texts = corpus(7L, 5000)
        assertParity(
            "dedupSignature", texts,
            kotlin = { TextCore.kotlinDedupSignature("Event Mall", "Gratis Kopi", "Kota Kasablanka", it) },
            rust = { NewstCore.nativeDedupSignature("Event Mall", "Gratis Kopi", "Kota Kasablanka", it) }
        )
        assertParity(
            "normalizeTokens", texts,
            kotlin = { TextCore.kotlinNormalizeTokens(it) },
            rust = { input ->
                NewstCore.nativeNormalizeTokens(input)?.let { j -> if (j.isEmpty()) emptySet() else j.split('\n').toSet() }
            }
        )
    }
}
