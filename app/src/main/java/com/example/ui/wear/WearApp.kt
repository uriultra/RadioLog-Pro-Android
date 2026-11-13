package com.example.ui.wear

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.network.DxSpot
import com.example.network.formattedFrequency
import com.example.ui.DxClusterViewModel
import com.example.ui.QsoViewModel
import com.example.ui.screens.getBandFromFreq
import com.example.ui.screens.getFlagEmoji
import com.example.ui.screens.isValidCallsign
import com.example.util.AdifHelper
import com.example.util.CallsignHelper
import com.example.util.LocationHelper
import com.example.util.ModeUtils
import com.example.util.NetworkMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class WearDestination {
    ONBOARDING,
    HOME,
    LOG_QSO,
    QSO_LIST,
    QSO_DETAIL,
    DX_CLUSTER,
    PROFILES,
    SETTINGS
}

private val WEAR_COMMON_BANDS = listOf(
    "160m", "80m", "60m", "40m", "30m", "20m",
    "17m", "15m", "12m", "10m", "6m", "2m", "70cm"
)

private val WEAR_ACCENT_COLORS = listOf(
    0xFF0050D1L to "Blue",
    0xFF00796BL to "Teal",
    0xFF2E7D32L to "Green",
    0xFFE65100L to "Orange",
    0xFFC62828L to "Crimson",
    0xFF6A1B9AL to "Purple"
)

@Composable
fun WearRadioLogApp(
    viewModel: QsoViewModel,
    shapeOverrideState: MutableState<WearScreenShapeOverride> = remember {
        mutableStateOf(WearScreenShapeOverride.AUTO)
    },
    onExitWearPreview: (() -> Unit)? = null
) {
    val configuration = LocalConfiguration.current
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    val allProfiles by viewModel.allLogProfiles.collectAsStateWithLifecycle()
    val qsoList by viewModel.qsos.collectAsStateWithLifecycle()
    val isOnline by NetworkMonitor.isOnline.collectAsStateWithLifecycle()

    val isRound = when (shapeOverrideState.value) {
        WearScreenShapeOverride.ROUND -> true
        WearScreenShapeOverride.SQUARE -> false
        WearScreenShapeOverride.AUTO -> configuration.isScreenRound
    }

    val isSetupIncomplete = settings != null &&
        (settings!!.currentLogProfileId == -1 || !settings!!.hasAcceptedPrivacyPolicy)

    var currentDest by rememberSaveable {
        mutableStateOf(if (isSetupIncomplete) WearDestination.ONBOARDING else WearDestination.HOME)
    }
    var selectedQsoId by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(isSetupIncomplete) {
        if (isSetupIncomplete) {
            currentDest = WearDestination.ONBOARDING
        } else if (currentDest == WearDestination.ONBOARDING) {
            currentDest = WearDestination.HOME
        }
    }

    BackHandler(enabled = currentDest != WearDestination.HOME && currentDest != WearDestination.ONBOARDING) {
        currentDest = when (currentDest) {
            WearDestination.QSO_DETAIL -> WearDestination.QSO_LIST
            else -> WearDestination.HOME
        }
    }

    CompositionLocalProvider(LocalWearIsRound provides isRound) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            when (currentDest) {
                WearDestination.ONBOARDING -> {
                    WearOnboardingScreen(
                        viewModel = viewModel,
                        isOnline = isOnline,
                        onComplete = {
                            currentDest = WearDestination.HOME
                        }
                    )
                }

                WearDestination.HOME -> {
                    WearHomeScreen(
                        currentProfile = currentProfile,
                        qsoList = qsoList,
                        isOnline = isOnline,
                        onLogNewQso = {
                            viewModel.resetCurrentQso()
                            currentDest = WearDestination.LOG_QSO
                        },
                        onOpenQsoList = {
                            currentDest = WearDestination.QSO_LIST
                        },
                        onOpenQsoDetail = { qso ->
                            selectedQsoId = qso.id
                            currentDest = WearDestination.QSO_DETAIL
                        },
                        onOpenDxCluster = {
                            currentDest = WearDestination.DX_CLUSTER
                        },
                        onOpenProfiles = {
                            currentDest = WearDestination.PROFILES
                        },
                        onOpenSettings = {
                            currentDest = WearDestination.SETTINGS
                        }
                    )
                }

                WearDestination.LOG_QSO -> {
                    WearQsoEditScreen(
                        viewModel = viewModel,
                        isOnline = isOnline,
                        onBack = {
                            currentDest = WearDestination.HOME
                        },
                        onSaved = {
                            currentDest = WearDestination.HOME
                        }
                    )
                }

                WearDestination.QSO_LIST -> {
                    WearQsoListScreen(
                        qsoList = qsoList,
                        isOnline = isOnline,
                        onBack = { currentDest = WearDestination.HOME },
                        onAddClick = {
                            viewModel.resetCurrentQso()
                            currentDest = WearDestination.LOG_QSO
                        },
                        onQsoClick = { qso ->
                            selectedQsoId = qso.id
                            currentDest = WearDestination.QSO_DETAIL
                        }
                    )
                }

                WearDestination.QSO_DETAIL -> {
                    val qso = qsoList.firstOrNull { it.id == selectedQsoId }
                    if (qso == null) {
                        LaunchedEffect(Unit) { currentDest = WearDestination.QSO_LIST }
                    } else {
                        WearQsoDetailScreen(
                            qso = qso,
                            isOnline = isOnline,
                            onBack = { currentDest = WearDestination.QSO_LIST },
                            onEdit = {
                                viewModel.setCurrentQso(qso)
                                currentDest = WearDestination.LOG_QSO
                            },
                            onDelete = {
                                viewModel.deleteQso(qso)
                                currentDest = WearDestination.QSO_LIST
                            }
                        )
                    }
                }

                WearDestination.DX_CLUSTER -> {
                    WearDxClusterScreen(
                        qsoViewModel = viewModel,
                        operatorCallsign = currentProfile?.callsign ?: "N0CALL",
                        isOnline = isOnline,
                        onBack = { currentDest = WearDestination.HOME },
                        onOpenSpotInLogger = { spot ->
                            val freqStr = spot.formattedFrequency
                            val band = getBandFromFreq(freqStr)
                            val detectedMode = ModeUtils.detectMode(spot.frequency, spot.info).ifBlank { "SSB" }
                            val rst = ModeUtils.detectRst(detectedMode)
                            val dxCall = spot.dxCall?.trim()?.uppercase(Locale.US) ?: ""
                            val baseCall = CallsignHelper.extractBaseCallsign(dxCall)
                            val prefixInfo = com.example.network.getPrefixData(baseCall)
                            viewModel.setCurrentQso(
                                Qso(
                                    id = 0,
                                    logProfileId = currentProfile?.id ?: 0,
                                    callsign = dxCall,
                                    frequency = freqStr,
                                    band = band,
                                    mode = detectedMode,
                                    rstSent = rst,
                                    rstReceived = rst,
                                    country = spot.dxCountry?.takeIf { it.isNotBlank() } ?: (prefixInfo["country"] ?: ""),
                                    dxcc = prefixInfo["dxcc"] ?: "",
                                    cqZone = prefixInfo["cq"] ?: "",
                                    ituZone = prefixInfo["itu"] ?: "",
                                    comment = spot.info ?: ""
                                )
                            )
                            currentDest = WearDestination.LOG_QSO
                        }
                    )
                }

                WearDestination.PROFILES -> {
                    WearProfilesScreen(
                        viewModel = viewModel,
                        profiles = allProfiles,
                        currentProfileId = settings?.currentLogProfileId ?: -1,
                        isOnline = isOnline,
                        onBack = { currentDest = WearDestination.HOME }
                    )
                }

                WearDestination.SETTINGS -> {
                    WearSettingsScreen(
                        viewModel = viewModel,
                        currentProfile = currentProfile,
                        allProfiles = allProfiles,
                        settings = settings,
                        shapeOverrideState = shapeOverrideState,
                        isOnline = isOnline,
                        onBack = { currentDest = WearDestination.HOME },
                        onExitWearPreview = onExitWearPreview
                    )
                }
            }
        }
    }
}

