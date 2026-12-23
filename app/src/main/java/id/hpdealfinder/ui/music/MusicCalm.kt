package id.hpdealfinder.ui.music

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import id.hpdealfinder.music.audio.AmbientScene
import id.hpdealfinder.music.audio.AmbientSound
import id.hpdealfinder.music.audio.MusicAudio
import id.hpdealfinder.music.audio.SleepTimer
import id.hpdealfinder.music.audio.SoundSettings
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberTapHaptic
import id.hpdealfinder.ui.motion.tabularNumbers
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val AmbientSound.icon: ImageVector
    get() = when (this) {
        AmbientSound.RAIN -> MusicIcons.Rain
        AmbientSound.WAVES -> MusicIcons.Waves
        AmbientSound.RIVER -> MusicIcons.River
        AmbientSound.WIND -> MusicIcons.Wind
        AmbientSound.FIRE -> MhIcons.LocalFireDepartment
        AmbientSound.CRICKETS -> MusicIcons.Cricket
        AmbientSound.THUNDER -> MhIcons.Bolt
        AmbientSound.FAN -> MusicIcons.Fan
    }

internal val AmbientSound.tint: Color
    get() = when (this) {
        AmbientSound.RAIN -> Color(0xFF6FA8FF)
        AmbientSound.WAVES -> Color(0xFF2FD3C5)
        AmbientSound.RIVER -> Color(0xFF4CC38A)
        AmbientSound.WIND -> Color(0xFFB5C3DD)
        AmbientSound.FIRE -> Color(0xFFFF9A4D)
        AmbientSound.CRICKETS -> Color(0xFFC6E36B)
        AmbientSound.THUNDER -> Color(0xFFB9A2FF)
        AmbientSound.FAN -> Color(0xFF9FB0C8)
    }

/** Detik yang berjalan selama [active], paling banyak 30 kali per detik. Berhenti di detik terakhirnya saat dijeda. */
@Composable
private fun rememberSceneClock(active: Boolean): State<Float> {
    val clock = remember { mutableFloatStateOf(7.3f) }
    val reduceMotion = rememberReduceMotion()
    val paused = LocalAmbientPaused.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(active, reduceMotion, paused, lifecycle) {
        if (!active || reduceMotion || paused) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = withInfiniteAnimationFrameNanos { it }
            while (true) {
                delay(24)
                val now = withInfiniteAnimationFrameNanos { it }
                clock.floatValue += ((now - last) / 1e9f).coerceAtMost(0.2f)
                last = now
            }
        }
    }
    return clock
}

/** Angka acak tetap 0..1 untuk hiasan ke-[i]: tidak perlu menyimpan posisi tiap tetes hujan. */
private fun rnd(i: Int, salt: Int): Float {
    var h = i * 374_761_393 + salt * 668_265_263
    h = (h xor (h ushr 13)) * 1_274_126_177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65_535f
}

private fun frac(x: Float) = x - kotlin.math.floor(x)

/** Pemandangan yang disusun dari suara yang aktif: hujan, ombak, sungai, angin, api, kunang-kunang, kilat, dan kipas. */
@Composable
internal fun CalmScene(sound: SoundSettings, playing: Boolean, modifier: Modifier = Modifier, fireX: Float = 0.5f) {
    val clock = rememberSceneClock(playing)
    // Setiap unsur muncul dan menghilang pelan saat volumenya digeser.
    val level = AmbientSound.entries.map { animateFloatAsState(sound.level(it), tween(700), label = it.name) }
    val path = remember { Path() }
    Canvas(modifier.graphicsLayer().semantics { contentDescription = "Pemandangan ${sound.ambientSummary ?: "malam yang hening"}" }) {
        val t = clock.value
        fun of(s: AmbientSound) = level[s.ordinal].value
        val rain = of(AmbientSound.RAIN); val sea = of(AmbientSound.WAVES); val river = of(AmbientSound.RIVER); val wind = of(AmbientSound.WIND)
        val fire = of(AmbientSound.FIRE); val crickets = of(AmbientSound.CRICKETS); val thunder = of(AmbientSound.THUNDER); val fan = of(AmbientSound.FAN)
        drawSky(t, rain, sea, fire, crickets, thunder)
        drawHills(path, t, wind, sea)
        if (river > 0.01f) drawRiver(path, t, river)
        if (sea > 0.01f) drawSea(path, t, sea)
        if (fire > 0.01f) drawFire(path, t, fire, fireX)
        if (crickets > 0.01f) drawFireflies(t, crickets)
        if (wind > 0.01f) drawWind(path, t, wind)
        if (fan > 0.01f) drawFan(path, t, fan)
        if (rain > 0.01f) drawRain(t, rain, wind)
    }
}

