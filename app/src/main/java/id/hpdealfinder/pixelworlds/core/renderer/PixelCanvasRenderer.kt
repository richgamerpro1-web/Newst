package id.hpdealfinder.pixelworlds.core.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.model.SpriteFrame
import id.hpdealfinder.pixelworlds.core.model.SpriteSource
import id.hpdealfinder.ui.components.desktop.ActSheet
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PixelCanvasRenderer {
    const val LOGICAL_W = 320
    const val LOGICAL_H = 180

    data class Viewport(val scale: Float, val originX: Float, val originY: Float)

    private val sharedPaint = Paint().apply {
        isAntiAlias = false
        filterQuality = FilterQuality.None // nearest-neighbour, never bilinear
    }

    fun viewportFor(canvasWidth: Float, canvasHeight: Float): Viewport {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return Viewport(1f, 0f, 0f)
        val raw = min(canvasWidth / LOGICAL_W, canvasHeight / LOGICAL_H)
        val scale = if (raw >= 1f) raw.toInt().toFloat() else max(0.5f, raw)
        val usedW = LOGICAL_W * scale
        val usedH = LOGICAL_H * scale
        val ox = ((canvasWidth - usedW) / 2f).roundToInt().toFloat()
        val oy = ((canvasHeight - usedH) / 2f).roundToInt().toFloat()
        return Viewport(scale, ox, oy)
    }

    fun toLogical(screenPos: Offset, viewport: Viewport): Offset = Offset(
        x = (screenPos.x - viewport.originX) / viewport.scale,
        y = (screenPos.y - viewport.originY) / viewport.scale
    )

    /**
     * Gambar [frame] dengan titik pijak di ([footX], [footY]) px logis, diperbesar tanpa penghalusan.
     * Selama sheet aksinya belum siap, yang tampak pose diamnya: gambar yang juga mengawali aksi itu.
     */
    fun Canvas.drawHero(
        character: CharacterDefinition,
        frame: SpriteFrame,
        sheets: Map<SpriteSource, ActSheet>,
        footX: Int,
        footY: Int,
        scale: Float,
        facingLeft: Boolean = false
    ) {
        val shown = if (frame.sheet in sheets) frame else character.poster
        val sheet = sheets[shown.sheet] ?: return
        val cells = sheet.cells
        val k = shown.cell
        save()
        translate((footX * scale).roundToInt().toFloat(), (footY * scale).roundToInt().toFloat())
        if (facingLeft) scale(-1f, 1f)
        drawImageRect(
            image = sheet.image,
            srcOffset = IntOffset(cells.x(k), cells.y(k)),
            srcSize = IntSize(cells.width(k), cells.height(k)),
            dstOffset = IntOffset(
                ((cells.left(k) + shown.dx) * scale).roundToInt(),
                ((cells.top(k) + shown.dy) * scale).roundToInt()
            ),
            dstSize = IntSize((cells.width(k) * scale).roundToInt(), (cells.height(k) * scale).roundToInt()),
            paint = sharedPaint
        )
        restore()
    }

    fun DrawScope.integerScale(): Float = viewportFor(size.width, size.height).scale
}

@Composable
fun PixelStage(
    modifier: Modifier = Modifier,
    onViewport: (PixelCanvasRenderer.Viewport) -> Unit = {},
    draw: DrawScope.(scale: Float) -> Unit
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val vp = PixelCanvasRenderer.viewportFor(size.width, size.height)
        onViewport(vp)
        val logicalPxW = PixelCanvasRenderer.LOGICAL_W * vp.scale
        val logicalPxH = PixelCanvasRenderer.LOGICAL_H * vp.scale
        clipRect(
            left = vp.originX,
            top = vp.originY,
            right = vp.originX + logicalPxW,
            bottom = vp.originY + logicalPxH
        ) {
            translate(left = vp.originX, top = vp.originY) {
                draw(vp.scale)
            }
        }
    }
}