// ============================================================================
// 1. WEAR ONBOARDING SCREEN
// ============================================================================
@Composable
private fun WearOnboardingScreen(
    viewModel: QsoViewModel,
    isOnline: Boolean,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current

    var logName by rememberSaveable { mutableStateOf("My Log") }
    var callsign by rememberSaveable { mutableStateOf("") }
    var gridSquare by rememberSaveable { mutableStateOf("") }
    var acceptedPolicies by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            scope.launch {
                val loc = LocationHelper.getCurrentLocation(context)
                if (loc != null) {
                    gridSquare = LocationHelper.getGridSquare(loc.latitude, loc.longitude)
                }
            }
        }
    }

    val isCallValid = isValidCallsign(callsign)
    val isGridValid = LocationHelper.isValidGridSquare(gridSquare)
    val canFinish = logName.trim().isNotBlank() && isCallValid && isGridValid && acceptedPolicies

    WearScaffold(
        title = "Welcome",
        isOnline = isOnline,
        listState = listState
    ) {
        item(key = "onboard_subtitle") {
            Text(
                text = "Set up your station log",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .wearCurvedItem(listState, "onboard_subtitle")
            )
        }

        item(key = "onboard_log_name") {
            OutlinedTextField(
                value = logName,
                onValueChange = { if (it.length <= 25) logName = it },
                label = { Text("Log Name", fontSize = 10.sp) },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.92f else 1f)
                    .wearCurvedItem(listState, "onboard_log_name")
            )
        }

        item(key = "onboard_callsign") {
            OutlinedTextField(
                value = callsign,
                onValueChange = { callsign = CallsignHelper.filterCallsign(it, maxLength = 20) },
                label = { Text("Station Callsign", fontSize = 10.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                isError = callsign.isNotBlank() && !isCallValid,
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.92f else 1f)
                    .wearCurvedItem(listState, "onboard_callsign")
            )
        }

        item(key = "onboard_grid") {
            OutlinedTextField(
                value = gridSquare,
                onValueChange = { gridSquare = LocationHelper.filterGridSquare(it) },
                label = { Text("Grid Square (e.g. KM72jb)", fontSize = 10.sp) },
                singleLine = true,
                isError = gridSquare.isNotBlank() && !isGridValid,
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.92f else 1f)
                    .wearCurvedItem(listState, "onboard_grid")
            )
        }

        item(key = "onboard_gps_btn") {
            WearChip(
                label = "Use Watch GPS",
                secondaryLabel = "Auto-detect Grid Square",
                icon = Icons.Default.LocationOn,
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        scope.launch {
                            val loc = LocationHelper.getCurrentLocation(context)
                            if (loc != null) {
                                gridSquare = LocationHelper.getGridSquare(loc.latitude, loc.longitude)
                            }
                        }
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                modifier = Modifier.wearCurvedItem(listState, "onboard_gps_btn")
            )
        }

        item(key = "onboard_policy_toggle") {
            WearChip(
                label = if (acceptedPolicies) "Policies Accepted ✓" else "Accept Terms & Privacy",
                secondaryLabel = "Tap to toggle acceptance",
                icon = Icons.Default.VerifiedUser,
                selected = acceptedPolicies,
                onClick = { acceptedPolicies = !acceptedPolicies },
                modifier = Modifier.wearCurvedItem(listState, "onboard_policy_toggle")
            )
        }

        item(key = "onboard_submit") {
            WearPrimaryButton(
                text = "Start Logging",
                icon = Icons.Default.Check,
                enabled = canFinish,
                onClick = {
                    viewModel.acceptPrivacyPolicy()
                    viewModel.createProfileAndSetCurrent(
                        logName = logName.trim().ifEmpty { "My Log" },
                        callsign = callsign.trim().uppercase(Locale.US),
                        name = "",
                        gridSquare = gridSquare.trim()
                    )
                    com.example.network.PolicyUpdateChecker.markSetupCompleted(context)
                    onComplete()
                },
                modifier = Modifier.wearCurvedItem(listState, "onboard_submit")
            )
        }
    }
}

