package id.hpdealfinder.ui.music

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.LyricsQuery
import id.hpdealfinder.music.LyricsResult
import id.hpdealfinder.music.MusicPlayer
import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.audio.MusicAudio
import id.hpdealfinder.music.audio.SleepTimer
import id.hpdealfinder.music.audio.SoundSettings
import id.hpdealfinder.music.formatDuration
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.tabularNumbers
import kotlinx.coroutines.delay

/** Perbarui [MusicPlayer.position] selama lagu diputar dan layar terlihat. */
@Composable
internal fun PollPlaybackPosition(isPlaying: Boolean, everyMs: Long = 500) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(isPlaying, everyMs, lifecycle) {
        if (!isPlaying) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                MusicPlayer.refreshPosition()
                delay(everyMs)
            }
        }
    }
}

/** Tombol bulat kaca yang mengecil sedikit saat ditekan. */
@Composable
internal fun GlassRoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    size: Dp,
    modifier: Modifier = Modifier,
    filled: Color? = null,
    tint: Color = MusicColors.Text
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "press")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(CircleShape)
            .background(filled ?: Color.White.copy(alpha = 0.10f))
            .clickable(interactionSource = source, indication = null, onClickLabel = label, onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(size * 0.42f))
    }
}

/** Panel yang terbuka di atas layar Sedang Diputar. */
internal enum class NowPanel { LYRICS, SOUND, TIMER }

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
    onOpenSource: (Track) -> Unit,
    loadLyrics: suspend (LyricsQuery) -> LyricsResult = { LyricsResult.NotFound },
    startPanel: NowPanel? = null
) {
    PollPlaybackPosition(state.isPlaying && !state.endless)
    val track = state.currentTrack
    val artwork = track?.artworkUrl ?: state.artworkUri?.toString()
    val accent = rememberArtworkAccent(artwork)
    val sound by MusicAudio.settings.collectAsStateWithLifecycle()
    var panel by rememberSaveable { mutableStateOf(startPanel) }
    // Tertutup panel: piringan melambat lalu berhenti, supaya panelnya digulir tanpa beban.
    val moving = state.isPlaying && panel == null
    val stage = rememberMusicStage(moving)
    val skippable = track?.audioKind != AudioKind.AMBIENT

    val art: @Composable (Dp) -> Unit = { size ->
        if (track?.audioKind == AudioKind.AMBIENT) {
            CalmScene(sound, moving, Modifier.size(size).clip(RoundedCornerShape(32.dp)))
        } else {
            SwipeToSkip(MusicPlayer::previousItem, MusicPlayer::next, onClose) {
                AnimatedArtwork(
                    artwork, state.currentMediaId, state.isPlaying, size, accent, stage, disc = sound.disc,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null,
                            onClickLabel = if (sound.disc) "Tampilkan sampul kotak" else "Tampilkan piringan"
                        ) { MusicAudio.update { it.copy(disc = !it.disc) } }
                        .testTag("music_artwork")
                )
            }
        }
    }
    val details: @Composable (Boolean) -> Unit = { roomy ->
        NowPlayingDetails(state, track, isFavorite, accent, stage, sound, skippable, roomy, { panel = it }, onToggleFavorite, onAddToPlaylist, onOpenArtist, onOpenAlbum, onOpenSource)
    }

    Box(Modifier.fillMaxSize().testTag("music_now_playing")) {
        DynamicBackdrop(artwork, accent, animate = moving)
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val wide = maxWidth > 600.dp && maxWidth > maxHeight
            // HP miring: tingginya hanya cukup untuk tombol, jadi visualizer mengalah.
            val roomy = !wide || maxHeight > 470.dp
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
                        BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.Center) { art(minOf(maxHeight * 0.86f, maxWidth * 0.8f)) }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { details(roomy) }
                    }
                } else {
                    // Ukuran sampul mengikuti ruang yang tersisa, jadi tidak pernah menimpa tombol di HP kecil.
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        art(minOf(maxWidth * 0.8f, maxHeight * 0.94f))
                    }
                    Column(Modifier.padding(horizontal = 24.dp)) { details(roomy) }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        BackHandler(enabled = panel != null) { panel = null }
        MusicSheet(panel == NowPanel.LYRICS, { panel = null }, heightFraction = 0.9f) {
            LyricsPanel(state, accent, loadLyrics) { panel = null }
        }
        MusicSheet(panel == NowPanel.SOUND, { panel = null }) { SoundPanel(sound, state.endless, accent) }
        MusicSheet(panel == NowPanel.TIMER, { panel = null }, heightFraction = null) { SleepPanel(state.endless, accent) }
    }
}

