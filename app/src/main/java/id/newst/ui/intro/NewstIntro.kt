package id.newst.ui.intro

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.newst.ui.motion.rememberReduceMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val WORDMARK = "MallHunt AI"
private val NIGHT = Color(0xFF0E0C1E)

/**
 * Intro pembuka ±3,9 detik: 14 gerbang emas terbuka, tiap hero keluar dari gerbangnya, nama aplikasi jatuh
 * huruf demi huruf, lalu lingkaran membesar menyingkap aplikasi. Ketuk untuk melewati.
 * Jika "kurangi gerak" aktif, hanya pose akhirnya yang muncul sebentar lalu memudar.
 * Aplikasi di bawahnya sudah dimuat sejak awal, jadi intro tidak menambah waktu tunggu data.
 */
@Composable
fun NewstIntro(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val finish by rememberUpdatedState(onFinished)
    val context = LocalContext.current.applicationContext
    val sheets = remember(context) { IntroSheets(context) }
    var elapsed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(reduceMotion) {
        try {
            // Waktu baru berjalan sesudah gambar pertama siap, jadi awal intro tidak pernah terpotong.
            sheets.loadStage()
            sheets.load(if (reduceMotion) IntroMath.SHEETS - 1 else 0)
            if (!reduceMotion) sheets.load(1)
            val start = withFrameMillis { it }
            var current = 0
            while (!IntroMath.isFinished(elapsed, reduceMotion)) {
                elapsed = withFrameMillis { it } - start
                val sheet = IntroMath.sheetOf(IntroMath.frameAt(elapsed))
                if (!reduceMotion && sheet != current) {
                    current = sheet
                    launch {
                        // Gagal (misalnya memori penuh): gambar terakhir ditahan, aplikasi tetap jalan.
                        runCatching {
                            sheets.load(sheet)
                            sheets.dropBefore(sheet)
                            sheets.load(sheet + 1)
                        }.onFailure { if (it is CancellationException) throw it else Log.w("NewstIntro", "Sheet $sheet gagal", it) }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("NewstIntro", "Intro dilewati", e)      // gambar gagal dibuka: langsung ke aplikasi
        }
        finish()
    }
    IntroScene(
        elapsed = { elapsed },
        sheets = sheets,
        reduceMotion = reduceMotion,
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = "Lewati"
        ) { finish() }
    )
}

/** Satu bingkai intro. [elapsed] hanya dibaca saat menggambar, jadi intro tidak memicu recomposition tiap gambar. */
@Composable
internal fun IntroScene(elapsed: () -> Long, sheets: IntroSheets, reduceMotion: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = if (reduceMotion) 1f - IntroMath.window(elapsed(), 250, IntroMath.REDUCED_MOTION_MS) else 1f
            }
            .drawWithContent {
                drawContent()
                if (!reduceMotion) {
                    // Lubang lingkaran yang membesar: aplikasi di bawah tersingkap.
                    val r = IntroMath.revealRadius(elapsed(), size.width, size.height)
                    if (r > 0f) drawCircle(Color.Black, radius = r, center = center, blendMode = BlendMode.Clear)
                }
            }
            .background(NIGHT)
            .testTag("newst_intro")
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val now = if (reduceMotion) IntroMath.TOTAL_MS else elapsed()
            val place = IntroMath.place(size.width, size.height)
            sheets.night?.let { drawStage(it, place, 1f) }
            sheets.dawn?.let { drawStage(it, place, IntroMath.dawn(now)) }
            sheets.ready(IntroMath.frameAt(now))?.let { (sheet, frame) ->
                drawImage(
                    image = sheet,
                    srcOffset = IntOffset(IntroMath.cellX(frame), IntroMath.cellY(frame)),
                    srcSize = IntSize(IntroMath.CELL_W, IntroMath.CELL_H),
                    dstOffset = IntOffset(place.left, place.top),
                    dstSize = IntSize(place.cellWidth, place.cellHeight),
                    filterQuality = FilterQuality.None      // piksel tetap tajam
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
                .clearAndSetSemantics { contentDescription = WORDMARK }
        ) {
            Row {
                WORDMARK.forEachIndexed { i, ch ->
                    Text(
                        text = ch.toString(),
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.graphicsLayer {
                            val p = if (reduceMotion) 1f else IntroMath.letterProgress(i, WORDMARK.length, elapsed())
                            alpha = p
                            translationY = (1f - p) * -28.dp.toPx()
                            rotationX = (1f - p) * 70f
                        }
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Radar promo · AI cloud gratis saja",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.graphicsLayer { alpha = if (reduceMotion) 1f else IntroMath.subtitleAlpha(elapsed()) }
            )
        }
    }
}

private fun DrawScope.drawStage(image: ImageBitmap, place: IntroMath.Placement, alpha: Float) {
    if (alpha <= 0f) return
    drawImage(
        image = image,
        dstOffset = IntOffset(place.stageLeft, place.top),
        dstSize = IntSize(place.stageWidth, place.stageHeight),
        alpha = alpha,
        filterQuality = FilterQuality.None
    )
}
