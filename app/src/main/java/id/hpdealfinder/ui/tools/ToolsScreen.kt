package id.hpdealfinder.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.rememberTapHaptic

enum class ToolTab(val label: String, val title: String) {
    DEAL("Hitung", "Hitung diskon"), WHEEL("Roda", "Makan apa hari ini?"), SCRATCH("Gosok", "Gosok kejutan"), PIXEL("Pixel", "Gambar pixel");

    internal val icon: ImageVector
        get() = when (this) {
            DEAL -> ToolIcons.Percent
            WHEEL -> ToolIcons.Wheel
            SCRATCH -> ToolIcons.Scratch
            PIXEL -> ToolIcons.Pencil
        }
}

/** Alat bantu berburu promo: hitung diskon, roda "makan apa", kartu gosok berisi promo acak, dan editor pixel. */
@Composable
fun ToolsScreen(
    promos: List<PromoItem>,
    onClose: () -> Unit,
    /** Promo yang dibuka beserta promo lain yang boleh digeser di layar baca. */
    onOpenPromo: (PromoItem, List<PromoItem>) -> Unit,
    onFindFood: (String) -> Unit,
    modifier: Modifier = Modifier,
    startTab: ToolTab = ToolTab.DEAL
) {
    var tab by rememberSaveable { mutableStateOf(startTab) }
    val pages = rememberSaveableStateHolder()
    BackHandler(onBack = onClose)
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            // Sentuhan di area kosong tidak boleh menembus ke feed di belakang.
            .pointerInput(Unit) {}
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("tools_screen")
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("btn_tools_close")) {
                    Icon(MhIcons.ArrowBack, contentDescription = "Tutup alat", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(tab.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, modifier = Modifier.semantics { heading() })
            }
            ToolTabs(tab, { tab = it }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            AnimatedContent(
                tab,
                transitionSpec = {
                    val side = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 420f)) { it / 5 * side } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(160)) { -it / 8 * side } + fadeOut(tween(120)))
                },
                label = "tool", modifier = Modifier.weight(1f)
            ) { shown ->
                pages.SaveableStateProvider(shown.name) {
                    val page = Modifier.fillMaxSize().testTag("tools_page").verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp)
                    when (shown) {
                        ToolTab.DEAL -> DealCalculator(page)
                        ToolTab.WHEEL -> FoodWheelPage(promos, onOpenPromo, onFindFood, page)
                        ToolTab.SCRATCH -> ScratchPage(promos, onOpenPromo, page)
                        // Tanpa verticalScroll: seluruh sentuhan milik kanvas gambar.
                        ToolTab.PIXEL -> PixelEditorPage(Modifier.fillMaxSize().testTag("tools_page"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTabs(selected: ToolTab, onSelect: (ToolTab) -> Unit, modifier: Modifier = Modifier) {
    val haptic = rememberTapHaptic()
    val at = animateFloatAsState(selected.ordinal.toFloat(), spring(dampingRatio = 0.72f, stiffness = 420f), label = "tab")
    val pill = MaterialTheme.colorScheme.onBackground
    val n = ToolTab.entries.size
    Row(
        modifier
            .fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp)).background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val pad = 5.dp.toPx()
                val w = (size.width - pad * 2) / n
                drawRoundRect(pill, Offset(pad + w * at.value, pad), Size(w, size.height - pad * 2), CornerRadius(size.height / 2))
            }
            .padding(5.dp)
    ) {
        ToolTab.entries.forEach { t ->
            val on = t == selected
            val color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                    .selectable(on, role = Role.Tab) { haptic(); onSelect(t) }.testTag("tool_tab_${t.name}")
            ) {
                Icon(t.icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Text(t.label, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
            }
        }
    }
}
