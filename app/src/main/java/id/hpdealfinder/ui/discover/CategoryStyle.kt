package id.hpdealfinder.ui.discover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.PromoPeriod
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.ui.AppTab
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.tab

/**
 * Identitas warna tiap kategori. Satu sumber untuk header, tiket, spotlight, dan navigasi.
 * [start] dan [end] cukup gelap untuk teks putih di mode terang maupun gelap; [glow] untuk cahaya latar.
 */
@Immutable
data class CategoryStyle(
    val label: String,
    val start: Color,
    val end: Color,
    val glow: Color,
    val icon: ImageVector
) {
    val brush: Brush get() = Brush.linearGradient(listOf(start, end))
}

object CategoryStyles {
    val All = CategoryStyle("Semua", Color(0xFFC92A3E), Color(0xFFC54C0B), Color(0xFFFF7A45), MhIcons.PublicFilled)
    val Mall = CategoryStyle("Mall", Color(0xFF1F4FD8), Color(0xFF1C77C9), Color(0xFF3FA2FF), MhIcons.StorefrontFilled)
    val Promo = CategoryStyle("Promo", Color(0xFFC2261B), Color(0xFFC84C0A), Color(0xFFFF8A1F), MhIcons.LocalOfferFilled)
    val Makan = CategoryStyle("Makan", Color(0xFF9E1B4F), Color(0xFFC92F5C), Color(0xFFFF6B93), MhIcons.RestaurantFilled)
    val Gratis = CategoryStyle("Gratis", Color(0xFF04603F), Color(0xFF12824C), Color(0xFF35D07F), MhIcons.CardGiftcardFilled)
    val Ai = CategoryStyle("AI", Color(0xFF4B2FD0), Color(0xFF9A2FC4), Color(0xFFA36BFF), MhIcons.AutoAwesomeFilled)
    val Sosial = CategoryStyle("Sosial", Color(0xFF2E3A59), Color(0xFF46597F), Color(0xFF7C93C8), MhIcons.PublicFilled)
    val Saved = CategoryStyle("Tersimpan", Color(0xFF7A4B00), Color(0xFFA26700), Color(0xFFFFC53D), MhIcons.BookmarkFilled)

    fun of(tab: AppTab): CategoryStyle = when (tab) {
        AppTab.ALL -> All
        AppTab.MALL -> Mall
        AppTab.PROMO -> Promo
        AppTab.MAKAN -> Makan
        AppTab.GRATISAN -> Gratis
        AppTab.AI -> Ai
        AppTab.SAVED -> Saved
    }

    fun of(category: FeedCategory): CategoryStyle = if (category == FeedCategory.NEWS) Sosial else of(category.tab)

    fun of(item: PromoItem): CategoryStyle = when {
        item.kategori == KategoriPromo.BERITA -> Sosial
        item.kategori == KategoriPromo.AI || item.cachedSection == "AI" -> Ai
        item.kategori == KategoriPromo.SOSIAL || item.cachedSection == "SOSIAL" -> Sosial
        item.effortLevel == EffortLevel.GRATIS_MURNI -> Gratis
        item.kategori == KategoriPromo.PROMO -> Promo
        item.cachedSection == "MALL" -> Mall
        else -> Promo
    }
}

/** Skor "suhu" promo: gabungan interaksi, relevansi, dan bonus gratis murni. */
fun dealTemperature(item: PromoItem): Int =
    item.likeCount + item.replyCount * 3 + item.repostCount * 2 +
        item.relevanceScore / 5 +
        (if (item.effortLevel == EffortLevel.GRATIS_MURNI) 25 else 0)

/** Dinyatakan habis atau berakhir. Tanggal yang baru lewat sesudah promonya disimpan: lihat [PromoPeriod.hasEnded]. */
fun isDealClosed(item: PromoItem): Boolean =
    item.statusStok == StockStatus.HABIS || item.validityStatus == PromoValidityStatus.KEDALUWARSA

/** Promo terpanas untuk sorotan: yang masih bisa diambil, suhu tertinggi dulu, seri dimenangkan yang terbaru. */
fun pickSpotlight(items: List<PromoItem>, max: Int = 5, todayWibIso: String = MallHuntConstants.currentWibDateIso()): List<PromoItem> =
    items.asSequence()
        .filterNot { PromoPeriod.hasEnded(it, todayWibIso) }
        .sortedWith(compareByDescending<PromoItem> { dealTemperature(it) }.thenByDescending { it.eventTimestampMillis })
        .take(max)
        .toList()

/** Teks sobekan tiket. null bila tanggal berakhir tidak diketahui; jangan mengarang tenggat. */
fun deadlineLabel(daysLeft: Int?): Pair<String, String>? = when {
    daysLeft == null -> null
    daysLeft < 0 -> "Sudah" to "lewat"
    daysLeft == 0 -> "Hari" to "ini"
    daysLeft == 1 -> "Besok" to "akhir"
    daysLeft > 99 -> null
    else -> "$daysLeft" to "hari lagi"
}

fun deadlineLabel(item: PromoItem): Pair<String, String>? =
    deadlineLabel(PromoDateParser.daysUntil(item.tanggalBerakhir))
