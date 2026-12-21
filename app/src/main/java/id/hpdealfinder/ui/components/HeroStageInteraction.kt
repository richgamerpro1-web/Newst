package id.hpdealfinder.ui.components

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Kejadian di feed yang membuat hero di panggung bereaksi. */
sealed interface HeroStageEvent {
    /** Feed dilempar (fling); hero yang melayang ikut terbang bila cukup cepat. */
    data class FastScroll(val velocityPxPerS: Float) : HeroStageEvent

    /** Promo disimpan: Captain America beraksi. */
    data object PromoSaved : HeroStageEvent

    /** Item baru masuk setelah sinkronisasi: Vision menyorot (≥5 item: Spider-Man ikut). */
    data class NewItems(val count: Int) : HeroStageEvent

    /** Tab feed berganti: penjaga tab itu beraksi. */
    data class TabChanged(val tabName: String) : HeroStageEvent

    /** Sinkronisasi manual dimulai: Thor menyambar. */
    data object SyncStarted : HeroStageEvent
}

/** Posisi kartu feed di layar (koordinat root), supaya hero yang dibawa keluar panggung tahu kartu di bawah jari. */
class FeedCardRegistry {
    private val rects = LinkedHashMap<String, Rect>()

    fun update(id: String, rect: Rect) {
        rects[id] = rect
    }

    fun remove(id: String) {
        rects.remove(id)
    }

    /** Kartu di bawah titik [root] (koordinat root), atau null. */
    fun hit(root: Offset): Pair<String, Rect>? =
        rects.entries.firstOrNull { it.value.contains(root) }?.let { it.key to it.value }
}

/** Denyut Widow's Bite di atas kartu yang sedang dipindai. */
data class HeroScan(val rect: Rect, val startedAtMs: Long)

/**
 * Penghubung feed -> panggung hero. Feed mengirim event lewat [emit]; [scrollConnection] dipasang sebagai
 * nestedScroll di wadah feed sehingga lemparan feed terbaca tanpa mengubah kode list. Tidak menyimpan apa pun.
 * Black Widow bisa dibawa keluar panggung ke kartu feed: [carry] = posisi jari (root) selama dibawa,
 * [scan] = denyut di kartu, [scanRequests] = id kartu yang dipindai (lalu detailnya dibuka).
 */
class HeroStageController {
    private val _events = MutableSharedFlow<HeroStageEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<HeroStageEvent> = _events.asSharedFlow()

    val cards = FeedCardRegistry()

    var carry by mutableStateOf<Offset?>(null)
    var scan by mutableStateOf<HeroScan?>(null)

    private val _scanRequests = MutableSharedFlow<String>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val scanRequests: SharedFlow<String> = _scanRequests.asSharedFlow()

    fun emit(event: HeroStageEvent) {
        _events.tryEmit(event)
    }

    /** Widow dilepas di atas kartu [id]: denyut di [rect], lalu feed membuka detail kartu itu. */
    fun requestScan(id: String, rect: Rect) {
        scan = HeroScan(rect, SystemClock.uptimeMillis())
        _scanRequests.tryEmit(id)
    }

    val scrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override suspend fun onPreFling(available: Velocity): Velocity {
            emit(HeroStageEvent.FastScroll(available.y))
            return Velocity.Zero
        }
    }
}

/** Sentuhan di panggung hero. Posisi dalam px panggung; [bounds] = ukuran panggung. */
interface HeroStageTouchHandler {
    /** Tap singkat. Kembalikan true bila mengenai hero (kartu di bawahnya tidak ikut terbuka). */
    fun tap(position: Offset, bounds: IntSize): Boolean

    /** Tahan lalu geser. Kembalikan true bila hero terangkat (feed tidak ikut tergulir selama dipegang). */
    fun pickUp(position: Offset, bounds: IntSize): Boolean

    fun drag(position: Offset, bounds: IntSize)

    /** Jari dilepas: [velocityPxPerMs] = kecepatan lemparan (px layar / ms). */
    fun release(velocityPxPerMs: Offset, bounds: IntSize)
}

/**
 * Sentuhan panggung yang tetap meneruskan sentuhan ke feed di bawahnya (geser/scroll feed seperti biasa).
 * Hanya tap yang mengenai hero dan hero yang sedang dipegang yang tidak diteruskan.
 */
internal fun Modifier.heroStageTouch(handler: HeroStageTouchHandler): Modifier = this then HeroTouchElement(handler)

private data class HeroTouchElement(val handler: HeroStageTouchHandler) : ModifierNodeElement<HeroTouchNode>() {
    override fun create(): HeroTouchNode = HeroTouchNode(handler)

    override fun update(node: HeroTouchNode) {
        node.handler = handler
    }
}

private class HeroTouchNode(var handler: HeroStageTouchHandler) : Modifier.Node(), PointerInputModifierNode {
    private var downId: PointerId? = null
    private var downPos = Offset.Zero
    private var downTime = 0L
    private var moved = false
    private var holding = false
    private var lastPos = Offset.Zero
    private var lastTime = 0L
    private var velocity = Offset.Zero
    private var lastBounds = IntSize.Zero

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        // Main: tombol di dalam panggung (Pixel Worlds, label) sudah lebih dulu menangani sentuhannya.
        if (pass != PointerEventPass.Main) return
        val change = pointerEvent.changes.firstOrNull() ?: return
        lastBounds = bounds
        if (change.changedToDownIgnoreConsumed()) {
            downId = change.id
            downPos = change.position
            downTime = change.uptimeMillis
            lastPos = change.position
            lastTime = change.uptimeMillis
            velocity = Offset.Zero
            moved = false
            holding = false
            return
        }
        if (change.id != downId) return
        val slop = 10f * requireDensity().density
        if (change.pressed) {
            val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L).toFloat()
            velocity = velocity * 0.5f + ((change.position - lastPos) / dt) * 0.5f
            lastPos = change.position
            lastTime = change.uptimeMillis
            if (holding) {
                change.consume()
                handler.drag(change.position, bounds)
                return
            }
            if (!moved) {
                val dist = (change.position - downPos).getDistance()
                val held = change.uptimeMillis - downTime >= HeroStageMath.LONG_PRESS_MS
                if (held && dist <= slop * 2f && !change.isConsumed && handler.pickUp(downPos, bounds)) {
                    holding = true
                    change.consume()
                    handler.drag(change.position, bounds)
                } else if (dist > slop) {
                    moved = true
                }
            }
            return
        }
        if (holding) {
            change.consume()
            handler.release(velocity, bounds)
            holding = false
            downId = null
            return
        }
        val quick = change.uptimeMillis - downTime <= 450L
        if (!moved && quick && !change.isConsumed && handler.tap(change.position, bounds)) change.consume()
        downId = null
    }

    override fun onCancelPointerInput() {
        if (holding) handler.release(Offset.Zero, lastBounds)
        holding = false
        downId = null
    }

    override fun sharePointerInputWithSiblings(): Boolean = true
}
