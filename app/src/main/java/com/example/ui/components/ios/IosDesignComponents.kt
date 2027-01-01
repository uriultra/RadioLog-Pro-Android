package com.example.ui.components.ios

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.ui.components.liquid.LiquidGlassButton
import com.example.ui.components.liquid.LiquidGlassIconButton
import com.example.ui.components.liquid.LiquidGlassOutlinedButton
import com.example.ui.components.liquid.LiquidGlassTextButton
import com.example.ui.components.liquid.LocalLiquidGlassAnimations
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.ui.components.liquid.canUseHardwareBackdrop
import com.example.ui.components.liquid.rememberOpticalBevelBackdrop
import com.example.ui.theme.IosDarkGroupedBackground
import com.example.ui.theme.IosDarkListRowBackground
import com.example.ui.theme.IosDarkPlaceholder
import com.example.ui.theme.IosDarkSeparator
import com.example.ui.theme.IosDarkTertiaryLabel
import com.example.ui.theme.IosDestructiveRed
import com.example.ui.theme.IosLightGroupedBackground
import com.example.ui.theme.IosLightListRowBackground
import com.example.ui.theme.IosLightPlaceholder
import com.example.ui.theme.IosLightSeparator
import com.example.ui.theme.IosLightTertiaryLabel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch

// MARK: - In-Window Optical Liquid Glass Overlay Host

private data class IosOverlayEntry(
    val id: Any,
    val content: @Composable () -> Unit
)

class IosOverlayState {
    private val entries = mutableStateListOf<IosOverlayEntry>()

    fun put(id: Any, content: @Composable () -> Unit) {
        val idx = entries.indexOfFirst { it.id == id }
        val entry = IosOverlayEntry(id, content)
        if (idx >= 0) {
            entries[idx] = entry
        } else {
            entries.add(entry)
        }
    }

    fun remove(id: Any) {
        entries.removeAll { it.id == id }
    }

    @Composable
    fun RenderOverlays() {
        entries.forEach { entry ->
            androidx.compose.runtime.key(entry.id) {
                entry.content()
            }
        }
    }
}

val LocalIosOverlayHost = compositionLocalOf<IosOverlayState?> { null }
val LocalRootLiquidBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * In-window overlay host that captures live underlying screen content into a [Backdrop]
 * so floating iOS Liquid Glass popup menus and translucent modal sheets genuinely blur
 * and refract the real screen behind them inside the same Android Window.
 */
@Composable
fun IosOverlayHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val overlayState = remember { IosOverlayState() }
    val rootBackdrop = rememberLayerBackdrop()

    CompositionLocalProvider(
        LocalIosOverlayHost provides overlayState,
        LocalRootLiquidBackdrop provides if (canUseHardwareBackdrop) rootBackdrop else null
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (canUseHardwareBackdrop) Modifier.layerBackdrop(rootBackdrop) else Modifier)
            ) {
                content()
            }
            overlayState.RenderOverlays()
        }
    }
}

/**
 * Resolved iOS surface tokens matching RadioLog Pro iOS (`AppTheme.swift`).
 */
object IosTokens {
    val groupedBackground: Color
        @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            IosDarkGroupedBackground
        } else {
            IosLightGroupedBackground
        }

    val listRowBackground: Color
        @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            IosDarkListRowBackground
        } else {
            IosLightListRowBackground
        }

    val fieldFill: Color
        @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            Color(0xFF282B33).copy(alpha = 0.78f)
        } else {
            IosLightGroupedBackground
        }

    val separator: Color
        @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            IosDarkSeparator
        } else {
            IosLightSeparator
        }

    val tertiaryLabel: Color
        @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            IosDarkTertiaryLabel
        } else {
            IosLightTertiaryLabel
        }

    val placeholder: Color
        @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            IosDarkPlaceholder
        } else {
            IosLightPlaceholder
        }

    val destructive: Color
        @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            Color(0xFFFF453A)
        } else {
            IosDestructiveRed
        }
}

/**
 * Returns the continuous corner shape for a row inside an iOS `.insetGrouped` list card.
 */
fun iosInsetGroupedListShape(index: Int, count: Int, cornerRadius: Dp = 20.dp): Shape = when {
    count <= 1 -> RoundedCornerShape(cornerRadius)
    index == 0 -> RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
    index == count - 1 -> RoundedCornerShape(bottomStart = cornerRadius, bottomEnd = cornerRadius)
    else -> RectangleShape
}

