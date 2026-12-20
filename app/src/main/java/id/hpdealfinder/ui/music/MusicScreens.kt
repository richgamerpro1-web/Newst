package id.hpdealfinder.ui.music

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import id.hpdealfinder.music.MusicLibrary
import id.hpdealfinder.music.MusicPlayer
import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.music.Song
import id.hpdealfinder.music.filterSongs
import id.hpdealfinder.music.formatDuration
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.tabularNumbers
import kotlinx.coroutines.delay

/** Posisi seek bar diperbarui dua kali per detik selama lagu diputar. */
@Composable
private fun PollPlaybackPosition(isPlaying: Boolean) {
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            MusicPlayer.refresh()
            delay(500)
        }
    }
}

@Composable
private fun Artwork(uri: Uri?, size: androidx.compose.ui.unit.Dp, corner: androidx.compose.ui.unit.Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Icon(MhIcons.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size * 0.42f))
        if (uri != null) {
            AsyncImage(model = uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

/** Mini player yang menempel di atas panggung bawah selama ada lagu di antrean. */
@Composable
fun MiniPlayer(state: MusicUiState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    PollPlaybackPosition(state.isPlaying)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
        modifier = modifier
            .height(60.dp)
            .testTag("music_mini_player")
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp, end = 4.dp)
            ) {
                Artwork(state.artworkUri, 42.dp, 10.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.title.ifBlank { "Musik" }, style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.artist, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = MusicPlayer::togglePlay, modifier = Modifier.testTag("music_mini_toggle")) {
                    Icon(
                        if (state.isPlaying) MhIcons.PauseFilled else MhIcons.PlayArrowFilled,
                        contentDescription = if (state.isPlaying) "Jeda" else "Putar"
                    )
                }
                IconButton(onClick = MusicPlayer::next) {
                    Icon(MhIcons.SkipNextFilled, contentDescription = "Lagu berikutnya")
                }
            }
            val fraction = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Layar Musik: izin, Now Playing, cari, dan daftar lagu dari penyimpanan HP. */
@Composable
fun MusicScreen(onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            MusicContent(onClose)
        }
    }
}

@Composable
private fun MusicContent(onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(MusicLibrary.hasPermission(context)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val state by MusicPlayer.state.collectAsStateWithLifecycle()

    // Cek ulang izin setiap kali layar kembali aktif (setelah dialog izin atau halaman Pengaturan).
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = MusicLibrary.hasPermission(context)
                if (now != granted) {
                    granted = now
                    reloadKey++
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { MusicPlayer.connect(context) }

    val loaded by produceState<List<Song>?>(initialValue = null, granted, reloadKey) {
        value = if (granted) MusicLibrary.load(context) else emptyList()
    }
    var query by rememberSaveable { mutableStateOf("") }
    val songs = remember(loaded, query) { filterSongs(loaded.orEmpty(), query) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            IconButton(onClick = onClose) { Icon(MhIcons.ArrowBack, contentDescription = "Kembali") }
            Text("Musik", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (!granted) {
            val activity = context.findActivity()
            val permanentlyDenied = askedOnce && activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, MusicLibrary.requiredPermission)
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Text("Putar lagu dari HP kamu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "MallHunt butuh izin membaca file audio untuk menampilkan lagu di penyimpanan HP. " +
                        "Lagu tetap berputar saat kamu scroll, pindah tab, membuka aplikasi lain, atau mengunci layar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (permanentlyDenied) {
                    Button(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) { Text("Buka pengaturan izin") }
                } else {
                    Button(
                        onClick = {
                            askedOnce = true
                            activity?.let { ActivityCompat.requestPermissions(it, arrayOf(MusicLibrary.requiredPermission), 4401) }
                        },
                        modifier = Modifier.testTag("music_grant_permission")
                    ) { Text("Izinkan akses lagu") }
                }
            }
            return@Column
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            if (state.hasMedia) {
                item(key = "now") { NowPlaying(state) }
            }
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari judul, artis, atau album") },
                    leadingIcon = { Icon(MhIcons.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            when {
                loaded == null -> item(key = "loading") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(16.dp))
                }
                songs.isEmpty() -> item(key = "empty") {
                    Text(
                        if (query.isBlank()) "Belum ada lagu di HP ini. Salin file MP3/M4A/FLAC ke folder Music, lalu buka lagi."
                        else "Tidak ada lagu yang cocok dengan \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
                else -> itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                    SongRow(song, isCurrent = state.currentMediaId == song.id.toString(), isPlaying = state.isPlaying) {
                        MusicPlayer.playQueue(context, songs, index)
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlaying(state: MusicUiState) {
    PollPlaybackPosition(state.isPlaying)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val duration = state.durationMs.coerceAtLeast(1L)
    val shownPos = if (dragging) (dragValue * duration).toLong() else state.positionMs
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Box(modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f)) {
            Artwork(state.artworkUri, 280.dp, 24.dp)
        }
        Text(state.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(state.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = if (dragging) dragValue else (state.positionMs.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = {
                MusicPlayer.seekTo((dragValue * duration).toLong())
                dragging = false
            },
            modifier = Modifier.semantics { contentDescription = "Posisi lagu" }
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(formatDuration(shownPos), style = MaterialTheme.typography.labelSmall.tabularNumbers())
            Spacer(Modifier.weight(1f))
            Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall.tabularNumbers())
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = MusicPlayer::toggleShuffle) {
                Icon(MhIcons.Shuffle, contentDescription = if (state.shuffle) "Acak: aktif" else "Acak: mati",
                    tint = if (state.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = MusicPlayer::previous) { Icon(MhIcons.SkipPreviousFilled, contentDescription = "Lagu sebelumnya") }
            Surface(
                onClick = MusicPlayer::togglePlay,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp).testTag("music_toggle")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (state.isPlaying) MhIcons.PauseFilled else MhIcons.PlayArrowFilled,
                        contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            IconButton(onClick = MusicPlayer::next) { Icon(MhIcons.SkipNextFilled, contentDescription = "Lagu berikutnya") }
            IconButton(onClick = MusicPlayer::cycleRepeat) {
                val (icon, label) = when (state.repeatMode) {
                    Player.REPEAT_MODE_ONE -> MhIcons.RepeatOne to "Ulang: satu lagu"
                    Player.REPEAT_MODE_ALL -> MhIcons.RepeatAll to "Ulang: semua"
                    else -> MhIcons.RepeatAll to "Ulang: mati"
                }
                Icon(icon, contentDescription = label,
                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SongRow(song: Song, isCurrent: Boolean, isPlaying: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Putar ${song.title}", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Artwork(song.artworkUri, 46.dp, 10.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${song.artist} · ${formatDuration(song.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isCurrent) {
            Icon(
                if (isPlaying) MhIcons.PauseFilled else MhIcons.PlayArrowFilled,
                contentDescription = if (isPlaying) "Sedang diputar" else "Dijeda",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
