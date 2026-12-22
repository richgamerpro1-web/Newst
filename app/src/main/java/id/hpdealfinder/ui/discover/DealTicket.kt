package id.hpdealfinder.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.motion.tabularNumbers

/** Bentuk kupon: sudut membulat + dua lubang sobek di garis pemisah, [stubWidth] dari sisi kanan. */
class TicketShape(
    private val corner: Dp = 18.dp,
    private val notch: Dp = 8.dp,
    private val stubWidth: Dp? = null
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        with(density) {
            val r = CornerRadius(corner.toPx())
            val body = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
            val stub = stubWidth?.toPx() ?: return@with Outline.Generic(body)
            val x = if (layoutDirection == LayoutDirection.Ltr) size.width - stub else stub
            val holes = Path().apply {
                addOval(Rect(Offset(x, 0f), notch.toPx()))
                addOval(Rect(Offset(x, size.height), notch.toPx()))
            }
            Outline.Generic(Path().apply { op(body, holes, PathOperation.Difference) })
        }
}

private val STUB_WIDTH = 78.dp

/**
 * Tiket benefit: elemen khas kartu promo. Kiri = apa yang didapat, sobekan kanan = sisa hari.
 * Sobekan hanya muncul bila tanggal berakhir memang diketahui ([deadline] tidak null).
 */
@Composable
fun DealTicket(
    benefit: String,
    style: CategoryStyle,
    modifier: Modifier = Modifier,
    caption: String = "Yang kamu dapat",
    deadline: Pair<String, String>? = null,
    maxLines: Int = 2
) {
    val hasStub = deadline != null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .height(IntrinsicSize.Min)
            .clip(TicketShape(stubWidth = if (hasStub) STUB_WIDTH else null))
            .background(style.brush)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 13.dp, vertical = 11.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.18f))
            ) {
                Icon(style.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1
                )
                Text(
                    text = benefit,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (deadline != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .width(STUB_WIDTH)
                    .fillMaxHeight()
                    .drawBehind {
                        drawLine(
                            color = Color.White.copy(alpha = 0.55f),
                            start = Offset(0f, 13.dp.toPx()),
                            end = Offset(0f, size.height - 13.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                        )
                    }
                    .clearAndSetSemantics { contentDescription = "Batas promo: ${deadline.first} ${deadline.second}" }
            ) {
                Text(
                    text = deadline.first,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold).tabularNumbers(),
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = deadline.second,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1
                )
            }
        }
    }
}
