package id.hpdealfinder

import id.hpdealfinder.core.NewstCore
import id.hpdealfinder.core.TextCore
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.intel.ClusterConfig
import id.hpdealfinder.intel.EventClusterer
import id.hpdealfinder.intel.EventMatcher
import id.hpdealfinder.intel.IntelEvent
import id.hpdealfinder.intel.kotlinLooksIndonesian
import id.hpdealfinder.ui.swipe.SwipeDeckMath
import org.junit.Assert.assertEquals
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

    // ------------------------------------------------------------ Radar Global, Mode Swipe, dedup Threads

    private val titleFragments = listOf(
        "Linux", "kernel", "kernels", "6.19", "6.20", "v6.20", "V1.2.3-rc1", "1.2.3.4", "v2.0-", "1.", ".5", "3.14-beta.2",
        "v1.2_x", "OpenAI", "GPT-6", "OpenSSH", "NASA", "iPhone", "releases", "released", "class", "bus", "gas", "News", "THE",
        "the", "dan", "yang", "Yang", "ini", "untuk", "di", "CVE-2026-12345", "cve-2026-1234567890", "CVE-2026-123",
        "GHSA-ab12-CD34-ef56", "ghsa-1-2-3", "xCVE-2025-0001y", "[r/linux]", "[R/Android]", "[r/]", "[r/a b]", "[", "C++", "C#",
        ".NET", "--", "-", "a", "7", "²", "٣", "Café", "ÉCOLE", "Straße", "Ünal", "Привет", "日本語", "한국", "हिन्दी",
        "İstanbul", "🎉", "𝐁𝐨𝐥𝐝", "Ⅷ", "AI", "A1", "ABCDEFGHI", "Patch", "exploited", "reasoning", "mode", "chief"
    )

    private fun randomTitle(rnd: Random): String {
        val parts = List(1 + rnd.nextInt(12)) { titleFragments[rnd.nextInt(titleFragments.size)] }
        return buildString {
            parts.forEachIndexed { i, part ->
                append(part)
                // Hanya ASCII yang boleh menempel: batas kata regex di JVM (ASCII) dan Android (ICU) berbeda untuk huruf lain.
                val canGlue = (listOf(part) + parts.drop(i + 1).take(1)).all { f -> f.all { it.code < 128 } }
                append(if (canGlue && rnd.nextInt(5) == 0) listOf(",", ":", "/", "")[rnd.nextInt(4)] else " ")
            }
        }
    }

    private val urls = listOf(
        "https://github.com/Owner/Repo.git", "https://github.com/a/b/releases/tag/v1", "https://github.com/a",
        "http://x.com/?u=github.com/github.com/A_b/c-d.e?x", "https://example.com/berita", ""
    )

    @Test
    fun titleSignatureMatchesKotlin() {
        val rnd = Random(11L)
        val titles = List(20_000) { randomTitle(rnd) } + corpus(12L, 3000).filter { t -> t.all { it.code < 128 } }
        val extra = setOf("rel:owner/repo@v1")
        for (url in urls) {
            assertParity(
                "titleSignature@$url", if (url == urls[0]) titles else titles.take(1000),
                // Urutan ikut dibandingkan karena token & entitas disimpan ke database sebagai teks.
                kotlin = { EventClusterer.kotlinSignature(it, url, 5L, extra).let { s -> Triple(s.tokens.toList(), s.entities.toList(), s) } },
                rust = {
                    val (tokens, entities) = NewstCore.nativeTitleSignature(it, url)!!.split('\n')
                    EventClusterer.signatureOf(EventClusterer.splitKeys(tokens), EventClusterer.splitKeys(entities) + extra, 5L)
                        .let { s -> Triple(s.tokens.toList(), s.entities.toList(), s) }
                }
            )
        }
    }

    @Test
    fun eventMatcherMatchesKotlin() {
        val hour = 3_600_000L
        for (threshold in listOf(0.3f, 0.6f, 0.95f)) {
            val rnd = Random((threshold * 100).toLong())
            val config = ClusterConfig(titleThreshold = threshold.toDouble())
            fun event(i: Int) = IntelEvent("e$i", "TECH", "a$i", 0L, 0L, 1, "", "")
            fun signature() = EventClusterer.kotlinSignature(
                randomTitle(rnd), urls[rnd.nextInt(urls.size)], rnd.nextInt(96) * hour,
                if (rnd.nextInt(10) == 0) setOf("rel:o/r@v${rnd.nextInt(5)}") else emptySet()
            )
            val initial = List(300) { event(it) to signature() }
            var found = 0
            EventMatcher(initial, useRust = true).use { rust ->
                EventMatcher(initial, useRust = false).use { kotlin ->
                    repeat(1500) { step ->
                        val sig = signature()
                        val expected = kotlin.find(sig, config)
                        assertEquals("langkah $step, ambang $threshold: $sig", expected, rust.find(sig, config))
                        if (expected >= 0) {
                            found++
                            listOf(rust, kotlin).forEach { it.replace(expected, event(step), sig) }
                        } else {
                            listOf(rust, kotlin).forEach { it.addFirst(event(step), sig) }
                        }
                    }
                }
                assertTrue("Rust harus tetap aktif sampai akhir", rust.usesRust)
            }
            assertTrue("data uji harus memuat pasangan yang cocok dan tidak ($found)", found in 50..1450)
        }
    }

    @Test
    fun looksIndonesianMatchesKotlin() {
        val rnd = Random(13L)
        assertParity(
            "looksIndonesian", List(5000) { randomTitle(rnd) } + corpus(14L, 3000),
            kotlin = { kotlinLooksIndonesian(it) },
            rust = { NewstCore.nativeLooksIndonesian(it) }
        )
    }

    @Test
    fun foodTextMatchesKotlin() {
        val rnd = Random(15L)
        val around = listOf("", " ", "s", "é", "ी", "Ⅷ", "7", "-", "\n", "語", "🍔", "_", "#")
        fun pick(list: List<String>) = list[rnd.nextInt(list.size)]
        val glued = SwipeDeckMath.FOOD_WORDS.flatMap { w -> around.flatMap { a -> around.map { b -> a + w + b } } }
        val mixed = List(5000) { pick(around) + pick(SwipeDeckMath.FOOD_WORDS).drop(rnd.nextInt(2)) + pick(around) + randomTitle(rnd).lowercase() }
        assertParity(
            "isFoodText", glued + mixed + corpus(16L, 2000).map { it.lowercase() },
            kotlin = { SwipeDeckMath.kotlinIsFoodText(it) },
            rust = { NewstCore.nativeIsFoodText(it) }
        )
    }

    @Test
    fun dropRepostsMatchesKotlin() {
        val scraper = ThreadsScraperService()
        val words = "gratis kopi susu mall kokas promo hari ini diskon tiket nonton bandung".split(' ')
        var dropped = 0
        var referralsKept = 0
        for (seed in 0L until 60L) {
            val rnd = Random(seed)
            val posts = List(rnd.nextInt(80)) { i ->
                val caption = if (rnd.nextInt(8) == 0) "" else List(1 + rnd.nextInt(8)) { words[rnd.nextInt(words.size)] }.joinToString(" ")
                // Sebagian postingan membawa satu atau dua kode referral, urutannya acak.
                val codes = if (rnd.nextInt(4) == 0) List(1 + rnd.nextInt(2)) { "claude.ai/referral/KODE${rnd.nextInt(4)}" } else emptyList()
                val text = (listOf(caption) + codes).joinToString(" ")
                RawThreadPost("$i", listOf("@a", "@A", "@b", "@c")[rnd.nextInt(4)], text, "https://t/$i", "", "TEST")
            }
            val images = posts.map { if (rnd.nextBoolean()) null else "gambar${rnd.nextInt(6)}.jpg" }
            val expected = scraper.kotlinDropReposts(posts, images).map { it.postId }
            assertEquals("seed $seed", expected, scraper.rustDropReposts(posts, images).map { it.postId })
            dropped += posts.size - expected.size
            referralsKept += posts.count { it.postId in expected && "referral" in it.text }
        }
        assertTrue("data uji harus memuat repost", dropped > 100)
        assertTrue("data uji harus memuat referral", referralsKept > 100)
    }
}
