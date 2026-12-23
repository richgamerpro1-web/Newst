package id.hpdealfinder.ui.music

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.hpdealfinder.music.audio.EqChain
import id.hpdealfinder.music.audio.EqParams
import id.hpdealfinder.music.audio.EqPreset
import id.hpdealfinder.music.audio.MusicAudio
import id.hpdealfinder.music.audio.SleepMode
import id.hpdealfinder.music.audio.SleepTimer
import id.hpdealfinder.music.audio.SoundSettings
import id.hpdealfinder.ui.motion.rememberReduceMotion
import id.hpdealfinder.ui.motion.rememberSteppedPhase
import id.hpdealfinder.ui.motion.rememberTapHaptic
import id.hpdealfinder.ui.motion.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Lembar yang naik dari bawah di dalam layar musik ([heightFraction] null = setinggi isinya). Geser pegangannya ke bawah, ketuk area gelap, atau Kembali untuk menutup. */
@Composable
internal fun BoxScope.MusicSheet(visible: Boolean, onClose: () -> Unit, heightFraction: Float? = 0.82f, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Tutup panel", onClick = onClose
            )
        )
    }
    AnimatedVisibility(
        visible,
        enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 380f)) { it },
        exit = slideOutVertically(tween(220)) { it },
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        val scope = rememberCoroutineScope()
        val drag = remember { Animatable(0f) }
        val close by rememberUpdatedState(onClose)
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .then(if (heightFraction != null) Modifier.fillMaxHeight(heightFraction) else Modifier)
                .graphicsLayer { translationY = drag.value }
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1C1F2D), Color(0xFF0E1018))))
                // Sentuhan di lembar tidak boleh menembus ke area gelap di belakangnya.
                .pointerInput(Unit) {}
                .navigationBarsPadding()
                .testTag("music_sheet")
        ) {
            Box(
                Modifier.fillMaxWidth().height(26.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (drag.value > 90.dp.toPx()) close() else scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f)) }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f) } }
                    ) { change, dy ->
                        change.consume()
                        scope.launch { drag.snapTo((drag.value + dy).coerceAtLeast(0f)) }
                    }
                },
                contentAlignment = Alignment.Center
            ) { Box(Modifier.size(width = 42.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f))) }
            content()
        }
    }
}

@Composable
internal fun SheetTitle(title: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 22.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = MusicColors.Text, fontSize = 21.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Panel suara: equalizer, bas, tempo, nada, dan suara alam di bawah lagu. Semua langsung terdengar. */
@Composable
internal fun SoundPanel(sound: SoundSettings, endless: Boolean, accent: Color, update: ((SoundSettings) -> SoundSettings) -> Unit = MusicAudio::update) {
    SheetTitle("Suara") {
        val changed = sound.eqOn || sound.bass > 0f || sound.tempoChanged || sound.skipSilence
        if (changed) TextButton(onClick = { update { it.copy(eqOn = false, gains = EqParams.FLAT, bass = 0f, speed = 1f, semitones = 0, skipSilence = false) } }) {
            Text("Kembalikan", color = MusicColors.TextDim)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SwitchRow("Equalizer", if (sound.eqOn) EqPreset.of(sound.gains)?.label ?: "Racikan sendiri" else "Mati", sound.eqOn, accent, "music_eq_switch") { on -> update { it.copy(eqOn = on) } }
        EqEditor(sound, accent, Modifier.padding(horizontal = 18.dp)) { band, db ->
            update { it.copy(eqOn = true, gains = it.gains.toMutableList().apply { this[band] = db }) }
        }
        Spacer(Modifier.height(12.dp))
        ChoiceRow(EqPreset.entries, if (sound.eqOn) EqPreset.of(sound.gains) else null, { it.label }, { p -> update { it.copy(eqOn = true, gains = p.gains) } }, accent = accent)
        ValueSlider("Penguat bas", if (sound.bass < 0.5f) "Mati" else "+${sound.bass.roundToInt()} dB", sound.bass, 0f..EqParams.MAX_DB, accent) { v ->
            update { it.copy(bass = v.roundToInt().toFloat(), eqOn = it.eqOn || v >= 0.5f) }
        }

        Column(Modifier.alpha(if (endless) 0.45f else 1f)) {
            ValueSlider("Tempo", "${"%.2f".format(sound.speed).replace('.', ',')}x", sound.speed, 0.5f..2f, accent, enabled = !endless) { v -> update { it.withSpeed(v) } }
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Nada", color = MusicColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (sound.semitones == 0) "Asli" else "${signed(sound.semitones)} seminada", color = MusicColors.TextDim, fontSize = 12.5.sp)
                }
                StepButton("-", "Turunkan nada", !endless && sound.semitones > -6) { update { it.copy(semitones = it.semitones - 1) } }
                Spacer(Modifier.width(8.dp))
                StepButton("+", "Naikkan nada", !endless && sound.semitones < 6) { update { it.copy(semitones = it.semitones + 1) } }
            }
        }
        if (endless) Text("Tempo dan nada tidak berlaku untuk siaran langsung.", color = MusicColors.TextFaint, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp))
        SwitchRow("Lewati jeda hening", "Bagian kosong di awal, tengah, dan akhir lagu dilompati", sound.skipSilence, accent, "music_skip_silence", enabled = !endless) { on ->
            update { it.copy(skipSilence = on) }
        }
        SwitchRow("Suara alam di bawah lagu", sound.ambientSummary ?: "Pilih suaranya di Suara tenang", sound.ambientOverMusic, accent, "music_ambient_under") { on ->
            update { it.copy(ambientOverMusic = on) }
        }
    }
}

