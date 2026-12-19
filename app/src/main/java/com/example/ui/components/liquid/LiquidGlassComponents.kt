package com.example.ui.components.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ChipColors
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Shared modifier that applies Kyant0's Liquid Glass [drawBackdrop] when hardware shaders
 * are supported, or a matching frosted-glass visual fallback under Robolectric / legacy APIs.
 */
@Composable
private fun Modifier.liquidGlassSurface(
    backdrop: Backdrop,
    shape: Shape,
    surfaceColor: Color,
    tintColor: Color = Color.Unspecified,
    blurRadius: Dp = 6.dp,
    refractionHeight: Dp = 10.dp,
    refractionAmount: Dp = 18.dp,
    chromaticAberration: Boolean = false,
    highlightAlpha: Float = 1f,
    shadowRadius: Dp = 12.dp,
    shadowColor: Color = Color.Black.copy(alpha = 0.12f),
    borderColor: Color = Color.Unspecified,
    interactiveHighlight: LiquidInteractiveHighlight? = null,
    isInteractive: Boolean = false
): Modifier {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBorderColor = if (borderColor != Color.Unspecified) {
        borderColor
    } else if (isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.Black.copy(alpha = 0.16f)
    }

    if (!canUseHardwareBackdrop) {
        val fallbackFill = if (tintColor != Color.Unspecified) {
            tintColor.copy(alpha = 0.94f)
        } else {
            surfaceColor
        }
        return this
            .clip(shape)
            .background(fallbackFill, shape)
            .border(0.8.dp, resolvedBorderColor, shape)
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            if (blurRadius > 0.dp) {
                blur(blurRadius.toPx())
            }
            if (refractionHeight > 0.dp && refractionAmount > 0.dp) {
                lens(
                    refractionHeight = refractionHeight.toPx(),
                    refractionAmount = refractionAmount.toPx(),
                    depthEffect = true,
                    chromaticAberration = chromaticAberration
                )
            }
        },
        highlight = {
            Highlight(
                width = 0.8.dp,
                blurRadius = 0.5.dp,
                alpha = highlightAlpha,
                style = HighlightStyle.Default(
                    color = if (isDark) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.80f),
                    angle = 45f,
                    falloff = 1.2f
                )
            )
        },
        shadow = if (shadowRadius > 0.dp) {
            {
                Shadow(
                    radius = shadowRadius,
                    offset = DpOffset(0.dp, (shadowRadius.value / 4f).dp),
                    color = shadowColor
                )
            }
        } else {
            null
        },
        layerBlock = if (isInteractive && animationsEnabled && interactiveHighlight != null) {
            {
                val width = size.width
                val height = size.height
                if (width > 0f && height > 0f) {
                    val progress = interactiveHighlight.pressProgress
                    val scaleFactor = lerp(1f, 1f + 3f.dp.toPx() / height.coerceAtLeast(24f), progress)
                    val maxOffset = size.minDimension.coerceAtLeast(1f)
                    val offset = interactiveHighlight.offset
                    translationX = maxOffset * tanh(0.04f * offset.x / maxOffset)
                    translationY = maxOffset * tanh(0.04f * offset.y / maxOffset)

                    val maxDragScale = 3f.dp.toPx() / height.coerceAtLeast(24f)
                    val angle = atan2(offset.y, offset.x)
                    scaleX = scaleFactor +
                        maxDragScale * abs(cos(angle) * offset.x / size.maxDimension.coerceAtLeast(1f)) *
                        (width / height).fastCoerceAtMost(1f)
                    scaleY = scaleFactor +
                        maxDragScale * abs(sin(angle) * offset.y / size.maxDimension.coerceAtLeast(1f)) *
                        (height / width).fastCoerceAtMost(1f)
                }
            }
        } else {
            null
        },
        onDrawSurface = {
            if (tintColor != Color.Unspecified) {
                drawRect(tintColor.copy(alpha = 0.94f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.18f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.08f)
                        )
                    )
                )
            } else {
                drawRect(surfaceColor)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.18f),
                            Color.Transparent,
                            Color.Black.copy(alpha = if (isDark) 0.08f else 0.02f)
                        )
                    )
                )
            }
        }
    ).then(
        if (borderColor != Color.Unspecified) {
            Modifier.border(0.8.dp, borderColor, shape)
        } else {
            Modifier.border(
                width = 0.8.dp,
                color = if (tintColor != Color.Unspecified) {
                    if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.12f)
                } else {
                    resolvedBorderColor
                },
                shape = shape
            )
        }
    )
}

