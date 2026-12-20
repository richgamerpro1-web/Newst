package id.hpdealfinder.pixelworlds.feature.notices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
fun ThirdPartyNoticesScreen(onBack: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0E1018),
        contentColor = Color.White
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_notices_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke Pengaturan",
                        tint = Color.White
                    )
                }
                Text(
                    text = "THIRD-PARTY NOTICES",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    NoticeCard(
                        title = "Pixel VFX Codex (888wing/pixel-vfx-codex)",
                        license = "MIT License + nested MIT (00GameDevs, pixel-plays / Amir Mushich)",
                        body = "Deterministic seeded PRNG, object-pooled particle engine, ordered Bayer dithering, PxfxTiming 7-beat curves, VfxKit modules, Armory jagged tiered strokes, and Crowd wave formations — ported natively to Kotlin & Compose Canvas."
                    )
                }
                item {
                    NoticeCard(
                        title = "Jeff FX Forge (jeffstudio-dev/Jeff-FX-forge)",
                        license = "MIT License + CC0 1.0 (nested: pixelfx, Sprite Fusion, Hollow Crown)",
                        body = "Procedural VFX preset export JSON schema (JeffFxPreset), Aseprite JSON array metadata exporter (AsepriteSheet), and procedural pixel palette helpers."
                    )
                }
                item {
                    NoticeCard(
                        title = "Animated-DesignsP1 (shivas1432/Animated-DesignsP1)",
                        license = "MIT License",
                        body = "Native Jetpack Compose behavioural interaction math in InteractionPatterns (staggered reveal, whole-pixel press offset, deterministic glitch offset, loading strip cells, and snapped sliders). Zero HTML, CSS, or JS bundled."
                    )
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Semua sprite karakter dimuat lokal dari assets/atlas/char_01..char_13.png dan dirender tanpa smoothing (nearest-neighbor).",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFB8C0D0)
                    )
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(title: String, license: String, body: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF171A26)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = Color(0xFF7AE2FF)
            )
            Text(
                text = license,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = Color(0xFFFFD166)
            )
            Text(
                text = body,
                fontSize = 12.sp,
                color = Color(0xFFD6DCE8)
            )
        }
    }
}
