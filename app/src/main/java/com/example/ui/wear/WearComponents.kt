package com.example.ui.wear

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class WearScreenShapeOverride {
    AUTO,
    ROUND,
    SQUARE
}

val LocalWearIsRound = compositionLocalOf { false }

fun isWearDevice(context: Context, configuration: Configuration): Boolean {
    val hasWatchFeature = try {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)
    } catch (_: Exception) {
        false
    }
    val isWatchUiMode =
        (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_WATCH
    val isSmallWatchDisplay =
        minOf(configuration.screenWidthDp, configuration.screenHeightDp) in 1..260
    return hasWatchFeature || isWatchUiMode || configuration.isScreenRound || isSmallWatchDisplay
}

/**
 * Top status bar for Wear OS screens showing live UTC time (critical for amateur radio logging),
 * online/offline status dot, and optional screen title / back navigation.
 * Automatically adapts its geometry and padding to Circular vs. Square screens.
 */
@Composable
fun WearTimeHeader(
    title: String? = null,
    isOnline: Boolean = true,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isRound = LocalWearIsRound.current
    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentMillis = System.currentTimeMillis()
            delay(10_000L)
        }
    }

    val utcTimeText = remember(currentMillis / 10_000L) {
        SimpleDateFormat("HH:mm 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(currentMillis))
    }

    if (isRound) {
        // Circular Watch Header: Centered at top arc with generous horizontal inset to avoid bezel clipping
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 6.dp, start = 28.dp, end = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isOnline) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = utcTimeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (title != null || onBack != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (onBack != null) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (title != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                    }
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        // Square Watch Header: Full-width compact top bar maximizing square screen corners
        Row(
            modifier = modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = title ?: "RadioLog Pro",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isOnline) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error)
                )
                Text(
                    text = utcTimeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Adaptive Scroll Position Indicator that renders:
 * - A curved bezel arc on Circular (Round) Wear OS screens.
 * - A vertical track bar on Square Wear OS screens.
 */
@Composable
fun WearPositionIndicator(
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val isRound = LocalWearIsRound.current
    val layoutInfo = listState.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems <= 1) return

    val visibleItems = layoutInfo.visibleItemsInfo
    if (visibleItems.isEmpty()) return

    val firstIndex = listState.firstVisibleItemIndex.toFloat()
    val visibleCount = visibleItems.size.toFloat().coerceAtLeast(1f)
    val thumbFraction = (visibleCount / totalItems.toFloat()).coerceIn(0.15f, 1f)
    val maxScrollIndex = (totalItems - visibleItems.size).coerceAtLeast(1).toFloat()
    val scrollProgress = (firstIndex / maxScrollIndex).coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = scrollProgress,
        animationSpec = tween(150),
        label = "wearScrollProgress"
    )
    val animatedFraction by animateFloatAsState(
        targetValue = thumbFraction,
        animationSpec = tween(150),
        label = "wearThumbFraction"
    )

    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
    val thumbColor = MaterialTheme.colorScheme.primary

    if (isRound) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val strokeWidth = 3.5.dp.toPx()
            val inset = strokeWidth / 2f + 3.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val totalSweep = 56f
            val startAngle = -totalSweep / 2f
            // Track arc
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Thumb arc
            val thumbSweep = (totalSweep * animatedFraction).coerceAtLeast(10f)
            val thumbStart = startAngle + (totalSweep - thumbSweep) * animatedProgress
            drawArc(
                color = thumbColor,
                startAngle = thumbStart,
                sweepAngle = thumbSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(end = 2.dp, top = 28.dp, bottom = 12.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Canvas(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(0.65f)
            ) {
                val trackHeight = size.height
                val thumbHeight = (trackHeight * animatedFraction).coerceAtLeast(12.dp.toPx())
                val thumbTop = (trackHeight - thumbHeight) * animatedProgress
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, trackHeight),
                    cornerRadius = CornerRadius(size.width / 2f, size.width / 2f)
                )
                drawRoundRect(
                    color = thumbColor,
                    topLeft = Offset(0f, thumbTop),
                    size = Size(size.width, thumbHeight),
                    cornerRadius = CornerRadius(size.width / 2f, size.width / 2f)
                )
            }
        }
    }
}

