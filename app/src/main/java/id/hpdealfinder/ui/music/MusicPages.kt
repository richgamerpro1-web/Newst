package id.hpdealfinder.ui.music

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import id.hpdealfinder.music.AlbumInfo
import id.hpdealfinder.music.ArtistDetail
import id.hpdealfinder.music.GenreInfo
import id.hpdealfinder.music.MusicLibrary
import id.hpdealfinder.music.MusicLibraryData
import id.hpdealfinder.music.MusicResult
import id.hpdealfinder.music.Song
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.UserPlaylist
import id.hpdealfinder.music.filterSongs
import id.hpdealfinder.music.toTrack
import id.hpdealfinder.ui.icons.MhIcons
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import java.util.Calendar

// =====================================================================================================
// Kerangka halaman
// =====================================================================================================

@Composable
internal fun PageHeader(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(MhIcons.ArrowBack, contentDescription = "Kembali", tint = MusicColors.Text) }
        } else Spacer(Modifier.width(16.dp))
        Text(title, color = MusicColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

fun greetingFor(hour: Int): String = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}


// =====================================================================================================
// Home
// =====================================================================================================

/** Isi tambahan Beranda. [needRadio] / [needFree] dipanggil saat baris itu pertama kali terlihat, jadi tidak ada unduhan percuma. */
internal class HomeExtras(
    val radio: LoadState<List<Track>>? = null,
    val free: LoadState<List<Track>>? = null,
    val onOpenRadio: () -> Unit = {},
    val onOpenFree: () -> Unit = {},
    val onOpenCalm: () -> Unit = {},
    val needRadio: () -> Unit = {},
    val needFree: () -> Unit = {}
)

@Composable
internal fun MusicHomePage(
    library: MusicLibraryData,
    trending: LoadState<List<Track>>,
    recommended: LoadState<List<Track>>,
    genres: LoadState<List<GenreInfo>>,
    online: Boolean,
    now: NowInfo,
    actions: MusicActions,
    onOpenTrending: () -> Unit,
    onOpenGenre: (GenreInfo) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenSearch: () -> Unit,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues,
    hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
    extras: HomeExtras = HomeExtras()
) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_home")) {
        item(key = "head") {
            PageHeader(greetingFor(hourOfDay), onBack = null) {
                IconButton(onClick = onRefresh) { Icon(MhIcons.Refresh, contentDescription = "Muat ulang", tint = MusicColors.TextDim) }
            }
        }
        if (!online) item(key = "offline") { StaleBanner("Offline: menampilkan data tersimpan. Lagu di HP dan Suara tenang tetap bisa diputar.") }
        item(key = "features") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { FeatureCard("Radio", "Ratusan stasiun, langsung", FeatureArt.RADIO, Color(0xFFE0476B), Color(0xFF6A2CA8), extras.onOpenRadio, Modifier.width(158.dp).testTag("music_open_radio")) }
                item { FeatureCard("Lagu penuh", "Gratis dari musisi Audius", FeatureArt.FREE, Color(0xFF7B5CFF), Color(0xFF1FA7C9), extras.onOpenFree, Modifier.width(158.dp).testTag("music_open_free")) }
                item { FeatureCard("Suara tenang", "Hujan, ombak, api unggun", FeatureArt.CALM, Color(0xFF1C6E8C), Color(0xFF14243F), extras.onOpenCalm, Modifier.width(158.dp).testTag("music_open_calm")) }
            }
        }
        item(key = "shortcuts") {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShortcutTile("Favorit", "${library.favorites.size} lagu", MhIcons.FavoriteFilled, Color(0xFFFF5C8A), onOpenFavorites, Modifier.weight(1f))
                ShortcutTile("Baru diputar", "${library.recent.size} lagu", MhIcons.Schedule, MusicColors.SecondAccent, onOpenRecent, Modifier.weight(1f))
            }
        }
        item(key = "search") {
            GlassSurface(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clickable(onClick = onOpenSearch),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(MhIcons.Search, contentDescription = null, tint = MusicColors.TextDim)
                    Spacer(Modifier.width(10.dp))
                    Text("Cari lagu atau artis", color = MusicColors.TextDim, fontSize = 15.sp)
                }
            }
        }
        if (library.recent.isNotEmpty()) {
            item(key = "recentH") { SectionHeader("Baru kamu putar", action = "Semua", onAction = onOpenRecent) }
            item(key = "recent") { TrackCarousel(library.recent.take(15), now, actions) }
        }
        item(key = "trendH") { SectionHeader("Trending sekarang", subtitle = sourceLine(trending), action = "Lihat semua", onAction = onOpenTrending) }
        item(key = "trend") { CarouselState(trending, now, actions, onRefresh) }
        extras.radio?.let { radio ->
            item(key = "radioH") { SectionHeader("Radio paling didengar", subtitle = "Siaran langsung di Indonesia", action = "Semua", onAction = extras.onOpenRadio) }
            item(key = "radio") {
                LaunchedEffect(Unit) { extras.needRadio() }
                CarouselState(radio, now, actions, extras.needRadio)
            }
        }
        extras.free?.let { free ->
            item(key = "freeH") { SectionHeader("Lagu penuh gratis", subtitle = "Diunggah musisinya sendiri di Audius", action = "Semua", onAction = extras.onOpenFree) }
            item(key = "free") {
                LaunchedEffect(Unit) { extras.needFree() }
                CarouselState(free, now, actions, extras.needFree)
            }
        }
        item(key = "recH") {
            SectionHeader(
                if (library.recent.isEmpty() && library.favorites.isEmpty()) "Rekomendasi untukmu" else "Karena kamu suka ${topArtistLabel(library)}",
                subtitle = "Diperbarui dari lagu favorit & riwayat"
            )
        }
        item(key = "rec") { CarouselState(recommended, now, actions, onRefresh) }
        val g = genres.data.orEmpty()
        if (g.isNotEmpty()) {
            item(key = "genreH") { SectionHeader("Jelajahi genre") }
            item(key = "genres") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(g, key = { it.id }) { genre -> GenreTile(genre, { onOpenGenre(genre) }, Modifier.width(150.dp)) }
                }
            }
        }
        item(key = "credit") { CreditLine() }
    }
}

