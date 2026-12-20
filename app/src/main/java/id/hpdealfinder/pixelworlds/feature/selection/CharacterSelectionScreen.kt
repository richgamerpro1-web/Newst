package id.hpdealfinder.pixelworlds.feature.selection

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelworlds.content.worlds.Worlds
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.renderer.LocalSpriteLoader
import id.hpdealfinder.pixelworlds.core.renderer.SpriteSheetLoader
import id.hpdealfinder.pixelworlds.data.character.Characters
import id.hpdealfinder.pixelworlds.data.settings.AppSettings
import id.hpdealfinder.pixelworlds.data.settings.SettingsStore
import id.hpdealfinder.pixelworlds.placeholder.PlaceholderSpriteFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun CharacterSelectionScreen(
    settingsStore: SettingsStore,
    onSelectWorld: (String) -> Unit,
    onOpenLab: (String) -> Unit
) {
    val settings by settingsStore.settings.collectAsState(initial = AppSettings())
    val context = LocalContext.current
    val fallbackLoader = remember(context) { SpriteSheetLoader(context) }
    val spriteLoader = LocalSpriteLoader.current ?: fallbackLoader

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1018))
    ) {
        Text(
            text = "13 HEROES · VISITED ${settings.visitedWorlds.size}/13",
            color = Color(0xFF7AE2FF),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 164.dp),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(Characters.all, key = { it.id }) { character ->
                val world = Worlds.forCharacter(character.id)
                val visited = world.id in settings.visitedWorlds
                CharacterRosterCard(
                    character = character,
                    worldName = world.displayName,
                    accent = world.paletteAccent,
                    visited = visited,
                    spriteLoader = spriteLoader,
                    onClick = { onSelectWorld(character.id) },
                    onOpenLab = { onOpenLab(character.id) }
                )
            }
        }
    }
}

@Composable
private fun CharacterRosterCard(
    character: CharacterDefinition,
    worldName: String,
    accent: Int,
    visited: Boolean,
    spriteLoader: SpriteSheetLoader,
    onClick: () -> Unit,
    onOpenLab: () -> Unit
) {
    val idleAnim = character.animations.getValue(AnimationState.IDLE)
    val sheet by produceState<Bitmap?>(
        initialValue = spriteLoader.get(idleAnim.spriteSheetKey),
        key1 = character.id
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                spriteLoader.loadOrPlaceholder(idleAnim.spriteSheetKey) {
                    PlaceholderSpriteFactory.generate(idleAnim, character.paletteHash)
                }
            }
        }
    }
    val paint = remember {
        Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            isDither = false
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF171A26)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_hero_${character.id}")
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(
                            Color(character.paletteHash or 0xFF000000.toInt()).copy(alpha = 0.2f),
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = sheet
                    if (bmp != null) {
                        Canvas(modifier = Modifier.size(60.dp)) {
                            val src = Rect(0, 0, idleAnim.frameWidth, idleAnim.frameHeight)
                            val dst = Rect(0, 0, size.width.roundToInt(), size.height.roundToInt())
                            drawContext.canvas.nativeCanvas.drawBitmap(bmp, src, dst, paint)
                        }
                    }
                }
                if (visited) {
                    Surface(
                        color = Color(0xFF1F4E3D),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "VISITED",
                            color = Color(0xFF8FF5C5),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = character.provisionalName,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = worldName,
                color = Color(accent or 0xFF000000.toInt()),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${character.anchorType.name} · 5/5 ANIM",
                color = Color(0xFF9EA8BC),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_open_world_${character.id}")
                ) {
                    Text("WORLD", color = Color(0xFF7AE2FF), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                TextButton(
                    onClick = onOpenLab,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_open_lab_${character.id}")
                ) {
                    Text("LAB", color = Color(0xFFFFD166), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }
    }
}