/**
 * Adaptive Wear OS Scaffold that frames content properly for both Circular and Square screens,
 * includes the UTC Time Header and adaptive Scroll Position Indicator, and wires rotary crown scrolling.
 */
@Composable
fun WearScaffold(
    title: String? = null,
    isOnline: Boolean = true,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    val isRound = LocalWearIsRound.current
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    val topPadding: Dp = when {
        isRound && (title != null || onBack != null) -> 38.dp
        isRound -> 22.dp
        else -> 24.dp
    }
    val bottomPadding: Dp = if (isRound) 28.dp else 10.dp
    val horizontalPadding: Dp = if (isRound) 12.dp else 6.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .let { mod ->
                if (isRound) mod.clip(CircleShape) else mod
            }
            .onRotaryScrollEvent { event ->
                coroutineScope.launch {
                    listState.scrollBy(event.verticalScrollPixels)
                }
                true
            }
            .focusRequester(focusRequester)
            .focusable()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = topPadding,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            content()
        }

        // Top Time & Title Overlay with subtle gradient/backdrop so scrolling items don't clash
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.background.copy(alpha = if (isRound) 0.88f else 0.95f)
                )
        ) {
            WearTimeHeader(
                title = title,
                isOnline = isOnline,
                onBack = onBack
            )
        }

        WearPositionIndicator(
            listState = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

/**
 * Modifier that applies subtle curved scaling and tapering on Circular Wear OS screens
 * while keeping full width on Square screens.
 */
@Composable
fun Modifier.wearCurvedItem(
    listState: LazyListState,
    itemKey: Any? = null
): Modifier {
    val isRound = LocalWearIsRound.current
    if (!isRound) return this

    return this.graphicsLayer {
        val layoutInfo = listState.layoutInfo
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        if (viewportHeight <= 0) return@graphicsLayer

        val visibleItem = if (itemKey != null) {
            layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }
        } else null

        if (visibleItem != null) {
            val itemCenter = visibleItem.offset + visibleItem.size / 2f
            val viewportCenter = viewportHeight / 2f
            val normalizedDistance = (abs(itemCenter - viewportCenter) / viewportCenter).coerceIn(0f, 1f)
            val scale = 1f - (normalizedDistance * normalizedDistance * 0.14f)
            val alphaFactor = 1f - (normalizedDistance * normalizedDistance * 0.25f)
            scaleX = scale
            scaleY = scale
            alpha = alphaFactor
        }
    }
}

/**
 * Primary pill/rounded button styled for Wear OS (pill shape on Circular screens, rounded rect on Square screens).
 */
@Composable
fun WearPrimaryButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    modifier: Modifier = Modifier
) {
    val isRound = LocalWearIsRound.current
    val shape = if (isRound) CircleShape else RoundedCornerShape(12.dp)

    Surface(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        shape = shape,
        color = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
            .fillMaxWidth(if (isRound) 0.92f else 1f)
            .height(30.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Secondary chip/card button for Wear OS lists and actions.
 */
@Composable
fun WearChip(
    label: String,
    secondaryLabel: String? = null,
    icon: ImageVector? = null,
    trailingText: String? = null,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isRound = LocalWearIsRound.current
    val shape = if (isRound) RoundedCornerShape(22.dp) else RoundedCornerShape(10.dp)
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }

    Surface(
        onClick = onClick,
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth(if (isRound) 0.94f else 1f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!secondaryLabel.isNullOrBlank()) {
                        Text(
                            text = secondaryLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (!trailingText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Compact square tile for 2-column grids (especially effective on Square Wear OS displays,
 * and also usable as paired action buttons on Circular displays).
 */
@Composable
fun WearTileButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val isRound = LocalWearIsRound.current
    val shape = if (isRound) RoundedCornerShape(16.dp) else RoundedCornerShape(10.dp)

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.height(36.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isRound) Arrangement.Center else Arrangement.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        lineHeight = 9.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