private fun DrawScope.drawSky(t: Float, rain: Float, sea: Float, fire: Float, crickets: Float, thunder: Float) {
    var top = Color(0xFF0B1030)
    var low = Color(0xFF27336B)
    top = lerp(top, Color(0xFF0E1622), rain * 0.8f); low = lerp(low, Color(0xFF33465F), rain * 0.8f)
    top = lerp(top, Color(0xFF10204A), sea * 0.6f); low = lerp(low, Color(0xFFB0577A), sea * 0.55f * (1f - rain))
    low = lerp(low, Color(0xFF5A2E2A), fire * 0.5f)
    low = lerp(low, Color(0xFF1F4A48), crickets * 0.45f)
    drawRect(Brush.verticalGradient(listOf(top, low)))
    val clear = 1f - rain * 0.75f
    for (i in 0 until 46) {
        val a = (0.25f + 0.75f * abs(sin(t * (0.5f + rnd(i, 3)) + i))) * clear * 0.85f
        drawCircle(Color.White.copy(alpha = a), (0.6f + 1.1f * rnd(i, 4)).dp.toPx(), Offset(size.width * rnd(i, 1), size.height * 0.62f * rnd(i, 2)))
    }
    val moon = Offset(size.width * 0.78f, size.height * 0.20f)
    val r = size.minDimension * 0.075f
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF1C9).copy(alpha = 0.40f * clear), Color.Transparent), moon, r * 4f), r * 4f, moon)
    drawCircle(Color(0xFFFFF1C9).copy(alpha = 0.35f + 0.65f * clear), r, moon)
    drawCircle(Color(0xFFE9D8A6).copy(alpha = 0.5f * clear), r * 0.22f, moon + Offset(-r * 0.3f, r * 0.2f))
    if (thunder > 0.01f) {
        // Dua kedipan redup tiap ±11 detik. Sengaja jarang dan tidak terang supaya aman untuk mata.
        val cycle = (t / 11f).toInt()
        val s = t - cycle * 11f - 2f - rnd(cycle, 9) * 6f
        val glow = maxOf(flash(s, 0f), flash(s, 0.28f) * 0.6f) * thunder
        if (glow > 0.01f) {
            drawRect(Color(0xFFCBD3FF).copy(alpha = 0.22f * glow))
            var p = Offset(size.width * (0.15f + 0.5f * rnd(cycle, 10)), 0f)
            for (k in 0 until 6) {
                val q = p + Offset(size.width * 0.07f * (rnd(cycle * 7 + k, 11) - 0.45f), size.height * 0.085f)
                drawLine(Color.White.copy(alpha = 0.8f * glow), p, q, 2.dp.toPx(), StrokeCap.Round)
                p = q
            }
        }
    }
}

private fun flash(s: Float, at: Float): Float = if (s < at) 0f else (1f - (s - at) / 0.35f).coerceIn(0f, 1f)

