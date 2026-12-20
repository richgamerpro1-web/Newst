package id.hpdealfinder.ui.animation.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberTapHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pindah antarhalaman dengan gelombang cair yang mengikuti jari (konsep liquid swipe, ditulis ulang untuk MallHunt).
 *
 * - Geser ke kiri → [next] muncul dari tepi kanan; geser ke kanan → [previous] dari tepi kiri.
 * - Scroll vertikal, tombol, link, dan galeri gambar di dalam halaman tetap bekerja: gesture baru dikunci
 *   horizontal bila gerak menyamping jelas dominan dan belum dipakai elemen di dalamnya.
 * - Tidak ada halaman di arah itu → tarikan karet lalu memantul kembali.
 * - [onCommit] dipanggil setelah gelombang menutup layar; halaman tujuan tetap tampil sampai [current] berganti.
 */
@Composable
fun <T : Any> LiquidSwipeTransition(
    current: T,
    previous: T?,
    next: T?,
    pageKey: (T) -> Any,
    onCommit: (T) -> Unit,
    pageBackground: Color,
    waveTint: Color,
    modifier: Modifier = Modifier,
    previewProgress: Float? = null,
    previewDirection: SwipeDirection = SwipeDirection.NEXT,
    nextLabel: String = "Berikutnya",
    previousLabel: String = "Sebelumnya",
    content: @Composable (T) -> Unit
) {
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val haptic = rememberTapHaptic()
    val scope = rememberCoroutineScope()
    val minBulgePx = with(density) { LiquidSwipeConstants.MIN_BULGE_DP.dp.toPx() }
    val rubberLimitPx = with(density) { LiquidSwipeConstants.RUBBER_LIMIT_DP.dp.toPx() }
    val flingPx = with(density) { LiquidSwipeConstants.FLING_VELOCITY_DP.dp.toPx() }

    val progress = remember { Animatable(0f) }
    val rubber = remember { Animatable(0f) }
    var direction by remember { mutableStateOf(SwipeDirection.NEXT) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var pending by remember { mutableStateOf<T?>(null) }

    val latestPrev by rememberUpdatedState(previous)
    val latestNext by rememberUpdatedState(next)
    val latestCommit by rememberUpdatedState(onCommit)

    // Setelah halaman aktif benar-benar berganti, tutup lapisan gelombang tanpa kedipan.
    val currentKey = pageKey(current)
    LaunchedEffect(currentKey) {
        val p = pending
        if (p != null && pageKey(p) == currentKey) {
            pending = null
            progress.snapTo(0f)
        } else if (p == null && progress.value > 0f && !progress.isRunning) {
            progress.snapTo(0f)
        }
    }
    // Pengaman: bila halaman tidak berganti (mis. daftar berubah), jangan biarkan gelombang menutupi layar.
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(1_500)
            if (pending != null) {
                pending = null
                progress.snapTo(0f)
            }
        }
    }

    fun target(dir: SwipeDirection): T? = if (dir == SwipeDirection.NEXT) latestNext else latestPrev

    fun finish(dir: SwipeDirection, velocityTowardTarget: Float) {
        val tgt = target(dir) ?: return
        scope.launch {
            val width = size.width.toFloat().coerceAtLeast(1f)
            if (shouldCommitSwipe(progress.value, velocityTowardTarget, flingPx)) {
                pending = tgt
                if (!reduceMotion) {
                    progress.animateTo(
                        1f,
                        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                        initialVelocity = velocityTowardTarget / (width * LiquidSwipeConstants.FULL_DRAG_FRACTION)
                    )
                } else {
                    progress.snapTo(1f)
                }
                haptic()
                latestCommit(tgt)
            } else {
                progress.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium))
            }
        }
    }

    fun navigate(dir: SwipeDirection): Boolean {
        if (target(dir) == null || pending != null) return false
        direction = dir
        touchY = size.height / 2f
        finish(dir, Float.MAX_VALUE)
        return true
    }

    val shownProgress = previewProgress ?: progress.value
    val shownDirection = if (previewProgress != null) previewDirection else direction
    val shownTarget: T? = pending ?: if (shownDirection == SwipeDirection.NEXT) next else previous
    val shownTouchY = if (previewProgress != null) size.height * 0.42f else touchY

    Box(
        modifier = modifier
            .onSizeChanged { size = it }
            .semantics {
                customActions = buildList {
                    if (next != null) add(CustomAccessibilityAction(nextLabel) { navigate(SwipeDirection.NEXT) })
                    if (previous != null) add(CustomAccessibilityAction(previousLabel) { navigate(SwipeDirection.PREVIOUS) })
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (pending != null || progress.isRunning) return@awaitEachGesture
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var totalX = 0f
                    var totalY = 0f
                    var locked = false
                    var dir = SwipeDirection.NEXT
                    var hasTarget = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        // Elemen di dalam (scroll vertikal, galeri gambar) sudah memakai gesture ini.
                        if (!locked && change.isConsumed) return@awaitEachGesture
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (!locked) {
                            when (decideGestureAxis(totalX, totalY, viewConfiguration.touchSlop)) {
                                GestureAxis.UNDECIDED -> continue
                                GestureAxis.VERTICAL -> return@awaitEachGesture
                                GestureAxis.HORIZONTAL -> {
                                    locked = true
                                    dir = if (totalX < 0f) SwipeDirection.NEXT else SwipeDirection.PREVIOUS
                                    hasTarget = target(dir) != null
                                    direction = dir
                                }
                            }
                        }
                        change.consume()
                        touchY = change.position.y
                        val toward = if (dir == SwipeDirection.NEXT) -totalX else totalX
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        scope.launch {
                            if (hasTarget) {
                                progress.snapTo((toward / (width * LiquidSwipeConstants.FULL_DRAG_FRACTION)).coerceIn(0f, 1f))
                            } else {
                                val sign = if (dir == SwipeDirection.NEXT) -1f else 1f
                                rubber.snapTo(sign * rubberBand(toward, rubberLimitPx))
                            }
                        }
                    }
                    if (!locked) return@awaitEachGesture
                    val vx = tracker.calculateVelocity().x
                    val towardVelocity = if (dir == SwipeDirection.NEXT) -vx else vx
                    if (hasTarget) {
                        finish(dir, towardVelocity)
                    } else {
                        scope.launch { rubber.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
                    }
                }
            }
    ) {
        Box(modifier = Modifier.graphicsLayer { translationX = rubber.value }) {
            key(currentKey) { content(current) }
        }
        val tgt = shownTarget
        if (tgt != null && shownProgress > 0f && size != IntSize.Zero) {
            if (!reduceMotion && shownProgress < 1f) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    for (i in LiquidSwipeConstants.RIPPLE_LEADS.indices) {
                        drawPath(
                            path = liquidPath(
                                (shownProgress + LiquidSwipeConstants.RIPPLE_LEADS[i]).coerceAtMost(1f),
                                this.size, shownTouchY, shownDirection, minBulgePx * (1.6f + i)
                            ),
                            color = waveTint.copy(alpha = LiquidSwipeConstants.RIPPLE_ALPHAS[i])
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        clip = true
                        shape = LiquidShape(shownProgress, shownTouchY, shownDirection, minBulgePx)
                    }
                    .background(pageBackground)
            ) {
                key(pageKey(tgt)) { content(tgt) }
            }
        }
    }
}