// ============================================================================
// 2. WEAR HOME SCREEN (ADAPTIVE FOR CIRCULAR & SQUARE WATCHES)
// ============================================================================
@Composable
private fun WearHomeScreen(
    currentProfile: LogProfile?,
    qsoList: List<Qso>,
    isOnline: Boolean,
    onLogNewQso: () -> Unit,
    onOpenQsoList: () -> Unit,
    onOpenQsoDetail: (Qso) -> Unit,
    onOpenDxCluster: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isRound = LocalWearIsRound.current
    val listState = rememberLazyListState()

    WearScaffold(
        title = if (isRound) null else "RadioLog Pro",
        isOnline = isOnline,
        listState = listState
    ) {
        // Station Status Pill
        item(key = "home_station_badge") {
            Surface(
                onClick = onOpenProfiles,
                shape = if (isRound) RoundedCornerShape(20.dp) else RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.9f else 1f)
                    .wearCurvedItem(listState, "home_station_badge")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = currentProfile?.callsign?.ifBlank { "N0CALL" } ?: "N0CALL",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (!currentProfile?.gridSquare.isNullOrBlank()) {
                            Text(
                                text = " • ${currentProfile?.gridSquare}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Text(
                        text = "${currentProfile?.logName ?: "Default Log"} (${qsoList.size} QSO${if (qsoList.size == 1) "" else "s"})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            lineHeight = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Primary CTA: Log New QSO
        item(key = "home_log_cta") {
            WearPrimaryButton(
                text = "Log New QSO",
                icon = Icons.Default.Add,
                onClick = onLogNewQso,
                modifier = Modifier.wearCurvedItem(listState, "home_log_cta")
            )
        }

        // Adaptive Navigation Section:
        // On Square screens (and compact paired rows on Round screens), show a 2x2 quick-action tile grid
        item(key = "home_row_1") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.94f else 1f)
                    .wearCurvedItem(listState, "home_row_1"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearTileButton(
                    title = "QSO Log",
                    subtitle = "${qsoList.size} saved",
                    icon = Icons.AutoMirrored.Filled.List,
                    onClick = onOpenQsoList,
                    modifier = Modifier.weight(1f)
                )
                WearTileButton(
                    title = "DX Cluster",
                    subtitle = "Live spots",
                    icon = Icons.Default.Public,
                    onClick = onOpenDxCluster,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "home_row_2") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.94f else 1f)
                    .wearCurvedItem(listState, "home_row_2"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearTileButton(
                    title = "Switch Log",
                    subtitle = currentProfile?.logName ?: "Profiles",
                    icon = Icons.Default.FolderShared,
                    onClick = onOpenProfiles,
                    modifier = Modifier.weight(1f)
                )
                WearTileButton(
                    title = "Settings",
                    subtitle = "Theme & Info",
                    icon = Icons.Default.Settings,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent QSOs Quick Preview
        if (qsoList.isNotEmpty()) {
            item(key = "home_recent_header") {
                Text(
                    text = "Recent QSOs",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .wearCurvedItem(listState, "home_recent_header")
                )
            }

            items(
                items = qsoList.take(3),
                key = { "recent_${it.id}" }
            ) { qso ->
                WearQsoCompactCard(
                    qso = qso,
                    onClick = { onOpenQsoDetail(qso) },
                    modifier = Modifier.wearCurvedItem(listState, "recent_${qso.id}")
                )
            }
        }
    }
}

// ============================================================================
// 3. WEAR QSO LOGGER / EDITOR SCREEN
// ============================================================================
@Composable
private fun WearQsoEditScreen(
    viewModel: QsoViewModel,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val currentQso by viewModel.currentQso.collectAsStateWithLifecycle()
    val allQsos by viewModel.qsos.collectAsStateWithLifecycle()
    val matchingPreviousQsos = remember(currentQso.callsign, allQsos, currentQso.id) {
        if (currentQso.callsign.isBlank()) emptyList()
        else CallsignHelper.findMatchingPreviousQsos(currentQso.callsign, allQsos, currentQso.id)
    }
    val isLookupLoading by viewModel.isLookupLoading.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current

    var showCallsignPad by rememberSaveable { mutableStateOf(false) }
    var showFreqPad by rememberSaveable { mutableStateOf(false) }
    var showBandPicker by rememberSaveable { mutableStateOf(false) }
    var showModePicker by rememberSaveable { mutableStateOf(false) }
    var showRstSentPicker by rememberSaveable { mutableStateOf(false) }
    var showRstRecvPicker by rememberSaveable { mutableStateOf(false) }
    var showMoreFields by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(currentQso.callsign) {
        if (currentQso.callsign.isNotBlank()) {
            delay(400)
            viewModel.lookupCallsign(currentQso.callsign)
        }
    }

    val isCallValid = isValidCallsign(currentQso.callsign)
    val detectedBand = getBandFromFreq(currentQso.frequency)
    val isFreqValid = currentQso.frequency.isNotBlank() && detectedBand.isNotBlank()
    val isGridValid = currentQso.gridSquare.isBlank() || LocationHelper.isValidGridSquare(currentQso.gridSquare)
    val canSave = isCallValid && isFreqValid && isGridValid

    // Sub-picker modals for Band, Mode, Frequency, Callsign, RST
    if (showBandPicker) {
        WearListPickerScreen(
            title = "Select Band",
            options = WEAR_COMMON_BANDS,
            selectedOption = currentQso.band,
            isOnline = isOnline,
            onSelect = { band ->
                val defaultFreq = AdifHelper.getDefaultFreqForBand(band)
                val newFreq = if (getBandFromFreq(currentQso.frequency).equals(band, ignoreCase = true)) {
                    currentQso.frequency
                } else {
                    defaultFreq
                }
                viewModel.updateCurrentQso(band = band, frequency = newFreq)
                showBandPicker = false
            },
            onBack = { showBandPicker = false }
        )
        return
    }

    if (showModePicker) {
        WearListPickerScreen(
            title = "Select Mode",
            options = ModeUtils.SUPPORTED_MODES,
            selectedOption = currentQso.mode,
            isOnline = isOnline,
            onSelect = { mode ->
                val oldMode = currentQso.mode
                val newSent = ModeUtils.convertRstForMode(currentQso.rstSent, mode, oldMode)
                val newRecv = ModeUtils.convertRstForMode(currentQso.rstReceived, mode, oldMode)
                viewModel.updateCurrentQso(mode = mode, rstSent = newSent, rstReceived = newRecv)
                showModePicker = false
            },
            onBack = { showModePicker = false }
        )
        return
    }

    if (showRstSentPicker) {
        val options = remember(currentQso.mode) { ModeUtils.getReportOptionsForMode(currentQso.mode) }
        WearListPickerScreen(
            title = "RST Sent",
            options = options,
            selectedOption = currentQso.rstSent,
            isOnline = isOnline,
            onSelect = { rst ->
                viewModel.updateCurrentQso(rstSent = rst)
                showRstSentPicker = false
            },
            onBack = { showRstSentPicker = false }
        )
        return
    }

    if (showRstRecvPicker) {
        val options = remember(currentQso.mode) { ModeUtils.getReportOptionsForMode(currentQso.mode) }
        WearListPickerScreen(
            title = "RST Rcvd",
            options = options,
            selectedOption = currentQso.rstReceived,
            isOnline = isOnline,
            onSelect = { rst ->
                viewModel.updateCurrentQso(rstReceived = rst)
                showRstRecvPicker = false
            },
            onBack = { showRstRecvPicker = false }
        )
        return
    }

    if (showFreqPad) {
        WearFrequencyKeypadScreen(
            initialFreq = currentQso.frequency,
            isOnline = isOnline,
            onConfirm = { newFreq ->
                val band = getBandFromFreq(newFreq)
                viewModel.updateCurrentQso(frequency = newFreq, band = band)
                showFreqPad = false
            },
            onBack = { showFreqPad = false }
        )
        return
    }

    if (showCallsignPad) {
        WearCallsignInputScreen(
            initialCallsign = currentQso.callsign,
            isOnline = isOnline,
            onConfirm = { newCall ->
                viewModel.onCallsignInputChanged(newCall)
                showCallsignPad = false
            },
            onBack = { showCallsignPad = false }
        )
        return
    }

    WearScaffold(
        title = if (currentQso.id == 0) "New QSO" else "Edit QSO",
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        // 1. Callsign Card (Tap to open Watch Callsign Input / Keyboard)
        item(key = "edit_callsign") {
            val flag = getFlagEmoji(currentQso.country)
            val subtitle = buildString {
                if (isLookupLoading) {
                    append("Looking up...")
                } else if (currentQso.country.isNotBlank()) {
                    if (flag.isNotBlank()) append("$flag ")
                    append(currentQso.country)
                } else {
                    append("Tap to enter callsign")
                }
                if (matchingPreviousQsos.isNotEmpty()) {
                    append(" • ${matchingPreviousQsos.size} prev")
                }
            }
            WearChip(
                label = currentQso.callsign.ifBlank { "CALLSIGN" },
                secondaryLabel = subtitle,
                icon = Icons.Default.PersonSearch,
                selected = currentQso.callsign.isNotBlank() && isCallValid,
                onClick = { showCallsignPad = true },
                modifier = Modifier.wearCurvedItem(listState, "edit_callsign")
            )
        }

        // 2. Band & Mode Dual Row
        item(key = "edit_band_mode") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.94f else 1f)
                    .wearCurvedItem(listState, "edit_band_mode"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearTileButton(
                    title = currentQso.band.ifBlank { "Band" },
                    subtitle = "Tap Band",
                    icon = Icons.Default.SettingsInputAntenna,
                    onClick = { showBandPicker = true },
                    modifier = Modifier.weight(1f)
                )
                WearTileButton(
                    title = currentQso.mode.ifBlank { "Mode" },
                    subtitle = "Tap Mode",
                    icon = Icons.Default.GraphicEq,
                    onClick = { showModePicker = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Frequency Control with quick -1 / +1 kHz steppers + Keypad tap
        item(key = "edit_freq") {
            Surface(
                shape = if (isRound) RoundedCornerShape(20.dp) else RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                border = BorderStroke(
                    1.dp,
                    if (currentQso.frequency.isNotBlank() && !isFreqValid) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.94f else 1f)
                    .wearCurvedItem(listState, "edit_freq")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // -1 kHz button
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable {
                                val base = currentQso.frequency.toDoubleOrNull()
                                    ?: AdifHelper.getDefaultFreqForBand(currentQso.band.ifBlank { "20m" }).toDoubleOrNull()
                                    ?: 14000.0
                                val next = (base - 1.0).coerceAtLeast(135.0)
                                val formatted = if (next % 1.0 == 0.0) next.toLong().toString() else next.toString()
                                val b = getBandFromFreq(formatted)
                                viewModel.updateCurrentQso(frequency = formatted, band = b)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "-1 kHz", modifier = Modifier.size(16.dp))
                    }

                    // Center clickable frequency display
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showFreqPad = true }
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = if (currentQso.frequency.isNotBlank()) "${currentQso.frequency} kHz" else "Set Freq (kHz)",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (currentQso.frequency.isNotBlank() && !isFreqValid) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (detectedBand.isNotBlank()) "Band: $detectedBand • Tap to type" else "Tap to enter frequency",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // +1 kHz button
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable {
                                val base = currentQso.frequency.toDoubleOrNull()
                                    ?: AdifHelper.getDefaultFreqForBand(currentQso.band.ifBlank { "20m" }).toDoubleOrNull()
                                    ?: 14000.0
                                val next = base + 1.0
                                val formatted = if (next % 1.0 == 0.0) next.toLong().toString() else next.toString()
                                val b = getBandFromFreq(formatted)
                                viewModel.updateCurrentQso(frequency = formatted, band = b)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "+1 kHz", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // 4. RST Sent & RST Recv Row
        item(key = "edit_rst") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.94f else 1f)
                    .wearCurvedItem(listState, "edit_rst"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearTileButton(
                    title = currentQso.rstSent.ifBlank { "59" },
                    subtitle = "RST Sent",
                    icon = Icons.AutoMirrored.Filled.CallMade,
                    onClick = { showRstSentPicker = true },
                    modifier = Modifier.weight(1f)
                )
                WearTileButton(
                    title = currentQso.rstReceived.ifBlank { "59" },
                    subtitle = "RST Rcvd",
                    icon = Icons.AutoMirrored.Filled.CallReceived,
                    onClick = { showRstRecvPicker = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Expandable Extra Details Toggle
        item(key = "edit_more_toggle") {
            WearChip(
                label = if (showMoreFields) "Hide Extra Fields" else "More QSO Fields",
                secondaryLabel = "Name, Grid, Comment",
                icon = if (showMoreFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                onClick = { showMoreFields = !showMoreFields },
                modifier = Modifier.wearCurvedItem(listState, "edit_more_toggle")
            )
        }

        if (showMoreFields) {
            item(key = "edit_op_name") {
                OutlinedTextField(
                    value = currentQso.operatorName,
                    onValueChange = { viewModel.setOperatorNameManually(it) },
                    label = { Text("Op Name", fontSize = 10.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                    modifier = Modifier
                        .fillMaxWidth(if (isRound) 0.92f else 1f)
                        .wearCurvedItem(listState, "edit_op_name")
                )
            }

            item(key = "edit_grid") {
                OutlinedTextField(
                    value = currentQso.gridSquare,
                    onValueChange = { viewModel.setGridSquareManually(LocationHelper.filterGridSquare(it)) },
                    label = { Text("Their Grid Square", fontSize = 10.sp) },
                    singleLine = true,
                    isError = !isGridValid,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                    modifier = Modifier
                        .fillMaxWidth(if (isRound) 0.92f else 1f)
                        .wearCurvedItem(listState, "edit_grid")
                )
            }

            item(key = "edit_comment") {
                OutlinedTextField(
                    value = currentQso.comment,
                    onValueChange = { viewModel.updateCurrentQso(comment = it) },
                    label = { Text("Comment", fontSize = 10.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                    modifier = Modifier
                        .fillMaxWidth(if (isRound) 0.92f else 1f)
                        .wearCurvedItem(listState, "edit_comment")
                )
            }
        }

        // 6. Save & Clear Buttons
        item(key = "edit_save_btn") {
            WearPrimaryButton(
                text = "Save QSO",
                icon = Icons.Default.Check,
                enabled = canSave,
                onClick = {
                    viewModel.saveCurrentQso()
                    viewModel.resetCurrentQso()
                    onSaved()
                },
                modifier = Modifier.wearCurvedItem(listState, "edit_save_btn")
            )
        }

        item(key = "edit_clear_btn") {
            WearChip(
                label = "Reset Fields",
                icon = Icons.Default.Refresh,
                onClick = { viewModel.resetCurrentQso() },
                modifier = Modifier.wearCurvedItem(listState, "edit_clear_btn")
            )
        }
    }
}

// ============================================================================
// WATCH CALLSIGN INPUT & QUICK HAM PAD
// ============================================================================
@Composable
private fun WearCallsignInputScreen(
    initialCallsign: String,
    isOnline: Boolean,
    onConfirm: (String) -> Unit,
    onBack: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf(initialCallsign) }
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current
    val valid = isValidCallsign(text)

    val quickKeys = listOf(
        listOf("1", "2", "3", "4", "5", "6"),
        listOf("7", "8", "9", "0", "/", "P"),
        listOf("A", "B", "C", "D", "E", "F"),
        listOf("G", "H", "I", "J", "K", "L"),
        listOf("M", "N", "O", "Q", "R", "S"),
        listOf("T", "U", "V", "W", "X", "Y", "Z")
    )

    WearScaffold(
        title = "Callsign",
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        item(key = "call_input_field") {
            OutlinedTextField(
                value = text,
                onValueChange = { text = CallsignHelper.filterCallsign(it, maxLength = 25) },
                label = { Text("Keyboard / Voice", fontSize = 10.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        IconButton(onClick = { text = text.dropLast(1) }) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.92f else 1f)
                    .wearCurvedItem(listState, "call_input_field")
            )
        }

        item(key = "call_done_btn") {
            WearPrimaryButton(
                text = if (text.isBlank()) "Clear Callsign" else "Use $text",
                icon = Icons.Default.Check,
                enabled = text.isBlank() || valid,
                onClick = { onConfirm(text.trim().uppercase(Locale.US)) },
                modifier = Modifier.wearCurvedItem(listState, "call_done_btn")
            )
        }

        items(
            items = quickKeys.indices.toList(),
            key = { "key_row_$it" }
        ) { rowIndex ->
            val row = quickKeys[rowIndex]
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.94f else 1f)
                    .wearCurvedItem(listState, "key_row_$rowIndex"),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                row.forEach { ch ->
                    Surface(
                        onClick = {
                            text = CallsignHelper.filterCallsign(text + ch, maxLength = 25)
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = ch,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WATCH NUMERIC FREQUENCY KEYPAD
// ============================================================================
@Composable
private fun WearFrequencyKeypadScreen(
    initialFreq: String,
    isOnline: Boolean,
    onConfirm: (String) -> Unit,
    onBack: () -> Unit
) {
    var freq by rememberSaveable { mutableStateOf(initialFreq) }
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current
    val detectedBand = getBandFromFreq(freq)

    val numRows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "⌫")
    )

    WearScaffold(
        title = "Freq (kHz)",
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        item(key = "freq_display") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.9f else 1f)
                    .wearCurvedItem(listState, "freq_display")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (freq.isBlank()) "0 kHz" else "$freq kHz",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (detectedBand.isNotBlank()) "Band: $detectedBand" else "Enter valid amateur kHz",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (detectedBand.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        items(
            items = numRows.indices.toList(),
            key = { "num_row_$it" }
        ) { idx ->
            val row = numRows[idx]
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.9f else 1f)
                    .wearCurvedItem(listState, "num_row_$idx"),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                row.forEach { key ->
                    Surface(
                        onClick = {
                            when (key) {
                                "⌫" -> if (freq.isNotEmpty()) freq = freq.dropLast(1)
                                "." -> if (!freq.contains(".") && freq.length < 10) {
                                    freq = if (freq.isEmpty()) "0." else "$freq."
                                }
                                else -> if (freq.length < 10) freq += key
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        item(key = "freq_confirm") {
            WearPrimaryButton(
                text = "Apply Frequency",
                icon = Icons.Default.Check,
                enabled = detectedBand.isNotBlank(),
                onClick = { onConfirm(freq) },
                modifier = Modifier.wearCurvedItem(listState, "freq_confirm")
            )
        }
    }
}

// ============================================================================
// GENERIC WEAR WHEEL / LIST PICKER
// ============================================================================
@Composable
private fun WearListPickerScreen(
    title: String,
    options: List<String>,
    selectedOption: String,
    isOnline: Boolean,
    onSelect: (String) -> Unit,
    onBack: () -> Unit
) {
    val initialIdx = remember(options, selectedOption) {
        options.indexOfFirst { it.equals(selectedOption, ignoreCase = true) }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIdx)

    WearScaffold(
        title = title,
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        items(
            items = options,
            key = { "opt_$it" }
        ) { option ->
            val isSelected = option.equals(selectedOption, ignoreCase = true)
            WearChip(
                label = option,
                trailingText = if (isSelected) "✓" else null,
                selected = isSelected,
                onClick = { onSelect(option) },
                modifier = Modifier.wearCurvedItem(listState, "opt_$option")
            )
        }
    }
}

// ============================================================================
// 4. WEAR QSO LIST & DETAIL SCREENS
// ============================================================================
@Composable
private fun WearQsoListScreen(
    qsoList: List<Qso>,
    isOnline: Boolean,
    onBack: () -> Unit,
    onAddClick: () -> Unit,
    onQsoClick: (Qso) -> Unit
) {
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedBandFilter by rememberSaveable { mutableStateOf("All") }

    val filteredQsos = remember(qsoList, searchQuery, selectedBandFilter) {
        qsoList.filter { qso ->
            val matchesBand = selectedBandFilter == "All" || qso.band.equals(selectedBandFilter, ignoreCase = true)
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                qso.callsign.contains(q, ignoreCase = true) ||
                qso.country.contains(q, ignoreCase = true) ||
                qso.mode.contains(q, ignoreCase = true) ||
                qso.gridSquare.contains(q, ignoreCase = true)
            matchesBand && matchesQuery
        }
    }

    val bandsInLog = remember(qsoList) {
        listOf("All") + qsoList.mapNotNull { it.band.takeIf { b -> b.isNotBlank() } }.distinct()
    }

    WearScaffold(
        title = "QSOs (${filteredQsos.size})",
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        item(key = "qso_list_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.92f else 1f)
                    .wearCurvedItem(listState, "qso_list_actions"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearChip(
                    label = "Band: $selectedBandFilter",
                    icon = Icons.Default.FilterList,
                    onClick = {
                        val nextIdx = (bandsInLog.indexOf(selectedBandFilter) + 1) % bandsInLog.size
                        selectedBandFilter = bandsInLog[nextIdx]
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "qso_search_field") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Call / Country", fontSize = 10.sp) },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(14.dp))
                        }
                    }
                },
                textStyle = LocalTextStyle.current.copy(fontSize = 11.sp),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.92f else 1f)
                    .wearCurvedItem(listState, "qso_search_field")
            )
        }

        if (filteredQsos.isEmpty()) {
            item(key = "qso_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .wearCurvedItem(listState, "qso_empty"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (qsoList.isEmpty()) "No QSOs logged yet" else "No matching QSOs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WearPrimaryButton(
                        text = "Log First QSO",
                        icon = Icons.Default.Add,
                        onClick = onAddClick
                    )
                }
            }
        } else {
            items(
                items = filteredQsos,
                key = { "qso_${it.id}" }
            ) { qso ->
                WearQsoCompactCard(
                    qso = qso,
                    onClick = { onQsoClick(qso) },
                    modifier = Modifier.wearCurvedItem(listState, "qso_${qso.id}")
                )
            }
        }
    }
}

@Composable
private fun WearQsoCompactCard(
    qso: Qso,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRound = LocalWearIsRound.current
    val flag = getFlagEmoji(qso.country)
    val utcFmt = remember {
        SimpleDateFormat("MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    Surface(
        onClick = onClick,
        shape = if (isRound) RoundedCornerShape(18.dp) else RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(if (isRound) 0.94f else 1f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = qso.callsign,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (flag.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = flag, fontSize = 12.sp)
                    }
                }
                Text(
                    text = "${qso.frequency} kHz • ${utcFmt.format(Date(qso.startDate))}Z",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${qso.band} ${qso.mode}".trim(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun WearQsoDetailScreen(
    qso: Qso,
    isOnline: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val listState = rememberLazyListState()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val flag = getFlagEmoji(qso.country)
    val dateFmt = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    WearScaffold(
        title = qso.callsign,
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        item(key = "detail_summary") {
            WearChip(
                label = "${qso.band} • ${qso.mode} • ${qso.frequency} kHz",
                secondaryLabel = "RST Sent: ${qso.rstSent}  |  Rcvd: ${qso.rstReceived}",
                icon = Icons.Default.Radio,
                selected = true,
                onClick = {},
                modifier = Modifier.wearCurvedItem(listState, "detail_summary")
            )
        }

        if (qso.country.isNotBlank() || qso.operatorName.isNotBlank()) {
            item(key = "detail_country") {
                WearChip(
                    label = buildString {
                        if (flag.isNotBlank()) append("$flag ")
                        append(qso.country.ifBlank { "Unknown Country" })
                    },
                    secondaryLabel = qso.operatorName.takeIf { it.isNotBlank() }?.let { "Op: $it" },
                    icon = Icons.Default.Public,
                    onClick = {},
                    modifier = Modifier.wearCurvedItem(listState, "detail_country")
                )
            }
        }

        item(key = "detail_time") {
            WearChip(
                label = "UTC Timestamp",
                secondaryLabel = dateFmt.format(Date(qso.startDate)),
                icon = Icons.Default.Schedule,
                onClick = {},
                modifier = Modifier.wearCurvedItem(listState, "detail_time")
            )
        }

        if (qso.gridSquare.isNotBlank() || qso.cqZone.isNotBlank() || qso.ituZone.isNotBlank()) {
            item(key = "detail_grid_zones") {
                WearChip(
                    label = "Grid: ${qso.gridSquare.ifBlank { "N/A" }}",
                    secondaryLabel = "DXCC: ${qso.dxcc.ifBlank { "-" }} • CQ: ${qso.cqZone.ifBlank { "-" }} • ITU: ${qso.ituZone.ifBlank { "-" }}",
                    icon = Icons.Default.Explore,
                    onClick = {},
                    modifier = Modifier.wearCurvedItem(listState, "detail_grid_zones")
                )
            }
        }

        if (qso.comment.isNotBlank()) {
            item(key = "detail_comment") {
                WearChip(
                    label = "Comment",
                    secondaryLabel = qso.comment,
                    icon = Icons.Default.ChatBubbleOutline,
                    onClick = {},
                    modifier = Modifier.wearCurvedItem(listState, "detail_comment")
                )
            }
        }

        item(key = "detail_edit") {
            WearPrimaryButton(
                text = "Edit QSO",
                icon = Icons.Default.Edit,
                onClick = onEdit,
                modifier = Modifier.wearCurvedItem(listState, "detail_edit")
            )
        }

        item(key = "detail_delete") {
            if (!confirmDelete) {
                WearChip(
                    label = "Delete QSO",
                    icon = Icons.Default.Delete,
                    onClick = { confirmDelete = true },
                    modifier = Modifier.wearCurvedItem(listState, "detail_delete")
                )
            } else {
                WearPrimaryButton(
                    text = "Confirm Delete",
                    icon = Icons.Default.DeleteForever,
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    onClick = onDelete,
                    modifier = Modifier.wearCurvedItem(listState, "detail_delete")
                )
            }
        }
    }
}

// ============================================================================
// 5. WEAR LIVE DX CLUSTER SCREEN
// ============================================================================
@Composable
private fun WearDxClusterScreen(
    qsoViewModel: QsoViewModel,
    operatorCallsign: String,
    isOnline: Boolean,
    onBack: () -> Unit,
    onOpenSpotInLogger: (DxSpot) -> Unit,
    dxViewModel: DxClusterViewModel = viewModel()
) {
    val spots by dxViewModel.spots.collectAsStateWithLifecycle()
    val isLoading by dxViewModel.isLoading.collectAsStateWithLifecycle()
    val isConnected by dxViewModel.isConnected.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current

    var selectedBandFilter by rememberSaveable { mutableStateOf("All") }
    var selectedSpot by remember { mutableStateOf<DxSpot?>(null) }
    var quickLoggedCall by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(operatorCallsign) {
        if (operatorCallsign.isNotBlank()) {
            dxViewModel.setOperatorCallsign(operatorCallsign)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            if (NetworkMonitor.isOnline.value) {
                dxViewModel.refreshSpotsEvery5Seconds()
            }
        }
    }

    val filterBands = remember { listOf("All", "20m", "40m", "15m", "10m", "80m", "17m", "12m", "30m", "6m", "2m") }
    val filteredSpots = remember(spots, selectedBandFilter) {
        spots.filter { spot ->
            if (selectedBandFilter == "All") true
            else getBandFromFreq(spot.formattedFrequency).equals(selectedBandFilter, ignoreCase = true)
        }
    }

    // Spot Action Sheet
    if (selectedSpot != null) {
        val spot = selectedSpot!!
        val spotListState = rememberLazyListState()
        val freqStr = spot.formattedFrequency
        val band = getBandFromFreq(freqStr)
        val mode = ModeUtils.detectMode(spot.frequency, spot.info).ifBlank { "SSB" }

        WearScaffold(
            title = spot.dxCall ?: "DX Spot",
            isOnline = isOnline,
            onBack = { selectedSpot = null },
            listState = spotListState
        ) {
            item(key = "spot_info") {
                WearChip(
                    label = "$freqStr kHz ($band • $mode)",
                    secondaryLabel = "de ${spot.deCall ?: "?"} • ${spot.time ?: ""}",
                    icon = Icons.Default.Sensors,
                    selected = true,
                    onClick = {},
                    modifier = Modifier.wearCurvedItem(spotListState, "spot_info")
                )
            }

            if (!spot.info.isNullOrBlank()) {
                item(key = "spot_comment") {
                    WearChip(
                        label = "Spot Note",
                        secondaryLabel = spot.info,
                        icon = Icons.Default.Info,
                        onClick = {},
                        modifier = Modifier.wearCurvedItem(spotListState, "spot_comment")
                    )
                }
            }

            item(key = "spot_quick_log") {
                WearPrimaryButton(
                    text = "Quick Log QSO",
                    icon = Icons.Default.Bolt,
                    onClick = {
                        val rst = ModeUtils.detectRst(mode)
                        val dxCall = spot.dxCall?.trim()?.uppercase(Locale.US) ?: ""
                        qsoViewModel.logDirectQso(
                            Qso(
                                callsign = dxCall,
                                frequency = freqStr,
                                band = band,
                                mode = mode,
                                rstSent = rst,
                                rstReceived = rst,
                                country = spot.dxCountry ?: "",
                                comment = spot.info ?: ""
                            )
                        )
                        quickLoggedCall = dxCall
                        selectedSpot = null
                    },
                    modifier = Modifier.wearCurvedItem(spotListState, "spot_quick_log")
                )
            }

            item(key = "spot_open_editor") {
                WearChip(
                    label = "Open in QSO Editor",
                    secondaryLabel = "Edit RST or comments first",
                    icon = Icons.Default.Edit,
                    onClick = {
                        val target = spot
                        selectedSpot = null
                        onOpenSpotInLogger(target)
                    },
                    modifier = Modifier.wearCurvedItem(spotListState, "spot_open_editor")
                )
            }
        }
        return
    }

    WearScaffold(
        title = "DX Cluster",
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        if (quickLoggedCall != null) {
            item(key = "dx_logged_banner") {
                WearChip(
                    label = "Logged $quickLoggedCall ✓",
                    secondaryLabel = "Tap to dismiss",
                    selected = true,
                    onClick = { quickLoggedCall = null },
                    modifier = Modifier.wearCurvedItem(listState, "dx_logged_banner")
                )
            }
        }

        item(key = "dx_controls") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.94f else 1f)
                    .wearCurvedItem(listState, "dx_controls"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearTileButton(
                    title = "Band: $selectedBandFilter",
                    subtitle = "Tap to cycle",
                    icon = Icons.Default.FilterList,
                    onClick = {
                        val nextIdx = (filterBands.indexOf(selectedBandFilter) + 1) % filterBands.size
                        selectedBandFilter = filterBands[nextIdx]
                    },
                    modifier = Modifier.weight(1f)
                )
                WearTileButton(
                    title = if (isConnected) "Live" else "Reconnect",
                    subtitle = "${filteredSpots.size} spots",
                    icon = Icons.Default.Refresh,
                    onClick = { dxViewModel.refreshSpots() },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (isLoading && filteredSpots.isEmpty()) {
            item(key = "dx_loading") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Loading DX spots...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (filteredSpots.isEmpty()) {
            item(key = "dx_empty") {
                Text(
                    text = if (isOnline) "No spots for $selectedBandFilter" else "Offline - connect to view DX spots",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp)
                )
            }
        } else {
            items(
                items = filteredSpots.take(40),
                key = { spot -> "spot_${spot.id ?: "${spot.dxCall}_${spot.rawFrequency}_${spot.time}"}" }
            ) { spot ->
                val freqStr = spot.formattedFrequency
                val band = getBandFromFreq(freqStr)
                val mode = ModeUtils.detectMode(spot.frequency, spot.info)
                val baseCall = spot.dxCall?.let { CallsignHelper.extractBaseCallsign(it) } ?: ""
                val country = spot.dxCountry?.takeIf { it.isNotBlank() }
                    ?: com.example.network.getPrefixData(baseCall)["country"]
                    ?: ""
                val flag = getFlagEmoji(country)

                WearChip(
                    label = buildString {
                        append(spot.dxCall ?: "UNKNOWN")
                        if (flag.isNotBlank()) append(" $flag")
                    },
                    secondaryLabel = "de ${spot.deCall ?: "?"} • ${spot.time ?: ""}",
                    trailingText = "$freqStr ${mode.ifBlank { band }}",
                    onClick = { selectedSpot = spot },
                    modifier = Modifier.wearCurvedItem(
                        listState,
                        "spot_${spot.id ?: "${spot.dxCall}_${spot.rawFrequency}_${spot.time}"}"
                    )
                )
            }
        }
    }
}

// ============================================================================
// 6. WEAR LOG PROFILES SCREEN
// ============================================================================
@Composable
private fun WearProfilesScreen(
    viewModel: QsoViewModel,
    profiles: List<LogProfile>,
    currentProfileId: Int,
    isOnline: Boolean,
    onBack: () -> Unit
) {
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current
    var showCreateNew by rememberSaveable { mutableStateOf(false) }

    if (showCreateNew) {
        var newName by rememberSaveable { mutableStateOf("") }
        var newCall by rememberSaveable { mutableStateOf("") }
        var newGrid by rememberSaveable { mutableStateOf("") }
        val createListState = rememberLazyListState()
        val isDuplicate = profiles.any { it.logName.trim().equals(newName.trim(), ignoreCase = true) }
        val isValid = newName.trim().isNotBlank() && !isDuplicate &&
            isValidCallsign(newCall) && LocationHelper.isValidGridSquare(newGrid)

        WearScaffold(
            title = "New Log",
            isOnline = isOnline,
            onBack = { showCreateNew = false },
            listState = createListState
        ) {
            item(key = "new_log_name") {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 25) newName = it },
                    label = { Text("Log Name", fontSize = 10.sp) },
                    singleLine = true,
                    isError = isDuplicate,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                    modifier = Modifier
                        .fillMaxWidth(if (isRound) 0.92f else 1f)
                        .wearCurvedItem(createListState, "new_log_name")
                )
            }
            item(key = "new_log_call") {
                OutlinedTextField(
                    value = newCall,
                    onValueChange = { newCall = CallsignHelper.filterCallsign(it, maxLength = 20) },
                    label = { Text("Callsign", fontSize = 10.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                    modifier = Modifier
                        .fillMaxWidth(if (isRound) 0.92f else 1f)
                        .wearCurvedItem(createListState, "new_log_call")
                )
            }
            item(key = "new_log_grid") {
                OutlinedTextField(
                    value = newGrid,
                    onValueChange = { newGrid = LocationHelper.filterGridSquare(it) },
                    label = { Text("Grid Square", fontSize = 10.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                    modifier = Modifier
                        .fillMaxWidth(if (isRound) 0.92f else 1f)
                        .wearCurvedItem(createListState, "new_log_grid")
                )
            }
            item(key = "new_log_save") {
                WearPrimaryButton(
                    text = "Create Log",
                    icon = Icons.Default.Check,
                    enabled = isValid,
                    onClick = {
                        viewModel.createProfileAndSetCurrent(
                            logName = newName.trim(),
                            callsign = newCall.trim().uppercase(Locale.US),
                            name = "",
                            gridSquare = newGrid.trim()
                        )
                        showCreateNew = false
                        onBack()
                    },
                    modifier = Modifier.wearCurvedItem(createListState, "new_log_save")
                )
            }
        }
        return
    }

    WearScaffold(
        title = "Log Profiles",
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        items(
            items = profiles,
            key = { "prof_${it.id}" }
        ) { profile ->
            val isCurrent = profile.id == currentProfileId
            WearChip(
                label = profile.logName,
                secondaryLabel = "${profile.callsign} • ${profile.gridSquare.ifBlank { "No Grid" }}",
                trailingText = if (isCurrent) "Active" else null,
                selected = isCurrent,
                onClick = {
                    if (!isCurrent) {
                        viewModel.switchProfile(profile.id)
                    }
                    onBack()
                },
                modifier = Modifier.wearCurvedItem(listState, "prof_${profile.id}")
            )
        }

        item(key = "prof_create_btn") {
            WearPrimaryButton(
                text = "Create New Log",
                icon = Icons.Default.Add,
                onClick = { showCreateNew = true },
                modifier = Modifier.wearCurvedItem(listState, "prof_create_btn")
            )
        }
    }
}

// ============================================================================
// 7. WEAR SETTINGS & CUSTOMIZATION SCREEN
// ============================================================================
@Composable
private fun WearSettingsScreen(
    viewModel: QsoViewModel,
    currentProfile: LogProfile?,
    allProfiles: List<LogProfile>,
    settings: com.example.data.AppSettings?,
    shapeOverrideState: MutableState<WearScreenShapeOverride>,
    isOnline: Boolean,
    onBack: () -> Unit,
    onExitWearPreview: (() -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val isRound = LocalWearIsRound.current
    val effectiveProfile = currentProfile
        ?: allProfiles.firstOrNull { it.id == settings?.currentLogProfileId }
        ?: allProfiles.firstOrNull()
    var logName by remember(effectiveProfile) { mutableStateOf(effectiveProfile?.logName ?: "My Log") }
    val isDuplicate = effectiveProfile != null && allProfiles.any {
        it.id != effectiveProfile.id && it.logName.trim().equals(logName.trim(), ignoreCase = true)
    }

    WearScaffold(
        title = "Settings",
        isOnline = isOnline,
        onBack = onBack,
        listState = listState
    ) {
        // 1. Personal / Station Info (Log Name editable + Save button right below, Callsign/Grid read-only)
        item(key = "set_log_name") {
            OutlinedTextField(
                value = logName,
                onValueChange = { if (it.length <= 25) logName = it },
                label = { Text("Log Name", fontSize = 10.sp) },
                singleLine = true,
                isError = isDuplicate,
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.92f else 1f)
                    .wearCurvedItem(listState, "set_log_name")
            )
        }

        item(key = "set_save_name") {
            WearPrimaryButton(
                text = "Save",
                icon = Icons.Default.Check,
                enabled = logName.trim().isNotBlank() && !isDuplicate && effectiveProfile != null,
                onClick = {
                    effectiveProfile?.let { prof ->
                        viewModel.updateProfile(prof.copy(logName = logName.trim()))
                    }
                },
                modifier = Modifier.wearCurvedItem(listState, "set_save_name")
            )
        }

        item(key = "set_readonly_station") {
            WearChip(
                label = "Callsign: ${effectiveProfile?.callsign ?: "N0CALL"}",
                secondaryLabel = "Grid Square: ${effectiveProfile?.gridSquare?.ifBlank { "N/A" } ?: "N/A"} (View-only)",
                icon = Icons.Default.Badge,
                onClick = {},
                modifier = Modifier.wearCurvedItem(listState, "set_readonly_station")
            )
        }

        // 2. Theme Mode Switcher
        item(key = "set_theme_mode") {
            val modeLabel = when (settings?.themeMode) {
                1 -> "Light"
                2 -> "Dark"
                else -> "System"
            }
            WearChip(
                label = "Theme: $modeLabel",
                secondaryLabel = "Tap to cycle System / Light / Dark",
                icon = Icons.Default.Palette,
                onClick = {
                    val nextMode = ((settings?.themeMode ?: 0) + 1) % 3
                    viewModel.updateThemeMode(nextMode)
                },
                modifier = Modifier.wearCurvedItem(listState, "set_theme_mode")
            )
        }

        // 3. Accent Color Swatches
        item(key = "set_color_swatches") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isRound) 0.9f else 1f)
                    .padding(vertical = 4.dp)
                    .wearCurvedItem(listState, "set_color_swatches"),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WEAR_ACCENT_COLORS.forEach { (colorHex, _) ->
                    val isSelected = (settings?.primaryColor ?: 0xFF0050D1L) == colorHex
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(colorHex))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { viewModel.updatePrimaryColor(colorHex) }
                    )
                }
            }
        }

        // 4. Save Current Session Toggle
        item(key = "set_save_session") {
            val saveSession = settings?.saveCurrentSession ?: true
            WearChip(
                label = "Save Session",
                secondaryLabel = if (saveSession) "Enabled (Band/Freq/Mode)" else "Disabled",
                trailingText = if (saveSession) "ON" else "OFF",
                selected = saveSession,
                icon = Icons.Default.Save,
                onClick = {
                    settings?.let { s ->
                        viewModel.updateSettings(s.copy(saveCurrentSession = !saveSession))
                    }
                },
                modifier = Modifier.wearCurvedItem(listState, "set_save_session")
            )
        }

        // 5. Watch Screen Shape Selector (Auto / Round / Square)
        item(key = "set_shape_mode") {
            val shapeLabel = when (shapeOverrideState.value) {
                WearScreenShapeOverride.AUTO -> if (isRound) "Auto (Circular)" else "Auto (Square)"
                WearScreenShapeOverride.ROUND -> "Circular (Round)"
                WearScreenShapeOverride.SQUARE -> "Square"
            }
            WearChip(
                label = "Watch Display: $shapeLabel",
                secondaryLabel = "Tap to test Round vs Square layout",
                icon = Icons.Default.Watch,
                onClick = {
                    shapeOverrideState.value = when (shapeOverrideState.value) {
                        WearScreenShapeOverride.AUTO -> WearScreenShapeOverride.ROUND
                        WearScreenShapeOverride.ROUND -> WearScreenShapeOverride.SQUARE
                        WearScreenShapeOverride.SQUARE -> WearScreenShapeOverride.AUTO
                    }
                },
                modifier = Modifier.wearCurvedItem(listState, "set_shape_mode")
            )
        }

        if (onExitWearPreview != null) {
            item(key = "set_exit_preview") {
                WearChip(
                    label = "Return to Phone View",
                    icon = Icons.Default.Smartphone,
                    onClick = onExitWearPreview,
                    modifier = Modifier.wearCurvedItem(listState, "set_exit_preview")
                )
            }
        }

        // 6. About Info
        item(key = "set_about") {
            Text(
                text = "RadioLog Pro Wear OS v${com.example.BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .wearCurvedItem(listState, "set_about")
            )
        }
    }
}
