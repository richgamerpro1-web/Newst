package id.hpdealfinder.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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

/**
 * Penghubung feed -> panggung hero. Feed mengirim event lewat [emit]; [scrollConnection] dipasang sebagai
 * nestedScroll di wadah feed sehingga lemparan feed terbaca tanpa mengubah kode list. Tidak menyimpan apa pun.
 */
class HeroStageController {
    private val _events = MutableSharedFlow<HeroStageEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<HeroStageEvent> = _events.asSharedFlow()

    fun emit(event: HeroStageEvent) {
        _events.tryEmit(event)
    }

    val scrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override suspend fun onPreFling(available: Velocity): Velocity {
            emit(HeroStageEvent.FastScroll(available.y))
            return Velocity.Zero
        }
    }
}

/**
 * Tap di panggung yang tetap meneruskan sentuhan ke feed di bawahnya: geser/scroll sampai ke feed seperti biasa.
 * [onTap] menerima posisi dan ukuran panggung, lalu mengembalikan true bila mengenai hero. Hanya saat itu
 * "lepas jari" dikonsumsi, supaya kartu di bawah hero tidak ikut terbuka.
 */
internal fun Modifier.heroTapPassThrough(onTap: (Offset, IntSize) -> Boolean): Modifier = this then HeroTapElement(onTap)

private data class HeroTapElement(val onTap: (Offset, IntSize) -> Boolean) : ModifierNodeElement<HeroTapNode>() {
    override fun create(): HeroTapNode = HeroTapNode(onTap)

    override fun update(node: HeroTapNode) {
        node.onTap = onTap
    }
}

private class HeroTapNode(var onTap: (Offset, IntSize) -> Boolean) : Modifier.Node(), PointerInputModifierNode {
    private var downId: PointerId? = null
    private var downPos = Offset.Zero
    private var downTime = 0L
    private var moved = false

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        // Main: tombol di dalam panggung (Pixel Worlds, label) sudah lebih dulu menangani sentuhannya.
        if (pass != PointerEventPass.Main) return
        val change = pointerEvent.changes.firstOrNull() ?: return
        if (change.changedToDownIgnoreConsumed()) {
            downId = change.id
            downPos = change.position
            downTime = change.uptimeMillis
            moved = false
            return
        }
        if (change.id != downId) return
        if (change.pressed) {
            if ((change.position - downPos).getDistance() > 10f * requireDensity().density) moved = true
            return
        }
        val quick = change.uptimeMillis - downTime <= 450L
        if (!moved && quick && !change.isConsumed && onTap(change.position, bounds)) change.consume()
        downId = null
    }

    override fun onCancelPointerInput() {
        downId = null
    }

    override fun sharePointerInputWithSiblings(): Boolean = true
}
