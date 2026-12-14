package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppAppearance
import kotlin.math.abs

/**
 * Shared live backdrop state inspired by open-source Jetpack Compose Liquid Glass architectures
 * (Kyant0/AndroidLiquidGlass, Abdullajon1881/LiquidGlass, styropyr0/PrismalAGSL, chrisbanes/haze):
 *
 * The scrolling content container records itself into [graphicsLayer] once per frame via
 * [Modifier.captureLiquidBackdrop], and floating glass capsules sample that live layer offset
 * by their exact root bounds through a cached AGSL smooth-min (smin) Snell-refraction + blur GPU
 * RenderEffect pipeline.
 */
@Stable
class LiquidBackdropState(
    val graphicsLayer: GraphicsLayer
) {
    var originInRoot by mutableStateOf(Offset.Zero)
    var hasRecordedContent by mutableStateOf(false)
}

val LocalLiquidBackdrop = staticCompositionLocalOf<LiquidBackdropState?> { null }

@Composable
fun rememberLiquidBackdropState(): LiquidBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdropState(layer) }
}

/**
 * Captures the underlying scrollable UI into [state] when [enabled] is true so floating
 * Liquid Glass navigation bars, FABs, and top bar capsules genuinely refract live content beneath.
 */
fun Modifier.captureLiquidBackdrop(
    state: LiquidBackdropState?,
    enabled: Boolean
): Modifier {
    if (state == null || !enabled) return this
    return this
        .onGloballyPositioned { coords ->
            state.originInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            if (size.width >= 1f && size.height >= 1f) {
                state.graphicsLayer.record {
                    this@drawWithContent.drawContent()
                }
                state.hasRecordedContent = true
                drawLayer(state.graphicsLayer)
            } else {
                drawContent()
            }
        }
}

/**
 * Analytic Rounded-Rectangle Signed Distance Field (sdRoundedBox) + Polynomial Smooth-Min (smin)
 * Liquid Glass Specular, Lens Droplet & Caustic Overlay (Android 13+ / API 33+):
 *  - Smooth-min optical union between outer capsule and moving active droplet (smin)
 *  - Curved glass dome normals along both capsule rim and active lens droplet
 *  - Physical Fresnel directional rim highlight + subtle bottom bounce sheen
 *  - Prismatic RGB chromatic dispersion near curved glass bevels
 */
