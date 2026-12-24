package id.hpdealfinder.ui.components

import id.hpdealfinder.ui.icons.MhIcons

import id.hpdealfinder.ui.motion.popOnChange
import id.hpdealfinder.ui.motion.rememberTapHaptic
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.PromoValidityStatus
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.articleLabel
import id.hpdealfinder.data.scraper.ThreadsSessionGuard
import id.hpdealfinder.discovery.PromoAnnotator
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.ui.glasmio.GlasmioGroupedSection
import id.hpdealfinder.ui.glasmio.GlasmioSectionDivider
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.theme.LocalMallHuntColors
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.data.ClaudeReferral
import id.hpdealfinder.data.FeedPicker
import id.hpdealfinder.ui.discover.DealTicket
import id.hpdealfinder.ui.discover.ReferralActions
import id.hpdealfinder.ui.discover.deadlineLabel
import androidx.compose.runtime.remember

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PromoDetailBody(
    item: PromoItem,
    onToggleSave: () -> Unit,
    onDeleteSaved: () -> Unit,
    onUpdateStock: (StockStatus) -> Unit,
    onOpenSource: (String) -> Unit,
    onOpenInAppThreads: (String) -> Unit,
    /** false saat artikel ini hanya menunggu di belakang: videonya dijeda. */
    active: Boolean = true,
    onShared: () -> Unit = {},
    /** Status verifikasi dan riwayatnya, lihat [PromoTrustSection]. Hanya dipasang untuk penawaran. */
    trustSection: @Composable () -> Unit = {}
) {
    val isDeal = PromoVerifier.isDeal(item)
    val isNews = item.kategori == KategoriPromo.BERITA
    val semantic = LocalMallHuntColors.current
    val glassColors = GlasmioTheme.colors
    val isArticle = articleLabel(item.sourceChannel) != null
    val context = LocalContext.current
    val tapHaptic = rememberTapHaptic()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Author row (Threads header)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ThreadsAuthorAvatar(
                avatarUrl = item.authorAvatarUrl,
                handle = item.authorHandle,
                size = 42.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.authorHandle.ifBlank { "@threads" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glassColors.content
                    )
                    if (item.isAuthorVerified) {
                        Icon(
                            imageVector = MhIcons.VerifiedFilled,
                            contentDescription = "Terverifikasi",
                            tint = semantic.verifiedBlue,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = MallHuntConstants.formatRelativeTimeWib(item.eventTimestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.secondaryContent
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isDeal) VerificationBadge(PromoVerifier.currentStatus(item, System.currentTimeMillis()))
            if (!item.isFromFeed) {
                DealTemperatureBadge(item = item)
                if (!isArticle) LikesBadge(likeCount = item.likeCount)
            }
            if (!isNews && (!isDeal || item.validityStatus == PromoValidityStatus.AKTIF)) ValidityBadge(item.validityStatus)
            if (!item.isFromFeed && !ClaudeReferral.isReferral(item)) EffortBadge(item.effortLevel)
            PillBadge(
                text = item.kategori.label,
                bgColor = MaterialTheme.colorScheme.surfaceVariant,
                textColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.relevanceScore > 0) {
                PillBadge(
                    text = "Relevansi ${item.relevanceScore}%",
                    bgColor = semantic.reviewBg,
                    textColor = semantic.reviewText
                )
            }
            if (item.statusStok == StockStatus.TERSEDIA || !isDeal && !isNews) StockBadge(item.statusStok)
        }

        Text(
            text = item.namaEvent,
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = glassColors.content
        )

        if (item.freeItem.isNotBlank()) {
            DealTicket(
                benefit = item.freeItem,
                style = remember(item) { CategoryStyles.of(item) },
                deadline = remember(item.tanggalBerakhir) { deadlineLabel(item) },
                maxLines = 4
            )
        }

        val referralLinks = remember(item) { ClaudeReferral.linksOf(item) }
        referralLinks.forEach { ReferralActions(url = it, onOpen = onOpenSource) }

        // Full Threads Media (Photos + Video Player)
        if (item.imageUrls.isNotEmpty() || !item.videoUrl.isNullOrBlank()) {
            PromoMediaPreview(
                imageUrls = item.imageUrls,
                videoUrl = item.videoUrl,
                promoId = "detail_${item.id}",
                mediaHeight = 230.dp,
                allowInlineVideoToggle = false,
                zoomable = true,
                playing = active
            )
        }

        if (item.ringkasan.isNotBlank() && !item.ringkasan.equals(item.namaEvent, ignoreCase = true)) {
            Text(
                text = item.ringkasan,
                style = MaterialTheme.typography.bodyLarge,
                color = glassColors.content
            )
        }

        if (item.detectedCapabilities.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Konteks Terdeteksi (AI Lokal)",
                    style = MaterialTheme.typography.labelMedium,
                    color = glassColors.secondaryContent
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item.detectedCapabilities.forEach { cap ->
                        PillBadge(
                            text = capabilityLabel(cap),
                            bgColor = MaterialTheme.colorScheme.surfaceVariant,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isDeal) trustSection()

        // Full claim checklist inside Glasmio grouped section
        if (!isNews) GlasmioGroupedSection(title = "Syarat & Cara Klaim") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (item.syaratKlaim.isEmpty()) {
                    Text(
                        text = "Syaratnya tidak disebutkan sumber.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.secondaryContent
                    )
                }
                item.syaratKlaim.forEachIndexed { idx, step ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = MhIcons.CheckCircle,
                            contentDescription = null,
                            tint = glassColors.accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glassColors.content
                        )
                    }
                }
            }
        }

        if (!item.authorReplyNote.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = glassColors.elevatedBackground,
                border = BorderStroke(0.6.dp, glassColors.separator),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "↳ Balasan pembuat thread: ${item.authorReplyNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.secondaryContent,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Metadata in iOS / Glasmio grouped table. Baris yang tidak berlaku untuk sumbernya dilewati, bukan diisi nol.
        val place = if (isDeal || isNews) placeOf(item) else "${item.namaMall} (${item.kotaLokasi})"
        GlasmioGroupedSection(title = if (isNews) "Detail Berita" else "Detail Info Promo") {
            if (place != null || isDeal) {
                DetailLine("Lokasi / Platform", place ?: "Tidak disebutkan sumber")
                GlasmioSectionDivider()
            }
            DetailLine("Waktu Muncul", MallHuntConstants.formatExactAppearanceWib(item.eventTimestampMillis))
            GlasmioSectionDivider()
            if (!item.isFromFeed && !isArticle) {
                DetailLine("Interaksi Threads", "${item.likeCount} like · ${item.replyCount} balasan · ${item.repostCount} repost")
                GlasmioSectionDivider()
            }
            if (!isNews) {
                DetailLine("Periode Promo", "${item.periodeTeks} (Mulai: ${item.tanggalMulai} · Batas: ${item.tanggalBerakhir})")
                GlasmioSectionDivider()
                val daysLeft = PromoDateParser.daysUntil(item.tanggalBerakhir)
                if (daysLeft != null) {
                    DetailLine(
                        "Sisa Waktu Promo",
                        when {
                            daysLeft < 0 -> "Sudah berakhir"
                            daysLeft == 0 -> "Berakhir hari ini"
                            daysLeft == 1 -> "Berakhir besok"
                            else -> "Berakhir dalam $daysLeft hari"
                        }
                    )
                    GlasmioSectionDivider()
                }
                DetailLine("Batas Kuota", item.kuotaInfo.ifBlank { "Tidak disebutkan" })
                GlasmioSectionDivider()
            }
            DetailLine("Status AI", if (item.isFromFeed) item.aiSourceLabel else "${item.aiSourceLabel} (Skor relevansi ${item.relevanceScore}%)")
            if (item.isSaved) {
                GlasmioSectionDivider()
                val remDays = MallHuntConstants.remainingSavedDays(item.expiresAtMillis)
                DetailLine("Masa Simpan", "Auto-hapus dalam $remDays hari (maks. 14 hari sejak disimpan)")
            } else if (!item.isFromFeed) {
                GlasmioSectionDivider()
                DetailLine("Kesegaran Feed", "Tampil di feed maksimal ${FeedPicker.remainingDays(item)} hari lagi")
            }
        }

        if (!isNews && !PromoAnnotator.isUnknownPlace(item.namaMall)) {
            OutlinedButton(
                onClick = {
                    val mapsUrl = "https://www.google.com/maps/search/?api=1&query=${Uri.encode("${item.namaMall} ${item.kotaLokasi}")}"
                    onOpenSource(mapsUrl)
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("detail_open_maps")
            ) {
                Icon(
                    imageVector = MhIcons.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Rute Google Maps (${item.namaMall})", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Stock quick update
        if (!isNews) {
            Text(
                text = "Update Status Stok di Lokasi",
                style = MaterialTheme.typography.titleSmall,
                color = glassColors.content
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onUpdateStock(StockStatus.TERSEDIA) },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("detail_stock_ada")
                ) {
                    Text("Tersedia")
                }
                OutlinedButton(
                    onClick = { onUpdateStock(StockStatus.HABIS) },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("detail_stock_habis")
                ) {
                    Text("Stok Habis")
                }
            }
        }

        // Link referral bukan postingan Threads: dibuka lewat tombolnya sendiri di atas.
        val (postLinks, siteLinks) = item.sourceLinks.filter { it.url !in referralLinks }
            .partition { ThreadsSessionGuard.isThreadsUrl(it.url) || !it.url.startsWith("https://") }
        if (siteLinks.isNotEmpty()) {
            Text(
                text = "Sumber Asli",
                style = MaterialTheme.typography.titleSmall,
                color = glassColors.content
            )
            siteLinks.forEachIndexed { idx, src ->
                OutlinedButton(
                    onClick = { onOpenSource(src.url) },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("detail_site_$idx")
                ) {
                    Icon(
                        imageVector = MhIcons.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = "Buka ${src.title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (postLinks.isNotEmpty()) {
            Text(
                text = if (isArticle) "Baca artikel aslinya" else "Buka Postingan Threads Asli (${postLinks.size})",
                style = MaterialTheme.typography.titleSmall,
                color = glassColors.content
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                postLinks.forEachIndexed { idx, src ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Browser di dalam aplikasi hanya untuk Threads; artikel dibuka di browser HP.
                        if (!isArticle) OutlinedButton(
                            onClick = { onOpenInAppThreads(src.url) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("detail_source_inapp_$idx")
                        ) {
                            Text(text = "Buka di APK", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenSource(src.url) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("detail_source_$idx")
                        ) {
                            Icon(
                                imageVector = MhIcons.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = if (isArticle) src.title.ifBlank { "Buka di browser" } else "App Threads", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    tapHaptic()
                    onToggleSave()
                },
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("detail_toggle_save")
            ) {
                Icon(
                    imageVector = if (item.isSaved) MhIcons.BookmarkFilled else MhIcons.Bookmark,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .popOnChange(item.isSaved)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(if (item.isSaved) "Tersimpan (14 hr)" else "Simpan Ringkasan")
            }

            OutlinedButton(
                onClick = {
                    tapHaptic()
                    sharePromo(context, item)
                    onShared()
                },
                shape = CircleShape,
                modifier = Modifier
                    .height(50.dp)
                    .testTag("detail_share")
            ) {
                Icon(
                    imageVector = MhIcons.Share,
                    contentDescription = "Bagikan promo"
                )
            }

            if (item.isSaved) {
                OutlinedButton(
                    onClick = onDeleteSaved,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("detail_delete_saved")
                ) {
                    Icon(
                        imageVector = MhIcons.DeleteOutline,
                        contentDescription = "Hapus Ringkasan"
                    )
                }
            }
        }
    }
}

private fun capabilityLabel(code: String): String = when (code) {
    "AI_TERDETEKSI" -> "AI Muncul Saat Ini"
    "MEDIA_SOSIAL" -> "Postingan Media Sosial"
    "BARANG_GRATIS" -> "Barang Gratis / Hibah"
    "MAKANAN_MINUMAN_GRATIS" -> "Makanan & Minuman Gratis"
    "GIVEAWAY_HADIAH" -> "Giveaway & Hadiah"
    "VOUCHER_CASHBACK" -> "Voucher & Cashback"
    "DISKON_TERSEMBUNYI" -> "Diskon & Promo Tersembunyi"
    "EVENT_MALL_GRATIS" -> "Event di Mall"
    "SAMPEL_PRODUK" -> "Sampel Produk"
    else -> code.replace('_', ' ')
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GlasmioTheme.colors.secondaryContent
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = GlasmioTheme.colors.content
        )
    }
}
