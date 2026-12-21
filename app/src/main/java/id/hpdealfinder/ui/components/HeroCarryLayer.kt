package id.hpdealfinder.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import id.hpdealfinder.R
import id.hpdealfinder.ui.swipe.HeroReactionMath
import id.hpdealfinder.ui.swipe.HeroSwipeAssets
import id.hpdealfinder.ui.swipe.rememberLoopClockMs
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val BiteCyan = Color(0xFF9DFFFA)

/**
 * Lapisan layar penuh (tanpa menangkap sentuhan) untuk hero yang dibawa keluar panggung:
 * Black Widow mengikuti jari dengan bidikan pixel, dan denyut Widow's Bite di kartu yang dipindai.
 * Tidak menggambar apa pun selama tidak ada yang dibawa / dipindai.
 */
@Composable
fun HeroCarryLayer(controller: HeroStageController, modifier: Modifier = Modifier) {
    val carry = controller.carry
    val scan = controller.scan
    if (carry == null && scan == null) return
    if (scan != null) {
        LaunchedEffect(scan) {
            delay(HeroStageMath.SCAN_PULSE_MS)
            if (controller.scan == scan) controller.scan = null
        }
    }
    val spec = HeroSwipeAssets.IDLE_BLACK_WIDOW
    val image: ImageBitmap = ImageBitmap.imageResource(R.drawable.hero_idle_black_widow)
    val clockMs = rememberLoopClockMs()
    var layerRoot by remember { mutableStateOf(Offset.Zero) }
    Canvas(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { layerRoot = it.positionInRoot() }
    ) {
        val k = (size.width / 360f).roundToInt().coerceIn(2, 6)
        val b = k.toFloat()
        if (carry != null) {
            val p = carry - layerRoot
            val frame = HeroReactionMath.loopFrame(clockMs, 110, spec.frameCount)
            val dw = spec.frameWidth * k
            val dh = spec.frameHeight * k
            drawImage(
                image = image,
                srcOffset = IntOffset(frame * spec.frameWidth, 0),
                srcSize = IntSize(spec.frameWidth, spec.frameHeight),
                dstOffset = IntOffset((p.x - dw / 2f).roundToInt(), (p.y - dh * 0.95f).roundToInt()),
                dstSize = IntSize(dw, dh),
                filterQuality = FilterQuality.None
            )
            // Bidikan pixel di ujung jari.
            for (d in 3..6) {
                drawRect(BiteCyan, Offset(p.x + d * b, p.y), Size(b, b))
                drawRect(BiteCyan, Offset(p.x - (d + 1) * b, p.y), Size(b, b))
                drawRect(BiteCyan, Offset(p.x, p.y + d * b), Size(b, b))
                drawRect(BiteCyan, Offset(p.x, p.y - (d + 1) * b), Size(b, b))
            }
        }
        if (scan != null) {
            val age = (SystemClock.uptimeMillis() - scan.startedAtMs).coerceAtLeast(0L)
            val u = (age.toFloat() / HeroStageMath.SCAN_PULSE_MS).coerceIn(0f, 1f)
            val topLeft = scan.rect.topLeft - layerRoot
            for (ring in 0..1) {
                val grow = (u * 6f + ring * 3f) * b
                val alpha = (1f - u) * (if (ring == 0) 0.95f else 0.5f)
                drawRect(
                    color = BiteCyan.copy(alpha = alpha),
                    topLeft = topLeft - Offset(grow, grow),
                    size = Size(scan.rect.width + 2 * grow, scan.rect.height + 2 * grow),
                    style = Stroke(width = b)
                )
            }
        }
    }
}
