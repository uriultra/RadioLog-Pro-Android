package com.example.ui.components.liquid

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/**
 * Whether iOS-style Liquid Glass UI / iOS Design is currently active across the app.
 */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

/**
 * Semantic alias for [LocalLiquidGlassEnabled] when switching between iOS Design and Android Material 3 design.
 */
val LocalIosDesignEnabled get() = LocalLiquidGlassEnabled

val isIosDesignEnabled: Boolean
    @Composable get() = LocalLiquidGlassEnabled.current

/**
 * Whether interactive spring/morph animations are enabled for Liquid Glass components.
 */
val LocalLiquidGlassAnimations = staticCompositionLocalOf { true }

/**
 * Live sibling [Backdrop] captured from underlying screen content (e.g. scrolling lists)
 * for floating overlays such as the bottom dock, navigation rail, and floating buttons.
 * Inline controls fall back to [rememberAmbientGlassBackdrop] to avoid recursive layer draws.
 */
val LocalLiquidBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * True when running under Robolectric's software renderer where Android HardwareBuffer /
 * AGSL RuntimeShader / GraphicsLayer backdrop capture is unavailable.
 */
internal val isRobolectricRuntime: Boolean by lazy {
    Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
        Build.FINGERPRINT.equals("unknown", ignoreCase = true) ||
        Build.MODEL.contains("robolectric", ignoreCase = true)
}

/**
 * True when hardware-accelerated Kyant0 Backdrop shaders should be drawn.
 */
internal val canUseHardwareBackdrop: Boolean
    get() = !isRobolectricRuntime

/**
 * Creates a concentric capsule optical-refraction [Backdrop] calibrated to Kyant0's [lens] SDF math.
 *
 * When `refractionAmount ≈ 0.88 * refractionHeight` at rest (and expands dynamically on press/drag):
 * - At the outermost edge (`u = 0`), `lens()` samples inward at `depth = 0.88 * H`, sweeping down
 *   to `0.55 * H` across `u = 0..1.5dp` and back across `0.72 * H .. 0.90 * H` before reaching the
 *   untouched flat interior (`u >= H`).
 * - This places the curved 3D glass meniscus and 7-wavelength chromatic light-breaking directly on
 *   the outermost 2-3.5dp perimeter lip (zero white gap at the rim, zero tint inside the button),
 *   and blooms dynamically when [pressProgressProvider] increases during light or firm presses.
 */
@Composable
fun rememberOpticalBevelBackdrop(
    refractionHeight: Dp = 5.5.dp,
    pressedRefractionHeight: Dp = refractionHeight,
    baseFill: Color = MaterialTheme.colorScheme.background,
    restingIntensity: Float = 0.62f,
    pressedIntensity: Float = 1.15f,
    pressProgressProvider: (() -> Float)? = null
): Backdrop {
    val colorScheme = MaterialTheme.colorScheme
    val isDarkState = rememberUpdatedState(colorScheme.background.luminance() < 0.5f)
    val baseFillState = rememberUpdatedState(baseFill)
    val refractionHeightState = rememberUpdatedState(refractionHeight)
    val pressedRefractionHeightState = rememberUpdatedState(pressedRefractionHeight)
    val restingIntensityState = rememberUpdatedState(restingIntensity)
    val pressedIntensityState = rememberUpdatedState(pressedIntensity)

    return rememberCanvasBackdrop {
        val currentBaseFill = baseFillState.value
        if (currentBaseFill.alpha > 0f) {
            drawRect(currentBaseFill)
        }
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        if (minDim > 4f) {
            val progress = pressProgressProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
            val targetH = androidx.compose.ui.util.lerp(
                refractionHeightState.value.toPx(),
                pressedRefractionHeightState.value.toPx(),
                progress
            )
            val hPx = targetH.coerceIn(3f, minDim * 0.44f)
            val intensity = androidx.compose.ui.util.lerp(
                restingIntensityState.value,
                pressedIntensityState.value,
                progress
            )

            // Pure subtle neutral white specular light only (zero dark slate or blue glow rings)
            val outerStroke = (hPx * 0.18f).coerceAtLeast(1f)
            val outerInset = hPx * 0.55f
            val outerW = (w - outerInset * 2f).coerceAtLeast(1f)
            val outerH = (h - outerInset * 2f).coerceAtLeast(1f)
            val outerR = minOf(outerW, outerH) / 2f

            val baseAlpha = if (isDarkState.value) 0.16f else 0.24f
            val specColor = Color.White.copy(alpha = (baseAlpha * intensity).coerceIn(0f, 0.42f))
            drawRoundRect(
                color = specColor,
                topLeft = Offset(outerInset, outerInset),
                size = Size(outerW, outerH),
                cornerRadius = CornerRadius(outerR, outerR),
                style = Stroke(width = outerStroke)
            )
        }
    }
}

/**
 * Default non-recursive ambient [Backdrop] for inline Liquid Glass controls sitting on solid surfaces.
 */
@Composable
fun rememberAmbientGlassBackdrop(): Backdrop {
    val bgState = rememberUpdatedState(MaterialTheme.colorScheme.background)
    return rememberCanvasBackdrop {
        drawRect(bgState.value)
    }
}

/**
 * Resolves the best [Backdrop] for a control: prefers an explicitly supplied [backdrop],
 * or [LocalLiquidBackdrop] when [preferLiveBackdrop] is true (floating overlays), otherwise
 * falls back to [rememberAmbientGlassBackdrop].
 */
@Composable
fun resolveLiquidBackdrop(
    backdrop: Backdrop? = null,
    preferLiveBackdrop: Boolean = false
): Backdrop {
    if (backdrop != null) return backdrop
    if (preferLiveBackdrop) {
        LocalLiquidBackdrop.current?.let { return it }
    }
    return rememberAmbientGlassBackdrop()
}