private fun topArtistLabel(library: MusicLibraryData): String =
    id.hpdealfinder.music.MusicLibraryOps.topArtists(library, 1).firstOrNull() ?: "lagu favoritmu"

private fun sourceLine(state: LoadState<*>): String? = when {
    state.stale -> "Data tersimpan (sumber tidak terjangkau)"
    state.provider == "dz" -> "Sumber: Deezer"
    state.provider == "it" -> "Sumber: Apple Music RSS & iTunes"
    state.provider == "au" -> "Sumber: Audius"
    state.provider == "rb" -> "Sumber: Radio Browser"
    else -> null
}

@Composable
private fun CarouselState(state: LoadState<List<Track>>, now: NowInfo, actions: MusicActions, onRetry: () -> Unit) {
    val data = state.data
    when {
        !data.isNullOrEmpty() -> TrackCarousel(data.take(20), now, actions)
        state.loading -> SkeletonCarousel()
        else -> StateMessage(state.error, state.message, onRetry)
    }
}

@Composable
private fun ShortcutTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit, modifier: Modifier) {
    GlassSurface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, color = MusicColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                Text(subtitle, color = MusicColors.TextDim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
internal fun GenreTile(genre: GenreInfo, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    val hue = (genre.name.hashCode() and 0x7FFFFFFF) % 360
    val base = Color.hsv(hue.toFloat(), 0.55f, 0.75f)
    Box(
        modifier
            .height(84.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.35f), Color(0xFF151824))))
            .clickable(onClickLabel = "Buka genre ${genre.name}", onClick = onClick)
    ) {
        if (!genre.pictureUrl.isNullOrBlank()) {
            AsyncImage(
                model = genre.pictureUrl, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.CenterEnd).size(84.dp).clip(RoundedCornerShape(topStart = 40.dp)).background(Color.Black)
            )
        }
        Text(
            genre.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2,
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp).fillMaxWidth(0.62f)
        )
        if (selected) Box(Modifier.align(Alignment.BottomStart).padding(12.dp).size(width = 26.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
    }
}

@Composable
internal fun CreditLine() {
    Text(
        "Metadata & pratinjau 30 detik resmi dari Deezer API dan iTunes Search API (cadangan). " +
            "Lagu penuh dari file milikmu di HP dan dari musisi yang membagikannya gratis di Audius. Daftar radio dari Radio Browser. " +
            "MallHunt tidak mengunduh atau menyimpan audio berhak cipta.",
        color = MusicColors.TextFaint, fontSize = 11.5.sp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
    )
}

