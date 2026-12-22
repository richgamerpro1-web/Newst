package id.hpdealfinder.ui.discover

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import id.hpdealfinder.ui.motion.ACCENT_FPS
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import id.hpdealfinder.ui.motion.msToNextStep
import id.hpdealfinder.ui.motion.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/*
 * Shader mesh gradient diadaptasi dari Mirage (https://github.com/AndroidPoet/mirage),
 * Copyright 2026 Ranbir Singh (AndroidPoet), Apache License 2.0, yang menurunkannya dari
 * "shaders" oleh Paper Design (https://github.com/paper-design/shaders), Apache License 2.0.
 * Perubahan: jumlah warna tetap 4, tanpa grain, pemetaan UV disederhanakan menjadi isi-penuh.
 */
private const val MESH_AGSL = """
uniform float2 u_resolution;
uniform float u_time;
uniform float4 u_c0;
uniform float4 u_c1;
uniform float4 u_c2;
uniform float4 u_c3;

float2 spot(float i, float t) {
  float a = i * .37;
  float b = .6 + fract(i / 3.) * .9;
  float c = .8 + fract((i + 1.) / 4.);
  return .5 + .5 * float2(sin(t * b + a), cos(t * c + a * 1.5));
}

float weight(float2 uv, float i, float t) {
  return 1. / (pow(length(uv - spot(i, t)), 3.5) + 1e-3);
}

half4 main(float2 fragCoord) {
  float2 uv = fragCoord / u_resolution;
  float t = .5 * (u_time + 41.5);
  float center = 1. - smoothstep(0., 1., length(uv - .5));
  for (float i = 1.; i <= 2.; i++) {
    uv.x += .7 * center / i * sin(t + i * .4 * smoothstep(.0, 1., uv.y)) * cos(.2 * t + i * 2.4 * smoothstep(.0, 1., uv.y));
    uv.y += .7 * center / i * cos(t + i * 2. * smoothstep(.0, 1., uv.x));
  }
  float w0 = weight(uv, 0., t);
  float w1 = weight(uv, 1., t);
  float w2 = weight(uv, 2., t);
  float w3 = weight(uv, 3., t);
  float4 c = (u_c0 * w0 + u_c1 * w1 + u_c2 * w2 + u_c3 * w3) / max(1e-4, w0 + w1 + w2 + w3);
  return half4(half3(c.rgb), 1.);
}
"""

/** Detik berjalan untuk latar bergerak; diam bila [running] salah atau pengguna mematikan animasi. */
@Composable
private fun rememberMeshTime(running: Boolean): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    val active = running && !rememberReduceMotion() && !LocalAmbientPaused.current
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            time.floatValue += (now - last) / 1000f
            last = now
            // Gerakannya lambat: 24 fps cukup, tidak perlu menggambar di setiap vsync.
            delay(msToNextStep(now, 1000L / ACCENT_FPS))
        }
    }
    return time
}

/** Gradien cair empat warna. Android 13+ memakai shader GPU; versi lama memakai gumpalan gradien biasa. */
@Composable
fun MeshBackdrop(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    running: Boolean = true,
    speed: Float = 0.45f
) {
    require(colors.size == 4) { "MeshBackdrop butuh tepat 4 warna" }
    val time = rememberMeshTime(running)
    val mesh = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Sebagian driver GPU gagal mengompilasi shader; jatuh ke gradien biasa, jangan crash.
            runCatching { MeshShader() }.getOrNull()
        } else {
            null
        }
    }
    // Layer sendiri: gerak latar tidak merekam ulang kartu & feed.
    Canvas(modifier.graphicsLayer()) {
        val t = time.value * speed
        if (mesh != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawRect(mesh.brush(size.width, size.height, t, colors))
        } else {
            drawBlobs(colors, t)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class MeshShader {
    private val shader = RuntimeShader(MESH_AGSL)

    fun brush(width: Float, height: Float, time: Float, colors: List<Color>): ShaderBrush {
        shader.setFloatUniform("u_resolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
        shader.setFloatUniform("u_time", time)
        colors.forEachIndexed { i, c -> shader.setFloatUniform("u_c$i", c.red, c.green, c.blue, c.alpha) }
        // ShaderBrush baru tiap gambar: uniform sudah berubah, Compose tidak boleh memakai cache lama.
        return ShaderBrush(shader)
    }
}

private fun DrawScope.drawBlobs(colors: List<Color>, t: Float) {
    drawRect(colors[0])
    for (i in 1..3) {
        val phase = t * 0.5f + i * 2.1f
        val center = Offset(
            size.width * (0.5f + 0.42f * cos(phase)),
            size.height * (0.5f + 0.42f * sin(phase * 1.3f))
        )
        val radius = maxOf(size.width, size.height) * 0.6f
        drawCircle(
            brush = Brush.radialGradient(listOf(colors[i], colors[i].copy(alpha = 0f)), center, radius),
            radius = radius,
            center = center
        )
    }
}
