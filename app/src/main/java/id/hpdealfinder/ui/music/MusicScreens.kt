package id.hpdealfinder.ui.music

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.hpdealfinder.music.AMBIENT_URI
import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.MusicLibraryOps
import id.hpdealfinder.music.MusicPlayer
import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.music.RadioGroup
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.audio.MusicAudio
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import kotlinx.coroutines.delay

// =====================================================================================================
// Mini player (dipakai di feed utama dan di dalam bagian Musik)
// =====================================================================================================

/** Mini player kaca yang melayang selama ada lagu di antrean. */
@Composable
fun MiniPlayer(state: MusicUiState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    PollPlaybackPosition(state.isPlaying && !state.endless)
    val artwork = state.currentTrack?.artworkUrl ?: state.artworkUri?.toString()
    val accent = rememberArtworkAccent(artwork)
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(lerpDark(accent, 0.55f), Color(0xF0151722))))
            .clickable(onClickLabel = "Buka pemutar", onClick = onOpen)
            .testTag("music_mini_player")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(start = 8.dp, end = 4.dp, bottom = 2.dp)
        ) {
            CoverImage(artwork, 46.dp, 12.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(state.title.ifBlank { "Musik" }, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (state.currentTrack?.audioKind == AudioKind.RADIO) LiveDot(state.isPlaying && !state.isBuffering, size = 8.dp)
            else MiniEqualizer(state.isPlaying, Color.White.copy(alpha = 0.8f))
            IconButton(onClick = MusicPlayer::togglePlay, modifier = Modifier.testTag("music_mini_toggle")) {
                Icon(
                    if (state.isPlaying) MhIcons.PauseFilled else MhIcons.PlayArrowFilled,
                    contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                    tint = Color.White
                )
            }
            IconButton(onClick = MusicPlayer::next) {
                Icon(MhIcons.SkipNextFilled, contentDescription = "Lagu berikutnya", tint = Color.White)
            }
        }
        if (!state.endless) {
            // Posisi dibaca saat menggambar: yang diperbarui dua kali per detik hanya garis setipis ini.
            val live = MusicPlayer.position.collectAsStateWithLifecycle()
            val start = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).graphicsLayer().drawBehind {
                val p = live.value
                val fraction = if (p.mediaId != null && p.mediaId == state.currentMediaId) p.fraction else start
                drawRect(Color.White.copy(alpha = 0.15f))
                drawRect(Color.White, size = Size(size.width * fraction, size.height))
            })
        }
    }
}

private fun lerpDark(c: Color, t: Float): Color = androidx.compose.ui.graphics.lerp(Color(0xFF151722), c, t)

// =====================================================================================================
// Navigasi bagian Musik
// =====================================================================================================

enum class MusicTab(val label: String) { HOME("Beranda"), SEARCH("Cari"), RADIO("Radio"), DISCOVER("Discover"), LIBRARY("Koleksi") }

private fun MusicTab.icon(): ImageVector = when (this) {
    MusicTab.HOME -> MusicIcons.Home
    MusicTab.SEARCH -> MhIcons.Search
    MusicTab.RADIO -> MusicIcons.Radio
    MusicTab.DISCOVER -> MusicIcons.Compass
    MusicTab.LIBRARY -> MusicIcons.Library
}

sealed interface MusicRoute {
    data object Trending : MusicRoute
    data object Favorites : MusicRoute
    data object Recent : MusicRoute
    data object Local : MusicRoute
    data object Free : MusicRoute
    data object Calm : MusicRoute
    data class Artist(val id: String, val name: String) : MusicRoute
    data class Album(val id: String, val title: String) : MusicRoute
    data class Playlist(val id: String) : MusicRoute
}

/**
 * Bottom navigation kaca dengan indikator "cair": kedua tepinya mengejar posisi baru dengan kecepatan berbeda,
 * jadi pil meregang lalu menyusut saat berpindah tab.
 */
