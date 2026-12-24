package id.hpdealfinder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.components.CardFeedback
import id.hpdealfinder.ui.icons.MhIcons

/** Yang dilaporkan daftar feed ke ViewModel. [NONE] = daftar biasa tanpa pagination, mis. di tes dan pratinjau. */
@Immutable
internal class FeedListActions(
    /** Ujung halaman yang terbuka hampir terlihat. */
    val onLoadMore: () -> Unit = {},
    val onRetry: () -> Unit = {},
    /** Mulai digulir: susunan yang sudah tampil tidak boleh bergeser lagi. */
    val onTouched: () -> Unit = {},
    /** Id kartu yang terbaca saat guliran dimulai atau berhenti. */
    val onSeen: (List<String>) -> Unit = {},
    val onOpenLocation: () -> Unit = {},
    /** Sumber atau rute sebuah kartu dibuka. */
    val onSourceOpened: (PromoItem) -> Unit = {},
    val feedback: CardFeedback? = null
) {
    companion object {
        val NONE = FeedListActions()
    }
}

/** Kartu yang cukup terlihat untuk dianggap sudah dilihat: separuh kartunya, atau memenuhi separuh layar. */
internal fun LazyListLayoutInfo.readableKeys(): List<String> {
    val viewport = viewportEndOffset - viewportStartOffset
    return visibleItemsInfo.filter { card ->
        val shown = minOf(card.offset + card.size, viewportEndOffset) - maxOf(card.offset, viewportStartOffset)
        shown > 0 && shown * 2 >= minOf(card.size, viewport)
    }.mapNotNull { it.key as? String }
}

/** Baris terakhir feed: memuat, gagal (bisa dicoba lagi), atau sudah habis. */
@Composable
internal fun FeedTailRow(tail: FeedTail, hasMore: Boolean, canWiden: Boolean, actions: FeedListActions) {
    val loading = hasMore || tail.status == FeedTail.Status.LOADING
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
            .padding(horizontal = 24.dp, vertical = 22.dp)
            .testTag("feed_tail_${if (loading) "loading" else tail.status.name.lowercase()}")
    ) {
        if (loading) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            TailText(if (hasMore) "Memuat konten berikutnya..." else "Mencari konten lain...")
            return@Column
        }
        if (tail.status == FeedTail.Status.ERROR) {
            TailText("Belum bisa mengambil konten lain. ${tail.message}".trim())
            OutlinedButton(onClick = actions.onRetry, shape = CircleShape, modifier = Modifier.testTag("btn_tail_retry")) { Text("Coba lagi") }
            return@Column
        }
        TailText("Kamu sudah melihat semuanya untuk filter ini.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = actions.onRetry, shape = CircleShape, modifier = Modifier.testTag("btn_tail_more")) { Text("Cari lagi") }
            if (canWiden) {
                TextButton(onClick = actions.onOpenLocation, modifier = Modifier.testTag("btn_tail_region")) { Text("Perluas wilayah") }
            }
        }
    }
}

@Composable
private fun TailText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

/** Muncul di bawah filter saat ada konten baru yang peringkatnya lebih tinggi. Bacaan tidak bergeser sampai ini ditekan. */
@Composable
internal fun FreshContentPill(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var shownCount by remember { mutableIntStateOf(count) }
    if (count > 0) shownCount = count
    AnimatedVisibility(
        visible = count > 0,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.testTag("btn_fresh_content")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(MhIcons.ExpandLess, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(16.dp))
                Text(
                    text = if (shownCount > 99) "99+ konten baru" else "$shownCount konten baru",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.surface
                )
            }
        }
    }
}