/**
 * Primary filled Liquid Glass button (drop-in replacement for Material3 [Button]).
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    backdrop: Backdrop? = null,
    preferLiveBackdrop: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (!LocalLiquidGlassEnabled.current) {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            contentPadding = contentPadding,
            content = content
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop)
    val animationScope = rememberCoroutineScope()
    val highlight = remember(animationScope, animationsEnabled) {
        LiquidInteractiveHighlight(animationScope, animationsEnabled)
    }

    val glassShape: Shape = if (shape == ButtonDefaults.shape) Capsule() else shape
    val containerColor = colors.containerColor
    val contentColor = if (enabled) {
        colors.contentColor
    } else if (isDark) {
        Color.White.copy(alpha = 0.44f)
    } else {
        Color(0xFF3C3C43).copy(alpha = 0.65f)
    }
    val tint = if (enabled) containerColor else Color.Unspecified
    val disabledSurface = if (isDark) {
        Color(0xFF3A3C42).copy(alpha = 0.84f)
    } else {
        Color(0xFFA8AAB0).copy(alpha = 0.88f)
    }
    val disabledBorder = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.12f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = 44.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = glassShape,
                surfaceColor = disabledSurface,
                tintColor = tint,
                blurRadius = 3.dp,
                refractionHeight = 8.dp,
                refractionAmount = 16.dp,
                highlightAlpha = if (enabled) 0.9f else 0.35f,
                shadowRadius = if (enabled) 8.dp else 0.dp,
                shadowColor = if (enabled) Color.Black.copy(alpha = if (isDark) 0.28f else 0.14f) else Color.Transparent,
                borderColor = if (enabled) Color.Unspecified else disabledBorder,
                interactiveHighlight = highlight,
                isInteractive = enabled
            )
            .clip(glassShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = if (enabled && animationsEnabled) null else LocalIndication.current,
                onClick = onClick
            )
            .then(
                if (enabled) {
                    Modifier
                        .then(highlight.modifier)
                        .then(highlight.gestureModifier)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            ) {
                content()
            }
        }
    }
}

/**
 * Secondary frosted clear Liquid Glass button (drop-in replacement for Material3 [OutlinedButton]).
 */
@Composable
fun LiquidGlassOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    backdrop: Backdrop? = null,
    preferLiveBackdrop: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (!LocalLiquidGlassEnabled.current) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            border = border ?: ButtonDefaults.outlinedButtonBorder(enabled),
            contentPadding = contentPadding,
            content = content
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop)
    val animationScope = rememberCoroutineScope()
    val highlight = remember(animationScope, animationsEnabled) {
        LiquidInteractiveHighlight(animationScope, animationsEnabled)
    }

    val glassShape: Shape = if (shape == ButtonDefaults.outlinedShape) Capsule() else shape
    val defaultOutlinedColors = ButtonDefaults.outlinedButtonColors()
    val resolvedEnabledContentColor = if (colors.contentColor == defaultOutlinedColors.contentColor) {
        MaterialTheme.colorScheme.primary
    } else {
        colors.contentColor
    }
    val contentColor = if (enabled) resolvedEnabledContentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val surfaceColor = if (isDark) {
        Color(0xFF242730).copy(alpha = if (enabled) 0.76f else 0.42f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.88f else 0.55f)
    }
    val customBorderColor = when {
        !enabled -> if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
        isDark -> Color.White.copy(alpha = 0.22f)
        else -> Color.Black.copy(alpha = 0.16f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = 44.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = glassShape,
                surfaceColor = surfaceColor,
                blurRadius = 6.dp,
                refractionHeight = 8.dp,
                refractionAmount = 14.dp,
                highlightAlpha = if (enabled) 0.95f else 0.4f,
                shadowRadius = if (enabled) 6.dp else 0.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.24f else 0.06f),
                borderColor = customBorderColor,
                interactiveHighlight = highlight,
                isInteractive = enabled
            )
            .clip(glassShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = if (enabled && animationsEnabled) null else LocalIndication.current,
                onClick = onClick
            )
            .then(
                if (enabled) {
                    Modifier
                        .then(highlight.modifier)
                        .then(highlight.gestureModifier)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            ) {
                content()
            }
        }
    }
}

/**
 * Lightweight clear Liquid Glass pill button (drop-in replacement for Material3 [TextButton]).
 */
