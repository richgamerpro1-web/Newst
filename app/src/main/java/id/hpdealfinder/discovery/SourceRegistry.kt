package id.hpdealfinder.discovery

import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.data.scraper.PromoCatalog
import kotlinx.serialization.Serializable
import java.net.URI
import java.util.Locale

/** Akun media sosial yang dikenal. Isinya dari `assets/smartfeed/sources.json`. */
@Serializable
data class SourceAccount(
    val handle: String,
    val name: String,
    /** MALL, BRAND, atau CURATOR (pengumpul promo, tidak pernah dianggap resmi). */
    val kind: String,
    val mallId: String? = null,
    val regionIds: List<String> = emptyList(),
    val topic: String? = null,
    /** "site" = tertaut dari situs resminya. "badge" = resmi hanya bila postingannya bercentang verifikasi Meta. */
    val evidence: String = "",
    val evidenceUrl: String = ""
)

@Serializable
data class SourceDomain(val host: String, val name: String, val mallId: String? = null)

enum class FeedKind { NEWS, PROMO, VOUCHER, EVENT, MALL_NEWS }

/** RSS resmi yang diterbitkan situs mall atau media. */
@Serializable
data class SourceFeed(
    val id: String,
    val name: String,
    val url: String,
    val kind: FeedKind,
    val reliability: String = "OFFICIAL",
    val intervalMinutes: Int = 360,
    val mallId: String? = null,
    val regionIds: List<String> = emptyList()
)

@Serializable
data class SourceFile(
    val version: Int = 1,
    val updatedAt: String = "",
    val accounts: List<SourceAccount> = emptyList(),
    val domains: List<SourceDomain> = emptyList(),
    val feeds: List<SourceFeed> = emptyList()
)

/** Sumber sebuah item setelah dicocokkan dengan daftar. [official] = boleh membuat promo berstatus VERIFIED. */
data class SourceMatch(
    val id: String,
    val name: String,
    val official: Boolean,
    val mallId: String? = null,
    val regionIds: List<String> = emptyList(),
    val topic: String? = null,
    val isCurator: Boolean = false
)

class SourceRegistry(val file: SourceFile) {
    private val accounts = file.accounts.associateBy { it.handle.lowercase(Locale.ROOT) }
    private val feeds = file.feeds.associateBy { it.id }

    fun feed(id: String?): SourceFeed? = id?.let(feeds::get)

    fun account(handle: String): SourceAccount? = accounts[handle.trim().removePrefix("@").lowercase(Locale.ROOT)]

    fun match(item: PromoItem): SourceMatch? {
        feed(item.sourceId)?.let { feed ->
            return SourceMatch(feed.id, feed.name, feed.reliability == "OFFICIAL", feed.mallId, feed.regionIds)
        }
        // Nama media bisa kebetulan sama dengan nama akun resmi, jadi artikel tidak dicocokkan lewat namanya.
        when (item.sourceChannel) {
            PromoCatalog.CHANNEL -> return SourceMatch("situs:${PromoCatalog.HOST}", PromoCatalog.LABEL, official = false, isCurator = true)
            NewsFeed.CHANNEL -> return null
        }
        account(item.authorHandle)?.let { account ->
            val official = account.kind != "CURATOR" && when (account.evidence) {
                "site" -> true
                "badge" -> item.isAuthorVerified
                else -> false
            }
            return SourceMatch(
                "akun:${account.handle}", account.name, official, account.mallId, account.regionIds, account.topic,
                isCurator = account.kind == "CURATOR"
            )
        }
        // Hanya alamat asal item yang dihitung. Tautan resmi yang ditempel di postingan orang lain bukan bukti.
        return item.sourceLinks.firstOrNull()?.let { domainOf(it.url) }?.let { domain ->
            SourceMatch("situs:${domain.host}", domain.name, true, domain.mallId)
        }
    }

    /** Alamat dinilai dari host-nya, jadi "https://situs-lain.example/?r=beachwalkbali.com" tidak dianggap resmi. */
    private fun domainOf(url: String): SourceDomain? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        if (uri.scheme != "https") return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        return file.domains.firstOrNull { host == it.host || host.endsWith("." + it.host) }
    }
}