private const val LIQUID_GLASS_CAPSULE_AGSL = """
    uniform float2 resolution;
    uniform float cornerRadius;
    uniform float4 tintColor;
    uniform float4 accentColor;
    uniform float2 focalPoint;
    uniform float isDark;
    uniform float refractionIntensity;
    uniform float dropletHalfWidth;
    uniform float dropletActive;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    // Polynomial smooth-min from open-source Liquid Glass SDF shaders (Abdullajon1881 / Kyant0)
    float smin(float a, float b, float k) {
        float h = clamp(0.5 + 0.5 * (b - a) / max(k, 0.001), 0.0, 1.0);
        return mix(b, a, h) - k * h * (1.0 - h);
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = resolution * 0.5;
        float r = min(cornerRadius, min(halfSize.x, halfSize.y));
        float2 p = fragCoord - halfSize;
        float distBar = sdRoundedBox(p, halfSize, r);

        if (distBar > 0.5) {
            return half4(0.0);
        }

        // Smooth inner edge bevel profile (0 at center, 1 at rim)
        float bevelWidth = max(14.0, min(halfSize.x, halfSize.y) * 0.44);
        float edge = smoothstep(-bevelWidth, 0.0, distBar);
        float rim = smoothstep(-2.6, 0.0, distBar);

        // Analytic bevel normal approximation
        float2 n = normalize(p + float2(0.0001));
        float2 lightDir = normalize(float2(-0.52, -0.85));
        float specular = pow(max(dot(-n, lightDir), 0.0), 2.4);
        float bottomBounce = pow(max(dot(-n, float2(0.32, 0.94)), 0.0), 2.2);

        // Optional liquid glass droplet field merged smoothly with capsule via smin
        float dropletHighlight = 0.0;
        float dropletRim = 0.0;
        if (dropletActive > 0.5 && dropletHalfWidth > 4.0) {
            float2 dropletCenter = float2(focalPoint.x * resolution.x, halfSize.y);
            float2 dp = fragCoord - dropletCenter;
            float2 dropletHalf = float2(dropletHalfWidth, max(halfSize.y - 5.0, 8.0));
            float dr = min(dropletHalf.x, dropletHalf.y);
            float distDroplet = sdRoundedBox(dp, dropletHalf, dr);

            // Smooth-min liquid neck pulling light toward the moving lens
            float merged = smin(distBar, distDroplet, 12.0);
            float insideDroplet = 1.0 - smoothstep(-2.0, 2.0, distDroplet);
            float dropletBevel = smoothstep(-14.0, 0.0, distDroplet) * insideDroplet;
            dropletRim = smoothstep(-2.2, 0.5, distDroplet) * insideDroplet;

            float2 dn = normalize(dp + float2(0.0001));
            float dSpec = pow(max(dot(-dn, lightDir), 0.0), 2.0);
            float topDome = smoothstep(0.65, -0.5, dp.y / max(dropletHalf.y, 1.0));
            dropletHighlight = (insideDroplet * (0.09 + topDome * 0.10) + dropletBevel * dSpec * 0.24 + (merged < -4.0 ? 0.015 : 0.0)) * refractionIntensity;
        }

        // Interactive focal caustic shimmer following active/dragged tab pill
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float focalDist = length((uv - focalPoint) * float2(resolution.x / max(resolution.y, 1.0), 1.0));
        float caustic = exp(-focalDist * 2.6) * 0.16 * refractionIntensity;

        // Prismatic chromatic dispersion along the curved bevel rim
        float dispersionMask = (edge * (1.0 - smoothstep(-1.4, 0.2, distBar)) * 0.24 + dropletRim * 0.18) * refractionIntensity;
        float3 chroma = float3(
            smoothstep(0.0, 1.0, -n.x * 0.5 + 0.5) * dispersionMask,
            0.34 * dispersionMask,
            smoothstep(0.0, 1.0, n.x * 0.5 + 0.5) * dispersionMask
        );

        // Base frosted glass glaze + subtle top-to-bottom optical thickness gradient
        float verticalGrad = mix(1.06, 0.92, uv.y);
        float3 baseRgb = tintColor.rgb * verticalGrad;
        baseRgb = mix(baseRgb, accentColor.rgb, caustic + dropletHighlight * 0.55 + edge * 0.10);

        // Top curved highlight sheen + Fresnel rim glow + liquid droplet dome highlight
        float topSheen = smoothstep(0.46, 0.0, uv.y) * (isDark > 0.5 ? 0.13 : 0.32);
        float rimGlow = (rim * 0.38 + edge * specular * 0.30 + edge * bottomBounce * 0.12 + dropletRim * 0.26) * refractionIntensity;
        float3 finalRgb = baseRgb + float3(topSheen + rimGlow + dropletHighlight) + chroma;

        float alpha = clamp(tintColor.a + rim * 0.20 + caustic * 0.24 + dropletHighlight * 0.45, 0.0, 0.92);
        return half4(half3(finalRgb), half(alpha));
    }
"""

/**
 * Physical SDF Dome Lens Refraction & Vibrancy Shader (Android 13+ / API 33+)
 * Inspired by Kyant0/AndroidLiquidGlass and PrismalAGSL:
 *  - Evaluates rounded-rect signed distance + optional smooth-min droplet field
 *  - Computes outward surface normal via SDF gradient and applies Snell-like UV bending
 *  - Separates R / G / B channels slightly along the edge normal for subtle optical dispersion
 *  - Boosts color saturation (vibrancy) while preserving perceived luminance
 */
