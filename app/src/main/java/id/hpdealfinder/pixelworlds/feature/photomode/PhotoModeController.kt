package id.hpdealfinder.pixelworlds.feature.photomode

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer
import java.io.File

class PhotoModeController {
    /**
     * Captures the current rendered pixel stage into the logical buffer without filters
     * and writes a nearest-neighbour scaled PNG copy to app internal storage.
     */
    fun captureLogicalBuffer(
        context: Context,
        characterId: String,
        scaleFactor: Int = 4,
        renderLogical: (Canvas) -> Unit
    ): Result<File> = runCatching {
        val logical = Bitmap.createBitmap(
            PixelCanvasRenderer.LOGICAL_W,
            PixelCanvasRenderer.LOGICAL_H,
            Bitmap.Config.ARGB_8888
        )
        renderLogical(Canvas(logical))
        val safeScale = scaleFactor.coerceIn(1, 6)
        val outW = PixelCanvasRenderer.LOGICAL_W * safeScale
        val outH = PixelCanvasRenderer.LOGICAL_H * safeScale
        val scaled = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            isDither = false
        }
        Canvas(scaled).drawBitmap(
            logical,
            android.graphics.Rect(0, 0, logical.width, logical.height),
            android.graphics.Rect(0, 0, outW, outH),
            paint
        )
        val folder = File(context.filesDir, "photo_mode").apply { mkdirs() }
        val out = File(folder, "pixel_world_${characterId}_${System.currentTimeMillis()}.png")
        out.outputStream().use { stream ->
            scaled.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        logical.recycle()
        scaled.recycle()
        out
    }
}