/**
 * Continuous white/dark squircle grouped card matching `IosFormCard` in `OnboardingView.swift`.
 */
@Composable
fun IosFormCard(
    modifier: Modifier = Modifier,
    hasError: Boolean = false,
    useElevatedFill: Boolean = false,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val fillColor = if (useElevatedFill) IosTokens.fieldFill else IosTokens.listRowBackground
    val borderColor by animateColorAsState(
        targetValue = if (hasError) MaterialTheme.colorScheme.error else Color.Transparent,
        animationSpec = tween(200),
        label = "iosFormCardBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (hasError) 1.2.dp else 0.dp,
        animationSpec = tween(200),
        label = "iosFormCardBorderW"
    )
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillColor, shape)
            .then(
                if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, shape) else Modifier
            ),
        content = content
    )
}

@Composable
fun IosCardHorizontalDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 16.dp,
    endIndent: Dp = 16.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndent, end = endIndent)
            .height(0.6.dp)
            .background(IosTokens.separator)
    )
}

@Composable
fun IosCardVerticalDivider(
    modifier: Modifier = Modifier,
    height: Dp = 22.dp
) {
    Box(
        modifier = modifier
            .width(0.6.dp)
            .height(height)
            .background(IosTokens.separator)
    )
}

@Composable
fun IosCardTextRow(
    modifier: Modifier = Modifier,
    minHeight: Dp = 50.dp,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 12.dp,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/**
 * Clean borderless iOS text input matching `LiveFormattedTextField` / SwiftUI `TextField` inside cards.
 */
@Composable
fun IosBorderlessTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 16.sp,
        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    ),
    placeholderColor: Color = IosTokens.placeholder,
    textAlign: TextAlign = TextAlign.Start,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onFocusChange: ((Boolean) -> Unit)? = null
) {
    val effectiveStyle = textStyle.copy(textAlign = textAlign)
    val cursorColor = MaterialTheme.colorScheme.primary

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = effectiveStyle,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        cursorBrush = SolidColor(cursorColor),
        modifier = modifier.then(
            if (onFocusChange != null) {
                Modifier.onFocusChanged { onFocusChange(it.isFocused) }
            } else {
                Modifier
            }
        ),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = when (textAlign) {
                    TextAlign.End, TextAlign.Right -> Alignment.CenterEnd
                    TextAlign.Center -> Alignment.Center
                    else -> Alignment.CenterStart
                }
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = effectiveStyle.copy(color = placeholderColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        }
    )
}

/**
 * Left title + right-aligned borderless input inside an [IosFormCard] matching `IosCardInlineInputCell`.
 */
@Composable
fun IosCardInlineInputCell(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "--",
    isError: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        IosBorderlessTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            enabled = enabled,
            singleLine = true,
            textAlign = TextAlign.End,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp,
                color = when {
                    isError -> MaterialTheme.colorScheme.error
                    enabled -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                }
            ),
            modifier = Modifier.weight(1f)
        )
        trailingContent?.invoke()
    }
}

/**
 * Left title + right-aligned read-only value inside an [IosFormCard] matching `IosCardInlineValueCell`.
 */
@Composable
fun IosCardInlineValueCell(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    emptyPlaceholder: String = "--"
) {
    val trimmed = value.trim()
    val isPlaceholder = trimmed.isEmpty() || trimmed == "-" || trimmed == "--" || trimmed.equals("Auto", ignoreCase = true)
    val displayText = if (isPlaceholder) emptyPlaceholder else trimmed

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = displayText,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = if (isPlaceholder) IosTokens.placeholder.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Rounded-square colored iOS Settings icon badge matching `IosSettingsIconBadge` in `SettingsView.swift`.
 */
@Composable
fun IosSettingsIconBadge(
    icon: ImageVector,
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(badgeColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp)
        )
    }
}

/**
 * Circular Liquid Glass Back button showing iOS `<` chevron when iOS Design is ON
 * or Android `<-` arrow when Android Design is active.
 */
