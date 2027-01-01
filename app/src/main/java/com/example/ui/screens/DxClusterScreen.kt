@file:Suppress("DEPRECATION")
package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import com.example.network.SolarConditions
import com.example.network.SpotSource
import com.example.ui.components.liquid.LiquidGlassAssistChip as AssistChip
import com.example.ui.components.liquid.LiquidGlassButton as Button
import com.example.ui.components.liquid.LiquidGlassChip
import com.example.ui.components.liquid.LiquidGlassFab
import com.example.ui.components.liquid.LiquidGlassIconButton as IconButton
import com.example.ui.components.liquid.LiquidGlassOutlinedButton as OutlinedButton
import com.example.ui.components.liquid.LiquidGlassSegmentedControl
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.network.DxSpot
import com.example.network.formattedFrequency
import com.example.ui.DxClusterViewModel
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
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.ios.IosUtcDatePickerSheet
import com.example.ui.components.ios.IosUtcTimePickerSheet
import com.example.ui.components.ios.iosInsetGroupedListShape
import com.example.ui.components.liquid.LiquidGlassSlider as Slider
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.util.CallsignHelper
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch

import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.filled.ArrowDropDown
import com.example.data.Qso
import com.example.ui.QsoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.activity.compose.BackHandler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DxClusterScreen(
    onNavigateBack: () -> Unit,
    viewModel: DxClusterViewModel = viewModel()
) {
    EmbeddedDxClusterScreen(viewModel = viewModel)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmbeddedDxClusterScreen(
    viewModel: DxClusterViewModel = viewModel(),
    operatorCallsign: String = "",
    animationsEnabled: Boolean = true,
    loggedQsos: List<Qso> = emptyList(),
    myGridSquare: String = "",
    onSpotClick: (DxSpot) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        viewModel.onAppResumed(context)
    }

    DisposableEffect(lifecycleOwner, context, viewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed(context)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopTelnetSession()
        }
    }

    LaunchedEffect(operatorCallsign) {
        if (operatorCallsign.isNotBlank()) {
            viewModel.setOperatorCallsign(operatorCallsign)
        }
    }

    val isOnline by com.example.util.NetworkMonitor.isOnline.collectAsStateWithLifecycle()

    LaunchedEffect(isOnline) {
        if (isOnline) {
            viewModel.refreshSpots()
        }
    }

    val spots by viewModel.spots.collectAsStateWithLifecycle()
    val potaSpots by viewModel.potaSpots.collectAsStateWithLifecycle()
    val selectedSource by viewModel.selectedSource.collectAsStateWithLifecycle()
    val isLoadingPortable by viewModel.isLoadingPortable.collectAsStateWithLifecycle()
    val portableError by viewModel.portableError.collectAsStateWithLifecycle()
    val solarConditions by viewModel.solarConditions.collectAsStateWithLifecycle()
    val isLoadingSolar by viewModel.isLoadingSolar.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isPostingSpot by viewModel.isPostingSpot.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val sotaClusterSpots = remember(spots) {
        com.example.network.PortableSpotsService.extractSotaSpotsFromCluster(spots)
    }
    val activeSourceSpots = when (selectedSource) {
        SpotSource.DX_CLUSTER -> spots
        SpotSource.POTA -> potaSpots
        SpotSource.SOTA -> sotaClusterSpots
    }
    val activeSourceError = when (selectedSource) {
        SpotSource.DX_CLUSTER, SpotSource.SOTA -> error
        SpotSource.POTA -> portableError
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showSolarDialog by remember { mutableStateOf(false) }

    var filterCountry by rememberSaveable { mutableStateOf("All") }
    var filterItu by rememberSaveable { mutableStateOf("All") }
    var filterCq by rememberSaveable { mutableStateOf("All") }
    var filterContinent by rememberSaveable { mutableStateOf("All") }
    var filterBand by rememberSaveable { mutableStateOf("All") }
    var filterMode by rememberSaveable { mutableStateOf("All") }
    var filterNeedStatus by rememberSaveable { mutableStateOf("All") }

    // Precompute worked DXCC entities and band pairs for instant "New DXCC / New Band / Worked" badges
    val workedIndex = remember(loggedQsos) {
        val dxccs = mutableSetOf<String>()
        val dxccBands = mutableSetOf<String>()
        for (q in loggedQsos) {
            val code = q.dxcc.trim().ifBlank {
                com.example.network.getPrefixData(CallsignHelper.extractBaseCallsign(q.callsign))["dxcc"].orEmpty()
            }.trimStart('0')
            if (code.isNotEmpty()) {
                dxccs.add(code)
                val b = q.band.trim().lowercase(Locale.US)
                if (b.isNotEmpty()) dxccBands.add("$code|$b")
            }
        }
        dxccs to dxccBands
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    // Apply filters
    val filteredSpots = remember(activeSourceSpots, workedIndex, filterCountry, filterItu, filterCq, filterContinent, filterBand, filterMode, filterNeedStatus) {
        val filterDxccCode = if (filterCountry != "All") com.example.network.getDxccCodeForEntity(filterCountry) else null
        activeSourceSpots.filter { spot ->
            val baseCall = spot.dxCall?.let { CallsignHelper.extractBaseCallsign(it) } ?: ""
            val prefixInfo = if (baseCall.isNotEmpty()) com.example.network.getPrefixData(baseCall) else emptyMap()

            val spotItu = prefixInfo["itu"] ?: ""
            val spotCq = prefixInfo["cq"] ?: ""
            val spotCountry = spot.dxCountry?.takeIf { it.isNotBlank() } ?: prefixInfo["country"] ?: ""
            val spotDxcc = (prefixInfo["dxcc"] ?: "").trimStart('0')
            val spotBand = getBandFromFreq(spot.formattedFrequency).lowercase(Locale.US)

            val matchNeed = if (filterNeedStatus == "All") true else {
                val isNewDxcc = spotDxcc.isNotEmpty() && spotDxcc !in workedIndex.first
                val isNewBand = spotDxcc.isNotEmpty() && spotBand.isNotEmpty() && "$spotDxcc|$spotBand" !in workedIndex.second
                when (filterNeedStatus) {
                    "New DXCC" -> isNewDxcc
                    "New DXCC or Band" -> isNewDxcc || isNewBand
                    "Hide Worked" -> isNewDxcc || isNewBand || spotDxcc.isEmpty()
                    else -> true
                }
            }

            val matchCountry = if (filterCountry != "All") {
                spotCountry.equals(filterCountry, ignoreCase = true) ||
                    (filterDxccCode != null && prefixInfo["dxcc"] == filterDxccCode)
            } else true

            val matchItu = if (filterItu != "All") {
                spotItu.toIntOrNull() == filterItu.toIntOrNull()
            } else true

            val matchCq = if (filterCq != "All") {
                spotCq.toIntOrNull() == filterCq.toIntOrNull()
            } else true

            val matchContinent = if (filterContinent != "All") {
                val spotContinent = com.example.network.getContinentForEntity(spotCountry, spotCq, spotItu)
                spotContinent.equals(filterContinent, ignoreCase = true)
            } else true
            
            val matchBand = if (filterBand == "All") true else {
                val f = spot.frequency ?: 0.0
                when (filterBand) {
                    "2200m" -> f in 135.0..138.0
                    "630m" -> f in 472.0..479.0
                    "160m" -> f in 1800.0..2000.0
                    "80m" -> f in 3500.0..4000.0
                    "60m" -> f in 5250.0..5450.0
                    "40m" -> f in 7000.0..7300.0
                    "30m" -> f in 10100.0..10150.0
                    "20m" -> f in 14000.0..14350.0
                    "17m" -> f in 18068.0..18168.0
                    "15m" -> f in 21000.0..21450.0
                    "12m" -> f in 24890.0..24990.0
                    "10m" -> f in 28000.0..29700.0
                    "8m" -> f in 40660.0..40700.0
                    "6m" -> f in 50000.0..54000.0
                    "4m" -> f in 70000.0..70500.0
                    "2m" -> f in 144000.0..148000.0
                    "1.25m" -> f in 222000.0..225000.0
                    "70cm" -> f in 420000.0..450000.0
                    "33cm" -> f in 902000.0..928000.0
                    "23cm" -> f in 1240000.0..1300000.0
                    "13cm" -> f in 2300000.0..2450000.0
                    "9cm" -> f in 3300000.0..3500000.0
                    "5cm" -> f in 5650000.0..5925000.0
                    "3cm" -> f in 10000000.0..10500000.0
                    "1.2cm" -> f in 24000000.0..24250000.0
                    "6mm" -> f in 47000000.0..47200000.0
                    "4mm" -> f in 76000000.0..81000000.0
                    "2.5mm" -> f in 122250000.0..123000000.0
                    "2mm" -> f in 134000000.0..141000000.0
                    "1mm" -> f in 241000000.0..250000000.0
                    "submm" -> f in 275000000.0..1000000000.0
                    else -> true
                }
            }
            
            val matchMode = if (filterMode == "All") true else {
                val detected = com.example.util.ModeUtils.detectMode(spot.frequency, spot.info)
                val infoText = spot.info?.lowercase(Locale.ROOT) ?: ""
                when (filterMode) {
                    "SSB" -> detected in listOf("SSB", "USB", "LSB") || infoText.contains("ssb") || infoText.contains("usb") || infoText.contains("lsb") || infoText.contains("phone")
                    "CW" -> detected == "CW" || infoText.contains("cw")
                    "DIGI" -> detected !in listOf("SSB", "USB", "LSB", "CW", "AM", "FM") || listOf("ft8", "ft4", "digi", "rtty", "psk", "js8").any { infoText.contains(it) }
                    else -> infoText.contains(filterMode.lowercase(Locale.ROOT))
                }
            }

            matchCountry && matchItu && matchCq && matchContinent && matchBand && matchMode && matchNeed
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets(0.dp),
        floatingActionButton = {
            Column(
                modifier = Modifier.padding(bottom = 72.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedVisibility(
                    visible = showScrollToTop,
                    enter = if (animationsEnabled) fadeIn() else androidx.compose.animation.EnterTransition.None,
                    exit = if (animationsEnabled) fadeOut() else androidx.compose.animation.ExitTransition.None
                ) {
                    LiquidGlassFab(
                        onClick = {
                            coroutineScope.launch {
                                if (animationsEnabled) listState.animateScrollToItem(0) else listState.scrollToItem(0)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to top")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val isIosDesign = LocalLiquidGlassEnabled.current
            val sourceList = remember { listOf(SpotSource.DX_CLUSTER, SpotSource.POTA, SpotSource.SOTA) }
            val sourceIndex = sourceList.indexOf(selectedSource).coerceAtLeast(0)

            // Source switcher (Cluster / POTA / SOTA)
            if (isIosDesign) {
                LiquidGlassSegmentedControl(
                    options = sourceList.map { it.label },
                    selectedIndex = sourceIndex,
                    onSelected = { idx -> viewModel.selectSource(sourceList[idx]) },
                    animationsEnabled = animationsEnabled,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            } else {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    sourceList.forEachIndexed { idx, src ->
                        SegmentedButton(
                            selected = selectedSource == src,
                            onClick = { viewModel.selectSource(src) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = sourceList.size)
                        ) {
                            Text(src.label, maxLines = 1)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Live Solar / HF Propagation Conditions badge
                val solarText = solarConditions?.summaryBadgeText() ?: "Solar"
                LiquidGlassChip(
                    onClick = {
                        viewModel.refreshSolarConditions(force = solarConditions == null)
                        showSolarDialog = true
                    },
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = "Solar conditions",
                        tint = Color(0xFFF57C00),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = solarText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedSource == SpotSource.POTA) {
                        IconButton(onClick = { viewModel.refreshPortableSpots(SpotSource.POTA) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh spots")
                        }
                    }
                    if (selectedSource == SpotSource.SOTA) {
                        TextButton(
                            onClick = {
                                com.example.util.ExternalBrowserHelper.openUrl(
                                    context,
                                    com.example.network.PortableSpotsService.SOTAWATCH_URL
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("SOTAwatch", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open SOTAwatch in browser",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (selectedSource == SpotSource.DX_CLUSTER) {
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Add Spot")
                        }
                    }
                    IconButton(onClick = { showFilterDialog = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter")
                    }
                }
            }

            if (activeSourceSpots.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (!isOnline || activeSourceError != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiOff,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = activeSourceError ?: "There is a problem with the connection. Please try again later.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { viewModel.refreshSpots() }
                            ) {
                                Text("Retry")
                            }
                        }
                    } else if (isLoading || (selectedSource == SpotSource.POTA && isLoadingPortable) || (selectedSource == SpotSource.DX_CLUSTER && spots.isEmpty())) {
                        CircularProgressIndicator()
                    } else if (selectedSource == SpotSource.SOTA) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Showing SOTA spots spotted on the public DX Cluster. Open SOTAwatch in your browser for the full SOTA feed.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    com.example.util.ExternalBrowserHelper.openUrl(
                                        context,
                                        com.example.network.PortableSpotsService.SOTAWATCH_URL
                                    )
                                }
                            ) {
                                Text("Open SOTAwatch")
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No ${selectedSource.label} spots available right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                if (!isOnline || activeSourceError != null) {
                    if (isIosDesign) {
                        IosFormCard(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "There is a problem with the connection. Please try again later.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "There is a problem with the connection. Please try again later.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 100.dp)
                ) {
                    if (isIosDesign) {
                        itemsIndexed(filteredSpots) { index, spot ->
                            val rowShape = iosInsetGroupedListShape(index, filteredSpots.size)
                            val badge = remember(spot, workedIndex) {
                                computeSpotNeedBadge(spot, workedIndex.first, workedIndex.second)
                            }
                            val spotPath = remember(spot, myGridSquare) {
                                computeSpotPathInfo(spot, myGridSquare)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(rowShape)
                                    .background(IosTokens.listRowBackground)
                            ) {
                                DxSpotItem(
                                    spot = spot,
                                    needBadge = badge,
                                    pathInfo = spotPath,
                                    onClick = { onSpotClick(spot) }
                                )
                                if (index < filteredSpots.lastIndex) {
                                    IosCardHorizontalDivider(startIndent = 16.dp, endIndent = 16.dp)
                                }
                            }
                        }
                    } else {
                        items(filteredSpots) { spot ->
                            val badge = remember(spot, workedIndex) {
                                computeSpotNeedBadge(spot, workedIndex.first, workedIndex.second)
                            }
                            val spotPath = remember(spot, myGridSquare) {
                                computeSpotPathInfo(spot, myGridSquare)
                            }
                            DxSpotItem(
                                spot = spot,
                                needBadge = badge,
                                pathInfo = spotPath,
                                onClick = { onSpotClick(spot) }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSpotDialog(
            initialDeCall = operatorCallsign,
            onDismiss = { showAddDialog = false },
            onPost = { deCall, dxCall, freq, info ->
                viewModel.postSpot(
                    deCall = deCall,
                    dxCall = dxCall,
                    frequency = freq,
                    info = info,
                    onSuccess = {
                        showAddDialog = false
                        coroutineScope.launch {
                            if (animationsEnabled) listState.animateScrollToItem(0) else listState.scrollToItem(0)
                        }
                        android.widget.Toast.makeText(context, "Spot posted successfully!", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    onError = { err ->
                        android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_LONG).show()
                    }
                )
            },
            isLoading = isPostingSpot
        )
    }

    if (showSolarDialog) {
        SolarConditionsDialog(
            conditions = solarConditions,
            isLoading = isLoadingSolar,
            onRefresh = { viewModel.refreshSolarConditions(force = true) },
            onDismiss = { showSolarDialog = false }
        )
    }

    if (showFilterDialog) {
        FilterDialog(
            currentCountry = filterCountry,
            currentItu = filterItu,
            currentCq = filterCq,
            currentContinent = filterContinent,
            currentBand = filterBand,
            currentMode = filterMode,
            currentNeedStatus = filterNeedStatus,
            onDismiss = { showFilterDialog = false },
            onApply = { p, i, c, cont, b, m, need ->
                filterCountry = p
                filterItu = i
                filterCq = c
                filterContinent = cont
                filterBand = b
                filterMode = m
                filterNeedStatus = need
                showFilterDialog = false
            }
        )
    }
}

enum class SpotNeedBadge(val label: String) {
    NEW_DXCC("NEW DXCC"),
    NEW_BAND("NEW BAND"),
    WORKED("WORKED")
}

internal fun computeSpotNeedBadge(
    spot: DxSpot,
    workedDxccs: Set<String>,
    workedDxccBands: Set<String>
): SpotNeedBadge? {
    val baseCall = spot.dxCall?.let { CallsignHelper.extractBaseCallsign(it) } ?: return null
    val dxcc = com.example.network.getPrefixData(baseCall)["dxcc"]?.trimStart('0').orEmpty()
    if (dxcc.isEmpty()) return null
    if (dxcc !in workedDxccs) return SpotNeedBadge.NEW_DXCC
    val band = getBandFromFreq(spot.formattedFrequency).lowercase(Locale.US)
    if (band.isNotEmpty() && "$dxcc|$band" !in workedDxccBands) return SpotNeedBadge.NEW_BAND
    return SpotNeedBadge.WORKED
}

internal fun computeSpotPathInfo(spot: DxSpot, myGridSquare: String): com.example.util.PathInfo? {
    val from = com.example.util.GridDistanceHelper.gridToLatLon(myGridSquare) ?: return null
    val exactGrid = spot.gridSquare?.takeIf { it.isNotBlank() }?.let { com.example.util.GridDistanceHelper.gridToLatLon(it) }
    if (exactGrid != null) {
        return com.example.util.GridDistanceHelper.computePath(from, exactGrid, isApproximate = false)
    }
    if (spot.dxLatitude != null && spot.dxLongitude != null) {
        return com.example.util.GridDistanceHelper.computePath(
            from,
            com.example.util.LatLon(spot.dxLatitude, spot.dxLongitude),
            isApproximate = false
        )
    }
    val baseCall = spot.dxCall?.let { CallsignHelper.extractBaseCallsign(it) } ?: return null
    val prefix = com.example.network.getPrefixData(baseCall)
    val approx = com.example.network.DxccCoordinates.getApproximateLatLon(prefix["dxcc"], prefix["cq"]) ?: return null
    return com.example.util.GridDistanceHelper.computePath(from, approx, isApproximate = true)
}

@Composable
fun SolarConditionsDialog(
    conditions: SolarConditions?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val bodyContent: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading && conditions == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (conditions == null) {
                Text(
                    text = "Solar propagation data is currently unavailable. Check your internet connection and tap Refresh.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SolarMetricBox("SFI", conditions.solarFlux?.toString() ?: "—", Modifier.weight(1f))
                    SolarMetricBox("A-Index", conditions.aIndex?.toString() ?: "—", Modifier.weight(1f))
                    SolarMetricBox("K-Index", conditions.kIndex?.toString() ?: "—", Modifier.weight(1f))
                    SolarMetricBox("SSN", conditions.sunspots?.toString() ?: "—", Modifier.weight(1f))
                }
                val metaParts = buildList {
                    conditions.xray?.let { add("X-Ray: $it") }
                    conditions.geomagField?.let { add("Geomag: $it") }
                    conditions.signalNoise?.let { add("Noise: $it") }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (conditions.bandConditions.isNotEmpty()) {
                    Text(
                        text = "HF Band Conditions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    conditions.bandConditions.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.bandRange,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1.1f)
                            )
                            SolarConditionPill("Day: ${row.dayCondition}", row.dayCondition, Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(6.dp))
                            SolarConditionPill("Night: ${row.nightCondition}", row.nightCondition, Modifier.weight(1f))
                        }
                    }
                }
                Text(
                    text = listOfNotNull(
                        "Source: ${conditions.sourceName}",
                        conditions.updatedUtc?.let { "Updated $it" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (LocalLiquidGlassEnabled.current) {
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = "Solar & Propagation",
            leadingActionLabel = "Close",
            trailingActionLabel = "Refresh",
            trailingEnabled = !isLoading,
            onTrailingAction = onRefresh,
            content = bodyContent
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = { Text("Solar & Propagation", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 460.dp)) {
                    bodyContent()
                }
            },
            confirmButton = {
                Button(onClick = onDismiss) { Text("Close") }
            },
            dismissButton = {
                TextButton(onClick = onRefresh, enabled = !isLoading) { Text("Refresh") }
            }
        )
    }
}

@Composable
private fun SolarMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SolarConditionPill(text: String, condition: String, modifier: Modifier = Modifier) {
    val bg = when (condition.trim().lowercase(Locale.US)) {
        "good" -> Color(0xFF2E7D32).copy(alpha = 0.16f)
        "fair" -> Color(0xFFF57C00).copy(alpha = 0.18f)
        "poor" -> Color(0xFFC62828).copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when (condition.trim().lowercase(Locale.US)) {
        "good" -> Color(0xFF2E7D32)
        "fair" -> Color(0xFFE65100)
        "poor" -> Color(0xFFC62828)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun FilterDialog(
    currentCountry: String,
    currentItu: String,
    currentCq: String,
    currentContinent: String,
    currentBand: String,
    currentMode: String,
    currentNeedStatus: String = "All",
    onDismiss: () -> Unit,
    onApply: (String, String, String, String, String, String, String) -> Unit
) {
    var country by remember { mutableStateOf(currentCountry) }
    var itu by remember { mutableStateOf(currentItu) }
    var cq by remember { mutableStateOf(currentCq) }
    var continent by remember { mutableStateOf(currentContinent) }
    var band by remember { mutableStateOf(currentBand) }
    var mode by remember { mutableStateOf(currentMode) }
    var needStatus by remember { mutableStateOf(currentNeedStatus) }

    val ituOptions = listOf("All") + (1..90).map { it.toString() }
    val cqOptions = listOf("All") + (1..40).map { it.toString() }
    val continentOptions = listOf("All", "Africa", "Antarctica", "Asia", "Europe", "North America", "Oceania", "South America")
    val bandOptions = listOf("All", "2200m", "630m", "160m", "80m", "60m", "40m", "30m", "20m", "17m", "15m", "12m", "10m", "8m", "6m", "4m", "2m", "1.25m", "70cm", "33cm", "23cm", "13cm", "9cm", "5cm", "3cm", "1.2cm", "6mm", "4mm", "2.5mm", "2mm", "1mm", "submm")
    val modeOptions = listOf("All", "SSB", "CW", "DIGI")
    val needOptions = listOf("All", "New DXCC", "New DXCC or Band", "Hide Worked")
    val countryOptions = remember {
        listOf("All") + com.example.network.getAllDxccEntityNames()
    }
    val hasActiveFilters = country != "All" || itu != "All" || cq != "All" || continent != "All" || band != "All" || mode != "All" || needStatus != "All"

    if (LocalLiquidGlassEnabled.current) {
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = "Filter DX Cluster",
            leadingActionLabel = "Cancel",
            trailingActionLabel = "Apply",
            onTrailingAction = { onApply(country, itu, cq, continent, band, mode, needStatus) },
            dismissOnTrailingAction = true
        ) {
            val dismissSheetWithAction = com.example.ui.components.ios.LocalIosSheetDismiss.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IosFormCard {
                    IosCardPopupPickerCell(
                        title = "Worked Status",
                        displayValue = needStatus,
                        options = needOptions,
                        selectedId = needStatus,
                        onSelect = { needStatus = it },
                        showUpDownChevron = true
                    )
                    IosCardHorizontalDivider()
                    IosCardPopupPickerCell(
                        title = "Country",
                        displayValue = country,
                        options = countryOptions,
                        selectedId = country,
                        onSelect = { country = it },
                        showUpDownChevron = true
                    )
                    IosCardHorizontalDivider()
                    IosCardPopupPickerCell(
                        title = "ITU Zone",
                        displayValue = itu,
                        options = ituOptions,
                        selectedId = itu,
                        onSelect = { itu = it },
                        showUpDownChevron = true
                    )
                    IosCardHorizontalDivider()
                    IosCardPopupPickerCell(
                        title = "CQ Zone",
                        displayValue = cq,
                        options = cqOptions,
                        selectedId = cq,
                        onSelect = { cq = it },
                        showUpDownChevron = true
                    )
                    IosCardHorizontalDivider()
                    IosCardPopupPickerCell(
                        title = "Continent",
                        displayValue = continent,
                        options = continentOptions,
                        selectedId = continent,
                        onSelect = { continent = it },
                        showUpDownChevron = true
                    )
                    IosCardHorizontalDivider()
                    IosCardPopupPickerCell(
                        title = "Band",
                        displayValue = band,
                        options = bandOptions,
                        selectedId = band,
                        onSelect = { band = it },
                        showUpDownChevron = true
                    )
                    IosCardHorizontalDivider()
                    IosCardPopupPickerCell(
                        title = "Mode",
                        displayValue = mode,
                        options = modeOptions,
                        selectedId = mode,
                        onSelect = { mode = it },
                        showUpDownChevron = true
                    )
                }

                if (hasActiveFilters) {
                    IosFormCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val clearAction = { onApply("All", "All", "All", "All", "All", "All", "All") }
                                    if (dismissSheetWithAction != null) {
                                        dismissSheetWithAction(clearAction)
                                    } else {
                                        clearAction()
                                    }
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Clear Filters",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = IosTokens.destructive,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = { Text("Filter DX Cluster") }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { DropdownSelector("Worked Status", needStatus, needOptions) { needStatus = it } }
                item { DropdownSelector("Country", country, countryOptions) { country = it } }
                item { DropdownSelector("ITU Zone", itu, ituOptions) { itu = it } }
                item { DropdownSelector("CQ Zone", cq, cqOptions) { cq = it } }
                item { DropdownSelector("Continent", continent, continentOptions) { continent = it } }
                item { DropdownSelector("Band", band, bandOptions) { band = it } }
                item { DropdownSelector("Mode", mode, modeOptions) { mode = it } }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasActiveFilters) {
                    TextButton(onClick = { onApply("All", "All", "All", "All", "All", "All", "All") }) {
                        Text("Clear Filters")
                    }
                }
                Button(onClick = { onApply(country, itu, cq, continent, band, mode, needStatus) }) {
                    Text("Apply")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownSelector(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, true)
        )
        ExposedDropdownMenu(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 240.dp)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

fun formatSpotDisplayTime(time: String?): String {
    if (time.isNullOrBlank()) return ""
    val trimmed = time.trim()
    if (Regex("""^\d{2}:\d{2}:\d{2}\s+UTC$""", RegexOption.IGNORE_CASE).matches(trimmed)) {
        return trimmed.uppercase()
    }
    val digits = trimmed.filter { it.isDigit() }
    return if (digits.length >= 14) {
        val hh = digits.substring(8, 10)
        val mm = digits.substring(10, 12)
        val ss = digits.substring(12, 14)
        "$hh:$mm:$ss UTC"
    } else if (digits.length >= 6) {
        "${digits.substring(0, 2)}:${digits.substring(2, 4)}:${digits.substring(4, 6)} UTC"
    } else if (digits.length >= 4) {
        "${digits.substring(0, 2)}:${digits.substring(2, 4)}:00 UTC"
    } else {
        trimmed
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DxSpotItem(
    spot: DxSpot,
    needBadge: SpotNeedBadge? = null,
    pathInfo: com.example.util.PathInfo? = null,
    onClick: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val cleanDxCall = spot.dxCall?.removeSuffix("-@") ?: "Unknown"
                val cleanDeCall = spot.deCall?.removeSuffix("-@") ?: "Unknown"
                Text(
                    text = "$cleanDxCall by $cleanDeCall",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = spot.formattedFrequency,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (needBadge != null || !spot.sigInfo.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (needBadge != null) {
                        val (badgeBg, badgeFg) = when (needBadge) {
                            SpotNeedBadge.NEW_DXCC -> Color(0xFF2E7D32).copy(alpha = 0.16f) to Color(0xFF2E7D32)
                            SpotNeedBadge.NEW_BAND -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) to MaterialTheme.colorScheme.primary
                            SpotNeedBadge.WORKED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(shape = CircleShape, color = badgeBg) {
                            Text(
                                text = needBadge.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (!spot.sigInfo.isNullOrBlank()) {
                        val prog = spot.sig?.takeIf { it.isNotBlank() } ?: "POTA"
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = "$prog ${spot.sigInfo}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            if (!spot.info.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = spot.info,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val locParts = buildList {
                    val countryLabel = "${getFlagEmojiForCountry(spot.dxCountry ?: "")} ${spot.dxCountry ?: ""}".trim()
                    if (countryLabel.isNotEmpty()) add(countryLabel)
                    pathInfo?.let { add(com.example.util.GridDistanceHelper.formatCompact(it)) }
                }
                Text(
                    text = locParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatSpotDisplayTime(spot.time),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AddSpotDialog(
    initialDeCall: String = "",
    onDismiss: () -> Unit,
    onPost: (String, String, Double, String) -> Unit,
    isLoading: Boolean
) {
    var deCall by remember { mutableStateOf(initialDeCall) }
    var dxCall by remember { mutableStateOf("") }
    var freqStr by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }

    fun isValidCallsign(call: String): Boolean {
        return CallsignHelper.isValidCallsign(call)
    }

    val isFormValid = !isLoading && isValidCallsign(deCall) && isValidCallsign(dxCall) && freqStr.toDoubleOrNull() != null
    if (LocalLiquidGlassEnabled.current) {
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = "Report DX Spot",
            leadingActionLabel = "Cancel",
            trailingActionLabel = if (isLoading) "..." else "Post",
            trailingEnabled = isFormValid,
            onTrailingAction = {
                val freq = freqStr.toDoubleOrNull() ?: return@IosModalSheet
                onPost(deCall, dxCall, freq, info)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IosFormCard {
                    IosCardInlineInputCell(
                        title = "Your Call (DE)",
                        value = deCall,
                        onValueChange = { deCall = CallsignHelper.filterCallsign(it, maxLength = 30) },
                        placeholder = "",
                        isError = deCall.isNotEmpty() && !isValidCallsign(deCall),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                    )
                    IosCardHorizontalDivider()
                    IosCardInlineInputCell(
                        title = "DX Callsign",
                        value = dxCall,
                        onValueChange = { dxCall = CallsignHelper.filterCallsign(it, maxLength = 30) },
                        placeholder = "",
                        isError = dxCall.isNotEmpty() && !isValidCallsign(dxCall),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                    )
                    IosCardHorizontalDivider()
                    IosCardInlineInputCell(
                        title = "Frequency",
                        value = freqStr,
                        onValueChange = { newText ->
                            val filtered = newText.replace(',', '.').filter { char -> char.isDigit() || char == '.' }
                            if (filtered.count { char -> char == '.' } <= 1) {
                                val parts = filtered.split('.')
                                if (parts.size == 1 || (parts.size == 2 && parts[1].length <= 2)) {
                                    freqStr = filtered
                                }
                            }
                        },
                        placeholder = "",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        trailingContent = {
                            Text(
                                text = "kHz",
                                style = MaterialTheme.typography.bodyMedium,
                                color = IosTokens.placeholder
                            )
                        }
                    )
                    IosCardHorizontalDivider()
                    IosCardTextRow(minHeight = 50.dp) {
                        IosBorderlessTextField(
                            value = info,
                            onValueChange = { info = it },
                            placeholder = "Info / Comments",
                            singleLine = false,
                            minLines = 1,
                            maxLines = 4,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = { Text("Report DX Spot") }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = deCall,
                    onValueChange = { deCall = CallsignHelper.filterCallsign(it, maxLength = 30) },
                    label = { Text("Your Callsign (DE)") },
                    singleLine = true,
                    isError = deCall.isNotEmpty() && !isValidCallsign(deCall),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dxCall,
                    onValueChange = { dxCall = CallsignHelper.filterCallsign(it, maxLength = 30) },
                    label = { Text("DX Callsign") },
                    singleLine = true,
                    isError = dxCall.isNotEmpty() && !isValidCallsign(dxCall),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = freqStr,
                    onValueChange = { newText ->
                        val filtered = newText.replace(',', '.').filter { char -> char.isDigit() || char == '.' }
                        if (filtered.count { char -> char == '.' } <= 1) {
                            val parts = filtered.split('.')
                            if (parts.size == 1 || (parts.size == 2 && parts[1].length <= 2)) {
                                freqStr = filtered
                            }
                        }
                    },
                    label = { Text("Frequency (kHz)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = info,
                    onValueChange = { info = it },
                    label = { Text("Info / Comments") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val freq = freqStr.toDoubleOrNull() ?: return@Button
                    onPost(deCall, dxCall, freq, info)
                },
                enabled = !isLoading && isValidCallsign(deCall) && isValidCallsign(dxCall) && freqStr.toDoubleOrNull() != null
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Text("Post")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DxSpotLogPage(
    spot: DxSpot,
    viewModel: QsoViewModel,
    isEmbeddedInSplitPane: Boolean = false,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val cleanDxCall = spot.dxCall?.removeSuffix("-@") ?: ""
    val freqStr = spot.formattedFrequency
    val band = remember(freqStr) { getBandFromFreq(freqStr) }

    val initialMode = remember(spot.frequency, spot.info, spot.mode) {
        val explicit = spot.mode?.trim()?.uppercase(Locale.US)
        if (!explicit.isNullOrBlank() && com.example.util.ModeUtils.isValidMode(explicit)) {
            explicit
        } else {
            com.example.util.ModeUtils.detectMode(spot.frequency, spot.info)
        }
    }
    val defaultRst = remember(initialMode, spot.info) {
        com.example.util.ModeUtils.detectRst(initialMode, spot.info)
    }
    val now = System.currentTimeMillis()

    val initialPrefix = remember(cleanDxCall) {
        com.example.network.getPrefixData(cleanDxCall)
    }

    var qso by remember(spot) {
        val initialCountry = spot.dxCountry?.takeIf { it.isNotBlank() } ?: initialPrefix["country"] ?: ""
        val initialDxcc = initialPrefix["dxcc"] ?: ""
        val initialItu = initialPrefix["itu"] ?: ""
        val initialCq = initialPrefix["cq"] ?: ""
        val detectedPortable = if (spot.sigInfo.isNullOrBlank()) {
            com.example.network.PortableSpotsService.extractPortableRefFromComment(spot.info)
        } else null
        mutableStateOf(
            Qso(
                callsign = cleanDxCall,
                frequency = freqStr,
                band = band,
                mode = initialMode,
                rstSent = defaultRst,
                rstReceived = defaultRst,
                country = initialCountry,
                dxcc = initialDxcc,
                ituZone = initialItu,
                cqZone = initialCq,
                gridSquare = spot.gridSquare.orEmpty(),
                sig = spot.sig?.takeIf { it.isNotBlank() } ?: detectedPortable?.first.orEmpty(),
                sigInfo = spot.sigInfo?.takeIf { it.isNotBlank() } ?: detectedPortable?.second.orEmpty(),
                comment = "",
                startDate = now,
                endDate = now
            )
        )
    }

    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    val isQrzConnected = settings?.isPremium == true && settings?.qrzUsername?.isNotBlank() == true && settings?.qrzPassword?.isNotBlank() == true
    val isOnline by com.example.util.NetworkMonitor.isOnline.collectAsStateWithLifecycle()

    val spotPathInfo = remember(currentProfile?.gridSquare, qso.gridSquare, qso.dxcc, qso.cqZone, spot.dxLatitude, spot.dxLongitude) {
        val from = com.example.util.GridDistanceHelper.gridToLatLon(currentProfile?.gridSquare.orEmpty())
        if (from == null) null
        else {
            val exact = com.example.util.GridDistanceHelper.gridToLatLon(qso.gridSquare)
            when {
                exact != null -> com.example.util.GridDistanceHelper.computePath(from, exact, isApproximate = false)
                spot.dxLatitude != null && spot.dxLongitude != null ->
                    com.example.util.GridDistanceHelper.computePath(from, com.example.util.LatLon(spot.dxLatitude, spot.dxLongitude), isApproximate = false)
                qso.dxcc.isNotBlank() -> com.example.network.DxccCoordinates.getApproximateLatLon(qso.dxcc, qso.cqZone)
                    ?.let { com.example.util.GridDistanceHelper.computePath(from, it, isApproximate = true) }
                else -> null
            }
        }
    }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") } }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") } }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    var isLookupLoading by remember { mutableStateOf(false) }
    var isCallsignChangedByUser by remember(spot) { mutableStateOf(false) }
    var isNameManuallyEntered by remember(spot) { mutableStateOf(false) }
    var isGridManuallyEntered by remember(spot) { mutableStateOf(false) }
    var isModeOrRstManuallyEdited by remember(spot) { mutableStateOf(false) }

    LaunchedEffect(qso.callsign, isQrzConnected, isOnline) {
        val call = qso.callsign.trim()
        if (call.isNotBlank()) {
            if (isCallsignChangedByUser) {
                delay(500)
            }
            val prefix = com.example.network.getPrefixData(call)
            qso = qso.copy(
                country = if (isCallsignChangedByUser) (prefix["country"] ?: "") else qso.country.ifBlank { prefix["country"] ?: "" },
                dxcc = if (isCallsignChangedByUser) (prefix["dxcc"] ?: "") else qso.dxcc.ifBlank { prefix["dxcc"] ?: "" },
                ituZone = if (isCallsignChangedByUser) (prefix["itu"] ?: "") else qso.ituZone.ifBlank { prefix["itu"] ?: "" },
                cqZone = if (isCallsignChangedByUser) (prefix["cq"] ?: "") else qso.cqZone.ifBlank { prefix["cq"] ?: "" }
            )

            if (isOnline && CallsignHelper.isValidCallsign(call) && isQrzConnected) {
                isLookupLoading = true
                try {
                    val response = viewModel.lookupCallsignDirect(call)
                    if (response != null && qso.callsign.trim() == call) {
                        val currentCountry = qso.country
                        qso = qso.copy(
                            operatorName = if (isNameManuallyEntered) qso.operatorName else (response.name?.takeIf { it.isNotBlank() } ?: qso.operatorName),
                            country = response.country?.takeIf { it.isNotBlank() } ?: currentCountry,
                            dxcc = response.dxcc?.takeIf { it.isNotBlank() } ?: qso.dxcc,
                            ituZone = response.itu?.takeIf { it.isNotBlank() } ?: qso.ituZone,
                            cqZone = response.cq?.takeIf { it.isNotBlank() } ?: qso.cqZone,
                            gridSquare = if (isGridManuallyEntered) qso.gridSquare else qso.gridSquare.ifBlank { response.grid?.let { com.example.util.LocationHelper.formatGridSquare(it) } ?: "" }
                        )
                    }
                } catch (_: Exception) {}
                isLookupLoading = false
            }
        }
    }

    var showMore by remember(spot) { mutableStateOf(!spot.sigInfo.isNullOrBlank()) }
    var isCallsignFocused by remember { mutableStateOf(false) }
    var callsignTouched by remember { mutableStateOf(false) }
    var showPreviousQsosDialog by remember { mutableStateOf(false) }
    var selectedPreviousQso by remember { mutableStateOf<Qso?>(null) }

    val allQsos by viewModel.qsos.collectAsStateWithLifecycle()
    val matchingPreviousQsos = remember(qso.callsign, allQsos) {
        CallsignHelper.findMatchingPreviousQsos(qso.callsign, allQsos)
    }

    val isModeValid = com.example.util.ModeUtils.isValidMode(qso.mode)
    val isValidRstSent = com.example.util.ModeUtils.isValidRstForMode(qso.rstSent, qso.mode)
    val isValidRstRecv = com.example.util.ModeUtils.isValidRstForMode(qso.rstReceived, qso.mode)
    val isDateRangeValid = qso.endDate >= qso.startDate

    val isValid = isValidCallsign(qso.callsign) && qso.frequency.isNotBlank() &&
            qso.band.isNotBlank() && isModeValid &&
            isValidRstSent && isValidRstRecv &&
            isValidZone(qso.dxcc, 999) && isValidZone(qso.ituZone, 90) && isValidZone(qso.cqZone, 40) &&
            (qso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(qso.gridSquare)) &&
            isDateRangeValid

    val rstOptions = remember(qso.mode) {
        com.example.util.ModeUtils.getReportOptionsForMode(qso.mode)
    }

    val isIosDesign = LocalLiquidGlassEnabled.current
    val isAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true
    val isInvalidFreq = qso.frequency.isNotBlank() && getBandFromFreq(qso.frequency).isBlank()
    val isGeoLocked = isQrzConnected && isOnline
    val showQrz = isOnline && isValidCallsign(qso.callsign)
    val showPrev = matchingPreviousQsos.isNotEmpty()
    val modeSections = remember { buildIosModeMenuSections() }

    BackHandler {
        onDismiss()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = if (isEmbeddedInSplitPane) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            TopAppBar(
                windowInsets = if (isEmbeddedInSplitPane) WindowInsets(0, 0, 0, 0) else TopAppBarDefaults.windowInsets,
                title = { Text("Log DX Spot", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IosBackButton(onClick = onDismiss)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = if (isIosDesign) 10.dp else 4.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (isIosDesign) 12.dp else 8.dp)
        ) {
            val statusChips: @Composable () -> Unit = {
                if (showQrz || showPrev || spotPathInfo != null || !qso.sigInfo.isBlank()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                    ) {
                        if (qso.sigInfo.isNotBlank()) {
                            AssistChip(
                                onClick = { showMore = true },
                                label = { Text("${qso.sig.ifBlank { "POTA" }} ${qso.sigInfo}", maxLines = 1) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                                    labelColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            )
                        }
                        if (showQrz) {
                            AssistChip(
                                onClick = { com.example.util.ExternalBrowserHelper.openQrzCallsign(context, qso.callsign) },
                                label = { Text("QRZ.com", maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Language,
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
                            val dupeResult = com.example.util.DuplicateCheckHelper.evaluate(qso, matchingPreviousQsos)
                            val isWarning = dupeResult.isWarning
                            AssistChip(
                                onClick = { showPreviousQsosDialog = true },
                                label = { Text(dupeResult.label, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Info,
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
                        if (spotPathInfo != null) {
                            com.example.ui.components.DistanceBearingChip(pathInfo = spotPathInfo)
                        }
                    }
                }
            }

            if (isIosDesign) {
                val showCallError = callsignTouched && !isCallsignFocused && qso.callsign.isNotBlank() && !isValidCallsign(qso.callsign)
                // Card 1: Callsign + Frequency
                IosFormCard(hasError = showCallError || isInvalidFreq) {
                    IosCardTextRow(minHeight = 56.dp) {
                        IosBorderlessTextField(
                            value = qso.callsign,
                            onValueChange = {
                                val f = CallsignHelper.filterCallsign(it, maxLength = 30)
                                if (f != qso.callsign) {
                                    isCallsignChangedByUser = true
                                    isNameManuallyEntered = false
                                    isGridManuallyEntered = false
                                    qso = qso.copy(
                                        callsign = f,
                                        operatorName = "",
                                        country = "",
                                        dxcc = "",
                                        ituZone = "",
                                        cqZone = "",
                                        gridSquare = ""
                                    )
                                }
                            },
                            placeholder = "Callsign",
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showCallError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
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
                        } else if (qso.country.isNotBlank()) {
                            Text(
                                text = getFlagEmojiForCountry(qso.country),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                    IosCardHorizontalDivider()
                    IosCardTextRow(minHeight = 50.dp) {
                        IosBorderlessTextField(
                            value = qso.frequency,
                            onValueChange = { newValue ->
                                val filtered = newValue.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1 && filtered.matches(Regex("^\\d{0,9}(\\.\\d{0,3})?$"))) {
                                    val b = getBandFromFreq(filtered)
                                    if (!isModeOrRstManuallyEdited) {
                                        val hintText = qso.comment.ifBlank { spot.info }
                                        val detectedMode = com.example.util.ModeUtils.detectMode(filtered.toDoubleOrNull(), hintText)
                                        val newRst = com.example.util.ModeUtils.detectRst(detectedMode, hintText)
                                        qso = qso.copy(frequency = filtered, band = b, mode = detectedMode, rstSent = newRst, rstReceived = newRst)
                                    } else {
                                        qso = qso.copy(frequency = filtered, band = b)
                                    }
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
                if (showCallError) {
                    Text(
                        text = "Please enter a valid callsign",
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
                val modeType = com.example.util.ModeUtils.getModeType(qso.mode)
                IosFormCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IosCardInlineValueCell(
                            title = "Band",
                            value = qso.band,
                            modifier = Modifier.weight(1f)
                        )
                        IosCardVerticalDivider()
                        IosCardPopupPickerCell(
                            title = "Mode",
                            displayValue = qso.mode,
                            sections = modeSections,
                            selectedId = qso.mode,
                            onSelect = { modeOption ->
                                isModeOrRstManuallyEdited = true
                                val oldMode = qso.mode
                                val newRstSent = com.example.util.ModeUtils.convertRstForMode(qso.rstSent, modeOption, oldMode)
                                val newRstRecv = com.example.util.ModeUtils.convertRstForMode(qso.rstReceived, modeOption, oldMode)
                                qso = qso.copy(mode = modeOption, rstSent = newRstSent, rstReceived = newRstRecv)
                            },
                            showUpDownChevron = false,
                            alignMenuEnd = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IosCardHorizontalDivider()
                    if (modeType == com.example.util.ModeType.RST) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RstInput(
                                label = "RST Sent",
                                rstValue = qso.rstSent,
                                onValueChange = {
                                    isModeOrRstManuallyEdited = true
                                    qso = qso.copy(rstSent = it)
                                },
                                mode = qso.mode,
                                isError = qso.rstSent.isNotEmpty() && !isValidRstSent,
                                animationsEnabled = isAnimated,
                                modifier = Modifier.weight(1f)
                            )
                            RstInput(
                                label = "RST Recv",
                                rstValue = qso.rstReceived,
                                onValueChange = {
                                    isModeOrRstManuallyEdited = true
                                    qso = qso.copy(rstReceived = it)
                                },
                                mode = qso.mode,
                                isError = qso.rstReceived.isNotEmpty() && !isValidRstRecv,
                                animationsEnabled = isAnimated,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        val baseSent = qso.rstSent.substringBefore("+")
                        val sentS = if (modeType == com.example.util.ModeType.RS && baseSent.length >= 2 && baseSent[1].isDigit()) {
                            baseSent.substring(1, 2).toIntOrNull() ?: 0
                        } else 0
                        var sentPlus by remember(qso.rstSent) {
                            mutableIntStateOf(if (qso.rstSent.contains("+")) qso.rstSent.substringAfter("+").toIntOrNull() ?: 0 else 0)
                        }

                        val baseRecv = qso.rstReceived.substringBefore("+")
                        val recvS = if (modeType == com.example.util.ModeType.RS && baseRecv.length >= 2 && baseRecv[1].isDigit()) {
                            baseRecv.substring(1, 2).toIntOrNull() ?: 0
                        } else 0
                        var recvPlus by remember(qso.rstReceived) {
                            mutableIntStateOf(if (qso.rstReceived.contains("+")) qso.rstReceived.substringAfter("+").toIntOrNull() ?: 0 else 0)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IosCardPopupPickerCell(
                                title = "Sent",
                                displayValue = qso.rstSent,
                                options = rstOptions,
                                selectedId = baseSent,
                                onSelect = { option ->
                                    isModeOrRstManuallyEdited = true
                                    val optS = if (modeType == com.example.util.ModeType.RS && option.length >= 2 && option[1].isDigit()) {
                                        option.substring(1, 2).toIntOrNull() ?: 0
                                    } else 0
                                    val plusStr = if (optS == 9 && sentPlus > 0) "+$sentPlus" else ""
                                    qso = qso.copy(rstSent = "$option$plusStr")
                                },
                                isError = qso.rstSent.isNotEmpty() && !isValidRstSent,
                                showUpDownChevron = false,
                                alignMenuEnd = false,
                                modifier = Modifier.weight(1f)
                            )
                            IosCardVerticalDivider()
                            IosCardPopupPickerCell(
                                title = "Rcvd",
                                displayValue = qso.rstReceived,
                                options = rstOptions,
                                selectedId = baseRecv,
                                onSelect = { option ->
                                    isModeOrRstManuallyEdited = true
                                    val optS = if (modeType == com.example.util.ModeType.RS && option.length >= 2 && option[1].isDigit()) {
                                        option.substring(1, 2).toIntOrNull() ?: 0
                                    } else 0
                                    val plusStr = if (optS == 9 && recvPlus > 0) "+$recvPlus" else ""
                                    qso = qso.copy(rstReceived = "$option$plusStr")
                                },
                                isError = qso.rstReceived.isNotEmpty() && !isValidRstRecv,
                                showUpDownChevron = false,
                                alignMenuEnd = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (modeType == com.example.util.ModeType.RS) {
                            AnimatedVisibility(
                                visible = sentS == 9 || recvS == 9,
                                enter = if (isAnimated) expandVertically() + fadeIn() else EnterTransition.None,
                                exit = if (isAnimated) shrinkVertically() + fadeOut() else ExitTransition.None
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
                                                        isModeOrRstManuallyEdited = true
                                                        sentPlus = kotlin.math.round(it).toInt()
                                                        val plusStr = if (sentPlus > 0) "+$sentPlus" else ""
                                                        qso = qso.copy(rstSent = "$baseSent$plusStr")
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
                                                        isModeOrRstManuallyEdited = true
                                                        recvPlus = kotlin.math.round(it).toInt()
                                                        val plusStr = if (recvPlus > 0) "+$recvPlus" else ""
                                                        qso = qso.copy(rstReceived = "$baseRecv$plusStr")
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
                            value = qso.operatorName,
                            onValueChange = {
                                isNameManuallyEntered = true
                                qso = qso.copy(operatorName = it)
                            },
                            placeholder = "Operator Name",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IosCardHorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.ui.components.CountryPickerField(
                            country = qso.country,
                            isLocked = isGeoLocked,
                            onSelectEntity = { entity ->
                                qso = qso.copy(
                                    country = entity.country,
                                    dxcc = entity.dxcc,
                                    ituZone = entity.itu,
                                    cqZone = entity.cq
                                )
                            },
                            onClearCountry = {
                                qso = qso.copy(country = "", dxcc = "", ituZone = "", cqZone = "")
                            },
                            modifier = Modifier.weight(1.35f)
                        )
                        IosCardVerticalDivider()
                        IosCardInlineInputCell(
                            title = "DXCC",
                            value = qso.dxcc,
                            onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 3) qso = qso.copy(dxcc = f) },
                            enabled = !isGeoLocked,
                            isError = qso.dxcc.isNotBlank() && !isValidZone(qso.dxcc, 999),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showMore,
                    enter = if (isAnimated) expandVertically() + fadeIn() else EnterTransition.None,
                    exit = if (isAnimated) shrinkVertically() + fadeOut() else ExitTransition.None
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        IosFormCard {
                            IosCardTextRow(minHeight = 50.dp) {
                                IosBorderlessTextField(
                                    value = qso.comment,
                                    onValueChange = { qso = qso.copy(comment = it) },
                                    placeholder = "Comment",
                                    singleLine = false,
                                    minLines = 1,
                                    maxLines = 6,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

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
                                    text = dateFormat.format(java.util.Date(qso.startDate)),
                                    onClick = { showStartDatePicker = true }
                                )
                                IosDateTimePillButton(
                                    text = timeFormat.format(java.util.Date(qso.startDate)),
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
                                    text = dateFormat.format(java.util.Date(qso.endDate)),
                                    onClick = { showEndDatePicker = true }
                                )
                                IosDateTimePillButton(
                                    text = timeFormat.format(java.util.Date(qso.endDate)),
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

                        IosFormCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IosCardInlineInputCell(
                                    title = "ITU",
                                    value = qso.ituZone,
                                    onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) qso = qso.copy(ituZone = f) },
                                    enabled = !isGeoLocked,
                                    isError = qso.ituZone.isNotBlank() && !isValidZone(qso.ituZone, 90),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                IosCardVerticalDivider()
                                IosCardInlineInputCell(
                                    title = "CQ",
                                    value = qso.cqZone,
                                    onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) qso = qso.copy(cqZone = f) },
                                    enabled = !isGeoLocked,
                                    isError = qso.cqZone.isNotBlank() && !isValidZone(qso.cqZone, 40),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            IosCardHorizontalDivider()
                            IosCardInlineInputCell(
                                title = "Grid Square",
                                value = qso.gridSquare,
                                onValueChange = {
                                    isGridManuallyEntered = true
                                    qso = qso.copy(gridSquare = com.example.util.LocationHelper.filterGridSquare(it))
                                },
                                placeholder = "",
                                isError = qso.gridSquare.isNotBlank() && !com.example.util.LocationHelper.isValidGridSquare(qso.gridSquare),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        com.example.ui.components.PortableSigSection(
                            sig = qso.sig,
                            sigInfo = qso.sigInfo,
                            mySig = qso.mySig,
                            mySigInfo = qso.mySigInfo,
                            onSigChange = { sig, sigInfo -> qso = qso.copy(sig = sig, sigInfo = sigInfo) },
                            onMySigChange = { mySig, mySigInfo -> qso = qso.copy(mySig = mySig, mySigInfo = mySigInfo) }
                        )

                        com.example.ui.components.StationEquipmentSection(
                            txPower = qso.txPower,
                            myRig = qso.myRig,
                            myAntenna = qso.myAntenna,
                            onTxPowerChange = { qso = qso.copy(txPower = it) },
                            onMyRigChange = { qso = qso.copy(myRig = it) },
                            onMyAntennaChange = { qso = qso.copy(myAntenna = it) }
                        )
                    }
                }
            } else {
                // Callsign and Flag
                OutlinedTextField(
                    value = qso.callsign,
                    onValueChange = {
                        val f = CallsignHelper.filterCallsign(it, maxLength = 30)
                        if (f != qso.callsign) {
                            isCallsignChangedByUser = true
                            isNameManuallyEntered = false
                            isGridManuallyEntered = false
                            qso = qso.copy(
                                callsign = f,
                                operatorName = "",
                                country = "",
                                dxcc = "",
                                ituZone = "",
                                cqZone = "",
                                gridSquare = ""
                            )
                        }
                    },
                    label = { Text("Callsign") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    isError = callsignTouched && !isCallsignFocused && qso.callsign.isNotBlank() && !isValidCallsign(qso.callsign),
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
                            } else if (qso.country.isNotBlank()) {
                                Text(
                                    text = getFlagEmojiForCountry(qso.country),
                                    style = MaterialTheme.typography.titleLarge
                                )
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
                if (callsignTouched && !isCallsignFocused && qso.callsign.isNotBlank() && !isValidCallsign(qso.callsign)) {
                    Text("Please enter a valid callsign", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 16.dp))
                }
                statusChips()

                HorizontalDivider()

                // Frequency, Band, Mode
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = qso.frequency,
                        onValueChange = { newValue ->
                            val filtered = newValue.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                if (filtered.matches(Regex("^\\d{0,9}(\\.\\d{0,3})?$"))) {
                                    val b = getBandFromFreq(filtered)
                                    if (!isModeOrRstManuallyEdited) {
                                        val hintText = qso.comment.ifBlank { spot.info }
                                        val detectedMode = com.example.util.ModeUtils.detectMode(filtered.toDoubleOrNull(), hintText)
                                        val newRst = com.example.util.ModeUtils.detectRst(detectedMode, hintText)
                                        qso = qso.copy(frequency = filtered, band = b, mode = detectedMode, rstSent = newRst, rstReceived = newRst)
                                    } else {
                                        qso = qso.copy(frequency = filtered, band = b)
                                    }
                                }
                            }
                        },
                        label = { Text("Frequency") },
                        trailingIcon = { Text("KHz", modifier = Modifier.padding(end = 12.dp)) },
                        isError = isInvalidFreq,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (isInvalidFreq) {
                    Text(
                        text = "Please enter a valid Amateur Radio frequency",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = qso.band,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Band") },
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
                            value = qso.mode,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mode") },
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
                                        isModeOrRstManuallyEdited = true
                                        val oldMode = qso.mode
                                        val newRstSent = com.example.util.ModeUtils.convertRstForMode(qso.rstSent, modeOption, oldMode)
                                        val newRstRecv = com.example.util.ModeUtils.convertRstForMode(qso.rstReceived, modeOption, oldMode)
                                        qso = qso.copy(mode = modeOption, rstSent = newRstSent, rstReceived = newRstRecv)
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
                        rstValue = qso.rstSent,
                        onValueChange = {
                            isModeOrRstManuallyEdited = true
                            qso = qso.copy(rstSent = it)
                        },
                        mode = qso.mode,
                        isError = qso.rstSent.isNotEmpty() && !isValidRstSent,
                        animationsEnabled = isAnimated,
                        modifier = Modifier.weight(1f)
                    )
                    RstInput(
                        label = "RST Recv",
                        rstValue = qso.rstReceived,
                        onValueChange = {
                            isModeOrRstManuallyEdited = true
                            qso = qso.copy(rstReceived = it)
                        },
                        mode = qso.mode,
                        isError = qso.rstReceived.isNotEmpty() && !isValidRstRecv,
                        animationsEnabled = isAnimated,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                OutlinedTextField(
                    value = qso.operatorName,
                    onValueChange = {
                        isNameManuallyEntered = true
                        qso = qso.copy(operatorName = it)
                    },
                    label = { Text("Operator Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.example.ui.components.CountryPickerField(
                        country = qso.country,
                        isLocked = isGeoLocked,
                        onSelectEntity = { entity ->
                            qso = qso.copy(
                                country = entity.country,
                                dxcc = entity.dxcc,
                                ituZone = entity.itu,
                                cqZone = entity.cq
                            )
                        },
                        onClearCountry = {
                            qso = qso.copy(
                                country = "",
                                dxcc = "",
                                ituZone = "",
                                cqZone = ""
                            )
                        },
                        modifier = Modifier.weight(1.5f)
                    )
                    OutlinedTextField(
                        value = qso.dxcc,
                        onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 3) qso = qso.copy(dxcc = f) },
                        label = { Text("DXCC") },
                        readOnly = isGeoLocked,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        isError = qso.dxcc.isNotBlank() && !isValidZone(qso.dxcc, 999)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showMore,
                    enter = if (isAnimated) androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                    exit = if (isAnimated) androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        OutlinedTextField(
                            value = qso.comment,
                            onValueChange = { qso = qso.copy(comment = it) },
                            label = { Text("Comment") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 1
                        )

                        Text("Date & Time", style = MaterialTheme.typography.labelLarge)
                        Text("Start", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedButton(
                                onClick = { showStartDatePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(dateFormat.format(java.util.Date(qso.startDate)))
                            }

                            OutlinedButton(
                                onClick = { showStartTimePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(timeFormat.format(java.util.Date(qso.startDate)))
                            }
                        }

                        Text("End", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedButton(
                                onClick = { showEndDatePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(dateFormat.format(java.util.Date(qso.endDate)))
                            }

                            OutlinedButton(
                                onClick = { showEndTimePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(timeFormat.format(java.util.Date(qso.endDate)))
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
                                value = qso.ituZone,
                                onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) qso = qso.copy(ituZone = f) },
                                label = { Text("ITU Zone") },
                                readOnly = isGeoLocked,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                isError = qso.ituZone.isNotBlank() && !isValidZone(qso.ituZone, 90)
                            )
                            OutlinedTextField(
                                value = qso.cqZone,
                                onValueChange = { val f = it.filter { c -> c.isDigit() }; if (f.length <= 2) qso = qso.copy(cqZone = f) },
                                label = { Text("CQ Zone") },
                                readOnly = isGeoLocked,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                isError = qso.cqZone.isNotBlank() && !isValidZone(qso.cqZone, 40)
                            )
                        }

                        OutlinedTextField(
                            value = qso.gridSquare,
                            onValueChange = {
                                isGridManuallyEntered = true
                                qso = qso.copy(gridSquare = com.example.util.LocationHelper.filterGridSquare(it))
                            },
                            label = { Text("Grid Square") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            isError = qso.gridSquare.isNotBlank() && !com.example.util.LocationHelper.isValidGridSquare(qso.gridSquare)
                        )

                        com.example.ui.components.PortableSigSection(
                            sig = qso.sig,
                            sigInfo = qso.sigInfo,
                            mySig = qso.mySig,
                            mySigInfo = qso.mySigInfo,
                            onSigChange = { sig, sigInfo -> qso = qso.copy(sig = sig, sigInfo = sigInfo) },
                            onMySigChange = { mySig, mySigInfo -> qso = qso.copy(mySig = mySig, mySigInfo = mySigInfo) }
                        )

                        com.example.ui.components.StationEquipmentSection(
                            txPower = qso.txPower,
                            myRig = qso.myRig,
                            myAntenna = qso.myAntenna,
                            onTxPowerChange = { qso = qso.copy(txPower = it) },
                            onMyRigChange = { qso = qso.copy(myRig = it) },
                            onMyAntennaChange = { qso = qso.copy(myAntenna = it) }
                        )
                    }
                }
            }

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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(
                        onClick = { showMore = !showMore },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (showMore) "Show Less" else "Show More",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            var isSaving by remember { mutableStateOf(false) }
            val spotActionMinHeight = if (com.example.ui.components.liquid.LocalLiquidGlassEnabled.current) 48.dp else 40.dp

            Button(
                onClick = {
                    if (!isSaving) {
                        isSaving = true
                        viewModel.logDirectQso(qso)
                        onSaved()
                    }
                },
                enabled = isValid && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = spotActionMinHeight)
            ) {
                Text("Save QSO")
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .fillMaxWidth()
                    .heightIn(min = spotActionMinHeight)
            ) {
                Text("Cancel")
            }
        }
    }

    if (showStartDatePicker) {
        if (isIosDesign) {
            IosUtcDatePickerSheet(
                title = "Start Date (UTC)",
                initialMillis = qso.startDate,
                onDismiss = { showStartDatePicker = false },
                onSelect = { qso = qso.copy(startDate = it) }
            )
        } else {
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = qso.startDate)
            DatePickerDialog(
                onDismissRequest = { showStartDatePicker = false },
                tonalElevation = 0.dp,
                colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let {
                            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            cal.timeInMillis = qso.startDate
                            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                            val minute = cal.get(java.util.Calendar.MINUTE)
                            val second = cal.get(java.util.Calendar.SECOND)

                            val newCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            newCal.timeInMillis = it
                            newCal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                            newCal.set(java.util.Calendar.MINUTE, minute)
                            newCal.set(java.util.Calendar.SECOND, second)

                            qso = qso.copy(startDate = newCal.timeInMillis)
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
                initialMillis = qso.startDate,
                onDismiss = { showStartTimePicker = false },
                onSelect = { qso = qso.copy(startDate = it) }
            )
        } else {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = qso.startDate

            var hour by remember { mutableStateOf(cal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')) }
            var minute by remember { mutableStateOf(cal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')) }
            var second by remember { mutableStateOf(cal.get(java.util.Calendar.SECOND).toString().padStart(2, '0')) }

            AlertDialog(
                onDismissRequest = { showStartTimePicker = false },
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                confirmButton = {
                    TextButton(onClick = {
                        cal.set(java.util.Calendar.HOUR_OF_DAY, hour.toIntOrNull()?.coerceIn(0, 23) ?: 0)
                        cal.set(java.util.Calendar.MINUTE, minute.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        cal.set(java.util.Calendar.SECOND, second.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        qso = qso.copy(startDate = cal.timeInMillis)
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
                initialMillis = qso.endDate,
                onDismiss = { showEndDatePicker = false },
                onSelect = { qso = qso.copy(endDate = it) }
            )
        } else {
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = qso.endDate)
            DatePickerDialog(
                onDismissRequest = { showEndDatePicker = false },
                tonalElevation = 0.dp,
                colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let {
                            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            cal.timeInMillis = qso.endDate
                            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                            val minute = cal.get(java.util.Calendar.MINUTE)
                            val second = cal.get(java.util.Calendar.SECOND)

                            val newCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            newCal.timeInMillis = it
                            newCal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                            newCal.set(java.util.Calendar.MINUTE, minute)
                            newCal.set(java.util.Calendar.SECOND, second)

                            qso = qso.copy(endDate = newCal.timeInMillis)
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
                initialMillis = qso.endDate,
                onDismiss = { showEndTimePicker = false },
                onSelect = { qso = qso.copy(endDate = it) }
            )
        } else {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = qso.endDate

            var hour by remember { mutableStateOf(cal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')) }
            var minute by remember { mutableStateOf(cal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')) }
            var second by remember { mutableStateOf(cal.get(java.util.Calendar.SECOND).toString().padStart(2, '0')) }

            AlertDialog(
                onDismissRequest = { showEndTimePicker = false },
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                confirmButton = {
                    TextButton(onClick = {
                        cal.set(java.util.Calendar.HOUR_OF_DAY, hour.toIntOrNull()?.coerceIn(0, 23) ?: 0)
                        cal.set(java.util.Calendar.MINUTE, minute.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        cal.set(java.util.Calendar.SECOND, second.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                        qso = qso.copy(endDate = cal.timeInMillis)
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
        val trimmedCall = CallsignHelper.extractBaseCallsign(qso.callsign).uppercase()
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