private fun signed(n: Int) = if (n > 0) "+$n" else "$n"

@Composable
internal fun SwitchRow(title: String, subtitle: String, checked: Boolean, accent: Color, tag: String, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val haptic = rememberTapHaptic()
    Row(
        Modifier.fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Switch) { haptic(); onChange(it) }
            .testTag(tag).alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MusicColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MusicColors.TextDim, fontSize = 12.5.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked, onCheckedChange = null, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White, uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
                uncheckedThumbColor = MusicColors.TextDim, uncheckedBorderColor = Color.Transparent)
        )
    }
}

@Composable
private fun StepButton(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    val haptic = rememberTapHaptic()
    Box(
        Modifier.size(44.dp).alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.10f))
            .clickable(enabled = enabled, onClickLabel = label) { haptic(); onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { Text(sign, color = MusicColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun ValueSlider(title: String, value: String, position: Float, range: ClosedFloatingPointRange<Float>, accent: Color, enabled: Boolean = true, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = MusicColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(value, color = MusicColors.TextDim, style = TextStyle(fontSize = 13.sp).tabularNumbers())
        }
        Slider(
            position, onChange, valueRange = range, enabled = enabled,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.semantics { contentDescription = title }
        )
    }
}

/** Frekuensi di posisi mendatar [x] (0..1): pita ke-i tepat berada di tengah kolom ke-i. */
internal fun eqHzAt(x: Float): Float {
    val hz = EqParams.BANDS_HZ
    val p = (x * hz.size - 0.5f)
    val i = p.toInt().coerceIn(0, hz.size - 2)
    val a = ln(hz[i]); val b = ln(hz[i + 1])
    return Math.E.toFloat().pow(a + (b - a) * (p - i))
}

/** Kurva equalizer yang bisa ditarik langsung. Garisnya dihitung dari filter yang benar-benar dipakai. */
@Composable
private fun EqEditor(sound: SoundSettings, accent: Color, modifier: Modifier, onGain: (Int, Float) -> Unit) {
    val points = 56
    val curve = remember(sound.gains, sound.bass) {
        val chain = EqChain.build(EqParams(true, sound.gains, sound.bass), 44_100)
        FloatArray(points) { chain.responseDb(eqHzAt(it / (points - 1f))) }
    }
    val live = animateFloatAsState(if (sound.eqOn) 1f else 0.35f, tween(250), label = "eqOn")
    val set by rememberUpdatedState(onGain)
    val gains by rememberUpdatedState(sound.gains)
    val haptic = rememberTapHaptic()
    val span = EqParams.MAX_DB + 4f
    GlassSurface(modifier.fillMaxWidth().height(188.dp)) {
        Canvas(Modifier.fillMaxSize().padding(bottom = 24.dp)) {
            val mid = size.height / 2
            fun y(db: Float) = mid - (db / span).coerceIn(-1f, 1f) * mid
            for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
                drawLine(Color.White.copy(alpha = if (db == 0f) 0.18f else 0.06f), Offset(0f, y(db)), Offset(size.width, y(db)), 1.dp.toPx())
            }
            val line = Path()
            for (i in 0 until points) {
                val px = size.width * i / (points - 1)
                if (i == 0) line.moveTo(px, y(curve[i])) else line.lineTo(px, y(curve[i]))
            }
            val fill = Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
            drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.40f), Color.Transparent)), alpha = live.value)
            drawPath(line, accent, alpha = live.value, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Row(Modifier.fillMaxSize()) {
            EqParams.BAND_LABELS.forEachIndexed { band, label ->
                val gain = sound.gains.getOrElse(band) { 0f }
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .semantics {
                            contentDescription = "Pita $label"
                            stateDescription = "${signed(gain.roundToInt())} dB"
                            progressBarRangeInfo = ProgressBarRangeInfo(gain, -EqParams.MAX_DB..EqParams.MAX_DB, 23)
                            setProgress { v -> set(band, v.roundToInt().toFloat().coerceIn(-EqParams.MAX_DB, EqParams.MAX_DB)); true }
                        }
                        .testTag("music_eq_$band")
                        .pointerInput(band) {
                            var db = 0f
                            detectVerticalDragGestures(onDragStart = { db = gains.getOrElse(band) { 0f } }) { change, dy ->
                                change.consume()
                                val before = gains.getOrElse(band) { 0f }
                                db = (db - dy / ((size.height - 24.dp.toPx()) / 2) * span).coerceIn(-EqParams.MAX_DB, EqParams.MAX_DB)
                                // Menempel di nol supaya mudah dikembalikan ke posisi asal.
                                val next = if (abs(db) < 0.7f) 0f else (db * 2).roundToInt() / 2f
                                if (next != before) {
                                    if (next == 0f || abs(next) == EqParams.MAX_DB) haptic()
                                    set(band, next)
                                }
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxWidth().weight(1f)) {
                        val y = size.height / 2 * (1f - gain / span)
                        val c = Offset(size.width / 2, y)
                        drawLine(Color.White.copy(alpha = 0.10f), Offset(c.x, 0f), Offset(c.x, size.height), 1.dp.toPx())
                        drawCircle(accent.copy(alpha = 0.35f * live.value), 15.dp.toPx(), c)
                        drawCircle(Color.White, 8.dp.toPx(), c)
                    }
                    Text(label, color = MusicColors.TextDim, fontSize = 11.sp, modifier = Modifier.height(24.dp).align(Alignment.CenterHorizontally))
                }
            }
        }
    }
}