@Composable
internal fun LiquidNavBar(selected: MusicTab, onSelect: (MusicTab) -> Unit, modifier: Modifier = Modifier) {
    val tabs = MusicTab.entries
    val shape = RoundedCornerShape(33.dp)
    GlassSurface(modifier.height(66.dp).fillMaxWidth().clip(shape).background(MusicColors.Surface.copy(alpha = 0.9f)), shape = shape, strong = true) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)) {
            val itemW: Dp = maxWidth / tabs.size
            val target = itemW * selected.ordinal
            var last by remember { mutableStateOf(selected.ordinal) }
            val movingRight = selected.ordinal >= last
            LaunchedEffect(selected) { last = selected.ordinal }
            val fast = spring<Dp>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            val slow = spring<Dp>(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow)
            val left by animateDpAsState(target, if (movingRight) slow else fast, label = "left")
            val right by animateDpAsState(target + itemW, if (movingRight) fast else slow, label = "right")
            Box(
                Modifier
                    .offset(x = left)
                    .width((right - left).coerceAtLeast(24.dp))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.10f))))
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSel = tab == selected
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(28.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = tab.label
                            ) { onSelect(tab) }
                            .testTag("music_tab_${tab.name.lowercase()}")
                    ) {
                        Icon(tab.icon(), contentDescription = null, tint = if (isSel) Color.White else MusicColors.TextDim, modifier = Modifier.size(22.dp))
                        Text(tab.label, color = if (isSel) Color.White else MusicColors.TextDim, fontSize = 11.sp, maxLines = 1,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/**
 * Kerangka bagian Musik tanpa status sendiri (dipakai layar sungguhan & tes screenshot):
 * latar dinamis, isi halaman, mini player melayang, dan bottom navigation.
 */
@Composable
internal fun MusicHubScaffold(
    tab: MusicTab,
    onSelectTab: (MusicTab) -> Unit,
    player: MusicUiState,
    onOpenNowPlaying: () -> Unit,
    toast: String?,
    content: @Composable (PaddingValues) -> Unit
) {
    val artwork = player.currentTrack?.artworkUrl ?: player.artworkUri?.toString()
    val accent = rememberArtworkAccent(artwork)
    Box(Modifier.fillMaxSize().background(MusicColors.Background).testTag("music_hub")) {
        DynamicBackdrop(artwork, accent, animate = player.isPlaying)
        val bottomSpace = if (player.hasMedia) 160.dp else 96.dp
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            content(PaddingValues(bottom = bottomSpace))
        }
        // Isi yang digulir memudar sebelum mencapai pemutar & bar bawah, jadi tulisannya tidak bertumpuk.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottomSpace + 24.dp)
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to MusicColors.Background.copy(alpha = 0.86f), 1f to MusicColors.Background))
        )
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)
                .widthIn(max = 560.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(toast != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), strong = true) {
                    Text(toast.orEmpty(), color = MusicColors.Text, fontSize = 13.5.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                }
            }
            AnimatedVisibility(player.hasMedia, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
                MiniPlayer(player, onOpenNowPlaying, Modifier.fillMaxWidth())
            }
            LiquidNavBar(tab, onSelectTab)
        }
    }
}

/** Layar Musik: Discovery online, radio, lagu penuh gratis, suara tenang, lagu di HP, pemutar, antrean, playlist, favorit, riwayat. */
@Composable
fun MusicScreen(onClose: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(MusicTab.HOME) }
    val stack = remember { mutableStateListOf<MusicRoute>() }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }

    fun back() {
        when {
            showQueue -> showQueue = false
            showNowPlaying -> showNowPlaying = false
            stack.isNotEmpty() -> stack.removeAt(stack.lastIndex)
            tab != MusicTab.HOME -> tab = MusicTab.HOME
            else -> onClose()
        }
    }

    Dialog(
        onDismissRequest = ::back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        MusicHub(
            tab = tab,
            onSelectTab = { t -> if (t == tab) stack.clear() else { tab = t; stack.clear() } },
            stack = stack,
            push = { stack.add(it) },
            pop = ::back,
            showNowPlaying = showNowPlaying,
            setNowPlaying = { showNowPlaying = it },
            showQueue = showQueue,
            setQueue = { showQueue = it }
        )
    }
}

/** "Lagu" untuk suara alam: hening tanpa akhir, suaranya dibuat pemroses suara sesuai setelan. */
private val CalmTrack = Track(
    id = "amb:tenang", title = "Suara tenang", artist = "Suara alam dari HP kamu", audioUrl = AMBIENT_URI, audioKind = AudioKind.AMBIENT, source = "MallHunt"
)