// =====================================================================================================
// Search
// =====================================================================================================

@Composable
internal fun MusicSearchPage(
    state: SearchState,
    suggestions: List<String>,
    now: NowInfo,
    actions: MusicActions,
    onQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState = rememberLazyListState(),
    onFull: ((Boolean) -> Unit)? = null
) {
    // Pagination otomatis saat mendekati akhir daftar.
    LaunchedEffect(listState, state.nextOffset) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .filter { last -> last >= listState.layoutInfo.totalItemsCount - 5 }
            .collect { onLoadMore() }
    }
    LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_search")) {
        item(key = "head") { PageHeader("Cari", onBack = null) }
        item(key = "field") {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Judul lagu atau nama artis") },
                leadingIcon = { Icon(MhIcons.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) { Icon(MhIcons.Close, contentDescription = "Hapus pencarian") }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = musicFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("music_search_field")
            )
        }
        if (onFull != null) item(key = "source") {
            ChoiceRow(listOf(false, true), state.full, { if (it) "Lagu penuh gratis" else "Semua lagu (30 detik)" }, onFull, Modifier.padding(vertical = 6.dp), accent = MusicColors.SecondAccent)
        }
        when {
            state.query.isBlank() -> {
                if (suggestions.isNotEmpty()) {
                    item(key = "sugH") { SectionHeader("Coba cari") }
                    item(key = "sug") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(suggestions, key = { it }) { s ->
                                Text(
                                    s, color = MusicColors.Text, fontSize = 14.sp,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.09f))
                                        .clickable { onQueryChange(s) }.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
                item(key = "hint") {
                    Text("Hasil muncul otomatis saat kamu mengetik.", color = MusicColors.TextFaint, fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
                }
            }
            state.loading && state.items.isEmpty() -> item(key = "loading") { SkeletonRows() }
            state.items.isEmpty() -> item(key = "msg") {
                StateMessage(state.error, state.message, onRetry, emptyText = "Tidak ada lagu untuk \"${state.query.trim()}\"" +
                    if (state.full) ". Coba \"Semua lagu\", katalognya jauh lebih besar." else "")
            }
            else -> {
                if (state.stale) item(key = "stale") { StaleBanner("Hasil tersimpan: sumber musik sedang tidak terjangkau.") }
                val artists = state.items.mapNotNull { t -> t.artistId?.let { it to t.artist } }.distinctBy { it.first }.take(6)
                if (artists.isNotEmpty()) {
                    item(key = "artists") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(artists, key = { it.first }) { (id, name) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.09f))
                                        .clickable { actions.openArtist(id, name) }.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(MhIcons.Person, contentDescription = null, tint = MusicColors.TextDim, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(name, color = MusicColors.Text, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                itemsIndexed(state.items, key = { _, t -> t.id }) { i, t ->
                    TrackRow(t, now, actions, onClick = { actions.play(state.items, i) }, modifier = Modifier.animateItem())
                }
                if (state.loadingMore) item(key = "more") { SkeletonRows(2) }
                if (state.nextOffset == null) item(key = "end") { CreditLine() }
            }
        }
    }
}

// =====================================================================================================
// Discover & Trending
// =====================================================================================================

@Composable
internal fun MusicDiscoverPage(
    genres: LoadState<List<GenreInfo>>,
    selected: GenreInfo?,
    genreTracks: LoadState<List<Track>>,
    trending: LoadState<List<Track>>,
    now: NowInfo,
    actions: MusicActions,
    onSelectGenre: (GenreInfo?) -> Unit,
    onOpenTrending: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth > 600.dp) 4 else 2
        LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_discover")) {
            item(key = "head") { PageHeader(selected?.name ?: "Discover", onBack = if (selected != null) ({ onSelectGenre(null) }) else null) }
            if (selected == null) {
                item(key = "trendCard") {
                    GlassSurface(Modifier.padding(16.dp).fillMaxWidth().clickable(onClick = onOpenTrending), strong = true) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(MusicIcons.Trending, contentDescription = null, tint = MusicColors.SecondAccent, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Tangga lagu global", color = MusicColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    trending.data?.take(3)?.joinToString(" · ") { it.title } ?: "Lagu paling banyak diputar hari ini",
                                    color = MusicColors.TextDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                item(key = "gH") { SectionHeader("Genre & suasana") }
                val list = genres.data.orEmpty()
                when {
                    list.isNotEmpty() -> items(list.chunked(columns), key = { row -> row.first().id }) { row ->
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { g -> GenreTile(g, { onSelectGenre(g) }, Modifier.weight(1f)) }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    genres.loading -> item(key = "gL") { SkeletonRows(4) }
                    else -> item(key = "gE") { StateMessage(genres.error, genres.message, onRetry) }
                }
            } else {
                val tracks = genreTracks.data.orEmpty()
                when {
                    tracks.isNotEmpty() -> {
                        item(key = "play") {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PillButton("Putar", MhIcons.PlayArrowFilled, { actions.play(tracks, 0) }, primary = true)
                                PillButton("Acak", MhIcons.Shuffle, { actions.shuffle(tracks) })
                            }
                        }
                        itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                            TrackRow(t, now, actions, onClick = { actions.play(tracks, i) }, rank = t.rank)
                        }
                    }
                    genreTracks.loading -> item(key = "l") { SkeletonRows() }
                    else -> item(key = "e") { StateMessage(genreTracks.error, genreTracks.message, { onSelectGenre(selected) }) }
                }
            }
            item(key = "credit") { CreditLine() }
        }
    }
}