@Composable
fun LiquidGlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    backdrop: Backdrop? = null,
    content: @Composable RowScope.() -> Unit
) {
    if (!LocalLiquidGlassEnabled.current) {
        TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            contentPadding = contentPadding,
            content = content
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop = false)
    val animationScope = rememberCoroutineScope()
    val highlight = remember(animationScope, animationsEnabled) {
        LiquidInteractiveHighlight(animationScope, animationsEnabled)
    }

    val glassShape: Shape = Capsule()
    val defaultTextColors = ButtonDefaults.textButtonColors()
    val resolvedEnabledContentColor = if (colors.contentColor == defaultTextColors.contentColor) {
        MaterialTheme.colorScheme.primary
    } else {
        colors.contentColor
    }
    val contentColor = if (enabled) resolvedEnabledContentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val surfaceColor = if (isDark) {
        Color(0xFF242730).copy(alpha = if (enabled) 0.72f else 0.38f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.86f else 0.50f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = if (enabled) 0.20f else 0.08f)
    } else {
        Color.Black.copy(alpha = if (enabled) 0.15f else 0.06f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 38.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = glassShape,
                surfaceColor = surfaceColor,
                blurRadius = 4.dp,
                refractionHeight = 6.dp,
                refractionAmount = 12.dp,
                highlightAlpha = if (enabled) 0.85f else 0.3f,
                shadowRadius = if (enabled) 5.dp else 0.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.05f),
                borderColor = borderColor,
                interactiveHighlight = highlight,
                isInteractive = enabled
            )
            .clip(glassShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = if (enabled && animationsEnabled) null else LocalIndication.current,
                onClick = onClick
            )
            .then(
                if (enabled) {
                    Modifier
                        .then(highlight.modifier)
                        .then(highlight.gestureModifier)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            ) {
                content()
            }
        }
    }
}

/**
 * Circular Liquid Glass orb icon button (drop-in replacement for Material3 [IconButton]).
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    backdrop: Backdrop? = null,
    preferLiveBackdrop: Boolean = false,
    content: @Composable () -> Unit
) {
    if (!LocalLiquidGlassEnabled.current) {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop)
    val animationScope = rememberCoroutineScope()
    val highlight = remember(animationScope, animationsEnabled) {
        LiquidInteractiveHighlight(animationScope, animationsEnabled)
    }

    val orbSurface = if (isDark) {
        Color(0xFF242730).copy(alpha = if (enabled) 0.78f else 0.42f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.90f else 0.55f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.Black.copy(alpha = 0.16f)
    }
    val iconContentColor = when {
        !enabled -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.38f)
        tint != Color.Unspecified -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onBackground
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .padding(2.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = Capsule(),
                surfaceColor = orbSurface,
                tintColor = if (enabled) tint else Color.Unspecified,
                blurRadius = 5.dp,
                refractionHeight = 7.dp,
                refractionAmount = 14.dp,
                highlightAlpha = if (enabled) 0.95f else 0.4f,
                shadowRadius = if (enabled) 6.dp else 0.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.24f else 0.06f),
                borderColor = borderColor,
                interactiveHighlight = highlight,
                isInteractive = enabled
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = if (enabled && animationsEnabled) null else LocalIndication.current,
                onClick = onClick
            )
            .then(
                if (enabled) {
                    Modifier
                        .then(highlight.modifier)
                        .then(highlight.gestureModifier)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides iconContentColor) {
            content()
        }
    }
}

/**
 * Floating circular Liquid Glass FAB (e.g. scroll-to-top button over scrolling lists).
 */
@Composable
fun LiquidGlassFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    backdrop: Backdrop? = null,
    content: @Composable () -> Unit
) {
    if (!LocalLiquidGlassEnabled.current) {
        SmallFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = containerColor,
            contentColor = contentColor,
            elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp),
            content = content
        )
        return
    }

    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop = true)
    val animationScope = rememberCoroutineScope()
    val highlight = remember(animationScope, animationsEnabled) {
        LiquidInteractiveHighlight(animationScope, animationsEnabled)
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = Capsule(),
                surfaceColor = containerColor.copy(alpha = 0.78f),
                tintColor = containerColor,
                blurRadius = 6.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp,
                chromaticAberration = true,
                shadowRadius = 14.dp,
                shadowColor = containerColor.copy(alpha = 0.32f),
                interactiveHighlight = highlight,
                isInteractive = true
            )
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = if (animationsEnabled) null else LocalIndication.current,
                onClick = onClick
            )
            .then(highlight.modifier)
            .then(highlight.gestureModifier),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Capsule Liquid Glass chip for QRZ.com, Worked Before / DUPE, UTC clock, Band Filters, etc.
 */
