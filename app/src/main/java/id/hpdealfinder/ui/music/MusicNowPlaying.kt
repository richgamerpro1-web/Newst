package id.hpdealfinder.ui.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.MusicPlayer
import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.formatDuration
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.tabularNumbers
import kotlinx.coroutines.delay

/** Posisi seek bar diperbarui dua kali per detik selama lagu diputar. */
@Composable
internal fun PollPlaybackPosition(isPlaying: Boolean) {
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            MusicPlayer.refreshPosition()
            delay(500)
        }
    }
}

/** Tombol bulat kaca yang mengecil sedikit saat ditekan. */
@Composable
internal fun GlassRoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    filled: Color? = null,
    tint: Color = MusicColors.Text
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "press")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(filled ?: Color.White.copy(alpha = 0.10f))
            .clickable(interactionSource = source, indication = null, onClickLabel = label, onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(size * 0.42f))
    }
}

/** Layar Sedang Diputar. */
@Composable
internal fun NowPlayingScreen(
    state: MusicUiState,
    isFavorite: Boolean,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenSource: (Track) -> Unit
) {
    PollPlaybackPosition(state.isPlaying)
    val track = state.currentTrack
    val artwork = track?.artworkUrl ?: state.artworkUri?.toString()
    val accent = rememberArtworkAccent(artwork)
    Box(Modifier.fillMaxSize().testTag("music_now_playing")) {
        DynamicBackdrop(artwork, accent)
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val wide = maxWidth > 600.dp && maxWidth > maxHeight
            val artSize = if (wide) minOf(maxHeight * 0.7f, maxWidth * 0.4f) else minOf(maxWidth * 0.78f, maxHeight * 0.42f)
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    IconButton(onClick = onClose) { Icon(MusicIcons.ChevronDown, contentDescription = "Tutup", tint = MusicColors.Text) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("SEDANG DIPUTAR", color = MusicColors.TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text(
                            sourceText(track), color = MusicColors.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onOpenQueue, modifier = Modifier.testTag("music_open_queue")) {
                        Icon(MusicIcons.Queue, contentDescription = "Antrean", tint = MusicColors.Text)
                    }
                }
                if (wide) {
                    Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            AnimatedArtwork(artwork, state.currentMediaId, state.isPlaying, artSize, accent)
                        }
                        Column(Modifier.weight(1f)) {
                            NowPlayingDetails(state, track, isFavorite, accent, onToggleFavorite, onAddToPlaylist, onOpenArtist, onOpenAlbum, onOpenSource)
                        }
                    }
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        AnimatedArtwork(artwork, state.currentMediaId, state.isPlaying, artSize, accent)
                    }
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        NowPlayingDetails(state, track, isFavorite, accent, onToggleFavorite, onAddToPlaylist, onOpenArtist, onOpenAlbum, onOpenSource)
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

private fun sourceText(track: Track?): String = when {
    track == null -> "Musik"
    track.audioKind == AudioKind.FULL -> "File di HP · lagu penuh"
    else -> "Pratinjau 30 detik · ${track.source}"
}

@Composable
private fun NowPlayingDetails(
    state: MusicUiState,
    track: Track?,
    isFavorite: Boolean,
    accent: Color,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenSource: (Track) -> Unit
) {
    // Judul & artis dengan transisi geser saat lagu berganti.
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = state.currentMediaId to (state.title to state.artist),
            transitionSpec = {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
            },
            label = "title",
            modifier = Modifier.weight(1f)
        ) { (_, ta) ->
            Column {
                Text(ta.first.ifBlank { "Musik" }, color = MusicColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Black,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    ta.second, color = MusicColors.TextDim, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = track?.artistId != null) { track?.artistId?.let { onOpenArtist(it, track.artist) } }
                )
            }
        }
        if (track != null) {
            IconButton(onClick = { onToggleFavorite(track) }, modifier = Modifier.testTag("music_np_favorite")) {
                Icon(
                    if (isFavorite) MhIcons.FavoriteFilled else MhIcons.Favorite,
                    contentDescription = if (isFavorite) "Hapus dari favorit" else "Tambah ke favorit",
                    tint = if (isFavorite) MusicColors.Danger else MusicColors.Text
                )
            }
        }
    }
    val meta = listOfNotNull(
        (track?.album ?: state.album).takeIf { it.isNotBlank() },
        track?.genre,
        track?.year?.toString()
    ).joinToString(" · ")
    if (meta.isNotEmpty()) {
        Text(
            meta, color = MusicColors.TextFaint, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp).clickable(enabled = track?.albumId != null) {
                track?.albumId?.let { onOpenAlbum(it, track.album) }
            }
        )
    }
    Spacer(Modifier.height(10.dp))

    var previewFraction by remember { mutableFloatStateOf(-1f) }
    val duration = state.durationMs.coerceAtLeast(1L)
    val progress = (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    WaveformSeekBar(
        seed = state.currentMediaId ?: state.title,
        progress = progress,
        accent = accent,
        onSeekPreview = { previewFraction = it },
        onSeek = { f -> MusicPlayer.seekTo((f * duration).toLong()); previewFraction = -1f }
    )
    val shownPos = if (previewFraction >= 0f) (previewFraction * duration).toLong() else state.positionMs
    Row(Modifier.fillMaxWidth()) {
        Text(formatDuration(shownPos), color = MusicColors.TextDim, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp).tabularNumbers())
        Spacer(Modifier.weight(1f))
        if (state.isBuffering) Text("Memuat…", color = MusicColors.TextFaint, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(formatDuration(state.durationMs), color = MusicColors.TextDim, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp).tabularNumbers())
    }
    Spacer(Modifier.height(10.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        IconButton(onClick = MusicPlayer::toggleShuffle) {
            Icon(MhIcons.Shuffle, contentDescription = if (state.shuffle) "Acak: aktif" else "Acak: mati",
                tint = if (state.shuffle) accent else MusicColors.TextDim)
        }
        GlassRoundButton(MhIcons.SkipPreviousFilled, "Lagu sebelumnya", MusicPlayer::previous, 56.dp)
        GlassRoundButton(
            if (state.isPlaying) MhIcons.PauseFilled else MhIcons.PlayArrowFilled,
            if (state.isPlaying) "Jeda" else "Putar",
            MusicPlayer::togglePlay, 76.dp,
            modifier = Modifier.testTag("music_toggle"),
            filled = Color.White, tint = Color.Black
        )
        GlassRoundButton(MhIcons.SkipNextFilled, "Lagu berikutnya", MusicPlayer::next, 56.dp)
        IconButton(onClick = MusicPlayer::cycleRepeat) {
            val (icon, label) = when (state.repeatMode) {
                Player.REPEAT_MODE_ONE -> MhIcons.RepeatOne to "Ulang: satu lagu"
                Player.REPEAT_MODE_ALL -> MhIcons.RepeatAll to "Ulang: semua"
                else -> MhIcons.RepeatAll to "Ulang: mati"
            }
            Icon(icon, contentDescription = label, tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) accent else MusicColors.TextDim)
        }
    }
    Spacer(Modifier.height(10.dp))
    VisualizerBars(state.isPlaying, accent)
    if (track != null) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Playlist", MusicIcons.ListPlus, { onAddToPlaylist(track) })
            if (track.sourceUrl != null) PillButton(track.source, MhIcons.OpenInNew, { onOpenSource(track) })
        }
    }
}

