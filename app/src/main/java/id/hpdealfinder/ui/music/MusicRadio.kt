package id.hpdealfinder.ui.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.music.AudiusCatalog
import id.hpdealfinder.music.RadioGroup
import id.hpdealfinder.music.Track
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberSteppedPhase
import id.hpdealfinder.ui.motion.rememberTapHaptic
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Halaman Radio. [found] = hasil pencarian sedunia, null selama tidak mencari. */
data class RadioUi(
    val group: RadioGroup = RadioGroup.ALL,
    val stations: LoadState<List<Track>> = LoadState(loading = true),
    val query: String = "",
    val found: LoadState<List<Track>>? = null
)

@Composable
internal fun MusicRadioPage(
    ui: RadioUi,
    now: NowInfo,
    buffering: Boolean,
    actions: MusicActions,
    onGroup: (RadioGroup) -> Unit,
    onQuery: (String) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues
) {
    val shown = ui.found ?: ui.stations
    val stations = shown.data.orEmpty()
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_radio")) {
        item(key = "head") {
            PageHeader("Radio", onBack = null) {
                IconButton(onClick = onRetry) { Icon(MhIcons.Refresh, contentDescription = "Muat ulang stasiun", tint = MusicColors.TextDim) }
            }
        }
        item(key = "tuner") {
            RadioTuner(stations, now, buffering, { i -> actions.play(stations, i) }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        item(key = "field") {
            OutlinedTextField(
                value = ui.query, onValueChange = onQuery,
                placeholder = { Text("Cari stasiun di seluruh dunia") },
                leadingIcon = { Icon(MhIcons.Search, contentDescription = null) },
                trailingIcon = { if (ui.query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(MhIcons.Close, contentDescription = "Hapus pencarian") } },
                singleLine = true, shape = RoundedCornerShape(18.dp), colors = musicFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("music_radio_field")
            )
        }
        if (ui.found == null) item(key = "groups") {
            ChoiceRow(RadioGroup.entries, ui.group, { it.label }, onGroup, Modifier.padding(vertical = 8.dp), accent = MusicColors.SecondAccent)
        }
        if (shown.stale) item(key = "stale") { StaleBanner("Daftar tersimpan: direktori radio sedang tidak terjangkau.") }
        when {
            stations.isNotEmpty() -> {
                item(key = "count") {
                    val where = when { ui.found != null -> "di seluruh dunia"; ui.group.world != null -> "dari seluruh dunia"; else -> "di Indonesia" }
                    Text("${stations.size} stasiun $where", color = MusicColors.TextDim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                }
                itemsIndexed(stations, key = { _, t -> t.id }) { i, t -> TrackRow(t, now, actions, onClick = { actions.play(stations, i) }) }
            }
            shown.loading -> item(key = "l") { SkeletonRows(7) }
            shown.error == null -> item(key = "none") { StateMessage(null, null, null, emptyText = "Belum ada stasiun di kelompok ini") }
            else -> item(key = "e") { StateMessage(shown.error, shown.message, onRetry, emptyText = "Tidak ada stasiun yang cocok") }
        }
        item(key = "credit") {
            Text(
                "Daftar stasiun dari Radio Browser, direktori komunitas berdata domain publik. Suaranya langsung dari server tiap stasiun, jadi ada yang sesekali mati dan memakai kuota sekitar 60 MB per jam.",
                color = MusicColors.TextFaint, fontSize = 11.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
            )
        }
    }
}

private val TunerItem = 104.dp

/** Tuner seperti radio lama: geser skalanya, stasiun di bawah jarum langsung diputar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RadioTuner(stations: List<Track>, now: NowInfo, buffering: Boolean, onTune: (Int) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val haptic = rememberTapHaptic()
    val tune by rememberUpdatedState(onTune)
    val latest by rememberUpdatedState(stations)
    val centered by remember(list) { derivedStateOf { list.centeredIndex() } }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var byHand by remember { mutableStateOf(false) }
    val playingIndex = stations.indexOfFirst { it.id == now.currentId }

    LaunchedEffect(dragged) { if (dragged) byHand = true }
    LaunchedEffect(centered) { if (byHand) haptic() }
    // Jarum berhenti di stasiun baru: putar setelah jeda singkat, supaya stasiun yang dilewati tidak ikut disambungkan.
    LaunchedEffect(centered, dragged, list.isScrollInProgress) {
        if (!byHand || dragged || list.isScrollInProgress) return@LaunchedEffect
        delay(350)
        byHand = false
        val picked = latest.getOrNull(centered) ?: return@LaunchedEffect
        if (picked.id != now.currentId || !now.isPlaying) tune(centered)
    }
    // Stasiun diganti dari tempat lain: skala ikut bergeser.
    LaunchedEffect(playingIndex, stations.size) {
        if (playingIndex >= 0 && !byHand && playingIndex != centered) {
            if (abs(playingIndex - centered) > 12) list.scrollToItem(playingIndex) else list.animateScrollToItem(playingIndex)
        }
    }

    GlassSurface(modifier.fillMaxWidth().height(144.dp).testTag("music_tuner"), shape = RoundedCornerShape(28.dp), strong = true) {
        val station = stations.getOrNull(centered)
        val onAir = station != null && station.id == now.currentId
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            LiveDot(active = onAir && now.isPlaying && !buffering, size = 7.dp)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(station?.title ?: "Geser untuk mencari siaran", color = MusicColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        station == null -> "Skala ini terisi begitu daftar stasiun dimuat"
                        onAir && buffering -> "Menyambung…"
                        onAir && now.isPlaying -> "Sedang mengudara · ${station.artist}"
                        else -> station.artist
                    },
                    color = MusicColors.TextDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(82.dp)) {
            LazyRow(
                state = list,
                flingBehavior = rememberSnapFlingBehavior(list, SnapPosition.Center),
                contentPadding = PaddingValues(horizontal = (maxWidth - TunerItem) / 2),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(stations, key = { _, t -> t.id }) { i, t ->
                    Column(
                        Modifier.width(TunerItem).fillMaxHeight().clickable(onClickLabel = "Putar ${t.title}") { tune(i) }
                            .graphicsLayer {
                                // Makin jauh dari jarum makin redup, seperti kaca skala yang melengkung.
                                val info = list.layoutInfo
                                val item = info.visibleItemsInfo.firstOrNull { it.index == i }
                                val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                val d = if (item == null) 1f else (abs(item.offset + item.size / 2f - mid) / (mid.coerceAtLeast(1f) + info.beforeContentPadding)).coerceIn(0f, 1f)
                                alpha = 1f - 0.45f * d
                                scaleY = 1f - 0.18f * d
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Canvas(Modifier.fillMaxWidth().height(40.dp)) {
                            val step = size.width / 8
                            for (k in 0 until 8) {
                                val x = step * (k + 0.5f) - step / 2
                                val major = k == 4
                                val h = size.height * (if (major) 0.85f else if (k % 2 == 0) 0.5f else 0.32f)
                                drawLine(Color.White.copy(alpha = if (major) 0.9f else 0.35f), Offset(x, size.height), Offset(x, size.height - h), (if (major) 2.5f else 1.5f).dp.toPx(), StrokeCap.Round)
                            }
                        }
                        Text(t.title, color = MusicColors.Text, fontSize = 10.5.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                    }
                }
            }
            TunerNeedle(noise = onAir && buffering, Modifier.fillMaxSize())
        }
    }
}

private fun LazyListState.centeredIndex(): Int {
    val info = layoutInfo
    val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: 0
}

/** Jarum merah menyala; bintik semut muncul selama stasiun masih menyambung. */
@Composable
private fun TunerNeedle(noise: Boolean, modifier: Modifier) {
    val reduceMotion = rememberReduceMotion()
    val phase = if (noise && !reduceMotion) rememberSteppedPhase(periodMs = 1_000, fps = 14) else null
    Canvas(modifier) {
        if (phase != null) {
            var seed = (phase.value * 1000).toInt() * 7_919 + 17
            for (i in 0 until 90) {
                seed = seed * 1_103_515_245 + 12_345
                val x = ((seed ushr 8) and 0xFFF) / 4095f
                seed = seed * 1_103_515_245 + 12_345
                val y = ((seed ushr 8) and 0xFFF) / 4095f
                drawRect(Color.White.copy(alpha = 0.06f + 0.22f * y), Offset(size.width * x, size.height * y), Size(3.dp.toPx(), 1.5.dp.toPx()))
            }
        }
        val x = size.width / 2
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, MusicColors.Danger.copy(alpha = 0.40f), Color.Transparent), x - 16.dp.toPx(), x + 16.dp.toPx()),
            Offset(x - 16.dp.toPx(), 0f), Size(32.dp.toPx(), 46.dp.toPx()))
        drawLine(MusicColors.Danger, Offset(x, 0f), Offset(x, 44.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
    }
}

// =====================================================================================================
// Lagu penuh gratis (Audius)
// =====================================================================================================

@Composable
internal fun MusicFreePage(
    genre: String?,
    state: LoadState<List<Track>>,
    now: NowInfo,
    actions: MusicActions,
    onGenre: (String?) -> Unit,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    val tracks = state.data.orEmpty()
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_free")) {
        item(key = "head") { PageHeader("Lagu penuh gratis", onBack) }
        item(key = "sub") {
            Text("Diunggah sendiri oleh musisinya di Audius. Diputar dari awal sampai habis, bukan potongan 30 detik.",
                color = MusicColors.TextDim, fontSize = 13.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
        }
        item(key = "genres") {
            ChoiceRow(listOf<String?>(null) + AudiusCatalog.GENRES, genre, { it ?: "Sedang naik" }, onGenre, Modifier.padding(vertical = 10.dp), accent = MusicColors.SecondAccent)
        }
        when {
            tracks.isNotEmpty() -> {
                item(key = "play") {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton("Putar semua", MhIcons.PlayArrowFilled, { actions.play(tracks, 0) }, primary = true, accent = MusicColors.SecondAccent)
                        PillButton("Acak", MhIcons.Shuffle, { actions.shuffle(tracks) })
                    }
                }
                itemsIndexed(tracks, key = { _, t -> t.id }) { i, t -> TrackRow(t, now, actions, onClick = { actions.play(tracks, i) }, rank = t.rank) }
            }
            state.loading -> item(key = "l") { SkeletonRows(8) }
            else -> item(key = "e") { StateMessage(state.error, state.message, onRetry, emptyText = "Belum ada lagu di genre ini") }
        }
        item(key = "license") { AudiusCard(onOpenUrl) }
    }
}

