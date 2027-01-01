@file:Suppress("DEPRECATION")
package com.example.ui.screens


import androidx.compose.foundation.lazy.LazyColumn

import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.ui.components.liquid.LiquidGlassAssistChip as AssistChip
import com.example.ui.components.liquid.LiquidGlassButton as Button
import com.example.ui.components.liquid.LiquidGlassIconButton as IconButton
import com.example.ui.components.liquid.LiquidGlassOutlinedButton as OutlinedButton
import com.example.ui.components.liquid.LiquidGlassSlider as Slider
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.LazyColumn


import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import com.example.util.CallsignHelper
import androidx.compose.material3.*
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.AlertDialog
import java.util.Calendar
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Qso
import com.example.ui.QsoViewModel
import com.example.ui.components.ios.IosAlertDialog
import com.example.ui.components.ios.IosBackButton
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardInlineInputCell
import com.example.ui.components.ios.IosCardInlineValueCell
import com.example.ui.components.ios.IosCardPopupPickerCell
import com.example.ui.components.ios.IosCardTextRow
import com.example.ui.components.ios.IosCardVerticalDivider
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosModalSheet
import com.example.ui.components.ios.IosPopupMenuItem
import com.example.ui.components.ios.IosPopupMenuSection
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.ios.IosUtcDatePickerSheet
import com.example.ui.components.ios.IosUtcTimePickerSheet
import com.example.ui.components.ios.iosInsetGroupedListShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import java.text.SimpleDateFormat
import java.util.*

fun getFlagEmoji(countryName: String): String {
    return getFlagEmojiForCountry(countryName)
}

internal fun buildIosModeMenuSections(): List<IosPopupMenuSection> {
    return listOf(
        IosPopupMenuSection(
            title = "Phone",
            items = listOf("USB", "LSB", "SSB", "AM", "FM", "DSB", "DV", "C4FM", "DSTAR", "DMR")
                .map { IosPopupMenuItem(id = it, title = it) }
        ),
        IosPopupMenuSection(
            title = "CW / Soundcard",
            items = listOf("CW", "RTTY", "PSK31", "PSK63", "PSK110", "CONTESTI", "OLIVIA", "MFSK", "THOR", "THRB")
                .map { IosPopupMenuItem(id = it, title = it) }
        ),
        IosPopupMenuSection(
            title = "Digital (dB)",
            items = listOf("FT8", "FT4", "FT2", "MSK144", "JT65", "JT9", "Q65", "FST4", "JS8", "ARDOP")
                .map { IosPopupMenuItem(id = it, title = it) }
        )
    )
}

@Composable
internal fun IosDateTimePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(IosTokens.fieldFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false
        )
    }
}

