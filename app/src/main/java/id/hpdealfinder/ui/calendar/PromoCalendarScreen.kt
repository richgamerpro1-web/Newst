package id.hpdealfinder.ui.calendar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kizitonwose.calendar.compose.HorizontalCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.core.DayPosition
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.discover.isDealClosed
import id.hpdealfinder.ui.icons.MhIcons
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val WEEKDAYS = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

/** Kalender promo: titik di tanggal berakhir / mulai, lalu daftar promonya di bawah. */
@Composable
fun PromoCalendarScreen(
    items: List<PromoItem>,
    nowMillis: Long,
    onClose: () -> Unit,
    /** Promo yang dibuka beserta semua promo di tanggal itu (untuk digeser di layar baca). */
    onOpen: (PromoItem, List<PromoItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember(nowMillis / 60_000L) { PromoCalendar.today(nowMillis) }
    val days = remember(items) { PromoCalendar.build(items) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = picked?.let(LocalDate::parse) ?: remember(days, today) { PromoCalendar.nearest(days, today) }
    val day = days[selected] ?: PromoDay()

    val calendar = rememberCalendarState(
        startMonth = remember { YearMonth.from(today).minusMonths(1) },
        endMonth = remember { YearMonth.from(today).plusMonths(12) },
        firstVisibleMonth = remember { YearMonth.from(today) },
        firstDayOfWeek = DayOfWeek.MONDAY
    )
    val scope = rememberCoroutineScope()
    LaunchedEffect(selected) { calendar.scrollToMonth(YearMonth.from(selected)) }
    BackHandler(onBack = onClose)

    val endColor = MaterialTheme.colorScheme.secondary
    val startColor = CategoryStyles.Gratis.glow

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            // Sentuhan di area kosong tidak boleh menembus ke feed di belakang.
            .pointerInput(Unit) {}
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("promo_calendar")
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("btn_calendar_close")) {
                    Icon(MhIcons.ArrowBack, contentDescription = "Tutup kalender", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    "Kalender Promo",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "calendar") {
                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            val month = calendar.firstVisibleMonth.yearMonth
                            MonthBar(
                                label = "${PromoCalendar.monthName(month.monthValue)} ${month.year}",
                                canPrevious = month > calendar.startMonth,
                                canNext = month < calendar.endMonth,
                                onMove = { step -> scope.launch { calendar.animateScrollToMonth(month.plusMonths(step)) } }
                            )
                            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp).clearAndSetSemantics { }) {
                                WEEKDAYS.forEach {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            HorizontalCalendar(
                                state = calendar,
                                dayContent = { cell ->
                                    if (cell.position == DayPosition.MonthDate) {
                                        DayCell(
                                            date = cell.date,
                                            promos = days[cell.date],
                                            isToday = cell.date == today,
                                            isSelected = cell.date == selected,
                                            endColor = endColor,
                                            startColor = startColor,
                                            onClick = { picked = cell.date.toString() }
                                        )
                                    }
                                }
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            ) {
                                Legend(endColor, "Berakhir")
                                Legend(startColor, "Mulai")
                            }
                        }
                    }
                }
                item(key = "date") {
                    Text(
                        text = PromoCalendar.label(selected) + if (selected == today) " (hari ini)" else "",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 10.dp).testTag("calendar_selected")
                    )
                }
                if (day.ending.isEmpty() && day.starting.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            if (days.isEmpty()) "Belum ada promo yang menyebut tanggal. Tarik feed ke bawah untuk memuat promo baru."
                            else "Tidak ada promo yang mulai atau berakhir di tanggal ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("calendar_empty")
                        )
                    }
                }
                val all = (day.ending + day.starting).distinctBy { it.id }
                promoRows("Berakhir", "end", day.ending) { onOpen(it, all) }
                promoRows("Mulai", "start", day.starting) { onOpen(it, all) }

                val undated = items.count { PromoCalendar.dateOf(it.tanggalBerakhir) == null && PromoCalendar.startOf(it) == null }
                if (undated > 0) {
                    item(key = "undated") {
                        Text(
                            "$undated promo lain tidak menyebut tanggal, jadi tidak ada di kalender.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp).testTag("calendar_undated")
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.promoRows(title: String, keyPrefix: String, promos: List<PromoItem>, onOpen: (PromoItem) -> Unit) {
    if (promos.isEmpty()) return
    item(key = "${keyPrefix}_title") {
        Text(
            "$title (${promos.size})",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    items(promos, key = { "${keyPrefix}_${it.id}" }) { PromoRow(it) { onOpen(it) } }
}

@Composable
private fun MonthBar(label: String, canPrevious: Boolean, canNext: Boolean, onMove: (Long) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = { onMove(-1) }, enabled = canPrevious) {
            Icon(MhIcons.ArrowBack, contentDescription = "Bulan sebelumnya", modifier = Modifier.size(20.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).testTag("calendar_month")
        )
        IconButton(onClick = { onMove(1) }, enabled = canNext, modifier = Modifier.testTag("btn_calendar_next")) {
            Icon(MhIcons.ArrowBack, contentDescription = "Bulan berikutnya", modifier = Modifier.size(20.dp).graphicsLayer { scaleX = -1f })
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    promos: PromoDay?,
    isToday: Boolean,
    isSelected: Boolean,
    endColor: Color,
    startColor: Color,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val description = buildString {
        append(PromoCalendar.label(date))
        if (isToday) append(", hari ini")
        promos?.ending?.size?.takeIf { it > 0 }?.let { append(", $it promo berakhir") }
        promos?.starting?.size?.takeIf { it > 0 }?.let { append(", $it promo mulai") }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(2.dp)
            .clip(shape)
            .background(if (isSelected) scheme.onBackground else Color.Transparent)
            .then(if (isToday) Modifier.border(1.5.dp, endColor, shape) else Modifier)
            .clickable(onClick = onClick)
            .testTag("day_$date")
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                selected = isSelected
                onClick { onClick(); true }
            }
    ) {
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (promos != null) FontWeight.ExtraBold else FontWeight.Normal),
            color = if (isSelected) scheme.background else scheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(6.dp)) {
            if (!promos?.ending.isNullOrEmpty()) Dot(endColor)
            if (!promos?.starting.isNullOrEmpty()) Dot(startColor)
        }
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(6.dp).background(color, CircleShape))

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Dot(color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PromoRow(item: PromoItem, onClick: () -> Unit) {
    val style = CategoryStyles.of(item)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().testTag("calendar_promo_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(style.brush)
            ) { Icon(style.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            Column(Modifier.weight(1f)) {
                Text(
                    item.namaEvent,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.namaMall + if (isDealClosed(item)) " · Sudah habis" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
