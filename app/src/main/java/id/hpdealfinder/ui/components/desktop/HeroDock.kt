package id.hpdealfinder.ui.components.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.hpdealfinder.pixelengine.data.AtlasLayout
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.theme.LocalMallHuntColors
import kotlin.math.roundToInt

/** Yang ditampilkan dan bisa dilakukan toolbar hero. */
internal class HeroDockState(
    val heroId: Int,
    val heroName: String,
    /** Keterangan tambahan: malam atau hemat baterai. */
    val note: String?,
    val mode: DesktopMode,
    val crowd: Int,
    val onMode: () -> Unit,
    val onCrowd: () -> Unit,
    val onAssemble: () -> Unit,
    val onOpenPixelWorlds: () -> Unit,
)

/**
 * Toolbar hero: tombol bulat bergambar wajah hero hari ini. Ditekan, terbuka daftar pilihan di atasnya.
 * Warnanya permukaan biasa, bukan kaca, supaya tidak menambah pekerjaan blur saat feed digulir.
 */
@Composable
internal fun HeroDock(
    state: HeroDockState,
    sprites: HeroSprites?,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    menuModifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val hairline = BorderStroke(0.6.dp, LocalMallHuntColors.current.hairline)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn() + scaleIn(initialScale = 0.9f, transformOrigin = TransformOrigin(0f, 1f)),
            exit = fadeOut() + scaleOut(targetScale = 0.9f, transformOrigin = TransformOrigin(0f, 1f)),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.elevatedBackground,
                contentColor = colors.content,
                border = hairline,
                shadowElevation = 6.dp,
                modifier = menuModifier.width(232.dp).heightIn(max = 320.dp).testTag("hero_dock_menu"),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text(
                            text = "Hero hari ini: ${state.heroName}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.note != null) {
                            Text(
                                text = state.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryContent,
                            )
                        }
                    }
                    DockRow(MhIcons.Repeat, "Gerakan", state.mode.label, "hero_dock_mode", state.onMode)
                    DockRow(
                        icon = MhIcons.Person,
                        label = "Jumlah hero",
                        value = if (state.crowd == 0) "Sembunyi" else state.crowd.toString(),
                        tag = "hero_dock_crowd",
                        onClick = state.onCrowd,
                    )
                    if (state.crowd > 0) DockRow(MhIcons.Bolt, "Kumpul!", null, "hero_dock_assemble", state.onAssemble)
                    DockRow(MhIcons.Public, "Pixel Worlds", null, "btn_open_pixel_worlds", state.onOpenPixelWorlds)
                }
            }
        }
        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = colors.elevatedBackground,
            contentColor = colors.content,
            border = hairline,
            shadowElevation = 4.dp,
            modifier = buttonModifier
                .size(DOCK_SIZE)
                .semantics { contentDescription = if (open) "Tutup toolbar hero" else "Buka toolbar hero" }
                .testTag("hero_dock_toggle"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (open || sprites == null) {
                    Icon(if (open) MhIcons.Close else MhIcons.Person, contentDescription = null, modifier = Modifier.size(20.dp))
                } else {
                    HeroFace(state.heroId, sprites, Modifier.size(DOCK_SIZE).clip(CircleShape))
                }
            }
        }
    }
}

@Composable
private fun DockRow(icon: ImageVector, label: String, value: String?, tag: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp)
            .testTag(tag),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = GlasmioTheme.colors.accent,
                maxLines = 1,
            )
        }
    }
}

/** Kepala hero dari sprite aslinya, diperbesar dengan kelipatan bulat supaya pikselnya tetap tajam. */
@Composable
private fun HeroFace(heroId: Int, sprites: HeroSprites, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val look = DesktopHeroLooks.of(heroId)
        val strip = look.idle
        val image = (if (strip != null) sprites.strips[strip.res] else sprites.atlas["char_%02d".format(heroId)]) ?: return@Canvas
        val w = strip?.frameWidth ?: AtlasLayout.CELL
        val h = strip?.frameHeight ?: AtlasLayout.CELL
        val k = density.roundToInt().coerceAtLeast(1)
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(w, h),
            dstOffset = IntOffset(
                (size.width / 2f).roundToInt() - (look.headX - (strip?.dx ?: 0)) * k,
                (size.height / 2f).roundToInt() - (look.headY - (strip?.dy ?: 0)) * k
            ),
            dstSize = IntSize(w * k, h * k),
            filterQuality = FilterQuality.None,
        )
    }
}

internal val DOCK_SIZE = 44.dp
