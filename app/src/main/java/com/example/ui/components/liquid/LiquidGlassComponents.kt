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

    val primaryColor = MaterialTheme.colorScheme.primary
    val pressedRefractionH = refractionHeight * 1.55f
    // Tight perimeter optical bevel aligned with lens() SDF sampling so light breaks right
    // along the outer 2-3.5dp curved edge at rest and blooms vividly on light/firm presses,
    // while keeping 100% of the button interior crystal-clean.
    val opticalRimBackdrop = rememberOpticalBevelBackdrop(
        refractionHeight = refractionHeight,
        pressedRefractionHeight = if (isInteractive) pressedRefractionH else refractionHeight,
        baseFill = Color.Transparent,
        restingIntensity = if (isInteractive) 0.76f else 0.65f,
        pressedIntensity = 1.38f,
        pressProgressProvider = if (isInteractive && interactiveHighlight != null) {
            { interactiveHighlight.pressProgress }
        } else {
            null
        }
    )

    // For tinted (.glassProminent) buttons, keep a tight crystal glass rim right at the outer
    // edge at rest and bloom into deep switch-like 3D crystal-blue refraction on press.
    val effectiveBackdrop = if (tintColor != Color.Unspecified) {
        val rimLight = if (isDark) Color(0xFFE6F0FF) else Color.White
        val tintedCoreBackdrop = rememberCanvasBackdrop {
            val w = size.width
            val h = size.height
            val progress = if (isInteractive && interactiveHighlight != null) {
                interactiveHighlight.pressProgress
            } else {
                0f
            }
            drawRect(rimLight)
            val minDim = minOf(w, h)
            if (minDim > 4f) {
                val liveRefractionH = lerp(
                    refractionHeight.toPx(),
                    pressedRefractionH.toPx(),
                    progress
                ).coerceIn(3f, minDim * 0.44f)
                val inset = (liveRefractionH * lerp(0.66f, 0.80f, progress))
                    .coerceIn(1.5.dp.toPx(), minDim * 0.38f)
                val innerW = (w - inset * 2f).coerceAtLeast(1f)
                val innerH = (h - inset * 2f).coerceAtLeast(1f)
                val r = minOf(innerW, innerH) / 2f
                drawRoundRect(
                    color = tintColor,
                    topLeft = Offset(inset, inset),
                    size = Size(innerW, innerH),
                    cornerRadius = CornerRadius(r, r)
                )
            }
        }
        rememberCombinedBackdrop(backdrop, tintedCoreBackdrop)
    } else {
        rememberCombinedBackdrop(backdrop, opticalRimBackdrop)
    }

    val baseInnerAlpha = when {
        innerShadowAlpha >= 0f -> innerShadowAlpha
        !isInteractive && highlightAlpha < 0.5f -> 0.08f
        tintColor != Color.Unspecified -> 0.18f
        isDark -> 0.20f
        else -> 0.11f
    }

    return this.drawBackdrop(
        backdrop = effectiveBackdrop,
        shape = { shape },
        effects = {
            val progress = if (isInteractive && interactiveHighlight != null) {
                interactiveHighlight.pressProgress
            } else {
                0f
            }
            vibrancy()
            val dynamicBlur = blurRadius.toPx() * (1f - progress * 0.88f)
            if (dynamicBlur > 0.05f) {
                blur(dynamicBlur)
            }
            if (refractionHeight > 0.dp && refractionAmount > 0.dp) {
                val restH = refractionHeight.toPx()
                val restA = (restH * 0.88f).coerceAtLeast(refractionAmount.toPx().coerceAtMost(restH * 0.95f))
                val pressH = pressedRefractionH.toPx()
                val pressA = if (tintColor != Color.Unspecified) {
                    pressH * 1.65f
                } else {
                    pressH * 1.02f
                }
                lens(
                    refractionHeight = lerp(restH, pressH, progress),
                    refractionAmount = lerp(restA, pressA, progress),
                    depthEffect = true,
                    chromaticAberration = chromaticAberration
                )
            }
        },
        highlight = {
            val progress = if (isInteractive && interactiveHighlight != null) {
                interactiveHighlight.pressProgress
            } else {
                0f
            }
            Highlight.Ambient.copy(
                width = Highlight.Ambient.width / 1.25f,
                blurRadius = Highlight.Ambient.blurRadius / 1.35f,
                alpha = (highlightAlpha * lerp(0.90f, 1f, progress)).coerceIn(0f, 1f)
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
        innerShadow = {
            val progress = if (isInteractive && interactiveHighlight != null) {
                interactiveHighlight.pressProgress
            } else {
                0f
            }
            InnerShadow(
                radius = 1.2.dp + 3.2.dp * progress,
                alpha = (highlightAlpha * lerp(baseInnerAlpha, 0.90f, progress)).coerceIn(0f, 1f)
            )
        },
        layerBlock = if (isInteractive && interactiveHighlight != null) {
            {
                val width = size.width
                val height = size.height
                if (width > 0f && height > 0f) {
                    val progress = interactiveHighlight.pressProgress
                    val scaleBoost = if (animationsEnabled) {
                        pressScaleDelta.toPx() / height.coerceAtLeast(24f)
                    } else {
                        2.dp.toPx() / height.coerceAtLeast(24f)
                    }
                    val scaleFactor = lerp(1f, 1f + scaleBoost, progress)
                    val maxOffset = size.minDimension.coerceAtLeast(1f)
                    val offset = interactiveHighlight.offset
                    if (animationsEnabled) {
                        translationX = maxOffset * tanh(0.04f * offset.x / maxOffset)
                        translationY = maxOffset * tanh(0.04f * offset.y / maxOffset)
                    }

                    val maxDragScale = if (animationsEnabled) scaleBoost * 0.75f else 0f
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
            val progress = if (isInteractive && interactiveHighlight != null) {
                interactiveHighlight.pressProgress
            } else {
                0f
            }
            if (tintColor != Color.Unspecified) {
                // Keep ultra-sheer tint over the bevel so the refracted crystal-glass edges shine
                drawRect(tintColor.copy(alpha = lerp(0.14f, 0.03f, progress)))
                if (progress > 0f) {
                    drawRect(Color.White.copy(alpha = 0.16f * progress))
                }
            } else {
                val restingAlpha = surfaceColor.alpha
                // Keep the outer curved bevel ultra-clear while frosting the interior behind text/icons
                val rimAlpha = if (isInteractive) {
                    lerp((restingAlpha * 0.22f).coerceAtMost(0.12f), 0.03f, progress)
                } else {
                    (restingAlpha * 0.26f).coerceAtMost(0.14f)
                }
                drawRect(surfaceColor.copy(alpha = rimAlpha))

                val minDim = minOf(size.width, size.height)
                val coreInset = (refractionHeight.toPx() * 0.60f).coerceIn(0f, minDim * 0.34f)
                val coreW = (size.width - coreInset * 2f).coerceAtLeast(1f)
                val coreH = (size.height - coreInset * 2f).coerceAtLeast(1f)
                val coreR = minOf(coreW, coreH) / 2f
                val coreAlpha = if (isInteractive) {
                    lerp((restingAlpha * 0.72f).coerceAtMost(0.46f), 0.06f, progress)
                } else {
                    (restingAlpha * 0.76f).coerceAtMost(0.52f)
                }
                drawRoundRect(
                    color = surfaceColor.copy(alpha = coreAlpha),
                    topLeft = Offset(coreInset, coreInset),
                    size = Size(coreW, coreH),
                    cornerRadius = CornerRadius(coreR, coreR)
                )

                if (isInteractive && progress > 0f) {
                    val pressTint = if (isDark) {
                        Color.White.copy(alpha = 0.14f * progress)
                    } else {
                        primaryColor.copy(alpha = 0.08f * progress)
                    }
                    drawRect(pressTint)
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
                blurRadius = if (enabled) 1.8.dp else 3.5.dp,
                refractionHeight = if (enabled) 5.5.dp else 4.dp,
                refractionAmount = if (enabled) 4.8.dp else 3.5.dp,
                chromaticAberration = enabled,
                highlightAlpha = if (enabled) 1f else 0.45f,
                pressScaleDelta = 5.5.dp,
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
        Color(0xFF222630).copy(alpha = if (enabled) 0.40f else 0.28f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.36f else 0.48f)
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
                blurRadius = 1.8.dp,
                refractionHeight = 5.5.dp,
                refractionAmount = 4.8.dp,
                chromaticAberration = enabled,
                highlightAlpha = if (enabled) 1f else 0.4f,
                pressScaleDelta = 5.5.dp,
                shadowRadius = if (enabled) 6.dp else 0.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.24f else 0.08f),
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
        Color(0xFF222630).copy(alpha = if (enabled) 0.38f else 0.24f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.34f else 0.45f)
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
                blurRadius = 1.8.dp,
                refractionHeight = 5.dp,
                refractionAmount = 4.4.dp,
                chromaticAberration = enabled,
                highlightAlpha = if (enabled) 0.95f else 0.35f,
                pressScaleDelta = 5.dp,
                shadowRadius = if (enabled) 5.dp else 0.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.07f),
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
        Color(0xFF222630).copy(alpha = if (enabled) 0.40f else 0.25f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.34f else 0.48f)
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
                    shape = Capsule(),
                    surfaceColor = orbSurface,
                    tintColor = if (enabled) tint else Color.Unspecified,
                    blurRadius = 1.6.dp,
                    refractionHeight = 5.dp,
                    refractionAmount = 4.4.dp,
                    chromaticAberration = enabled,
                    highlightAlpha = if (enabled) 1f else 0.4f,
                    pressScaleDelta = 6.dp,
                    shadowRadius = if (enabled) 6.dp else 0.dp,
                    shadowColor = Color.Black.copy(alpha = if (isDark) 0.24f else 0.09f),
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
        isDark -> Color(0xFF222630).copy(alpha = 0.40f)
        else -> Color.White.copy(alpha = 0.36f)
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
                blurRadius = 1.8.dp,
                refractionHeight = 5.dp,
                refractionAmount = 4.4.dp,
                chromaticAberration = true,
                highlightAlpha = 0.95f,
                pressScaleDelta = 5.dp,
                shadowRadius = 6.dp,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.22f else 0.08f),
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
    val chipSurface = if (isDark) Color(0xFF222630).copy(alpha = 0.40f) else Color.White.copy(alpha = 0.36f)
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
    val ambientBackdrop = rememberAmbientGlassBackdrop()
    val containerColor = if (isDark) {
        Color(0xFF1A1D24).copy(alpha = 0.46f)
    } else {
        Color.White.copy(alpha = 0.42f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.Black.copy(alpha = 0.15f)
    }
    val restingSelectionColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color(0xFFD5DCE8).copy(alpha = 0.34f)
    }

    val tabsBackdrop = rememberLayerBackdrop()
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
                pressedScale = 1.18f,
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

        val dockOpticalRim = rememberOpticalBevelBackdrop(
            refractionHeight = 7.dp,
            pressedRefractionHeight = 8.5.dp,
            baseFill = Color.Transparent,
            restingIntensity = 0.84f,
            pressedIntensity = 1.08f,
            pressProgressProvider = { dampedDragAnimation.pressProgress }
        )
        val pillOpticalRim = rememberOpticalBevelBackdrop(
            refractionHeight = 6.dp,
            pressedRefractionHeight = 10.5.dp,
            baseFill = Color.Transparent,
            restingIntensity = 0.76f,
            pressedIntensity = 1.42f,
            pressProgressProvider = { dampedDragAnimation.pressProgress }
        )
        // Layer optical bevel rim AFTER live contentBackdrop (with transparent center!)
        // so live QSO/Cluster rows show through cleanly AND blank white screens never
        // overwrite the curved edge light-breaking.
        val dockBackdrop = if (canUseHardwareBackdrop) {
            rememberCombinedBackdrop(backdrop, dockOpticalRim)
        } else {
            backdrop
        }

        val dockModifier = if (canUseHardwareBackdrop) {
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = dockBackdrop,
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        vibrancy()
                        blur(3.5.dp.toPx())
                        val restH = 7.dp.toPx()
                        val pressH = 8.5.dp.toPx()
                        lens(
                            refractionHeight = lerp(restH, pressH, progress),
                            refractionAmount = lerp(restH * 0.90f, pressH * 1.02f, progress),
                            depthEffect = true,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.2f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.3f,
                            alpha = 0.96f
                        )
                    },
                    shadow = {
                        Shadow(
                            radius = 16.dp,
                            offset = DpOffset(0.dp, 4.dp),
                            color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.11f)
                        )
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 1.2.dp + 1.4.dp * progress,
                            alpha = lerp(if (isDark) 0.22f else 0.11f, 0.28f, progress)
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
                        // Keep outer 3.5dp curved glass bevel crystal-clear while frosting the dock interior
                        drawRect(containerColor.copy(alpha = containerColor.alpha * 0.18f))
                        val inset = 3.8.dp.toPx()
                        val coreW = (size.width - inset * 2f).coerceAtLeast(1f)
                        val coreH = (size.height - inset * 2f).coerceAtLeast(1f)
                        val coreR = minOf(coreW, coreH) / 2f
                        drawRoundRect(
                            color = containerColor.copy(alpha = containerColor.alpha * 0.88f),
                            topLeft = Offset(inset, inset),
                            size = Size(coreW, coreH),
                            cornerRadius = CornerRadius(coreR, coreR)
                        )
                    }
                )
        } else {
            Modifier
                .clip(Capsule())
                .background(containerColor, Capsule())
                .border(0.8.dp, borderColor, Capsule())
        }

        // Hidden tab-items capture layer scaled into the active lens pill while pressing/dragging
        // so tab icons and text passing under the lens bevel visibly bend and refract.
        if (canUseHardwareBackdrop) {
            Row(
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .height(54.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = tabContent
            )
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
                            backdrop = rememberCombinedBackdrop(
                                backdrop,
                                pillOpticalRim,
                                rememberBackdrop(tabsBackdrop) { drawTabBackdrop ->
                                    val progress = dampedDragAnimation.pressProgress
                                    val sx = lerp(0.75f, 0.96f, progress)
                                    val sy = lerp(0f, 0.96f, progress)
                                    if (sy > 0.01f) {
                                        scale(sx, sy) {
                                            drawTabBackdrop()
                                        }
                                    }
                                }
                            ),
                            shape = { Capsule() },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                vibrancy()
                                blur(2.dp.toPx() * (1f - progress * 0.92f))
                                val restH = 6.dp.toPx()
                                val pressH = 10.5.dp.toPx()
                                lens(
                                    refractionHeight = lerp(restH, pressH, progress),
                                    refractionAmount = lerp(restH * 0.90f, pressH * 1.05f, progress),
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            },
                            highlight = {
                                val progress = dampedDragAnimation.pressProgress
                                Highlight.Ambient.copy(
                                    width = Highlight.Ambient.width / 1.25f,
                                    blurRadius = Highlight.Ambient.blurRadius / 1.35f,
                                    alpha = lerp(0.92f, 1f, progress)
                                )
                            },
                            shadow = {
                                Shadow(
                                    radius = 5.dp,
                                    offset = DpOffset(0.dp, 1.5.dp),
                                    color = Color.Black.copy(alpha = if (isDark) 0.24f else 0.11f)
                                )
                            },
                            innerShadow = {
                                val progress = dampedDragAnimation.pressProgress
                                InnerShadow(
                                    radius = 1.2.dp + 3.6.dp * progress,
                                    alpha = lerp(if (isDark) 0.20f else 0.12f, 0.92f, progress)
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
                                val rimAlpha = lerp(restingSelectionColor.alpha * 0.18f, 0.02f, progress)
                                drawRect(restingSelectionColor.copy(alpha = rimAlpha))
                                val inset = 3.2.dp.toPx()
                                val coreW = (size.width - inset * 2f).coerceAtLeast(1f)
                                val coreH = (size.height - inset * 2f).coerceAtLeast(1f)
                                val coreR = minOf(coreW, coreH) / 2f
                                val coreAlpha = lerp(restingSelectionColor.alpha * 0.96f, 0.05f, progress)
                                drawRoundRect(
                                    color = restingSelectionColor.copy(alpha = coreAlpha),
                                    topLeft = Offset(inset, inset),
                                    size = Size(coreW, coreH),
                                    cornerRadius = CornerRadius(coreR, coreR)
                                )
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
                            onDragStart = { startOffset ->
                                dampedDragAnimation.press()
                                val rawIdx = (startOffset.x / tabWidth) - 0.5f
                                val touchVal = (if (isLtr) rawIdx else (tabsCount - 1 - rawIdx))
                                    .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                                if (abs(touchVal - dampedDragAnimation.value) > 0.65f) {
                                    dampedDragAnimation.updateValue(touchVal)
                                }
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
                shape = Capsule(),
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
                    shape = Capsule(),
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
        Color(0xFF585A62).copy(alpha = 0.48f)
    } else {
        Color.White.copy(alpha = 0.46f)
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
                onDragStarted = {},
                onDragStopped = {
                    val targetIdx = targetValue.fastRoundToInt().coerceIn(0, count - 1)
                    currentIndex = targetIdx
                    animateToValue(targetIdx.toFloat())
                    currentOnSelected(targetIdx)
                },
                onDrag = { _, dragAmount ->
                    val nextVal = (targetValue + dragAmount.x / segmentWidthPx * if (isLtr) 1f else -1f)
                        .fastCoerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
                    updateValue(nextVal)
                    val liveIdx = nextVal.fastRoundToInt().coerceIn(0, count - 1)
                    if (liveIdx != currentIndex) {
                        currentIndex = liveIdx
                        currentOnSelected(liveIdx)
                    }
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
                .clip(Capsule())
                .background(trackColor)
                .border(0.6.dp, borderColor, Capsule())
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

        val markOpticalRim = rememberOpticalBevelBackdrop(
            refractionHeight = 5.dp,
            pressedRefractionHeight = 9.5.dp,
            baseFill = Color.Transparent,
            restingIntensity = 0.60f,
            pressedIntensity = 1.25f,
            pressProgressProvider = { dampedDragAnimation.pressProgress }
        )

        // Sliding & draggable Liquid Glass mark with chromatic edge light-breaking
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
                            markOpticalRim,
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
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(2.dp.toPx() * (1f - progress * 0.9f))
                            val restH = 5.5.dp.toPx()
                            val pressH = 9.5.dp.toPx()
                            lens(
                                refractionHeight = lerp(restH, pressH, progress),
                                refractionAmount = lerp(restH * 0.90f, pressH * 1.05f, progress),
                                depthEffect = true,
                                chromaticAberration = true
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.3f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.35f,
                                alpha = lerp(0.92f, 1f, progress)
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 4.5.dp,
                                offset = DpOffset(0.dp, 1.5.dp),
                                color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.12f)
                            )
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(
                                radius = 1.0.dp + 3.2.dp * progress,
                                alpha = lerp(if (isDark) 0.16f else 0.10f, 0.90f, progress)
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
                            val rimAlpha = lerp(pillSurfaceColor.alpha * 0.18f, 0.02f, progress)
                            drawRect(pillSurfaceColor.copy(alpha = rimAlpha))
                            val inset = 3.dp.toPx()
                            val coreW = (size.width - inset * 2f).coerceAtLeast(1f)
                            val coreH = (size.height - inset * 2f).coerceAtLeast(1f)
                            val coreR = minOf(coreW, coreH) / 2f
                            val coreAlpha = lerp(pillSurfaceColor.alpha * 0.96f, 0.05f, progress)
                            drawRoundRect(
                                color = pillSurfaceColor.copy(alpha = coreAlpha),
                                topLeft = Offset(inset, inset),
                                size = Size(coreW, coreH),
                                cornerRadius = CornerRadius(coreR, coreR)
                            )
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
                    .clip(Capsule())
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
                                val liveIdx = touchVal.fastRoundToInt().coerceIn(0, count - 1)
                                if (liveIdx != currentIndex) {
                                    currentIndex = liveIdx
                                    currentOnSelected(liveIdx)
                                }
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            val targetIdx = dampedDragAnimation.targetValue
                                .fastRoundToInt()
                                .coerceIn(0, count - 1)
                            currentIndex = targetIdx
                            dampedDragAnimation.animateToValue(targetIdx.toFloat())
                            currentOnSelected(targetIdx)
                            dampedDragAnimation.release()
                        },
                        onDragCancel = {
                            isDragging = false
                            val targetIdx = dampedDragAnimation.targetValue
                                .fastRoundToInt()
                                .coerceIn(0, count - 1)
                            currentIndex = targetIdx
                            dampedDragAnimation.animateToValue(targetIdx.toFloat())
                            dampedDragAnimation.release()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val nextVal = (dampedDragAnimation.targetValue + dragAmount / segmentWidthPx * if (isLtr) 1f else -1f)
                                .fastCoerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
                            dampedDragAnimation.updateValue(nextVal)
                            val liveIdx = nextVal.fastRoundToInt().coerceIn(0, count - 1)
                            if (liveIdx != currentIndex) {
                                currentIndex = liveIdx
                                currentOnSelected(liveIdx)
                            }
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
                        .clip(Capsule())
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