@Composable
fun IosBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Back"
) {
    val isIos = LocalLiquidGlassEnabled.current
    LiquidGlassIconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        if (isIos) {
            Icon(
                imageVector = Icons.Rounded.ArrowBackIosNew,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(18.dp)
                    .offset(x = (-0.5).dp)
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = contentDescription
            )
        }
    }
}

/**
 * Circular Liquid Glass Close (`X`) button matching `IosDefaultCloseButton` in `AppTheme.swift`.
 */
@Composable
fun IosCloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Close"
) {
    LiquidGlassIconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = contentDescription,
            modifier = Modifier.size(19.dp)
        )
    }
}

// MARK: - iOS Floating Liquid Glass Popup Menu with Spring Pop Animation

data class IosPopupMenuItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val isLocked: Boolean = false,
    val isDestructive: Boolean = false
)

data class IosPopupMenuSection(
    val title: String = "",
    val items: List<IosPopupMenuItem>
)

private class IosAnchorMenuPositionProvider(
    private val densityOffsetYPx: Int,
    private val alignEnd: Boolean,
    private val onTransformOriginResolved: (TransformOrigin) -> Unit
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val marginPx = (12 * (densityOffsetYPx.coerceAtLeast(1) / 6f)).toInt().coerceAtLeast(16)
        val rawX = if (alignEnd) {
            anchorBounds.right - popupContentSize.width
        } else {
            anchorBounds.left
        }
        val clampedX = rawX.coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))

        val rawY = anchorBounds.bottom + densityOffsetYPx
        val clampedY = rawY.coerceIn(marginPx, (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))

        val pivotX = ((anchorBounds.center.x - clampedX).toFloat() / popupContentSize.width.coerceAtLeast(1)).coerceIn(0.15f, 0.85f)
        val pivotY = ((anchorBounds.center.y - clampedY).toFloat() / popupContentSize.height.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
        onTransformOriginResolved(TransformOrigin(pivotX, pivotY))

        return IntOffset(clampedX, clampedY)
    }
}

/**
 * Floating iOS 26/27 Liquid Glass Popup Menu (`UIMenu`) with authentic spring pop animation
 * and live in-window backdrop blur & optical refraction when [anchorBoundsInRoot] is supplied.
 */