private const val LIQUID_BACKDROP_REFRACTION_AGSL = """
    uniform shader inputShader;
    uniform float2 resolution;
    uniform float cornerRadius;
    uniform float refractionStrength;
    uniform float chromaticSpread;
    uniform float vibrancy;
    uniform float dropletCenterX;
    uniform float dropletHalfWidth;
    uniform float dropletActive;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    float smin(float a, float b, float k) {
        float h = clamp(0.5 + 0.5 * (b - a) / max(k, 0.001), 0.0, 1.0);
        return mix(b, a, h) - k * h * (1.0 - h);
    }

    float evalField(float2 p, float2 halfSize, float r) {
        float dBar = sdRoundedBox(p, halfSize, r);
        if (dropletActive > 0.5 && dropletHalfWidth > 4.0) {
            float2 dp = p - float2((dropletCenterX - 0.5) * resolution.x, 0.0);
            float2 dHalf = float2(dropletHalfWidth, max(halfSize.y - 5.0, 8.0));
            float dr = min(dHalf.x, dHalf.y);
            float dDrop = sdRoundedBox(dp, dHalf, dr);
            return smin(dBar, dDrop, 10.0);
        }
        return dBar;
    }

    float2 sdfNormal(float2 p, float2 halfSize, float r) {
        float e = 1.25;
        float dx = evalField(p + float2(e, 0.0), halfSize, r) - evalField(p - float2(e, 0.0), halfSize, r);
        float dy = evalField(p + float2(0.0, e), halfSize, r) - evalField(p - float2(0.0, e), halfSize, r);
        return normalize(float2(dx, dy) + float2(0.0001));
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = resolution * 0.5;
        float r = min(cornerRadius, min(halfSize.x, halfSize.y));
        float2 p = fragCoord - halfSize;
        float dist = evalField(p, halfSize, r);

        float bevelWidth = max(18.0, min(halfSize.x, halfSize.y) * 0.58);
        float edge = smoothstep(-bevelWidth, 0.0, dist);
        // Spherical dome curvature factor: steeper bend near curved glass perimeter
        float domeSlope = edge * sqrt(max(0.05, 1.0 - (1.0 - edge) * (1.0 - edge)));
        float2 normal = sdfNormal(p, halfSize, r);
        float2 offset = normal * domeSlope * refractionStrength;

        float2 sampleR = clamp(fragCoord - offset * (1.0 - chromaticSpread), float2(0.5), resolution - float2(0.5));
        float2 sampleG = clamp(fragCoord - offset, float2(0.5), resolution - float2(0.5));
        float2 sampleB = clamp(fragCoord - offset * (1.0 + chromaticSpread), float2(0.5), resolution - float2(0.5));

        half4 rSample = inputShader.eval(sampleR);
        half4 gSample = inputShader.eval(sampleG);
        half4 bSample = inputShader.eval(sampleB);

        float3 rgb = float3(rSample.r, gSample.g, bSample.b);
        float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
        rgb = clamp(mix(float3(luma), rgb, vibrancy), 0.0, 1.0);

        return half4(half3(rgb), gSample.a);
    }
"""

private class CachedBlurEffectHolder {
    var lastBlurPx: Float = -1f
    var blurEffect: RenderEffect? = null
}

/**
 * High-performance AGSL Liquid Glass surface modifier (zero-recomposition draw-phase reads):
 *  - Accepts lambda providers [focalXProvider] & [refractionIntensityProvider] so drag/spring
 *    animations update strictly in the Compose Draw phase without triggering recomposition.
 *  - Caches [ShaderBrush] and [RenderEffect] blur instances across frames to avoid GC churn.
 *  - Supports smooth-min ([dropletWidthFraction]) optical lens droplets inside floating nav bars.
 */
