package id.hpdealfinder.data

import id.hpdealfinder.data.local.PromoItem
import java.util.Locale

/** Topik yang didahulukan saat sinkron dari tab tertentu. */
enum class SyncFocus(val queries: List<String>) {
    /** Kata tunggal: pencarian Threads untuk "promo kopi" dan sejenisnya kebanyakan berisi postingan lama. */
    FOOD(listOf("kuliner", "mcd", "kfc", "promo hari ini", "makan gratis", "promo kuliner")),
    CLAUDE_REFERRAL(listOf("claude referral", "claude guest pass", "claude.ai/referral", "claude code gratis"));

    companion object {
        /** Sinkron biasa cukup mengambil satu kueri tiap topik, bergantian tiap menit, supaya tidak lambat. */
        fun queriesFor(focus: SyncFocus?, nowMillis: Long): List<String> =
            focus?.queries ?: entries.map { it.queries[((nowMillis / 60_000L) % it.queries.size).toInt()] }
    }
}

/**
 * Link referral / guest pass Claude dari postingan publik. Hanya alamat resmi claude.ai/referral/KODE yang
 * diterima dan alamatnya selalu disusun ulang dari kode, jadi link tiruan tidak pernah ikut terbuka.
 * Keaktifan kode TIDAK bisa dicek aplikasi; jangan pernah menyebutnya "pasti aktif".
 */
object ClaudeReferral {
    private const val BASE = "https://claude.ai/referral/"
    const val SEARCH_URL = "https://www.threads.com/search?q=claude%20referral&serp_type=default"

    /** Kode yang diikuti elipsis berarti terpotong oleh situs sumber: linknya tidak akan bisa dibuka. */
    private val LINK = Regex(
        "(?<![A-Za-z0-9.@-])(?:www\\.)?claude\\.ai/referral/([A-Za-z0-9_-]{4,64}+)(?!…|\\.{2,})",
        RegexOption.IGNORE_CASE
    )

    /** Syarat dari halaman bantuan resmi Claude tentang guest pass. */
    val RULES = listOf(
        "Khusus yang belum pernah berlangganan Claude",
        "Isi data pembayaran saat daftar; belum ditagih selama 7 hari",
        "Batalkan sebelum hari ke-7 kalau tidak mau lanjut, karena otomatis jadi paket Pro berbayar",
        "Jatah tiap kode terbatas, siapa cepat dia dapat"
    )

    fun links(text: String): List<String> {
        if (!text.contains("referral", ignoreCase = true)) return emptyList()
        // Threads membungkus link (l.threads.com/?u=https%3A%2F%2F...) dan JSON menulis "/" sebagai "\/".
        val plain = text.replace("\\/", "/")
            .replace("%3A", ":", ignoreCase = true)
            .replace("%2F", "/", ignoreCase = true)
            .replace("%3F", "?", ignoreCase = true)
            .replace("%26", "&")
        return LINK.findAll(plain).map { BASE + it.groupValues[1] }.distinct().toList()
    }

    fun codeOf(url: String): String = url.removePrefix(BASE)

    fun linksOf(item: PromoItem): List<String> = item.sourceLinks.map { it.url }.filter { it.startsWith(BASE) }

    fun isReferral(item: PromoItem): Boolean = item.sourceLinks.any { it.url.startsWith(BASE) }

    /** Tandai item sebagai referral bila teks atau balasannya memuat link resmi; selain itu item tidak berubah. */
    fun tag(item: PromoItem, rawText: String): PromoItem {
        val links = links(rawText)
        if (links.isEmpty()) return item
        val title = item.namaEvent.trim()
        val titleIsLink = title == PostJudge.NO_HEADLINE || title.startsWith("http", ignoreCase = true) || title.startsWith("claude.ai", ignoreCase = true)
        return item.copy(
            namaEvent = if (titleIsLink) "Referral Claude" else item.namaEvent,
            freeItem = "Kode ${codeOf(links.first())}",
            syaratKlaim = RULES,
            kotaLokasi = "Online (nasional)",
            kategori = KategoriPromo.AI,
            cachedSection = "AI",
            // Perlu data pembayaran dan otomatis lanjut berbayar: jangan ikut filter "Gratis Murni".
            effortLevel = EffortLevel.SYARAT_BELANJA,
            sourceLinks = (item.sourceLinks + links.map { SourceLink("Referral Claude", it) }).distinctBy { it.url },
            tags = (item.tags + "referral claude").distinct(),
            // Kalimatnya sering sama persis; yang membedakan dua referral adalah kodenya.
            dedupSignature = "ref_" + links.map(::codeOf).sorted().joinToString("_").take(120)
        )
    }

    /** Dua postingan referral hanya kembar bila membawa kode yang sama. null = bukan urusan referral. */
    fun sameReferral(a: String, b: String): Boolean? {
        val la = links(a)
        val lb = links(b)
        if (la.isEmpty() && lb.isEmpty()) return null
        return la.toSet() == lb.toSet()
    }

    fun mentionsClaude(text: String): Boolean = text.lowercase(Locale.ROOT).contains("claude")
}