private fun Context.openWeb(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun MusicHub(
    tab: MusicTab,
    onSelectTab: (MusicTab) -> Unit,
    stack: List<MusicRoute>,
    push: (MusicRoute) -> Unit,
    pop: () -> Unit,
    showNowPlaying: Boolean,
    setNowPlaying: (Boolean) -> Unit,
    showQueue: Boolean,
    setQueue: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val vm: MusicViewModel = viewModel()
    val player by MusicPlayer.state.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val trending by vm.trending.collectAsStateWithLifecycle()
    val recommended by vm.recommended.collectAsStateWithLifecycle()
    val genres by vm.genres.collectAsStateWithLifecycle()
    val selectedGenre by vm.selectedGenre.collectAsStateWithLifecycle()
    val genreTracks by vm.genreTracks.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val radio by vm.radio.collectAsStateWithLifecycle()
    val free by vm.free.collectAsStateWithLifecycle()
    val freeGenre by vm.freeGenre.collectAsStateWithLifecycle()
    val sound by MusicAudio.settings.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        // Dimuat di sini juga: PlaybackService baru hidup setelah tersambung, sedangkan setelan bisa diubah lebih dulu.
        MusicAudio.load(context)
        MusicPlayer.connect(context)
        vm.onOpen()
    }

    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(2_200); toast = null } }
    LaunchedEffect(player.errorMessage) {
        player.errorMessage?.let { toast = it; delay(2_400); MusicPlayer.dismissError() }
    }
    var pickerTrack by remember { mutableStateOf<Track?>(null) }
    var creatingPlaylist by remember { mutableStateOf(false) }

    val favorites = remember(library.favorites) { library.favorites.map { it.id }.toSet() }
    val now = NowInfo(player.currentMediaId, player.isPlaying, favorites)
    val actions = remember(context) {
        MusicActions(
            play = { list, i -> MusicPlayer.playTracks(context, list, i) },
            shuffle = { list -> MusicPlayer.playTracks(context, list, -1, shuffle = true) },
            playNext = { t -> MusicPlayer.enqueue(context, t, playNext = true); toast = "Diputar berikutnya: ${t.title}" },
            addToQueue = { t -> MusicPlayer.enqueue(context, t, playNext = false); toast = "Ditambahkan ke antrean" },
            toggleFavorite = { t -> vm.toggleFavorite(t) },
            addToPlaylist = { t -> pickerTrack = t },
            openArtist = { id, name -> setNowPlaying(false); setQueue(false); push(MusicRoute.Artist(id, name)) },
            openAlbum = { id, title -> setNowPlaying(false); setQueue(false); push(MusicRoute.Album(id, title)) },
            openSource = { t -> t.sourceUrl?.let(context::openWeb) }
        )
    }

    val calmPlaying = player.isPlaying && player.currentTrack?.audioKind == AudioKind.AMBIENT
    fun toggleCalm() {
        if (player.currentTrack?.audioKind == AudioKind.AMBIENT) MusicPlayer.togglePlay()
        else MusicPlayer.playTracks(context, listOf(CalmTrack), 0)
    }

    val route = stack.lastOrNull()
    Box(Modifier.fillMaxSize()) {
    // Tertutup layar pemutar: hiasan di belakangnya berhenti bergerak.
    CompositionLocalProvider(LocalAmbientPaused provides (showQueue || showNowPlaying && player.hasMedia)) {
    MusicHubScaffold(tab, onSelectTab, player, onOpenNowPlaying = { setNowPlaying(true) }, toast = toast) { padding ->
        AnimatedContent(
            targetState = tab to route,
            transitionSpec = {
                val (fromTab, fromRoute) = initialState
                val (toTab, toRoute) = targetState
                when {
                    fromTab != toTab -> (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f)) togetherWith (fadeOut(tween(160)) + scaleOut(targetScale = 1.02f))
                    toRoute != null && fromRoute != toRoute && (fromRoute == null || stack.contains(fromRoute)) ->
                        (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 2 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 5 } + fadeOut())
                    else -> (slideInHorizontally { -it / 5 } + fadeIn()) togetherWith (slideOutHorizontally(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 2 } + fadeOut())
                }
            },
            label = "musicRoute"
        ) { (t, r) ->
            when (r) {
                null -> when (t) {
                    MusicTab.HOME -> MusicHomePage(
                        library, trending, recommended, genres, online, now, actions,
                        onOpenTrending = { push(MusicRoute.Trending) },
                        onOpenGenre = { g -> onSelectTab(MusicTab.DISCOVER); vm.selectGenre(g) },
                        onOpenFavorites = { push(MusicRoute.Favorites) },
                        onOpenRecent = { push(MusicRoute.Recent) },
                        onOpenSearch = { onSelectTab(MusicTab.SEARCH) },
                        onRefresh = { vm.refreshHome(force = true) },
                        contentPadding = padding,
                        extras = HomeExtras(
                            radio = radio.stations.takeIf { radio.group == RadioGroup.ALL }, free = free.takeIf { freeGenre == null },
                            onOpenRadio = { onSelectTab(MusicTab.RADIO) }, onOpenFree = { push(MusicRoute.Free) }, onOpenCalm = { push(MusicRoute.Calm) },
                            needRadio = vm::openRadio, needFree = vm::openFree
                        )
                    )
                    MusicTab.RADIO -> {
                        LaunchedEffect(Unit) { vm.openRadio() }
                        MusicRadioPage(radio, now, player.isBuffering, actions, vm::selectRadioGroup, vm::onRadioQuery, vm::retryRadio, padding)
                    }
                    MusicTab.SEARCH -> MusicSearchPage(
                        search,
                        suggestions = (MusicLibraryOps.topArtists(library, 4) + trending.data.orEmpty().map { it.artist }).distinct().take(10),
                        now, actions, vm::onQueryChange, vm::loadMore, vm::retrySearch, padding, onFull = vm::setSearchFull
                    )
                    MusicTab.DISCOVER -> MusicDiscoverPage(
                        genres, selectedGenre, genreTracks, trending, now, actions,
                        onSelectGenre = { vm.selectGenre(it) },
                        onOpenTrending = { push(MusicRoute.Trending) },
                        onRetry = { vm.refreshHome(force = true) },
                        contentPadding = padding
                    )
                    MusicTab.LIBRARY -> MusicLibraryPage(
                        library,
                        onOpenFavorites = { push(MusicRoute.Favorites) },
                        onOpenRecent = { push(MusicRoute.Recent) },
                        onOpenLocal = { push(MusicRoute.Local) },
                        onOpenPlaylist = { push(MusicRoute.Playlist(it)) },
                        onCreatePlaylist = { creatingPlaylist = true },
                        contentPadding = padding
                    )
                }
                MusicRoute.Trending -> MusicTrendingPage(trending, now, actions, pop, { vm.refreshHome(force = true) }, padding)
                MusicRoute.Favorites -> MusicTrackListPage(
                    "Favorit", library.favorites, "Belum ada favorit. Ketuk ♡ di lagu mana pun.", now, actions, pop, padding, "music_favorites"
                )
                MusicRoute.Recent -> MusicTrackListPage(
                    "Baru diputar", library.recent, "Belum ada lagu yang diputar.", now, actions, pop, padding, "music_recent",
                    onClear = vm::clearRecent
                )
                MusicRoute.Local -> MusicLocalPage(now, actions, pop, padding)
                MusicRoute.Free -> {
                    LaunchedEffect(Unit) { vm.openFree() }
                    MusicFreePage(freeGenre, free, now, actions, vm::selectFree, { vm.selectFree(freeGenre, force = true) }, context::openWeb, pop, padding)
                }
                MusicRoute.Calm -> MusicCalmPage(sound, calmPlaying, ::toggleCalm, pop, padding)
                is MusicRoute.Artist -> MusicArtistPage(r.id, r.name, vm::artist, now, actions, pop, padding)
                is MusicRoute.Album -> MusicAlbumPage(r.id, r.title, vm::album, now, actions, pop, padding)
                is MusicRoute.Playlist -> MusicPlaylistPage(
                    library.playlists.firstOrNull { it.id == r.id }, now, actions, pop,
                    onRename = { vm.renamePlaylist(r.id, it) },
                    onDelete = { vm.deletePlaylist(r.id); pop() },
                    onRemoveTrack = { vm.removeFromPlaylist(r.id, it) },
                    onMove = { a, b -> vm.movePlaylistTrack(r.id, a, b) },
                    contentPadding = padding
                )
            }
        }
    }
    }

    CompositionLocalProvider(LocalAmbientPaused provides showQueue) {
    AnimatedVisibility(
        visible = showNowPlaying && player.hasMedia,
        enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = 320f)) { it } + fadeIn(),
        exit = slideOutVertically(tween(260)) { it } + fadeOut()
    ) {
        val current = player.currentTrack
        NowPlayingScreen(
            state = player,
            isFavorite = current != null && current.id in favorites,
            onClose = { setNowPlaying(false) },
            onOpenQueue = { setQueue(true) },
            onToggleFavorite = { vm.toggleFavorite(it) },
            onAddToPlaylist = { pickerTrack = it },
            onOpenArtist = actions.openArtist,
            onOpenAlbum = actions.openAlbum,
            onOpenSource = actions.openSource,
            loadLyrics = vm::lyrics
        )
    }
    }
    AnimatedVisibility(
        visible = showQueue,
        enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 340f)) { it } + fadeIn(),
        exit = slideOutVertically(tween(240)) { it } + fadeOut()
    ) {
        QueueScreen(player, onClose = { setQueue(false) })
    }

    pickerTrack?.let { t ->
        PlaylistPickerDialog(
            track = t,
            playlists = library.playlists,
            onPick = { pl -> vm.addToPlaylist(pl.id, t); toast = "Ditambahkan ke ${pl.name}"; pickerTrack = null },
            onCreate = { name -> vm.createPlaylist(name, t); toast = "Playlist \"${name.trim()}\" dibuat"; pickerTrack = null },
            onDismiss = { pickerTrack = null }
        )
    }
    }
    if (creatingPlaylist) {
        TextInputDialog("Playlist baru", "", "Buat", onConfirm = { name ->
            val id = vm.createPlaylist(name)
            creatingPlaylist = false
            push(MusicRoute.Playlist(id))
        }, onDismiss = { creatingPlaylist = false })
    }
}
