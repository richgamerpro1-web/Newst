package id.newst.ui.components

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
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.util.EnumMap

/** Kejadian di feed yang membuat hero di panggung bereaksi. */
sealed interface HeroStageEvent {
    /** Feed dilempar (fling); hero yang melayang ikut terbang bila cukup cepat. */
    data class FastScroll(val velocityPxPerS: Float) : HeroStageEvent

    /** Promo disimpan: Captain America berlari ke ikon Simpan. [position] = letak ikon itu di bar (0 kiri .. 1 kanan). */
    data class PromoSaved(val position: Float) : HeroStageEvent

    /** Item baru masuk setelah sinkronisasi: Vision menyorot (≥5 item: Spider-Man ikut). */
    data class NewItems(val count: Int) : HeroStageEvent

    /** Tab feed berganti: penjaga tab itu berlari ke ikonnya. [position] = letak ikon di bar (0 kiri .. 1 kanan). */
    data class TabChanged(val tabName: String, val position: Float) : HeroStageEvent

    /** Feed di-refresh (tarik ke bawah atau tombol sinkron): Doctor Strange melihat masa depan, Thor menyambar. */
    data object SyncStarted : HeroStageEvent

    /** Pengguna menekan sesuatu, atau sesuatu terjadi: seorang hero menanggapinya dengan aksi dan ucapan. */
    data class Cue(val cue: HeroCue) : HeroStageEvent

    /** Tombol [spot] ditekan: hero yang berdiri di atasnya terpental. [position] = letak tekanannya (0 kiri .. 1 kanan). */
    data class Press(val spot: HeroSpot, val position: Float = 0.5f) : HeroStageEvent
}

/** Kejadian yang ditanggapi hero dengan aksi dan ucapan; siapa dan kalimatnya ada di HeroReplies. */
enum class HeroCue {
    UNSAVED, HIDDEN, SEARCH, FILTER, SORT, CATEGORY, ADD, CHAT, PLAY, PAUSE, NEXT_SONG, SYNC_SAME, SYNC_FAILED, FEED_END, CAME_BACK, PLACE
}

/** Posisi kartu feed di layar (koordinat root), supaya hero bisa berdiri di kartu dan Black Widow bisa memindainya. */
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

    fun forEach(block: (id: String, rect: Rect) -> Unit) {
        for ((id, rect) in rects) block(id, rect)
    }
}

/** Denyut Widow's Bite di atas kartu yang sedang dipindai. */
data class HeroScan(val rect: Rect, val startedAtMs: Long)

/** Adegan jurus layar penuh hero [heroId], dibuka dari badannya di [at] (koordinat root). [onTapAgain] = hero diketuk lagi saat adegan baru membuka. */
class HeroSceneRequest(val heroId: Int, val at: Offset, val onTapAgain: () -> Unit)

/** Elemen UI asli yang dikenal panggung hero: tempat berpijak, atau sekadar bagian yang sentuhannya selalu diutamakan. */
enum class HeroSpot { BAR, ADD, CHAT, PLAYER, HEADER, RAIL, TOOLS, MENU, GAME_HINT, SNACKBAR, MALL_ROW }

/**
 * Penghubung feed -> panggung hero. Feed mengirim event lewat [emit]; [scrollConnection] dipasang sebagai
 * nestedScroll di wadah feed sehingga lemparan feed terbaca tanpa mengubah kode list. Tidak menyimpan apa pun.
 * [spots] = posisi elemen UI asli (lihat [heroSpot]); sengaja bukan state Compose karena hanya dibaca di tick panggung.
 * [touch] = penerima sentuhan selama panggung aktif (lihat [heroStageTouch]).
 * [scan] = denyut di kartu, [scanRequests] = id kartu yang dipindai Black Widow (lalu detailnya dibuka).
 */
class HeroStageController {
    private val _events = MutableSharedFlow<HeroStageEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<HeroStageEvent> = _events.asSharedFlow()

    val cards = FeedCardRegistry()
    val spots: MutableMap<HeroSpot, Rect> = EnumMap(HeroSpot::class.java)

    var touch: HeroStageTouchHandler? = null
    var scan: HeroScan? = null

    /** Adegan jurus yang sedang tampil; null bila tidak ada. */
    var scene: HeroSceneRequest? by mutableStateOf(null)

    /** Diisi [id.newst.ui.components.desktop.scene.HeroSceneHost] selama terpasang. */
    var hasSceneHost = false

    /** Membuka adegan jurus hero [heroId]. False bila tidak ada tempat menampilkannya. */
    fun openScene(heroId: Int, at: Offset, onTapAgain: () -> Unit): Boolean {
        if (!hasSceneHost || scene != null) return false
        scene = HeroSceneRequest(heroId, at, onTapAgain)
        return true
    }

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

/** Melaporkan posisi elemen ini ke panggung hero selama tampil di layar. */
fun Modifier.heroSpot(controller: HeroStageController, spot: HeroSpot): Modifier =
    this then HeroSpotElement(controller, spot)

private data class HeroSpotElement(val controller: HeroStageController, val spot: HeroSpot) :
    ModifierNodeElement<HeroSpotNode>() {
    override fun create() = HeroSpotNode(controller, spot)

    override fun update(node: HeroSpotNode) {
        if (node.spot != spot || node.controller !== controller) node.controller.spots.remove(node.spot)
        node.controller = controller
        node.spot = spot
    }
}

private class HeroSpotNode(var controller: HeroStageController, var spot: HeroSpot) :
    Modifier.Node(), GlobalPositionAwareModifierNode {
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        controller.spots[spot] = coordinates.boundsInRoot()
    }