private fun sourceText(track: Track?): String = when (track?.audioKind) {
    null -> "Musik"
    AudioKind.FULL -> "File di HP · lagu penuh"
    AudioKind.STREAM -> "Lagu penuh gratis · ${track.source}"
    AudioKind.RADIO -> "Radio langsung"
    AudioKind.AMBIENT -> "Suara tenang · tanpa internet"
    AudioKind.PREVIEW -> "Pratinjau 30 detik · ${track.source}"
}

@Composable
private fun NowPlayingDetails(
    state: MusicUiState,
    track: Track?,
    isFavorite: Boolean,
    accent: Color,
    stage: MusicStageState,
    sound: SoundSettings,
    skippable: Boolean,
    roomy: Boolean,
    openPanel: (NowPanel) -> Unit,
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
        if (track != null && skippable) {
            HeartButton(isFavorite, { onToggleFavorite(track) }, Modifier.testTag("music_np_favorite"))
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
    if (state.endless) LiveStrip(state, track?.audioKind == AudioKind.RADIO) else SeekSection(state, accent)
    Spacer(Modifier.height(10.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (state.endless) Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (!state.endless) {
            IconButton(onClick = MusicPlayer::toggleShuffle) {
                Icon(MhIcons.Shuffle, contentDescription = if (state.shuffle) "Acak: aktif" else "Acak: mati",
                    tint = if (state.shuffle) accent else MusicColors.TextDim)
            }
        }
        val unit = if (track?.audioKind == AudioKind.RADIO) "Stasiun" else "Lagu"
        if (skippable) GlassRoundButton(MhIcons.SkipPreviousFilled, "$unit sebelumnya", MusicPlayer::previous, 56.dp)
        GlassRoundButton(
            if (state.isPlaying) MhIcons.PauseFilled else MhIcons.PlayArrowFilled,
            if (state.isPlaying) "Jeda" else "Putar",
            MusicPlayer::togglePlay, 76.dp,
            modifier = Modifier.testTag("music_toggle"),
            filled = Color.White, tint = Color.Black
        )
        if (skippable) GlassRoundButton(MhIcons.SkipNextFilled, "$unit berikutnya", MusicPlayer::next, 56.dp)
        if (!state.endless) {
            IconButton(onClick = MusicPlayer::cycleRepeat) {
                val (icon, label) = when (state.repeatMode) {
                    Player.REPEAT_MODE_ONE -> MhIcons.RepeatOne to "Ulang: satu lagu"
                    Player.REPEAT_MODE_ALL -> MhIcons.RepeatAll to "Ulang: semua"
                    else -> MhIcons.RepeatAll to "Ulang: mati"
                }
                Icon(icon, contentDescription = label, tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) accent else MusicColors.TextDim)
            }
        }
    }
    if (roomy) {
        Spacer(Modifier.height(10.dp))
        val style = VisualStyle.of(sound.visual)
        StageVisualizer(
            stage, style, accent,
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Ganti gaya visualizer ke ${style.next.label}") {
                    MusicAudio.update { it.copy(visual = style.next.ordinal) }
                }
                .testTag("music_visualizer")
        )
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val m = Modifier.weight(1f)
        if (track != null && skippable) ActionTile("Lirik", MusicIcons.Lyrics, m.testTag("music_open_lyrics")) { openPanel(NowPanel.LYRICS) }
        ActionTile("Suara", MusicIcons.Sliders, m.testTag("music_open_sound"), active = sound.eqOn || sound.tempoChanged, accent = accent) { openPanel(NowPanel.SOUND) }
        TimerTile(accent, m.testTag("music_open_timer")) { openPanel(NowPanel.TIMER) }
        if (track != null && skippable) ActionTile("Playlist", MusicIcons.ListPlus, m) { onAddToPlaylist(track) }
        if (track?.sourceUrl != null) ActionTile(if (track.audioKind == AudioKind.RADIO) "Situs" else track.source, MhIcons.OpenInNew, m) { onOpenSource(track) }
    }
}

