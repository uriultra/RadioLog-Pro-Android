@file:Suppress("DEPRECATION")
package com.example.ui.screens

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Qso
import com.example.ui.QsoViewModel

import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Language

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.PremiumUpgradeDialog
import com.example.ui.components.PremiumLockedContainer
import com.example.data.AppSettings
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardVerticalDivider
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosLiquidGlassPopupMenu
import com.example.ui.components.ios.IosPopupMenuItem
import com.example.ui.components.ios.IosPopupMenuSection
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.ios.iosInsetGroupedListShape
import com.example.ui.components.liquid.LiquidGlassBottomDock
import com.example.ui.components.liquid.LiquidGlassButton
import com.example.ui.components.liquid.LiquidGlassChip
import com.example.ui.components.liquid.LiquidGlassFab
import com.example.ui.components.liquid.LiquidGlassIconButton
import com.example.ui.components.liquid.LiquidGlassNavigationRail
import com.example.ui.components.liquid.LiquidGlassOutlinedButton
import com.example.ui.components.liquid.LiquidGlassSegmentedControl
import com.example.ui.components.liquid.LiquidGlassTextButton
import com.example.ui.components.liquid.LocalLiquidBackdrop
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.ui.components.liquid.canUseHardwareBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.activity.compose.BackHandler

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QsoListScreen(
    viewModel: QsoViewModel,
    onAddClick: () -> Unit,
    onQsoClick: (Qso) -> Unit,
    onSettingsClick: () -> Unit,
    onStatsClick: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val qsos by viewModel.qsos.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    val allProfiles by viewModel.allLogProfiles.collectAsStateWithLifecycle()
    val pendingQrzSyncCount by viewModel.pendingQrzSyncCount.collectAsStateWithLifecycle()
    val isSyncingQrzQueue by viewModel.isSyncingQrzQueue.collectAsStateWithLifecycle()
    val isOnline by com.example.util.NetworkMonitor.isOnline.collectAsStateWithLifecycle()
    val isPremium = settings?.isPremium == true
    val isQrzLogbookSyncConfigured = isPremium && settings?.qrzLogSyncEnabled == true && !currentProfile?.qrzApiKey.isNullOrBlank()
    var showLogSwitcherMenu by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    var spotToLog by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
    var activeSpot by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
    androidx.compose.runtime.LaunchedEffect(spotToLog) {
        if (spotToLog != null) {
            activeSpot = spotToLog
        }
    }
    var searchCriterion by rememberSaveable { mutableStateOf(QsoSearchCriterion.CALLSIGN) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedDxcc by rememberSaveable { mutableStateOf("All") }
    var selectedCqZone by rememberSaveable { mutableStateOf("All") }
    var selectedItuZone by rememberSaveable { mutableStateOf("All") }
    var selectedBand by rememberSaveable { mutableStateOf("All") }
    var selectedMode by rememberSaveable { mutableStateOf("All") }
    var showPremiumDialogForFeature by remember { mutableStateOf<String?>(null) }
    var selectedQsoIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val isSelectionMode = selectedQsoIds.isNotEmpty()
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showBulkExportMenu by remember { mutableStateOf(false) }
    var pendingBulkExportFormat by remember { mutableStateOf("adi") }
    var pendingBulkExportQsos by remember { mutableStateOf<List<Qso>>(emptyList()) }
    val snackbarHostState = remember { SnackbarHostState() }

    val bulkExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null && pendingBulkExportQsos.isNotEmpty()) {
            viewModel.exportSelectedQsos(
                context = context,
                qsos = pendingBulkExportQsos,
                format = pendingBulkExportFormat,
                stationCallsign = currentProfile?.callsign.orEmpty(),
                uri = uri
            ) { ok ->
                if (ok) {
                    android.widget.Toast.makeText(
                        context,
                        "Exported ${pendingBulkExportQsos.size} QSO(s).",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    selectedQsoIds = emptySet()
                }
            }
        }
    }

    LaunchedEffect(currentProfile?.id) {
        selectedQsoIds = emptySet()
    }

    BackHandler(enabled = isSelectionMode) {
        selectedQsoIds = emptySet()
    }
    
    val isAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true

    val clearSearch = {
        searchQuery = ""
        selectedDxcc = "All"
        selectedCqZone = "All"
        selectedItuZone = "All"
        selectedBand = "All"
        selectedMode = "All"
    }

    // BackHandler when saving a QSO from cluster: take user back to the cluster
    BackHandler(enabled = spotToLog != null) {
        spotToLog = null
    }

    // BackHandler when on cluster or recent qsos pages: take user to Add QSO page
    BackHandler(enabled = !isSelectionMode && spotToLog == null && pagerState.currentPage != 1) {
        scope.launch {
            if (isAnimated) {
                pagerState.animateScrollToPage(1)
            } else {
                pagerState.scrollToPage(1)
            }
        }
    }
    
    val listState = rememberLazyListState()
    LaunchedEffect(currentProfile?.id) {
        listState.scrollToItem(0)
    }
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    val filteredQsos = remember(qsos, searchCriterion, searchQuery, selectedDxcc, selectedCqZone, selectedItuZone, selectedBand, selectedMode) {
        val baseFiltered = when (searchCriterion) {
            QsoSearchCriterion.DXCC -> {
                if (selectedDxcc.isBlank() || selectedDxcc == "All") {
                    qsos
                } else {
                    val code = com.example.network.getDxccCodeForEntity(selectedDxcc)
                    qsos.filter { qso ->
                        qso.country.equals(selectedDxcc, ignoreCase = true) ||
                        (code != null && qso.dxcc == code)
                    }
                }
            }
            QsoSearchCriterion.CQ_ZONE -> {
                if (selectedCqZone.isBlank() || selectedCqZone == "All") {
                    qsos
                } else {
                    val target = selectedCqZone.toIntOrNull()
                    qsos.filter { it.cqZone.toIntOrNull() == target }
                }
            }
            QsoSearchCriterion.ITU_ZONE -> {
                if (selectedItuZone.isBlank() || selectedItuZone == "All") {
                    qsos
                } else {
                    val target = selectedItuZone.toIntOrNull()
                    qsos.filter { it.ituZone.toIntOrNull() == target }
                }
            }
            QsoSearchCriterion.BAND -> {
                if (selectedBand.isBlank() || selectedBand == "All") {
                    qsos
                } else {
                    qsos.filter { it.band.equals(selectedBand, ignoreCase = true) }
                }
            }
            QsoSearchCriterion.MODE -> {
                if (selectedMode.isBlank() || selectedMode == "All") {
                    qsos
                } else {
                    qsos.filter { it.mode.equals(selectedMode, ignoreCase = true) }
                }
            }
            else -> {
                if (searchQuery.isBlank()) {
                    qsos
                } else {
                    val q = searchQuery.trim()
                    qsos.filter { qso ->
                        when (searchCriterion) {
                            QsoSearchCriterion.CALLSIGN -> qso.callsign.contains(q, ignoreCase = true)
                            QsoSearchCriterion.FREQUENCY -> qso.frequency.contains(q, ignoreCase = true)
                            QsoSearchCriterion.RST_SENT -> qso.rstSent.contains(q, ignoreCase = true)
                            QsoSearchCriterion.RST_RECEIVED -> qso.rstReceived.contains(q, ignoreCase = true)
                            QsoSearchCriterion.RST_SENT_AND_RECEIVED -> qso.rstSent.contains(q, ignoreCase = true) || qso.rstReceived.contains(q, ignoreCase = true)
                            QsoSearchCriterion.GRID_SQUARE -> qso.gridSquare.contains(q, ignoreCase = true)
                            QsoSearchCriterion.COMMENTS -> qso.comment.contains(q, ignoreCase = true)
                            else -> true
                        }
                    }
                }
            }
        }
        baseFiltered.sortedWith(compareByDescending<Qso> { it.startDate }.thenByDescending { it.id })
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val windowHeight = maxHeight
        val isSplitScreen = windowWidth >= 680.dp && (windowWidth >= windowHeight || (windowWidth.value / windowHeight.value) >= 0.78f)
        val useNavigationRail = !isSplitScreen && windowWidth >= 560.dp
        val isTablet = isSplitScreen || useNavigationRail
        val isCompactTopBar = windowWidth < 360.dp
        val isImeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
        val isLiquidGlass = LocalLiquidGlassEnabled.current
        val contentBackdrop = rememberLayerBackdrop()
        
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        var logSwitcherAnchorBounds by remember { mutableStateOf<Rect?>(null) }
                        Box(
                            modifier = Modifier.onGloballyPositioned { coords ->
                                logSwitcherAnchorBounds = coords.boundsInRoot()
                            }
                        ) {
                            if (isLiquidGlass) {
                                LiquidGlassChip(
                                    onClick = if (allProfiles.isNotEmpty()) { { showLogSwitcherMenu = true } } else null,
                                    contentColor = MaterialTheme.colorScheme.onBackground,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = currentProfile?.logName?.takeIf { it.isNotBlank() } ?: "RadioLog Pro",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (allProfiles.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = "Switch log profile",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .clickable(enabled = allProfiles.isNotEmpty()) { showLogSwitcherMenu = true }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = currentProfile?.logName?.takeIf { it.isNotBlank() } ?: "RadioLog Pro",
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (allProfiles.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = "Switch log profile",
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            if (isLiquidGlass) {
                                val menuSections = remember(allProfiles, currentProfile?.id, isPremium) {
                                    listOf(
                                        IosPopupMenuSection(
                                            items = allProfiles.mapIndexed { index, profile ->
                                                IosPopupMenuItem(
                                                    id = profile.id.toString(),
                                                    title = profile.logName,
                                                    subtitle = profile.callsign.takeIf { it.isNotBlank() },
                                                    isLocked = index >= 2 && !isPremium
                                                )
                                            }
                                        )
                                    )
                                }
                                IosLiquidGlassPopupMenu(
                                    expanded = showLogSwitcherMenu,
                                    onDismissRequest = { showLogSwitcherMenu = false },
                                    sections = menuSections,
                                    selectedId = currentProfile?.id?.toString() ?: "",
                                    onSelect = { selectedIdStr ->
                                        val idx = allProfiles.indexOfFirst { it.id.toString() == selectedIdStr }
                                        if (idx >= 0) {
                                            val profile = allProfiles[idx]
                                            if (idx >= 2 && !isPremium) {
                                                showPremiumDialogForFeature = "More Than 2 Logs"
                                            } else if (profile.id != currentProfile?.id) {
                                                viewModel.switchProfile(profile.id)
                                            }
                                        }
                                    },
                                    maxHeight = 285.dp,
                                    anchorBoundsInRoot = logSwitcherAnchorBounds
                                )
                            } else {
                                DropdownMenu(
                                    expanded = showLogSwitcherMenu,
                                    onDismissRequest = { showLogSwitcherMenu = false },
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.heightIn(max = 256.dp)
                                ) {
                                    allProfiles.forEachIndexed { index, profile ->
                                        val isLocked = index >= 2 && !isPremium
                                        val isSelected = profile.id == currentProfile?.id
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = profile.logName,
                                                        fontWeight = if (isSelected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                    if (profile.callsign.isNotBlank()) {
                                                        Text(
                                                            text = profile.callsign,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            },
                                            trailingIcon = {
                                                when {
                                                    isLocked -> Icon(
                                                        Icons.Default.Lock,
                                                        contentDescription = "Locked",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    isSelected -> Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = "Current",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            },
                                            onClick = {
                                                showLogSwitcherMenu = false
                                                if (isLocked) {
                                                    showPremiumDialogForFeature = "More Than 2 Logs"
                                                } else if (!isSelected) {
                                                    viewModel.switchProfile(profile.id)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        UtcClockChip(compact = isCompactTopBar)
                        LiquidGlassIconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier.padding(end = if (isLiquidGlass) 6.dp else 0.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {},
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isLiquidGlass && canUseHardwareBackdrop) {
                                Modifier
                                    .layerBackdrop(contentBackdrop)
                                    .background(MaterialTheme.colorScheme.background)
                            } else {
                                Modifier
                            }
                        )
                        .then(
                            if (useNavigationRail && isLiquidGlass) {
                                Modifier.padding(start = 76.dp)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    if (useNavigationRail && !isLiquidGlass) {
                    NavigationRail(
                        modifier = Modifier.padding(top = 8.dp),
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        val isAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true
                        NavigationRailItem(
                            selected = pagerState.currentPage == 0,
                            onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(0) else pagerState.scrollToPage(0) } },
                            icon = { Icon(Icons.Default.List, contentDescription = "Recent") },
                            label = { Text("Recent") }
                        )
                        NavigationRailItem(
                            selected = pagerState.currentPage == 1,
                            onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(1) else pagerState.scrollToPage(1) } },
                            icon = { Icon(Icons.Default.Add, contentDescription = "Add") },
                            label = { Text("Add") }
                        )
                        NavigationRailItem(
                            selected = pagerState.currentPage == 2,
                            onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(2) else pagerState.scrollToPage(2) } },
                            icon = { Icon(Icons.Default.Language, contentDescription = "Cluster") },
                            label = { Text("Cluster") }
                        )
                    }
                    VerticalDivider(modifier = Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                
                if (isSplitScreen) {
                    // Split screen mode
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        EmbeddedQsoEditScreen(
                            viewModel = viewModel,
                            forceShowMore = false,
                            bottomSpacerHeight = 16.dp,
                            onSave = { 
                                 viewModel.resetCurrentQso()
                                 scope.launch { listState.animateScrollToItem(0) }
                            }
                        )
                        
                        androidx.compose.animation.AnimatedVisibility(
                            visible = spotToLog != null,
                            enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
                            exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
                            modifier = Modifier.fillMaxSize().zIndex(10f)
                        ) {
                            activeSpot?.let { spot ->
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.background
                                ) {
                                    DxSpotLogPage(
                                        spot = spot,
                                        viewModel = viewModel,
                                        isEmbeddedInSplitPane = true,
                                        onDismiss = { spotToLog = null },
                                        onSaved = {
                                            val call = spot.dxCall?.removeSuffix("-@") ?: ""
                                            android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                                            spotToLog = null
                                            scope.launch { listState.animateScrollToItem(0) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    
                    VerticalDivider(modifier = Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            val rightPagerState = rememberPagerState(pageCount = { 2 })
                            if (isLiquidGlass) {
                                LiquidGlassSegmentedControl(
                                    options = listOf("Recent", "Cluster"),
                                    selectedIndex = rightPagerState.currentPage,
                                    onSelected = { idx ->
                                        scope.launch {
                                            if (isAnimated) rightPagerState.animateScrollToPage(idx)
                                            else rightPagerState.scrollToPage(idx)
                                        }
                                    },
                                    animationsEnabled = isAnimated,
                                    pagerPositionProvider = { rightPagerState.currentPage + rightPagerState.currentPageOffsetFraction },
                                    isPagerScrollingProvider = { rightPagerState.isScrollInProgress },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    itemTrailing = { idx ->
                                        if (idx == 1 && !isPremium) {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = "Locked",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                )
                            } else {
                                TabRow(selectedTabIndex = rightPagerState.currentPage) {
                                    Tab(
                                        selected = rightPagerState.currentPage == 0,
                                        onClick = { scope.launch { rightPagerState.animateScrollToPage(0) } },
                                        text = { Text("Recent") }
                                    )
                                    Tab(
                                        selected = rightPagerState.currentPage == 1,
                                        onClick = {
                                            scope.launch { rightPagerState.animateScrollToPage(1) }
                                        },
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text("Cluster")
                                                if (!isPremium) {
                                                    Icon(
                                                        Icons.Default.Lock,
                                                        contentDescription = "Locked",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            HorizontalPager(state = rightPagerState, modifier = Modifier.fillMaxSize().weight(1f)) { page ->
                                if (page == 0) {
                                    // Recent QSOs
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        QsoSearchBar(
                                            criterion = searchCriterion,
                                            onCriterionChange = {
                                                searchCriterion = it
                                                searchQuery = ""
                                                selectedDxcc = "All"
                                                selectedCqZone = "All"
                                                selectedItuZone = "All"
                                                selectedBand = "All"
                                                selectedMode = "All"
                                            },
                                            query = searchQuery,
                                            onQueryChange = { searchQuery = it },
                                            selectedDxcc = selectedDxcc,
                                            onDxccChange = { selectedDxcc = it },
                                            selectedCqZone = selectedCqZone,
                                            onCqZoneChange = { selectedCqZone = it },
                                            selectedItuZone = selectedItuZone,
                                            onItuZoneChange = { selectedItuZone = it },
                                            selectedBand = selectedBand,
                                            onBandChange = { selectedBand = it },
                                            selectedMode = selectedMode,
                                            onModeChange = { selectedMode = it },
                                            onClearSearch = clearSearch
                                        )
                                        val hasActiveFilter = searchQuery.isNotBlank() ||
                                            (searchCriterion == QsoSearchCriterion.DXCC && selectedDxcc.isNotBlank() && selectedDxcc != "All") ||
                                            (searchCriterion == QsoSearchCriterion.CQ_ZONE && selectedCqZone.isNotBlank() && selectedCqZone != "All") ||
                                            (searchCriterion == QsoSearchCriterion.ITU_ZONE && selectedItuZone.isNotBlank() && selectedItuZone != "All") ||
                                            (searchCriterion == QsoSearchCriterion.BAND && selectedBand.isNotBlank() && selectedBand != "All") ||
                                            (searchCriterion == QsoSearchCriterion.MODE && selectedMode.isNotBlank() && selectedMode != "All")
                                        if (!isImporting) {
                                            if (isQrzLogbookSyncConfigured && pendingQrzSyncCount > 0) {
                                                PendingQrzSyncBanner(
                                                    pendingCount = pendingQrzSyncCount,
                                                    isOnline = isOnline,
                                                    isSyncing = isSyncingQrzQueue,
                                                    onSyncNow = {
                                                        viewModel.syncPendingQrzQsos { synced ->
                                                            if (synced > 0) {
                                                                android.widget.Toast.makeText(
                                                                    context,
                                                                    "Synced $synced ${if (synced == 1) "QSO" else "QSOs"} to QRZ.com",
                                                                    android.widget.Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${filteredQsos.size} ${if (filteredQsos.size == 1) "QSO" else "QSOs"}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                                LiquidGlassChip(
                                                    onClick = onStatsClick,
                                                    contentColor = MaterialTheme.colorScheme.primary,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.BarChart,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Stats & Map", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                            if (isSelectionMode) {
                                                BulkSelectionToolbar(
                                                    selectedCount = selectedQsoIds.size,
                                                    totalCount = filteredQsos.size,
                                                    isPremium = isPremium,
                                                    showExportMenu = showBulkExportMenu,
                                                    onToggleExportMenu = { showBulkExportMenu = it },
                                                    onClearSelection = { selectedQsoIds = emptySet() },
                                                    onSelectAllToggle = {
                                                        selectedQsoIds = if (selectedQsoIds.size == filteredQsos.size) {
                                                            emptySet()
                                                        } else {
                                                            filteredQsos.map { it.id }.toSet()
                                                        }
                                                    },
                                                    onExport = { fmt ->
                                                        showBulkExportMenu = false
                                                        if (!isPremium) {
                                                            showPremiumDialogForFeature = "Exporting Logs"
                                                        } else {
                                                            pendingBulkExportFormat = fmt
                                                            pendingBulkExportQsos = filteredQsos.filter { it.id in selectedQsoIds }
                                                            bulkExportLauncher.launch("selected_qsos.$fmt")
                                                        }
                                                    },
                                                    onMoveClick = { showBulkMoveDialog = true },
                                                    onDeleteClick = { showBulkDeleteConfirm = true }
                                                )
                                            }
                                        }
                                        if (isImporting) {
                                            Box(
                                                modifier = Modifier.fillMaxSize().weight(1f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                                    Text("Importing log...", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        } else if (filteredQsos.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .weight(1f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (hasActiveFilter) "No matching QSOs found." else "No QSOs recorded yet.",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                                                LaunchedEffect(filteredQsos.firstOrNull()?.id) {
                                                    if (filteredQsos.isNotEmpty()) {
                                                        listState.animateScrollToItem(0)
                                                    }
                                                }
                                                LazyColumn(
                                                    state = listState,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(if (isLiquidGlass) 0.dp else 8.dp)
                                                ) {
                                                    items(
                                                        count = filteredQsos.size,
                                                        key = { filteredQsos[it].id }
                                                    ) { index ->
                                                        val qso = filteredQsos[index]
                                                        SwipeableQsoRow(
                                                            qso = qso,
                                                            isSelected = qso.id in selectedQsoIds,
                                                            selectionMode = isSelectionMode,
                                                            groupedIndex = index,
                                                            groupedCount = filteredQsos.size,
                                                            onClick = {
                                                                if (isSelectionMode) {
                                                                    selectedQsoIds = if (qso.id in selectedQsoIds) selectedQsoIds - qso.id else selectedQsoIds + qso.id
                                                                } else {
                                                                    onQsoClick(qso)
                                                                }
                                                            },
                                                            onLongClick = {
                                                                selectedQsoIds = selectedQsoIds + qso.id
                                                            },
                                                            onDelete = {
                                                                viewModel.deleteQso(qso)
                                                                scope.launch {
                                                                    val res = snackbarHostState.showSnackbar(
                                                                        message = "Deleted ${qso.callsign}",
                                                                        actionLabel = "Undo",
                                                                        duration = SnackbarDuration.Short
                                                                    )
                                                                    if (res == SnackbarResult.ActionPerformed) {
                                                                        viewModel.restoreQso(qso)
                                                                    }
                                                                }
                                                            },
                                                            modifier = if (isAnimated) Modifier.animateItem() else Modifier
                                                        )
                                                    }
                                                }
                                                
                                                androidx.compose.animation.AnimatedVisibility(
                                                    visible = showScrollToTop,
                                                    enter = fadeIn(),
                                                    exit = fadeOut(),
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(end = 16.dp, bottom = 24.dp)
                                                ) {
                                                    LiquidGlassFab(
                                                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                                    ) {
                                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to top")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (page == 1) {
                                    // Cluster
                                    if (isPremium) {
                                        EmbeddedDxClusterScreen(
                                            viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
                                            operatorCallsign = currentProfile?.callsign ?: "",
                                            animationsEnabled = isAnimated,
                                            loggedQsos = qsos,
                                            myGridSquare = currentProfile?.gridSquare.orEmpty(),
                                            onSpotClick = { spot ->
                                                spotToLog = spot
                                            }
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LiquidGlassButton(
                                                onClick = { showPremiumDialogForFeature = "DX Cluster" },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .widthIn(max = 320.dp)
                                                    .height(52.dp),
                                                shape = androidx.compose.foundation.shape.CircleShape,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "Upgrade to Premium",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                        val contentModifier = if (isTablet) Modifier.widthIn(max = 840.dp).fillMaxHeight() else Modifier.fillMaxSize()
                        
                        Column(modifier = contentModifier) {
                            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                                if (page == 1) {
                                    EmbeddedQsoEditScreen(
                                        viewModel = viewModel,
                                        forceShowMore = false,
                                        bottomSpacerHeight = if (useNavigationRail || isImeVisible) 16.dp else 88.dp,
                                        onSave = { 
                                            viewModel.resetCurrentQso()
                                            scope.launch {
                                                listState.animateScrollToItem(0)
                                            }
                                        }
                                    )
                                } else if (page == 0) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        QsoSearchBar(
                                            criterion = searchCriterion,
                                            onCriterionChange = {
                                                searchCriterion = it
                                                searchQuery = ""
                                                selectedDxcc = "All"
                                                selectedCqZone = "All"
                                                selectedItuZone = "All"
                                                selectedBand = "All"
                                                selectedMode = "All"
                                            },
                                            query = searchQuery,
                                            onQueryChange = { searchQuery = it },
                                            selectedDxcc = selectedDxcc,
                                            onDxccChange = { selectedDxcc = it },
                                            selectedCqZone = selectedCqZone,
                                            onCqZoneChange = { selectedCqZone = it },
                                            selectedItuZone = selectedItuZone,
                                            onItuZoneChange = { selectedItuZone = it },
                                            selectedBand = selectedBand,
                                            onBandChange = { selectedBand = it },
                                            selectedMode = selectedMode,
                                            onModeChange = { selectedMode = it },
                                            onClearSearch = clearSearch
                                        )
                                        val hasActiveFilter = searchQuery.isNotBlank() ||
                                            (searchCriterion == QsoSearchCriterion.DXCC && selectedDxcc.isNotBlank() && selectedDxcc != "All") ||
                                            (searchCriterion == QsoSearchCriterion.CQ_ZONE && selectedCqZone.isNotBlank() && selectedCqZone != "All") ||
                                            (searchCriterion == QsoSearchCriterion.ITU_ZONE && selectedItuZone.isNotBlank() && selectedItuZone != "All") ||
                                            (searchCriterion == QsoSearchCriterion.BAND && selectedBand.isNotBlank() && selectedBand != "All") ||
                                            (searchCriterion == QsoSearchCriterion.MODE && selectedMode.isNotBlank() && selectedMode != "All")
                                        if (!isImporting) {
                                            if (isQrzLogbookSyncConfigured && pendingQrzSyncCount > 0) {
                                                PendingQrzSyncBanner(
                                                    pendingCount = pendingQrzSyncCount,
                                                    isOnline = isOnline,
                                                    isSyncing = isSyncingQrzQueue,
                                                    onSyncNow = {
                                                        viewModel.syncPendingQrzQsos { synced ->
                                                            if (synced > 0) {
                                                                android.widget.Toast.makeText(
                                                                    context,
                                                                    "Synced $synced ${if (synced == 1) "QSO" else "QSOs"} to QRZ.com",
                                                                    android.widget.Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${filteredQsos.size} ${if (filteredQsos.size == 1) "QSO" else "QSOs"}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                                LiquidGlassChip(
                                                    onClick = onStatsClick,
                                                    contentColor = MaterialTheme.colorScheme.primary,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.BarChart,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Stats & Map", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                            if (isSelectionMode) {
                                                BulkSelectionToolbar(
                                                    selectedCount = selectedQsoIds.size,
                                                    totalCount = filteredQsos.size,
                                                    isPremium = isPremium,
                                                    showExportMenu = showBulkExportMenu,
                                                    onToggleExportMenu = { showBulkExportMenu = it },
                                                    onClearSelection = { selectedQsoIds = emptySet() },
                                                    onSelectAllToggle = {
                                                        selectedQsoIds = if (selectedQsoIds.size == filteredQsos.size) {
                                                            emptySet()
                                                        } else {
                                                            filteredQsos.map { it.id }.toSet()
                                                        }
                                                    },
                                                    onExport = { fmt ->
                                                        showBulkExportMenu = false
                                                        if (!isPremium) {
                                                            showPremiumDialogForFeature = "Exporting Logs"
                                                        } else {
                                                            pendingBulkExportFormat = fmt
                                                            pendingBulkExportQsos = filteredQsos.filter { it.id in selectedQsoIds }
                                                            bulkExportLauncher.launch("selected_qsos.$fmt")
                                                        }
                                                    },
                                                    onMoveClick = { showBulkMoveDialog = true },
                                                    onDeleteClick = { showBulkDeleteConfirm = true }
                                                )
                                            }
                                        }
                                        if (isImporting) {
                                            Box(
                                                modifier = Modifier.fillMaxSize().weight(1f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                                    Text("Importing log...", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        } else if (filteredQsos.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .weight(1f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (hasActiveFilter) "No matching QSOs found." else "No QSOs recorded yet.",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                                                LazyColumn(
                                                    state = listState,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                                                    verticalArrangement = Arrangement.spacedBy(if (isLiquidGlass) 0.dp else 8.dp)
                                                ) {
                                                    items(
                                                        count = filteredQsos.size,
                                                        key = { filteredQsos[it].id }
                                                    ) { index ->
                                                        val qso = filteredQsos[index]
                                                        SwipeableQsoRow(
                                                            qso = qso,
                                                            isSelected = qso.id in selectedQsoIds,
                                                            selectionMode = isSelectionMode,
                                                            groupedIndex = index,
                                                            groupedCount = filteredQsos.size,
                                                            onClick = {
                                                                if (isSelectionMode) {
                                                                    selectedQsoIds = if (qso.id in selectedQsoIds) selectedQsoIds - qso.id else selectedQsoIds + qso.id
                                                                } else {
                                                                    onQsoClick(qso)
                                                                }
                                                            },
                                                            onLongClick = {
                                                                selectedQsoIds = selectedQsoIds + qso.id
                                                            },
                                                            onDelete = {
                                                                viewModel.deleteQso(qso)
                                                                scope.launch {
                                                                    val res = snackbarHostState.showSnackbar(
                                                                        message = "Deleted ${qso.callsign}",
                                                                        actionLabel = "Undo",
                                                                        duration = SnackbarDuration.Short
                                                                    )
                                                                    if (res == SnackbarResult.ActionPerformed) {
                                                                        viewModel.restoreQso(qso)
                                                                    }
                                                                }
                                                            },
                                                            modifier = if (isAnimated) Modifier.animateItem() else Modifier
                                                        )
                                                    }
                                                }
                                                
                                                androidx.compose.animation.AnimatedVisibility(
                                                    visible = showScrollToTop,
                                                    enter = fadeIn(),
                                                    exit = fadeOut(),
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(end = 16.dp, bottom = 88.dp)
                                                ) {
                                                    LiquidGlassFab(
                                                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                                    ) {
                                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to top")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (page == 2) {
                                    if (isPremium) {
                                        EmbeddedDxClusterScreen(
                                            viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
                                            operatorCallsign = currentProfile?.callsign ?: "",
                                            animationsEnabled = isAnimated,
                                            loggedQsos = qsos,
                                            myGridSquare = currentProfile?.gridSquare.orEmpty(),
                                            onSpotClick = { spot ->
                                                spotToLog = spot
                                            }
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LiquidGlassButton(
                                                onClick = { showPremiumDialogForFeature = "DX Cluster" },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .widthIn(max = 320.dp)
                                                    .height(52.dp),
                                                shape = androidx.compose.foundation.shape.CircleShape,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "Upgrade to Premium",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } // Row end
            
            if (useNavigationRail && isLiquidGlass) {
                Box(
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    val railAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true
                    LiquidGlassNavigationRail(
                        selectedIndex = pagerState.currentPage,
                        itemsCount = 3,
                        backdrop = contentBackdrop,
                        onTabSelected = { targetPage ->
                            scope.launch {
                                if (railAnimated) pagerState.animateScrollToPage(targetPage)
                                else pagerState.scrollToPage(targetPage)
                            }
                        },
                        pagerPositionProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                        isPagerScrollingProvider = { pagerState.isScrollInProgress },
                        animationsEnabled = railAnimated
                    ) {
                        val railItems = listOf(
                            Pair(Icons.AutoMirrored.Filled.FormatListBulleted, "Recent"),
                            Pair(Icons.Default.Add, "Add QSO"),
                            Pair(if (isPremium) Icons.Default.Language else Icons.Default.Lock, "Cluster")
                        )
                        val colorOverride = com.example.ui.components.liquid.LocalLiquidDockTabColorOverride.current
                        val lensActive = com.example.ui.components.liquid.LocalLiquidDockLensActiveProgress.current
                        railItems.forEachIndexed { idx, (icon, label) ->
                            val isSelected = pagerState.currentPage == idx
                            val targetColor = colorOverride ?: if (isSelected && lensActive < 0.5f) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            val iconTint by if (railAnimated && colorOverride == null) {
                                animateColorAsState(
                                    targetValue = targetColor,
                                    label = "railIconTint"
                                )
                            } else {
                                androidx.compose.runtime.rememberUpdatedState(targetColor)
                            }
                            Box(
                                modifier = Modifier
                                    .size(54.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!isSplitScreen && !useNavigationRail && !isImeVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (isLiquidGlass) 16.dp else 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val dockAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true
                    if (isLiquidGlass) {
                        LiquidGlassBottomDock(
                            selectedTabIndex = pagerState.currentPage,
                            onTabSelected = { targetPage ->
                                scope.launch {
                                    if (dockAnimated) pagerState.animateScrollToPage(targetPage)
                                    else pagerState.scrollToPage(targetPage)
                                }
                            },
                            tabsCount = 3,
                            backdrop = contentBackdrop,
                            pagerPositionProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                            isPagerScrollingProvider = { pagerState.isScrollInProgress },
                            modifier = Modifier
                                .widthIn(min = 256.dp, max = 288.dp)
                                .fillMaxWidth(0.69f)
                        ) {
                            LiquidDockTabItem(
                                selected = pagerState.currentPage == 0,
                                onClick = null,
                                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                label = "Recent",
                                modifier = Modifier.weight(1f),
                                isAnimated = dockAnimated
                            )
                            LiquidDockTabItem(
                                selected = pagerState.currentPage == 1,
                                onClick = null,
                                icon = Icons.Default.Add,
                                label = "Add QSO",
                                iconSize = 24.dp,
                                modifier = Modifier.weight(1f),
                                isAnimated = dockAnimated
                            )
                            LiquidDockTabItem(
                                selected = pagerState.currentPage == 2,
                                onClick = null,
                                icon = if (isPremium) Icons.Default.Language else Icons.Default.Lock,
                                label = "Cluster",
                                modifier = Modifier.weight(1f),
                                isAnimated = dockAnimated
                            )
                        }
                    } else {
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            shadowElevation = 8.dp
                        ) {
                            Box(modifier = Modifier.padding(8.dp)) {
                                val indicatorOffset by if (dockAnimated) {
                                    androidx.compose.animation.core.animateDpAsState(
                                        targetValue = (pagerState.currentPage * 52).dp,
                                        animationSpec = androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
                                        label = "dockIndicatorOffset"
                                    )
                                } else {
                                    androidx.compose.runtime.rememberUpdatedState((pagerState.currentPage * 52).dp)
                                }

                                Box(
                                    modifier = Modifier
                                        .offset(x = indicatorOffset)
                                        .size(48.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )

                                Row(
                                    modifier = Modifier.height(48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DockItem(
                                        selected = pagerState.currentPage == 0,
                                        onClick = { scope.launch { if (dockAnimated) pagerState.animateScrollToPage(0) else pagerState.scrollToPage(0) } },
                                        icon = Icons.Default.List,
                                        label = "Recent",
                                        modifier = Modifier.width(48.dp),
                                        isAnimated = dockAnimated
                                    )
                                    DockItem(
                                        selected = pagerState.currentPage == 1,
                                        onClick = { scope.launch { if (dockAnimated) pagerState.animateScrollToPage(1) else pagerState.scrollToPage(1) } },
                                        icon = Icons.Default.Add,
                                        label = "Add",
                                        modifier = Modifier.width(48.dp),
                                        isAnimated = dockAnimated
                                    )
                                    DockItem(
                                        selected = pagerState.currentPage == 2,
                                        onClick = {
                                            scope.launch { if (dockAnimated) pagerState.animateScrollToPage(2) else pagerState.scrollToPage(2) }
                                        },
                                        icon = Icons.Default.Language,
                                        label = "Cluster",
                                        modifier = Modifier.width(48.dp),
                                        isAnimated = dockAnimated,
                                        isLocked = !isPremium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .padding(bottom = if (!isSplitScreen && !useNavigationRail && !isImeVisible) 108.dp else 16.dp)
                .zIndex(15f)
        )

        if (showBulkDeleteConfirm && selectedQsoIds.isNotEmpty()) {
            val count = selectedQsoIds.size
            val toDelete = qsos.filter { it.id in selectedQsoIds }
            val performDelete: () -> Unit = {
                showBulkDeleteConfirm = false
                selectedQsoIds = emptySet()
                viewModel.deleteQsosByIds(toDelete.map { it.id })
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "Deleted $count QSO${if (count == 1) "" else "s"}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreQsos(toDelete)
                    }
                }
            }
            if (isLiquidGlass) {
                com.example.ui.components.ios.IosAlertDialog(
                    onDismissRequest = { showBulkDeleteConfirm = false },
                    title = "Delete $count QSO${if (count == 1) "" else "s"}?",
                    message = "Selected QSOs will be removed from this log.",
                    confirmText = "Delete",
                    confirmDestructive = true,
                    onConfirm = performDelete,
                    dismissText = "Cancel",
                    onDismiss = { showBulkDeleteConfirm = false }
                )
            } else {
                AlertDialog(
                    onDismissRequest = { showBulkDeleteConfirm = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    title = { Text("Delete $count QSO${if (count == 1) "" else "s"}?") },
                    text = { Text("Selected QSOs will be removed from this log.") },
                    confirmButton = {
                        LiquidGlassTextButton(onClick = performDelete) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        LiquidGlassTextButton(onClick = { showBulkDeleteConfirm = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }

        if (showBulkMoveDialog && selectedQsoIds.isNotEmpty()) {
            val targets = allProfiles.filterIndexed { idx, p ->
                p.id != currentProfile?.id && (idx < 2 || isPremium)
            }
            AlertDialog(
                onDismissRequest = { showBulkMoveDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                title = { Text("Move ${selectedQsoIds.size} QSO(s) to Log") },
                text = {
                    if (targets.isEmpty()) {
                        Text("No other unlocked log profiles are available.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            targets.forEach { target ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val ids = selectedQsoIds.toList()
                                            viewModel.moveQsosToProfile(ids, target.id)
                                            selectedQsoIds = emptySet()
                                            showBulkMoveDialog = false
                                            android.widget.Toast.makeText(
                                                context,
                                                "Moved ${ids.size} QSO(s) to ${target.logName}.",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(target.logName, fontWeight = FontWeight.SemiBold)
                                        if (target.callsign.isNotBlank()) {
                                            Text(
                                                target.callsign,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    LiquidGlassTextButton(onClick = { showBulkMoveDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Overlays over the whole scaffold content but inside Scaffold
        if (showPremiumDialogForFeature != null) {
                PremiumUpgradeDialog(
                    onDismissRequest = { showPremiumDialogForFeature = null },
                    onUpgradeSuccess = {
                        viewModel.unlockAllPremiumFeatures()
                        com.example.ui.components.PremiumToastHelper.showWelcomePremium(context)
                        showPremiumDialogForFeature = null
                    },
                    featureTitle = showPremiumDialogForFeature
                )
            }
        } // Scaffold end

        // Render DxSpotLogPage outside Scaffold so it slides cleanly over the TopAppBar and dock.
        if (!isSplitScreen) {
            androidx.compose.animation.AnimatedVisibility(
                visible = spotToLog != null,
                enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
                exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier.fillMaxSize().zIndex(20f)
            ) {
                activeSpot?.let { spot ->
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        DxSpotLogPage(
                            spot = spot,
                            viewModel = viewModel,
                            onDismiss = { spotToLog = null },
                            onSaved = {
                                val call = spot.dxCall?.removeSuffix("-@") ?: ""
                                android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                                spotToLog = null
                            }
                        )
                    }
                }
            }
        }
    } // BoxWithConstraints end
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SwipeableQsoRow(
    qso: Qso,
    isSelected: Boolean,
    selectionMode: Boolean,
    groupedIndex: Int,
    groupedCount: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectionMode) {
        QsoItemCard(
            qso = qso,
            onClick = onClick,
            onLongClick = onLongClick,
            isSelected = isSelected,
            selectionMode = true,
            groupedIndex = groupedIndex,
            groupedCount = groupedCount,
            modifier = modifier
        )
        return
    }
    val currentOnDelete by androidx.compose.runtime.rememberUpdatedState(onDelete)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) {
                currentOnDelete()
                true
            } else {
                false
            }
        },
        positionalThreshold = { it * 0.45f }
    )
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        backgroundContent = {
            val isTriggered = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(
                        if (LocalLiquidGlassEnabled.current) {
                            iosInsetGroupedListShape(groupedIndex, groupedCount, cornerRadius = 20.dp)
                        } else {
                            RoundedCornerShape(16.dp)
                        }
                    )
                    .background(
                        if (isTriggered) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.errorContainer
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete QSO",
                    tint = if (isTriggered) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
                )
            }
        },
        content = {
            QsoItemCard(
                qso = qso,
                onClick = onClick,
                onLongClick = onLongClick,
                isSelected = false,
                selectionMode = false,
                groupedIndex = groupedIndex,
                groupedCount = groupedCount
            )
        }
    )
}

@Composable
private fun BulkSelectionToolbar(
    selectedCount: Int,
    totalCount: Int,
    isPremium: Boolean,
    showExportMenu: Boolean,
    onToggleExportMenu: (Boolean) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAllToggle: () -> Unit,
    onExport: (String) -> Unit,
    onMoveClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassIconButton(onClick = onClearSelection) {
                    Icon(Icons.Default.Close, contentDescription = "Exit selection")
                }
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassIconButton(onClick = onSelectAllToggle) {
                    Icon(
                        Icons.Default.SelectAll,
                        contentDescription = if (selectedCount == totalCount) "Clear all" else "Select all"
                    )
                }
                Box {
                    LiquidGlassIconButton(onClick = { onToggleExportMenu(true) }) {
                        Icon(Icons.Default.FileDownload, contentDescription = "Export selected")
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { onToggleExportMenu(false) },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isPremium) "Export ADI" else "Export ADI (Premium)") },
                            onClick = { onExport("adi") }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isPremium) "Export CSV" else "Export CSV (Premium)") },
                            onClick = { onExport("csv") }
                        )
                    }
                }
                LiquidGlassIconButton(onClick = onMoveClick) {
                    Icon(Icons.Default.DriveFileMove, contentDescription = "Move selected")
                }
                LiquidGlassIconButton(onClick = onDeleteClick) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete selected",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QsoItemCard(
    qso: Qso,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    groupedIndex: Int = 0,
    groupedCount: Int = 1
) {
    if (LocalLiquidGlassEnabled.current) {
        val rowShape = iosInsetGroupedListShape(groupedIndex, groupedCount, cornerRadius = 20.dp)
        val bg = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            IosTokens.listRowBackground
        }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(rowShape)
                .background(bg, rowShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        modifier = Modifier.padding(end = 8.dp).size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = qso.callsign.ifEmpty { "UNKNOWN" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp),
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val details = listOf(
                        qso.frequency.ifEmpty { "-" },
                        qso.mode.ifEmpty { "-" },
                        "${qso.rstSent.ifEmpty { "-" }}/${qso.rstReceived.ifEmpty { "-" }}"
                    ).joinToString(" • ")
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val flag = getFlagEmojiForCountry(qso.country)
                    val displayCountry = if (flag.isNotEmpty()) "$flag ${qso.country}" else qso.country.ifEmpty { "Unknown" }
                    Text(
                        text = displayCountry,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp),
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                    val dateFormat = remember {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = java.util.TimeZone.getTimeZone("UTC")
                        }
                    }
                    val timeFormat = remember {
                        SimpleDateFormat("HH:mm", Locale.US).apply {
                            timeZone = java.util.TimeZone.getTimeZone("UTC")
                        }
                    }
                    val dateObj = Date(qso.startDate)
                    Text(
                        text = "${dateFormat.format(dateObj)} • ${timeFormat.format(dateObj)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp),
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (groupedIndex < groupedCount - 1) {
                IosCardHorizontalDivider(startIndent = 16.dp, endIndent = 0.dp)
            }
        }
        return
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.padding(end = 8.dp).size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = qso.callsign.ifEmpty { "UNKNOWN" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                val details = listOf(
                    qso.frequency.ifEmpty { "-" },
                    qso.mode.ifEmpty { "-" },
                    "${qso.rstSent.ifEmpty { "-" }}/${qso.rstReceived.ifEmpty { "-" }}"
                ).joinToString(" • ")
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    softWrap = true
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val flag = getFlagEmojiForCountry(qso.country)
                val displayCountry = if (flag.isNotEmpty()) "$flag ${qso.country}" else qso.country.ifEmpty { "Unknown" }
                Text(
                    text = displayCountry,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
                
                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                val dateStr = dateFormat.format(Date(qso.startDate))
                val timeStr = timeFormat.format(Date(qso.startDate))
                
                Text(
                    text = "$dateStr • $timeStr",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
        }
    }
}

fun getFlagEmojiForCountry(countryName: String): String {
    val isoCountries = Locale.getISOCountries()
    for (countryCode in isoCountries) {
        val locale = java.util.Locale.Builder().setRegion(countryCode).build()
        if (locale.getDisplayCountry(Locale.ENGLISH).equals(countryName, ignoreCase = true) ||
            locale.displayCountry.equals(countryName, ignoreCase = true)
        ) {
            val flagOffset = 0x1F1E6
            val asciiOffset = 0x41
            val firstChar = Character.codePointAt(countryCode, 0) - asciiOffset + flagOffset
            val secondChar = Character.codePointAt(countryCode, 1) - asciiOffset + flagOffset
            return String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
        }
    }
    
    val manualMappings = mapOf(
        "united states" to "US",
        "united states of america" to "US",
        "usa" to "US",
        "united kingdom" to "GB",
        "england" to "GB",
        "wales" to "GB",
        "scotland" to "GB",
        "northern ireland" to "GB",
        "russia" to "RU",
        "asiatic russia" to "RU",
        "european russia" to "RU",
        "kaliningrad" to "RU",
        "franz josef land" to "RU",
        "spain" to "ES",
        "balearic is." to "ES",
        "ceuta & melilla" to "ES",
        "canary islands" to "IC",
        "canary is." to "IC",
        "italy" to "IT",
        "sardinia" to "IT",
        "sicily" to "IT",
        "germany" to "DE",
        "fed. rep. of germany" to "DE",
        "france" to "FR",
        "corsica" to "FR",
        "japan" to "JP",
        "ogasawara" to "JP",
        "minami torishima" to "JP",
        "brazil" to "BR",
        "fernando de noronha" to "BR",
        "canada" to "CA",
        "sable i." to "CA",
        "st. paul i." to "CA",
        "australia" to "AU",
        "lord howe i." to "AU",
        "macquarie i." to "AU",
        "india" to "IN",
        "andaman & nicobar is." to "IN",
        "lakshadweep is." to "IN",
        "south africa" to "ZA",
        "czech republic" to "CZ",
        "czechia" to "CZ",
        "slovak republic" to "SK",
        "slovakia" to "SK",
        "netherlands" to "NL",
        "south korea" to "KR",
        "republic of korea" to "KR",
        "north korea" to "KP",
        "china" to "CN",
        "peoples rep. of china" to "CN",
        "taiwan" to "TW",
        "pratas i." to "TW",
        "hong kong" to "HK",
        "macao" to "MO",
        "alaska" to "US",
        "hawaii" to "US",
        "puerto rico" to "PR",
        "virgin is." to "VI",
        "british virgin is." to "VG",
        "cayman is." to "KY",
        "turks & caicos is." to "TC",
        "falkland is." to "FK",
        "marshall is." to "MH",
        "solomon is." to "SB",
        "mariana is." to "MP",
        "cook is." to "CK",
        "north cook is." to "CK",
        "south cook is." to "CK",
        "american samoa" to "AS",
        "madeira is." to "PT",
        "azores" to "PT",
        "aland is." to "AX",
        "market reef" to "AX",
        "faroe is." to "FO",
        "svalbard" to "SJ",
        "jan mayen" to "NO",
        "poland" to "PL",
        "switzerland" to "CH",
        "belgium" to "BE",
        "austria" to "AT",
        "portugal" to "PT",
        "greece" to "GR",
        "crete" to "GR",
        "dodecanese" to "GR",
        "mount athos" to "GR",
        "ireland" to "IE",
        "denmark" to "DK",
        "sweden" to "SE",
        "norway" to "NO",
        "finland" to "FI",
        "romania" to "RO",
        "bulgaria" to "BG",
        "hungary" to "HU",
        "croatia" to "HR",
        "serbia" to "RS",
        "slovenia" to "SI",
        "bosnia-herzegovina" to "BA",
        "north macedonia" to "MK",
        "montenegro" to "ME",
        "kosovo" to "XK",
        "turkey" to "TR",
        "turkiye" to "TR",
        "türkiye" to "TR",
        "cote d'ivoire" to "CI",
        "eswatini" to "SZ",
        "the gambia" to "GM",
        "cape verde" to "CV",
        "republic of the congo" to "CG",
        "democratic republic of the congo" to "CD",
        "central africa" to "CF",
        "sao tome & principe" to "ST",
        "curacao" to "CW",
        "sint maarten" to "SX",
        "saint barthelemy" to "BL",
        "st. kitts & nevis" to "KN",
        "st. lucia" to "LC",
        "st. vincent" to "VC",
        "st. pierre & miquelon" to "PM",
        "st. helena" to "SH",
        "vatican" to "VA",
        "east malaysia" to "MY",
        "west malaysia" to "MY",
        "brunei darussalam" to "BN",
        "timor-leste" to "TL",
        "new zealand" to "NZ",
        "argentina" to "AR",
        "chile" to "CL",
        "easter i." to "CL",
        "mexico" to "MX"
    )
    val code = manualMappings[countryName.lowercase()]
    if (code != null) {
        val flagOffset = 0x1F1E6
        val asciiOffset = 0x41
        val firstChar = Character.codePointAt(code, 0) - asciiOffset + flagOffset
        val secondChar = Character.codePointAt(code, 1) - asciiOffset + flagOffset
        return String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
    }
    return ""
}

@Composable
fun LiquidDockTabItem(
    selected: Boolean,
    onClick: (() -> Unit)? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp,
    isAnimated: Boolean = true
) {
    val colorOverride = com.example.ui.components.liquid.LocalLiquidDockTabColorOverride.current
    val lensActiveProgress = com.example.ui.components.liquid.LocalLiquidDockLensActiveProgress.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val neutralColor = MaterialTheme.colorScheme.onSurface
    val contentColor = if (colorOverride != null) {
        colorOverride
    } else {
        val baseSelectedColor = if (selected) {
            androidx.compose.ui.graphics.lerp(primaryColor, neutralColor, lensActiveProgress)
        } else {
            neutralColor
        }
        val animatedBase by if (isAnimated && lensActiveProgress < 0.01f) {
            androidx.compose.animation.animateColorAsState(
                targetValue = baseSelectedColor,
                label = "liquidDockContentColor"
            )
        } else {
            androidx.compose.runtime.rememberUpdatedState(baseSelectedColor)
        }
        animatedBase
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(androidx.compose.foundation.shape.CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
    ) {
        Box(
            modifier = Modifier.height(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
        Text(
            text = label,
            color = contentColor,
            fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp),
            lineHeight = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun DockItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    isAnimated: Boolean = true,
    isLocked: Boolean = false
) {
    val targetContentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val contentColor by if (isAnimated) {
        androidx.compose.animation.animateColorAsState(
            targetValue = targetContentColor,
            label = "contentColor"
        )
    } else {
        androidx.compose.runtime.rememberUpdatedState(targetContentColor)
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(24.dp))
            if (isLocked) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(12.dp).offset(x = 6.dp, y = (-2).dp)
                )
            }
        }
    }
}

enum class QsoSearchCriterion(val displayName: String) {
    CALLSIGN("Callsign"),
    FREQUENCY("Frequency"),
    BAND("Band"),
    MODE("Mode"),
    RST_SENT("RST Sent"),
    RST_RECEIVED("RST Received"),
    RST_SENT_AND_RECEIVED("RST Sent & Received"),
    GRID_SQUARE("Grid Square"),
    DXCC("DXCC"),
    CQ_ZONE("CQ Zone"),
    ITU_ZONE("ITU Zone"),
    COMMENTS("Comments")
}

fun filterRstSearchInput(input: String): String {
    val sb = StringBuilder()
    var hasSign = false
    for (ch in input) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if ((ch == '+' || ch == '-') && !hasSign) {
            sb.append(ch)
            hasSign = true
        }
    }
    return sb.toString()
}

fun filterGridSquareSearchInput(input: String): String {
    return input.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }.take(8)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QsoSearchBar(
    criterion: QsoSearchCriterion,
    onCriterionChange: (QsoSearchCriterion) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    selectedDxcc: String,
    onDxccChange: (String) -> Unit,
    selectedCqZone: String,
    onCqZoneChange: (String) -> Unit,
    selectedItuZone: String,
    onItuZoneChange: (String) -> Unit,
    selectedBand: String,
    onBandChange: (String) -> Unit,
    selectedMode: String,
    onModeChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    var criterionExpanded by remember { mutableStateOf(false) }

    val isSearchUsed = when (criterion) {
        QsoSearchCriterion.DXCC -> selectedDxcc.isNotBlank() && selectedDxcc != "All"
        QsoSearchCriterion.CQ_ZONE -> selectedCqZone.isNotBlank() && selectedCqZone != "All"
        QsoSearchCriterion.ITU_ZONE -> selectedItuZone.isNotBlank() && selectedItuZone != "All"
        QsoSearchCriterion.BAND -> selectedBand.isNotBlank() && selectedBand != "All"
        QsoSearchCriterion.MODE -> selectedMode.isNotBlank() && selectedMode != "All"
        else -> query.isNotBlank()
    }

    if (LocalLiquidGlassEnabled.current) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IosFormCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Criterion popup menu matching QsoSearchBarView in QsoListView.swift
                    var criterionAnchorBounds by remember { mutableStateOf<Rect?>(null) }
                    Box(
                        modifier = Modifier
                            .width(138.dp)
                            .onGloballyPositioned { coords ->
                                criterionAnchorBounds = coords.boundsInRoot()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { criterionExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = criterion.displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp)
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        val critSections = remember {
                            listOf(
                                IosPopupMenuSection(
                                    items = QsoSearchCriterion.values().map {
                                        IosPopupMenuItem(id = it.name, title = it.displayName)
                                    }
                                )
                            )
                        }
                        IosLiquidGlassPopupMenu(
                            expanded = criterionExpanded,
                            onDismissRequest = { criterionExpanded = false },
                            sections = critSections,
                            selectedId = criterion.name,
                            onSelect = { id ->
                                QsoSearchCriterion.values().firstOrNull { it.name == id }?.let {
                                    onCriterionChange(it)
                                }
                            },
                            anchorBoundsInRoot = criterionAnchorBounds
                        )
                    }

                    IosCardVerticalDivider(height = 24.dp)

                    // Right: Filter popup menu or borderless iOS search input
                    when (criterion) {
                        QsoSearchCriterion.DXCC -> {
                            var expanded by remember { mutableStateOf(false) }
                            var anchorBounds by remember { mutableStateOf<Rect?>(null) }
                            val entities = remember { listOf("All") + com.example.network.getAllDxccEntityNames() }
                            val active = selectedDxcc.ifBlank { "All" }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coords ->
                                        anchorBounds = coords.boundsInRoot()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { expanded = true }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (active == "All") "All DXCC" else active,
                                        color = if (active == "All") IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IosLiquidGlassPopupMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    options = entities,
                                    selectedId = active,
                                    onSelect = onDxccChange,
                                    alignEnd = true,
                                    anchorBoundsInRoot = anchorBounds
                                )
                            }
                        }
                        QsoSearchCriterion.CQ_ZONE -> {
                            var expanded by remember { mutableStateOf(false) }
                            var anchorBounds by remember { mutableStateOf<Rect?>(null) }
                            val zones = remember {
                                listOf(IosPopupMenuSection(items = (listOf("All") + (1..40).map { it.toString() }).map {
                                    IosPopupMenuItem(id = it, title = if (it == "All") "All" else "Zone $it")
                                }))
                            }
                            val active = selectedCqZone.ifBlank { "All" }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coords ->
                                        anchorBounds = coords.boundsInRoot()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { expanded = true }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (active == "All") "All Zones" else "Zone $active",
                                        color = if (active == "All") IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IosLiquidGlassPopupMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    sections = zones,
                                    selectedId = active,
                                    onSelect = onCqZoneChange,
                                    alignEnd = true,
                                    anchorBoundsInRoot = anchorBounds
                                )
                            }
                        }
                        QsoSearchCriterion.ITU_ZONE -> {
                            var expanded by remember { mutableStateOf(false) }
                            var anchorBounds by remember { mutableStateOf<Rect?>(null) }
                            val zones = remember {
                                listOf(IosPopupMenuSection(items = (listOf("All") + (1..90).map { it.toString() }).map {
                                    IosPopupMenuItem(id = it, title = if (it == "All") "All" else "Zone $it")
                                }))
                            }
                            val active = selectedItuZone.ifBlank { "All" }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coords ->
                                        anchorBounds = coords.boundsInRoot()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { expanded = true }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (active == "All") "All Zones" else "Zone $active",
                                        color = if (active == "All") IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IosLiquidGlassPopupMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    sections = zones,
                                    selectedId = active,
                                    onSelect = onItuZoneChange,
                                    alignEnd = true,
                                    anchorBoundsInRoot = anchorBounds
                                )
                            }
                        }
                        QsoSearchCriterion.BAND -> {
                            var expanded by remember { mutableStateOf(false) }
                            var anchorBounds by remember { mutableStateOf<Rect?>(null) }
                            val bands = remember {
                                listOf("All", "2200m", "630m", "160m", "80m", "60m", "40m", "30m", "20m", "17m", "15m", "12m", "10m", "8m", "6m", "4m", "2m", "1.25m", "70cm", "33cm", "23cm", "13cm", "9cm", "5cm", "3cm", "1.2cm", "6mm", "4mm", "2.5mm", "2mm", "1mm", "submm")
                            }
                            val active = selectedBand.ifBlank { "All" }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coords ->
                                        anchorBounds = coords.boundsInRoot()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { expanded = true }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (active == "All") "All Bands" else active,
                                        color = if (active == "All") IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IosLiquidGlassPopupMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    options = bands,
                                    selectedId = active,
                                    onSelect = onBandChange,
                                    alignEnd = true,
                                    anchorBoundsInRoot = anchorBounds
                                )
                            }
                        }
                        QsoSearchCriterion.MODE -> {
                            var expanded by remember { mutableStateOf(false) }
                            var anchorBounds by remember { mutableStateOf<Rect?>(null) }
                            val modes = remember { listOf("All") + com.example.util.ModeUtils.SUPPORTED_MODES }
                            val active = selectedMode.ifBlank { "All" }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coords ->
                                        anchorBounds = coords.boundsInRoot()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { expanded = true }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (active == "All") "All Modes" else active,
                                        color = if (active == "All") IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IosLiquidGlassPopupMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    options = modes,
                                    selectedId = active,
                                    onSelect = onModeChange,
                                    alignEnd = true,
                                    anchorBoundsInRoot = anchorBounds
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = IosTokens.placeholder,
                                    modifier = Modifier.size(18.dp)
                                )
                                IosBorderlessTextField(
                                    value = query,
                                    onValueChange = { input ->
                                        val filtered = when (criterion) {
                                            QsoSearchCriterion.RST_SENT,
                                            QsoSearchCriterion.RST_RECEIVED,
                                            QsoSearchCriterion.RST_SENT_AND_RECEIVED -> filterRstSearchInput(input)
                                            QsoSearchCriterion.GRID_SQUARE -> filterGridSquareSearchInput(input).uppercase()
                                            else -> input
                                        }
                                        onQueryChange(filtered)
                                    },
                                    placeholder = "Search...",
                                    keyboardOptions = when (criterion) {
                                        QsoSearchCriterion.FREQUENCY -> androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                                        QsoSearchCriterion.GRID_SQUARE,
                                        QsoSearchCriterion.CALLSIGN -> androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters)
                                        else -> androidx.compose.foundation.text.KeyboardOptions.Default
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (query.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Default.Cancel,
                                        contentDescription = "Clear",
                                        tint = IosTokens.placeholder,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onQueryChange("") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isSearchUsed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(IosTokens.listRowBackground)
                        .clickable(onClick = onClearSearch)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Clear Search",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val stackSearchInputs = maxWidth < 340.dp
        val criterionPicker: @Composable (Modifier) -> Unit = { pickerModifier ->
            ExposedDropdownMenuBox(
                expanded = criterionExpanded,
                onExpandedChange = { criterionExpanded = it },
                modifier = pickerModifier
            ) {
                OutlinedTextField(
                    value = criterion.displayName,
                    onValueChange = {},
                    readOnly = true,
                    label = {
                        Text(
                            "Search by",
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = criterionExpanded) },
                    singleLine = true,
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    expanded = criterionExpanded,
                    onDismissRequest = { criterionExpanded = false },
                    modifier = Modifier
                        .exposedDropdownSize(matchAnchorWidth = false)
                        .widthIn(min = 200.dp)
                        .heightIn(max = (48 * 6).dp)
                ) {
                    QsoSearchCriterion.values().forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.displayName) },
                            onClick = {
                                onCriterionChange(c)
                                criterionExpanded = false
                            }
                        )
                    }
                }
            }
        }

        val secondaryInput: @Composable (Modifier) -> Unit = { inputModifier ->
            when (criterion) {
                QsoSearchCriterion.DXCC -> {
                    var dxccExpanded by remember { mutableStateOf(false) }
                    val entities = remember { listOf("All") + com.example.network.getAllDxccEntityNames() }
                    ExposedDropdownMenuBox(
                        expanded = dxccExpanded,
                        onExpandedChange = { dxccExpanded = it },
                        modifier = inputModifier
                    ) {
                        OutlinedTextField(
                            value = if (selectedDxcc.isBlank()) "All" else selectedDxcc,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("DXCC Entity", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dxccExpanded) },
                            singleLine = true,
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            expanded = dxccExpanded,
                            onDismissRequest = { dxccExpanded = false },
                            modifier = Modifier
                                .exposedDropdownSize(matchAnchorWidth = false)
                                .widthIn(min = 220.dp)
                                .heightIn(max = (48 * 6).dp)
                        ) {
                            entities.forEach { entity ->
                                DropdownMenuItem(
                                    text = { Text(entity) },
                                    onClick = {
                                        onDxccChange(entity)
                                        dxccExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                QsoSearchCriterion.CQ_ZONE -> {
                    var cqExpanded by remember { mutableStateOf(false) }
                    val zones = remember { listOf("All") + (1..40).map { it.toString() } }
                    ExposedDropdownMenuBox(
                        expanded = cqExpanded,
                        onExpandedChange = { cqExpanded = it },
                        modifier = inputModifier
                    ) {
                        OutlinedTextField(
                            value = if (selectedCqZone.isBlank()) "All" else if (selectedCqZone == "All") "All" else "Zone $selectedCqZone",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("CQ Zone", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cqExpanded) },
                            singleLine = true,
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            expanded = cqExpanded,
                            onDismissRequest = { cqExpanded = false },
                            modifier = Modifier
                                .exposedDropdownSize(matchAnchorWidth = true)
                                .heightIn(max = (48 * 6).dp)
                        ) {
                            zones.forEach { zone ->
                                DropdownMenuItem(
                                    text = { Text(if (zone == "All") "All" else "Zone $zone") },
                                    onClick = {
                                        onCqZoneChange(zone)
                                        cqExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                QsoSearchCriterion.ITU_ZONE -> {
                    var ituExpanded by remember { mutableStateOf(false) }
                    val zones = remember { listOf("All") + (1..90).map { it.toString() } }
                    ExposedDropdownMenuBox(
                        expanded = ituExpanded,
                        onExpandedChange = { ituExpanded = it },
                        modifier = inputModifier
                    ) {
                        OutlinedTextField(
                            value = if (selectedItuZone.isBlank()) "All" else if (selectedItuZone == "All") "All" else "Zone $selectedItuZone",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("ITU Zone", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ituExpanded) },
                            singleLine = true,
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            expanded = ituExpanded,
                            onDismissRequest = { ituExpanded = false },
                            modifier = Modifier
                                .exposedDropdownSize(matchAnchorWidth = true)
                                .heightIn(max = (48 * 6).dp)
                        ) {
                            zones.forEach { zone ->
                                DropdownMenuItem(
                                    text = { Text(if (zone == "All") "All" else "Zone $zone") },
                                    onClick = {
                                        onItuZoneChange(zone)
                                        ituExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                QsoSearchCriterion.BAND -> {
                    var bandExpanded by remember { mutableStateOf(false) }
                    val bands = remember {
                        listOf("All", "2200m", "630m", "160m", "80m", "60m", "40m", "30m", "20m", "17m", "15m", "12m", "10m", "8m", "6m", "4m", "2m", "1.25m", "70cm", "33cm", "23cm", "13cm", "9cm", "5cm", "3cm", "1.2cm", "6mm", "4mm", "2.5mm", "2mm", "1mm", "submm")
                    }
                    ExposedDropdownMenuBox(
                        expanded = bandExpanded,
                        onExpandedChange = { bandExpanded = it },
                        modifier = inputModifier
                    ) {
                        OutlinedTextField(
                            value = if (selectedBand.isBlank()) "All" else selectedBand,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Band", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bandExpanded) },
                            singleLine = true,
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            expanded = bandExpanded,
                            onDismissRequest = { bandExpanded = false },
                            modifier = Modifier
                                .exposedDropdownSize(matchAnchorWidth = false)
                                .widthIn(min = 200.dp)
                                .heightIn(max = (48 * 6).dp)
                        ) {
                            bands.forEach { b ->
                                DropdownMenuItem(
                                    text = { Text(b) },
                                    onClick = {
                                        onBandChange(b)
                                        bandExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                QsoSearchCriterion.MODE -> {
                    var modeExpanded by remember { mutableStateOf(false) }
                    val modes = remember { listOf("All") + com.example.util.ModeUtils.SUPPORTED_MODES }
                    ExposedDropdownMenuBox(
                        expanded = modeExpanded,
                        onExpandedChange = { modeExpanded = it },
                        modifier = inputModifier
                    ) {
                        OutlinedTextField(
                            value = if (selectedMode.isBlank()) "All" else selectedMode,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mode", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeExpanded) },
                            singleLine = true,
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            expanded = modeExpanded,
                            onDismissRequest = { modeExpanded = false },
                            modifier = Modifier
                                .exposedDropdownSize(matchAnchorWidth = false)
                                .widthIn(min = 200.dp)
                                .heightIn(max = (48 * 6).dp)
                        ) {
                            modes.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m) },
                                    onClick = {
                                        onModeChange(m)
                                        modeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                else -> {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { input ->
                            val filtered = when (criterion) {
                                QsoSearchCriterion.RST_SENT,
                                QsoSearchCriterion.RST_RECEIVED,
                                QsoSearchCriterion.RST_SENT_AND_RECEIVED -> filterRstSearchInput(input)
                                QsoSearchCriterion.GRID_SQUARE -> filterGridSquareSearchInput(input)
                                else -> input
                            }
                            onQueryChange(filtered)
                        },
                        modifier = inputModifier,
                        label = { Text("Search", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        keyboardOptions = when (criterion) {
                            QsoSearchCriterion.FREQUENCY -> androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                            QsoSearchCriterion.RST_SENT,
                            QsoSearchCriterion.RST_RECEIVED,
                            QsoSearchCriterion.RST_SENT_AND_RECEIVED -> androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Text)
                            QsoSearchCriterion.GRID_SQUARE,
                            QsoSearchCriterion.CALLSIGN -> androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters)
                            else -> androidx.compose.foundation.text.KeyboardOptions.Default
                        },
                        singleLine = true
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (stackSearchInputs) {
                criterionPicker(Modifier.fillMaxWidth())
                secondaryInput(Modifier.fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    criterionPicker(Modifier.weight(1.05f))
                    secondaryInput(Modifier.weight(1.25f))
                }
            }

            if (isSearchUsed) {
                LiquidGlassOutlinedButton(
                    onClick = onClearSearch,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Search")
                }
            }
        }
    }
}

@Composable
private fun UtcClockChip(compact: Boolean = false) {
    var utcTime by remember { mutableStateOf("") }
    val formatter = remember {
        SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            utcTime = formatter.format(Date())
            kotlinx.coroutines.delay(1000L)
        }
    }
    if (utcTime.isNotEmpty()) {
        if (LocalLiquidGlassEnabled.current) {
            LiquidGlassChip(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(horizontal = if (compact) 8.dp else 11.dp, vertical = 5.dp),
                modifier = Modifier.padding(end = if (compact) 4.dp else 6.dp)
            ) {
                Text(
                    text = utcTime,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(end = if (compact) 2.dp else 4.dp)
            ) {
                Text(
                    text = utcTime,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = if (compact) 7.dp else 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun PendingQrzSyncBanner(
    pendingCount: Int,
    isOnline: Boolean,
    isSyncing: Boolean,
    onSyncNow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isOnline) Icons.Default.Sync else Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isOnline) {
                        "$pendingCount ${if (pendingCount == 1) "QSO" else "QSOs"} pending QRZ.com sync"
                    } else {
                        "$pendingCount ${if (pendingCount == 1) "QSO" else "QSOs"} waiting for internet to sync to QRZ.com"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            if (isOnline) {
                LiquidGlassTextButton(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Sync Now", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
