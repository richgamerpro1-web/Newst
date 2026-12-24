package id.hpdealfinder.ui.animation.liquid

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberTapHaptic
import id.hpdealfinder.ui.swipe.SwipeDeckMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/** Perpindahan yang sedang ditutup gelombang: [from] di bawah, [to] di atasnya. */
private class Crossing<T>(val from: T, val to: T)

/**
 * Pindah antarhalaman dengan gelombang cair yang mengikuti jari (konsep liquid swipe, ditulis ulang untuk MallHunt).
 *
 * - Geser ke kiri → [next] muncul dari tepi kanan; geser ke kanan → [previous] dari tepi kiri.
 * - Scroll vertikal, tombol, link, dan galeri gambar di dalam halaman tetap bekerja: gesture baru dikunci
 *   horizontal bila gerak menyamping jelas dominan dan belum dipakai elemen di dalamnya.
 * - Tidak ada halaman di arah itu → tarikan karet lalu memantul kembali.
 * - [onCommit] dipanggil begitu jari dilepas; gelombang menyelesaikan sisanya sementara geseran berikutnya sudah dilayani.
 * - Halaman sebelah disusun lebih dulu saat layar tenang, dan tiap halaman hanya disusun sekali.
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

    // Dibaca saat menggambar saja: menggeser tidak menyusun ulang halaman.
    var progress by remember { mutableFloatStateOf(0f) }
    var rubber by remember { mutableFloatStateOf(0f) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var direction by remember { mutableStateOf(SwipeDirection.NEXT) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var crossing by remember { mutableStateOf<Crossing<T>?>(null) }
    /** Gerak yang sedang berjalan setelah jari dilepas: menutup, surut, atau memantul. */
    val motion = remember { mutableStateOf<Job?>(null) }

    val latestCurrent by rememberUpdatedState(current)
    val latestPrev by rememberUpdatedState(previous)
    val latestNext by rememberUpdatedState(next)
    val latestCommit by rememberUpdatedState(onCommit)
    val latestKey by rememberUpdatedState(pageKey)

    val currentKey = pageKey(current)
    val nextKey = next?.let(pageKey)
    val previousKey = previous?.let(pageKey)
    /** Halaman yang boleh tetap tersusun walau tidak terlihat. */
    var warm by remember { mutableStateOf(setOf(currentKey)) }
    LaunchedEffect(currentKey, nextKey, previousKey) {
        if (previewProgress != null) return@LaunchedEffect
        snapshotFlow { crossing == null && !dragging }.first { it }
        // Satu halaman per gambar, supaya layar tidak tersendat.
        for (key in if (direction == SwipeDirection.NEXT) listOf(nextKey, previousKey) else listOf(previousKey, nextKey)) {
            withFrameNanos { }
            if (key != null) warm = warm + key
        }
    }

    fun target(dir: SwipeDirection): T? = if (dir == SwipeDirection.NEXT) latestNext else latestPrev

    /** Selesaikan perpindahan yang masih berjalan. false = halaman tujuannya belum aktif, tunggu sebentar. */
    fun settleCrossing(): Boolean {
        val c = crossing ?: return true
        if (latestKey(latestCurrent) != latestKey(c.to)) return false
        motion.value?.cancel()
        progress = 0f
        crossing = null
        return true
    }

    /** Pindah sekarang; gelombang menutup sisa layar meneruskan kecepatan jari ([velocity] = progres per detik). */
    fun commit(dir: SwipeDirection, velocity: Float) {
        val to = target(dir) ?: return
        val c = Crossing(latestCurrent, to)
        val toKey = latestKey(to)
        motion.value?.cancel()
        direction = dir
        crossing = c
        warm = setOf(latestKey(c.from), toKey)
        haptic()
        latestCommit(to)
        motion.value = scope.launch {
            val from = progress
            if (!reduceMotion && from < 1f) {
                val ms = SwipeDeckMath.exitMs(1f - from, velocity)
                val start = SwipeDeckMath.startSlope(1f - from, velocity, ms)
                animate(from, 1f, animationSpec = tween(ms, easing = Easing { SwipeDeckMath.carry(it, start, end = 1f) })) { v, _ -> progress = v }
            }
            progress = 1f
            // Pengaman: bila halaman tidak berganti (mis. daftar berubah), jangan biarkan gelombang menutupi layar.
            withTimeoutOrNull(1_500) { snapshotFlow { latestKey(latestCurrent) }.first { it == toKey } }
            if (crossing === c) {
                progress = 0f
                crossing = null
            }
        }
    }

    fun ebb(velocity: Float) {
        motion.value?.cancel()
        motion.value = scope.launch {
            animate(progress, 0f, velocity, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { v, _ -> progress = v.coerceIn(0f, 1f) }
        }
    }

    fun navigate(dir: SwipeDirection): Boolean {
        if (target(dir) == null || !settleCrossing()) return false
        motion.value?.cancel()
        progress = 0f
        touchY = size.height / 2f
        commit(dir, velocity = 0f)
        return true
    }

    val shown = { previewProgress ?: progress }
    val shownDirection = if (previewProgress != null) previewDirection else direction
    val shownTouchY = { if (previewProgress != null) size.height * 0.42f else touchY }
    val waving by remember(previewProgress) { derivedStateOf { shown() > 0f } }

    val under = crossing?.from ?: current
    val over = crossing?.to ?: (if (shownDirection == SwipeDirection.NEXT) next else previous).takeIf { waving }
    val underKey = pageKey(under)
    val overKey = over?.let(pageKey)
    // Siap di belakang layar, lalu halaman yang dibaca, lalu halaman yang datang bersama gelombang.
    val pages = (listOfNotNull(previous, next, current).filter { pageKey(it) in warm && pageKey(it) != underKey && pageKey(it) != overKey } +
        listOfNotNull(under, over)).distinctBy(pageKey)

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
                    val tracker = VelocityTracker()
                    tracker.addPointerInputChange(down)
                    var totalX = 0f
                    var totalY = 0f
                    var locked = false
                    var dir = SwipeDirection.NEXT
                    var hasTarget = false
                    var grabbed = 0f
                    val fullDrag = size.width.toFloat().coerceAtLeast(1f) * LiquidSwipeConstants.FULL_DRAG_FRACTION
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        // Elemen di dalam (scroll vertikal, galeri gambar) sudah memakai gesture ini.
                        if (!locked && change.isConsumed) return@awaitEachGesture
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        tracker.addPointerInputChange(change)
                        if (!locked) {
                            when (decideGestureAxis(totalX, totalY, viewConfiguration.touchSlop)) {
                                GestureAxis.UNDECIDED -> continue
                                GestureAxis.VERTICAL -> return@awaitEachGesture
                                GestureAxis.HORIZONTAL -> {
                                    // Halaman sebelumnya masih menutup: selesaikan sekarang dan layani geseran baru.
                                    if (!settleCrossing()) return@awaitEachGesture
                                    motion.value?.cancel()
                                    locked = true
                                    dragging = true
                                    dir = if (totalX < 0f) SwipeDirection.NEXT else SwipeDirection.PREVIOUS
                                    hasTarget = target(dir) != null
                                    // Gelombang yang sedang surut dilanjutkan dari tempatnya, bukan dari nol.
                                    if (dir != direction || !hasTarget) progress = 0f
                                    grabbed = progress
                                    rubber = 0f
                                    direction = dir
                                }
                            }
                        }
                        change.consume()
                        touchY = change.position.y
                        // Jarak penguncian arah tidak dihitung, jadi gelombang mulai tanpa loncatan.
                        val toward = (if (dir == SwipeDirection.NEXT) -totalX else totalX) - viewConfiguration.touchSlop
                        if (hasTarget) {
                            progress = (grabbed + toward / fullDrag).coerceIn(0f, 1f)
                        } else {
                            rubber = (if (dir == SwipeDirection.NEXT) -1f else 1f) * rubberBand(toward, rubberLimitPx)
                        }
                    }
                    if (!locked) return@awaitEachGesture
                    dragging = false
                    val vx = tracker.calculateVelocity().x
                    val toward = if (dir == SwipeDirection.NEXT) -vx else vx
                    when {
                        !hasTarget -> motion.value = scope.launch {
                            animate(rubber, 0f, animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)) { v, _ -> rubber = v }
                        }
                        shouldCommitSwipe(progress, toward, flingPx) -> commit(dir, toward / fullDrag)
                        else -> ebb(toward / fullDrag)
                    }
                }
            }
    ) {
        pages.forEach { page ->
            val id = pageKey(page)
            key(id) {
                val isOver = id == overKey
                val isUnder = id == underKey
                if (isOver && !reduceMotion) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val p = shown()
                        if (p > 0f && p < 1f) for (i in LiquidSwipeConstants.RIPPLE_LEADS.indices) {
                            drawPath(
                                path = liquidPath(
                                    (p + LiquidSwipeConstants.RIPPLE_LEADS[i]).coerceAtMost(1f),
                                    this.size, shownTouchY(), shownDirection, minBulgePx * (1.6f + i)
                                ),
                                color = waveTint.copy(alpha = LiquidSwipeConstants.RIPPLE_ALPHAS[i])
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .then(if (isUnder) Modifier else Modifier.matchParentSize())
                        .graphicsLayer {
                            if (isOver) {
                                val p = shown()
                                alpha = if (p > 0f) 1f else 0f
                                clip = p < 1f
                                if (p < 1f) shape = LiquidShape(p, shownTouchY(), shownDirection, minBulgePx)
                            } else if (isUnder) {
                                translationX = rubber
                            } else {
                                alpha = 0f
                            }
                        }
                        .background(pageBackground)
                        // Tombol halaman yang tersembunyi di belakang tidak boleh ikut tertekan.
                        .pointerInput(Unit) {}
                        .then(if (isUnder || isOver) Modifier else Modifier.clearAndSetSemantics {})
                ) { content(page) }
            }
        }
    }
}