@Composable
fun LiquidGlassChip(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    tintColor: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    contentColor: Color = LocalContentColor.current,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    backdrop: Backdrop? = null,
    preferLiveBackdrop: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop)
    val animationScope = rememberCoroutineScope()
    val highlight = remember(animationScope, animationsEnabled) {
        LiquidInteractiveHighlight(animationScope, animationsEnabled)
    }

    val effectiveTint = when {
        tintColor != Color.Unspecified -> tintColor
        selected -> MaterialTheme.colorScheme.primary
        else -> Color.Unspecified
    }
    val effectiveSurface = when {
        surfaceColor != Color.Unspecified -> surfaceColor
        isDark -> Color(0xFF242730).copy(alpha = 0.76f)
        else -> Color.White.copy(alpha = 0.88f)
    }
    val effectiveBorder = when {
        borderColor != Color.Unspecified -> borderColor
        isDark -> Color.White.copy(alpha = 0.22f)
        else -> Color.Black.copy(alpha = 0.16f)
    }

    Row(
        modifier = modifier
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = Capsule(),
                surfaceColor = effectiveSurface,
                tintColor = effectiveTint,
                blurRadius = 4.dp,
                refractionHeight = 7.dp,
                refractionAmount = 12.dp,
                highlightAlpha = 0.9f,
                shadowRadius = 6.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.22f else 0.06f),
                borderColor = effectiveBorder,
                interactiveHighlight = if (onClick != null) highlight else null,
                isInteractive = onClick != null
            )
            .clip(Capsule())
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = if (animationsEnabled) null else LocalIndication.current,
                            onClick = onClick
                        )
                        .then(highlight.modifier)
                        .then(highlight.gestureModifier)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Drop-in Liquid Glass replacement for Material3 [AssistChip] (used for QRZ.com & DUPE chips).
 */
