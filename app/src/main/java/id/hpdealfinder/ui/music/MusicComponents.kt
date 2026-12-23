package id.hpdealfinder.ui.music

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.music.AlbumInfo
import id.hpdealfinder.music.AudioKind
import id.hpdealfinder.music.MusicErrorKind
import id.hpdealfinder.music.Track
import id.hpdealfinder.music.UserPlaylist
import id.hpdealfinder.music.formatDuration
import id.hpdealfinder.music.trackSubtitle
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.pingPong
import id.hpdealfinder.ui.motion.pressScale
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberSteppedPhase
import id.hpdealfinder.ui.motion.rememberTapHaptic

/** Aksi yang bisa dilakukan pada lagu dari halaman mana pun. */
@Immutable
class MusicActions(
    val play: (tracks: List<Track>, index: Int) -> Unit,
    val shuffle: (tracks: List<Track>) -> Unit,
    val playNext: (Track) -> Unit,
    val addToQueue: (Track) -> Unit,
    val toggleFavorite: (Track) -> Unit,
    val addToPlaylist: (Track) -> Unit,
    val openArtist: (id: String, name: String) -> Unit,
    val openAlbum: (id: String, title: String) -> Unit,
    val openSource: (Track) -> Unit
) {
    companion object {
        /** Untuk pratinjau/tes: semua aksi tidak melakukan apa-apa. */
        val None = MusicActions({ _, _ -> }, {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {})
    }
}

/** Informasi pemutaran yang dibutuhkan baris lagu. */
@Immutable
data class NowInfo(val currentId: String? = null, val isPlaying: Boolean = false, val favorites: Set<String> = emptySet())

@Composable
internal fun SectionHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.Bottom, modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MusicColors.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, color = MusicColors.TextDim, fontSize = 13.sp)
        }
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) { Text(action, color = MusicColors.TextDim, fontSize = 13.sp) }
        }
    }
}

/** Label pendek jenis audio, supaya pratinjau, lagu penuh, dan siaran langsung tidak tertukar. */
internal val AudioKind.badge: String
    get() = when (this) {
        AudioKind.PREVIEW -> "30 dtk"
        AudioKind.FULL -> "HP"
        AudioKind.STREAM -> "Penuh"
        AudioKind.RADIO -> "LIVE"
        AudioKind.AMBIENT -> "Suara alam"
    }

@Composable
internal fun PreviewBadge(track: Track, modifier: Modifier = Modifier) {
    val label = when {
        track.isPointer -> "Audius"
        !track.playable -> "Tanpa audio"
        else -> track.audioKind.badge
    }
    val color = when {
        track.isPointer -> MusicColors.TextFaint
        !track.playable || track.audioKind == AudioKind.RADIO -> MusicColors.Danger
        track.audioKind == AudioKind.STREAM -> MusicColors.SecondAccent
        else -> MusicColors.TextDim
    }
    Text(
        label,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

/** Baris lagu: sampul, judul, "artis · album · tahun", durasi, favorit, dan menu aksi. */
@Composable
internal fun TrackRow(
    track: Track,
    now: NowInfo,
    actions: MusicActions,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    showAlbum: Boolean = true,
    extraMenu: List<Pair<String, () -> Unit>> = emptyList()
) {
    val isCurrent = now.currentId == track.id
    val fav = track.id in now.favorites
    var menu by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Putar ${track.title}", onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 7.dp, bottom = 7.dp)
            .alpha(if (track.playable) 1f else 0.55f)
            .testTag("music_track_row")
    ) {
        if (rank != null) {
            Text(
                rank.toString(), color = if (rank <= 3) MusicColors.Text else MusicColors.TextFaint,
                fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.width(24.dp)
            )
        }
        Box {
            CoverImage(track.artworkUrl, 50.dp, 12.dp)
            if (isCurrent) {
                Box(
                    Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) { MiniEqualizer(now.isPlaying, Color.White) }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (track.isPointer) "Lagu Audius" else track.title, color = if (isCurrent) MusicColors.SecondAccent else MusicColors.Text,
                fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PreviewBadge(track)
                Text(
                    if (track.isPointer) "Judulnya dimuat lagi saat online" else trackSubtitle(track, showAlbum).ifBlank { track.source },
                    color = MusicColors.TextDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (track.durationMs > 0) {
            Text(formatDuration(track.durationMs), color = MusicColors.TextFaint, fontSize = 12.sp)
        }
        HeartButton(fav, { actions.toggleFavorite(track) }, Modifier.size(40.dp), iconSize = 20.dp, idle = MusicColors.TextDim)
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) {
                Icon(MhIcons.MoreHoriz, contentDescription = "Menu lagu", tint = MusicColors.TextDim)
            }
            TrackMenu(track, menu, { menu = false }, actions, extraMenu)
        }
    }
}

@Composable
internal fun TrackMenu(track: Track, expanded: Boolean, onDismiss: () -> Unit, actions: MusicActions, extra: List<Pair<String, () -> Unit>> = emptyList()) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val entries = buildList<Triple<String, ImageVector, () -> Unit>> {
            if (track.playable) {
                add(Triple("Putar berikutnya", MhIcons.SkipNext) { actions.playNext(track) })
                add(Triple("Tambah ke antrean", MusicIcons.Queue) { actions.addToQueue(track) })
            }
            add(Triple("Tambah ke playlist", MusicIcons.ListPlus) { actions.addToPlaylist(track) })
            track.artistId?.let { id -> add(Triple("Lihat artis", MhIcons.Person) { actions.openArtist(id, track.artist) }) }
            track.albumId?.let { id -> add(Triple("Lihat album", MusicIcons.Disc) { actions.openAlbum(id, track.album) }) }
            if (track.sourceUrl != null) add(Triple("Buka di ${track.source}", MhIcons.OpenInNew) { actions.openSource(track) })
        }
        entries.forEach { (label, icon, block) ->
            DropdownMenuItem(
                text = { Text(label) },
                leadingIcon = { Icon(icon, contentDescription = null) },
                onClick = { onDismiss(); block() }
            )
        }
        if (extra.isNotEmpty()) HorizontalDivider()
        extra.forEach { (label, block) ->
            DropdownMenuItem(text = { Text(label) }, onClick = { onDismiss(); block() })
        }
    }
}