@Composable
internal fun MusicTrendingPage(
    trending: LoadState<List<Track>>,
    now: NowInfo,
    actions: MusicActions,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues
) {
    val tracks = trending.data.orEmpty()
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_trending")) {
        item(key = "head") {
            PageHeader("Trending", onBack) {
                IconButton(onClick = onRefresh) { Icon(MhIcons.Refresh, contentDescription = "Perbarui tangga lagu", tint = MusicColors.TextDim) }
            }
        }
        item(key = "src") {
            Text(
                listOfNotNull(sourceLine(trending), trending.fetchedAt.takeIf { it > 0 }?.let { "Diperbarui ${timeLabel(it)}" }).joinToString(" · "),
                color = MusicColors.TextDim, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        when {
            tracks.isNotEmpty() -> {
                item(key = "play") {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton("Putar semua", MhIcons.PlayArrowFilled, { actions.play(tracks, 0) }, primary = true)
                        PillButton("Acak", MhIcons.Shuffle, { actions.shuffle(tracks) })
                    }
                }
                itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                    TrackRow(t, now, actions, onClick = { actions.play(tracks, i) }, rank = t.rank ?: (i + 1))
                }
            }
            trending.loading -> item(key = "l") { SkeletonRows(8) }
            else -> item(key = "e") { StateMessage(trending.error, trending.message, onRefresh) }
        }
        item(key = "credit") { CreditLine() }
    }
}

private fun timeLabel(at: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = at }
    return "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

// =====================================================================================================
// Artist & Album
// =====================================================================================================

@Composable
private fun <T> rememberLoad(key: Any, load: suspend () -> MusicResult<T>): Pair<LoadState<T>, () -> Unit> {
    var attempt by remember(key) { mutableIntStateOf(0) }
    val state by produceState(LoadState<T>(loading = true), key, attempt) {
        value = LoadState(loading = true, data = value.data)
        value = load().toLoadState()
    }
    return state to { attempt++ }
}

@Composable
internal fun MusicArtistPage(
    id: String,
    name: String,
    load: suspend (String) -> MusicResult<ArtistDetail>,
    now: NowInfo,
    actions: MusicActions,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    val (state, retry) = rememberLoad(id) { load(id) }
    val detail = state.data
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_artist")) {
        item(key = "head") { PageHeader("", onBack) }
        item(key = "hero") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CoverImage(detail?.artist?.pictureUrl, 168.dp, 84.dp, circle = true)
                Spacer(Modifier.height(14.dp))
                Text(detail?.artist?.name ?: name, color = MusicColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Black, maxLines = 2)
                val meta = listOfNotNull(detail?.artist?.genre, detail?.artist?.fans?.let { "${compactNumber(it)} penggemar" }).joinToString(" · ")
                if (meta.isNotEmpty()) Text(meta, color = MusicColors.TextDim, fontSize = 13.sp)
                val top = detail?.topTracks.orEmpty()
                if (top.isNotEmpty()) {
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton("Putar", MhIcons.PlayArrowFilled, { actions.play(top, 0) }, primary = true)
                        PillButton("Acak", MhIcons.Shuffle, { actions.shuffle(top) })
                    }
                }
            }
        }
        when {
            detail != null -> {
                if (state.stale) item(key = "stale") { StaleBanner("Data tersimpan: sumber tidak terjangkau.") }
                item(key = "topH") { SectionHeader("Lagu populer") }
                itemsIndexed(detail.topTracks, key = { _, t -> t.id }) { i, t ->
                    TrackRow(t, now, actions, onClick = { actions.play(detail.topTracks, i) }, rank = i + 1)
                }
                if (detail.albums.isNotEmpty()) {
                    item(key = "albH") { SectionHeader("Album & single") }
                    item(key = "alb") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(detail.albums, key = { it.id }) { a -> AlbumTile(a, { actions.openAlbum(a.id, a.title) }) }
                        }
                    }
                }
            }
            state.loading -> item(key = "l") { SkeletonRows() }
            else -> item(key = "e") { StateMessage(state.error, state.message, retry) }
        }
        item(key = "credit") { CreditLine() }
    }
}