@Composable
fun LiquidGlassAssistChip(
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    colors: ChipColors = AssistChipDefaults.assistChipColors(),
    border: BorderStroke? = AssistChipDefaults.assistChipBorder(enabled)
) {
    if (!LocalLiquidGlassEnabled.current) {
        AssistChip(
            onClick = onClick,
            label = label,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            colors = colors,
            border = border
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isErrorChip = colors.labelColor == MaterialTheme.colorScheme.onErrorContainer ||
        colors.labelColor == MaterialTheme.colorScheme.error
    val resolvedLabelColor = if (isErrorChip) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val chipSurface = if (isDark) Color(0xFF242730).copy(alpha = 0.76f) else Color.White.copy(alpha = 0.88f)
    val chipBorder = when {
        isErrorChip -> MaterialTheme.colorScheme.error.copy(alpha = if (isDark) 0.38f else 0.32f)
        isDark -> Color.White.copy(alpha = 0.22f)
        else -> Color.Black.copy(alpha = 0.16f)
    }

    LiquidGlassChip(
        modifier = modifier,
        onClick = if (enabled) onClick else null,
        surfaceColor = chipSurface,
        borderColor = chipBorder,
        contentColor = resolvedLabelColor,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingIcon?.invoke()
            ProvideTextStyle(
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            ) {
                label()
            }
            trailingIcon?.invoke()
        }
    }
}

/**
 * iOS 26 Liquid Glass Switch adapted from Kyant0's [LiquidToggle].
 * Draggable & tappable with a chromatic-aberration refractive lens thumb that magnifies
 * and bends the tinted switch track underneath.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop? = null
) {
    if (!LocalLiquidGlassEnabled.current) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop = false)
    val accentColor = MaterialTheme.colorScheme.primary
    val trackColor = if (isDark) Color(0xFF787880).copy(alpha = 0.42f) else Color(0xFF787880).copy(alpha = 0.32f)

    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    // Track: 64dp x 28dp, Thumb: 38dp x 24dp, Inset: 2dp -> travel = 64 - 38 - 4 = 22dp
    val dragWidth = with(density) { 22.dp.toPx() }
    val animationScope = rememberCoroutineScope()
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)

    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val dampedDragAnimation = remember(animationScope, animationsEnabled, enabled) {
        LiquidDampedDragAnimation(
            animationScope = animationScope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.45f,
            animationsEnabled = animationsEnabled,
            onDragStarted = {},
            onDragStopped = {
                if (!enabled || currentOnChange == null) return@LiquidDampedDragAnimation
                if (didDrag) {
                    fraction = if (targetValue >= 0.5f) 1f else 0f
                    currentOnChange?.invoke(fraction == 1f)
                    didDrag = false
                } else {
                    val next = !currentChecked
                    fraction = if (next) 1f else 0f
                    currentOnChange?.invoke(next)
                }
            },
            onDrag = { _, dragAmount ->
                if (!enabled || currentOnChange == null) return@LiquidDampedDragAnimation
                if (!didDrag && abs(dragAmount.x) > 1.5f) {
                    didDrag = true
                }
                val delta = dragAmount.x / dragWidth.coerceAtLeast(1f)
                fraction = if (isLtr) {
                    (fraction + delta).fastCoerceIn(0f, 1f)
                } else {
                    (fraction - delta).fastCoerceIn(0f, 1f)
                }
            }
        )
    }

    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { fraction }
            .collectLatest { value ->
                dampedDragAnimation.updateValue(value)
            }
    }
    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (target != fraction) {
            fraction = target
            dampedDragAnimation.animateToValue(target)
        }
    }

    val trackBackdrop = rememberLayerBackdrop()

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .then(
                if (enabled && onCheckedChange != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Switch
                    ) {
                        val next = !currentChecked
                        fraction = if (next) 1f else 0f
                        currentOnChange?.invoke(next)
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .then(if (canUseHardwareBackdrop) Modifier.layerBackdrop(trackBackdrop) else Modifier)
                .clip(Capsule())
                .drawBehind {
                    val v = dampedDragAnimation.value
                    drawRect(lerp(trackColor, accentColor, v))
                }
                .size(64.dp, 28.dp)
        )

        val thumbModifier = Modifier
            .graphicsLayer {
                val v = dampedDragAnimation.value
                val pad = 2.dp.toPx()
                translationX = if (isLtr) {
                    lerp(pad, pad + dragWidth, v)
                } else {
                    lerp(-pad, -(pad + dragWidth), v)
                }
            }
            .then(if (enabled && onCheckedChange != null) dampedDragAnimation.modifier else Modifier)

        if (canUseHardwareBackdrop) {
            Box(
                modifier = thumbModifier
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            resolvedBackdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val progress = dampedDragAnimation.pressProgress
                                val sx = lerp(2f / 3f, 0.78f, progress)
                                val sy = lerp(0f, 0.78f, progress)
                                scale(sx, sy) {
                                    drawBackdrop()
                                }
                            }
                        ),
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            blur(6.dp.toPx() * (1f - progress))
                            lens(
                                refractionHeight = 5.dp.toPx() * progress,
                                refractionAmount = 10.dp.toPx() * progress,
                                chromaticAberration = true
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = progress.coerceAtLeast(0.35f)
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 3.5.dp,
                                offset = DpOffset(0.dp, 1.dp),
                                color = Color.Black.copy(alpha = 0.16f)
                            )
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(
                                radius = 4.dp * progress,
                                alpha = progress
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 50f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(Color.White.copy(alpha = 1f - progress * 0.88f))
                        }
                    )
                    .size(38.dp, 24.dp)
            )
        } else {
            Box(
                modifier = thumbModifier
                    .clip(Capsule())
                    .background(Color.White)
                    .size(38.dp, 24.dp)
            )
        }
    }
}

/**
 * iOS 26 Liquid Glass Slider adapted from Kyant0's [LiquidSlider] with optional discrete steps
 * (used for RST Extra dB sliders).
 */
@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    backdrop: Backdrop? = null
) {
    if (!LocalLiquidGlassEnabled.current) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = modifier
        )
        return
    }

    fun snapToStep(raw: Float): Float {
        val clamped = raw.coerceIn(valueRange)
        if (steps <= 0) return clamped
        val segments = steps + 1
        val stepSize = (valueRange.endInclusive - valueRange.start) / segments
        val idx = ((clamped - valueRange.start) / stepSize).roundToInt().coerceIn(0, segments)
        return (valueRange.start + idx * stepSize).coerceIn(valueRange)
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop = false)
    val accentColor = MaterialTheme.colorScheme.primary
    val trackColor = if (isDark) Color(0xFF787880).copy(alpha = 0.36f) else Color(0xFF787880).copy(alpha = 0.20f)

    val trackBackdrop = rememberLayerBackdrop()
    val currentOnChange by rememberUpdatedState(onValueChange)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth.coerceAtLeast(1)
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var didDrag by remember { mutableStateOf(false) }

        val dampedDragAnimation = remember(animationScope, valueRange, steps, animationsEnabled, trackWidth) {
            LiquidDampedDragAnimation(
                animationScope = animationScope,
                initialValue = value.coerceIn(valueRange),
                valueRange = valueRange,
                visibilityThreshold = ((valueRange.endInclusive - valueRange.start) / 200f).coerceAtLeast(0.01f),
                initialScale = 1f,
                pressedScale = 1.45f,
                animationsEnabled = animationsEnabled,
                onDragStarted = {},
                onDragStopped = {
                    if (didDrag) {
                        val snapped = snapToStep(targetValue)
                        updateValue(snapped)
                        currentOnChange(snapped)
                        didDrag = false
                    }
                },
                onDrag = { _, dragAmount ->
                    if (!didDrag && abs(dragAmount.x) > 0.5f) {
                        didDrag = true
                    }
                    val delta = (valueRange.endInclusive - valueRange.start) * (dragAmount.x / trackWidth)
                    val next = if (isLtr) {
                        (targetValue + delta).coerceIn(valueRange)
                    } else {
                        (targetValue - delta).coerceIn(valueRange)
                    }
                    updateValue(next)
                    currentOnChange(snapToStep(next))
                }
            )
        }

        LaunchedEffect(value) {
            val clamped = value.coerceIn(valueRange)
            if (!didDrag && abs(dampedDragAnimation.targetValue - clamped) > 0.01f) {
                dampedDragAnimation.updateValue(clamped)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (canUseHardwareBackdrop) Modifier.layerBackdrop(trackBackdrop) else Modifier),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .clip(Capsule())
                    .background(trackColor)
                    .pointerInput(animationScope, trackWidth, valueRange, steps) {
                        detectTapGestures { pos ->
                            val ratio = (pos.x / trackWidth).fastCoerceIn(0f, 1f)
                            val raw = if (isLtr) {
                                valueRange.start + (valueRange.endInclusive - valueRange.start) * ratio
                            } else {
                                valueRange.endInclusive - (valueRange.endInclusive - valueRange.start) * ratio
                            }
                            val snapped = snapToStep(raw)
                            dampedDragAnimation.animateToValue(snapped)
                            currentOnChange(snapped)
                        }
                    }
                    .height(6.dp)
                    .fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .clip(Capsule())
                    .background(accentColor)
                    .height(6.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val w = (constraints.maxWidth * dampedDragAnimation.progress).fastRoundToInt()
                        layout(w, placeable.height) {
                            placeable.place(0, 0)
                        }
                    }
            )
        }

        val thumbModifier = Modifier
            .graphicsLayer {
                translationX = (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                    .fastCoerceIn(0f, (trackWidth - size.width).coerceAtLeast(0f)) *
                    if (isLtr) 1f else -1f
            }
            .then(dampedDragAnimation.modifier)

        if (canUseHardwareBackdrop) {
            Box(
                modifier = thumbModifier
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            resolvedBackdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val progress = dampedDragAnimation.pressProgress
                                val sx = lerp(2f / 3f, 1f, progress)
                                val sy = lerp(0f, 1f, progress)
                                scale(sx, sy) {
                                    drawBackdrop()
                                }
                            }
                        ),
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            blur(6.dp.toPx() * (1f - progress))
                            lens(
                                refractionHeight = 9.dp.toPx() * progress,
                                refractionAmount = 14.dp.toPx() * progress,
                                chromaticAberration = true
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = progress.coerceAtLeast(0.4f)
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 5.dp,
                                offset = DpOffset(0.dp, 1.5.dp),
                                color = Color.Black.copy(alpha = 0.15f)
                            )
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(
                                radius = 4.dp * progress,
                                alpha = progress
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(Color.White.copy(alpha = 1f - progress * 0.88f))
                        }
                    )
                    .border(
                        width = 0.6.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.11f),
                        shape = Capsule()
                    )
                    .size(36.dp, 24.dp)
            )
        } else {
            Box(
                modifier = thumbModifier
                    .clip(Capsule())
                    .background(Color.White)
                    .border(0.75.dp, Color.Black.copy(alpha = 0.12f), Capsule())
                    .size(36.dp, 24.dp)
            )
        }
    }
}

