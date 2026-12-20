package id.hpdealfinder.pixelworlds.placeholder

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import id.hpdealfinder.pixelworlds.core.model.AnimationDefinition
import kotlin.math.sin

/**
 * Honest fallback generator used only if an asset bitmap fails to open.
 * Labelled PROCEDURAL_PLACEHOLDER wherever used.
 */
object PlaceholderSpriteFactory {
    fun generate(definition: AnimationDefinition, paletteHash: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(
            definition.frameWidth * definition.columns,
            definition.frameHeight * definition.rows,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            isDither = false
        }
        repeat(definition.frameCount) { frame ->
            val col = frame % definition.columns
            val row = definition.rowOffset + (frame / definition.columns)
            if (row < definition.rows) {
                drawFrame(
                    canvas = canvas,
                    paint = paint,
                    originX = col * definition.frameWidth,
                    originY = row * definition.frameHeight,
                    width = definition.frameWidth,
                    height = definition.frameHeight,
                    frame = frame,
                    frameCount = definition.frameCount,
                    colour = paletteHash or 0xFF000000.toInt()
                )
            }
        }
        return bitmap
    }

    private fun drawFrame(
        canvas: Canvas,
        paint: Paint,
        originX: Int,
        originY: Int,
        width: Int,
        height: Int,
        frame: Int,
        frameCount: Int,
        colour: Int
    ) {
        val outline = 0xFF101014.toInt()
        val accent = (colour.inv() and 0x00FFFFFF) or 0xFF000000.toInt()
        val hover = (sin(frame.toFloat() / frameCount.coerceAtLeast(1) * Math.PI * 2) * 1.5).toInt()
        val bodyX = originX + width / 4
        val bodyY = originY + height / 3 - hover
        val bodyWidth = width / 2
        val bodyHeight = height / 2
        val head = width / 4
        val headX = originX + width / 2 - head / 2
        val headY = originY + height / 7 - hover

        paint.color = outline
        canvas.drawRect(Rect(bodyX - 1, bodyY - 1, bodyX + bodyWidth + 1, bodyY + bodyHeight + 1), paint)
        paint.color = colour
        canvas.drawRect(Rect(bodyX, bodyY, bodyX + bodyWidth, bodyY + bodyHeight), paint)

        paint.color = outline
        canvas.drawRect(Rect(headX - 1, headY - 1, headX + head + 1, headY + head + 1), paint)
        paint.color = colour
        canvas.drawRect(Rect(headX, headY, headX + head, headY + head), paint)

        paint.color = accent
        canvas.drawRect(Rect(originX + width / 2 - 1, bodyY + 3, originX + width / 2 + 1, bodyY + 5), paint)

        paint.color = outline
        val progress = ((frame + 1f) / frameCount.coerceAtLeast(1) * (width - 4)).toInt()
        canvas.drawRect(Rect(originX + 2, originY + height - 3, originX + 2 + progress, originY + height - 2), paint)
    }
}