/** Kartu lagu untuk carousel horizontal. */
@Composable
internal fun TrackCard(track: Track, now: NowInfo, onClick: () -> Unit, size: Dp = 148.dp) {
    Column(
        modifier = Modifier
            .width(size)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClickLabel = "Putar ${track.title}", onClick = onClick)
            .padding(bottom = 6.dp)
    ) {
        Box {
            CoverImage(track.artworkUrl, size, 18.dp)
            if (now.currentId == track.id) {
                Box(Modifier.padding(8.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(5.dp)) {
                    MiniEqualizer(now.isPlaying, Color.White)
                }
            }
            if (track.rank != null) {
                Text(
                    "#${track.rank}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                        .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(track.title, color = MusicColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, color = MusicColors.TextDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun TrackCarousel(tracks: List<Track>, now: NowInfo, actions: MusicActions, modifier: Modifier = Modifier) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
    ) {
        items(tracks.size, key = { tracks[it].id }) { i ->
            TrackCard(tracks[i], now, onClick = { actions.play(tracks, i) })
        }
    }
}

@Composable
internal fun AlbumTile(album: AlbumInfo, onClick: () -> Unit, size: Dp = 140.dp) {
    Column(
        Modifier.width(size).clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Buka album ${album.title}", onClick = onClick)
    ) {
        CoverImage(album.coverUrl, size, 16.dp)
        Spacer(Modifier.height(6.dp))
        Text(album.title, color = MusicColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(album.year?.toString(), album.trackCount?.let { "$it lagu" }).joinToString(" · "),
            color = MusicColors.TextDim, fontSize = 12.sp, maxLines = 1)
    }
}

/** Pilihan berbentuk pil (genre, kelompok radio, preset suara). */
@Composable
internal fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, accent: Color = MusicColors.DefaultAccent, icon: ImageVector? = null) {
    val haptic = rememberTapHaptic()
    val fill by animateColorAsState(if (selected) accent else Color.White.copy(alpha = 0.09f), tween(220), label = "chip")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .pressScale(0.94f)
            .clip(RoundedCornerShape(50))
            .background(fill)
            .selectable(selected = selected, role = Role.RadioButton) { haptic(); onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        val ink = if (selected) Color.Black else MusicColors.Text
        if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
        Text(label, color = ink, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

/** Deretan pilihan yang bisa digeser ke samping. */
@Composable
internal fun <T> ChoiceRow(items: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier, accent: Color = MusicColors.DefaultAccent, padding: Dp = 16.dp) {
    LazyRow(contentPadding = PaddingValues(horizontal = padding), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        items(items.size) { i -> ChoiceChip(label(items[i]), items[i] == selected, { onSelect(items[i]) }, accent = accent) }
    }
}

/** Tombol pil kaca dengan ikon (Putar, Acak, dll.). */
@Composable
internal fun PillButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, accent: Color = MusicColors.DefaultAccent) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .pressScale(0.95f)
            .clip(RoundedCornerShape(50))
            .background(if (primary) accent else Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (primary) Color.Black else MusicColors.Text, modifier = Modifier.size(18.dp))
        Text(label, color = if (primary) Color.Black else MusicColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

/** Pesan status: offline, galat server, kosong. */
@Composable
internal fun StateMessage(kind: MusicErrorKind?, message: String?, onRetry: (() -> Unit)?, modifier: Modifier = Modifier, emptyText: String = "Tidak ada hasil") {
    val (icon, title, body) = when (kind) {
        MusicErrorKind.OFFLINE -> Triple(MusicIcons.WifiOff, "Kamu sedang offline", "Sambungkan internet untuk mencari lagu. Lagu di HP dan data yang tersimpan tetap bisa dibuka.")
        MusicErrorKind.SERVER -> Triple(MhIcons.Refresh, "Layanan musik tidak menjawab", message ?: "Coba lagi sebentar lagi. Sumber cadangan juga sudah dicoba.")
        MusicErrorKind.EMPTY, null -> Triple(MhIcons.Search, emptyText, message.takeIf { kind == MusicErrorKind.EMPTY && it != "Tidak ada hasil" } ?: "Coba kata kunci lain, misalnya nama artis.")
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 28.dp).testTag("music_state_message")
    ) {
        Icon(icon, contentDescription = null, tint = MusicColors.TextDim, modifier = Modifier.size(34.dp))
        Text(title, color = MusicColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(body, color = MusicColors.TextDim, fontSize = 13.5.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (onRetry != null && kind != MusicErrorKind.EMPTY) {
            PillButton("Coba lagi", MhIcons.Refresh, onRetry, Modifier.padding(top = 6.dp))
        }
    }
}

/** Pita kecil: data lama ditampilkan karena offline/sumber gagal. */
@Composable
internal fun StaleBanner(text: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x33FFB020))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(MusicIcons.WifiOff, contentDescription = null, tint = Color(0xFFFFC24D), modifier = Modifier.size(16.dp))
        Text(text, color = Color(0xFFFFD98A), fontSize = 12.5.sp)
    }
}

private val SkeletonColor = Color.White.copy(alpha = 0.11f)

/** Denyut pelan yang hanya mengubah transparansi lapisan, tanpa menyusun ulang isinya. */
@Composable
private fun Modifier.skeletonPulse(): Modifier {
    if (rememberReduceMotion()) return this
    val phase = rememberSteppedPhase(periodMs = 1_600, fps = 20)
    return graphicsLayer { alpha = 0.4f + 0.6f * pingPong(phase.value) }
}

/** Kerangka abu-abu berdenyut selama data dimuat. */
@Composable
internal fun SkeletonRows(count: Int = 6) {
    Column(Modifier.testTag("music_loading").skeletonPulse()) {
        repeat(count) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(SkeletonColor))
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(SkeletonColor))
                    Box(Modifier.fillMaxWidth(0.4f).height(10.dp).clip(RoundedCornerShape(6.dp)).background(SkeletonColor))
                }
            }
        }
    }
}

