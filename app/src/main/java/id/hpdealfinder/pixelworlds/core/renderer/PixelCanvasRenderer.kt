package id.hpdealfinder.pixelworlds.core.renderer

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PixelCanvasRenderer {
    const val LOGICAL_W = 320
    const val LOGICAL_H = 180

    data class Viewport(val scale: Float, val originX: Float, val originY: Float)

    private val sharedPaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false // nearest-neighbour, never bilinear
        isDither = false
    }
    private val srcRect = Rect()
    private val dstRect = Rect()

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

    fun DrawScope.drawSpriteFrame(
        sheet: Bitmap,
        frameIndex: Int,
        columns: Int,
        rowOffset: Int = 0,
        frameW: Int,
        frameH: Int,
        destXLogical: Int,
        destYLogical: Int,
        scale: Float
    ) {
        val safeCols = columns.coerceAtLeast(1)
        val col = frameIndex % safeCols
        val row = rowOffset + (frameIndex / safeCols)
        srcRect.set(
            col * frameW,
            row * frameH,
            col * frameW + frameW,
            row * frameH + frameH
        )
        val dstW = (frameW * scale).roundToInt()
        val dstH = (frameH * scale).roundToInt()
        val dstX = (destXLogical * scale).roundToInt()
        val dstY = (destYLogical * scale).roundToInt()
        dstRect.set(dstX, dstY, dstX + dstW, dstY + dstH)
        drawContext.canvas.nativeCanvas.drawBitmap(sheet, srcRect, dstRect, sharedPaint)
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
