package id.newst.ui.components.desktop

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import id.newst.ui.discover.PixelFx
import id.newst.ui.discover.PixelFxId

/** Efek [id] di samping hero yang berpijak di ([x], [y]) px panggung; [flip] = ia menghadap kiri. [turn] membedakan pemutarannya. */
internal data class StageFx(val id: String, val x: Int, val y: Int, val flip: Boolean, val turn: Int) {
    /** Ukuran satu gambarnya, dan titik di dalamnya yang ditempati telapak kaki hero (px sprite). */
    class Place(val width: Int, val height: Int, val footX: Int, val footY: Int)

    companion object {
        val PLACES: Map<String, Place> = mapOf(
            PixelFxId.BEAM to Place(264, 100, 14, 82),
            PixelFxId.LIGHTNING to Place(248, 104, 26, 86),
            PixelFxId.DISINTEGRATE to Place(176, 100, 14, 85),
            PixelFxId.SHIELD to Place(148, 104, 24, 89),
            PixelFxId.PORTAL to Place(152, 116, 26, 107),
        )
    }
}

/** Memutar satu efek sekali jalan pada skala piksel panggung ([unit] px layar per px sprite). Tidak menangkap sentuhan. */
@Composable
internal fun BoxScope.StageFxLayer(fx: StageFx?, unit: Int, onFinished: (turn: Int) -> Unit) {
    val at = fx ?: return
    val place = StageFx.PLACES[at.id] ?: return
    val density = LocalDensity.current
    PixelFx(
        id = at.id,
        playKey = at.turn,
        once = true,
        onFinished = { onFinished(at.turn) },
        modifier = Modifier
            .absoluteOffset {
                val left = if (at.flip) at.x - (place.width - place.footX) * unit else at.x - place.footX * unit
                IntOffset(left, at.y - place.footY * unit)
            }
            .graphicsLayer { scaleX = if (at.flip) -1f else 1f }
            .size(with(density) { (place.width * unit).toDp() }, with(density) { (place.height * unit).toDp() })
            .clearAndSetSemantics { testTag = "stage_fx_${at.id}" }
    )
}
