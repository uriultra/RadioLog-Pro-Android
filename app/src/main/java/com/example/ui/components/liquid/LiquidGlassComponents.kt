package com.example.ui.components.liquid

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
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
    blurRadius: Dp = 2.dp,
    refractionHeight: Dp = 5.5.dp,
    refractionAmount: Dp = 4.8.dp,
    chromaticAberration: Boolean = true,
    highlightAlpha: Float = 1f,
    innerShadowAlpha: Float = -1f,
    pressScaleDelta: Dp = 4.5.dp,
    shadowRadius: Dp = 8.dp,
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
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.05f)
    }

    if (!canUseHardwareBackdrop) {
        val fallbackFill = if (tintColor != Color.Unspecified) {
            tintColor.copy(alpha = 0.96f)
        } else {
            surfaceColor
        }
        return this
            .clip(shape)
            .background(fallbackFill, shape)
            .then(
                if (resolvedBorderColor.alpha > 0.001f) {
                    Modifier.border(0.6.dp, resolvedBorderColor, shape)
                } else {
                    Modifier
                }
            )
    }

    val currentSurfaceColor by rememberUpdatedState(surfaceColor)
    val currentTintColor by rememberUpdatedState(tintColor)
    val currentIsInteractive by rememberUpdatedState(isInteractive)
    val currentRefractionHeight by rememberUpdatedState(refractionHeight)
    val currentRefractionAmount by rememberUpdatedState(refractionAmount)
    val currentBlurRadius by rememberUpdatedState(blurRadius)
    val currentHighlightAlpha by rememberUpdatedState(highlightAlpha)
    val currentInnerShadowAlpha by rememberUpdatedState(innerShadowAlpha)
    val currentShadowRadius by rememberUpdatedState(shadowRadius)
    val currentShadowColor by rememberUpdatedState(shadowColor)
    val currentChromatic by rememberUpdatedState(chromaticAberration)
    val currentIsDark by rememberUpdatedState(isDark)
    val currentAnimationsEnabled by rememberUpdatedState(animationsEnabled)

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            val disabledFlat = currentRefractionHeight <= 0.dp && currentHighlightAlpha <= 0f
            if (!disabledFlat) {
                val progress = if (currentIsInteractive && interactiveHighlight != null) {
                    interactiveHighlight.pressProgress
                } else {
                    0f
                }
                vibrancy()
                val dynamicBlur = currentBlurRadius.toPx() * (1f - progress * 0.45f)
                if (dynamicBlur > 0.05f) {
                    blur(dynamicBlur)
                }
                if (currentRefractionHeight > 0.dp && currentRefractionAmount > 0.dp) {
                    val restH = currentRefractionHeight.toPx()
                    val restA = currentRefractionAmount.toPx()
                    lens(
                        refractionHeight = lerp(restH, restH * 1.35f, progress),
                        refractionAmount = lerp(restA, restA * 1.45f, progress),
                        depthEffect = true,
                        chromaticAberration = currentChromatic
                    )
                }
            }
        },
        highlight = {
            val hAlpha = currentHighlightAlpha
            if (hAlpha <= 0f) {
                null
            } else {
                val progress = if (currentIsInteractive && interactiveHighlight != null) {
                    interactiveHighlight.pressProgress
                } else {
                    0f
                }
                Highlight.Ambient.copy(
                    width = Highlight.Ambient.width / 1.3f,
                    blurRadius = Highlight.Ambient.blurRadius / 1.3f,
                    alpha = (hAlpha * (if (currentIsDark) 0.55f else 0.72f) * lerp(0.88f, 1f, progress)).coerceIn(0f, 1f)
                )
            }
        },
        shadow = {
            val sRadius = currentShadowRadius
            if (sRadius <= 0.dp) {
                null
            } else {
                Shadow(
                    radius = sRadius,
                    offset = DpOffset(0.dp, 2.dp),
                    color = currentShadowColor
                )
            }
        },
        innerShadow = {
            val disabledFlat = currentRefractionHeight <= 0.dp && currentHighlightAlpha <= 0f
            if (disabledFlat) {
                null
            } else {
                val progress = if (currentIsInteractive && interactiveHighlight != null) {
                    interactiveHighlight.pressProgress
                } else {
                    0f
                }
                val baseInner = if (currentInnerShadowAlpha >= 0f) currentInnerShadowAlpha else 0.05f
                InnerShadow(
                    radius = 1.dp,
                    alpha = if (currentIsInteractive) lerp(baseInner, 0.10f, progress) else baseInner.coerceAtMost(0.05f)
                )
            }
        },
        layerBlock = {
            if (currentIsInteractive && interactiveHighlight != null) {
                val width = size.width
                val height = size.height
                if (width > 0f && height > 0f) {
                    val progress = interactiveHighlight.pressProgress
                    val isWidePill = width > height * 1.6f
                    val targetScale = if (currentAnimationsEnabled) {
                        if (isWidePill) 1.032f else 1.10f
                    } else {
                        1.015f
                    }
                    val scaleFactor = lerp(1f, targetScale, progress)
                    val offset = interactiveHighlight.offset
                    if (currentAnimationsEnabled) {
                        if (isWidePill) {
                            val maxShift = 2.dp.toPx()
                            translationX = (offset.x * 0.03f).coerceIn(-maxShift, maxShift)
                            translationY = (offset.y * 0.03f).coerceIn(-maxShift, maxShift)
                        } else {
                            val maxOffset = size.minDimension.coerceAtLeast(1f)
                            translationX = maxOffset * tanh(0.04f * offset.x / maxOffset)
                            translationY = maxOffset * tanh(0.04f * offset.y / maxOffset)
                        }
                    } else {
                        translationX = 0f
                        translationY = 0f
                    }

                    scaleX = scaleFactor
                    scaleY = scaleFactor
                }
            } else {
                translationX = 0f
                translationY = 0f
                scaleX = 1f
                scaleY = 1f
            }
        },
        onDrawSurface = {
            val progress = if (currentIsInteractive && interactiveHighlight != null) {
                interactiveHighlight.pressProgress
            } else {
                0f
            }
            val tint = currentTintColor
            if (tint != Color.Unspecified) {
                drawRect(tint.copy(alpha = 0.96f))
                if (currentIsInteractive && progress > 0f) {
                    drawRect(Color.White.copy(alpha = 0.14f * progress))
                }
            } else {
                drawRect(currentSurfaceColor)
                if (currentIsInteractive && progress > 0f) {
                    drawRect(Color.White.copy(alpha = (if (currentIsDark) 0.12f else 0.16f) * progress))
                }
            }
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
    shape: Shape = CircleShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    backdrop: Backdrop? = null,
    preferLiveBackdrop: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val resolvedShape: Shape = CircleShape
    if (!LocalLiquidGlassEnabled.current) {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = resolvedShape,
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

    val glassShape: Shape = resolvedShape
    val containerColor = colors.containerColor
    val contentColor = if (enabled) {
        colors.contentColor
    } else if (isDark) {
        Color.White.copy(alpha = 0.44f)
    } else {
        Color(0xFF3C3C43).copy(alpha = 0.65f)
    }
    val disabledSurface = if (isDark) {
        Color(0xFF3A3C42)
    } else {
        Color(0xFFB4B4B8)
    }
    val activeFillColor by if (animationsEnabled) {
        animateColorAsState(
            targetValue = if (enabled) containerColor else disabledSurface,
            label = "liquidBtnFill"
        )
    } else {
        rememberUpdatedState(if (enabled) containerColor else disabledSurface)
    }
    val tint = if (enabled) activeFillColor else Color.Unspecified

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = 44.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = glassShape,
                surfaceColor = activeFillColor,
                tintColor = tint,
                blurRadius = if (enabled) 2.dp else 0.dp,
                refractionHeight = if (enabled) 6.dp else 0.dp,
                refractionAmount = if (enabled) 8.dp else 0.dp,
                chromaticAberration = enabled,
                highlightAlpha = if (enabled) 1f else 0f,
                pressScaleDelta = 5.5.dp,
                shadowRadius = if (enabled) 8.dp else 0.dp,
                shadowColor = if (enabled) Color.Black.copy(alpha = if (isDark) 0.28f else 0.08f) else Color.Transparent,
                borderColor = Color.Transparent,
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
    shape: Shape = CircleShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    backdrop: Backdrop? = null,
    preferLiveBackdrop: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val resolvedShape: Shape = CircleShape
    if (!LocalLiquidGlassEnabled.current) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = resolvedShape,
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

    val glassShape: Shape = resolvedShape
    val defaultOutlinedColors = ButtonDefaults.outlinedButtonColors()
    val resolvedEnabledContentColor = if (colors.contentColor == defaultOutlinedColors.contentColor) {
        MaterialTheme.colorScheme.primary
    } else {
        colors.contentColor
    }
    val contentColor = if (enabled) resolvedEnabledContentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val surfaceColor = if (isDark) {
        Color(0xFF282B33).copy(alpha = if (enabled) 0.82f else 0.50f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.88f else 0.62f)
    }
    val customBorderColor = when {
        !enabled -> Color.Transparent
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> Color.Black.copy(alpha = 0.05f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = 44.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = glassShape,
                surfaceColor = surfaceColor,
                blurRadius = 3.dp,
                refractionHeight = if (enabled) 6.dp else 0.dp,
                refractionAmount = if (enabled) 8.dp else 0.dp,
                chromaticAberration = enabled,
                highlightAlpha = if (enabled) 1f else 0f,
                pressScaleDelta = 5.5.dp,
                shadowRadius = if (enabled) 8.dp else 0.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.08f),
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
    shape: Shape = CircleShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    backdrop: Backdrop? = null,
    content: @Composable RowScope.() -> Unit
) {
    val resolvedShape: Shape = CircleShape
    if (!LocalLiquidGlassEnabled.current) {
        TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = resolvedShape,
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

    val glassShape: Shape = CircleShape
    val defaultTextColors = ButtonDefaults.textButtonColors()
    val resolvedEnabledContentColor = if (colors.contentColor == defaultTextColors.contentColor) {
        MaterialTheme.colorScheme.primary
    } else {
        colors.contentColor
    }
    val contentColor = if (enabled) resolvedEnabledContentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val surfaceColor = if (isDark) {
        Color(0xFF282B33).copy(alpha = if (enabled) 0.80f else 0.46f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.86f else 0.60f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = if (enabled) 0.10f else 0.0f)
    } else {
        Color.Black.copy(alpha = if (enabled) 0.05f else 0.0f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 38.dp)
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = glassShape,
                surfaceColor = surfaceColor,
                blurRadius = 3.dp,
                refractionHeight = if (enabled) 5.5.dp else 0.dp,
                refractionAmount = if (enabled) 7.5.dp else 0.dp,
                chromaticAberration = enabled,
                highlightAlpha = if (enabled) 1f else 0f,
                pressScaleDelta = 5.dp,
                shadowRadius = if (enabled) 7.dp else 0.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.24f else 0.07f),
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
        Color(0xFF282B33).copy(alpha = if (enabled) 0.82f else 0.48f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.90f else 0.62f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.05f)
    }
    val iconContentColor = when {
        !enabled -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.38f)
        tint != Color.Unspecified -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onBackground
    }

    Box(
        modifier = modifier
            .size(46.dp)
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
                    highlight.gestureModifier
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidGlassSurface(
                    backdrop = resolvedBackdrop,
                    shape = CircleShape,
                    surfaceColor = orbSurface,
                    tintColor = if (enabled) tint else Color.Unspecified,
                    blurRadius = 3.dp,
                    refractionHeight = if (enabled) 6.dp else 0.dp,
                    refractionAmount = if (enabled) 8.dp else 0.dp,
                    chromaticAberration = enabled,
                    highlightAlpha = if (enabled) 1f else 0f,
                    pressScaleDelta = 6.dp,
                    shadowRadius = if (enabled) 8.dp else 0.dp,
                    shadowColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.08f),
                    borderColor = borderColor,
                    interactiveHighlight = highlight,
                    isInteractive = enabled
                )
                .clip(CircleShape)
                .then(if (enabled) highlight.modifier else Modifier),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                content()
            }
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
                shape = CircleShape,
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
        isDark -> Color(0xFF282B33).copy(alpha = 0.82f)
        else -> Color.White.copy(alpha = 0.88f)
    }
    val effectiveBorder = when {
        borderColor != Color.Unspecified -> borderColor
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> Color.Black.copy(alpha = 0.05f)
    }

    Row(
        modifier = modifier
            .liquidGlassSurface(
                backdrop = resolvedBackdrop,
                shape = CircleShape,
                surfaceColor = effectiveSurface,
                tintColor = effectiveTint,
                blurRadius = 3.dp,
                refractionHeight = 5.5.dp,
                refractionAmount = 7.5.dp,
                chromaticAberration = true,
                highlightAlpha = 1f,
                pressScaleDelta = 5.dp,
                shadowRadius = 7.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.26f else 0.08f),
                borderColor = effectiveBorder,
                interactiveHighlight = if (onClick != null) highlight else null,
                isInteractive = onClick != null
            )
            .clip(CircleShape)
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
            shape = CircleShape,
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
    val chipSurface = if (isDark) Color(0xFF282B33).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.88f)
    val chipBorder = when {
        isErrorChip -> MaterialTheme.colorScheme.error.copy(alpha = if (isDark) 0.32f else 0.24f)
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> Color.Black.copy(alpha = 0.05f)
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

    var isPointerDown by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val dampedDragAnimation = remember(animationScope, animationsEnabled, enabled) {
        LiquidDampedDragAnimation(
            animationScope = animationScope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.50f,
            animationsEnabled = animationsEnabled,
            valueDampingRatio = 0.84f,
            valueStiffness = 430f,
            scaleDampingRatio = 0.76f,
            scaleStiffness = 240f,
            pressProgressInStiffness = 2800f,
            pressProgressReleaseStiffness = 380f,
            minSettlePulseMs = 115L,
            settleReleaseThresholdFrac = 0.16f,
            dragTrackStiffness = 2000f,
            maxOvershootFraction = 0f,
            useFrameSpringLoop = true,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> }
        )
    }

    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (!isPointerDown && target != fraction) {
            fraction = target
            dampedDragAnimation.animateToValue(target)
        }
    }

    val trackBackdrop = rememberLayerBackdrop()

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 44.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .then(
                if (enabled && onCheckedChange != null) {
                    Modifier.pointerInput(dampedDragAnimation, enabled, isLtr, dragWidth) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            isPointerDown = true
                            val startFraction = if (currentChecked) 1f else 0f
                            var totalDragX = 0f
                            var totalDragY = 0f
                            var didDrag = false
                            var cancelled = false
                            val dragSlop = with(density) { 4.dp.toPx() }
                            val verticalCancelSlop = with(density) { 14.dp.toPx() }
                            dampedDragAnimation.press()
                            val pointerId = down.id
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                    if (change == null) {
                                        cancelled = true
                                        break
                                    }
                                    if (change.changedToUpIgnoreConsumed()) {
                                        change.consume()
                                        break
                                    }
                                    if (!change.pressed) {
                                        cancelled = true
                                        break
                                    }
                                    val delta = change.positionChange()
                                    totalDragX += delta.x
                                    totalDragY += delta.y
                                    if (!didDrag && abs(totalDragY) >= verticalCancelSlop && abs(totalDragY) > abs(totalDragX) * 1.5f) {
                                        cancelled = true
                                        break
                                    }
                                    if (!didDrag && abs(totalDragX) >= dragSlop) {
                                        didDrag = true
                                    }
                                    if (didDrag) {
                                        change.consume()
                                        val deltaFrac = (if (isLtr) totalDragX else -totalDragX) / dragWidth.coerceAtLeast(1f)
                                        val nextFrac = (startFraction + deltaFrac).fastCoerceIn(0f, 1f)
                                        fraction = nextFrac
                                        dampedDragAnimation.updateValue(nextFrac)
                                    }
                                }
                            } catch (_: Throwable) {
                                cancelled = true
                            } finally {
                                isPointerDown = false
                                val nextChecked = when {
                                    cancelled -> currentChecked
                                    didDrag -> fraction >= 0.5f
                                    else -> !currentChecked
                                }
                                val targetFrac = if (nextChecked) 1f else 0f
                                fraction = targetFrac
                                dampedDragAnimation.settleAndRelease(targetFrac, skipMinPulse = didDrag)
                                if (!cancelled && nextChecked != currentChecked) {
                                    currentOnChange?.invoke(nextChecked)
                                }
                            }
                        }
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
                .clip(CircleShape)
                .drawBehind {
                    val v = dampedDragAnimation.value.fastCoerceIn(0f, 1f)
                    drawRect(lerp(trackColor, accentColor, v))
                }
                .size(64.dp, 28.dp)
        )

        val thumbModifier = Modifier
            .graphicsLayer {
                val v = dampedDragAnimation.value.fastCoerceIn(0f, 1f)
                val pad = 2.dp.toPx()
                translationX = if (isLtr) {
                    lerp(pad, pad + dragWidth, v)
                } else {
                    lerp(-pad, -(pad + dragWidth), v)
                }
            }

        if (canUseHardwareBackdrop) {
            Box(
                modifier = thumbModifier
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            resolvedBackdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val progress = dampedDragAnimation.pressProgress
                                val sx = lerp(0.70f, 0.76f, progress)
                                val sy = lerp(0.55f, 0.72f, progress)
                                scale(sx, sy) {
                                    drawBackdrop()
                                }
                            }
                        ),
                        shape = { CircleShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            blur(1.dp.toPx() * (1f - progress))
                            lens(
                                refractionHeight = 4.5.dp.toPx() * progress,
                                refractionAmount = 7.dp.toPx() * progress,
                                depthEffect = false,
                                chromaticAberration = false
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.4f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = progress.coerceAtLeast(0.32f)
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 3.dp,
                                offset = DpOffset(0.dp, 1.dp),
                                color = Color.Black.copy(alpha = 0.14f)
                            )
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(
                                radius = 2.5.dp * progress,
                                alpha = progress * 0.35f
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 55f
                            scaleX /= 1f - (velocity * 0.55f).fastCoerceIn(-0.14f, 0.14f)
                            scaleY *= 1f - (velocity * 0.18f).fastCoerceIn(-0.10f, 0.10f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress.coerceIn(0f, 1f)
                            val glassAmount = progress * kotlin.math.sqrt(progress)
                            val clearDepth = if (isDark) 0.88f else 0.84f
                            drawRect(Color.White.copy(alpha = (1f - glassAmount * clearDepth).coerceIn(0f, 1f)))
                        }
                    )
                    .size(38.dp, 24.dp)
            )
        } else {
            Box(
                modifier = thumbModifier
                    .clip(CircleShape)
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
                minSettlePulseMs = 110L,
                settleReleaseThresholdFrac = 0.08f,
                dragTrackStiffness = 2000f,
                maxOvershootFraction = 0f,
                useFrameSpringLoop = true,
                onDragStarted = {
                    didDrag = true
                },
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

        fun rawValueForX(x: Float): Float {
            val ratio = (x / trackWidth.toFloat()).fastCoerceIn(0f, 1f)
            return if (isLtr) {
                valueRange.start + (valueRange.endInclusive - valueRange.start) * ratio
            } else {
                valueRange.endInclusive - (valueRange.endInclusive - valueRange.start) * ratio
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
                    .clip(CircleShape)
                    .background(trackColor)
                    .height(6.dp)
                    .fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .clip(CircleShape)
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
                        shape = { CircleShape },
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
                        shape = CircleShape
                    )
                    .size(36.dp, 24.dp)
            )
        } else {
            Box(
                modifier = thumbModifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.75.dp, Color.Black.copy(alpha = 0.12f), CircleShape)
                    .size(36.dp, 24.dp)
            )
        }

        // Stationary full-bounds gesture layer: zero coordinate-space drift while thumb translates.
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(dampedDragAnimation, trackWidth, valueRange, steps, isLtr) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        didDrag = true
                        var moved = false
                        var cancelled = false
                        val startRaw = rawValueForX(down.position.x)
                        var lastRaw = startRaw
                        dampedDragAnimation.press()
                        dampedDragAnimation.updateValue(startRaw)
                        val startSnapped = snapToStep(startRaw)
                        currentOnChange(startSnapped)
                        val pointerId = down.id
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                if (change == null) {
                                    cancelled = true
                                    break
                                }
                                if (change.changedToUpIgnoreConsumed()) {
                                    change.consume()
                                    break
                                }
                                if (!change.pressed) {
                                    cancelled = true
                                    break
                                }
                                val delta = change.positionChange()
                                if (delta != Offset.Zero) {
                                    moved = true
                                    change.consume()
                                    lastRaw = rawValueForX(change.position.x)
                                    dampedDragAnimation.updateValue(lastRaw)
                                    currentOnChange(snapToStep(lastRaw))
                                }
                            }
                        } catch (_: Throwable) {
                            cancelled = true
                        } finally {
                            val finalVal = snapToStep(lastRaw)
                            didDrag = false
                            dampedDragAnimation.settleAndRelease(finalVal, skipMinPulse = moved && !cancelled)
                            if (!cancelled) {
                                currentOnChange(finalVal)
                            }
                        }
                    }
                }
        )
    }
}