@Composable
fun IosLiquidGlassPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    sections: List<IosPopupMenuSection>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 210.dp,
    maxWidth: Dp = 265.dp,
    maxHeight: Dp = 460.dp,
    alignEnd: Boolean = false,
    anchorBoundsInRoot: Rect? = null
) {
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val gapPx = with(density) { 6.dp.roundToPx() }

    val overlayHost = LocalIosOverlayHost.current
    val rootBackdrop = LocalRootLiquidBackdrop.current
    val isDarkState = rememberUpdatedState(isDark)

    // Keep menu mounted during iOS-matching aspect-morph collapse animation back to anchor
    var keepVisible by remember { mutableStateOf(expanded) }
    val scaleXAnim = remember { Animatable(if (expanded) 0.35f else 0.35f) }
    val scaleYAnim = remember { Animatable(if (expanded) 0.22f else 0.22f) }
    val alphaAnim = remember { Animatable(0f) }
    var transformOrigin by remember { mutableStateOf(TransformOrigin(if (alignEnd) 0.85f else 0.15f, 0.04f)) }
    val overlayKey = remember { Any() }

    LaunchedEffect(expanded, animationsEnabled) {
        if (expanded) {
            keepVisible = true
            if (animationsEnabled) {
                scaleXAnim.snapTo(0.35f)
                scaleYAnim.snapTo(0.22f)
                launch {
                    scaleXAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f, visibilityThreshold = 0.001f)
                    )
                }
                scaleYAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f, visibilityThreshold = 0.001f)
                )
            } else {
                scaleXAnim.snapTo(1f)
                scaleYAnim.snapTo(1f)
            }
        } else if (keepVisible) {
            if (animationsEnabled) {
                launch {
                    scaleXAnim.animateTo(0.35f, tween(160, easing = FastOutSlowInEasing))
                }
                scaleYAnim.animateTo(0.22f, tween(160, easing = FastOutSlowInEasing))
            } else {
                scaleXAnim.snapTo(0.35f)
                scaleYAnim.snapTo(0.22f)
            }
            keepVisible = false
        }
    }

    LaunchedEffect(expanded, animationsEnabled) {
        if (expanded) {
            if (animationsEnabled) {
                alphaAnim.snapTo(0f)
                alphaAnim.animateTo(1f, tween(95, easing = FastOutSlowInEasing))
            } else {
                alphaAnim.snapTo(1f)
            }
        } else if (keepVisible) {
            if (animationsEnabled) {
                alphaAnim.animateTo(0f, tween(140, easing = FastOutSlowInEasing))
            } else {
                alphaAnim.snapTo(0f)
            }
        }
    }

    val shape = RoundedCornerShape(28.dp)
    val baseGlassColor = if (isDark) {
        Color(0xFF1F222A).copy(alpha = 0.64f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }
    val fallbackBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    val baseGlassColorState = rememberUpdatedState(baseGlassColor)
    val currentSections by rememberUpdatedState(sections)
    val currentSelectedId by rememberUpdatedState(selectedId)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentAnchorBounds by rememberUpdatedState(anchorBoundsInRoot)

    @Composable
    fun MenuPanelContent(panelModifier: Modifier) {
        Box(modifier = panelModifier) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                currentSections.forEachIndexed { secIdx, section ->
                    if (secIdx > 0) {
                        HorizontalDivider(
                            color = IosTokens.separator,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    if (section.title.isNotBlank()) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = IosTokens.placeholder,
                            modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
                        )
                    }
                    section.items.forEach { item ->
                        val isSelected = item.id == currentSelectedId
                        val textColor = when {
                            item.isDestructive -> IosTokens.destructive
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) {
                                    currentOnSelect(item.id)
                                    currentOnDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(24.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (isSelected && !item.isLocked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 17.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!item.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = IosTokens.placeholder,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (item.isLocked) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Locked",
                                    tint = IosTokens.destructive,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (anchorBoundsInRoot != null && overlayHost != null) {
        if (keepVisible) {
            overlayHost.put(overlayKey) {
                BackHandler(enabled = expanded) { currentOnDismiss() }

                val anchor = currentAnchorBounds ?: Rect.Zero
                var rootSize by remember { mutableStateOf(IntSize.Zero) }
                var hostOriginInRoot by remember { mutableStateOf(Offset.Zero) }
                var panelSize by remember { mutableStateOf(IntSize.Zero) }
                val marginPx = with(density) { 14.dp.roundToPx() }
                val topBoundPx = WindowInsets.statusBars.getTop(density) + marginPx
                val bottomBoundPx = (rootSize.height - WindowInsets.navigationBars.getBottom(density) - marginPx)
                    .coerceAtLeast(topBoundPx + 1)
                val effectiveMaxHeight = if (rootSize.height > 0) {
                    minOf(maxHeight, with(density) { (bottomBoundPx - topBoundPx).coerceAtLeast(120).toDp() })
                } else {
                    maxHeight
                }

                val anchorLocal = Rect(
                    left = anchor.left - hostOriginInRoot.x,
                    top = anchor.top - hostOriginInRoot.y,
                    right = anchor.right - hostOriginInRoot.x,
                    bottom = anchor.bottom - hostOriginInRoot.y
                )

                val rawX = if (alignEnd) anchorLocal.right.toInt() - panelSize.width else anchorLocal.left.toInt()
                val clampedX = if (rootSize.width > 0 && panelSize.width > 0) {
                    rawX.coerceIn(marginPx, (rootSize.width - panelSize.width - marginPx).coerceAtLeast(marginPx))
                } else rawX

                // Open normally below anchor; if located too low, shift upward only until it fits inside screen borders.
                val rawY = anchorLocal.bottom.toInt() + gapPx
                val clampedY = if (rootSize.height > 0 && panelSize.height > 0) {
                    rawY.coerceIn(topBoundPx, (bottomBoundPx - panelSize.height).coerceAtLeast(topBoundPx))
                } else rawY

                val pivotX = if (panelSize.width > 0) {
                    ((anchorLocal.center.x - clampedX) / panelSize.width.toFloat()).coerceIn(0.15f, 0.85f)
                } else if (alignEnd) 0.85f else 0.15f
                val pivotY = if (panelSize.height > 0) {
                    ((anchorLocal.center.y - clampedY) / panelSize.height.toFloat()).coerceIn(0.05f, 0.95f)
                } else 0.05f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            hostOriginInRoot = coords.positionInRoot()
                            rootSize = coords.size
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { currentOnDismiss() }
                ) {
                    val isMeasured = panelSize.width > 0 && panelSize.height > 0 && rootSize.height > 0
                    val containerMod = modifier
                        .onSizeChanged { panelSize = it }
                        .graphicsLayer {
                            translationX = clampedX.toFloat()
                            translationY = clampedY.toFloat()
                            this.transformOrigin = TransformOrigin(pivotX, pivotY)
                            scaleX = scaleXAnim.value
                            scaleY = scaleYAnim.value
                            alpha = if (isMeasured) alphaAnim.value else 0f
                        }
                        .widthIn(min = minWidth, max = maxWidth)
                        .heightIn(max = effectiveMaxHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}

                    val panelMod = if (canUseHardwareBackdrop && rootBackdrop != null) {
                        containerMod.drawBackdrop(
                            backdrop = rootBackdrop,
                            shape = { shape },
                            effects = {
                                vibrancy()
                                blur(18.dp.toPx())
                                lens(
                                    refractionHeight = 14.dp.toPx(),
                                    refractionAmount = 18.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            },
                            highlight = {
                                Highlight.Ambient.copy(
                                    width = Highlight.Ambient.width / 1.25f,
                                    blurRadius = Highlight.Ambient.blurRadius / 1.25f,
                                    alpha = if (isDarkState.value) 0.60f else 0.85f
                                )
                            },
                            shadow = {
                                Shadow(
                                    radius = 28.dp,
                                    offset = DpOffset(0.dp, 10.dp),
                                    color = Color.Black.copy(alpha = if (isDarkState.value) 0.44f else 0.14f)
                                )
                            },
                            onDrawSurface = {
                                drawRect(baseGlassColorState.value)
                            }
                        )
                    } else {
                        containerMod
                            .shadow(22.dp, shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.14f))
                            .clip(shape)
                            .background(baseGlassColor.copy(alpha = 0.94f), shape)
                            .border(0.6.dp, fallbackBorderColor, shape)
                    }

                    MenuPanelContent(panelMod)
                }
            }
        } else {
            overlayHost.remove(overlayKey)
        }

        DisposableEffect(overlayHost, overlayKey) {
            onDispose { overlayHost.remove(overlayKey) }
        }
        return
    }

    if (!keepVisible) return

    val positionProvider = remember(gapPx, alignEnd) {
        IosAnchorMenuPositionProvider(
            densityOffsetYPx = gapPx,
            alignEnd = alignEnd,
            onTransformOriginResolved = { origin ->
                if (transformOrigin != origin) transformOrigin = origin
            }
        )
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            clippingEnabled = false
        )
    ) {
        val localPopupBackdrop = rememberCanvasBackdrop {
            drawRect(if (isDarkState.value) Color(0xFF1F222A) else Color(0xFFFFFFFF))
        }
        val containerMod = modifier
            .graphicsLayer {
                this.transformOrigin = transformOrigin
                scaleX = scaleXAnim.value
                scaleY = scaleYAnim.value
                alpha = alphaAnim.value
            }
            .widthIn(min = minWidth, max = maxWidth)
            .heightIn(max = maxHeight)

        val panelMod = if (canUseHardwareBackdrop) {
            containerMod.drawBackdrop(
                backdrop = localPopupBackdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(16.dp.toPx())
                    lens(
                        refractionHeight = 12.dp.toPx(),
                        refractionAmount = 16.dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = true
                    )
                },
                highlight = {
                    Highlight.Ambient.copy(alpha = if (isDarkState.value) 0.55f else 0.78f)
                },
                shadow = {
                    Shadow(
                        radius = 24.dp,
                        offset = DpOffset(0.dp, 8.dp),
                        color = Color.Black.copy(alpha = if (isDarkState.value) 0.44f else 0.14f)
                    )
                },
                onDrawSurface = {
                    drawRect(baseGlassColorState.value)
                }
            )
        } else {
            containerMod
                .shadow(20.dp, shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.14f))
                .clip(shape)
                .background(baseGlassColor.copy(alpha = 0.94f), shape)
                .border(0.6.dp, fallbackBorderColor, shape)
        }

        MenuPanelContent(panelMod)
    }
}

/**
 * Convenience overload for a flat list of string options inside [IosLiquidGlassPopupMenu].
 */
@Composable
fun IosLiquidGlassPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<String>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 200.dp,
    maxHeight: Dp = 460.dp,
    alignEnd: Boolean = false,
    anchorBoundsInRoot: Rect? = null
) {
    val sections = remember(options) {
        listOf(IosPopupMenuSection(items = options.map { IosPopupMenuItem(id = it, title = it) }))
    }
    IosLiquidGlassPopupMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        sections = sections,
        selectedId = selectedId,
        onSelect = onSelect,
        modifier = modifier,
        minWidth = minWidth,
        maxHeight = maxHeight,
        alignEnd = alignEnd,
        anchorBoundsInRoot = anchorBoundsInRoot
    )
}

