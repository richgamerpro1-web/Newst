package id.hpdealfinder.ui.glasmio

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import id.hpdealfinder.ui.motion.LocalAmbientPaused
import kotlinx.coroutines.delay
import kotlin.math.min

/**
 * Shared live-backdrop state for Glasmio liquid glass surfaces.
 * Separates sampledContent (the scrolling feed) from overlayContent (floating glass bars & pills)
 * so glass panels sample real blurred & refracted pixels underneath without draw recursion.
 */
@Stable
class GlasmioBackdropState(
    val layer: GraphicsLayer
) {
    var rootOrigin by mutableStateOf(Offset.Zero)
    var sourceRevision by mutableLongStateOf(0L)
        private set

    private var revisionCounter = 0L

    /**
     * Minta permukaan kaca mengambil ulang isi feed. Aman dipanggil dari fase draw: state hanya DITULIS,
     * tidak dibaca. `sourceRevision++` di draw juga membaca state itu, sehingga feed membatalkan
     * gambarnya sendiri dan blur dihitung ulang di setiap frame tanpa henti.
     */
    fun requestGlassRefresh() {
        revisionCounter++
        sourceRevision = revisionCounter
    }
}

/**
 * Isi feed (item LazyColumn, gambar) punya layer sendiri, jadi bisa berubah tanpa menggambar ulang wadahnya.
 * Jeda ini membuat kaca tetap menyusul perubahan seperti itu, juga saat "Hapus animasi" aktif.
 */
private const val GLASS_HEARTBEAT_MS = 500L

val LocalGlasmioBackdrop = staticCompositionLocalOf<GlasmioBackdropState?> { null }

@Composable
fun GlasmioBackdropHost(
    modifier: Modifier = Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit
) {
    val sharedLayer = rememberGraphicsLayer()
    val backdropState = remember(sharedLayer) { GlasmioBackdropState(sharedLayer) }

    // Feed bergulir: kaca ikut disegarkan di frame yang sama.
    val refreshOnScroll = remember(backdropState) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed != Offset.Zero) backdropState.requestGlassRefresh()
                return Offset.Zero
            }
        }
    }
    val paused = LocalAmbientPaused.current
    val appearance = GlasmioTheme.appearance
    val sampled = appearance.usesBackdrop
    LaunchedEffect(backdropState, paused, sampled) {
        if (paused || !sampled) return@LaunchedEffect
        while (true) {
            withInfiniteAnimationFrameMillis { }
            backdropState.requestGlassRefresh()
            delay(GLASS_HEARTBEAT_MS)
        }
    }

    CompositionLocalProvider(LocalGlasmioBackdrop provides backdropState) {
        Box(modifier = modifier) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        if (backdropState.rootOrigin != pos) {
                            backdropState.rootOrigin = pos
                        }
                    }
                    .nestedScroll(refreshOnScroll)
                    // Layer terpisah untuk feed & overlay: menggambar ulang kaca tidak ikut merekam ulang feed.
                    .graphicsLayer()
                    .drawWithContent {
                        if (!sampled) {
                            // Tidak ada kaca yang mengambil isi feed: gambar langsung tanpa salinan.
                            drawContent()
                            return@drawWithContent
                        }
                        sharedLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(sharedLayer)
                        backdropState.requestGlassRefresh()
                    }
            ) {
                CompositionLocalProvider(LocalAmbientPaused provides (paused || appearance.liteMode)) {
                    sampledContent()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(),
                content = overlayContent
            )
        }
    }
}

/**
 * Isi sebuah panel kaca. Kontrol kaca di dalamnya (tombol, kolom cari) cukup digambar sebagai lapisan bening di atas
 * panel, karena feed di belakangnya sudah diburamkan oleh panel itu. Tanpa ini setiap kontrol menggambar dan
 * memburamkan feed sekali lagi di setiap frame scroll.
 */
@Composable
fun GlassPanelContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlasmioBackdrop provides null, content = content)
}

