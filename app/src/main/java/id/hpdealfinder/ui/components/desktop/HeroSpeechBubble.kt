package id.hpdealfinder.ui.components.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.glasmio.GlasmioTheme

/**
 * Balon ucapan bersudut pixel di atas hero yang sedang bicara ([speech]). Balonnya selalu utuh di dalam layar; ekornya
 * tetap menunjuk ke hero walau ia ada di tepi. Lapisan ini tidak menangkap sentuhan, jadi feed di bawahnya tetap jalan.
 */
@Composable
internal fun HeroSpeechBubble(speech: HeroSpeech?, modifier: Modifier = Modifier) {
    // Letak dan kalimat terakhir disimpan supaya balonnya tidak berubah saat memudar.
    val last = remember { arrayOfNulls<HeroSpeech>(1) }
    if (speech != null) last[0] = speech
    val at = last[0] ?: return
    val fill = GlasmioTheme.colors.elevatedBackground
    val ink = GlasmioTheme.colors.content
    AnimatedVisibility(
        visible = speech != null,
        enter = fadeIn(tween(140)) + scaleIn(tween(180), initialScale = 0.96f),
        exit = fadeOut(tween(220)),
        modifier = modifier.fillMaxSize(),
    ) {
        Layout(
            content = {
                Box(
                    Modifier
                        .background(fill, PixelCorners)
                        .border(BORDER, ink, PixelCorners)
                        .testTag("hero_speech")
                ) {
                    Text(
                        text = at.text,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 176.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                // Ekor bertangga; baris atasnya menutup garis tepi balon supaya keduanya menyatu.
                Canvas(Modifier.size(TAIL_W, TAIL_H)) {
                    val p = BORDER.toPx()
                    for (row in 0 until TAIL_ROWS) {
                        val inset = row * p
                        val wide = size.width - inset * 2f
                        drawRect(ink, Offset(inset, row * p), Size(wide, p))
                        if (wide > p * 2f) drawRect(fill, Offset(inset + p, row * p), Size(wide - p * 2f, p))
                    }
                }
            }
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val bubble = measurables[0].measure(loose)
            val tail = measurables[1].measure(loose)
            val margin = 10.dp.roundToPx()
            val border = BORDER.roundToPx()
            layout(constraints.maxWidth, constraints.maxHeight) {
                val x = (at.x - bubble.width / 2)
                    .coerceIn(margin, (constraints.maxWidth - margin - bubble.width).coerceAtLeast(margin))
                val y = (at.y - HERO_TOP.roundToPx() - tail.height - bubble.height + border).coerceAtLeast(margin)
                bubble.place(x, y)
                val inner = CORNER.roundToPx() * 2
                val tailX = (at.x - tail.width / 2).coerceIn(x + inner, (x + bubble.width - inner - tail.width).coerceAtLeast(x + inner))
                tail.place(tailX, y + bubble.height - border)
            }
        }
    }
}

private val BORDER = 2.dp
private val CORNER = 2.dp
private const val TAIL_ROWS = 4
private val TAIL_W = 14.dp
private val TAIL_H = 8.dp

/** Jarak dari pusat badan hero ke atas kepalanya, atau ke atas lingkaran sihirnya. */
private val HERO_TOP = 27.dp

/** Persegi dengan dua anak tangga di tiap sudut. */
private object PixelCorners : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { CORNER.toPx() }
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(2 * s, 0f)
            for ((x, y) in listOf(
                w - 2 * s to 0f, w - 2 * s to s, w - s to s, w - s to 2 * s, w to 2 * s,
                w to h - 2 * s, w - s to h - 2 * s, w - s to h - s, w - 2 * s to h - s, w - 2 * s to h,
                2 * s to h, 2 * s to h - s, s to h - s, s to h - 2 * s, 0f to h - 2 * s,
                0f to 2 * s, s to 2 * s, s to s, 2 * s to s,
            )) lineTo(x, y)
            close()
        }
        return if (w < 4 * s || h < 4 * s) Outline.Rectangle(Rect(0f, 0f, w, h)) else Outline.Generic(path)
    }
}
