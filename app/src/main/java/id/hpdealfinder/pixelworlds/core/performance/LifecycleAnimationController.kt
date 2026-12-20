package id.hpdealfinder.pixelworlds.core.performance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.hpdealfinder.pixelworlds.core.animation.AnimationClock

@Composable
fun LifecycleAwareClock(clock: AnimationClock) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, clock) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> clock.pause()
                Lifecycle.Event.ON_RESUME -> clock.resume()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            clock.stop()
        }
    }
}
