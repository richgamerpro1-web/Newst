package id.newst.ui.components.desktop.scene

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.desktop.ActSheet
import id.newst.ui.components.desktop.DesktopHeroLooks
import id.newst.ui.components.desktop.HeroActSheets
import id.newst.ui.components.desktop.HeroMoveSheets
import id.newst.ui.components.desktop.buzzOf
import id.newst.ui.components.desktop.drawCel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.max

/**
 * Tempat adegan jurus tampil: dipasang paling atas, seukuran layar. Selama terpasang, ketukan pada hero
 * membuka adegannya di sini ([HeroStageController.openScene]); tanpa ini hero beraksi di panggung seperti biasa.
 */
@Composable
fun HeroSceneHost(controller: HeroStageController, modifier: Modifier = Modifier) {
    DisposableEffect(controller) {
        controller.hasSceneHost = true
        onDispose {
            controller.hasSceneHost = false
            controller.scene = null
        }
    }
    val request = controller.scene ?: return
    key(request) {
        val close = { if (controller.scene === request) controller.scene = null }
        HeroScene(
            heroId = request.heroId,
            at = request.at,
            onFinished = close,
            onTapAgain = {
                close()
                request.onTapAgain()
            },
            modifier = modifier,
        )
    }
}

/**
 * Adegan jurus satu hero, layar penuh: lingkaran membuka dari badan hero yang ditap di [at], ia mengeluarkan jurusnya
 * sementara langit ikut bereaksi, lalu lingkarannya menutup kembali ke tempatnya. Tap atau tombol kembali menutupnya.
 */
@Composable
private fun HeroScene(heroId: Int, at: Offset, onFinished: () -> Unit, onTapAgain: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    val view = LocalView.current
    val finish by rememberUpdatedState(onFinished)
    var screen by remember { mutableStateOf(IntSize.Zero) }
    var stage by remember { mutableStateOf<HeroSceneStage?>(null) }
    // Hanya dibaca saat menggambar, jadi adegan tidak memicu recomposition tiap gambar.
    var elapsed by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(screen) {
        if (screen == IntSize.Zero) return@LaunchedEffect
        stage = null
        try {
            val ready = HeroSceneStage.load(context, heroId, screen)
            ready.paintNow(0)
            // Sesudah pekerjaan latar, coroutine ini belum tentu lanjut di main thread; perubahan layar harus dari sana supaya tidak terlewat.
            withContext(Dispatchers.Main.immediate) { stage = ready }
            // Lingkup sendiri, supaya kegagalan melukis tertangkap di bawah dan tidak menjatuhkan aplikasi.
            coroutineScope {
                val painter = launch { ready.paintLoop() }
                val start = withFrameMillis { it }
                var last = -1
                do {
                    elapsed = (withFrameMillis { it } - start).toFloat()
                    val tick = ready.tickAt(elapsed)
                    if (tick == last) continue
                    ready.ask(tick)
                    ready.script.hits.lastOrNull { it.tick in last + 1..tick }?.let { view.performHapticFeedback(buzzOf(it.power - 1)) }
                    last = tick
                } while (elapsed < ready.script.durationMs)
                painter.cancel()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Gambar gagal dibuka atau memori penuh: adegan dilewati, aplikasi tetap jalan.
            Log.w("HeroScene", "Adegan hero $heroId dilewati", e)
        }
        withContext(Dispatchers.Main.immediate) { finish() }
    }
    BackHandler { finish() }

    val iris = remember { Path() }
    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { screen = it }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Tutup") { if (elapsed < OPEN_MS) onTapAgain() else finish() }
            .semantics { contentDescription = "Adegan jurus ${DesktopHeroLooks.of(heroId).name}" }
            .testTag("hero_scene")
            .drawWithContent {
                val now = stage ?: return@drawWithContent
                val far = hypot(max(at.x, size.width - at.x), max(at.y, size.height - at.y))
                val open = irisOf(elapsed, now.script.durationMs)
                if (open >= 1f) return@drawWithContent drawContent()
                iris.rewind()
                iris.addOval(Rect(at, far * open))
                clipPath(iris) { this@drawWithContent.drawContent() }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val now = stage ?: return@Canvas
            val layout = now.layout
            val script = now.script
            val u = layout.scale
            val tick = now.tickAt(elapsed)
            val left = (script.shakeX(tick) - HeroSceneLayout.MARGIN) * u
            val top = (script.shakeY(tick) - HeroSceneLayout.MARGIN) * u
            drawImage(
                image = now.picture,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(layout.width * u, layout.height * u),
                filterQuality = FilterQuality.None,
            )
            drawCel(now.sheetAt(tick), script.cellAt(tick), left + layout.footX * u, top + layout.footY * u, u)
        }
        Text(
            text = "Ketuk untuk menutup",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
                .graphicsLayer { alpha = 0.7f * smooth(elapsed, 300f, 600f) * (1f - smooth(elapsed, 2_200f, 2_700f)) }
                .clearAndSetSemantics { }
        )
    }
}

