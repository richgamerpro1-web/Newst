package id.hpdealfinder.pixelworlds.feature.herofeed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.hpdealfinder.pixelworlds.core.performance.FeedPlaybackCoordinator
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.data.character.Characters
import id.hpdealfinder.pixelworlds.data.settings.AppSettings
import id.hpdealfinder.pixelworlds.data.settings.SettingsStore

@Composable
fun HeroFeedScreen(
    settingsStore: SettingsStore,
    governor: PerformanceGovernor,
    onOpenWorld: (String) -> Unit,
    onOpenLab: (String) -> Unit
) {
    val settings by settingsStore.settings.collectAsState(initial = AppSettings())
    val listState = rememberLazyListState()
    val coordinator = remember(governor) { FeedPlaybackCoordinator(governor) }

    val layoutInfo by remember { derivedStateOf { listState.layoutInfo } }
    val visibleIndices = layoutInfo.visibleItemsInfo.map { it.index }
    val visibleRange = if (visibleIndices.isEmpty()) 0..0 else visibleIndices.first()..visibleIndices.last()
    val centreIndex = if (visibleIndices.isEmpty()) 0 else visibleIndices[visibleIndices.size / 2]

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1018))
    ) {
        itemsIndexed(Characters.all, key = { _, c -> c.id }) { index, character ->
            val level = coordinator.classify(index, centreIndex, visibleRange)
            HeroPostCard(
                character = character,
                playbackLevel = level,
                governor = governor,
                settings = settings,
                onOpenWorld = { onOpenWorld(character.id) },
                onOpenLab = { onOpenLab(character.id) }
            )
        }
    }
}