/**
 * iOS card popup picker cell matching `IosCardPopupPickerCell` in `OnboardingView.swift`.
 * Captures its bounds in root so [IosLiquidGlassPopupMenu] blurs and refracts the real screen.
 */
@Composable
fun IosCardPopupPickerCell(
    title: String,
    displayValue: String,
    sections: List<IosPopupMenuSection>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    showUpDownChevron: Boolean = false,
    alignMenuEnd: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            anchorBounds = coords.boundsInRoot()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = displayValue.ifEmpty { "--" },
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showUpDownChevron) {
                Icon(
                    imageVector = Icons.Rounded.UnfoldMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        IosLiquidGlassPopupMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            sections = sections,
            selectedId = selectedId,
            onSelect = onSelect,
            alignEnd = alignMenuEnd,
            anchorBoundsInRoot = anchorBounds
        )
    }
}

@JvmName("IosCardPopupPickerCellOptions")
@Composable
fun IosCardPopupPickerCell(
    title: String,
    displayValue: String,
    options: List<String>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    showUpDownChevron: Boolean = false,
    alignMenuEnd: Boolean = true
) {
    val sections = remember(options) {
        listOf(IosPopupMenuSection(items = options.map { IosPopupMenuItem(id = it, title = it) }))
    }
    IosCardPopupPickerCell(
        title = title,
        displayValue = displayValue,
        sections = sections,
        selectedId = selectedId,
        onSelect = onSelect,
        modifier = modifier,
        isError = isError,
        showUpDownChevron = showUpDownChevron,
        alignMenuEnd = alignMenuEnd
    )
}