/**
 * Floating iOS 26 Liquid Glass Bottom Dock adapted from Kyant0's [LiquidBottomTabs].
 * Captures and refracts live scrolling app content beneath the dock capsule, with an
 * interactive draggable chromatic-aberration lens pill over the active tab.
 */
@Composable
fun LiquidGlassBottomDock(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    tabsCount: Int,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    tabContent: @Composable RowScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val containerColor = if (isDark) {
        Color(0xFF1E2026).copy(alpha = 0.78f)
    } else {
        Color.White.copy(alpha = 0.84f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.Black.copy(alpha = 0.15f)
    }
    val restingSelectionColor = if (isDark) {
        Color.White.copy(alpha = 0.15f)
    } else {
        Color.Black.copy(alpha = 0.085f)
    }

    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val horizontalPadPx = with(density) { 4.dp.toPx() }
        val tabWidth = ((constraints.maxWidth.toFloat() - horizontalPadPx * 2f) / tabsCount).coerceAtLeast(1f)

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, constraints.maxWidth) {
            derivedStateOf {
                val maxW = constraints.maxWidth.coerceAtLeast(1)
                val fraction = (offsetAnimation.value / maxW).fastCoerceIn(-1f, 1f)
                with(density) {
                    4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember { mutableIntStateOf(selectedTabIndex) }

        val dampedDragAnimation = remember(animationScope, tabsCount, tabWidth, animationsEnabled) {
            LiquidDampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.14f,
                animationsEnabled = animationsEnabled,
                onDragStarted = {},
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().coerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    currentOnTabSelected(targetIndex)
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }

        LaunchedEffect(selectedTabIndex) {
            if (selectedTabIndex != currentIndex) {
                currentIndex = selectedTabIndex
                dampedDragAnimation.animateToValue(selectedTabIndex.toFloat())
            }
        }

        val interactiveHighlight = remember(animationScope, animationsEnabled) {
            LiquidInteractiveHighlight(
                animationScope = animationScope,
                animationsEnabled = animationsEnabled,
                position = { size, _ ->
                    Offset(
                        if (isLtr) horizontalPadPx + (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - horizontalPadPx - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        val dockModifier = if (canUseHardwareBackdrop) {
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(22.dp.toPx())
                        lens(12.dp.toPx(), 16.dp.toPx(), depthEffect = true)
                    },
                    highlight = {
                        Highlight(
                            width = 0.85.dp,
                            blurRadius = 0.5.dp,
                            style = HighlightStyle.Default(
                                color = if (isDark) Color.White.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.92f),
                                angle = 45f
                            )
                        )
                    },
                    shadow = {
                        Shadow(
                            radius = 16.dp,
                            offset = DpOffset(0.dp, 4.dp),
                            color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.08f)
                        )
                    },
                    layerBlock = if (animationsEnabled) {
                        {
                            val progress = dampedDragAnimation.pressProgress
                            val s = lerp(1f, 1f + 8.dp.toPx() / size.width.coerceAtLeast(1f), progress)
                            scaleX = s
                            scaleY = s
                        }
                    } else null,
                    onDrawSurface = {
                        drawRect(containerColor)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.08f else 0.35f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (isDark) 0.10f else 0.02f)
                                )
                            )
                        )
                    }
                )
                .border(0.8.dp, borderColor, Capsule())
        } else {
            Modifier
                .clip(Capsule())
                .background(containerColor, Capsule())
                .border(0.8.dp, borderColor, Capsule())
        }

        // Main iOS 26/27 Liquid Glass floating dock container
        Box(
            modifier = dockModifier
                .then(interactiveHighlight.modifier)
                .height(62.dp)
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            // Sliding iOS Liquid Glass active tab capsule (soft neutral frosted pill at rest,
            // morphing into a clear chromatic-aberration refractive lens while pressing/scrubbing)
            val thumbOffsetX = with(density) { (dampedDragAnimation.value * tabWidth).toDp() }
            val thumbWidthDp = with(density) { tabWidth.toDp() }

            if (canUseHardwareBackdrop) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = if (isLtr) {
                                dampedDragAnimation.value * tabWidth
                            } else {
                                (tabsCount - 1 - dampedDragAnimation.value) * tabWidth
                            }
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { Capsule() },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                vibrancy()
                                blur(8.dp.toPx() * (1f - progress * 0.85f))
                                if (progress > 0.01f) {
                                    lens(
                                        refractionHeight = lerp(4.dp.toPx(), 14.dp.toPx(), progress),
                                        refractionAmount = lerp(8.dp.toPx(), 20.dp.toPx(), progress),
                                        chromaticAberration = true
                                    )
                                }
                            },
                            highlight = {
                                val progress = dampedDragAnimation.pressProgress
                                Highlight(
                                    width = 0.75.dp,
                                    blurRadius = 0.4.dp,
                                    alpha = lerp(0.35f, 1f, progress),
                                    style = HighlightStyle.Default(
                                        color = Color.White.copy(alpha = if (isDark) 0.45f else 0.85f),
                                        angle = 45f
                                    )
                                )
                            },
                            shadow = null,
                            innerShadow = {
                                val progress = dampedDragAnimation.pressProgress
                                InnerShadow(
                                    radius = 5.dp * progress,
                                    alpha = progress * 0.45f
                                )
                            },
                            layerBlock = {
                                scaleX = dampedDragAnimation.scaleX
                                scaleY = dampedDragAnimation.scaleY
                                val velocity = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.18f, 0.18f)
                                scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.18f, 0.18f)
                            },
                            onDrawSurface = {
                                val progress = dampedDragAnimation.pressProgress
                                val alphaScale = lerp(1f, 0.30f, progress)
                                drawRect(restingSelectionColor.copy(alpha = restingSelectionColor.alpha * alphaScale))
                            }
                        )
                        .width(thumbWidthDp)
                        .height(54.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .offset(x = thumbOffsetX)
                        .clip(Capsule())
                        .background(restingSelectionColor)
                        .width(thumbWidthDp)
                        .height(54.dp)
                )
            }

            // Tab items row (icon + label stacked vertically, interactive for taps + horizontal drag)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .then(interactiveHighlight.gestureModifier)
                    .pointerInput(tabsCount, tabWidth, isLtr, animationsEnabled) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dampedDragAnimation.press()
                            },
                            onDragEnd = {
                                val targetIndex = dampedDragAnimation.targetValue
                                    .fastRoundToInt()
                                    .coerceIn(0, tabsCount - 1)
                                currentIndex = targetIndex
                                dampedDragAnimation.animateToValue(targetIndex.toFloat())
                                currentOnTabSelected(targetIndex)
                                animationScope.launch {
                                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                                }
                                dampedDragAnimation.release()
                            },
                            onDragCancel = {
                                val targetIndex = dampedDragAnimation.targetValue
                                    .fastRoundToInt()
                                    .coerceIn(0, tabsCount - 1)
                                currentIndex = targetIndex
                                dampedDragAnimation.animateToValue(targetIndex.toFloat())
                                animationScope.launch {
                                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                                }
                                dampedDragAnimation.release()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dampedDragAnimation.updateValue(
                                    (dampedDragAnimation.targetValue + dragAmount / tabWidth * if (isLtr) 1f else -1f)
                                        .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                                )
                                animationScope.launch {
                                    offsetAnimation.snapTo(offsetAnimation.value + dragAmount)
                                }
                            }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
                content = tabContent
            )
        }
    }
}