/**
 * AGSL Liquid Glass lens refraction + subtle edge chromatic dispersion shader (API 33+).
 * Ported in spirit from Glasmio's NativeGlassRefraction & GlassSdf formulas.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float cornerRadius;
uniform float refractionStrength;
uniform float edgeThickness;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(resolution * 0.5, float2(1.0));
    float r = min(cornerRadius, min(halfSize.x, halfSize.y));
    float2 centered = fragCoord - halfSize;
    float sdf = sdRoundedBox(centered, halfSize, r);

    if (sdf > 1.0) {
        return content.eval(fragCoord);
    }

    float innerDist = max(-sdf, 0.0);
    float edgeBand = 1.0 - smoothstep(0.0, max(edgeThickness, 1.0), innerDist);

    float2 normDir = length(centered) > 0.001 ? normalize(centered) : float2(0.0, -1.0);
    float2 refractOffset = normDir * (edgeBand * edgeBand * refractionStrength);

    float chroma = edgeBand * refractionStrength * 0.22;
    half4 cR = content.eval(clamp(fragCoord - refractOffset - normDir * chroma, float2(0.0), resolution));
    half4 cG = content.eval(clamp(fragCoord - refractOffset, float2(0.0), resolution));
    half4 cB = content.eval(clamp(fragCoord - refractOffset + normDir * chroma, float2(0.0), resolution));

    half4 refracted = half4(cR.r, cG.g, cB.b, cG.a);

    float topRim = clamp(-normDir.y * 0.5 + 0.5, 0.0, 1.0) * edgeBand;
    refracted.rgb += half3(topRim * 0.08);
    return refracted;
}
"""

@RequiresApi(Build.VERSION_CODES.S)
private fun createBlurRenderEffect(radiusPx: Float): AndroidRenderEffect? {
    if (radiusPx <= 0.5f) return null
    return runCatching {
        AndroidRenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    }.getOrNull()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createLiquidGlassRenderEffect(
    blurRadiusPx: Float,
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    refractionStrengthPx: Float,
    edgeThicknessPx: Float
): AndroidRenderEffect? {
    return runCatching {
        val blur = AndroidRenderEffect.createBlurEffect(
            blurRadiusPx.coerceAtLeast(1f),
            blurRadiusPx.coerceAtLeast(1f),
            Shader.TileMode.CLAMP
        )
        val shader = RuntimeShader(LIQUID_GLASS_AGSL).apply {
            setFloatUniform("resolution", widthPx.coerceAtLeast(2f), heightPx.coerceAtLeast(2f))
            setFloatUniform("cornerRadius", cornerRadiusPx.coerceAtLeast(1f))
            setFloatUniform("refractionStrength", refractionStrengthPx)
            setFloatUniform("edgeThickness", edgeThicknessPx.coerceAtLeast(2f))
        }
        val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        AndroidRenderEffect.createChainEffect(lensEffect, blur)
    }.getOrNull()
}

/**
 * Applies Glasmio Liquid Glass material to any composable surface with cached RenderEffect/Path/Brushes
 * so scrolling never compiles shaders or allocates RenderEffects per frame.
 */