fun getBandFromFreq(freqStr: String): String {
    val freq = freqStr.toDoubleOrNull() ?: return ""
    return when (freq) {
        in 135.0..138.0 -> "2200m"
        in 472.0..479.0 -> "630m"
        in 1800.0..2000.0 -> "160m"
        in 3500.0..4000.0 -> "80m"
        in 5250.0..5450.0 -> "60m"
        in 7000.0..7300.0 -> "40m"
        in 10100.0..10150.0 -> "30m"
        in 14000.0..14350.0 -> "20m"
        in 18068.0..18168.0 -> "17m"
        in 21000.0..21450.0 -> "15m"
        in 24890.0..24990.0 -> "12m"
        in 28000.0..29700.0 -> "10m"
        in 40660.0..40700.0 -> "8m"
        in 50000.0..54000.0 -> "6m"
        in 70000.0..70500.0 -> "4m"
        in 144000.0..148000.0 -> "2m"
        in 222000.0..225000.0 -> "1.25m"
        in 420000.0..450000.0 -> "70cm"
        in 902000.0..928000.0 -> "33cm"
        in 1240000.0..1300000.0 -> "23cm"
        in 2300000.0..2450000.0 -> "13cm"
        in 3300000.0..3500000.0 -> "9cm"
        in 5650000.0..5925000.0 -> "5cm"
        in 10000000.0..10500000.0 -> "3cm"
        in 24000000.0..24250000.0 -> "1.2cm"
        in 47000000.0..47200000.0 -> "6mm"
        in 76000000.0..81000000.0 -> "4mm"
        in 122250000.0..123000000.0 -> "2.5mm"
        in 134000000.0..141000000.0 -> "2mm"
        in 241000000.0..250000000.0 -> "1mm"
        in 275000000.0..1000000000.0 -> "submm"
        else -> ""
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun QsoEditForm(
    viewModel: QsoViewModel,
    currentQso: Qso,
    isLookupLoading: Boolean,
    isQrzConnected: Boolean,
    forceShowMore: Boolean = false,
    bottomSpacerHeight: androidx.compose.ui.unit.Dp = 0.dp,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    val isCommentLocked by viewModel.isCommentLocked.collectAsStateWithLifecycle()
    val isTxPowerLocked by viewModel.isTxPowerLocked.collectAsStateWithLifecycle()
    val isRigLocked by viewModel.isRigLocked.collectAsStateWithLifecycle()
    val isAntennaLocked by viewModel.isAntennaLocked.collectAsStateWithLifecycle()
    val isOnline by com.example.util.NetworkMonitor.isOnline.collectAsStateWithLifecycle()
    val allQsos by viewModel.qsos.collectAsStateWithLifecycle()

    val matchingPreviousQsos = remember(currentQso.callsign, allQsos, currentQso.id) {
        CallsignHelper.findMatchingPreviousQsos(currentQso.callsign, allQsos, currentQso.id)
    }
    val myEffectiveGrid = currentQso.myGridSquare.ifBlank { currentProfile?.gridSquare.orEmpty() }
    val pathInfo = remember(myEffectiveGrid, currentQso.gridSquare, currentQso.dxcc, currentQso.cqZone) {
        val exact = com.example.util.GridDistanceHelper.computePathBetweenGrids(myEffectiveGrid, currentQso.gridSquare)
        if (exact != null) {
            exact
        } else {
            val from = com.example.util.GridDistanceHelper.gridToLatLon(myEffectiveGrid)
            val to = com.example.network.DxccCoordinates.getApproximateLatLon(currentQso.dxcc, currentQso.cqZone)
            if (from != null && to != null && currentQso.dxcc.isNotBlank()) {
                com.example.util.GridDistanceHelper.computePath(from, to, isApproximate = true)
            } else null
        }
    }

    var showMore by remember { mutableStateOf(false) }
    var showPreviousQsosDialog by remember { mutableStateOf(false) }
    var selectedPreviousQso by remember { mutableStateOf<Qso?>(null) }

    LaunchedEffect(currentQso.callsign) {
        if (currentQso.callsign.isNotBlank()) {
            delay(500)
            viewModel.lookupCallsign(currentQso.callsign)
        } else {
            viewModel.updateCurrentQso(
                country = "",
                dxcc = "",
                ituZone = "",
                cqZone = "",
                gridSquare = ""
            )
        }
    }

    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    var isCallsignFocused by remember { mutableStateOf(false) }
    var callsignTouched by remember { mutableStateOf(false) }


    val isModeValid = com.example.util.ModeUtils.isValidMode(currentQso.mode)
    val isValidRstSent = com.example.util.ModeUtils.isValidRstForMode(currentQso.rstSent, currentQso.mode)
    val isValidRstRecv = com.example.util.ModeUtils.isValidRstForMode(currentQso.rstReceived, currentQso.mode)

    val isValidCallsignState = remember(currentQso.callsign) {
        isValidCallsign(currentQso.callsign)
    }
    val isBandValid = currentQso.frequency.isNotBlank() && getBandFromFreq(currentQso.frequency).isNotBlank()
    val isDateRangeValid = currentQso.endDate >= currentQso.startDate

    val isValid = isValidCallsignState && isBandValid && isModeValid &&
        isValidRstSent && isValidRstRecv &&
        isValidZone(currentQso.dxcc, 999) &&
        isValidZone(currentQso.ituZone, 90) &&
        isValidZone(currentQso.cqZone, 40) &&
        (currentQso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare)) &&
        isDateRangeValid
    
    val rstOptions = remember(currentQso.mode) {
        com.example.util.ModeUtils.getReportOptionsForMode(currentQso.mode)
    }

    val showQrz = isOnline && isValidCallsignState
    val showPrev = matchingPreviousQsos.isNotEmpty()
    val scrollState = rememberScrollState()
    val isIosDesign = com.example.ui.components.liquid.LocalLiquidGlassEnabled.current
    val isAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true
    val isInvalidFreq = currentQso.frequency.isNotBlank() && getBandFromFreq(currentQso.frequency).isBlank()
    val isGeoLocked = isQrzConnected && isOnline
    val modeSections = remember { buildIosModeMenuSections() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) { focusManager.clearFocus() }
    ) {
        val isNarrowPane = maxWidth < 350.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = if (isIosDesign) 12.dp else 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(if (isIosDesign) 12.dp else 8.dp)
        ) {
            val statusChips: @Composable () -> Unit = {
                if (showQrz || showPrev || pathInfo != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                    ) {
                        if (showQrz) {
                            AssistChip(
                                onClick = { com.example.util.ExternalBrowserHelper.openQrzCallsign(context, currentQso.callsign) },
                                label = { Text("QRZ.com", maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Default.Language,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open in browser",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            )
                        }
                        if (showPrev) {
                            val dupeResult = com.example.util.DuplicateCheckHelper.evaluate(currentQso, matchingPreviousQsos)
                            val isWarning = dupeResult.isWarning
                            AssistChip(
                                onClick = { showPreviousQsosDialog = true },
                                label = { Text(dupeResult.label, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Default.Info,
                                        contentDescription = null,
                                        tint = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (isWarning) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    },
                                    labelColor = if (isWarning) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isWarning) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                )
                            )
                        }
                        if (pathInfo != null) {
                            com.example.ui.components.DistanceBearingChip(pathInfo = pathInfo)
                        }
                    }
                }
            }

            if (isIosDesign) {
                val showCallsignError = callsignTouched && !isCallsignFocused && currentQso.callsign.isNotBlank() && !isValidCallsignState
                // Card 1: Callsign + Frequency
                IosFormCard(hasError = showCallsignError || isInvalidFreq) {
                    IosCardTextRow(minHeight = 56.dp) {
                        IosBorderlessTextField(
                            value = currentQso.callsign,
                            onValueChange = {
                                val f = com.example.util.CallsignHelper.filterCallsign(it, maxLength = 30)
                                if (f != currentQso.callsign) {
                                    viewModel.onCallsignInputChanged(f)
                                }
                            },
                            placeholder = "Callsign",
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showCallsignError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            onFocusChange = { focused ->
                                if (focused) callsignTouched = true
                                isCallsignFocused = focused
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (isLookupLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else if (currentQso.country.isNotBlank()) {
                            val flag = getFlagEmoji(currentQso.country)
                            if (flag.isNotBlank()) {
                                Text(text = flag, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                    IosCardHorizontalDivider()
                    IosCardTextRow(minHeight = 50.dp) {
                        IosBorderlessTextField(
                            value = currentQso.frequency,
                            onValueChange = { newValue ->
                                val filtered = newValue.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1 && filtered.matches(Regex("^\\d{0,9}(\\.\\d{0,3})?$"))) {
                                    val detectedBand = getBandFromFreq(filtered)
                                    viewModel.updateCurrentQso(frequency = filtered, band = detectedBand)
                                }
                            },
                            placeholder = "Frequency",
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.sp,
                                color = if (isInvalidFreq) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "KHz",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            color = IosTokens.placeholder
                        )
                    }
                }
                if (showCallsignError) {
                    Text(
                        text = "Invalid callsign",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
                if (isInvalidFreq) {
                    Text(
                        text = "Please enter a valid Amateur Radio frequency",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }

                statusChips()

                // Card 2: Band | Mode + Signal Reports
                val modeType = com.example.util.ModeUtils.getModeType(currentQso.mode)
                IosFormCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IosCardInlineValueCell(
                            title = "Band",
                            value = currentQso.band,
                            modifier = Modifier.weight(1f)
                        )
                        IosCardVerticalDivider()
                        IosCardPopupPickerCell(
                            title = "Mode",
                            displayValue = currentQso.mode,
                            sections = modeSections,
                            selectedId = currentQso.mode,
                            onSelect = { modeOption ->
                                val oldMode = currentQso.mode
                                val newRstSent = com.example.util.ModeUtils.convertRstForMode(currentQso.rstSent, modeOption, oldMode)
                                val newRstRecv = com.example.util.ModeUtils.convertRstForMode(currentQso.rstReceived, modeOption, oldMode)
                                viewModel.updateCurrentQso(mode = modeOption, rstSent = newRstSent, rstReceived = newRstRecv)
                            },
                            showUpDownChevron = false,
                            alignMenuEnd = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IosCardHorizontalDivider()
                    if (modeType == com.example.util.ModeType.RST) {
                        if (isNarrowPane) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RstInput(
                                    label = "RST Sent",
                                    rstValue = currentQso.rstSent,
                                    onValueChange = { viewModel.updateCurrentQso(rstSent = it) },
                                    mode = currentQso.mode,
                                    isError = currentQso.rstSent.isNotEmpty() && !isValidRstSent,
                                    animationsEnabled = isAnimated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                IosCardHorizontalDivider(startIndent = 0.dp, endIndent = 0.dp)
                                RstInput(
                                    label = "RST Recv",
                                    rstValue = currentQso.rstReceived,
                                    onValueChange = { viewModel.updateCurrentQso(rstReceived = it) },
                                    mode = currentQso.mode,
                                    isError = currentQso.rstReceived.isNotEmpty() && !isValidRstRecv,
                                    animationsEnabled = isAnimated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RstInput(
                                    label = "RST Sent",
                                    rstValue = currentQso.rstSent,
                                    onValueChange = { viewModel.updateCurrentQso(rstSent = it) },
                                    mode = currentQso.mode,
                                    isError = currentQso.rstSent.isNotEmpty() && !isValidRstSent,
                                    animationsEnabled = isAnimated,
                                    modifier = Modifier.weight(1f)
                                )
                                RstInput(
                                    label = "RST Recv",
                                    rstValue = currentQso.rstReceived,
                                    onValueChange = { viewModel.updateCurrentQso(rstReceived = it) },
                                    mode = currentQso.mode,
                                    isError = currentQso.rstReceived.isNotEmpty() && !isValidRstRecv,
                                    animationsEnabled = isAnimated,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        val baseSent = currentQso.rstSent.substringBefore("+")
                        val sentS = if (modeType == com.example.util.ModeType.RS && baseSent.length >= 2 && baseSent[1].isDigit()) {
                            baseSent.substring(1, 2).toIntOrNull() ?: 0
                        } else 0
                        var sentPlus by remember(currentQso.rstSent) {
                            mutableIntStateOf(if (currentQso.rstSent.contains("+")) currentQso.rstSent.substringAfter("+").toIntOrNull() ?: 0 else 0)
                        }

                        val baseRecv = currentQso.rstReceived.substringBefore("+")
                        val recvS = if (modeType == com.example.util.ModeType.RS && baseRecv.length >= 2 && baseRecv[1].isDigit()) {
                            baseRecv.substring(1, 2).toIntOrNull() ?: 0
                        } else 0
                        var recvPlus by remember(currentQso.rstReceived) {
                            mutableIntStateOf(if (currentQso.rstReceived.contains("+")) currentQso.rstReceived.substringAfter("+").toIntOrNull() ?: 0 else 0)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IosCardPopupPickerCell(
                                title = "Sent",
                                displayValue = currentQso.rstSent,
                                options = rstOptions,
                                selectedId = baseSent,
                                onSelect = { option ->
                                    val optS = if (modeType == com.example.util.ModeType.RS && option.length >= 2 && option[1].isDigit()) {
                                        option.substring(1, 2).toIntOrNull() ?: 0
                                    } else 0
                                    val plusStr = if (optS == 9 && sentPlus > 0) "+$sentPlus" else ""
                                    viewModel.updateCurrentQso(rstSent = "$option$plusStr")
                                },
                                isError = currentQso.rstSent.isNotEmpty() && !isValidRstSent,
                                showUpDownChevron = false,
                                alignMenuEnd = false,
                                modifier = Modifier.weight(1f)
                            )
                            IosCardVerticalDivider()
                            IosCardPopupPickerCell(
                                title = "Rcvd",
                                displayValue = currentQso.rstReceived,
                                options = rstOptions,
                                selectedId = baseRecv,
                                onSelect = { option ->
                                    val optS = if (modeType == com.example.util.ModeType.RS && option.length >= 2 && option[1].isDigit()) {
                                        option.substring(1, 2).toIntOrNull() ?: 0
                                    } else 0
                                    val plusStr = if (optS == 9 && recvPlus > 0) "+$recvPlus" else ""
                                    viewModel.updateCurrentQso(rstReceived = "$option$plusStr")
                                },
                                isError = currentQso.rstReceived.isNotEmpty() && !isValidRstRecv,
                                showUpDownChevron = false,
                                alignMenuEnd = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (modeType == com.example.util.ModeType.RS) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = sentS == 9 || recvS == 9,
                                enter = if (isAnimated) androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                                exit = if (isAnimated) androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    IosCardHorizontalDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        if (sentS == 9) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (sentPlus > 0) "Sent Extra: +$sentPlus dB" else "Extra: 0 dB",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = IosTokens.placeholder
                                                )
                                                Slider(
                                                    value = sentPlus.toFloat(),
                                                    onValueChange = {
                                                        sentPlus = kotlin.math.round(it).toInt()
                                                        val plusStr = if (sentPlus > 0) "+$sentPlus" else ""
                                                        viewModel.updateCurrentQso(rstSent = "$baseSent$plusStr")
                                                    },
                                                    valueRange = 0f..50f,
                                                    steps = 9,
                                                    modifier = Modifier.height(24.dp)
                                                )
                                            }
                                        }
                                        if (recvS == 9) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (recvPlus > 0) "Rcvd Extra: +$recvPlus dB" else "Extra: 0 dB",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = IosTokens.placeholder
                                                )
                                                Slider(
                                                    value = recvPlus.toFloat(),
                                                    onValueChange = {
                                                        recvPlus = kotlin.math.round(it).toInt()
                                                        val plusStr = if (recvPlus > 0) "+$recvPlus" else ""
                                                        viewModel.updateCurrentQso(rstReceived = "$baseRecv$plusStr")
                                                    },
                                                    valueRange = 0f..50f,
                                                    steps = 9,
                                                    modifier = Modifier.height(24.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 3: Operator Name + Country | DXCC
                IosFormCard {
                    IosCardTextRow(minHeight = 50.dp) {
                        IosBorderlessTextField(
                            value = currentQso.operatorName,
                            onValueChange = { viewModel.setOperatorNameManually(it) },
                            placeholder = "Operator Name",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IosCardHorizontalDivider()
                    if (isNarrowPane) {
                        com.example.ui.components.CountryPickerField(
                            country = currentQso.country,
                            isLocked = isGeoLocked,
                            onSelectEntity = { entity ->
                                viewModel.updateCurrentQso(
                                    country = entity.country,
                                    dxcc = entity.dxcc,
                                    ituZone = entity.itu,
                                    cqZone = entity.cq
                                )
                            },
                            onClearCountry = {
                                viewModel.updateCurrentQso(country = "", dxcc = "", ituZone = "", cqZone = "")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        IosCardHorizontalDivider()
                        IosCardInlineInputCell(
                            title = "DXCC",
                            value = currentQso.dxcc,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 3) viewModel.updateCurrentQso(dxcc = f) },
                            enabled = !isGeoLocked,
                            isError = currentQso.dxcc.isNotBlank() && !isValidZone(currentQso.dxcc, 999),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.example.ui.components.CountryPickerField(
                                country = currentQso.country,
                                isLocked = isGeoLocked,
                                onSelectEntity = { entity ->
                                    viewModel.updateCurrentQso(
                                        country = entity.country,
                                        dxcc = entity.dxcc,
                                        ituZone = entity.itu,
                                        cqZone = entity.cq
                                    )
                                },
                                onClearCountry = {
                                    viewModel.updateCurrentQso(country = "", dxcc = "", ituZone = "", cqZone = "")
                                },
                                modifier = Modifier.weight(1.35f)
                            )
                            IosCardVerticalDivider()
                            IosCardInlineInputCell(
                                title = "DXCC",
                                value = currentQso.dxcc,
                                onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 3) viewModel.updateCurrentQso(dxcc = f) },
                                enabled = !isGeoLocked,
                                isError = currentQso.dxcc.isNotBlank() && !isValidZone(currentQso.dxcc, 999),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Show More section (Comment above Date & Time + Comment Lock, Date & Time, Zones & Grid, Portable)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showMore || forceShowMore,
                    enter = if (isAnimated) androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                    exit = if (isAnimated) androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Comment Card with Lock/Unlock toggle
                        IosFormCard {
                            IosCardTextRow(minHeight = 50.dp, verticalPadding = 8.dp) {
                                IosBorderlessTextField(
                                    value = currentQso.comment,
                                    onValueChange = { viewModel.updateCurrentQso(comment = it) },
                                    placeholder = "Comment",
                                    singleLine = false,
                                    minLines = 1,
                                    maxLines = 6,
                                    modifier = Modifier.weight(1f)
                                )
                                androidx.compose.material3.IconButton(
                                    onClick = { viewModel.toggleCommentLock() },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCommentLocked) {
                                            androidx.compose.material.icons.Icons.Default.Lock
                                        } else {
                                            androidx.compose.material.icons.Icons.Default.LockOpen
                                        },
                                        contentDescription = if (isCommentLocked) "Unlock comment" else "Lock comment",
                                        tint = if (isCommentLocked) MaterialTheme.colorScheme.primary else IosTokens.placeholder,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Date & Time Card
                        IosFormCard(hasError = !isDateRangeValid) {
                            IosCardTextRow(minHeight = 52.dp) {
                                Text(
                                    text = "Start (UTC)",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                IosDateTimePillButton(
                                    text = dateFormat.format(Date(currentQso.startDate)),
                                    onClick = { showStartDatePicker = true }
                                )
                                IosDateTimePillButton(
                                    text = timeFormat.format(Date(currentQso.startDate)),
                                    onClick = { showStartTimePicker = true }
                                )
                            }
                            IosCardHorizontalDivider()
                            IosCardTextRow(minHeight = 52.dp) {
                                Text(
                                    text = "End (UTC)",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                IosDateTimePillButton(
                                    text = dateFormat.format(Date(currentQso.endDate)),
                                    onClick = { showEndDatePicker = true }
                                )
                                IosDateTimePillButton(
                                    text = timeFormat.format(Date(currentQso.endDate)),
                                    onClick = { showEndTimePicker = true }
                                )
                            }
                        }
                        if (!isDateRangeValid) {
                            Text(
                                text = "End date/time cannot be before start date/time",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 16.dp)
                            )
                        }

                        // Zones & Grid Card
                        IosFormCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IosCardInlineInputCell(
                                    title = "ITU",
                                    value = currentQso.ituZone,
                                    onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) viewModel.updateCurrentQso(ituZone = f) },
                                    enabled = !isGeoLocked,
                                    isError = currentQso.ituZone.isNotBlank() && !isValidZone(currentQso.ituZone, 90),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                IosCardVerticalDivider()
                                IosCardInlineInputCell(
                                    title = "CQ",
                                    value = currentQso.cqZone,
                                    onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) viewModel.updateCurrentQso(cqZone = f) },
                                    enabled = !isGeoLocked,
                                    isError = currentQso.cqZone.isNotBlank() && !isValidZone(currentQso.cqZone, 40),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            IosCardHorizontalDivider()
                            IosCardInlineInputCell(
                                title = "Grid Square",
                                value = currentQso.gridSquare,
                                onValueChange = { viewModel.setGridSquareManually(com.example.util.LocationHelper.filterGridSquare(it)) },
                                placeholder = "",
                                isError = currentQso.gridSquare.isNotBlank() && !com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        com.example.ui.components.PortableSigSection(
                            sig = currentQso.sig,
                            sigInfo = currentQso.sigInfo,
                            mySig = currentQso.mySig,
                            mySigInfo = currentQso.mySigInfo,
                            onSigChange = { sig, sigInfo -> viewModel.updateCurrentQso(sig = sig, sigInfo = sigInfo) },
                            onMySigChange = { mySig, mySigInfo -> viewModel.updateCurrentQso(mySig = mySig, mySigInfo = mySigInfo) }
                        )

                        com.example.ui.components.StationEquipmentSection(
                            txPower = currentQso.txPower,
                            myRig = currentQso.myRig,
                            myAntenna = currentQso.myAntenna,
                            onTxPowerChange = { viewModel.updateCurrentQso(txPower = it) },
                            onMyRigChange = { viewModel.updateCurrentQso(myRig = it) },
                            onMyAntennaChange = { viewModel.updateCurrentQso(myAntenna = it) },
                            txPowerLocked = isTxPowerLocked,
                            rigLocked = isRigLocked,
                            antennaLocked = isAntennaLocked,
                            onToggleTxPowerLock = { viewModel.toggleTxPowerLock() },
                            onToggleRigLock = { viewModel.toggleRigLock() },
                            onToggleAntennaLock = { viewModel.toggleAntennaLock() }
                        )
                    }
                }
            } else {
                val callsignField: @Composable (Modifier) -> Unit = { fieldMod ->
                    Column(modifier = fieldMod) {
                        OutlinedTextField(
                            value = currentQso.callsign,
                            onValueChange = {
                                val f = com.example.util.CallsignHelper.filterCallsign(it, maxLength = 30)
                                if (f != currentQso.callsign) {
                                    viewModel.onCallsignInputChanged(f)
                                }
                            },
                            label = { Text("Callsign", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            isError = callsignTouched && !isCallsignFocused && currentQso.callsign.isNotBlank() && !isValidCallsignState,
                            trailingIcon = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(end = 4.dp)
                                ) {
                                    if (isLookupLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else if (currentQso.country.isNotBlank()) {
                                        val flag = getFlagEmoji(currentQso.country)
                                        if (flag.isNotBlank()) {
                                            Text(
                                                text = flag,
                                                style = MaterialTheme.typography.titleLarge
                                            )
                                        }
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
                                if (state.isFocused) {
                                    callsignTouched = true
                                }
                                isCallsignFocused = state.isFocused
                            }
                        )
                        if (callsignTouched && !isCallsignFocused && currentQso.callsign.isNotBlank() && !isValidCallsign(currentQso.callsign)) {
                            Text("Invalid callsign", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }

                val frequencyField: @Composable (Modifier) -> Unit = { fieldMod ->
                    Column(modifier = fieldMod) {
                        OutlinedTextField(
                            value = currentQso.frequency,
                            onValueChange = { newValue ->
                                val filtered = newValue.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) {
                                    if (filtered.matches(Regex("^\\d{0,9}(\\.\\d{0,3})?$"))) {
                                        val detectedBand = getBandFromFreq(filtered)
                                        viewModel.updateCurrentQso(frequency = filtered, band = detectedBand)
                                    }
                                }
                            },
                            label = { Text("Frequency", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            trailingIcon = { Text("KHz", modifier = Modifier.padding(end = 12.dp)) },
                            isError = isInvalidFreq,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isInvalidFreq) {
                            Text(
                                text = "Please enter a valid Amateur Radio frequency",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                            )
                        }
                    }
                }

                // Callsign, Flag and Frequency
                if (isNarrowPane) {
                    callsignField(Modifier.fillMaxWidth())
                    frequencyField(Modifier.fillMaxWidth())
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        callsignField(Modifier.weight(1f))
                        frequencyField(Modifier.weight(1f))
                    }
                }

                statusChips()

                HorizontalDivider()

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = currentQso.band,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Band", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    var modeDropdownExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = modeDropdownExpanded,
                        onExpandedChange = { modeDropdownExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = currentQso.mode,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mode", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeDropdownExpanded) },
                            singleLine = true,
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                        )

                        ExposedDropdownMenu(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            expanded = modeDropdownExpanded,
                            onDismissRequest = { modeDropdownExpanded = false },
                            modifier = Modifier
                                .exposedDropdownSize(matchAnchorWidth = true)
                                .heightIn(max = (48 * 6).dp)
                        ) {
                            com.example.util.ModeUtils.SUPPORTED_MODES.forEach { modeOption ->
                                DropdownMenuItem(
                                    text = { Text(modeOption) },
                                    onClick = {
                                        val oldMode = currentQso.mode
                                        val newRstSent = com.example.util.ModeUtils.convertRstForMode(currentQso.rstSent, modeOption, oldMode)
                                        val newRstRecv = com.example.util.ModeUtils.convertRstForMode(currentQso.rstReceived, modeOption, oldMode)
                                        viewModel.updateCurrentQso(mode = modeOption, rstSent = newRstSent, rstReceived = newRstRecv)
                                        modeDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // RST
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RstInput(
                        label = "RST Sent",
                        rstValue = currentQso.rstSent,
                        onValueChange = { viewModel.updateCurrentQso(rstSent = it) },
                        mode = currentQso.mode,
                        isError = currentQso.rstSent.isNotEmpty() && !isValidRstSent,
                        animationsEnabled = isAnimated,
                        modifier = Modifier.weight(1f)
                    )
                    RstInput(
                        label = "RST Recv",
                        rstValue = currentQso.rstReceived,
                        onValueChange = { viewModel.updateCurrentQso(rstReceived = it) },
                        mode = currentQso.mode,
                        isError = currentQso.rstReceived.isNotEmpty() && !isValidRstRecv,
                        animationsEnabled = isAnimated,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = currentQso.operatorName,
                    onValueChange = { viewModel.setOperatorNameManually(it) },
                    label = { Text("Operator Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val countryField: @Composable (Modifier) -> Unit = { fieldMod ->
                    com.example.ui.components.CountryPickerField(
                        country = currentQso.country,
                        isLocked = isGeoLocked,
                        onSelectEntity = { entity ->
                            viewModel.updateCurrentQso(
                                country = entity.country,
                                dxcc = entity.dxcc,
                                ituZone = entity.itu,
                                cqZone = entity.cq
                            )
                        },
                        onClearCountry = {
                            viewModel.updateCurrentQso(
                                country = "",
                                dxcc = "",
                                ituZone = "",
                                cqZone = ""
                            )
                        },
                        modifier = fieldMod
                    )
                }
                val dxccField: @Composable (Modifier) -> Unit = { fieldMod ->
                    OutlinedTextField(
                        value = currentQso.dxcc,
                        onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 3) viewModel.updateCurrentQso(dxcc = f) },
                        label = { Text("DXCC", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                        readOnly = isGeoLocked,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = fieldMod,
                        isError = currentQso.dxcc.isNotBlank() && !isValidZone(currentQso.dxcc, 999)
                    )
                }
                if (isNarrowPane) {
                    countryField(Modifier.fillMaxWidth())
                    dxccField(Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        countryField(Modifier.weight(1.5f))
                        dxccField(Modifier.weight(1f))
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showMore || forceShowMore,
                    enter = if (isAnimated) androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                    exit = if (isAnimated) androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider()

                        OutlinedTextField(
                            value = currentQso.comment,
                            onValueChange = { viewModel.updateCurrentQso(comment = it) },
                            label = { Text("Comment") },
                            trailingIcon = {
                                androidx.compose.material3.IconButton(onClick = { viewModel.toggleCommentLock() }) {
                                    Icon(
                                        imageVector = if (isCommentLocked) {
                                            androidx.compose.material.icons.Icons.Default.Lock
                                        } else {
                                            androidx.compose.material.icons.Icons.Default.LockOpen
                                        },
                                        contentDescription = if (isCommentLocked) "Unlock comment" else "Lock comment",
                                        tint = if (isCommentLocked) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 1
                        )

                        // Dates & Times
                        Text("Date & Time", style = MaterialTheme.typography.labelLarge)
                        Text("Start", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedButton(
                                onClick = { showStartDatePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(dateFormat.format(Date(currentQso.startDate)))
                            }

                            OutlinedButton(
                                onClick = { showStartTimePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(timeFormat.format(Date(currentQso.startDate)))
                            }
                        }

                        Text("End", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedButton(
                                onClick = { showEndDatePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(dateFormat.format(Date(currentQso.endDate)))
                            }

                            OutlinedButton(
                                onClick = { showEndTimePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(timeFormat.format(Date(currentQso.endDate)))
                            }
                        }
                        if (!isDateRangeValid) {
                            Text(
                                text = "End date/time cannot be before start date/time",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = currentQso.ituZone,
                                onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) viewModel.updateCurrentQso(ituZone = f) },
                                label = { Text("ITU Zone") },
                                readOnly = isGeoLocked,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                isError = currentQso.ituZone.isNotBlank() && !isValidZone(currentQso.ituZone, 90)
                            )
                            OutlinedTextField(
                                value = currentQso.cqZone,
                                onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) viewModel.updateCurrentQso(cqZone = f) },
                                label = { Text("CQ Zone") },
                                readOnly = isGeoLocked,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                isError = currentQso.cqZone.isNotBlank() && !isValidZone(currentQso.cqZone, 40)
                            )
                        }
                        OutlinedTextField(
                            value = currentQso.gridSquare,
                            onValueChange = { viewModel.setGridSquareManually(com.example.util.LocationHelper.filterGridSquare(it)) },
                            label = { Text("Grid Square") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            isError = currentQso.gridSquare.isNotBlank() && !com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare)
                        )

                        com.example.ui.components.PortableSigSection(
                            sig = currentQso.sig,
                            sigInfo = currentQso.sigInfo,
                            mySig = currentQso.mySig,
                            mySigInfo = currentQso.mySigInfo,
                            onSigChange = { sig, sigInfo -> viewModel.updateCurrentQso(sig = sig, sigInfo = sigInfo) },
                            onMySigChange = { mySig, mySigInfo -> viewModel.updateCurrentQso(mySig = mySig, mySigInfo = mySigInfo) }
                        )

                        com.example.ui.components.StationEquipmentSection(
                            txPower = currentQso.txPower,
                            myRig = currentQso.myRig,
                            myAntenna = currentQso.myAntenna,
                            onTxPowerChange = { viewModel.updateCurrentQso(txPower = it) },
                            onMyRigChange = { viewModel.updateCurrentQso(myRig = it) },
                            onMyAntennaChange = { viewModel.updateCurrentQso(myAntenna = it) },
                            txPowerLocked = isTxPowerLocked,
                            rigLocked = isRigLocked,
                            antennaLocked = isAntennaLocked,
                            onToggleTxPowerLock = { viewModel.toggleTxPowerLock() },
                            onToggleRigLock = { viewModel.toggleRigLock() },
                            onToggleAntennaLock = { viewModel.toggleAntennaLock() }
                        )
                    }
                }
            }
                

        if (!forceShowMore) {
            if (com.example.ui.components.liquid.LocalLiquidGlassEnabled.current) {
                OutlinedButton(
                    onClick = { showMore = !showMore },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .height(40.dp)
                ) {
                    Text(if (showMore) "Show Less" else "Show More")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showMore) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 8.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .clickable { showMore = !showMore }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        Text(
                            if (showMore) "Show Less" else "Show More",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        val actionMinHeight = if (com.example.ui.components.liquid.LocalLiquidGlassEnabled.current) 48.dp else 40.dp
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    viewModel.saveCurrentQso()
                    viewModel.resetCurrentQso()
                    onSave()
                },
                enabled = isValid,
                modifier = Modifier.weight(1f).heightIn(min = actionMinHeight)
            ) {
                Text("Save QSO")
            }

            if (currentQso.id == 0) {
                OutlinedButton(
                    onClick = { viewModel.resetCurrentQso() },
                    modifier = Modifier.weight(1f).heightIn(min = actionMinHeight)
                ) {
                    Text("Empty Fields")
                }
            } else {
                var showDeleteConfirm by remember { mutableStateOf(false) }
                
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).heightIn(min = actionMinHeight)
                ) {
                    Text("Delete QSO")
                }

                if (showDeleteConfirm) {
                    if (isIosDesign) {
                        IosAlertDialog(
                            onDismissRequest = { showDeleteConfirm = false },
                            title = "Delete QSO",
                            message = "Are you sure you want to delete this QSO? This action cannot be undone.",
                            confirmText = "Delete",
                            confirmDestructive = true,
                            onConfirm = {
                                viewModel.deleteQso(currentQso)
                                showDeleteConfirm = false
                                onSave()
                            },
                            dismissText = "Cancel",
                            onDismiss = { showDeleteConfirm = false }
                        )
                    } else {
                        AlertDialog(
                            onDismissRequest = { showDeleteConfirm = false },
                            title = { Text("Delete QSO") }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
                            text = { Text("Are you sure you want to delete this QSO? This action cannot be undone.") },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        viewModel.deleteQso(currentQso)
                                        showDeleteConfirm = false
                                        onSave()
                                    }
                                ) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { showDeleteConfirm = false }
                                ) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
            }
        }
        if (bottomSpacerHeight > 0.dp) {
            Spacer(modifier = Modifier.height(bottomSpacerHeight))
        }
    }
}

    if (showStartDatePicker) {
        if (isIosDesign) {
            IosUtcDatePickerSheet(
                title = "Start Date (UTC)",
                initialMillis = currentQso.startDate,
                onDismiss = { showStartDatePicker = false },
                onSelect = { newMillis ->
                    viewModel.stopAutoUpdate()
                    viewModel.updateCurrentQso(startDate = newMillis)
                }
            )
        } else {
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = currentQso.startDate)
            DatePickerDialog(
                onDismissRequest = { showStartDatePicker = false }, tonalElevation = 0.dp, colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let {
                            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            cal.timeInMillis = currentQso.startDate
                            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                            val minute = cal.get(java.util.Calendar.MINUTE)
                            val second = cal.get(java.util.Calendar.SECOND)

                            val newCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            newCal.timeInMillis = it
                            newCal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                            newCal.set(java.util.Calendar.MINUTE, minute)
                            newCal.set(java.util.Calendar.SECOND, second)

                            viewModel.stopAutoUpdate()
                            viewModel.updateCurrentQso(startDate = newCal.timeInMillis)
                        }
                        showStartDatePicker = false
                    }) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }

    if (showStartTimePicker) {
        if (isIosDesign) {
            IosUtcTimePickerSheet(
                title = "Start Time (UTC)",
                initialMillis = currentQso.startDate,
                onDismiss = { showStartTimePicker = false },
                onSelect = { newMillis ->
                    viewModel.stopAutoUpdate()
                    viewModel.updateCurrentQso(startDate = newMillis)
                }
            )
        } else {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = currentQso.startDate

            var hour by remember { mutableStateOf(cal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')) }
            var minute by remember { mutableStateOf(cal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')) }
            var second by remember { mutableStateOf(cal.get(java.util.Calendar.SECOND).toString().padStart(2, '0')) }

            AlertDialog(
                onDismissRequest = { showStartTimePicker = false }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
                confirmButton = {
                    TextButton(onClick = {
                        cal.set(java.util.Calendar.HOUR_OF_DAY, hour.toIntOrNull()?.coerceIn(0, 23) ?: 0)
                        cal.set(java.util.Calendar.MINUTE, minute.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        cal.set(java.util.Calendar.SECOND, second.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        viewModel.stopAutoUpdate()
                        viewModel.updateCurrentQso(startDate = cal.timeInMillis)
                        showStartTimePicker = false
                    }) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showStartTimePicker = false }) { Text("Cancel") }
                },
                title = { Text("Select Time (UTC)") },
                text = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = hour,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) hour = f },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            label = { Text("HH") }
                        )
                        Text(":")
                        OutlinedTextField(
                            value = minute,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) minute = f },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            label = { Text("MM") }
                        )
                        Text(":")
                        OutlinedTextField(
                            value = second,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) second = f },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            label = { Text("SS") }
                        )
                    }
                }
            )
        }
    }

    if (showEndDatePicker) {
        if (isIosDesign) {
            IosUtcDatePickerSheet(
                title = "End Date (UTC)",
                initialMillis = currentQso.endDate,
                onDismiss = { showEndDatePicker = false },
                onSelect = { newMillis ->
                    viewModel.stopAutoUpdate()
                    viewModel.updateCurrentQso(endDate = newMillis)
                }
            )
        } else {
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = currentQso.endDate)
            DatePickerDialog(
                onDismissRequest = { showEndDatePicker = false }, tonalElevation = 0.dp, colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let {
                            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            cal.timeInMillis = currentQso.endDate
                            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                            val minute = cal.get(java.util.Calendar.MINUTE)
                            val second = cal.get(java.util.Calendar.SECOND)

                            val newCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            newCal.timeInMillis = it
                            newCal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                            newCal.set(java.util.Calendar.MINUTE, minute)
                            newCal.set(java.util.Calendar.SECOND, second)

                            viewModel.stopAutoUpdate()
                            viewModel.updateCurrentQso(endDate = newCal.timeInMillis)
                        }
                        showEndDatePicker = false
                    }) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showEndDatePicker = false }) { Text("Cancel") }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }

    if (showEndTimePicker) {
        if (isIosDesign) {
            IosUtcTimePickerSheet(
                title = "End Time (UTC)",
                initialMillis = currentQso.endDate,
                onDismiss = { showEndTimePicker = false },
                onSelect = { newMillis ->
                    viewModel.stopAutoUpdate()
                    viewModel.updateCurrentQso(endDate = newMillis)
                }
            )
        } else {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = currentQso.endDate

            var hour by remember { mutableStateOf(cal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')) }
            var minute by remember { mutableStateOf(cal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')) }
            var second by remember { mutableStateOf(cal.get(java.util.Calendar.SECOND).toString().padStart(2, '0')) }

            AlertDialog(
                onDismissRequest = { showEndTimePicker = false }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
                confirmButton = {
                    TextButton(onClick = {
                        cal.set(java.util.Calendar.HOUR_OF_DAY, hour.toIntOrNull()?.coerceIn(0, 23) ?: 0)
                        cal.set(java.util.Calendar.MINUTE, minute.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        cal.set(java.util.Calendar.SECOND, second.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        viewModel.stopAutoUpdate()
                        viewModel.updateCurrentQso(endDate = cal.timeInMillis)
                        showEndTimePicker = false
                    }) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showEndTimePicker = false }) { Text("Cancel") }
                },
                title = { Text("Select Time (UTC)") },
                text = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = hour,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) hour = f },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            label = { Text("HH") }
                        )
                        Text(":")
                        OutlinedTextField(
                            value = minute,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) minute = f },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            label = { Text("MM") }
                        )
                        Text(":")
                        OutlinedTextField(
                            value = second,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) second = f },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            label = { Text("SS") }
                        )
                    }
                }
            )
        }
    }

    if (showPreviousQsosDialog && matchingPreviousQsos.isNotEmpty()) {
        val trimmedCall = CallsignHelper.extractBaseCallsign(currentQso.callsign).uppercase()
        PreviousQsosDialog(
            callsign = trimmedCall,
            previousQsos = matchingPreviousQsos,
            dateFormat = dateFormat,
            timeFormat = timeFormat,
            onDismiss = { showPreviousQsosDialog = false },
            onSelectQso = { q ->
                selectedPreviousQso = q
            }
        )
    }

    if (selectedPreviousQso != null) {
        ViewOnlyQsoDetailsDialog(
            qso = selectedPreviousQso!!,
            dateFormat = dateFormat,
            timeFormat = timeFormat,
            onDismiss = { selectedPreviousQso = null }
        )
    }
}
@Composable
fun EmbeddedQsoEditScreen(
    viewModel: QsoViewModel,
    forceShowMore: Boolean = false,
    bottomSpacerHeight: androidx.compose.ui.unit.Dp = 16.dp,
    onSave: () -> Unit
) {
    val currentQso by viewModel.currentQso.collectAsStateWithLifecycle()
    val isLookupLoading by viewModel.isLookupLoading.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val isQrzConnected = settings?.isPremium == true && settings?.qrzUsername?.isNotBlank() == true && settings?.qrzPassword?.isNotBlank() == true
    
    QsoEditForm(
        viewModel = viewModel,
        currentQso = currentQso,
        isLookupLoading = isLookupLoading,
        isQrzConnected = isQrzConnected,
        forceShowMore = forceShowMore,
        bottomSpacerHeight = bottomSpacerHeight,
        onSave = onSave
    )
}

fun isValidCallsign(callsign: String): Boolean {
    return com.example.util.CallsignHelper.isValidCallsign(callsign)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QsoEditScreen(qsoId: Int, 
    viewModel: QsoViewModel,
    onNavigateBack: () -> Unit
) {
    val currentQso by viewModel.currentQso.collectAsStateWithLifecycle()
    val isLookupLoading by viewModel.isLookupLoading.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val isQrzConnected = settings?.isPremium == true && settings?.qrzUsername?.isNotBlank() == true && settings?.qrzPassword?.isNotBlank() == true

    LaunchedEffect(qsoId) {
        if (qsoId != 0 && currentQso.id != qsoId) {
            viewModel.loadQsoByIdIfNeeded(qsoId)
        }
    }

    val isValid = isValidCallsign(currentQso.callsign) && currentQso.frequency.isNotBlank() && getBandFromFreq(currentQso.frequency).isNotBlank() && (currentQso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare)) && currentQso.endDate >= currentQso.startDate

    androidx.activity.compose.BackHandler {
        viewModel.resetCurrentQso()
        onNavigateBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(text = if (currentQso.id == 0) "New QSO" else "Edit QSO", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                navigationIcon = {
                    IosBackButton(onClick = { viewModel.resetCurrentQso(); onNavigateBack() })
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
            Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                QsoEditForm(
                    viewModel = viewModel,
                    currentQso = currentQso,
                    isLookupLoading = isLookupLoading,
                    isQrzConnected = isQrzConnected,
                    bottomSpacerHeight = 0.dp,
                    onSave = onNavigateBack
                )
            }
        }
    }
}


fun isValidRst(rst: String, isCw: Boolean): Boolean {
    val regex = if (isCw) Regex("^([1-5][1-8][1-9]|[1-5]9[1-9](\\+\\d{1,2})?)$") else Regex("^([1-5][1-8]|[1-5]9(\\+\\d{1,2})?)$")
    return regex.matches(rst)
}

fun filterRstInput(input: String, isCw: Boolean): String {
    var filtered = input.filter { c -> c.isDigit() || c == '+' }
    if (filtered.count { c -> c == '+' } > 1) {
        val firstPlus = filtered.indexOf('+')
        filtered = filtered.substring(0, firstPlus + 1) + filtered.substring(firstPlus + 1).replace("+", "")
    }
    if (filtered.contains('+')) {
        val beforePlus = filtered.substringBefore('+')
        val isValidForPlus = if (isCw) {
            beforePlus.length >= 3 && beforePlus[1] == '9'
        } else {
            beforePlus.length >= 2 && beforePlus[1] == '9'
        }
        if (!isValidForPlus) {
            filtered = filtered.replace("+", "")
        }
    }
    val maxLength = if (isCw) 6 else 5
    return filtered.take(maxLength)
}

fun convertRst(rst: String, toCw: Boolean, fromCw: Boolean): String {
    if (toCw == fromCw) return rst
    if (toCw) {
        if (rst.length >= 2) {
            return rst.substring(0, 2) + "9" + rst.substring(2)
        }
    } else {
        if (rst.length >= 3) {
            return rst.substring(0, 2) + rst.substring(3)
        }
    }
    return rst
}

fun isValidZone(zone: String, max: Int): Boolean {
    if (zone.isBlank()) return true
    val value = zone.toIntOrNull()
    return value != null && value in 1..max
}
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun RstInput(
    label: String,
    rstValue: String,
    onValueChange: (String) -> Unit,
    mode: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = true
) {
    val modeType = com.example.util.ModeUtils.getModeType(mode)

    if (modeType == com.example.util.ModeType.RST) {
        var r by remember(rstValue) { mutableStateOf(if (rstValue.isNotEmpty() && rstValue[0].isDigit()) rstValue.substring(0, 1).toIntOrNull() ?: 5 else 5) }
        var s by remember(rstValue) { mutableStateOf(if (rstValue.length >= 2 && rstValue[1].isDigit()) rstValue.substring(1, 2).toIntOrNull() ?: 9 else 9) }
        var t by remember(rstValue) { mutableStateOf(if (rstValue.length >= 3 && rstValue[2].isDigit()) rstValue.substring(2, 3).toIntOrNull() ?: 9 else 9) }
        var plus by remember(rstValue) { 
            mutableStateOf(if (rstValue.contains("+")) rstValue.substringAfter("+").toIntOrNull() ?: 0 else 0) 
        }

        Column(modifier = modifier.padding(4.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Readability: $r", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = r.toFloat(),
                onValueChange = { 
                    r = kotlin.math.round(it).toInt()
                    val plusStr = if (s == 9 && plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..5f,
                steps = 3,
                modifier = Modifier.height(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Strength: $s", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = s.toFloat(),
                onValueChange = { 
                    s = kotlin.math.round(it).toInt()
                    val plusStr = if (s == 9 && plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..9f,
                steps = 7,
                modifier = Modifier.height(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Tone: $t", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = t.toFloat(),
                onValueChange = { 
                    t = kotlin.math.round(it).toInt()
                    val plusStr = if (s == 9 && plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..9f,
                steps = 7,
                modifier = Modifier.height(24.dp)
            )
            
            androidx.compose.animation.AnimatedVisibility(
                visible = (s == 9),
                enter = if (animationsEnabled) androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                exit = if (animationsEnabled) androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None
            ) {
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(if (plus > 0) "Extra: +$plus dB" else "Extra: 0 dB", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = plus.toFloat(),
                        onValueChange = { 
                            plus = kotlin.math.round(it).toInt()
                            val plusStr = if (plus > 0) "+$plus" else ""
                            onValueChange("$r$s$t$plusStr")
                        },
                        valueRange = 0f..50f,
                        steps = 9,
                        modifier = Modifier.height(24.dp)
                    )
                }
            }
        }

    } else {
        val rstOptions = remember(mode) {
            com.example.util.ModeUtils.getReportOptionsForMode(mode)
        }
        
        val baseReport = rstValue.substringBefore("+")
        val s = if (modeType == com.example.util.ModeType.RS && baseReport.length >= 2 && baseReport[1].isDigit()) {
            baseReport.substring(1, 2).toIntOrNull() ?: 0
        } else 0
        var plus by remember(rstValue) {
            mutableStateOf(if (rstValue.contains("+")) rstValue.substringAfter("+").toIntOrNull() ?: 0 else 0)
        }

        var expanded by remember { mutableStateOf(false) }
        Column(modifier = modifier) {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = rstValue,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(label) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    singleLine = true,
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth(),
                    isError = isError
                )
                
                val density = LocalDensity.current
                val scrollState = rememberScrollState()
                LaunchedEffect(expanded) {
                    if (expanded) {
                        val index = rstOptions.indexOf(baseReport)
                        if (index >= 0) {
                            withTimeoutOrNull(200) { snapshotFlow { scrollState.maxValue }.first { it > 0 } }
                            val itemHeightPx = with(density) { 48.dp.roundToPx() }
                            scrollState.scrollTo((index * itemHeightPx).coerceAtMost(scrollState.maxValue))
                        }
                    }
                }
                
                ExposedDropdownMenu(
                    containerColor = MaterialTheme.colorScheme.surface, 
                    tonalElevation = 0.dp,
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    scrollState = scrollState,
                    modifier = Modifier.heightIn(max = (48 * 6).dp)
                ) {
                    rstOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                val optS = if (modeType == com.example.util.ModeType.RS && option.length >= 2 && option[1].isDigit()) {
                                    option.substring(1, 2).toIntOrNull() ?: 0
                                } else 0
                                val plusStr = if (optS == 9 && plus > 0) "+$plus" else ""
                                onValueChange("$option$plusStr")
                                expanded = false
                            }
                        )
                    }
                }
            }

            if (modeType == com.example.util.ModeType.RS) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = (s == 9),
                    enter = if (animationsEnabled) androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                    exit = if (animationsEnabled) androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None
                ) {
                    Column(modifier = Modifier.padding(top = 4.dp)) {
                        Text(if (plus > 0) "Extra: +$plus dB" else "Extra: 0 dB", style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = plus.toFloat(),
                            onValueChange = {
                                plus = kotlin.math.round(it).toInt()
                                val plusStr = if (plus > 0) "+$plus" else ""
                                onValueChange("$baseReport$plusStr")
                            },
                            valueRange = 0f..50f,
                            steps = 9,
                            modifier = Modifier.height(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PreviousQsosDialog(
    callsign: String,
    previousQsos: List<Qso>,
    dateFormat: SimpleDateFormat,
    timeFormat: SimpleDateFormat,
    onDismiss: () -> Unit,
    onSelectQso: (Qso) -> Unit
) {
    val trimmedCall = remember(callsign) { CallsignHelper.extractBaseCallsign(callsign).uppercase() }
    val isIosDesign = com.example.ui.components.liquid.LocalLiquidGlassEnabled.current
    if (isIosDesign) {
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = "Previous QSOs ($trimmedCall)",
            useCloseOrb = true
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 520.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                items(previousQsos.size, key = { previousQsos[it].id }) { index ->
                    val qso = previousQsos[index]
                    val shape = iosInsetGroupedListShape(index, previousQsos.size)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(IosTokens.listRowBackground)
                            .clickable { onSelectQso(qso) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${dateFormat.format(Date(qso.startDate))} ${timeFormat.format(Date(qso.startDate))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val callSuffix = if (qso.callsign.isNotBlank() && qso.callsign.trim().uppercase() != trimmedCall) " (${qso.callsign.trim().uppercase()})" else ""
                                Text(
                                    text = "${qso.band} ${qso.mode}$callSuffix",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = IosTokens.placeholder
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (qso.frequency.isNotBlank()) "${qso.frequency} kHz" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Sent: ${qso.rstSent} | Recv: ${qso.rstReceived}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IosTokens.placeholder
                                )
                            }
                        }
                        if (index < previousQsos.lastIndex) {
                            IosCardHorizontalDivider()
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 560.dp),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Text(
                text = "Previous QSOs with $trimmedCall (${previousQsos.size})",
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 500.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(previousQsos, key = { it.id }) { qso ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectQso(qso) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${dateFormat.format(Date(qso.startDate))} ${timeFormat.format(Date(qso.startDate))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                )
                                val callSuffix = if (qso.callsign.isNotBlank() && qso.callsign.trim().uppercase() != trimmedCall) " (${qso.callsign.trim().uppercase()})" else ""
                                Text(
                                    text = "${qso.band} ${qso.mode}$callSuffix",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (qso.frequency.isNotBlank()) "${qso.frequency} kHz" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                                )
                                Text(
                                    text = "Sent: ${qso.rstSent} | Recv: ${qso.rstReceived}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun ViewOnlyQsoDetailsDialog(
    qso: Qso,
    dateFormat: SimpleDateFormat,
    timeFormat: SimpleDateFormat,
    onDismiss: () -> Unit
) {
    val isIosDesign = com.example.ui.components.liquid.LocalLiquidGlassEnabled.current
    if (isIosDesign) {
        val rows = buildList {
            add("Callsign" to qso.callsign)
            if (qso.operatorName.isNotBlank()) add("Name" to qso.operatorName)
            add("Start (UTC)" to "${dateFormat.format(Date(qso.startDate))} ${timeFormat.format(Date(qso.startDate))}")
            add("End (UTC)" to "${dateFormat.format(Date(qso.endDate))} ${timeFormat.format(Date(qso.endDate))}")
            if (qso.frequency.isNotBlank()) add("Frequency" to "${qso.frequency} kHz")
            if (qso.band.isNotBlank()) add("Band" to qso.band)
            if (qso.mode.isNotBlank()) add("Mode" to qso.mode)
            add("RST Sent" to qso.rstSent)
            add("RST Received" to qso.rstReceived)
            if (qso.country.isNotBlank()) add("Country" to qso.country)
            if (qso.dxcc.isNotBlank()) add("DXCC" to qso.dxcc)
            if (qso.ituZone.isNotBlank()) add("ITU Zone" to qso.ituZone)
            if (qso.cqZone.isNotBlank()) add("CQ Zone" to qso.cqZone)
            if (qso.gridSquare.isNotBlank()) add("Grid Square" to qso.gridSquare)
            com.example.util.GridDistanceHelper.computePathBetweenGrids(qso.myGridSquare, qso.gridSquare)?.let { path ->
                add("Distance & Bearing" to com.example.util.GridDistanceHelper.formatFull(path))
            }
            if (qso.txPower.isNotBlank()) add("TX Power" to "${qso.txPower} W")
            if (qso.myRig.isNotBlank()) add("Rig" to qso.myRig)
            if (qso.myAntenna.isNotBlank()) add("Antenna" to qso.myAntenna)
            if (qso.sigInfo.isNotBlank()) add("Their ${qso.sig.ifBlank { "Portable" }} Ref" to qso.sigInfo)
            if (qso.mySigInfo.isNotBlank()) add("My ${qso.mySig.ifBlank { "Portable" }} Ref" to qso.mySigInfo)
            if (qso.comment.isNotBlank()) add("Comments" to qso.comment)
        }
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = qso.callsign,
            useCloseOrb = true
        ) {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .padding(bottom = 16.dp)
                ) {
                    IosFormCard {
                        rows.forEachIndexed { idx, (label, value) ->
                            IosCardInlineValueCell(title = label, value = value)
                            if (idx < rows.lastIndex) {
                                IosCardHorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 560.dp),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Text(
                text = "QSO Details - ${qso.callsign}",
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        text = {
            androidx.compose.foundation.text.selection.SelectionContainer {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 450.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        DetailItemRow("Callsign", qso.callsign)
                        if (qso.operatorName.isNotBlank()) DetailItemRow("Name", qso.operatorName)
                        DetailItemRow("Start Date & Time", "${dateFormat.format(Date(qso.startDate))} ${timeFormat.format(Date(qso.startDate))} UTC", stacked = true)
                        DetailItemRow("End Date & Time", "${dateFormat.format(Date(qso.endDate))} ${timeFormat.format(Date(qso.endDate))} UTC", stacked = true)
                        if (qso.frequency.isNotBlank()) DetailItemRow("Frequency", "${qso.frequency} kHz")
                        if (qso.band.isNotBlank()) DetailItemRow("Band", qso.band)
                        if (qso.mode.isNotBlank()) DetailItemRow("Mode", qso.mode)
                        DetailItemRow("RST Sent", qso.rstSent)
                        DetailItemRow("RST Received", qso.rstReceived)
                        if (qso.country.isNotBlank()) DetailItemRow("Country", qso.country)
                        if (qso.dxcc.isNotBlank()) DetailItemRow("DXCC", qso.dxcc)
                        if (qso.ituZone.isNotBlank()) DetailItemRow("ITU Zone", qso.ituZone)
                        if (qso.cqZone.isNotBlank()) DetailItemRow("CQ Zone", qso.cqZone)
                        if (qso.gridSquare.isNotBlank()) DetailItemRow("Grid Square", qso.gridSquare)
                        com.example.util.GridDistanceHelper.computePathBetweenGrids(qso.myGridSquare, qso.gridSquare)?.let { path ->
                            DetailItemRow("Distance & Bearing", com.example.util.GridDistanceHelper.formatFull(path), stacked = true)
                        }
                        if (qso.txPower.isNotBlank()) DetailItemRow("TX Power", "${qso.txPower} W")
                        if (qso.myRig.isNotBlank()) DetailItemRow("Rig", qso.myRig)
                        if (qso.myAntenna.isNotBlank()) DetailItemRow("Antenna", qso.myAntenna)
                        if (qso.sigInfo.isNotBlank()) {
                            val label = qso.sig.ifBlank { "Portable" }
                            DetailItemRow("Their $label Ref", qso.sigInfo)
                        }
                        if (qso.mySigInfo.isNotBlank()) {
                            val label = qso.mySig.ifBlank { "Portable" }
                            DetailItemRow("My $label Ref", qso.mySigInfo)
                        }
                        if (qso.comment.isNotBlank()) DetailItemRow("Comments", qso.comment)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun DetailItemRow(label: String, value: String, stacked: Boolean = false) {
    if (stacked) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}


