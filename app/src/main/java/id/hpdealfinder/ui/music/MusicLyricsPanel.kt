package id.hpdealfinder.ui.music

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.LyricLine
import id.hpdealfinder.music.LyricsQuery
import id.hpdealfinder.music.LyricsResult
import id.hpdealfinder.music.MusicPlayer
import id.hpdealfinder.music.MusicUiState
import id.hpdealfinder.music.lyricIndexAt
import id.hpdealfinder.ui.icons.MhIcons
import kotlinx.coroutines.delay

/** Lirik lagu yang sedang diputar. Baru dicari saat panel ini dibuka. */
@Composable
internal fun ColumnScope.LyricsPanel(state: MusicUiState, accent: Color, load: suspend (LyricsQuery) -> LyricsResult, onClose: () -> Unit) {
    val track = state.currentTrack
    val kind = track?.audioKind
    val query = LyricsQuery.of(track, state.artist)?.let { q ->
        if (q.durationMs <= 0L && kind == AudioKind.FULL) q.copy(durationMs = state.durationMs) else q
    }
    var attempt by remember { mutableIntStateOf(0) }
    val result by produceState<LyricsResult?>(null, query, attempt) {
        value = null
        if (query != null) value = load(query)
    }
    SheetTitle(query?.title ?: "Lirik") {
        IconButton(onClick = onClose) { Icon(MhIcons.Close, contentDescription = "Tutup lirik", tint = MusicColors.TextDim) }
    }
    Box(Modifier.weight(1f).fillMaxWidth()) {
        when (val r = result) {
            null -> if (query == null) LyricsNote(
                if (kind == AudioKind.RADIO) "Judul lagunya belum diketahui" else "Tidak ada yang bisa dicari",
                if (kind == AudioKind.RADIO) "Lirik muncul saat stasiun mengirim nama lagu yang sedang disiarkan. Tidak semua stasiun mengirimnya." else "Putar sebuah lagu dulu."
            ) else SkeletonRows(6)
            is LyricsResult.Found -> {
                val lyrics = r.lyrics
                val timed = kind == AudioKind.FULL || kind == AudioKind.STREAM
                when {
                    lyrics.instrumental && lyrics.plain.isEmpty() -> LyricsNote("Lagu instrumental", "Tidak ada lirik, nikmati musiknya saja.")
                    timed && lyrics.synced.isNotEmpty() -> SyncedLyrics(lyrics.synced, state, accent)
                    else -> PlainLyrics(
                        lyrics.plain,
                        when (kind) {
                            AudioKind.PREVIEW -> "Ini pratinjau 30 detik, jadi liriknya tidak bisa mengikuti lagu."
                            AudioKind.RADIO -> "Radio tidak mengirim posisi lagu, jadi geser sendiri liriknya."
                            else -> "Lirik ini belum punya waktu per baris."
                        }
                    )
                }
            }
            LyricsResult.NotFound -> LyricsNote("Lirik belum tersedia", "Belum ada yang menambahkan lirik lagu ini di LRCLIB.")
            is LyricsResult.Failed -> LyricsNote(
                if (r.offline) "Kamu sedang offline" else "Lirik belum bisa dimuat",
                r.waitSeconds?.let { "Server meminta jeda. Coba lagi dalam $it detik." } ?: "Periksa koneksi lalu coba lagi."
            ) { attempt++ }
        }
    }
    Text(
        "Lirik dari LRCLIB (lrclib.net), kumpulan buatan komunitas. Hak cipta lirik tetap milik pemiliknya.",
        color = MusicColors.TextFaint, fontSize = 11.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)
    )
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(state.title, color = MusicColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(state.artist, color = MusicColors.TextDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        GlassRoundButton(
            if (state.isPlaying) MhIcons.PauseFilled else MhIcons.PlayArrowFilled, if (state.isPlaying) "Jeda" else "Putar",
            MusicPlayer::togglePlay, 48.dp, filled = accent, tint = Color.Black
        )
        Spacer(Modifier.width(6.dp))
        GlassRoundButton(MhIcons.SkipNextFilled, "Berikutnya", MusicPlayer::next, 44.dp)
    }
}

@Composable
private fun LyricsNote(title: String, body: String, onRetry: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(32.dp).testTag("music_lyrics_note"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Icon(MusicIcons.Lyrics, contentDescription = null, tint = MusicColors.TextFaint)
        Text(title, color = MusicColors.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
        Text(body, color = MusicColors.TextDim, fontSize = 13.5.sp, textAlign = TextAlign.Center)
        if (onRetry != null) PillButton("Coba lagi", MhIcons.Refresh, onRetry, Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun PlainLyrics(lines: List<String>, note: String) {
    LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp), modifier = Modifier.fillMaxSize().testTag("music_lyrics_plain")) {
        item { Text(note, color = MusicColors.TextFaint, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 12.dp)) }
        items(lines.size) { i -> Text(lines[i], color = MusicColors.Text, fontSize = 18.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** Lirik yang mengikuti lagu: baris yang sedang dinyanyikan menyala dan bergulir sendiri; ketuk baris untuk melompat ke sana. */
@Composable
private fun SyncedLyrics(lines: List<LyricLine>, state: MusicUiState, accent: Color) {
    fun position() = MusicPlayer.positionNow().takeIf { it > 0L } ?: state.positionMs
    var current by remember(lines) { mutableIntStateOf(lyricIndexAt(lines, position())) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (current - 2).coerceAtLeast(0))
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var follow by remember { mutableStateOf(true) }
    // Berhenti selama aplikasi tidak terlihat; begitu dibuka lagi langsung menyusul posisi lagu.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lines, state.isPlaying, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                current = lyricIndexAt(lines, position() + LEAD_MS)
                if (!state.isPlaying) break
                delay(120)
            }
        }
    }
    // Digeser pengguna: berhenti mengikuti sebentar.
    LaunchedEffect(dragged) {
        if (dragged) follow = false else { delay(3_500); follow = true }
    }
    LaunchedEffect(current, follow) {
        if (follow && current >= 0) list.animateScrollToItem(current, -list.layoutInfo.viewportSize.height / 3)
    }
    LazyColumn(state = list, contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 260.dp), modifier = Modifier.fillMaxSize().testTag("music_lyrics_synced")) {
        itemsIndexed(lines) { i, line ->
            val focus = animateFloatAsState(if (i == current) 1f else 0f, tween(280), label = "line")
            Text(
                line.text.ifBlank { "♪" },
                color = if (i == current) Color.White else MusicColors.Text, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Putar dari baris ini") {
                        MusicPlayer.seekTo(line.timeMs); current = i; follow = true
                    }
                    .padding(vertical = 9.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        val s = 0.92f + 0.08f * focus.value
                        scaleX = s; scaleY = s
                        alpha = 0.34f + 0.66f * focus.value
                    }
            )
        }
    }
}

/** Baris menyala sedikit lebih awal karena mata butuh waktu untuk membaca. */
private const val LEAD_MS = 180L