private fun DrawScope.drawHills(path: Path, t: Float, wind: Float, sea: Float) {
    if (sea > 0.98f) return
    for (layer in 0..1) {
        val base = size.height * (0.68f + 0.12f * layer)
        path.rewind()
        path.moveTo(0f, size.height)
        val n = 24
        for (i in 0..n) {
            val x = i / n.toFloat()
            path.lineTo(size.width * x, base - size.height * (0.07f * sin(x * 5.2f + layer * 2.1f) + 0.035f * sin(x * 11f + layer)))
        }
        path.lineTo(size.width, size.height)
        path.close()
        drawPath(path, lerp(Color(0xFF17213F), Color(0xFF0B1122), layer.toFloat()).copy(alpha = 1f - sea))
    }
    // Rumput di depan bergoyang mengikuti angin.
    for (i in 0 until 34) {
        val x = size.width * (i + rnd(i, 21)) / 34f
        val h = size.height * (0.035f + 0.045f * rnd(i, 22))
        val lean = h * (0.15f + 0.9f * wind) * sin(t * (1.1f + wind) + x * 0.01f + i * 0.4f)
        drawLine(Color(0xFF0A0F1C).copy(alpha = 1f - sea), Offset(x, size.height), Offset(x + lean, size.height - h), 2.dp.toPx(), StrokeCap.Round)
    }
}

