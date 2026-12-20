package id.hpdealfinder.pixelworlds.feature.characterworld

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PhotoModeHud(
    paused: Boolean,
    hudHidden: Boolean,
    onTogglePause: () -> Unit,
    onStepFrame: () -> Unit,
    onToggleHideHud: () -> Unit,
    onCapture: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xCC0D1018),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (hudHidden) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onToggleHideHud,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_photo_show_hud")
                ) {
                    Text("HUD", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_photo_pause")
                ) {
                    Text(if (paused) "PLAY" else "PAUSE", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                OutlinedButton(
                    onClick = onStepFrame,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_photo_step")
                ) {
                    Text("+1F", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                OutlinedButton(
                    onClick = onToggleHideHud,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_photo_hide_hud")
                ) {
                    Text("HIDE", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                Button(
                    onClick = onCapture,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7AE2FF), contentColor = Color(0xFF0E1018)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_photo_save")
                ) {
                    Text("SAVE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("btn_photo_exit")
                ) {
                    Text("X", color = Color(0xFFFF9070), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }
    }
}