private fun compactNumber(n: Long): String = when {
    n >= 1_000_000 -> "%.1f jt".format(n / 1_000_000.0)
    n >= 1_000 -> "%.1f rb".format(n / 1_000.0)
    else -> n.toString()
}

@Composable
internal fun MusicAlbumPage(
    id: String,
    title: String,
    load: suspend (String) -> MusicResult<AlbumInfo>,
    now: NowInfo,
    actions: MusicActions,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    val (state, retry) = rememberLoad(id) { load(id) }
    val album = state.data
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_album")) {
        item(key = "head") { PageHeader("", onBack) }
        item(key = "hero") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CoverImage(album?.coverUrl, 220.dp, 22.dp)
                Spacer(Modifier.height(14.dp))
                Text(album?.title ?: title, color = MusicColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 2)
                if (album != null) {
                    Text(
                        album.artist, color = MusicColors.SecondAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(enabled = album.artistId != null) { album.artistId?.let { actions.openArtist(it, album.artist) } }
                    )
                    Text(
                        listOfNotNull(album.year?.toString(), album.genre, "${album.tracks.size} lagu").joinToString(" · "),
                        color = MusicColors.TextDim, fontSize = 13.sp
                    )
                    if (album.tracks.isNotEmpty()) {
                        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PillButton("Putar", MhIcons.PlayArrowFilled, { actions.play(album.tracks, 0) }, primary = true)
                            PillButton("Acak", MhIcons.Shuffle, { actions.shuffle(album.tracks) })
                        }
                    }
                }
            }
        }
        when {
            album != null -> {
                if (state.stale) item(key = "stale") { StaleBanner("Data tersimpan: sumber tidak terjangkau.") }
                itemsIndexed(album.tracks, key = { _, t -> t.id }) { i, t ->
                    TrackRow(t, now, actions, onClick = { actions.play(album.tracks, i) }, rank = i + 1, showAlbum = false)
                }
            }
            state.loading -> item(key = "l") { SkeletonRows() }
            else -> item(key = "e") { StateMessage(state.error, state.message, retry) }
        }
        item(key = "credit") { CreditLine() }
    }
}

// =====================================================================================================
// Library, Playlist, Favorit, Riwayat
// =====================================================================================================

@Composable
internal fun MusicLibraryPage(
    library: MusicLibraryData,
    onOpenFavorites: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenLocal: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    contentPadding: PaddingValues
) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_library")) {
        item(key = "head") {
            PageHeader("Koleksi", onBack = null) {
                IconButton(onClick = onCreatePlaylist, modifier = Modifier.testTag("music_new_playlist")) {
                    Icon(MhIcons.Add, contentDescription = "Buat playlist", tint = MusicColors.Text)
                }
            }
        }
        item(key = "fav") { LibraryRow("Favorit", "${library.favorites.size} lagu", null, MhIcons.FavoriteFilled, Color(0xFFFF5C8A), onOpenFavorites) }
        item(key = "rec") { LibraryRow("Baru diputar", "${library.recent.size} lagu", null, MhIcons.Schedule, MusicColors.SecondAccent, onOpenRecent) }
        item(key = "local") { LibraryRow("Lagu di HP", "File musik milikmu, diputar penuh", null, MusicIcons.Disc, Color(0xFFFFB020), onOpenLocal) }
        item(key = "plH") { SectionHeader("Playlist", action = "Buat baru", onAction = onCreatePlaylist) }
        if (library.playlists.isEmpty()) {
            item(key = "plE") {
                Text("Belum ada playlist. Tekan + atau pilih \"Tambah ke playlist\" di menu lagu.",
                    color = MusicColors.TextDim, fontSize = 13.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            }
        }
        items(library.playlists, key = { it.id }) { pl ->
            LibraryRow(pl.name, "${pl.tracks.size} lagu", pl.tracks.firstOrNull()?.artworkUrl, MusicIcons.Library, MusicColors.DefaultAccent, { onOpenPlaylist(pl.id) })
        }
    }
}

