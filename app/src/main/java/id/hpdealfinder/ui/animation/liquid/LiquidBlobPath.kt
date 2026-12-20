package id.hpdealfinder.ui.animation.liquid

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Geometri gelombang cair untuk satu progres. Semua koordinat untuk arah NEXT (gelombang dari tepi kanan);
 * arah PREVIOUS dicerminkan saat path dibuat.
 *
 * @property edgeX tepi kiri "lempengan" yang sudah menutup layar.
 * @property bulgeX ujung tonjolan Bézier yang mengikuti jari.
 * @property centerY titik tengah tonjolan (mengikuti jari, lalu ke tengah saat hampir selesai).
 * @property vertRadius setengah tinggi tonjolan.
 */
data class LiquidWave(val edgeX: Float, val bulgeX: Float, val centerY: Float, val vertRadius: Float)

fun liquidWaveGeometry(progress: Float, width: Float, height: Float, touchY: Float, minBulgePx: Float): LiquidWave {
    val p = progress.coerceIn(0f, 1f)
    val side = width * p.pow(2.1f)
    val edgeX = width - side
    val horR = (width * 0.45f * sin(PI.toFloat() * p) + minBulgePx * (1f - p)).coerceAtLeast(0f)
    val vertR = height * (0.14f + 0.95f * p)
    val cy = touchY.coerceIn(0f, height) * (1f - p) + (height / 2f) * p
    return LiquidWave(edgeX = edgeX, bulgeX = (edgeX - horR).coerceAtLeast(-width), centerY = cy, vertRadius = vertR)
}

fun liquidPath(progress: Float, size: Size, touchY: Float, direction: SwipeDirection, minBulgePx: Float): Path {
    val w = size.width
    val h = size.height
    val g = liquidWaveGeometry(progress, w, h, touchY, minBulgePx)
    val mirror = direction == SwipeDirection.PREVIOUS
    fun x(v: Float) = if (mirror) w - v else v
    return Path().apply {
        moveTo(x(w), 0f)
        lineTo(x(g.edgeX), 0f)
        lineTo(x(g.edgeX), g.centerY - g.vertRadius)
        cubicTo(
            x(g.edgeX), g.centerY - g.vertRadius * 0.5f,
            x(g.bulgeX), g.centerY - g.vertRadius * 0.35f,
            x(g.bulgeX), g.centerY
        )
        cubicTo(
            x(g.bulgeX), g.centerY + g.vertRadius * 0.35f,
            x(g.edgeX), g.centerY + g.vertRadius * 0.5f,
            x(g.edgeX), g.centerY + g.vertRadius
        )
        lineTo(x(g.edgeX), h)
        lineTo(x(w), h)
        close()
    }
}

/** Shape untuk memotong halaman tujuan sesuai gelombang. */
class LiquidShape(
    private val progress: Float,
    private val touchY: Float,
    private val direction: SwipeDirection,
    private val minBulgePx: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(liquidPath(progress, size, touchY, direction, minBulgePx))
}