private const val OPEN_MS = 420f
private const val CLOSE_MS = 360f

/** Bukaan lingkaran (0..1) pada [ms] dari adegan sepanjang [total]. */
internal fun irisOf(ms: Float, total: Float): Float =
    if (ms < OPEN_MS) (ms / OPEN_MS).let { it * it } else (1f - smooth(ms, total - CLOSE_MS, total))

/** Semua yang dibutuhkan satu adegan: jalannya, gambarnya, dan pelukis langit yang bekerja di latar. */
internal class HeroSceneStage private constructor(
    val script: HeroSceneScript,
    val layout: HeroSceneLayout,
    private val sky: HeroSceneSky,
    private val idle: ActSheet,
    private val acts: Map<String, ActSheet>,
) {
    // Bergiliran: yang sedang ditampilkan tidak pernah ditulisi.
    private val pictures = Array(3) { Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888) }
    private val images = pictures.map { it.asImageBitmap() }
    private val pixels = IntArray(layout.width * layout.height)
    private val state = SkyState()
    private val wanted = Channel<Int>(Channel.CONFLATED)
    private var next = 0
    private val lamps = lampsOf()

    /** Lukisan langit terbaru. Pada HP yang lambat langitnya melompati gambar, heronya tetap 30 per detik. */
    var picture: ImageBitmap by mutableStateOf(images[0])
        private set

    fun tickAt(ms: Float): Int = (ms / HeroSceneScript.TICK_MS + 0.001f).toInt().coerceIn(0, script.ticks - 1)

    fun sheetAt(tick: Int): ActSheet = script.actAt(tick)?.let { acts.getValue(it.sheet) } ?: idle

    fun ask(tick: Int) {
        wanted.trySend(tick)
    }

    suspend fun paintLoop() {
        for (tick in wanted) paintNow(tick)
    }

    suspend fun paintNow(tick: Int) = withContext(Dispatchers.Default) {
        sky.stateAt(tick.toFloat(), lamps[tick * 2], lamps[tick * 2 + 1], state)
        val rows = layout.height
        coroutineScope {
            for (k in 0 until WORKERS) launch { sky.paint(state, pixels, rows * k / WORKERS, rows * (k + 1) / WORKERS) }
        }
        sky.finish(state, pixels)
        next = (next + 1) % pictures.size
        pictures[next].setPixels(pixels, 0, layout.width, 0, 0, layout.width, layout.height)
        picture = images[next]
    }

    /** Letak (x dari titik pijak) dan terang cahaya di lantai tiap tick, dari piksel pijar di gambar hero. */
    private fun lampsOf(): FloatArray {
        val known = HashMap<Pair<ActSheet, Int>, FloatArray>()
        fun bright(tick: Int): FloatArray {
            val sheet = sheetAt(tick)
            val cell = script.cellAt(tick)
            return known.getOrPut(sheet to cell) {
                val c = sheet.cells
                val w = c.width(cell)
                val h = c.height(cell)
                val at = IntArray(w * h)
                sheet.image.asAndroidBitmap().getPixels(at, 0, w, c.x(cell), c.y(cell), w, h)
                var count = 0
                var sum = 0f
                for (i in at.indices) {
                    val p = at[i]
                    if (p ushr 24 > 200 && maxOf(p.red, p.green, p.blue) > 235 && p.red + p.green + p.blue > 430) {
                        count++
                        sum += i % w + c.left(cell)
                    }
                }
                floatArrayOf(if (count > 0) sum / count else 0f, count.toFloat())
            }
        }
        val calm = bright(0)[1]
        val raw = Array(script.ticks) { bright(it) }
        return FloatArray(script.ticks * 2) { i ->
            val t = i / 2
            var sum = 0f
            for (k in -2..2) {
                val v = raw[(t + k).coerceIn(0, raw.size - 1)]
                sum += SOFTEN[k + 2] * (if (i % 2 == 0) v[0] else max(0f, v[1] - calm) / 420f)
            }
            if (i % 2 == 0) sum else sum.coerceAtMost(1.15f)
        }
    }

    companion object {
        private val WORKERS = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
        private val SOFTEN = floatArrayOf(0.12f, 0.2f, 0.36f, 0.2f, 0.12f)

        suspend fun load(context: Context, heroId: Int, screen: IntSize): HeroSceneStage = coroutineScope {
            val script = HeroSceneScript(heroId)
            val idle = HeroMoveSheets.load(context, heroId)
            val acts = script.acts.associate { act -> act.sheet to checkNotNull(HeroActSheets.load(context, act)) { act.sheet } }
            withContext(Dispatchers.Default) {
                val layout = HeroSceneLayout(screen.width, screen.height)
                HeroSceneStage(script, layout, HeroSceneSky(script, layout), idle, acts)
            }
        }
    }
}