@Composable
private fun LibraryRow(title: String, subtitle: String, imageUrl: String?, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        if (imageUrl != null) CoverImage(imageUrl, 56.dp, 14.dp) else {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.15f)))),
                contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MusicColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = MusicColors.TextDim, fontSize = 13.sp, maxLines = 1)
        }
    }
}

@Composable
internal fun PlaylistCollage(tracks: List<Track>, size: androidx.compose.ui.unit.Dp) {
    val covers = tracks.mapNotNull { it.artworkUrl }.distinct().take(4)
    if (covers.size < 4) {
        CoverImage(covers.firstOrNull(), size, 22.dp)
        return
    }
    Column(Modifier.size(size).clip(RoundedCornerShape(22.dp))) {
        for (r in 0 until 2) Row(Modifier.weight(1f)) {
            for (c in 0 until 2) AsyncImage(covers[r * 2 + c], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).aspectRatio(1f))
        }
    }
}

@Composable
internal fun MusicPlaylistPage(
    playlist: UserPlaylist?,
    now: NowInfo,
    actions: MusicActions,
    onBack: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onRemoveTrack: (String) -> Unit,
    onMove: (Int, Int) -> Unit,
    contentPadding: PaddingValues
) {
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (playlist == null) {
        Column(Modifier.fillMaxSize().padding(contentPadding)) {
            PageHeader("Playlist", onBack)
            StateMessage(null, null, null, emptyText = "Playlist sudah dihapus")
        }
        return
    }
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_playlist")) {
        item(key = "head") {
            PageHeader("", onBack) {
                IconButton(onClick = { renaming = true }) { Icon(MusicIcons.Edit, contentDescription = "Ganti nama", tint = MusicColors.TextDim) }
                IconButton(onClick = { confirmDelete = true }) { Icon(MhIcons.DeleteOutline, contentDescription = "Hapus playlist", tint = MusicColors.TextDim) }
            }
        }
        item(key = "hero") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                PlaylistCollage(playlist.tracks, 200.dp)
                Spacer(Modifier.height(14.dp))
                Text(playlist.name, color = MusicColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 2)
                Text("${playlist.tracks.size} lagu · ${formatTotal(playlist.tracks)}", color = MusicColors.TextDim, fontSize = 13.sp)
                if (playlist.tracks.isNotEmpty()) {
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton("Putar", MhIcons.PlayArrowFilled, { actions.play(playlist.tracks, 0) }, primary = true)
                        PillButton("Acak", MhIcons.Shuffle, { actions.shuffle(playlist.tracks) })
                    }
                }
            }
        }
        if (playlist.tracks.isEmpty()) {
            item(key = "empty") { StateMessage(null, null, null, emptyText = "Playlist masih kosong. Pakai menu ⋯ di lagu mana pun untuk menambah.") }
        }
        itemsIndexed(playlist.tracks, key = { _, t -> t.id }) { i, t ->
            TrackRow(
                t, now, actions, onClick = { actions.play(playlist.tracks, i) }, modifier = Modifier.animateItem(),
                extraMenu = buildList<Pair<String, () -> Unit>> {
                    if (i > 0) add("Pindah ke atas" to { onMove(i, i - 1) })
                    if (i < playlist.tracks.lastIndex) add("Pindah ke bawah" to { onMove(i, i + 1) })
                    add("Hapus dari playlist" to { onRemoveTrack(t.id) })
                }
            )
        }
    }
    if (renaming) TextInputDialog("Ganti nama playlist", playlist.name, "Simpan", { onRename(it); renaming = false }, { renaming = false })
    if (confirmDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus \"${playlist.name}\"?") },
            text = { Text("Lagu di dalamnya tidak ikut terhapus dari favorit atau HP.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Hapus") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text("Batal") } }
        )
    }
}