// =====================================================================================================
// Timer tidur
// =====================================================================================================

/** Teks sisa waktu timer, diperbarui sendiri; null = timer mati. */
@Composable
internal fun sleepLabel(mode: SleepMode?): String? = when (mode) {
    null -> null
    SleepMode.EndOfTrack -> "Akhir lagu ini"
    is SleepMode.At -> {
        val text by produceState(SleepTimer.leftText(mode.elapsedMs - SystemClock.elapsedRealtime()), mode) {
            while (true) {
                val left = mode.elapsedMs - SystemClock.elapsedRealtime()
                value = SleepTimer.leftText(left)
                delay(if (left > 65_000L) 5_000L else 500L)
            }
        }
        text
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepPanel(endless: Boolean, accent: Color) {
    val mode by SleepTimer.mode.collectAsStateWithLifecycle()
    val left = sleepLabel(mode)
    SheetTitle("Timer tidur") {
        if (mode != null) TextButton(onClick = SleepTimer::cancel) { Text("Matikan", color = MusicColors.Danger) }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SleepingMoon(active = mode != null, accent = accent, modifier = Modifier.size(104.dp))
            Spacer(Modifier.width(18.dp))
            Column {
                Text(left?.let { if (mode is SleepMode.At) "Berhenti $it" else "Berhenti di akhir lagu ini" } ?: "Musik berhenti sendiri", color = MusicColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Suaranya mengecil pelan di 20 detik terakhir, jadi tidak membuat kaget.", color = MusicColors.TextDim, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in listOf(10, 15, 30, 45, 60, 90)) ChoiceChip("$m menit", false, { SleepTimer.start(m) }, accent = accent)
            if (!endless) ChoiceChip("Akhir lagu ini", mode is SleepMode.EndOfTrack, SleepTimer::atEndOfTrack, accent = accent, icon = MusicIcons.Disc)
        }
    }
}

/** Bulan yang mengantuk: bintang berkelip dan huruf Z melayang selama timer aktif. */
@Composable
private fun SleepingMoon(active: Boolean, accent: Color, modifier: Modifier) {
    val reduceMotion = rememberReduceMotion()
    val phase = if (active && !reduceMotion) rememberSteppedPhase(periodMs = 6_000, fps = 20) else null
    Canvas(modifier) {
        val t = phase?.value ?: 0f
        val r = size.minDimension * 0.30f
        val c = Offset(size.width * 0.42f, size.height * 0.56f + sin(t * 6.283f) * 3.dp.toPx())
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent), c, r * 2.1f), r * 2.1f, c)
        val moon = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(c, r))
        }
        val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * 0.55f, -r * 0.35f), r * 0.86f)) }
        drawPath(Path().apply { op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference) }, Color(0xFFFFE9B0))
        for (i in 0 until 6) {
            val a = 0.35f + 0.65f * abs(sin(t * 6.283f * 2 + i * 1.7f))
            drawCircle(Color.White.copy(alpha = a * 0.8f), (1.2f + i % 3).dp.toPx() * 0.8f, Offset(size.width * (0.08f + 0.17f * i), size.height * (0.12f + 0.09f * ((i * 5) % 4))))
        }
        if (active) for (i in 0 until 3) {
            val k = ((t * 2 + i / 3f) % 1f)
            val s = size.minDimension * (0.05f + 0.06f * k)
            val o = Offset(size.width * (0.62f + 0.22f * k), size.height * (0.52f - 0.42f * k))
            val z = Path().apply { moveTo(o.x, o.y); lineTo(o.x + s, o.y); lineTo(o.x, o.y + s); lineTo(o.x + s, o.y + s) }
            drawPath(z, Color.White.copy(alpha = sin(k * 3.1416f)), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
