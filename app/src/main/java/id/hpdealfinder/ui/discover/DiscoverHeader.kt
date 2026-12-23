package id.hpdealfinder.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.flameFlicker
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.rememberReduceMotion
import kotlin.math.abs

/** Pintasan fitur di puncak feed. */
@Immutable
data class QuickAction(
    val label: String,
    val icon: ImageVector,
    val style: CategoryStyle,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        trailing()
    }
}

/** Deretan pintasan: fitur yang dulu tersembunyi di menu titik tiga kini satu ketukan. */
@Composable
fun QuickActionRow(actions: List<QuickAction>, modifier: Modifier = Modifier) {
    // Di HP sempit tulisannya dikecilkan satu tingkat supaya "Kalender" tetap utuh.
    val label = if (LocalConfiguration.current.screenWidthDp < 350) MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp) else MaterialTheme.typography.labelMedium
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        actions.forEach { action ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .pressScale(0.92f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = action.onClick)
                    .padding(vertical = 4.dp)
                    .testTag(action.testTag)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        // Enam tombol di HP sempit: kotaknya mengecil tapi tetap persegi.
                        .widthIn(max = 56.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(action.style.brush)
                ) {
                    Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                }
                Text(
                    text = action.label,
                    style = label,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Korsel promo terpanas: kartu besar dengan foto (atau gradien cair) yang bergeser paralaks. */
@Composable
fun SpotlightCarousel(
    items: List<PromoItem>,
    onOpen: (PromoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val pager = rememberPagerState { items.size }
    val reduceMotion = rememberReduceMotion()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Paling panas") {
            Icon(
                MhIcons.LocalFireDepartmentFilled,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .size(20.dp)
                    .flameFlicker()
            )
            Spacer(Modifier.weight(1f))
            PagerDots(pager, items.size)
        }
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 10.dp,
            key = { items[it].id },
            modifier = Modifier.testTag("spotlight_pager")
        ) { page ->
            SpotlightCard(
                item = items[page],
                running = pager.settledPage == page,
                parallax = {
                    if (reduceMotion) 0f else (pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                },
                onClick = { onOpen(items[page]) }
            )
        }
    }
}

@Composable
private fun SpotlightCard(item: PromoItem, running: Boolean, parallax: () -> Float, onClick: () -> Unit) {
    val style = remember(item) { CategoryStyles.of(item) }
    val image = item.imageUrls.firstOrNull()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .graphicsLayer {
                val s = 1f - 0.05f * abs(parallax())
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(30.dp))
            .clickable(onClickLabel = "Buka detail promo", onClick = onClick)
            .testTag("spotlight_${item.id}")
    ) {
        MeshBackdrop(
            colors = listOf(style.start, style.end, lerp(style.end, style.glow, 0.45f), lerp(style.start, Color.Black, 0.35f)),
            running = running && image == null,
            modifier = Modifier.fillMaxSize()
        )
        if (image != null) {
            AsyncImage(
                model = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.18f
                        scaleY = 1.18f
                        translationX = parallax() * size.width * 0.09f
                    }
            )
        } else {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.13f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 26.dp, y = (-14).dp)
                    .size(170.dp)
                    .graphicsLayer {
                        rotationZ = 14f
                        translationX = parallax() * 70.dp.toPx()
                    }
            )
        }
        // Gradien gelap di bawah menjaga teks putih terbaca di atas foto apa pun.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = if (image != null) 0.28f else 0f),
                        0.4f to Color.Black.copy(alpha = if (image != null) 0.30f else 0.04f),
                        1f to Color.Black.copy(alpha = if (image != null) 0.86f else 0.42f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassTag("${dealTemperature(item)}°", MhIcons.LocalFireDepartmentFilled)
                deadlineLabel(item)?.let { GlassTag("${it.first} ${it.second}", MhIcons.Schedule) }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = item.namaEvent,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.freeItem} · ${item.namaMall}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassTag(text: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.34f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun PagerDots(pager: PagerState, count: Int) {
    if (count < 2) return
    val current by remember(pager) { derivedStateOf { pager.currentPage } }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by androidx.compose.animation.core.animateDpAsState(if (i == current) 20.dp else 6.dp, label = "dot")
            Box(
                Modifier
                    .size(width = width, height = 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (i == current) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
                    )
            )
        }
    }
}