fun Modifier.liquidGlassShaderSurface(
    shape: Shape,
    cornerRadiusDp: Dp = 28.dp,
    elevation: Dp = 16.dp,
    tintAlpha: Float = 0.50f,
    focalX: Float = 0.5f,
    focalY: Float = 0.35f,
    refractionIntensity: Float = 1.0f,
    dropletWidthFraction: Float = 0f,
    focalXProvider: (() -> Float)? = null,
    refractionIntensityProvider: (() -> Float)? = null
): Modifier = composed {
    val scheme = MaterialTheme.colorScheme
    val appearance = LocalAppAppearance.current
    val backdrop = LocalLiquidBackdrop.current
    val isDark = scheme.surface.luminance() < 0.4f

    val hasLiveBackdrop = backdrop != null && backdrop.hasRecordedContent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val adjustedAlpha = if (hasLiveBackdrop) {
        (tintAlpha * 0.72f).coerceIn(0.22f, 0.68f)
    } else {
        (tintAlpha + if (isDark) 0.16f else 0.28f).coerceIn(0.36f, 0.88f)
    }

    val tintColor = if (isDark) {
        Color(0xFF14171F).copy(alpha = adjustedAlpha)
    } else {
        Color(0xFFFDFDFF).copy(alpha = adjustedAlpha)
    }
    val accent = scheme.primary

    var capsuleOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val lensLayer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        rememberGraphicsLayer()
    } else {
        null
    }
    val blurHolder = remember { CachedBlurEffectHolder() }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val capsuleShader = remember { RuntimeShader(LIQUID_GLASS_CAPSULE_AGSL) }
        val capsuleBrush = remember(capsuleShader) { ShaderBrush(capsuleShader) }
        val refractionShader = remember { RuntimeShader(LIQUID_BACKDROP_REFRACTION_AGSL) }
        val borderBrush = remember(isDark, accent) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.48f else 0.94f),
                    accent.copy(alpha = if (isDark) 0.26f else 0.20f),
                    Color.White.copy(alpha = if (isDark) 0.18f else 0.65f)
                )
            )
        }

        this
            .onGloballyPositioned { coords ->
                capsuleOriginInRoot = coords.positionInRoot()
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = accent.copy(alpha = if (isDark) 0.26f else 0.15f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.56f else 0.15f)
            )
            .clip(shape)
            .drawBehind {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val radiusPx = cornerRadiusDp.toPx()

                // Deferred draw-phase state reads (zero recompositions during drag or spring motion!)
                val liveFocalX = (focalXProvider?.invoke() ?: focalX).coerceIn(0.05f, 0.95f)
                val rawIntensity = refractionIntensityProvider?.invoke() ?: refractionIntensity
                val effectiveIntensity = (rawIntensity * appearance.glassIntensity).coerceIn(0.35f, 1.85f)
                val dropletHalfW = (w * dropletWidthFraction * 0.5f).coerceAtLeast(0f)
                val dropletActiveFloat = if (dropletWidthFraction > 0.01f) 1f else 0f

                // Pass 1: Live GPU-refracted & frosted backdrop behind this floating capsule
                if (backdrop != null && backdrop.hasRecordedContent && lensLayer != null && w >= 2f && h >= 2f) {
                    val blurPx = (14f * effectiveIntensity).coerceIn(6f, 26f)
                    val refractPx = (12f * effectiveIntensity).coerceIn(3f, 22f)
                    refractionShader.setFloatUniform("resolution", w, h)
                    refractionShader.setFloatUniform("cornerRadius", radiusPx)
                    refractionShader.setFloatUniform("refractionStrength", refractPx)
                    refractionShader.setFloatUniform("chromaticSpread", (0.14f * effectiveIntensity).coerceIn(0.05f, 0.25f))
                    refractionShader.setFloatUniform("vibrancy", if (isDark) 1.22f else 1.14f)
                    refractionShader.setFloatUniform("dropletCenterX", liveFocalX)
                    refractionShader.setFloatUniform("dropletHalfWidth", dropletHalfW)
                    refractionShader.setFloatUniform("dropletActive", dropletActiveFloat)

                    val cachedBlur = if (blurHolder.blurEffect == null || abs(blurHolder.lastBlurPx - blurPx) > 0.35f) {
                        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP).also {
                            blurHolder.blurEffect = it
                            blurHolder.lastBlurPx = blurPx
                        }
                    } else {
                        blurHolder.blurEffect!!
                    }
                    val refractEffect = RenderEffect.createRuntimeShaderEffect(refractionShader, "inputShader")
                    lensLayer.renderEffect = RenderEffect.createChainEffect(refractEffect, cachedBlur).asComposeRenderEffect()

                    val dx = backdrop.originInRoot.x - capsuleOriginInRoot.x
                    val dy = backdrop.originInRoot.y - capsuleOriginInRoot.y
                    lensLayer.record {
                        translate(left = dx, top = dy) {
                            drawLayer(backdrop.graphicsLayer)
                        }
                    }
                    drawLayer(lensLayer)
                }

                // Pass 2: Smooth-min Fresnel bevel highlight, optical droplet dome & caustic shimmer
                capsuleShader.setFloatUniform("resolution", w, h)
                capsuleShader.setFloatUniform("cornerRadius", radiusPx)
                capsuleShader.setFloatUniform(
                    "tintColor",
                    tintColor.red,
                    tintColor.green,
                    tintColor.blue,
                    tintColor.alpha
                )
                capsuleShader.setFloatUniform(
                    "accentColor",
                    accent.red,
                    accent.green,
                    accent.blue,
                    1f
                )
                capsuleShader.setFloatUniform("focalPoint", liveFocalX, focalY.coerceIn(0f, 1f))
                capsuleShader.setFloatUniform("isDark", if (isDark) 1f else 0f)
                capsuleShader.setFloatUniform("refractionIntensity", effectiveIntensity)
                capsuleShader.setFloatUniform("dropletHalfWidth", dropletHalfW)
                capsuleShader.setFloatUniform("dropletActive", dropletActiveFloat)
                drawRect(brush = capsuleBrush)
            }
            .border(
                width = 0.9.dp,
                brush = borderBrush,
                shape = shape
            )
    } else {
        val bodyTop = if (isDark) {
            Color(0xFF1D2129).copy(alpha = adjustedAlpha.coerceAtMost(0.84f))
        } else {
            Color.White.copy(alpha = (adjustedAlpha + 0.06f).coerceAtMost(0.90f))
        }
        val bodyBottom = if (isDark) {
            Color(0xFF0E1015).copy(alpha = (adjustedAlpha + 0.08f).coerceAtMost(0.90f))
        } else {
            scheme.surfaceContainerLow.copy(alpha = adjustedAlpha.coerceAtMost(0.88f))
        }
        val bodyGradient = remember(bodyTop, bodyBottom) {
            Brush.verticalGradient(listOf(bodyTop, bodyBottom))
        }
        val borderBrush = remember(isDark, accent) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.40f else 0.92f),
                    accent.copy(alpha = 0.24f),
                    Color.White.copy(alpha = if (isDark) 0.18f else 0.62f)
                )
            )
        }

        this
            .onGloballyPositioned { coords ->
                capsuleOriginInRoot = coords.positionInRoot()
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = accent.copy(alpha = if (isDark) 0.24f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f)
            )
            .clip(shape)
            .drawBehind {
                val liveFocalX = (focalXProvider?.invoke() ?: focalX).coerceIn(0.05f, 0.95f)
                val rawIntensity = refractionIntensityProvider?.invoke() ?: refractionIntensity
                val effectiveIntensity = (rawIntensity * appearance.glassIntensity).coerceIn(0.35f, 1.85f)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    backdrop != null && backdrop.hasRecordedContent && lensLayer != null &&
                    size.width >= 2f && size.height >= 2f
                ) {
                    val blurPx = (14f * effectiveIntensity).coerceIn(6f, 26f)
                    val cachedBlur = if (blurHolder.blurEffect == null || abs(blurHolder.lastBlurPx - blurPx) > 0.35f) {
                        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP).also {
                            blurHolder.blurEffect = it
                            blurHolder.lastBlurPx = blurPx
                        }
                    } else {
                        blurHolder.blurEffect!!
                    }
                    lensLayer.renderEffect = cachedBlur.asComposeRenderEffect()
                    val dx = backdrop.originInRoot.x - capsuleOriginInRoot.x
                    val dy = backdrop.originInRoot.y - capsuleOriginInRoot.y
                    lensLayer.record {
                        translate(left = dx, top = dy) {
                            drawLayer(backdrop.graphicsLayer)
                        }
                    }
                    drawLayer(lensLayer)
                }
                drawRect(brush = bodyGradient)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * liveFocalX, size.height * focalY),
                        radius = size.width * 0.55f
                    )
                )
            }
            .border(
                width = 0.95.dp,
                brush = borderBrush,
                shape = shape
            )
    }
}

