package id.hpdealfinder.ui.motion

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle

/**
 * Getaran ringan untuk aksi penting (simpan, bagikan, ubah status). Memakai View haptic
 * Android sehingga otomatis mengikuti setelan getar sentuh pengguna.
 */
@Composable
fun rememberTapHaptic(): () -> Unit {
    val view = LocalView.current
    return remember(view) {
        { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    }
}

/** Angka berlebar sama ("tabular") agar teks tidak bergeser saat angka berubah. */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Elemen "memantul" sekali ketika [key] berubah (mis. ikon bookmark saat disimpan).
 * Tidak beranimasi saat pertama tampil, dan mati bila "Hapus animasi" aktif.
 */
fun Modifier.popOnChange(key: Any?): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val scale = remember { Animatable(1f) }
    val initialKey = remember { arrayOf(key) }
    LaunchedEffect(key) {
        if (key == initialKey[0]) return@LaunchedEffect
        initialKey[0] = key
        if (reduceMotion) return@LaunchedEffect
        scale.snapTo(1.3f)
        scale.animateTo(1f, MotionTokens.pressSpring)
    }
    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