fun Modifier.glasmioGlassSurface(
    shape: Shape,
    cornerRadiusHint: Dp = 24.dp,
    prominent: Boolean = false,
    tintColor: Color? = null,
    blurRadius: Dp = 20.dp,
    refractionStrength: Dp = 8.dp,
    elevationShadow: Boolean = true,
    backdropOverride: GlasmioBackdropState? = null
): Modifier = composed {
    val appearance = GlasmioTheme.appearance
    val colors = GlasmioTheme.colors
    val backdrop = backdropOverride ?: LocalGlasmioBackdrop.current
    val density = LocalDensity.current
    val glassLayer = rememberGraphicsLayer()

    var surfaceOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var surfaceSize by remember { mutableStateOf(Size.Zero) }

    val diffusion = appearance.resolvedGlassDiffusion
    val blurPx = with(density) {
        lerp(6.dp.toPx(), blurRadius.toPx(), 0.35f + diffusion * 0.65f).coerceAtMost(32f)
    }
    val refractPx = with(density) { refractionStrength.toPx() }
    val edgePx = with(density) { 18.dp.toPx() }
    val cornerPx = with(density) { cornerRadiusHint.toPx() }

    val baseTint = when {
        tintColor != null -> tintColor
        prominent -> colors.prominentContainer
        else -> colors.elevatedBackground
    }

    val effectiveAlpha = when {
        appearance.isSolid -> if (prominent) 0.96f else 0.98f
        prominent -> lerp(0.72f, 0.92f, diffusion)
        colors.isDark -> lerp(0.36f, 0.78f, diffusion)
        else -> lerp(0.46f, 0.86f, diffusion)
    }

    val quantizedW = surfaceSize.width.toInt()
    val quantizedH = surfaceSize.height.toInt()

    val cachedRenderEffect = remember(
        quantizedW,
        quantizedH,
        blurPx,
        cornerPx,
        refractPx,
        edgePx,
        appearance.usesRefraction,
        appearance.usesBackdropBlur
    ) {
        if (quantizedW <= 1 || quantizedH <= 1) {
            null
        } else {
            val androidEffect = when {
                appearance.usesRefraction && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    createLiquidGlassRenderEffect(
                        blurRadiusPx = blurPx,
                        widthPx = quantizedW.toFloat(),
                        heightPx = quantizedH.toFloat(),
                        cornerRadiusPx = min(cornerPx, min(quantizedW.toFloat(), quantizedH.toFloat()) * 0.5f),
                        refractionStrengthPx = refractPx,
                        edgeThicknessPx = edgePx
                    )
                }
                appearance.usesBackdropBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    createBlurRenderEffect(blurPx)
                }
                else -> null
            }
            androidEffect?.asComposeRenderEffect()
        }
    }

    val faceBrush = remember(colors.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f),
                Color.Transparent,
                Color.Black.copy(alpha = if (colors.isDark) 0.16f else 0.04f)
            )
        )
    }
    val rimBrush = remember(colors.specularTop, colors.subtleStroke, colors.specularBottom) {
        Brush.verticalGradient(
            colors = listOf(
                colors.specularTop,
                colors.subtleStroke.copy(alpha = 0.35f),
                colors.specularBottom
            )
        )
    }
    val tintFill = remember(baseTint, effectiveAlpha) { baseTint.copy(alpha = effectiveAlpha) }
    val shadowColor = remember(colors.isDark) {
        if (colors.isDark) Color.Black.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.11f)
    }

    this
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            val sz = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            if (surfaceOriginInRoot != pos) surfaceOriginInRoot = pos
            if (surfaceSize != sz) surfaceSize = sz
        }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clip = Path().apply { addOutline(outline) }
            val shadowOffsetY = 5.dp.toPx()
            val strokeStyle = Stroke(width = 1.dp.toPx())

            onDrawBehind {
                if (elevationShadow) {
                    translate(top = shadowOffsetY) {
                        drawOutline(
                            outline = outline,
                            color = shadowColor
                        )
                    }
                }

                clipPath(clip) {
                    if (backdrop != null && appearance.usesBackdrop && surfaceSize.width > 1f && surfaceSize.height > 1f) {
                        val relOffset = surfaceOriginInRoot - backdrop.rootOrigin
                        @Suppress("UNUSED_VARIABLE")
                        val rev = backdrop.sourceRevision

                        if (cachedRenderEffect != null) {
                            glassLayer.renderEffect = cachedRenderEffect
                            glassLayer.record {
                                translate(left = -relOffset.x, top = -relOffset.y) {
                                    drawLayer(backdrop.layer)
                                }
                            }
                            drawLayer(glassLayer)
                        } else {
                            translate(left = -relOffset.x, top = -relOffset.y) {
                                drawLayer(backdrop.layer)
                            }
                        }
                    }

                    drawRect(color = tintFill)
                    drawRect(brush = faceBrush)
                }

                drawOutline(
                    outline = outline,
                    brush = rimBrush,
                    style = strokeStyle
                )
            }
        }
}

/**
 * Finger-driven spring press physics + subtle directional highlight inspired by Glasmio's
 * InteractiveHighlight modifier.
 */
fun Modifier.glasmioInteractiveScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    var touchOffset by remember { mutableStateOf(Offset.Unspecified) }

    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glasmioInteractiveScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.18f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glasmioInteractiveGlow"
    )

    this
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                touchOffset = down.position
                waitForUpOrCancellation()
                isPressed = false
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (glowAlpha > 0.005f && touchOffset != Offset.Unspecified) {
                val radius = size.maxDimension * 0.65f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        center = touchOffset,
                        radius = radius.coerceAtLeast(12f)
                    ),
                    radius = radius.coerceAtLeast(12f),
                    center = touchOffset
                )
            }
        }
}