/**
 * Optional GPU RenderEffect refraction & blur modifier for API 31+ standalone lens layers.
 */
fun Modifier.liquidBackdropBlurLens(
    enabled: Boolean,
    blurRadiusPx: Float = 18f,
    refractionStrength: Float = 10f,
    cornerRadiusPx: Float = 80f
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@composed this

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(LIQUID_BACKDROP_REFRACTION_AGSL) }
        val blur = remember(blurRadiusPx) {
            RenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
        }
        this.graphicsLayer {
            shader.setFloatUniform("resolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("cornerRadius", cornerRadiusPx)
            shader.setFloatUniform("refractionStrength", refractionStrength)
            shader.setFloatUniform("chromaticSpread", 0.16f)
            shader.setFloatUniform("vibrancy", 1.18f)
            shader.setFloatUniform("dropletCenterX", 0.5f)
            shader.setFloatUniform("dropletHalfWidth", 0f)
            shader.setFloatUniform("dropletActive", 0f)
            val refract = RenderEffect.createRuntimeShaderEffect(shader, "inputShader")
            renderEffect = RenderEffect.createChainEffect(refract, blur).asComposeRenderEffect()
        }
    } else {
        val blur = remember(blurRadiusPx) {
            RenderEffect
                .createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
        this.graphicsLayer {
            renderEffect = blur
        }
    }
}
