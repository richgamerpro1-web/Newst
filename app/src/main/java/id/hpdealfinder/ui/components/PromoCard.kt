package id.hpdealfinder.ui.components

import id.hpdealfinder.ui.icons.MhIcons

import id.hpdealfinder.ui.motion.popOnChange
import id.hpdealfinder.ui.motion.attentionPulse
import id.hpdealfinder.ui.motion.flameFlicker
import id.hpdealfinder.ui.motion.holoSheen
import id.hpdealfinder.ui.pixel.SaveSparkleOverlay
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.graphicsLayer
import id.hpdealfinder.ui.motion.rememberTapHaptic
import id.hpdealfinder.ui.motion.tabularNumbers
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.ui.discover.ReferralActions
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.scraper.articleLabel
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.PromoAnnotator
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.discover.DealTicket
import id.hpdealfinder.ui.discover.deadlineLabel
import id.hpdealfinder.ui.discover.dealTemperature
import id.hpdealfinder.ui.theme.LocalMallHuntColors
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow

private val CARD_SHADOW = Color(0x29101533)
private val SOCIAL_MALL_NAMES = setOf("Threads", "X (Twitter)", "Instagram", "TikTok", "Media Sosial")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromoCard(
    item: PromoItem,
    isSavedTab: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
    onCardClick: () -> Unit,
    onToggleSave: () -> Unit,
    onDeleteSaved: (() -> Unit)? = null,
    onUpdateStock: (StockStatus) -> Unit,
    onOpenSource: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Alasan peringkat dari mesin rekomendasi; kosong = tidak ada yang ditampilkan. */
    reasons: List<String> = emptyList(),
    /** null = tanpa menu "..." */
    feedback: CardFeedback? = null
) {
    val semantic = LocalMallHuntColors.current
    val isSoldOut = item.statusStok == StockStatus.HABIS ||
        item.validityStatus == PromoValidityStatus.KEDALUWARSA
    val isDeal = PromoVerifier.isDeal(item)
    val isNews = item.kategori == KategoriPromo.BERITA
    val shortRelTime = remember(item.eventTimestampMillis, nowMillis) {
        formatThreadsCompactAge(item.eventTimestampMillis, nowMillis)
    }
    val wibExactTime = remember(item.eventTimestampMillis, nowMillis) {
        MallHuntConstants.formatExactAppearanceWib(item.eventTimestampMillis, nowMillis)
    }
    val wibClockOnly = remember(item.eventTimestampMillis) {
        MallHuntConstants.formatClockWib(item.eventTimestampMillis)
    }
    val isFresh = remember(item.eventTimestampMillis, nowMillis) {
        (nowMillis - item.eventTimestampMillis) in 0L..(30L * 60_000L)
    }
    val isPersonalChannel = item.sourceChannel in MallHuntConstants.PERSONAL_CHANNELS
    val article = articleLabel(item.sourceChannel)
    val isAiCard = item.kategori == KategoriPromo.AI || item.cachedSection == "AI"
    val isGeneralSocialCard = item.kategori == KategoriPromo.SOSIAL || item.cachedSection == "SOSIAL"
    val referralUrl = remember(item) { ClaudeReferral.linksOf(item).firstOrNull() }
    val tapHaptic = rememberTapHaptic()

    val categoryStyle = remember(item) { CategoryStyles.of(item) }
    val cardShape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .shadow(elevation = 10.dp, shape = cardShape, ambientColor = CARD_SHADOW, spotColor = CARD_SHADOW)
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, semantic.hairline.copy(alpha = 0.7f), cardShape)
            .clickable(onClickLabel = "Buka detail promo", onClick = onCardClick)
            .alpha(if (isSoldOut) 0.72f else 1f)
            .testTag("promo_card_${item.id}")
    ) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Pengirim: avatar, nama, waktu, simpan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ThreadsAuthorAvatar(
                        avatarUrl = item.authorAvatarUrl,
                        handle = item.authorHandle,
                        size = 38.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = item.authorHandle.removePrefix("@").ifBlank { "threads" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (item.isAuthorVerified) {
                                Icon(
                                    imageVector = MhIcons.VerifiedFilled,
                                    contentDescription = "Terverifikasi",
                                    tint = semantic.verifiedBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            if (isFresh) {
                                PillBadge(
                                    text = "Baru",
                                    bgColor = semantic.trendingBg,
                                    textColor = semantic.trendingText,
                                    modifier = Modifier.attentionPulse()
                                )
                            }
                        }
                        // "Sumber resmi" dan "Baru muncul" sudah punya lencana sendiri di kartu ini.
                        val why = reasons.firstOrNull { it != "Sumber resmi" && it != "Baru muncul" }
                        Text(
                            text = when {
                                isAiCard -> "$shortRelTime · AI · $wibClockOnly"
                                isPersonalChannel -> "$shortRelTime · Threads-ku"
                                article != null -> listOfNotNull(shortRelTime, article, why).joinToString(" · ")
                                why != null -> "$shortRelTime · $why"
                                else -> shortRelTime
                            },
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                        if (isSavedTab && onDeleteSaved != null) {
                            IconButton(
                                onClick = {
                                    tapHaptic()
                                    onDeleteSaved()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_delete_saved_${item.id}")
                            ) {
                                Icon(
                                    imageVector = MhIcons.DeleteOutline,
                                    contentDescription = "Hapus Ringkasan",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = {
                                        tapHaptic()
                                        onToggleSave()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_save_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = if (item.isSaved) MhIcons.BookmarkFilled else MhIcons.Bookmark,
                                        contentDescription = if (item.isSaved) "Tersimpan" else "Simpan",
                                        tint = if (item.isSaved) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(19.dp)
                                            .popOnChange(item.isSaved)
                                    )
                                }
                                SaveSparkleOverlay(
                                    saved = item.isSaved,
                                    modifier = Modifier
                                        .matchParentSize()
                                        .graphicsLayer {
                                            scaleX = 1.6f
                                            scaleY = 1.6f
                                        }
                                        .clearAndSetSemantics { }
                                )
                            }
                        }
                    if (feedback != null) CardMenu(item, reasons, feedback)
                }

                // 2. Judul & ringkasan
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = item.namaEvent,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.ringkasan.isNotBlank() && !item.ringkasan.equals(item.namaEvent, ignoreCase = true)) {
                        Text(
                            text = item.ringkasan,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 3. Tiket benefit + sisa hari. Besaran yang tidak disebut sumber tidak diganti dengan tebakan.
                if (item.freeItem.isNotBlank()) {
                    DealTicket(
                        benefit = item.freeItem,
                        style = categoryStyle,
                        caption = when {
                            referralUrl != null -> "Coba Claude Pro 7 hari"
                            isAiCard -> "Info AI"
                            isGeneralSocialCard -> "Sorotan"
                            else -> "Yang kamu dapat"
                        },
                        deadline = remember(item.tanggalBerakhir) { deadlineLabel(item) }
                    )
                }
                if (referralUrl != null) {
                    ReferralActions(url = referralUrl, onOpen = onOpenSource)
                }

                // 4. Threads Media (Photo / Carousel / Video Player)
                if (item.imageUrls.isNotEmpty() || !item.videoUrl.isNullOrBlank()) {
                    PromoMediaPreview(
                        imageUrls = item.imageUrls,
                        videoUrl = item.videoUrl,
                        promoId = item.id,
                        mediaHeight = 205.dp,
                        allowInlineVideoToggle = true
                    )
                }

                // 5. Attached First Thread Reply
                if (!item.authorReplyNote.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "↳ Balasan: ${item.authorReplyNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                val place = if (isDeal || isNews) placeOf(item) else "${item.namaMall} · ${item.kotaLokasi}"
                if (place != null || isDeal) Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = MhIcons.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = place ?: "Lokasi tidak disebutkan",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 6. Status verifikasi + MyDealz Deal Temperature + Effort + Stok
                if (!isNews) FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isDeal) VerificationBadge(PromoVerifier.currentStatus(item, nowMillis))
                    // Suhu dan tingkat usaha dihitung dari postingan media sosial; RSS resmi tidak menyebutkannya.
                    if (!item.isFromFeed) {
                        DealTemperatureBadge(item = item)
                        if (referralUrl == null) EffortBadge(item.effortLevel)
                    }
                    if (item.statusStok == StockStatus.TERSEDIA || !isDeal && article == null) StockBadge(item.statusStok)
                }

                // 7. Authentic Threads Engagement Bar + Quick Actions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Berita dan katalog tidak punya like; "0 like" di situ menyesatkan.
                    if (!item.isFromFeed && article == null) Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        EngagementMetric(
                            icon = MhIcons.FavoriteFilled,
                            count = item.likeCount,
                            tint = if (item.likeCount > 0) semantic.likeRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = "Like"
                        )
                        EngagementMetric(
                            icon = MhIcons.ChatBubbleOutline,
                            count = item.replyCount,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = "Balasan"
                        )
                        EngagementMetric(
                            icon = MhIcons.Repeat,
                            count = item.repostCount,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = "Repost"
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isDeal) {
                            MiniTogglePill(
                                label = "Ada",
                                active = item.statusStok == StockStatus.TERSEDIA,
                                activeBg = semantic.freeBg,
                                activeText = semantic.freeText,
                                onClick = {
                                    tapHaptic()
                                    onUpdateStock(StockStatus.TERSEDIA)
                                },
                                testTag = "btn_stock_ada_${item.id}"
                            )
                            MiniTogglePill(
                                label = "Habis",
                                active = item.statusStok == StockStatus.HABIS,
                                activeBg = semantic.soldOutBg,
                                activeText = semantic.soldOutText,
                                onClick = {
                                    tapHaptic()
                                    onUpdateStock(StockStatus.HABIS)
                                },
                                testTag = "btn_stock_habis_${item.id}"
                            )
                        }
                        if (!isNews && !PromoAnnotator.isUnknownPlace(item.namaMall) && item.namaMall !in SOCIAL_MALL_NAMES) {
                            CardActionChip(
                                label = "Maps",
                                icon = MhIcons.LocationOn,
                                iconDescription = "Rute Maps",
                                onClick = {
                                    val mapsUrl = "https://www.google.com/maps/search/?api=1&query=${Uri.encode("${item.namaMall} ${item.kotaLokasi}")}"
                                    onOpenSource(mapsUrl)
                                },
                                testTag = "btn_maps_${item.id}"
                            )
                        }
                        val primaryUrl = item.sourceLinks.firstOrNull { it.url != referralUrl }?.url
                        if (!primaryUrl.isNullOrBlank()) {
                            val platformText = when {
                                article != null -> article
                                primaryUrl.contains("x.com/") || primaryUrl.contains("twitter.com/") -> "X"
                                primaryUrl.contains("instagram.com/") -> "Instagram"
                                primaryUrl.contains("tiktok.com/") -> "TikTok"
                                primaryUrl.contains("threads.") -> "Threads"
                                isNews -> "Baca di sumber"
                                else -> "Sumber"
                            }
                            CardActionChip(
                                label = platformText,
                                icon = MhIcons.OpenInNew,
                                onClick = { onOpenSource(primaryUrl) },
                                testTag = "btn_open_source_${item.id}"
                            )
                        }
                    }
                }

                // 8. Exact Appearance Timestamp + AI Model Version Badge
                Text(
                    text = "$wibExactTime • ${item.aiSourceLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
    }
}

/**
 * MyDealz DESIGN.md Deal Temperature Badge (HOT / HANGAT / SEGAR / DINGIN).
 */
@Composable
fun DealTemperatureBadge(item: PromoItem) {
    val semantic = LocalMallHuntColors.current
    val tempScore = dealTemperature(item)

    val (label, bg, fg, isHot) = when {
        item.statusStok == StockStatus.HABIS || item.validityStatus == PromoValidityStatus.KEDALUWARSA ->
            Quad("Dingin", semantic.reviewBg, semantic.reviewText, false)
        tempScore >= 75 || item.likeCount >= 25 ->
            Quad("${tempScore}° Hot", semantic.soldOutBg, semantic.soldOutText, true)
        tempScore >= 35 ->
            Quad("${tempScore}° Hangat", semantic.warmBg, semantic.warmText, false)
        else ->
            Quad("${tempScore.coerceAtLeast(10)}° Segar", semantic.freeBg, semantic.freeText, false)
    }

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .holoSheen(enabled = isHot)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isHot) {
                Icon(
                    imageVector = MhIcons.LocalFireDepartmentFilled,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(12.dp).flameFlicker()
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun EngagementMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    tint: Color,
    contentDescription: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = formatCompactMetric(count),
            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatCompactMetric(value: Int): String {
    val n = value.coerceAtLeast(0)
    return when {
        n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0).replace(".0M", "M")
        n >= 1_000 -> String.format("%.1fK", n / 1_000.0).replace(".0K", "K")
        else -> n.toString()
    }
}

private fun formatThreadsCompactAge(timestampMillis: Long, nowMillis: Long): String {
    val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
    return when {
        diff < 5_000L -> "baru"
        diff < 60_000L -> "${(diff / 1_000L).coerceAtLeast(1L)}d"
        diff < 3_600_000L -> "${(diff / 60_000L).coerceAtLeast(1L)}m"
        diff < 86_400_000L -> "${(diff / 3_600_000L).coerceAtLeast(1L)}j"
        else -> "${(diff / 86_400_000L).coerceAtLeast(1L)}h"
    }
}

@Composable
fun LikesBadge(likeCount: Int) {
    val semantic = LocalMallHuntColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (likeCount > 0) semantic.soldOutBg else MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = MhIcons.FavoriteFilled,
                contentDescription = "Jumlah Like",
                tint = if (likeCount > 0) semantic.likeRed else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = formatCompactMetric(likeCount),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold).tabularNumbers(),
                color = if (likeCount > 0) semantic.soldOutText else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ValidityBadge(validity: PromoValidityStatus) {
    val semantic = LocalMallHuntColors.current
    val (bg, text) = when (validity) {
        PromoValidityStatus.AKTIF -> semantic.freeBg to semantic.freeText
        PromoValidityStatus.KEDALUWARSA -> semantic.soldOutBg to semantic.soldOutText
        PromoValidityStatus.PERLU_VERIFIKASI -> semantic.warningBg to semantic.warningText
    }
    PillBadge(text = validity.label, bgColor = bg, textColor = text)
}

@Composable
fun EffortBadge(effort: EffortLevel) {
    val semantic = LocalMallHuntColors.current
    val (bg, text) = when (effort) {
        EffortLevel.GRATIS_MURNI -> semantic.freeBg to semantic.freeText
        EffortLevel.MODAL_REVIEW -> semantic.reviewBg to semantic.reviewText
        EffortLevel.SYARAT_BELANJA -> semantic.warningBg to semantic.warningText
    }
    PillBadge(text = effort.shortLabel, bgColor = bg, textColor = text)
}

@Composable
fun StockBadge(status: StockStatus) {
    val semantic = LocalMallHuntColors.current
    val (bg, text) = when (status) {
        StockStatus.TERSEDIA -> semantic.freeBg to semantic.freeText
        StockStatus.HABIS -> semantic.soldOutBg to semantic.soldOutText
        StockStatus.BELUM_TERVERIFIKASI -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    PillBadge(text = status.label, bgColor = bg, textColor = text)
}

@Composable
fun PillBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniTogglePill(
    label: String,
    active: Boolean,
    activeBg: Color,
    activeText: Color,
    onClick: () -> Unit,
    testTag: String
) {
    CardActionChip(
        label = label,
        icon = if (active) MhIcons.Check else null,
        onClick = onClick,
        testTag = testTag,
        activeBg = if (active) activeBg else null,
        activeText = activeText
    )
}

/**
 * Satu bentuk tombol untuk semua aksi di kartu (Ada, Habis, Maps, sumber): tinggi sama, garis tipis,
 * terisi warna saat aktif. Sebelumnya tiap tombol punya ukuran & gaya sendiri sehingga barisnya berantakan.
 */
@Composable
private fun CardActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
    testTag: String,
    iconDescription: String? = null,
    activeBg: Color? = null,
    activeText: Color = MaterialTheme.colorScheme.onSurface
) {
    val semantic = LocalMallHuntColors.current
    val fg = if (activeBg != null) activeText else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = activeBg ?: MaterialTheme.colorScheme.surface,
        border = if (activeBg != null) null else BorderStroke(1.dp, semantic.hairline),
        modifier = Modifier
            .height(34.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = iconDescription,
                    tint = fg,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1
            )
        }
    }
}
