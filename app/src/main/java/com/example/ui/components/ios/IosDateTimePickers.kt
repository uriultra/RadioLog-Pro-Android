package com.example.ui.components.ios

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.liquid.LiquidGlassTextButton
import com.example.ui.components.liquid.LocalLiquidGlassAnimations
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

private val MONTH_NAMES = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

private val WEEKDAY_HEADERS = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")

/**
 * Authentic iOS `.graphical` Calendar Date Picker Sheet (UTC), including clickable
 * `"MMMM yyyy >"` header that toggles an in-card Month & Year spinning wheel picker.
 */
@Composable
fun IosUtcDatePickerSheet(
    title: String,
    initialMillis: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    val initialCal = remember(initialMillis) {
        Calendar.getInstance(UTC_TZ).apply { timeInMillis = initialMillis }
    }
    val todayCal = remember { Calendar.getInstance(UTC_TZ) }
    val animationsEnabled = LocalLiquidGlassAnimations.current

    var selectedYear by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var selectedMonth by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDay by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }

    var displayedYear by remember(initialMillis) { mutableIntStateOf(selectedYear) }
    var displayedMonth by remember(initialMillis) { mutableIntStateOf(selectedMonth) }
    var showMonthYearWheel by remember { mutableStateOf(false) }

    val yearRange = remember { (1970..2099).toList() }

    IosModalSheet(
        onDismissRequest = onDismiss,
        title = title,
        leadingActionLabel = "Cancel",
        trailingActionLabel = "OK",
        onTrailingAction = {
            val merged = Calendar.getInstance(UTC_TZ).apply {
                timeInMillis = initialMillis
                val h = get(Calendar.HOUR_OF_DAY)
                val m = get(Calendar.MINUTE)
                val s = get(Calendar.SECOND)
                clear()
                set(selectedYear, selectedMonth, selectedDay, h, m, s)
            }
            onSelect(merged.timeInMillis)
            onDismiss()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .padding(bottom = 16.dp)
        ) {
            IosFormCard {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                    // Header row: "December 2026 >"   "<"   ">"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showMonthYearWheel = !showMonthYearWheel }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${MONTH_NAMES[displayedMonth]} $displayedYear",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (showMonthYearWheel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = if (showMonthYearWheel) {
                                    Icons.Rounded.KeyboardArrowDown
                                } else {
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight
                                },
                                contentDescription = "Pick month and year",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (!showMonthYearWheel) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (displayedMonth == 0) {
                                            displayedMonth = 11
                                            displayedYear = (displayedYear - 1).coerceAtLeast(1970)
                                        } else {
                                            displayedMonth--
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous month",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (displayedMonth == 11) {
                                            displayedMonth = 0
                                            displayedYear = (displayedYear + 1).coerceAtMost(2099)
                                        } else {
                                            displayedMonth++
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next month",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (showMonthYearWheel) {
                        // In-card Month + Year iOS wheel selector
                        val wheelHeight = 196.dp
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(wheelHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(IosTokens.separator.copy(alpha = 0.48f))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IosWheelPickerColumn(
                                    items = MONTH_NAMES,
                                    selectedIndex = displayedMonth,
                                    onIndexSelected = { m ->
                                        displayedMonth = m
                                        val maxDay = daysInMonth(displayedYear, m)
                                        if (selectedDay > maxDay) selectedDay = maxDay
                                        selectedMonth = m
                                    },
                                    modifier = Modifier.weight(1.4f),
                                    itemHeight = 38.dp,
                                    visibleCount = 5
                                )
                                IosWheelPickerColumn(
                                    items = yearRange.map { it.toString() },
                                    selectedIndex = (displayedYear - 1970).coerceIn(0, yearRange.lastIndex),
                                    onIndexSelected = { idx ->
                                        val y = yearRange[idx]
                                        displayedYear = y
                                        val maxDay = daysInMonth(y, displayedMonth)
                                        if (selectedDay > maxDay) selectedDay = maxDay
                                        selectedYear = y
                                    },
                                    modifier = Modifier.weight(1f),
                                    itemHeight = 38.dp,
                                    visibleCount = 5
                                )
                            }
                        }
                    } else {
                        // Weekday headers
                        Row(modifier = Modifier.fillMaxWidth()) {
                            WEEKDAY_HEADERS.forEach { dayName ->
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = IosTokens.placeholder.copy(alpha = 0.72f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 6.dp)
                                )
                            }
                        }

                        // Month day grid
                        val monthKey = displayedYear * 12 + displayedMonth
                        AnimatedContent(
                            targetState = monthKey,
                            transitionSpec = {
                                if (!animationsEnabled) {
                                    fadeIn(androidx.compose.animation.core.snap()) togetherWith fadeOut(androidx.compose.animation.core.snap())
                                } else if (targetState > initialState) {
                                    (slideInHorizontally { it / 5 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 5 } + fadeOut())
                                } else {
                                    (slideInHorizontally { -it / 5 } + fadeIn()) togetherWith (slideOutHorizontally { it / 5 } + fadeOut())
                                }
                            },
                            label = "iosCalendarMonth"
                        ) { targetKey ->
                            val y = targetKey / 12
                            val m = targetKey % 12
                            val firstDayOfWeek = remember(y, m) {
                                Calendar.getInstance(UTC_TZ).apply {
                                    clear()
                                    set(y, m, 1)
                                }.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun
                            }
                            val totalDays = remember(y, m) { daysInMonth(y, m) }
                            val rows = ((firstDayOfWeek + totalDays) + 6) / 7

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (row in 0 until rows) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        for (col in 0..6) {
                                            val cellIdx = row * 7 + col
                                            val dayNum = cellIdx - firstDayOfWeek + 1
                                            if (dayNum in 1..totalDays) {
                                                val isSelected = y == selectedYear && m == selectedMonth && dayNum == selectedDay
                                                val isToday = y == todayCal.get(Calendar.YEAR) &&
                                                    m == todayCal.get(Calendar.MONTH) &&
                                                    dayNum == todayCal.get(Calendar.DAY_OF_MONTH)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(42.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                when {
                                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                                    else -> Color.Transparent
                                                                }
                                                            )
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = null
                                                            ) {
                                                                selectedYear = y
                                                                selectedMonth = m
                                                                selectedDay = dayNum
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = dayNum.toString(),
                                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                                fontSize = 18.sp,
                                                                fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal
                                                            ),
                                                            color = when {
                                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                                isToday -> MaterialTheme.colorScheme.primary
                                                                else -> MaterialTheme.colorScheme.onSurface
                                                            }
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun daysInMonth(year: Int, month: Int): Int {
    return Calendar.getInstance(UTC_TZ).apply {
        clear()
        set(year, month, 1)
    }.getActualMaximum(Calendar.DAY_OF_MONTH)
}

/**
 * Authentic iOS 3-column cylindrical **Wheel Time Picker** (UTC `HH : MM : SS`)
 * with an optional quick toggle to numeric `ConnectedIosFieldTriple` keyboard entry.
 */
@Composable
fun IosUtcTimePickerSheet(
    title: String,
    initialMillis: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    val initialCal = remember(initialMillis) {
        Calendar.getInstance(UTC_TZ).apply { timeInMillis = initialMillis }
    }
    var hour by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }
    var second by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.SECOND)) }

    var useKeyboardInput by remember { mutableStateOf(false) }
    var hourText by remember(initialMillis) { mutableStateOf(String.format(Locale.US, "%02d", hour)) }
    var minuteText by remember(initialMillis) { mutableStateOf(String.format(Locale.US, "%02d", minute)) }
    var secondText by remember(initialMillis) { mutableStateOf(String.format(Locale.US, "%02d", second)) }

    val hours = remember { (0..23).map { String.format(Locale.US, "%02d", it) } }
    val minutesAndSeconds = remember { (0..59).map { String.format(Locale.US, "%02d", it) } }

    IosModalSheet(
        onDismissRequest = onDismiss,
        title = title,
        leadingActionLabel = "Cancel",
        trailingActionLabel = "OK",
        onTrailingAction = {
            val h = if (useKeyboardInput) (hourText.toIntOrNull() ?: hour).coerceIn(0, 23) else hour
            val m = if (useKeyboardInput) (minuteText.toIntOrNull() ?: minute).coerceIn(0, 59) else minute
            val s = if (useKeyboardInput) (secondText.toIntOrNull() ?: second).coerceIn(0, 59) else second
            val merged = Calendar.getInstance(UTC_TZ).apply {
                timeInMillis = initialMillis
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, s)
            }
            onSelect(merged.timeInMillis)
            onDismiss()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "UTC Time (HH : MM : SS)",
                    style = MaterialTheme.typography.labelLarge,
                    color = IosTokens.placeholder
                )
                LiquidGlassTextButton(
                    onClick = {
                        if (useKeyboardInput) {
                            hour = (hourText.toIntOrNull() ?: hour).coerceIn(0, 23)
                            minute = (minuteText.toIntOrNull() ?: minute).coerceIn(0, 59)
                            second = (secondText.toIntOrNull() ?: second).coerceIn(0, 59)
                        } else {
                            hourText = String.format(Locale.US, "%02d", hour)
                            minuteText = String.format(Locale.US, "%02d", minute)
                            secondText = String.format(Locale.US, "%02d", second)
                        }
                        useKeyboardInput = !useKeyboardInput
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (useKeyboardInput) Icons.Rounded.Schedule else Icons.Rounded.Dialpad,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (useKeyboardInput) "Wheel" else "Type",
                        fontSize = 13.sp
                    )
                }
            }

            if (useKeyboardInput) {
                IosFormCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("HH", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                            IosBorderlessTextField(
                                value = hourText,
                                onValueChange = { raw ->
                                    val f = raw.filter { it.isDigit() }.take(2)
                                    hourText = f
                                },
                                placeholder = "00",
                                textAlign = TextAlign.Center,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IosCardVerticalDivider()
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("MM", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                            IosBorderlessTextField(
                                value = minuteText,
                                onValueChange = { raw ->
                                    val f = raw.filter { it.isDigit() }.take(2)
                                    minuteText = f
                                },
                                placeholder = "00",
                                textAlign = TextAlign.Center,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IosCardVerticalDivider()
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("SS", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                            IosBorderlessTextField(
                                value = secondText,
                                onValueChange = { raw ->
                                    val f = raw.filter { it.isDigit() }.take(2)
                                    secondText = f
                                },
                                placeholder = "00",
                                textAlign = TextAlign.Center,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(60.dp))
            } else {
                IosFormCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Subtle rounded grey selection highlight bar across the center row
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(IosTokens.separator.copy(alpha = 0.50f))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            IosWheelPickerColumn(
                                items = hours,
                                selectedIndex = hour,
                                onIndexSelected = { hour = it },
                                modifier = Modifier.weight(1f),
                                itemHeight = 40.dp,
                                visibleCount = 5
                            )
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                            IosWheelPickerColumn(
                                items = minutesAndSeconds,
                                selectedIndex = minute,
                                onIndexSelected = { minute = it },
                                modifier = Modifier.weight(1f),
                                itemHeight = 40.dp,
                                visibleCount = 5
                            )
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                            IosWheelPickerColumn(
                                items = minutesAndSeconds,
                                selectedIndex = second,
                                onIndexSelected = { second = it },
                                modifier = Modifier.weight(1f),
                                itemHeight = 40.dp,
                                visibleCount = 5
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable cylindrical snapping iOS wheel column (`UIPickerView` style) with 3D perspective
 * scale/alpha falloff and haptic feedback on tick.
 */
@Composable
fun IosWheelPickerColumn(
    items: List<String>,
    selectedIndex: Int,
    onIndexSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 40.dp,
    visibleCount: Int = 5
) {
    val safeSelected = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val halfVisible = visibleCount / 2
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeSelected)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: safeSelected
        }
    }

    var lastHapticIndex by remember { mutableIntStateOf(safeSelected) }
    LaunchedEffect(centerIndex) {
        val clamped = centerIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (clamped != lastHapticIndex) {
            lastHapticIndex = clamped
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onIndexSelected(clamped)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = itemHeight * halfVisible),
        modifier = modifier.height(itemHeight * visibleCount)
    ) {
        items(items.size) { index ->
            val distance = abs(index - centerIndex).toFloat()
            val scale = (1f - distance * 0.10f).coerceIn(0.76f, 1f)
            val alpha = (1f - distance * 0.34f).coerceIn(0.24f, 1f)
            val rotX = ((index - centerIndex) * -18f).coerceIn(-48f, 48f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        scope.launch {
                            listState.animateScrollToItem(index)
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                        rotationX = rotX
                        cameraDistance = 12f * density
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = items[index],
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        fontWeight = if (distance < 0.5f) FontWeight.Medium else FontWeight.Normal,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}