@Composable
internal fun SkeletonCarousel() {
    Row(Modifier.padding(horizontal = 20.dp).skeletonPulse(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(3) { Box(Modifier.size(148.dp).clip(RoundedCornerShape(18.dp)).background(SkeletonColor)) }
    }
}

@Composable
internal fun musicFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MusicColors.Text,
    unfocusedTextColor = MusicColors.Text,
    focusedBorderColor = MusicColors.Stroke,
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = Color.White.copy(alpha = 0.09f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.07f),
    cursorColor = MusicColors.SecondAccent,
    focusedPlaceholderColor = MusicColors.TextFaint,
    unfocusedPlaceholderColor = MusicColors.TextFaint,
    focusedLeadingIconColor = MusicColors.TextDim,
    unfocusedLeadingIconColor = MusicColors.TextDim,
    focusedTrailingIconColor = MusicColors.TextDim,
    unfocusedTrailingIconColor = MusicColors.TextDim
)

/** Dialog satu isian (nama playlist baru / ganti nama). */
@Composable
internal fun TextInputDialog(title: String, initial: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it.take(60) }, singleLine = true, placeholder = { Text("Nama playlist") },
                modifier = Modifier.testTag("music_playlist_name"))
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

/** Pilih playlist untuk lagu, atau buat yang baru. */
@Composable
internal fun PlaylistPickerDialog(track: Track, playlists: List<UserPlaylist>, onPick: (UserPlaylist) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(playlists.isEmpty()) }
    if (creating) {
        TextInputDialog("Playlist baru", "", "Buat & tambahkan", onConfirm = onCreate, onDismiss = onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah \"${track.title}\" ke…", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { creating = true }.padding(10.dp)
                ) {
                    Icon(MhIcons.Add, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Playlist baru", fontWeight = FontWeight.SemiBold)
                }
                playlists.take(30).forEach { pl ->
                    val has = pl.tracks.any { it.id == track.id }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !has) { onPick(pl) }.padding(10.dp)
                    ) {
                        Icon(MusicIcons.Library, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(pl.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (has) "Sudah ada" else "${pl.tracks.size} lagu", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
