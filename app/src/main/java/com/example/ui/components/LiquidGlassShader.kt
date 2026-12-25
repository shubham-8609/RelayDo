package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.LocalIsDarkTheme
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle

val LocalLiquidBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * Checks device eligibility for real-time AGSL optical lens refraction:
 * requires API 33+, and automatically dials down to calm frosted surfaces under Power Saver
 * or Android "High contrast text" accessibility setting.
 */
fun isLiquidGlassLensAvailable(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val powerSave = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)
    if (powerSave) return false

    val highContrast = runCatching {
        Settings.Secure.getInt(context.contentResolver, "high_text_contrast_enabled", 0) == 1
    }.getOrDefault(false)
    return !highContrast
}

/** Cached, lifecycle- & power-saver-aware wrapper around [isLiquidGlassLensAvailable] to avoid per-recomposition IPC. */
@Composable
fun rememberLiquidGlassLensAvailable(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var available by remember(context) { mutableStateOf(isLiquidGlassLensAvailable(context)) }
    DisposableEffect(context, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                available = isLiquidGlassLensAvailable(context)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                available = isLiquidGlassLensAvailable(context)
            }
        }
        runCatching {
            context.registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return available
}

@Composable
fun rememberRelayLiquidBackdrop(backgroundColor: Color): LayerBackdrop {
    return rememberLayerBackdrop {
        drawRect(backgroundColor)
        drawContent()
    }
}

fun Modifier.captureLiquidBackdrop(backdrop: LayerBackdrop?): Modifier {
    return if (backdrop != null) this.layerBackdrop(backdrop) else this
}

/**
 * Genuine Kyant0 `io.github.kyant0:backdrop` Liquid Glass surface (blur, optical lens refraction,
 * chromatic aberration, and vibrancy) with clean frosted glass fallback when below API 33, in
 * Power Saver, or in High Contrast accessibility mode.
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = Capsule(),
    elevation: Dp = 14.dp,
    tintAlpha: Float = 0.48f,
    glassCornerRadius: Dp? = null,
    tintColor: Color? = null,
    refractionScale: Float = 1.0f,
    enableGlass: Boolean = LocalAppAppearance.current.liquidGlassEnabled
): Modifier {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val isDark = LocalIsDarkTheme.current
    val backdrop = LocalLiquidBackdrop.current
    val effectiveDepth = (appearance.glassIntensity * refractionScale).coerceIn(0.35f, 1.45f)
    // Keep center transparent & lightly blurred so edge lens refraction reads crisply like real curved glass
    val surfaceTint = tintColor ?: if (isDark) {
        Color(0xFF141720).copy(alpha = (tintAlpha * 0.42f).coerceIn(0.14f, 0.34f))
    } else {
        Color(0xFFFFFFFF).copy(alpha = (tintAlpha * 0.48f).coerceIn(0.18f, 0.38f))
    }

    // Crisp multi-stop specular rim emphasizing inner top edge + subtle bottom bounce sheen
    val rimBrush = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = if (isDark) 0.56f else 0.94f),
        0.18f to Color.White.copy(alpha = if (isDark) 0.24f else 0.54f),
        0.72f to Color.White.copy(alpha = if (isDark) 0.08f else 0.22f),
        1.0f to Color.White.copy(alpha = if (isDark) 0.30f else 0.68f)
    )
    val chromaticRimBrush = Brush.horizontalGradient(
        0.0f to Color(0xFF9BE7FF).copy(alpha = if (isDark) 0.22f else 0.32f),
        0.24f to Color.White.copy(alpha = if (isDark) 0.14f else 0.28f),
        0.50f to Color.Transparent,
        0.76f to Color.White.copy(alpha = if (isDark) 0.14f else 0.28f),
        1.0f to Color(0xFFFFC1E3).copy(alpha = if (isDark) 0.22f else 0.30f)
    )

    if (!enableGlass) {
        return this
            .shadow(elevation * 0.7f, shape, ambientColor = Color.Black.copy(alpha = 0.16f))
            .clip(shape)
            .background(if (isDark) Color(0xFF181B22) else Color(0xFFF6F7FA))
            .border(0.9.dp, rimBrush, shape)
    }

    val backdropShape = if (glassCornerRadius != null) RoundedRectangle(glassCornerRadius) else Capsule()

    val lensAvailable = rememberLiquidGlassLensAvailable()
    return if (backdrop != null && lensAvailable) {
        this
            .shadow(elevation, backdropShape, ambientColor = Color.Black.copy(alpha = 0.24f))
            .drawBackdrop(
                backdrop = backdrop,
                shape = { backdropShape },
                effects = {
                    vibrancy()
                    // Lighter center blur keeps GPU cost low and lets underlying text/icons refract cleanly at borders
                    blur((3.8f * effectiveDepth).dp.toPx())
                    lens(
                        refractionHeight = (15.5f * effectiveDepth).dp.toPx(),
                        refractionAmount = (28f * effectiveDepth).dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = true
                    )
                },
                onDrawSurface = {
                    drawRect(surfaceTint)
                }
            )
            .border(1.1.dp, rimBrush, backdropShape)
            .border(0.65.dp, chromaticRimBrush, backdropShape)
    } else {
        this
            .shadow(elevation * 0.8f, shape, ambientColor = Color.Black.copy(alpha = 0.18f))
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(
                            Color(0xFF212531).copy(alpha = 0.90f),
                            Color(0xFF141720).copy(alpha = 0.94f)
                        )
                    } else {
                        listOf(
                            Color(0xFFFFFFFF).copy(alpha = 0.92f),
                            Color(0xFFF1F4FA).copy(alpha = 0.90f)
                        )
                    }
                )
            )
            .border(1.dp, rimBrush, shape)
    }
}