// MARK: - iOS Alert Dialog & Modal Sheet

/**
 * Authentic iOS 26/27 Alert Dialog with spring pop-in, Liquid Glass rounded card,
 * centered typography, and capsule Liquid Glass action buttons.
 */
@Composable
fun IosAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    confirmText: String = "OK",
    onConfirm: () -> Unit,
    confirmDestructive: Boolean = false,
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    dismissOnClickOutside: Boolean = true,
    customContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scale = remember { Animatable(if (animationsEnabled) 0.88f else 1f) }
    val alpha = remember { Animatable(if (animationsEnabled) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            scale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 480f))
        }
    }
    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            alpha.animateTo(1f, tween(160))
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissOnClickOutside
        )
    ) {
        val shape = RoundedCornerShape(28.dp)
        val surfaceFill = if (isDark) Color(0xFF1F222A).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.95f)
        val borderColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)

        IosOverlayHost {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f * alpha.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = dismissOnClickOutside
                ) { onDismissRequest() }
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        this.alpha = alpha.value
                    }
                    .widthIn(min = 280.dp, max = 340.dp)
                    .fillMaxWidth()
                    .shadow(24.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f))
                    .clip(shape)
                    .background(surfaceFill, shape)
                    .border(0.6.dp, borderColor, shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (!message.isNullOrBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                customContent?.invoke(this)

                Spacer(modifier = Modifier.height(2.dp))
                if (dismissText != null && onDismiss != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassOutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(dismissText, maxLines = 1)
                        }
                        if (confirmDestructive) {
                            LiquidGlassButton(
                                onClick = onConfirm,
                                modifier = Modifier.weight(1f),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = IosTokens.destructive,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(confirmText, maxLines = 1)
                            }
                        } else {
                            LiquidGlassButton(
                                onClick = onConfirm,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(confirmText, maxLines = 1)
                            }
                        }
                    }
                } else {
                    LiquidGlassButton(
                        onClick = onConfirm,
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (confirmDestructive) {
                            androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = IosTokens.destructive,
                                contentColor = Color.White
                            )
                        } else {
                            androidx.compose.material3.ButtonDefaults.buttonColors()
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
                    ) {
                        Text(confirmText, maxLines = 1)
                    }
                }
            }
        }
        }
    }
}