/**
 * Floating iOS 26 Liquid Glass Bottom Dock adapted from Kyant0's [LiquidBottomTabs].
 * Captures and refracts live scrolling app content beneath the dock capsule, with an
 * interactive draggable chromatic-aberration lens pill over the active tab.
 */
private fun buildPinchedDockPath(
    width: Float,
    height: Float,
    centerX: Float,
    pinchDepth: Float,
    flatHalfWidth: Float,
    transitionWidth: Float,
    targetPath: androidx.compose.ui.graphics.Path = androidx.compose.ui.graphics.Path()
): androidx.compose.ui.graphics.Path {
    targetPath.reset()
    val safeW = width.coerceAtLeast(1f)
    val safeH = height.coerceAtLeast(1f)
    if (pinchDepth <= 0.05f) {
        val r = safeH / 2f
        targetPath.addRoundRect(
            androidx.compose.ui.geometry.RoundRect(0f, 0f, safeW, safeH, CornerRadius(r, r))
        )
        return targetPath
    }
    val maxPinch = (safeH * 0.22f).coerceAtLeast(0f)
    val depth = pinchDepth.coerceIn(0f, maxPinch)
    val transW = transitionWidth.coerceAtLeast(1f)
    fun bell(x: Float): Float {
        val dist = abs(x - centerX)
        return when {
            dist <= flatHalfWidth -> 1f
            dist >= flatHalfWidth + transW -> 0f
            else -> {
                val u = (dist - flatHalfWidth) / transW
                0.5f * (1f + kotlin.math.cos(Math.PI * u).toFloat())
            }
        }
    }
    // Keep both ends strictly circular semicircles centered at (safeH/2, safeH/2) and (safeW-safeH/2, safeH/2),
    // joined directly onto the single smooth monotonic cosine bell curve.
    val topStartX = (safeH / 2f).coerceAtMost(safeW / 2f)
    val topEndX = (safeW - safeH / 2f).coerceAtLeast(topStartX)
    val leftY = depth * bell(topStartX)
    val rightY = depth * bell(topEndX)
    val rLSmooth = ((safeH - 2f * leftY) / 2f).coerceAtLeast(1f)
    val rRSmooth = ((safeH - 2f * rightY) / 2f).coerceAtLeast(1f)
    val steps = 48
    val span = (topEndX - topStartX).coerceAtLeast(0f)

    targetPath.moveTo(topStartX, leftY)
    if (span > 0.5f) {
        for (i in 1..steps) {
            val x = topStartX + span * (i.toFloat() / steps)
            val y = depth * bell(x)
            targetPath.lineTo(x, y)
        }
    } else {
        targetPath.lineTo(topEndX, rightY)
    }
    // Right circular semicircle (270° -> 90°, clockwise)
    targetPath.arcTo(
        rect = androidx.compose.ui.geometry.Rect(
            left = topEndX - rRSmooth,
            top = rightY,
            right = topEndX + rRSmooth,
            bottom = safeH - rightY
        ),
        startAngleDegrees = -90f,
        sweepAngleDegrees = 180f,
        forceMoveTo = false
    )
    if (span > 0.5f) {
        for (i in steps - 1 downTo 0) {
            val x = topStartX + span * (i.toFloat() / steps)
            val y = safeH - depth * bell(x)
            targetPath.lineTo(x, y)
        }
    } else {
        targetPath.lineTo(topStartX, safeH - leftY)
    }
    // Left circular semicircle (90° -> 270°, clockwise)
    targetPath.arcTo(
        rect = androidx.compose.ui.geometry.Rect(
            left = topStartX - rLSmooth,
            top = leftY,
            right = topStartX + rLSmooth,
            bottom = safeH - leftY
        ),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 180f,
        forceMoveTo = false
    )
    targetPath.close()
    return targetPath
}