private fun DrawScope.drawSea(path: Path, t: Float, level: Float) {
    for (layer in 0..3) {
        val swell = 0.5f + 0.5f * sin(t * 0.55f - layer * 0.9f)
        val base = size.height * (0.66f + 0.085f * layer) - size.height * 0.02f * swell * level
        val amp = size.height * (0.010f + 0.008f * layer) * (0.4f + level)
        path.rewind()
        path.moveTo(0f, size.height)
        val n = 30
        for (i in 0..n) {
            val x = i / n.toFloat()
            path.lineTo(size.width * x, base + amp * sin(x * (9f - layer) + t * (0.7f + layer * 0.25f) + layer * 1.7f))
        }
        path.lineTo(size.width, size.height)
        path.close()
        drawPath(path, lerp(Color(0xFF1C5C7A), Color(0xFF0A2238), layer / 3f).copy(alpha = level.coerceIn(0f, 1f) * 0.55f + 0.42f * level))
        for (k in 0 until 7) {
            val x = frac(rnd(k + layer * 9, 31) + t * 0.012f * (layer + 1))
            val y = base + amp * sin(x * (9f - layer) + t * (0.7f + layer * 0.25f) + layer * 1.7f)
            drawLine(Color.White.copy(alpha = 0.35f * level * abs(sin(t * 0.8f + k))), Offset(size.width * x, y), Offset(size.width * (x + 0.05f), y), 1.6.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawRiver(path: Path, t: Float, level: Float) {
    for (k in 0 until 9) {
        val y0 = size.height * (0.80f + 0.022f * k)
        val shift = frac(t * (0.10f + 0.03f * rnd(k, 41)) + rnd(k, 42))
        path.rewind()
        for (i in 0..14) {
            val x = shift - 0.35f + i * 0.03f
            val y = y0 + size.height * 0.010f * sin(x * 16f + k)
            if (i == 0) path.moveTo(size.width * x * 1.35f, y) else path.lineTo(size.width * x * 1.35f, y)
        }
        drawPath(path, Color(0xFF8FE3D0).copy(alpha = level * 0.55f * sin(PI.toFloat() * shift)), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawWind(path: Path, t: Float, level: Float) {
    for (k in 0 until 5) {
        val life = frac(t * (0.13f + 0.05f * rnd(k, 51)) + rnd(k, 52))
        val y0 = size.height * (0.22f + 0.42f * rnd(k, 53))
        path.rewind()
        for (i in 0..16) {
            val x = life * 1.5f - 0.5f + i * 0.022f
            val y = y0 + size.height * 0.022f * sin(i * 0.42f + k * 2f)
            if (i == 0) path.moveTo(size.width * x, y) else path.lineTo(size.width * x, y)
        }
        drawPath(path, Color.White.copy(alpha = 0.30f * level * sin(PI.toFloat() * life)), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawFire(path: Path, t: Float, level: Float, x: Float) {
    val c = Offset(size.width * x, size.height * 0.93f)
    val s = size.minDimension * (0.10f + 0.10f * level)
    val flicker = 1f + 0.08f * sin(t * 11f) + 0.05f * sin(t * 17.3f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFF9A3D).copy(alpha = 0.42f * level * flicker), Color.Transparent), c, s * 4.4f), s * 4.4f, c)
    val tones = listOf(Color(0xFFFF6A2B), Color(0xFFFFA53A), Color(0xFFFFE08A))
    for (k in 0..2) {
        val w = s * (0.85f - 0.24f * k)
        val h = s * (2.0f - 0.55f * k) * (1f + 0.13f * sin(t * (7f + k * 2.3f) + k))
        val lean = s * 0.22f * sin(t * (3.1f + k) + k * 1.9f)
        path.rewind()
        path.moveTo(c.x - w, c.y)
        path.cubicTo(c.x - w * 1.1f, c.y - h * 0.45f, c.x + lean - w * 0.15f, c.y - h * 0.62f, c.x + lean, c.y - h)
        path.cubicTo(c.x + lean + w * 0.25f, c.y - h * 0.60f, c.x + w * 1.1f, c.y - h * 0.45f, c.x + w, c.y)
        path.quadraticTo(c.x, c.y + w * 0.35f, c.x - w, c.y)
        path.close()
        drawPath(path, tones[k].copy(alpha = level.coerceAtLeast(0.35f)))
    }
    for (side in listOf(-1f, 1f)) drawLine(Color(0xFF3A2418), c + Offset(-side * s * 1.1f, s * 0.35f), c + Offset(side * s * 1.0f, -s * 0.02f), s * 0.26f, StrokeCap.Round)
    for (i in 0 until 18) {
        val k = frac(t * (0.22f + 0.2f * rnd(i, 61)) + rnd(i, 62))
        val px = c.x + s * (1.8f * (rnd(i, 63) - 0.5f) + 0.7f * k * sin(t * 1.3f + i))
        drawCircle(Color(0xFFFFC06A).copy(alpha = level * (1f - k)), (0.8f + 1.4f * rnd(i, 64)).dp.toPx(), Offset(px, c.y - s * 0.9f - size.height * 0.48f * k))
    }
}

private fun DrawScope.drawFireflies(t: Float, level: Float) {
    for (i in 0 until 16) {
        val x = size.width * (rnd(i, 71) + 0.05f * sin(t * 0.4f + i * 2f))
        val y = size.height * (0.52f + 0.40f * rnd(i, 72) + 0.03f * sin(t * 0.6f + i))
        val a = level * (0.5f + 0.5f * sin(t * (0.9f + rnd(i, 73)) + i * 1.3f)).let { it * it }
        val r = 7.dp.toPx()
        drawCircle(Brush.radialGradient(listOf(Color(0xFFE4FF8A).copy(alpha = 0.65f * a), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
        drawCircle(Color(0xFFF7FFD0).copy(alpha = a), 1.5.dp.toPx(), Offset(x, y))
    }
}

private fun DrawScope.drawRain(t: Float, level: Float, wind: Float) {
    val slant = 0.05f + 0.28f * wind
    val n = (34 + 86 * level).toInt()
    for (i in 0 until n) {
        val near = rnd(i, 81)
        val k = frac(t * (0.75f + 0.75f * near) + rnd(i, 82))
        val len = size.height * (0.035f + 0.05f * near)
        val x = size.width * (rnd(i, 83) * 1.3f - 0.15f) + size.height * slant * k
        val y = size.height * 1.1f * k - len
        drawLine(Color(0xFFBBD3FF).copy(alpha = (0.14f + 0.30f * near) * level.coerceAtLeast(0.4f)), Offset(x, y), Offset(x + len * slant, y + len), (0.8f + 1.0f * near).dp.toPx(), StrokeCap.Round)
        // Percikan kecil saat tetes sampai di tanah.
        if (near > 0.6f && k > 0.90f) {
            val s = (k - 0.90f) / 0.10f
            drawOval(Color.White.copy(alpha = 0.28f * (1f - s) * level), Offset(x - 7.dp.toPx() * s, size.height * (0.88f + 0.09f * rnd(i, 84))), Size(14.dp.toPx() * s, 4.dp.toPx() * s), style = Stroke(1.dp.toPx()))
        }
    }
}

private fun DrawScope.drawFan(path: Path, t: Float, level: Float) {
    val c = Offset(size.width * 0.27f, size.height * 0.24f)
    val r = size.minDimension * 0.14f
    val ink = Color(0xFFDDE5F3).copy(alpha = 0.75f * level)
    drawLine(ink, c, Offset(c.x, 0f), 3.dp.toPx(), StrokeCap.Round)
    rotate(t * 300f * level % 360f, c) {
        for (k in 0..2) rotate(120f * k, c) {
            path.rewind()
            path.moveTo(c.x, c.y)
            path.cubicTo(c.x - r * 0.45f, c.y - r * 0.35f, c.x - r * 0.35f, c.y - r, c.x + r * 0.05f, c.y - r)
            path.cubicTo(c.x + r * 0.35f, c.y - r * 0.9f, c.x + r * 0.18f, c.y - r * 0.4f, c.x, c.y)
            drawPath(path, ink.copy(alpha = 0.42f * level))
        }
    }
    drawCircle(ink, r * 0.13f, c)
    drawCircle(ink, r * 1.12f, c, style = Stroke(1.5.dp.toPx()))
}

// =====================================================================================================
// Halaman "Suara tenang"
// =====================================================================================================

@Composable
internal fun MusicCalmPage(
    sound: SoundSettings,
    playing: Boolean,
    onToggle: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    update: ((SoundSettings) -> SoundSettings) -> Unit = MusicAudio::update
) {
    val accent = MusicColors.SecondAccent
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth > 600.dp) 4 else 2
        LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("music_calm")) {
            item(key = "head") { PageHeader("Suara tenang", onBack) }
            item(key = "scene") {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(250.dp).clip(RoundedCornerShape(28.dp))) {
                    CalmScene(sound, playing, Modifier.fillMaxSize(), fireX = 0.66f)
                    Row(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(sound.scene?.label ?: "Racikanmu", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Text(sound.ambientSummary ?: "Geser salah satu suara di bawah", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(10.dp))
                        GlassRoundButton(
                            if (playing) MhIcons.PauseFilled else MhIcons.PlayArrowFilled, if (playing) "Jeda suara tenang" else "Putar suara tenang",
                            onToggle, 60.dp, Modifier.testTag("music_calm_toggle"), filled = Color.White, tint = Color.Black
                        )
                    }
                }
            }
            item(key = "scenes") {
                ChoiceRow(AmbientScene.entries, sound.scene, { it.label }, { s -> update { it.withScene(s) }; if (!playing) onToggle() }, Modifier.padding(vertical = 8.dp), accent = accent)
            }
            items(AmbientSound.entries.chunked(columns), key = { it.first().name }) { row ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { s -> LevelTile(s, sound.level(s), Modifier.weight(1f)) { v -> update { it.withLevel(s, v) } } }
                }
            }
            item(key = "timer") {
                val mode by SleepTimer.mode.collectAsStateWithLifecycle()
                SectionHeader("Timer tidur", subtitle = sleepLabel(mode)?.let { "Berhenti $it" } ?: "Suaranya mengecil pelan lalu berhenti sendiri",
                    action = if (mode != null) "Matikan" else null, onAction = SleepTimer::cancel)
                ChoiceRow(listOf(15, 30, 45, 60, 90), null, { "$it menit" }, { SleepTimer.start(it); if (!playing) onToggle() }, accent = accent)
            }
            item(key = "under") {
                Spacer(Modifier.height(10.dp))
                SwitchRow("Campur di bawah lagu & radio", "Suara ini ikut terdengar saat kamu memutar musik", sound.ambientOverMusic, accent, "music_calm_under") { on ->
                    update { it.copy(ambientOverMusic = on) }
                }
            }
            item(key = "note") {
                Text(
                    "Semua suara dihitung langsung di HP kamu, bukan rekaman. Jadi tidak butuh internet, tidak menambah ukuran aplikasi, dan tidak pernah terdengar mengulang.",
                    color = MusicColors.TextFaint, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp)
                )
            }
        }
    }
}

/** Kotak yang terisi sesuai volume. Geser mendatar untuk mengatur, ketuk untuk menyalakan / mematikan. */
@Composable
private fun LevelTile(sound: AmbientSound, level: Float, modifier: Modifier, onLevel: (Float) -> Unit) {
    val set by rememberUpdatedState(onLevel)
    val current by rememberUpdatedState(level)
    val haptic = rememberTapHaptic()
    val shown = animateFloatAsState(level, tween(140), label = "level")
    val tint = sound.tint
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .drawBehind {
                val w = size.width * shown.value
                if (w > 0.5f) {
                    drawRect(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.60f)), endX = w), size = Size(w, size.height))
                    drawRect(tint, Offset(w - 3.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
                }
            }
            .semantics(mergeDescendants = true) {
                contentDescription = sound.label
                stateDescription = if (level > 0f) "${(level * 100).roundToInt()} persen" else "Mati"
                progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f)
                setProgress { v -> set(v); true }
            }
            .testTag("music_level_${sound.name.lowercase()}")
            .pointerInput(sound) { detectTapGestures { haptic(); set(if (current > 0f) 0f else 0.6f) } }
            .pointerInput(sound) {
                var v = 0f
                detectHorizontalDragGestures(onDragStart = { v = current }) { change, dx ->
                    change.consume()
                    val before = v
                    v = (v + dx / size.width).coerceIn(0f, 1f)
                    if ((v == 0f || v == 1f) && v != before) haptic()
                    set(v)
                }
            }
            .padding(horizontal = 14.dp)
    ) {
        Icon(sound.icon, contentDescription = null, tint = if (level > 0f) Color.White else MusicColors.TextDim, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(sound.label, color = MusicColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(if (level > 0f) "${(level * 100).roundToInt()}%" else "Mati", color = if (level > 0f) Color.White.copy(alpha = 0.85f) else MusicColors.TextFaint, style = TextStyle(fontSize = 12.sp).tabularNumbers())
        }
    }
}

/** Kartu fitur bergerak di Beranda: gelombang radio, batang musik, atau hujan. */
internal enum class FeatureArt { RADIO, FREE, CALM }

internal fun DrawScope.drawFeatureArt(art: FeatureArt, phase: Float) {
    val t = phase * 2 * PI.toFloat()
    when (art) {
        FeatureArt.RADIO -> {
            val c = Offset(size.width * 0.80f, size.height * 0.36f)
            for (k in 0 until 4) {
                val p = frac(phase * 2f + k / 4f)
                drawCircle(Color.White.copy(alpha = 0.38f * (1f - p)), size.minDimension * (0.08f + 0.62f * p), c, style = Stroke(2.dp.toPx()))
            }
            drawCircle(Color.White, 4.dp.toPx(), c)
        }
        FeatureArt.FREE -> {
            val n = 9
            val w = size.width * 0.040f
            for (i in 0 until n) {
                val h = size.height * (0.14f + 0.26f * abs(sin(t * 2 + i * 0.8f)) + 0.10f * abs(sin(t * 3 + i * 1.7f)))
                val x = size.width * 0.48f + i * w * 1.42f
                drawRoundRect(Color.White.copy(alpha = 0.40f), Offset(x, size.height * 0.60f - h), Size(w, h), androidx.compose.ui.geometry.CornerRadius(w / 2, w / 2))
            }
        }
        FeatureArt.CALM -> {
            val c = Offset(size.width * 0.80f, size.height * 0.28f)
            drawCircle(Color(0xFFFFF1C9).copy(alpha = 0.9f), size.minDimension * 0.11f, c)
            for (i in 0 until 16) {
                val k = frac(phase * (3 + i % 3) + rnd(i, 91))
                val p = Offset(size.width * (0.42f + 0.58f * rnd(i, 92)), size.height * 0.75f * k)
                drawLine(Color.White.copy(alpha = 0.45f * cos((k - 0.5f) * PI.toFloat())), p, p + Offset(-2.dp.toPx(), 8.dp.toPx()), 1.6.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
