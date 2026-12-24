package id.hpdealfinder.intel

import id.hpdealfinder.discovery.FeedKind
import id.hpdealfinder.discovery.SmartCatalog

/** Feed RSS dari katalog feed pintar dalam bentuk yang dimengerti [IntelCollector]. */
object LocalSources {
    fun of(catalog: SmartCatalog): List<IntelSource> = catalog.sources.file.feeds.map { feed ->
        IntelSource(
            id = feed.id,
            name = feed.name,
            url = feed.url,
            type = SourceType.RSS.name,
            category = (if (feed.kind == FeedKind.NEWS) IntelCategory.LOCAL_NEWS else IntelCategory.LOCAL_DEALS).name,
            reliability = Reliability.fromName(feed.reliability).name,
            intervalMinutes = feed.intervalMinutes.coerceAtLeast(30),
            isBuiltIn = true
        )
    }
}
