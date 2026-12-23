package id.hpdealfinder.data.scraper

/**
 * Sebutan untuk artikel dari situs lain; null untuk postingan media sosial. Artikel tidak punya like atau balasan, dan
 * dibuka di browser HP, bukan di browser Threads dalam aplikasi.
 */
fun articleLabel(sourceChannel: String): String? = when (sourceChannel) {
    NewsFeed.CHANNEL -> NewsFeed.LABEL
    PromoCatalog.CHANNEL -> PromoCatalog.LABEL
    else -> null
}
