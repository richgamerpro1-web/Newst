package id.hpdealfinder.ui.components.desktop

import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlin.math.sqrt

/**
 * Mengenali HP yang digoyang dari akselerometer (m/s2, termasuk gravitasi): beberapa sentakan kuat yang arahnya
 * berbalik-balik dalam waktu singkat. Sekali terbentur, diangkat, atau dibawa berjalan tidak dihitung.
 * Murni hitungan, dites di JVM.
 */
class ShakeDetector {
    private val gravity = FloatArray(3)
    private val last = FloatArray(3)
    private var started = false
    private var turns = 0
    private var firstTurnMs = 0L
    private var quietUntilMs = 0L

    /** true = baru saja digoyang. */
    fun feed(x: Float, y: Float, z: Float, timeMs: Long): Boolean {
        if (!started) {
            started = true
            gravity[0] = x
            gravity[1] = y
            gravity[2] = z
            return false
        }
        gravity[0] += (x - gravity[0]) * SMOOTH
        gravity[1] += (y - gravity[1]) * SMOOTH
        gravity[2] += (z - gravity[2]) * SMOOTH
        val dx = x - gravity[0]
        val dy = y - gravity[1]
        val dz = z - gravity[2]
        if (timeMs < quietUntilMs || sqrt(dx * dx + dy * dy + dz * dz) < STRONG) return false
        val turned = dx * last[0] + dy * last[1] + dz * last[2] <= 0f
        last[0] = dx
        last[1] = dy
        last[2] = dz
        if (!turned) return false
        if (turns == 0 || timeMs - firstTurnMs > WINDOW_MS) {
            turns = 0
            firstTurnMs = timeMs
        }
        if (++turns < TURNS) return false
        turns = 0
        quietUntilMs = timeMs + PAUSE_MS
        return true
    }

    companion object {
        /** Sentakan sekuat ini (di luar gravitasi) baru dihitung. */
        const val STRONG = 9f
        const val TURNS = 4
        const val WINDOW_MS = 1_000L

        /** Setelah satu goyangan, goyangan berikutnya baru dihitung lagi sesudah ini. */
        const val PAUSE_MS = 1_800L
        private const val SMOOTH = 0.12f
    }
}

/** HP digoyang. Sensornya hanya dibaca selama composable ini tampil. */
@Composable
internal fun OnShake(action: () -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(action)
    DisposableEffect(context) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val detector = ShakeDetector()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val v = event.values
                if (detector.feed(v[0], v[1], v[2], event.timestamp / 1_000_000L)) current()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accelerometer != null) sensors.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensors?.unregisterListener(listener) }
    }
}

/** Pengisi daya baru dicolok. */
@Composable
internal fun OnCharging(action: () -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(action)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_POWER_CONNECTED) current()
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_POWER_CONNECTED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
}

/** Android meminta memori dikembalikan (memori menipis, atau aplikasinya ke latar belakang). */
@Composable
internal fun OnMemoryNeeded(action: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val current by rememberUpdatedState(action)
    DisposableEffect(context) {
        val callbacks = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) = current()
            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            @Deprecated("Diganti onTrimMemory, tetapi masih wajib ada")
            override fun onLowMemory() = current()
        }
        context.registerComponentCallbacks(callbacks)
        onDispose { context.unregisterComponentCallbacks(callbacks) }
    }
}