/**
 * Authentic iOS frosted translucent bottom Modal Sheet matching SwiftUI `.sheet` with:
 * - real in-window `drawBackdrop(rootBackdrop)` blur
 * - vertical drag-to-dismiss gesture on handle/header
 * - smooth slide-down dismiss animation
 * - nested [IosOverlayHost] so popup menus inside sheets blur the sheet content
 */
val LocalIosSheetDismiss = androidx.compose.runtime.compositionLocalOf<((() -> Unit) -> Unit)?> { null }

@Composable
fun IosModalSheet(
    onDismissRequest: () -> Unit,
    title: String,
    leadingActionLabel: String? = null,
    useCloseOrb: Boolean = false,
    trailingActionLabel: String? = null,
    trailingEnabled: Boolean = true,
    onTrailingAction: (() -> Unit)? = null,
    dismissOnTrailingAction: Boolean = false,
    maxContentHeightFraction: Float = 0.90f,
    content: @Composable ColumnScope.() -> Unit
) {
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val slideFraction = remember { Animatable(if (animationsEnabled) 1f else 0f) }
    val scrimAlpha = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val dragOffsetPx = remember { Animatable(0f) }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var isDismissing by remember { mutableStateOf(false) }
    var sheetHeightPx by remember { mutableIntStateOf(with(density) { 560.dp.roundToPx() }) }
    var lastDragDelta by remember { mutableStateOf(0f) }

    val overlayHost = LocalIosOverlayHost.current
    val rootBackdrop = LocalRootLiquidBackdrop.current
    val overlayKey = remember { Any() }
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentTrailingAction by rememberUpdatedState(onTrailingAction)

    val dismissAnimatedWithAction: (() -> Unit) -> Unit = { afterDismiss ->
        if (!isDismissing) {
            isDismissing = true
            scope.launch {
                if (animationsEnabled) {
                    launch { scrimAlpha.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
                    slideFraction.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                }
                afterDismiss()
            }
        }
    }

    val dismissAnimated: () -> Unit = {
        dismissAnimatedWithAction { currentOnDismiss() }
    }

    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            launch { scrimAlpha.animateTo(1f, tween(200)) }
            slideFraction.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 360f))
        } else {
            scrimAlpha.snapTo(1f)
            slideFraction.snapTo(0f)
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val sheetFill = if (isDark) {
        Color(0xFF16181E).copy(alpha = 0.86f)
    } else {
        Color(0xFFF3F3F7).copy(alpha = 0.84f)
    }
    val sheetFillState = rememberUpdatedState(sheetFill)
    val sheetIsDarkState = rememberUpdatedState(isDark)

    @Composable
    fun SheetScaffoldBody() {
        val currentSlidePx = slideFraction.value * sheetHeightPx.coerceAtLeast(1) + dragOffsetPx.value
        val dragDismissFraction = (dragOffsetPx.value / sheetHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val effectiveScrimAlpha = (0.34f * scrimAlpha.value * (1f - dragDismissFraction)).coerceIn(0f, 0.34f)
        // Full-screen overlay host so popup menus opened inside sheets never resize the sheet
        // and can extend/shift freely inside screen borders while blurring the sheet and screen.
        val childOverlayState = remember { IosOverlayState() }
        val fullSheetBackdrop = rememberLayerBackdrop()

        CompositionLocalProvider(
            LocalIosOverlayHost provides childOverlayState,
            LocalRootLiquidBackdrop provides if (canUseHardwareBackdrop) fullSheetBackdrop else null,
            LocalIosSheetDismiss provides dismissAnimatedWithAction
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (canUseHardwareBackdrop) Modifier.layerBackdrop(fullSheetBackdrop) else Modifier)
                        .background(Color.Black.copy(alpha = effectiveScrimAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { dismissAnimated() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val baseSheetMod = Modifier
                        .graphicsLayer {
                            translationY = currentSlidePx
                        }
                        .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .heightIn(max = 760.dp)
                        .imePadding()

                    val glassSheetMod = if (canUseHardwareBackdrop && rootBackdrop != null) {
                        baseSheetMod.drawBackdrop(
                            backdrop = rootBackdrop,
                            shape = { sheetShape },
                            effects = {
                                vibrancy()
                                blur(24.dp.toPx())
                            },
                            highlight = {
                                Highlight.Ambient.copy(
                                    width = Highlight.Ambient.width / 1.4f,
                                    blurRadius = Highlight.Ambient.blurRadius / 1.4f,
                                    alpha = if (sheetIsDarkState.value) 0.42f else 0.70f
                                )
                            },
                            shadow = {
                                Shadow(
                                    radius = 28.dp,
                                    offset = DpOffset(0.dp, (-6).dp),
                                    color = Color.Black.copy(alpha = if (sheetIsDarkState.value) 0.40f else 0.14f)
                                )
                            },
                            onDrawSurface = {
                                drawRect(sheetFillState.value)
                            }
                        )
                    } else {
                        baseSheetMod
                            .shadow(22.dp, sheetShape, ambientColor = Color.Black.copy(alpha = 0.22f))
                            .clip(sheetShape)
                            .background(sheetFill.copy(alpha = 0.96f), sheetShape)
                    }

                    Column(
                        modifier = glassSheetMod
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .navigationBarsPadding()
                    ) {
                        // Draggable header zone (capsule grabber + inline nav bar)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(sheetHeightPx) {
                                    detectVerticalDragGestures(
                                        onDragStart = { lastDragDelta = 0f },
                                        onDragEnd = {
                                            if (dragOffsetPx.value > sheetHeightPx * 0.24f || lastDragDelta > 18f) {
                                                isDismissing = true
                                                scope.launch {
                                                    launch { scrimAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing)) }
                                                    dragOffsetPx.animateTo(sheetHeightPx.toFloat(), tween(210, easing = FastOutSlowInEasing))
                                                    currentOnDismiss()
                                                }
                                            } else {
                                                scope.launch {
                                                    dragOffsetPx.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 420f))
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch {
                                                dragOffsetPx.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 420f))
                                            }
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            lastDragDelta = dragAmount
                                            val next = dragOffsetPx.value + if (dragOffsetPx.value < 0f || dragAmount < 0f && dragOffsetPx.value <= 0f) {
                                                dragAmount * 0.18f
                                            } else {
                                                dragAmount
                                            }
                                            scope.launch {
                                                dragOffsetPx.snapTo(next.coerceAtLeast(-32f))
                                            }
                                        }
                                    )
                                }
                        ) {
                            // Drag indicator capsule
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(38.dp)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(IosTokens.tertiaryLabel)
                                )
                            }

                            // Inline iOS navigation bar header
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 50.dp)
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                                    when {
                                        useCloseOrb -> IosCloseButton(onClick = dismissAnimated)
                                        leadingActionLabel != null -> LiquidGlassTextButton(
                                            onClick = dismissAnimated,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(leadingActionLabel, maxLines = 1)
                                        }
                                    }
                                }

                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = if (title.length > 18) 15.5.sp else 17.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 70.dp)
                                )

                                if (trailingActionLabel != null && currentTrailingAction != null) {
                                    Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                                        LiquidGlassTextButton(
                                            onClick = {
                                                if (dismissOnTrailingAction) {
                                                    dismissAnimatedWithAction { currentTrailingAction?.invoke() }
                                                } else {
                                                    currentTrailingAction?.invoke()
                                                }
                                            },
                                            enabled = trailingEnabled,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = trailingActionLabel,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            content = content
                        )
                    }
                }
                childOverlayState.RenderOverlays()
            }
        }
    }

    if (overlayHost != null) {
        overlayHost.put(overlayKey) {
            BackHandler(enabled = true) { dismissAnimated() }
            SheetScaffoldBody()
        }
        DisposableEffect(overlayHost, overlayKey) {
            onDispose { overlayHost.remove(overlayKey) }
        }
        return
    }

    Dialog(
        onDismissRequest = dismissAnimated,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        SheetScaffoldBody()
    }
}