    override fun onDetach() {
        controller.spots.remove(spot)
    }
}

/** Sentuhan pada hero. Posisi dalam koordinat root. */
interface HeroStageTouchHandler {
    /** Jari baru menyentuh layar. Kembalikan true bila sentuhan ini hanya untuk menutup menu toolbar. */
    fun press(position: Offset): Boolean

    /** Jari turun tepat di atas mainan. Kembalikan true bila langsung terpegang; selanjutnya [drag] dan [release]. */
    fun grab(position: Offset): Boolean = false

    /** Jari bergeser setelah menyentuh hero. Kembalikan true bila itu mengusap; sejak itu feed tidak ikut tergulir. */
    fun rub(position: Offset): Boolean = false

    /** Tap singkat. Kembalikan true bila mengenai hero (kartu di bawahnya tidak ikut terbuka). */
    fun tap(position: Offset): Boolean

    /** Ditahan di tempat. Kembalikan true bila hero terangkat (feed tidak ikut tergulir selama dipegang). */
    fun pickUp(position: Offset): Boolean

    fun drag(position: Offset)

    /** Jari dilepas: [velocityPxPerMs] = kecepatan lemparan (px layar / ms). */
    fun release(velocityPxPerMs: Offset)
}

/**
 * Dipasang di wadah terluar aplikasi. Setiap sentuhan dilihat sebelum sampai ke feed dan tombol, tetapi hanya diambil
 * bila mengenai hero ([HeroStageController.touch]); selebihnya scroll, tab, dan tombol bekerja seperti biasa.
 * Lapisan hero sendiri tidak menerima sentuhan, karena lapisan selebar layar akan menghalangi feed di bawahnya.
 */
fun Modifier.heroStageTouch(controller: HeroStageController): Modifier = this then HeroTouchElement(controller)

private data class HeroTouchElement(val controller: HeroStageController) : ModifierNodeElement<HeroTouchNode>() {
    override fun create(): HeroTouchNode = HeroTouchNode(controller)

    override fun update(node: HeroTouchNode) {
        node.controller = controller
    }
}

private class HeroTouchNode(var controller: HeroStageController) :
    Modifier.Node(), PointerInputModifierNode, GlobalPositionAwareModifierNode {
    private var origin = Offset.Zero
    private var handler: HeroStageTouchHandler? = null
    private var downId: PointerId? = null
    private var downPos = Offset.Zero
    private var downTime = 0L
    private var moved = false
    private var holding = false
    private var swallowing = false
    private var rubbing = false
    private var holdTimer: Job? = null
    private var lastPos = Offset.Zero
    private var lastTime = 0L
    private var velocity = Offset.Zero

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        origin = coordinates.positionInRoot()
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Initial) return
        val id = downId
        if (id == null) {
            pointerEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() }?.let(::begin)
            return
        }
        val change = pointerEvent.changes.firstOrNull { it.id == id } ?: return
        val at = change.position + origin
        if (holding || swallowing) pointerEvent.changes.forEach { it.consume() }
        if (swallowing) {
            if (rubbing && change.pressed) handler?.rub(at)
            if (!change.pressed) finish()
            return
        }
        if (change.pressed) {
            val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L).toFloat()
            velocity = velocity * 0.5f + ((at - lastPos) / dt) * 0.5f
            lastPos = at
            lastTime = change.uptimeMillis
            if (holding) {
                handler?.drag(at)
            } else if (!moved) {
                // Menggeser atau memakai dua jari = urusan feed.
                moved = (at - downPos).getDistance() > SLOP_DP * requireDensity().density || pointerEvent.changes.size > 1
                if (moved) holdTimer?.cancel()
            }
            if (!holding && pointerEvent.changes.size == 1 && handler?.rub(at) == true) {
                holdTimer?.cancel()
                rubbing = true
                swallowing = true
                pointerEvent.changes.forEach { it.consume() }
            }
            return
        }
        if (holding) {
            // Jari yang sudah berhenti sebelum dilepas tidak melempar hero.
            handler?.release(if (change.uptimeMillis - lastTime > STILL_MS) Offset.Zero else velocity)
            holding = false
        } else {
            // Hero yang kebetulan lewat di bawah jari saat tombol sedang ditekan lama tidak merebut kliknya.
            val quick = change.uptimeMillis - downTime <= TAP_MS
            if (!moved && quick && handler?.tap(at) == true) change.consume()
        }
        finish()
    }

    private fun begin(down: PointerInputChange) {
        val target = controller.touch ?: return
        handler = target
        downId = down.id
        downPos = down.position + origin
        downTime = down.uptimeMillis
        lastPos = downPos
        lastTime = downTime
        velocity = Offset.Zero
        moved = false
        if (target.press(downPos)) {
            swallowing = true
            down.consume()
            return
        }
        if (target.grab(downPos)) {
            holding = true
            down.consume()
            return
        }
        // Hero terangkat setelah ditahan sebentar, tanpa perlu menggeser jari dulu.
        holdTimer = coroutineScope.launch {
            delay(HeroStageMath.LONG_PRESS_MS)
            if (downId != null && !moved) holding = target.pickUp(downPos)
        }
    }

    private fun finish() {
        holdTimer?.cancel()
        holdTimer = null
        if (holding) handler?.release(Offset.Zero)
        holding = false
        swallowing = false
        rubbing = false
        handler = null
        downId = null
    }

    override fun onCancelPointerInput() = finish()

    override fun onDetach() = finish()

    private companion object {
        const val SLOP_DP = 10f
        const val TAP_MS = 450L
        const val STILL_MS = 80L
    }
}