private const val SubtleLiquidLensAgsl = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float dispersion;

float sdCapsule(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdCapsule(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float radius = min(halfSize.x, halfSize.y);
    float2 centeredCoord = (coord + offset) - halfSize;

    float sd = sdCapsule(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float2 grad = normalize(gradSdCapsule(centeredCoord, halfSize, radius) + depthEffect * normalize(centeredCoord));
    float2 refractedCoord = coord + d * grad;

    if (dispersion <= 0.001) {
        return content.eval(refractedCoord);
    }

    float intensity = dispersion * ((centeredCoord.x * centeredCoord.y) / max(halfSize.x * halfSize.y, 1.0));
    float2 disp = d * grad * intensity;
    half4 r = content.eval(refractedCoord + disp);
    half4 g = content.eval(refractedCoord);
    half4 b = content.eval(refractedCoord - disp);
    half a = (r.a + g.a + b.a) / 3.0;
    return half4(r.r, g.g, b.b, a);
}
"""

private fun com.kyant.backdrop.BackdropEffectScope.subtleChromaticLens(
    refractionHeight: Float,
    refractionAmount: Float,
    depthEffect: Boolean = true,
    dispersion: Float = 0.20f
) {
    if (refractionHeight <= 0f || refractionAmount <= 0f) return
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        lens(
            refractionHeight = refractionHeight,
            refractionAmount = refractionAmount,
            depthEffect = depthEffect,
            chromaticAberration = false
        )
        return
    }
    if (padding > 0f) {
        padding = (padding - refractionHeight).coerceAtLeast(0f)
    }
    val shader = obtainRuntimeShader("SubtleLiquidLens", SubtleLiquidLensAgsl).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("offset", -padding, -padding)
        setFloatUniform("refractionHeight", refractionHeight)
        setFloatUniform("refractionAmount", -refractionAmount)
        setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
        setFloatUniform("dispersion", dispersion)
    }
    val runtimeEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
    val current = renderEffect
    renderEffect = if (current != null) {
        android.graphics.RenderEffect.createChainEffect(runtimeEffect, current)
    } else {
        runtimeEffect
    }
}

val LocalLiquidDockTabColorOverride = androidx.compose.runtime.compositionLocalOf<Color?> { null }
val LocalLiquidDockLensActiveProgress = androidx.compose.runtime.compositionLocalOf { 0f }

@Composable
fun LiquidGlassBottomDock(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    tabsCount: Int,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    pagerPosition: Float = selectedTabIndex.toFloat(),
    isPagerScrolling: Boolean = false,
    pagerPositionProvider: (() -> Float)? = null,
    isPagerScrollingProvider: (() -> Boolean)? = null,
    tabContent: @Composable RowScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val containerColor = if (isDark) {
        Color(0xFF1E222B).copy(alpha = 0.44f)
    } else {
        Color.White.copy(alpha = 0.48f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.30f)
    } else {
        Color.Black.copy(alpha = 0.18f)
    }
    val restingSelectionColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.055f)
    }

    val dockCapsuleBackdrop = rememberLayerBackdrop()
    val tintedTabsBackdrop = rememberLayerBackdrop()
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentSelectedTabIndex by rememberUpdatedState(selectedTabIndex)
    val currentPagerPosition by rememberUpdatedState(pagerPosition)
    val currentIsPagerScrolling by rememberUpdatedState(isPagerScrolling)
    val currentPagerPosProvider by rememberUpdatedState(pagerPositionProvider)
    val currentIsScrollingProvider by rememberUpdatedState(isPagerScrollingProvider)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val horizontalPadPx = with(density) { 4.dp.toPx() }
        val dockWidthPx = constraints.maxWidth.toFloat()
        val tabWidth = ((dockWidthPx - horizontalPadPx * 2f) / tabsCount).coerceAtLeast(1f)
        val thumbWidthDp = with(density) { tabWidth.toDp() }

        val offsetAnimation = remember { Animatable(0f) }
        var rawDragOffsetPx by remember { mutableFloatStateOf(0f) }
        val panelOffset by remember(density, constraints.maxWidth) {
            derivedStateOf {
                val maxW = constraints.maxWidth.coerceAtLeast(1)
                val currentOffset = if (rawDragOffsetPx != 0f) rawDragOffsetPx else offsetAnimation.value
                val fraction = (currentOffset / maxW).fastCoerceIn(-1f, 1f)
                with(density) {
                    2.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember { mutableIntStateOf(selectedTabIndex) }
        var isDockGestureActive by remember { mutableStateOf(false) }
        var pendingTargetIndex by remember { mutableStateOf<Int?>(null) }

        val dampedDragAnimation = remember(animationScope, tabsCount, animationsEnabled) {
            LiquidDampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).coerceAtLeast(0).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.22f,
                animationsEnabled = animationsEnabled,
                valueDampingRatio = 0.72f,
                valueStiffness = 560f,
                scaleDampingRatio = 0.42f,
                scaleStiffness = 300f,
                boostedValueDampingRatio = 0.56f,
                boostedValueStiffness = 480f,
                boostedScaleDampingRatio = 0.30f,
                boostedScaleStiffness = 280f,
                boostedPressedScale = 1.29f,
                minSettlePulseMs = 140L,
                settleReleaseThresholdFrac = 0.08f,
                useFrameSpringLoop = true,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> }
            )
        }

        val manualDragProgress by animateFloatAsState(
            targetValue = if (dampedDragAnimation.isBoostedJiggleActive) 1f else 0f,
            animationSpec = if (animationsEnabled) {
                spring(dampingRatio = 0.85f, stiffness = 520f)
            } else {
                snap()
            },
            label = "dockManualDragGlass"
        )

        LaunchedEffect(dampedDragAnimation, tabsCount) {
            val maxIdx = (tabsCount - 1).coerceAtLeast(0).toFloat()
            snapshotFlow {
                val scrolling = currentIsScrollingProvider?.invoke() ?: currentIsPagerScrolling
                val pos = currentPagerPosProvider?.invoke() ?: currentPagerPosition
                Triple(scrolling, pos, currentSelectedTabIndex)
            }.collect { (scrolling, pos, targetTab) ->
                if (isDockGestureActive) return@collect
                val pending = pendingTargetIndex
                if (pending != null) {
                    if (!scrolling && targetTab == pending) {
                        pendingTargetIndex = null
                    }
                    return@collect
                }
                if (scrolling) {
                    val clamped = pos.fastCoerceIn(0f, maxIdx)
                    dampedDragAnimation.snapValueWithoutPress(clamped)
                    currentIndex = clamped.fastRoundToInt().coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
                } else if (targetTab != currentIndex || abs(dampedDragAnimation.targetValue - targetTab.toFloat()) > 0.001f) {
                    currentIndex = targetTab
                    dampedDragAnimation.slideToValueWithoutPress(targetTab.toFloat())
                }
            }
        }

        val dockHeightPx = with(density) { 62.dp.toPx() }
        val maxDockPinchPx = with(density) { 3.6.dp.toPx() }
        val pinchFlatHalfPx = tabWidth * 0.36f
        val pinchTransitionPx = tabWidth * 0.68f

        fun currentDockPinchCenterAndDepth(): Pair<Float, Float> {
            val progress = dampedDragAnimation.pressProgress
            val curPos = if (isLtr) {
                dampedDragAnimation.value
            } else {
                (tabsCount - 1 - dampedDragAnimation.value)
            }
            val centerX = horizontalPadPx + curPos * tabWidth + tabWidth / 2f
            val depth = maxDockPinchPx * progress * lerp(0.55f, 1f, manualDragProgress)
            return centerX to depth
        }

        val pinchedDockShape = remember(horizontalPadPx, tabWidth, tabsCount, isLtr, dockHeightPx, maxDockPinchPx) {
            object : androidx.compose.ui.graphics.Shape {
                override fun createOutline(
                    size: Size,
                    layoutDirection: LayoutDirection,
                    density: androidx.compose.ui.unit.Density
                ): androidx.compose.ui.graphics.Outline {
                    val (cx, depth) = currentDockPinchCenterAndDepth()
                    return androidx.compose.ui.graphics.Outline.Generic(
                        buildPinchedDockPath(
                            width = size.width,
                            height = size.height,
                            centerX = cx,
                            pinchDepth = depth,
                            flatHalfWidth = pinchFlatHalfPx,
                            transitionWidth = pinchTransitionPx
                        )
                    )
                }
            }
        }

        val dockModifier = if (canUseHardwareBackdrop) {
            Modifier
                .graphicsLayer {
                    translationX = panelOffset
                    val (_, depth) = currentDockPinchCenterAndDepth()
                    if (depth > 0.05f) {
                        clip = true
                        shape = pinchedDockShape
                    } else {
                        clip = false
                    }
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(2.dp.toPx())
                        lens(
                            refractionHeight = 16.dp.toPx(),
                            refractionAmount = 24.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        Highlight.Default.copy(
                            width = 0.85.dp,
                            blurRadius = 0.5.dp,
                            alpha = if (isDark) 0.50f else 0.78f
                        )
                    },
                    shadow = {
                        val (_, depth) = currentDockPinchCenterAndDepth()
                        val shadowAlpha = if (isDark) 0.34f else 0.10f
                        Shadow(
                            radius = 18.dp,
                            offset = DpOffset(0.dp, 6.dp),
                            color = Color.Black.copy(
                                alpha = shadowAlpha * (1f - (depth / maxDockPinchPx.coerceAtLeast(1f)) * 0.65f).coerceIn(0.35f, 1f)
                            )
                        )
                    },
                    innerShadow = {
                        InnerShadow(
                            radius = 1.dp,
                            alpha = 0.04f
                        )
                    },
                    exportedBackdrop = dockCapsuleBackdrop,
                    onDrawSurface = {
                        val (cx, depth) = currentDockPinchCenterAndDepth()
                        if (depth > 0.05f) {
                            val path = buildPinchedDockPath(
                                width = size.width,
                                height = size.height,
                                centerX = cx,
                                pinchDepth = depth,
                                flatHalfWidth = pinchFlatHalfPx,
                                transitionWidth = pinchTransitionPx
                            )
                            drawPath(path = path, color = containerColor)
                            val strokePx = 1.dp.toPx()
                            drawPath(
                                path = path,
                                color = borderColor,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
                            )
                        } else {
                            drawRect(containerColor)
                            val strokePx = 1.dp.toPx()
                            val half = strokePx / 2f
                            drawRoundRect(
                                color = borderColor,
                                topLeft = Offset(half, half),
                                size = Size(
                                    (size.width - strokePx).coerceAtLeast(0f),
                                    (size.height - strokePx).coerceAtLeast(0f)
                                ),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
                            )
                        }
                    }
                )
        } else {
            Modifier
                .clip(CircleShape)
                .background(containerColor, CircleShape)
                .border(0.6.dp, borderColor, CircleShape)
        }

        // Unclipped outer wrapper so the iOS 26 crystal magnifying glass droplet swells
        // above and below the 62.dp dock pill during press & drag without scaling the whole dock.
        // Pointer handling lives on the outer 62.dp Box so dragging/tapping works across the entire dock.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .pointerInput(dampedDragAnimation, tabsCount, tabWidth, horizontalPadPx, isLtr, animationsEnabled) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDockGestureActive = true
                        pendingTargetIndex = null
                        dampedDragAnimation.press()
                        val pointerId = down.id
                        var totalDragX = 0f
                        var dragged = false
                        var lastX = down.position.x
                        val slop = viewConfiguration.touchSlop
                        var cancelled = false
                        val maxIdxFloat = (tabsCount - 1).coerceAtLeast(0).toFloat()
                        val maxFollowPx = with(density) { 2.dp.toPx() }
                        val innerWidth = (size.width - horizontalPadPx * 2f).coerceAtLeast(1f)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                if (change == null) {
                                    cancelled = true
                                    break
                                }
                                if (change.changedToUpIgnoreConsumed()) {
                                    change.consume()
                                    break
                                }
                                val dx = change.position.x - lastX
                                lastX = change.position.x
                                totalDragX += abs(dx)
                                if (!dragged && totalDragX > slop * 0.35f) {
                                    dragged = true
                                    dampedDragAnimation.setBoostedJiggle(true)
                                }
                                if (dragged && dx != 0f) {
                                    change.consume()
                                    val localX = change.position.x - horizontalPadPx
                                    val rawTouchVal = (if (isLtr) localX else (innerWidth - localX)) / tabWidth - 0.5f
                                    val touchVal = rawTouchVal.fastCoerceIn(0f, maxIdxFloat)
                                    dampedDragAnimation.updateValue(touchVal)
                                    val baseOffset = if (rawDragOffsetPx != 0f) rawDragOffsetPx else offsetAnimation.value
                                    rawDragOffsetPx = if (rawTouchVal < 0f || rawTouchVal > maxIdxFloat) {
                                        (baseOffset + dx).coerceIn(-maxFollowPx * 8f, maxFollowPx * 8f)
                                    } else {
                                        (baseOffset + dx * 0.2f).coerceIn(-maxFollowPx * 4f, maxFollowPx * 4f)
                                    }
                                }
                            }
                        } catch (_: Throwable) {
                            cancelled = true
                        } finally {
                            val targetIndex = if (cancelled) {
                                currentIndex
                            } else if (dragged) {
                                dampedDragAnimation.targetValue.fastRoundToInt().coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
                            } else {
                                val localDownX = down.position.x - horizontalPadPx
                                val rawIdx = (if (isLtr) localDownX else (innerWidth - localDownX)) / tabWidth
                                rawIdx.toInt().coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
                            }
                            isDockGestureActive = false
                            currentIndex = targetIndex
                            pendingTargetIndex = if (!cancelled) targetIndex else null
                            dampedDragAnimation.settleAndRelease(targetIndex.toFloat(), useBoostedJiggle = dragged && !cancelled)
                            if (!cancelled) {
                                currentOnTabSelected(targetIndex)
                            }
                            val releaseOffset = rawDragOffsetPx
                            if (releaseOffset == 0f) {
                                animationScope.launch {
                                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                                }
                            } else {
                                animationScope.launch {
                                    offsetAnimation.snapTo(releaseOffset)
                                    rawDragOffsetPx = 0f
                                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // 1. Clear Liquid Glass dock capsule (refracts scrolled page content cleanly)
            Box(
                modifier = dockModifier
                    .fillMaxWidth()
                    .height(62.dp)
            )

            // 2. Resting flat selection pill (zero shadow/rim), fades out smoothly as glass droplet pops
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .graphicsLayer {
                        val p = dampedDragAnimation.pressProgress
                        alpha = (1f - p * 2.5f).coerceIn(0f, 1f)
                        val maxIdx = (tabsCount - 1).coerceAtLeast(0).toFloat()
                        val livePos = if (
                            !isDockGestureActive &&
                            pendingTargetIndex == null &&
                            (currentIsScrollingProvider?.invoke() ?: false)
                        ) {
                            (currentPagerPosProvider?.invoke() ?: dampedDragAnimation.value).fastCoerceIn(0f, maxIdx)
                        } else {
                            dampedDragAnimation.value
                        }
                        translationX = panelOffset + if (isLtr) {
                            livePos * tabWidth
                        } else {
                            (tabsCount - 1 - livePos) * tabWidth
                        }
                    }
                    .clip(CircleShape)
                    .background(restingSelectionColor)
                    .width(thumbWidthDp)
                    .height(54.dp)
            )

            // 3. Foreground base tab row (visible outside the moving glass droplet).
            val lensCoverage = if (canUseHardwareBackdrop) {
                (dampedDragAnimation.pressProgress * 2.6f).coerceIn(0f, 1f)
            } else {
                0f
            }
            CompositionLocalProvider(
                LocalLiquidDockLensActiveProgress provides lensCoverage,
                LocalLiquidDockTabColorOverride provides null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 4.dp)
                        .graphicsLayer { translationX = panelOffset },
                    verticalAlignment = Alignment.CenterVertically,
                    content = tabContent
                )
            }

            // 3b. Offscreen 1:1 primary-tinted tab layer captured into tintedTabsBackdrop.
            // Sampled ONLY inside the crystal glass droplet so every pixel entering the lens turns primary.
            if (canUseHardwareBackdrop) {
                CompositionLocalProvider(
                    LocalLiquidDockLensActiveProgress provides 0f,
                    LocalLiquidDockTabColorOverride provides MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        modifier = Modifier
                            .clearAndSetSemantics {}
                            .alpha(0f)
                            .layerBackdrop(tintedTabsBackdrop)
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 4.dp)
                            .graphicsLayer { translationX = panelOffset },
                        verticalAlignment = Alignment.CenterVertically,
                        content = tabContent
                    )
                }
            }

            // 4. iOS 26 Completely Clear Crystal Liquid Glass Droplet ON TOP of tabs (2-layer neutral glass stack):
            //    Layer A: Live scrolled content through subtle-dispersion optical lens + drop shadow +
            //             the EXACT same continuous gradually-pinched dock path as dockModifier (zero jump!).
            //    Layer B: Transparent primary-tinted tabs through subtle-dispersion lens + neutral silver-white
            //             iOS glass highlight, inner shadow, and razor-thin 0.5dp outer hairline (no yellow/blue ring).
            if (canUseHardwareBackdrop) {
                val dockBorderPx = with(density) { 0.85.dp.toPx() }
                val dockHaloPx = with(density) { 1.0.dp.toPx() }

                val computeDropletScale: () -> Pair<Float, Float> = {
                    val progress = dampedDragAnimation.pressProgress
                    val manualDrag = dampedDragAnimation.isBoostedJiggleActive
                    val targetScale = if (manualDrag) 1.29f else 1.22f
                    var sx = lerp(1f, targetScale, progress)
                    var sy = lerp(1f, targetScale, progress)
                    val baseScale = lerp(1f, targetScale, progress).coerceAtLeast(1f)
                    if (manualDrag) {
                        val jellyX = (dampedDragAnimation.scaleX / baseScale).fastCoerceIn(0.85f, 1.22f)
                        val jellyY = (dampedDragAnimation.scaleY / baseScale).fastCoerceIn(0.85f, 1.22f)
                        val v = (dampedDragAnimation.velocity / 3.2f).fastCoerceIn(-1.2f, 1.2f)
                        sx *= jellyX * (1f + abs(v) * 0.22f)
                        sy = (sy * jellyY * (1f - abs(v) * 0.11f)).coerceAtLeast(lerp(1f, 1.18f, progress))
                    } else {
                        val jellyX = (dampedDragAnimation.scaleX / baseScale).fastCoerceIn(0.91f, 1.13f)
                        val jellyY = (dampedDragAnimation.scaleY / baseScale).fastCoerceIn(0.91f, 1.13f)
                        val v = (dampedDragAnimation.velocity / 4.8f).fastCoerceIn(-1f, 1f)
                        sx *= jellyX * (1f + abs(v) * 0.13f)
                        sy *= jellyY * (1f - abs(v) * 0.07f)
                    }
                    sx to sy
                }

                // Layer A: Live page refraction + drop shadow + exact continuous pinched dock path.
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val progress = dampedDragAnimation.pressProgress
                            translationX = panelOffset + if (isLtr) {
                                dampedDragAnimation.value * tabWidth
                            } else {
                                (tabsCount - 1 - dampedDragAnimation.value) * tabWidth
                            }
                            alpha = if (progress > 0.005f) (progress * 2.6f).coerceIn(0f, 1f) else 0f
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { CircleShape },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                if (progress > 0.005f) {
                                    vibrancy()
                                    subtleChromaticLens(
                                        refractionHeight = lerp(4.5f, 7.5f, manualDragProgress).dp.toPx() * progress,
                                        refractionAmount = lerp(8.5f, 14.0f, manualDragProgress).dp.toPx() * progress,
                                        depthEffect = true,
                                        dispersion = 0.20f
                                    )
                                }
                            },
                            highlight = null,
                            shadow = {
                                val progress = dampedDragAnimation.pressProgress
                                Shadow(
                                    radius = lerp(7.0f, 8.5f, manualDragProgress).dp,
                                    offset = DpOffset(0.dp, 2.dp),
                                    color = Color.Black.copy(
                                        alpha = lerp(if (isDark) 0.24f else 0.09f, if (isDark) 0.30f else 0.12f, manualDragProgress) * progress
                                    )
                                )
                            },
                            innerShadow = null,
                            layerBlock = {
                                val (sx, sy) = computeDropletScale()
                                scaleX = sx
                                scaleY = sy
                            },
                            onDrawSurface = {
                                val progress = dampedDragAnimation.pressProgress
                                if (progress <= 0.005f) return@drawBackdrop
                                val (sx, sy) = computeDropletScale()
                                val (cx, depth) = currentDockPinchCenterAndDepth()
                                val centerX = size.width / 2f
                                val centerY = size.height / 2f
                                val pinchedPath = buildPinchedDockPath(
                                    width = dockWidthPx,
                                    height = dockHeightPx,
                                    centerX = cx,
                                    pinchDepth = depth,
                                    flatHalfWidth = pinchFlatHalfPx,
                                    transitionWidth = pinchTransitionPx
                                )

                                val shrunkFillColor = if (isDark) {
                                    Color(0xFF1E222B).copy(alpha = 0.84f)
                                } else {
                                    Color.White.copy(alpha = 0.90f)
                                }
                                val shrunkBorderColor = if (isDark) {
                                    Color.White.copy(alpha = 0.26f * progress)
                                } else {
                                    Color.Black.copy(alpha = 0.14f * progress)
                                }
                                val shrunkHaloColor = Color.Black.copy(
                                    alpha = (if (isDark) 0.18f else 0.045f) * progress
                                )

                                drawContext.canvas.save()
                                drawContext.canvas.translate(centerX, centerY)
                                drawContext.canvas.scale(1f / sx.coerceAtLeast(0.01f), 1f / sy.coerceAtLeast(0.01f))
                                drawContext.canvas.translate(-cx, -dockHeightPx / 2f)

                                drawPath(
                                    path = pinchedPath,
                                    color = shrunkHaloColor,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = dockHaloPx)
                                )
                                drawPath(
                                    path = pinchedPath,
                                    color = shrunkFillColor
                                )
                                drawPath(
                                    path = pinchedPath,
                                    color = shrunkBorderColor,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = dockBorderPx)
                                )
                                drawContext.canvas.restore()
                            }
                        )
                        .width(thumbWidthDp)
                        .height(54.dp)
                )

                // Layer B: Transparent primary-tinted tabs through subtle-dispersion lens + neutral iOS hairline rim.
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val progress = dampedDragAnimation.pressProgress
                            translationX = panelOffset + if (isLtr) {
                                dampedDragAnimation.value * tabWidth
                            } else {
                                (tabsCount - 1 - dampedDragAnimation.value) * tabWidth
                            }
                            alpha = if (progress > 0.005f) (progress * 2.6f).coerceIn(0f, 1f) else 0f
                        }
                        .drawBackdrop(
                            backdrop = tintedTabsBackdrop,
                            shape = { CircleShape },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                if (progress > 0.005f) {
                                    vibrancy()
                                    subtleChromaticLens(
                                        refractionHeight = lerp(4.0f, 6.5f, manualDragProgress).dp.toPx() * progress,
                                        refractionAmount = lerp(7.0f, 12.0f, manualDragProgress).dp.toPx() * progress,
                                        depthEffect = true,
                                        dispersion = 0.18f
                                    )
                                }
                            },
                            highlight = {
                                val progress = dampedDragAnimation.pressProgress
                                Highlight.Default.copy(
                                    width = 0.75.dp,
                                    blurRadius = lerp(0.30f, 0.40f, manualDragProgress).dp,
                                    alpha = (lerp(if (isDark) 0.48f else 0.62f, if (isDark) 0.66f else 0.78f, manualDragProgress) * progress).coerceIn(0f, 1f)
                                )
                            },
                            shadow = null,
                            innerShadow = {
                                val progress = dampedDragAnimation.pressProgress
                                InnerShadow(
                                    radius = lerp(1.2f, 1.8f, manualDragProgress).dp * progress,
                                    offset = DpOffset(0.dp, 0.5.dp),
                                    color = Color.Black.copy(alpha = lerp(0.06f, if (isDark) 0.16f else 0.09f, manualDragProgress)),
                                    alpha = progress
                                )
                            },
                            layerBlock = {
                                val (sx, sy) = computeDropletScale()
                                scaleX = sx
                                scaleY = sy
                            },
                            onDrawSurface = {
                                val progress = dampedDragAnimation.pressProgress
                                if (progress > 0.01f) {
                                    // Subtle neutral silver-white inner glass bevel gleam (zero yellow/blue tint)
                                    val gleamPx = 1.6.dp.toPx()
                                    val gleamInset = 1.1.dp.toPx()
                                    drawRoundRect(
                                        color = if (isDark) {
                                            Color.White.copy(alpha = 0.10f * progress)
                                        } else {
                                            Color.White.copy(alpha = 0.42f * progress)
                                        },
                                        topLeft = Offset(gleamInset, gleamInset),
                                        size = Size(
                                            (size.width - gleamInset * 2f).coerceAtLeast(0f),
                                            (size.height - gleamInset * 2f).coerceAtLeast(0f)
                                        ),
                                        cornerRadius = CornerRadius(
                                            (size.height - gleamInset * 2f).coerceAtLeast(0f) / 2f,
                                            (size.height - gleamInset * 2f).coerceAtLeast(0f) / 2f
                                        ),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = gleamPx)
                                    )
                                    val strokePx = 0.5.dp.toPx()
                                    val half = strokePx / 2f
                                    val rimColor = if (isDark) {
                                        Color.White.copy(alpha = 0.24f * progress)
                                    } else {
                                        Color.Black.copy(alpha = 0.12f * progress)
                                    }
                                    drawRoundRect(
                                        color = rimColor,
                                        topLeft = Offset(half, half),
                                        size = Size(
                                            (size.width - strokePx).coerceAtLeast(0f),
                                            (size.height - strokePx).coerceAtLeast(0f)
                                        ),
                                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
                                    )
                                }
                            }
                        )
                        .width(thumbWidthDp)
                        .height(54.dp)
                )
            }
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
    val railBackdrop = backdrop
    val containerColor = if (isDark) {
        Color(0xFF1A1D24).copy(alpha = 0.46f)
    } else {
        Color.White.copy(alpha = 0.42f)
    }
    val borderColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.15f)
    val selectionColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFD5DCE8).copy(alpha = 0.34f)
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
                backdrop = railBackdrop,
                shape = CircleShape,
                surfaceColor = containerColor,
                blurRadius = 3.5.dp,
                refractionHeight = 6.5.dp,
                refractionAmount = 5.7.dp,
                chromaticAberration = true,
                shadowRadius = 16.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.36f else 0.10f),
                borderColor = borderColor
            )
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(y = indicatorOffsetY)
                .size(48.dp)
                .liquidGlassSurface(
                    backdrop = railBackdrop,
                    shape = CircleShape,
                    surfaceColor = selectionColor,
                    blurRadius = 2.dp,
                    refractionHeight = 5.dp,
                    refractionAmount = 4.4.dp,
                    chromaticAberration = true,
                    shadowRadius = 4.dp,
                    shadowColor = Color.Black.copy(alpha = 0.10f)
                )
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
 * Interactive draggable & tappable Liquid Glass Segmented Control (used for ThemeModeSelector
 * in Display & Style and Split-View Recent/Cluster tabs).
 * Supports both tapping any option AND manually dragging the Liquid Glass mark across options.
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
    val currentOnSelected by rememberUpdatedState(onSelected)
    val trackColor = if (isDark) {
        Color(0xFF767680).copy(alpha = 0.30f)
    } else {
        Color(0xFF767680).copy(alpha = 0.15f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val pillSurfaceColor = if (isDark) {
        Color(0xFF585A62)
    } else {
        Color.White
    }

    val trackBackdrop = rememberLayerBackdrop()
    val labelsBackdrop = rememberLayerBackdrop()
    val count = options.size.coerceAtLeast(1)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val horizontalPadPx = with(density) { 3.dp.toPx() }
        val segmentWidthPx = ((constraints.maxWidth.toFloat() - horizontalPadPx * 2f) / count).coerceAtLeast(1f)
        val segmentWidthDp = with(density) { segmentWidthPx.toDp() }
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        val currentSelectedIndex by rememberUpdatedState(selectedIndex.coerceIn(0, count - 1))
        var currentIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, count - 1)) }
        var isDragging by remember { mutableStateOf(false) }

        val dampedDragAnimation = remember(animationScope, count, segmentWidthPx, animationsEnabled) {
            LiquidDampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedIndex.coerceIn(0, count - 1).toFloat(),
                valueRange = 0f..(count - 1).coerceAtLeast(0).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.16f,
                animationsEnabled = animationsEnabled,
                minSettlePulseMs = 110L,
                settleReleaseThresholdFrac = 0.08f,
                dragTrackStiffness = 1800f,
                maxOvershootFraction = 0f,
                useFrameSpringLoop = true,
                onDragStarted = {},
                onDragStopped = {
                    val targetIdx = targetValue.fastRoundToInt().coerceIn(0, count - 1)
                    currentIndex = targetIdx
                    settleAndRelease(targetIdx.toFloat())
                    currentOnSelected(targetIdx)
                },
                onDrag = { _, dragAmount ->
                    val nextVal = (targetValue + dragAmount.x / segmentWidthPx * if (isLtr) 1f else -1f)
                        .fastCoerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
                    updateValue(nextVal)
                }
            )
        }

        LaunchedEffect(selectedIndex) {
            val clamped = selectedIndex.coerceIn(0, count - 1)
            if (!isDragging && clamped != currentIndex) {
                currentIndex = clamped
                dampedDragAnimation.animateToValue(clamped.toFloat())
            }
        }

        val interactiveHighlight = remember(animationScope, animationsEnabled) {
            LiquidInteractiveHighlight(
                animationScope = animationScope,
                animationsEnabled = animationsEnabled,
                position = { size, _ ->
                    Offset(
                        if (isLtr) horizontalPadPx + (dampedDragAnimation.value + 0.5f) * segmentWidthPx
                        else size.width - horizontalPadPx - (dampedDragAnimation.value + 0.5f) * segmentWidthPx,
                        size.height / 2f
                    )
                }
            )
        }

        // Track background layer captured for optical lens refraction as the mark slides
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (canUseHardwareBackdrop) Modifier.layerBackdrop(trackBackdrop) else Modifier)
                .clip(CircleShape)
                .background(trackColor)
                .border(0.6.dp, borderColor, CircleShape)
        )

        // Hidden labels capture layer (exact layout including trailing icons, zero ghosting at rest)
        if (canUseHardwareBackdrop) {
            Row(
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(labelsBackdrop)
                    .fillMaxSize()
                    .padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { index, title ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Text(
                            text = title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1
                        )
                        itemTrailing?.invoke(index)
                    }
                }
            }
        }

        // Sliding & draggable clean white pill at rest -> crystal-clear magnifying droplet on press/drag
        val thumbOffsetX = with(density) { (horizontalPadPx + dampedDragAnimation.value * segmentWidthPx).toDp() }
        if (canUseHardwareBackdrop) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .graphicsLayer {
                        translationX = if (isLtr) {
                            dampedDragAnimation.value * segmentWidthPx
                        } else {
                            (count - 1 - dampedDragAnimation.value) * segmentWidthPx
                        }
                    }
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            resolvedBackdrop,
                            trackBackdrop,
                            rememberBackdrop(labelsBackdrop) { drawLabels ->
                                val progress = dampedDragAnimation.pressProgress
                                val sx = lerp(0.82f, 0.98f, progress)
                                val sy = lerp(0f, 0.98f, progress)
                                if (sy > 0.01f) {
                                    scale(sx, sy) {
                                        drawLabels()
                                    }
                                }
                            }
                        ),
                        shape = { CircleShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(1.5.dp.toPx() * (1f - progress * 0.9f))
                            lens(
                                refractionHeight = 9.5.dp.toPx() * progress,
                                refractionAmount = 14.dp.toPx() * progress,
                                depthEffect = true,
                                chromaticAberration = true
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.3f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.35f,
                                alpha = (0.72f * progress).coerceIn(0f, 1f)
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 4.5.dp,
                                offset = DpOffset(0.dp, 1.5.dp),
                                color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.10f)
                            )
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(
                                radius = 1.5.dp * progress,
                                alpha = 0.18f * progress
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
                            drawRect(pillSurfaceColor.copy(alpha = lerp(1f, 0.08f, progress)))
                        }
                    )
                    .width(segmentWidthDp)
                    .height(36.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetX)
                    .width(segmentWidthDp)
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(pillSurfaceColor)
            )
        }

        // Foreground interactive segment labels (supports both tapping options & dragging the mark)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp)
                .then(interactiveHighlight.modifier)
                .then(interactiveHighlight.gestureModifier)
                .pointerInput(count, segmentWidthPx, isLtr, animationsEnabled) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            dampedDragAnimation.press()
                            val rawIdx = (startOffset.x / segmentWidthPx) - 0.5f
                            val touchVal = (if (isLtr) rawIdx else (count - 1 - rawIdx))
                                .fastCoerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
                            if (abs(touchVal - dampedDragAnimation.value) > 0.65f) {
                                dampedDragAnimation.updateValue(touchVal)
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            val targetIdx = dampedDragAnimation.targetValue
                                .fastRoundToInt()
                                .coerceIn(0, count - 1)
                            currentIndex = targetIdx
                            dampedDragAnimation.settleAndRelease(targetIdx.toFloat())
                            currentOnSelected(targetIdx)
                        },
                        onDragCancel = {
                            isDragging = false
                            val restoreIdx = currentSelectedIndex
                            currentIndex = restoreIdx
                            dampedDragAnimation.settleAndRelease(restoreIdx.toFloat())
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val nextVal = (dampedDragAnimation.targetValue + dragAmount / segmentWidthPx * if (isLtr) 1f else -1f)
                                .fastCoerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
                            dampedDragAnimation.updateValue(nextVal)
                        }
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            val activeVisualIndex = dampedDragAnimation.value.fastRoundToInt().coerceIn(0, count - 1)
            options.forEachIndexed { index, title ->
                val isSelected = activeVisualIndex == index
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            currentIndex = index
                            dampedDragAnimation.animateToValue(index.toFloat())
                            currentOnSelected(index)
                        },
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