/** Antrean: lompat ke lagu, pindah urutan, hapus. */
@Composable
internal fun QueueScreen(state: MusicUiState, onClose: () -> Unit) {
    PollPlaybackPosition(state.isPlaying)
    val accent = rememberArtworkAccent(state.currentTrack?.artworkUrl ?: state.artworkUri?.toString())
    Box(Modifier.fillMaxSize().testTag("music_queue")) {
        DynamicBackdrop(state.currentTrack?.artworkUrl ?: state.artworkUri?.toString(), accent, animate = false)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader("Antrean", onClose) {
                if (state.currentIndex < state.queue.lastIndex) {
                    androidx.compose.material3.TextButton(onClick = MusicPlayer::clearUpcoming) { Text("Bersihkan", color = MusicColors.TextDim) }
                }
            }
            Text(
                "${state.queue.size} lagu · ${if (state.shuffle) "acak aktif" else "urut"}",
                color = MusicColors.TextDim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
            if (state.queue.isEmpty()) {
                StateMessage(null, null, null, emptyText = "Antrean kosong. Putar lagu dari mana saja untuk mengisinya.")
            }
            LazyColumn(contentPadding = PaddingValues(vertical = 10.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(state.queue, key = { i, q -> "${q.mediaId}#$i" }) { i, q ->
                    val current = i == state.currentIndex
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (current) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable(onClickLabel = "Putar ${q.title}") { MusicPlayer.skipToQueueItem(i) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Box {
                            CoverImage(q.artworkUri?.toString(), 46.dp, 10.dp)
                            if (current) Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center) { MiniEqualizer(state.isPlaying, Color.White) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(q.title, color = if (current) accent else MusicColors.Text, fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(q.artist + if (q.isPreview) " · 30 dtk" else "", color = MusicColors.TextDim, fontSize = 12.5.sp, maxLines = 1)
                        }
                        IconButton(onClick = { MusicPlayer.moveInQueue(i, i - 1) }, enabled = i > 0, modifier = Modifier.size(36.dp)) {
                            Icon(MhIcons.ExpandLess, contentDescription = "Naikkan", tint = MusicColors.TextDim)
                        }
                        IconButton(onClick = { MusicPlayer.moveInQueue(i, i + 1) }, enabled = i < state.queue.lastIndex, modifier = Modifier.size(36.dp)) {
                            Icon(MhIcons.ExpandMore, contentDescription = "Turunkan", tint = MusicColors.TextDim)
                        }
                        IconButton(onClick = { MusicPlayer.removeFromQueue(i) }, enabled = !current, modifier = Modifier.size(36.dp)) {
                            Icon(MhIcons.Close, contentDescription = "Hapus dari antrean", tint = MusicColors.TextDim)
                        }
                    }
                }
            }
        }
    }
}