private fun formatTotal(tracks: List<Track>): String {
    val min = tracks.sumOf { it.durationMs } / 60_000
    return if (min >= 60) "${min / 60} jam ${min % 60} mnt" else "$min mnt"
}

/** Daftar lagu sederhana (Favorit, Baru diputar). */
@Composable
internal fun MusicTrackListPage(
    title: String,
    tracks: List<Track>,
    emptyText: String,
    now: NowInfo,
    actions: MusicActions,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    testTag: String,
    onClear: (() -> Unit)? = null
) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag(testTag)) {
        item(key = "head") {
            PageHeader(title, onBack) {
                if (onClear != null && tracks.isNotEmpty()) {
                    IconButton(onClick = onClear) { Icon(MhIcons.DeleteOutline, contentDescription = "Bersihkan", tint = MusicColors.TextDim) }
                }
            }
        }
        if (tracks.isEmpty()) {
            item(key = "empty") { StateMessage(null, null, null, emptyText = emptyText) }
        } else {
            item(key = "play") {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Putar", MhIcons.PlayArrowFilled, { actions.play(tracks, 0) }, primary = true)
                    PillButton("Acak", MhIcons.Shuffle, { actions.shuffle(tracks) })
                }
            }
            itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                TrackRow(t, now, actions, onClick = { actions.play(tracks, i) }, modifier = Modifier.animateItem())
            }
        }
    }
}

// =====================================================================================================
// Lagu di HP (MediaStore)
// =====================================================================================================

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
internal fun MusicLocalPage(now: NowInfo, actions: MusicActions, onBack: () -> Unit, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(MusicLibrary.hasPermission(context)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    // Cek ulang izin setiap kali layar kembali aktif (setelah dialog izin atau halaman Pengaturan).
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = MusicLibrary.hasPermission(context)
                if (nowGranted != granted) {
                    granted = nowGranted
                    reloadKey++
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val loaded by produceState<List<Song>?>(initialValue = null, granted, reloadKey) {
        value = if (granted) MusicLibrary.load(context) else emptyList()
    }
    var query by rememberSaveable { mutableStateOf("") }
    val songs = remember(loaded, query) { filterSongs(loaded.orEmpty(), query).map { it.toTrack() } }
    val hasSongs by remember(songs) { derivedStateOf { songs.isNotEmpty() } }

    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_local")) {
        item(key = "head") { PageHeader("Lagu di HP", onBack) }
        if (!granted) {
            item(key = "perm") {
                val activity = context.findActivity()
                val permanentlyDenied = askedOnce && activity != null &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, MusicLibrary.requiredPermission)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(24.dp)) {
                    Text("Putar lagu dari HP kamu", color = MusicColors.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "MallHunt butuh izin membaca file audio untuk menampilkan lagu di penyimpanan HP. " +
                            "Lagu tetap berputar saat kamu scroll, pindah tab, membuka aplikasi lain, atau mengunci layar.",
                        color = MusicColors.TextDim, fontSize = 14.sp
                    )
                    if (permanentlyDenied) {
                        PillButton("Buka pengaturan izin", MhIcons.Settings, {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }, primary = true)
                    } else {
                        PillButton("Izinkan akses lagu", MhIcons.CheckCircle, {
                            askedOnce = true
                            activity?.let { ActivityCompat.requestPermissions(it, arrayOf(MusicLibrary.requiredPermission), 4401) }
                        }, Modifier.testTag("music_grant_permission"), primary = true)
                    }
                }
            }
            return@LazyColumn
        }
        item(key = "field") {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Cari judul, artis, atau album") },
                leadingIcon = { Icon(MhIcons.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(18.dp), colors = musicFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        when {
            loaded == null -> item(key = "l") { SkeletonRows() }
            !hasSongs -> item(key = "e") {
                StateMessage(
                    null, null, null,
                    emptyText = if (query.isBlank()) "Belum ada lagu di HP ini. Salin file MP3/M4A/FLAC ke folder Music, lalu buka lagi."
                    else "Tidak ada lagu yang cocok dengan \"$query\"."
                )
            }
            else -> itemsIndexed(songs, key = { _, t -> t.id }) { i, t ->
                TrackRow(t, now, actions, onClick = { actions.play(songs, i) })
            }
        }
    }
}