/**
 * Floating vertical Liquid Glass Navigation Rail for tablet/foldable portrait layouts.
 */
@Composable
fun LiquidGlassNavigationRail(
    selectedIndex: Int,
    itemsCount: Int,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val containerColor = if (isDark) {
        Color(0xFF1E2026).copy(alpha = 0.78f)
    } else {
        Color.White.copy(alpha = 0.84f)
    }
    val borderColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.15f)
    val selectionColor = if (isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.085f)
    val targetOffsetY = (selectedIndex.coerceIn(0, (itemsCount - 1).coerceAtLeast(0)) * 52).dp
    val indicatorOffsetY by if (animationsEnabled) {
        animateDpAsState(
            targetValue = targetOffsetY,
            animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
            label = "verticalDockIndicatorY"
        )
    } else {
        rememberUpdatedState(targetOffsetY)
    }

    Box(
        modifier = modifier
            .padding(vertical = 16.dp, horizontal = 10.dp)
            .liquidGlassSurface(
                backdrop = backdrop,
                shape = Capsule(),
                surfaceColor = containerColor,
                blurRadius = 14.dp,
                refractionHeight = 14.dp,
                refractionAmount = 18.dp,
                shadowRadius = 16.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.36f else 0.08f),
                borderColor = borderColor
            )
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(y = indicatorOffsetY)
                .size(48.dp)
                .clip(CircleShape)
                .background(selectionColor)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            content()
        }
    }
}

