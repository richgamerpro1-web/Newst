package id.hpdealfinder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.glasmio.GlasmioTheme

/** Baris filter kategori di bawah header. Tetap terlihat saat feed digulir; geserannya hanya mendatar di baris ini. */
@Composable
internal fun FeedCategoryStrip(selected: FeedCategory, onSelect: (FeedCategory) -> Unit, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (selected.ordinal - 1).coerceAtLeast(0))
    LaunchedEffect(selected) {
        // Filter aktif digeser ke tengah supaya tetangganya di kedua sisi ikut terlihat.
        val info = listState.layoutInfo
        val chip = info.visibleItemsInfo.firstOrNull { it.index == selected.ordinal }
        val width = info.viewportSize.width
        listState.animateScrollToItem(selected.ordinal, scrollOffset = -(width - (chip?.size ?: (width / 4))) / 2)
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .testTag("category_strip")
    ) {
        items(FeedCategory.entries, key = { it.name }) { category ->
            CategoryChip(category, isSelected = category == selected, onClick = { onSelect(category) })
        }
    }
}

@Composable
private fun CategoryChip(category: FeedCategory, isSelected: Boolean, onClick: () -> Unit) {
    val background = if (isSelected) CategoryStyles.of(category).brush else SolidColor(MaterialTheme.colorScheme.surfaceVariant)
    // Area sentuh 44 dp walau pilnya terlihat 34 dp.
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 3.dp)
            .testTag("chip_category_${category.name}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(34.dp)
                .clip(CircleShape)
                .background(background)
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = category.label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                color = if (isSelected) Color.White else GlasmioTheme.colors.content,
                maxLines = 1
            )
        }
    }
}