/** Sumber, lisensi, dan tautan yang wajib tersedia menurut syarat API Audius. */
@Composable
internal fun AudiusCard(onOpenUrl: (String) -> Unit) {
    GlassSurface(Modifier.padding(16.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Sumber & lisensi", color = MusicColors.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                "Musik oleh para artis di Audius (Open Music License). MallHunt memakai API publiknya dan tidak berafiliasi dengan Audius. " +
                    "Lagunya tidak diunduh, dan judul favoritmu dimuat ulang dari Audius setiap aplikasi dibuka.",
                color = MusicColors.TextDim, fontSize = 12.5.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for ((label, url) in listOf("Syarat API" to AudiusCatalog.TERMS_URL, "Privasi" to AudiusCatalog.PRIVACY_URL, "Lisensi musik" to AudiusCatalog.LICENSE_URL)) {
                    Text(label, color = MusicColors.SecondAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpenUrl(url) }.padding(vertical = 8.dp))
                }
            }
        }
    }
}

/** Kartu fitur di Beranda dengan hiasan yang bergerak pelan. */
@Composable
internal fun FeatureCard(title: String, subtitle: String, art: FeatureArt, from: Color, to: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val phase = if (reduceMotion) null else rememberSteppedPhase(periodMs = 8_000, fps = 15)
    Box(
        modifier.height(118.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(from, to))).clickable(onClick = onClick)
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { drawFeatureArt(art, phase?.value ?: 0.13f) }
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color.White.copy(alpha = 0.82f), fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