/** Posisi lagu. Satu-satunya bagian layar ini yang diperbarui terus selama lagu berjalan. */
@Composable
private fun SeekSection(state: MusicUiState, accent: Color) {
    val live by MusicPlayer.position.collectAsStateWithLifecycle()
    val fresh = live.mediaId != null && live.mediaId == state.currentMediaId
    val position = if (fresh) live.positionMs else state.positionMs
    val duration = (if (fresh && live.durationMs > 0) live.durationMs else state.durationMs).coerceAtLeast(1L)
    var previewFraction by remember { mutableFloatStateOf(-1f) }
    WaveformSeekBar(
        seed = state.currentMediaId ?: state.title,
        progress = { position.toFloat() / duration },
        accent = accent,
        onSeekPreview = { previewFraction = it },
        onSeek = { f -> MusicPlayer.seekTo((f * duration).toLong()); previewFraction = -1f }
    )
    val shownPos = if (previewFraction >= 0f) (previewFraction * duration).toLong() else position
    val style = TextStyle(fontSize = 12.sp).tabularNumbers()
    Row(Modifier.fillMaxWidth()) {
        Text(formatDuration(shownPos), color = MusicColors.TextDim, style = style)
        Spacer(Modifier.weight(1f))
        if (state.isBuffering) Text("Memuat…", color = MusicColors.TextFaint, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(formatDuration(if (duration <= 1L) 0L else duration), color = MusicColors.TextDim, style = style)
    }
}

/** Pengganti seek bar untuk siaran yang tidak punya akhir. */
@Composable
private fun LiveStrip(state: MusicUiState, radio: Boolean) {
    GlassSurface(Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            LiveDot(active = state.isPlaying && !state.isBuffering, color = if (radio) MusicColors.Danger else MusicColors.SecondAccent)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    radio && state.isBuffering -> "Menyambung ke stasiun…"
                    radio && state.isPlaying -> "SIARAN LANGSUNG"
                    radio -> "Dijeda. Lanjutkan untuk kembali ke siaran langsung."
                    state.isPlaying -> "Dibuat langsung di HP kamu, tanpa henti"
                    else -> "Dijeda"
                },
                color = MusicColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Tombol ikon + tulisan kecil; semuanya sama lebar, jadi tidak ada yang tersembunyi di luar layar. */
@Composable
private fun ActionTile(label: String, icon: ImageVector, modifier: Modifier, active: Boolean = false, accent: Color = MusicColors.DefaultAccent, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .pressScale(0.94f)
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) accent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MusicColors.Text, modifier = Modifier.size(20.dp))
        Text(label, color = MusicColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tombol timer tidur; selama aktif menampilkan sisa waktunya. */
@Composable
private fun TimerTile(accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val mode by SleepTimer.mode.collectAsStateWithLifecycle()
    ActionTile(sleepLabel(mode) ?: "Timer", MusicIcons.Moon, modifier, active = mode != null, accent = accent, onClick = onClick)
}

private fun queueUnit(kind: AudioKind?): String = when (kind) {
    AudioKind.RADIO -> "stasiun"
    AudioKind.AMBIENT -> "suara"
    else -> "lagu"
}

/** Antrean: lompat ke lagu, pindah urutan, hapus. */
@Composable
internal fun QueueScreen(state: MusicUiState, onClose: () -> Unit) {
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
                "${state.queue.size} ${queueUnit(state.currentTrack?.audioKind)} · ${if (state.shuffle) "acak aktif" else "urut"}",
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
                            Text(q.title, color = if (current) lerp(accent, Color.White, 0.45f) else MusicColors.Text, fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(q.artist, if (q.kind == AudioKind.FULL) "" else q.kind.badge).filter { it.isNotBlank() }.joinToString(" · "),
                                color = MusicColors.TextDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
