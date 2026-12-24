package id.hpdealfinder.pixelworlds.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.core.performance.QualityMode
import id.hpdealfinder.pixelworlds.data.character.Characters
import id.hpdealfinder.pixelworlds.data.settings.AppSettings
import id.hpdealfinder.pixelworlds.data.settings.SettingsStore
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settingsStore: SettingsStore,
    governor: PerformanceGovernor,
    onOpenNotices: () -> Unit
) {
    val settings by settingsStore.settings.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1018))
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = Color(0xFF171A26),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("AKSESIBILITAS & EFEK", color = Color(0xFF7AE2FF), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                SettingToggle("Reduced Motion", settings.reducedMotion, "toggle_reduced_motion") {
                    scope.launch { settingsStore.setReducedMotion(it) }
                }
                SettingToggle("Screen Shake", settings.screenShake, "toggle_screen_shake") {
                    scope.launch { settingsStore.setScreenShake(it) }
                }
                SettingToggle("Flash Reduction", settings.flashReduction, "toggle_flash_reduction") {
                    scope.launch { settingsStore.setFlashReduction(it) }
                }
                SettingToggle("Haptics", settings.haptics, "toggle_haptics") {
                    scope.launch { settingsStore.setHaptics(it) }
                }
                SettingToggle("High Contrast", settings.highContrast, "toggle_high_contrast") {
                    scope.launch { settingsStore.setHighContrast(it) }
                }
                SettingToggle("Debug Overlay", settings.debugOverlay, "toggle_debug_overlay") {
                    scope.launch { settingsStore.setDebugOverlay(it) }
                }
            }
        }

        Surface(
            color = Color(0xFF171A26),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PERFORMA · FPS LIMIT ${settings.fpsLimit}", color = Color(0xFFFFD166), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QualityMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.qualityMode == mode.name,
                            onClick = {
                                scope.launch { settingsStore.setQualityMode(mode.name) }
                                governor.forceMode(mode)
                            },
                            label = { Text(mode.name, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chip_quality_${mode.name.lowercase()}")
                        )
                    }
                }
                Slider(
                    value = settings.fpsLimit.toFloat(),
                    onValueChange = { val fps = it.toInt().coerceIn(24, 60); scope.launch { settingsStore.setFpsLimit(fps) } },
                    valueRange = 24f..60f,
                    modifier = Modifier.testTag("slider_fps_limit")
                )
            }
        }

        Surface(
            color = Color(0xFF171A26),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("MASTERY & PROGRES", color = Color(0xFF8FF5C5), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Worlds dikunjungi: ${settings.visitedWorlds.size} / ${Characters.all.size}", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Text("Objek rahasia/interaksi ditemukan: ${settings.foundInteractions.size}", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Text("Animasi disaksikan: ${settings.seenAnimations.size}", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(2.dp))
        OutlinedButton(
            onClick = onOpenNotices,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("btn_open_notices")
        ) {
            Text("THIRD-PARTY NOTICES & LICENSES", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingToggle(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
