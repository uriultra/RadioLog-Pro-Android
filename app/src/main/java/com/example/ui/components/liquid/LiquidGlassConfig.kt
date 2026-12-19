package com.example.ui.components.liquid

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/**
 * Whether iOS-style Liquid Glass UI is currently active across the app.
 */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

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
 * Creates a non-recursive ambient [Backdrop] painted from the active theme's surface,
 * primary tint, and subtle specular light pools so inline Liquid Glass controls (buttons,
 * switches, sliders, chips) exhibit optical edge refraction and depth even when sitting
 * on solid Material surfaces.
 */
@Composable
fun rememberAmbientGlassBackdrop(): Backdrop {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val bg = colorScheme.background
    val surface = colorScheme.surface
    val primary = colorScheme.primary
    val topLight = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.95f)
    val bottomTint = if (isDark) primary.copy(alpha = 0.22f) else primary.copy(alpha = 0.12f)
    val midSurface = if (isDark) surface else Color(0xFFF2F5FA)

    return rememberCanvasBackdrop {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(topLight, midSurface, bg),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(bottomTint, Color.Transparent),
                center = Offset(size.width * 0.8f, size.height * 0.85f),
                radius = size.maxDimension.coerceAtLeast(1f) * 0.9f
            )
        )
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