/**
 * Liquid Glass Segmented Control (used for ThemeModeSelector and Split-View Recent/Cluster tabs).
 */
@Composable
fun LiquidGlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = LocalLiquidGlassAnimations.current,
    backdrop: Backdrop? = null,
    itemTrailing: (@Composable (Int) -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val resolvedBackdrop = resolveLiquidBackdrop(backdrop, preferLiveBackdrop = false)
    val trackColor = if (isDark) {
        Color(0xFF767680).copy(alpha = 0.28f)
    } else {
        Color(0xFF767680).copy(alpha = 0.12f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    val pillSurfaceColor = if (isDark) {
        Color(0xFF636366).copy(alpha = 0.88f)
    } else {
        Color.White.copy(alpha = 0.96f)
    }
    val pillBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    val trackBackdrop = rememberLayerBackdrop()
    var containerWidth by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val count = options.size.coerceAtLeast(1)
    val segmentWidthDp = with(density) { (containerWidth.toFloat() / count).toDp() }
    val targetOffset = with(density) { (containerWidth.toFloat() / count * selectedIndex).toDp() }
    val indicatorOffset by if (animationsEnabled) {
        animateDpAsState(
            targetValue = targetOffset,
            animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
            label = "liquidSegmentOffset"
        )
    } else {
        rememberUpdatedState(targetOffset)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .onSizeChanged { containerWidth = it.width }
    ) {
        // Track background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (canUseHardwareBackdrop) Modifier.layerBackdrop(trackBackdrop) else Modifier)
                .clip(Capsule())
                .background(trackColor)
                .border(0.5.dp, borderColor, Capsule())
        )

        // Sliding iOS frosted glass capsule indicator
        if (containerWidth > 0) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidthDp)
                    .fillMaxHeight()
                    .padding(3.dp)
                    .liquidGlassSurface(
                        backdrop = if (canUseHardwareBackdrop) {
                            rememberCombinedBackdrop(resolvedBackdrop, trackBackdrop)
                        } else {
                            resolvedBackdrop
                        },
                        shape = Capsule(),
                        surfaceColor = pillSurfaceColor,
                        blurRadius = 4.dp,
                        refractionHeight = 6.dp,
                        refractionAmount = 10.dp,
                        shadowRadius = 4.dp,
                        shadowColor = Color.Black.copy(alpha = if (isDark) 0.24f else 0.10f),
                        borderColor = pillBorderColor
                    )
            )
        }

        // Segment labels
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, title ->
                val isSelected = selectedIndex == index
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(Capsule())
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelected(index) },
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isSelected) {
                            androidx.compose.ui.text.font.FontWeight.SemiBold
                        } else {
                            androidx.compose.ui.text.font.FontWeight.Medium
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1
                    )
                    itemTrailing?.invoke(index)
                }
            }
        }
    }
}
