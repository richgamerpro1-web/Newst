package id.hpdealfinder.pixelworlds.feature.characterworld

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CameraMode

@Composable
fun CharacterWorldTopBar(
    title: String,
    cameraMode: CameraMode,
    onBack: () -> Unit,
    onToggleCamera: () -> Unit,
    onReset: () -> Unit,
    onOpenChallenge: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenPhotoMode: () -> Unit
) {
    Surface(
        color = Color(0xCC0D1018),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_world_back")
                ) {
                    Text("<", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(
                    onClick = onToggleCamera,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_world_camera")
                ) {
                    Text(
                        if (cameraMode == CameraMode.TWO_D) "2D" else "2.5D",
                        color = Color(0xFF7AE2FF),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                TextButton(
                    onClick = onOpenChallenge,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_world_challenge")
                ) {
                    Text("PLAY", color = Color(0xFFFFD166), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                TextButton(
                    onClick = onOpenLab,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_world_lab")
                ) {
                    Text("LAB", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                TextButton(
                    onClick = onOpenPhotoMode,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_world_photo")
                ) {
                    Text("CAM", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                TextButton(
                    onClick = onReset,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_world_reset")
                ) {
                    Text("RST", color = Color(0xFFFF9070), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun CharacterWorldActionStrip(
    currentState: AnimationState,
    accentColour: Int,
    modifier: Modifier = Modifier,
    onAction: (AnimationState) -> Unit
) {
    Surface(
        color = Color(0xCC0D1018),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                AnimationState.MOVEMENT to "MOVE",
                AnimationState.ATTACK to "ATK",
                AnimationState.SPECIAL to "SPEC",
                AnimationState.ULTIMATE to "ULT"
            ).forEach { (state, label) ->
                val selected = currentState == state
                if (selected) {
                    Button(
                        onClick = { onAction(state) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(accentColour or 0xFF000000.toInt()),
                            contentColor = Color(0xFF0E1018)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_action_${state.name.lowercase()}")
                    ) {
                        Text(label, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onAction(state) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_action_${state.name.lowercase()}")
                    ) {
                        Text(label, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun WorldTutorialHintBar(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xDD171C2B),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Tap = ATK • 2x Tap = SPEC • Tahan = ULT • Geser = Gerak",
                color = Color(0xFFE5ECFF),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .testTag("btn_dismiss_world_tutorial")
            ) {
                Text("OK", color = Color(0xFF7AE2FF), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }
    }
}
