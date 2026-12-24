package id.hpdealfinder.ui.mall

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.Mall
import id.hpdealfinder.discovery.MallBrowser
import id.hpdealfinder.discovery.MallSection
import id.hpdealfinder.discovery.MallSummary
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.discovery.SmartCatalog
import id.hpdealfinder.discovery.Tenant
import id.hpdealfinder.discovery.TenantCategory
import id.hpdealfinder.discovery.TenantDirectory
import id.hpdealfinder.ui.components.VerificationBadge
import id.hpdealfinder.ui.glasmio.GlasmioSearchBar
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.location.SheetChip
import id.hpdealfinder.ui.theme.LocalMallHuntColors
import java.util.Locale

/** Baris mall di puncak filter Mall. */
@Immutable
internal class MallShelf(val malls: List<MallSummary>, val onOpen: (String) -> Unit, val onOpenAll: () -> Unit)

@Composable
internal fun MallRow(shelf: MallShelf, modifier: Modifier = Modifier) {
    val border = BorderStroke(1.dp, LocalMallHuntColors.current.cardBorder)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.testTag("mall_row")
    ) {
        items(shelf.malls.take(MAX_IN_ROW), key = { it.mall.id }) { summary ->
            Surface(
                onClick = { shelf.onOpen(summary.mall.id) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = border,
                modifier = Modifier.testTag("mall_${summary.mall.id}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .heightIn(min = 60.dp)
                        .widthIn(min = 120.dp, max = 210.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = summary.mall.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary.caption(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item(key = "all") {
            Surface(
                onClick = shelf.onOpenAll,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = border,
                modifier = Modifier.testTag("mall_all")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 14.dp)
                ) {
                    Icon(MhIcons.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    Text("Semua mall", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

private fun MallSummary.caption(): String = if (offerCount > 0) "$regionName · $offerCount info" else regionName

/** Daftar semua mall, atau halaman satu mall bila [mallId] diisi. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MallSheet(
    catalog: SmartCatalog,
    offers: Map<String, List<PromoItem>>,
    mallId: String?,
    homeRegionId: String,
    nowMillis: Long,
    onSelect: (String?) -> Unit,
    onOpenOffer: (PromoItem, List<PromoItem>) -> Unit,
    onOpenLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlasmioTheme.colors.groupedBackground
    ) {
        MallSheetBody(catalog, offers, mallId, homeRegionId, nowMillis, onSelect, onOpenOffer, onOpenLink)
    }
}

@Composable
internal fun MallSheetBody(
    catalog: SmartCatalog,
    offers: Map<String, List<PromoItem>>,
    mallId: String?,
    homeRegionId: String,
    nowMillis: Long,
    onSelect: (String?) -> Unit,
    onOpenOffer: (PromoItem, List<PromoItem>) -> Unit,
    onOpenLink: (String) -> Unit
) {
    // Dibuka dari daftar: tombol kembali pulang ke daftar, bukan menutup sheet.
    var cameFromList by rememberSaveable { mutableStateOf(mallId == null) }
    val mall = catalog.malls[mallId]
    if (mall == null) {
        MallList(catalog, offers, homeRegionId, onOpen = {
            cameFromList = true
            onSelect(it)
        })
    } else {
        BackHandler(enabled = cameFromList) { onSelect(null) }
        MallPage(catalog, mall, offers[mall.id].orEmpty(), nowMillis, onBack = { onSelect(null) }, onOpenOffer, onOpenLink)
    }
}

@Composable
private fun MallList(catalog: SmartCatalog, offers: Map<String, List<PromoItem>>, homeRegionId: String, onOpen: (String) -> Unit) {
    val colors = GlasmioTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(catalog, offers, query, homeRegionId) { MallBrowser.search(catalog, query, homeRegionId, offers.mapValues { it.value.size }) }
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .testTag("mall_list")
    ) {
        item(key = "title") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                SheetTitle("Mall")
                GlasmioSearchBar(query, { query = it }, "Cari nama mall atau wilayah")
            }
        }
        if (found.isEmpty()) {
            item(key = "empty") { Note("Tidak ada mall dengan nama itu di daftar Newst.") }
        }
        found.groupBy { it.regionName }.forEach { (region, malls) ->
            item(key = "region_$region") {
                Text(
                    text = region,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
                )
            }
            items(malls, key = { it.mall.id }) { summary ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable { onOpen(summary.mall.id) }
                        .testTag("mall_item_${summary.mall.id}")
                ) {
                    Text(
                        text = summary.mall.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.content,
                        modifier = Modifier.weight(1f)
                    )
                    if (summary.offerCount > 0) {
                        Text("${summary.offerCount} info", style = MaterialTheme.typography.bodySmall, color = colors.secondaryContent)
                    }
                }
            }
        }
    }
}

@Composable
private fun MallPage(
    catalog: SmartCatalog,
    mall: Mall,
    offers: List<PromoItem>,
    nowMillis: Long,
    onBack: () -> Unit,
    onOpenOffer: (PromoItem, List<PromoItem>) -> Unit,
    onOpenLink: (String) -> Unit
) {
    val directory = remember(catalog, mall.id) { catalog.tenantsOf(mall.id) }
    val bySection = remember(offers) {
        MallSection.entries.associateWith { section -> offers.filter { section in MallBrowser.sectionsOf(it) } }
    }
    var picked by rememberSaveable(mall.id) { mutableStateOf<MallSection?>(null) }
    val section = picked ?: MallSection.entries.firstOrNull { !bySection[it].isNullOrEmpty() }
        ?: if (directory != null) MallSection.TENANTS else MallSection.PROMOS
    var tenantQuery by rememberSaveable(mall.id) { mutableStateOf("") }
    var tenantCategory by rememberSaveable(mall.id) { mutableStateOf<TenantCategory?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 30.dp),
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .testTag("mall_page")
    ) {
        item(key = "header") { MallHeader(mall, catalog.regions.nameOf(mall.regionId), onBack, onOpenLink) }
        item(key = "sections") {
            LazyRow(
                // Bagian yang terpilih sendiri harus langsung terlihat, juga bila letaknya di ujung baris.
                state = rememberLazyListState(initialFirstVisibleItemIndex = section.ordinal),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                items(MallSection.entries, key = { it.name }) { entry ->
                    val count = if (entry == MallSection.TENANTS) directory?.tenants?.size ?: 0 else bySection[entry].orEmpty().size
                    SheetChip(if (count > 0) "${entry.label} $count" else entry.label, section == entry, "mall_section_${entry.name}") { picked = entry }
                }
            }
        }
        if (section == MallSection.TENANTS) {
            tenants(mall, directory, tenantQuery, { tenantQuery = it }, tenantCategory, { tenantCategory = it }, onOpenLink)
        } else {
            val shown = bySection[section].orEmpty()
            if (shown.isEmpty()) {
                item(key = "no_offers") { NoOffers(mall, section, onOpenLink) }
            } else {
                items(shown, key = { "offer_${it.id}" }) { offer -> OfferRow(offer, nowMillis, onClick = { onOpenOffer(offer, shown) }) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MallHeader(mall: Mall, regionName: String, onBack: () -> Unit, onOpenLink: (String) -> Unit) {
    val colors = GlasmioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SheetTitle(mall.name, Modifier.testTag("mall_name"))
                Text(
                    text = if (mall.district.isBlank() || mall.district in regionName) regionName else "${mall.district}, $regionName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryContent
                )
            }
            IconButton(onClick = onBack, modifier = Modifier.testTag("btn_mall_list")) {
                Icon(MhIcons.Storefront, contentDescription = "Semua mall", tint = colors.content)
            }
        }
        if (mall.address.isNotBlank()) {
            Text(mall.address, style = MaterialTheme.typography.bodyMedium, color = colors.content)
        }
        Text(
            text = if (mall.isAddressOfficial) "Alamat dari situs resmi" else "Letak dari OpenStreetMap, belum dicocokkan dengan situs resmi",
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryContent,
            modifier = Modifier.testTag("mall_address_source")
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val query = Uri.encode("${mall.name} $regionName")
            LinkChip("Rute", MhIcons.LocationOn, "https://www.google.com/maps/search/?api=1&query=$query", onOpenLink)
            LinkChip("Situs resmi", MhIcons.Public, mall.website, onOpenLink)
            LinkChip("Promo resmi", MhIcons.LocalOffer, mall.promoUrl, onOpenLink)
            LinkChip("Acara resmi", MhIcons.CalendarMonth, mall.eventUrl, onOpenLink)
            mall.handles.firstOrNull()?.let { LinkChip("@$it", MhIcons.Forum, "https://www.threads.com/@$it", onOpenLink) }
        }
    }
}

@Composable
private fun LinkChip(label: String, icon: ImageVector, url: String, onOpenLink: (String) -> Unit) {
    if (url.isBlank()) return
    AssistChip(
        onClick = { onOpenLink(url) },
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        shape = CircleShape
    )
}

@Composable
private fun OfferRow(offer: PromoItem, nowMillis: Long, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    val isDeal = PromoVerifier.isDeal(offer)
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("mall_offer_${offer.id}")
    ) {
        Text(offer.namaEvent, style = MaterialTheme.typography.titleSmall, color = colors.content, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (isDeal && offer.freeItem.isNotBlank()) {
            Text(offer.freeItem, style = MaterialTheme.typography.bodyMedium, color = colors.content, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isDeal) VerificationBadge(PromoVerifier.currentStatus(offer, nowMillis))
            Text(
                text = when {
                    !isDeal -> offer.authorHandle
                    offer.tanggalBerakhir.isBlank() || offer.tanggalBerakhir == PromoDateParser.NOT_MENTIONED -> "Tanggal berakhir tidak disebutkan"
                    else -> "Sampai ${offer.tanggalBerakhir}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NoOffers(mall: Mall, section: MallSection, onOpenLink: (String) -> Unit) {
    val official = (if (section == MallSection.EVENTS) listOf(mall.eventUrl, mall.promoUrl) else listOf(mall.promoUrl, mall.eventUrl)) + mall.website
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Note("Belum ada info ${section.label.lowercase(Locale.ROOT)} dari sumber yang dibaca Newst. Bisa jadi ada di situs atau akun resminya.", Modifier.testTag("mall_no_offers"))
        official.firstOrNull { it.isNotBlank() }?.let { url ->
            OutlinedButton(onClick = { onOpenLink(url) }, shape = CircleShape) { Text("Lihat di situs resmi") }
        }
    }
}

private fun LazyListScope.tenants(
    mall: Mall,
    directory: TenantDirectory?,
    query: String,
    onQuery: (String) -> Unit,
    category: TenantCategory?,
    onCategory: (TenantCategory?) -> Unit,
    onOpenLink: (String) -> Unit
) {
    if (directory == null) {
        item(key = "no_tenants") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Note("Newst belum punya daftar tenant mall ini.", Modifier.testTag("mall_no_tenants"))
                listOf(mall.directoryUrl, mall.website).firstOrNull { it.isNotBlank() }?.let { url ->
                    OutlinedButton(onClick = { onOpenLink(url) }, shape = CircleShape) { Text("Buka direktori resmi") }
                }
            }
        }
        return
    }
    item(key = "tenant_filter") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            GlasmioSearchBar(query, onQuery, "Cari tenant", modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val present = directory.tenants.map { it.category }.distinct().sorted()
                items(present, key = { it.name }) { entry ->
                    SheetChip(entry.label, category == entry, "tenant_category_${entry.name}") { onCategory(entry.takeIf { it != category }) }
                }
            }
            Text(
                text = "Dari direktori resmi, dicek ${directory.checkedAt}. Tenant bisa sudah berubah.",
                style = MaterialTheme.typography.bodySmall,
                color = GlasmioTheme.colors.secondaryContent,
                modifier = Modifier
                    .clickable(onClickLabel = "Buka direktori resmi") { onOpenLink(directory.source) }
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }
    }
    val shown = directory.tenants.withIndex().filter { (_, tenant) ->
        (category == null || tenant.category == category) && tenant.name.contains(query.trim(), ignoreCase = true)
    }
    if (shown.isEmpty()) item(key = "tenant_none") { Note("Tidak ada tenant yang cocok.", Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) }
    items(shown, key = { "tenant_${it.index}" }) { TenantRow(it.value) }
}

@Composable
private fun TenantRow(tenant: Tenant) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .testTag("tenant")
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(tenant.name, style = MaterialTheme.typography.titleSmall, color = colors.content)
            Text(tenant.category.label, style = MaterialTheme.typography.bodySmall, color = colors.secondaryContent)
        }
        Text(tenant.floor, style = MaterialTheme.typography.bodySmall, color = colors.secondaryContent)
    }
}

@Composable
private fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = GlasmioTheme.colors.content,
        modifier = modifier
    )
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = GlasmioTheme.colors.secondaryContent, modifier = modifier)
}

private const val MAX_IN_ROW = 12
