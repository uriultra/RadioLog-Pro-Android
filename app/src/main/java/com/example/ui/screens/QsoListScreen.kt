@file:Suppress("DEPRECATION")
package com.example.ui.screens

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.PremiumUpgradeDialog
import com.example.ui.components.PremiumLockedContainer
import com.example.data.AppSettings
import androidx.activity.compose.BackHandler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QsoListScreen(
    viewModel: QsoViewModel,
    onAddClick: () -> Unit,
    onQsoClick: (Qso) -> Unit,
    onSettingsClick: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val qsos by viewModel.qsos.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    val isPremium = settings?.isPremium == true
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    var spotToLog by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
    var activeSpot by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
    androidx.compose.runtime.LaunchedEffect(spotToLog) {
        if (spotToLog != null) {
            activeSpot = spotToLog
        }
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showPremiumDialogForFeature by remember { mutableStateOf<String?>(null) }
    
    val isAnimated = settings?.animationsEnabled != false

    // BackHandler when saving a QSO from cluster: take user back to the cluster
    BackHandler(enabled = spotToLog != null) {
        spotToLog = null
    }

    // BackHandler when on cluster or recent qsos pages: take user to Add QSO page
    BackHandler(enabled = spotToLog == null && pagerState.currentPage != 1) {
        scope.launch {
            if (isAnimated) {
                pagerState.animateScrollToPage(1)
            } else {
                pagerState.scrollToPage(1)
            }
        }
    }
    
    val listState = rememberLazyListState()
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    val filteredQsos = remember(qsos, searchQuery) {
        if (searchQuery.isBlank()) {
            qsos
        } else {
            val q = searchQuery.lowercase()
            qsos.filter {
                it.callsign.lowercase().contains(q) ||
                it.frequency.lowercase().contains(q) ||
                it.band.lowercase().contains(q) ||
                it.mode.lowercase().contains(q) ||
                it.operatorName.lowercase().contains(q) ||
                it.country.lowercase().contains(q) ||
                it.comment.lowercase().contains(q)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val minDimension = minOf(maxWidth, maxHeight)
        val maxDimension = maxOf(maxWidth, maxHeight)
        val isFoldableLargeScreen = minDimension >= 540.dp && (maxDimension < 1000.dp || (maxDimension.value / minDimension.value) <= 1.45f)
        val isTablet = maxWidth >= 600.dp || isFoldableLargeScreen
        val isLandscape = maxWidth > maxHeight
        val isSplitScreen = isFoldableLargeScreen || (isTablet && isLandscape)
        val isLargeTablet = maxDimension >= 1000.dp
        
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(text = "RadioLog Pro", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = onSettingsClick) {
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
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (isTablet && !isSplitScreen) {
                    NavigationRail(
                        modifier = Modifier.padding(top = 8.dp),
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        val isAnimated = settings?.animationsEnabled != false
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
                            HorizontalPager(state = rightPagerState, modifier = Modifier.fillMaxSize().weight(1f)) { page ->
                                if (page == 0) {
                                    // Recent QSOs
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            placeholder = { Text("Search QSOs...") },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                                            singleLine = true,
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        )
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
                                                    text = if (searchQuery.isNotEmpty()) "No matching QSOs found." else "No QSOs recorded yet.",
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
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    items(filteredQsos, key = { it.id }) { qso ->
                                                        QsoItemCard(
                                                            qso = qso, 
                                                            onClick = { onQsoClick(qso) },
                                                            modifier = if (settings?.animationsEnabled != false) Modifier.animateItem() else Modifier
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
                                                    SmallFloatingActionButton(
                                                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                        elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp)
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
                                            animationsEnabled = settings?.animationsEnabled != false,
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
                                            Button(
                                                onClick = { showPremiumDialogForFeature = "DX Cluster" },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .widthIn(max = 320.dp)
                                                    .height(52.dp),
                                                shape = RoundedCornerShape(16.dp),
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
                                        bottomSpacerHeight = 110.dp,
                                        onSave = { 
                                            viewModel.resetCurrentQso()
                                            scope.launch {
                                                listState.animateScrollToItem(0)
                                                pagerState.animateScrollToPage(0)
                                            }
                                        }
                                    )
                                } else if (page == 0) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            placeholder = { Text("Search QSOs...") },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                                            singleLine = true,
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        )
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
                                                    text = if (searchQuery.isNotEmpty()) "No matching QSOs found." else "No QSOs recorded yet.",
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
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    items(filteredQsos, key = { it.id }) { qso ->
                                                        QsoItemCard(
                                                            qso = qso, 
                                                            onClick = { onQsoClick(qso) },
                                                            modifier = if (settings?.animationsEnabled != false) Modifier.animateItem() else Modifier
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
                                                    SmallFloatingActionButton(
                                                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                        elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp)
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
                                            animationsEnabled = settings?.animationsEnabled != false,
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
                                            Button(
                                                onClick = { showPremiumDialogForFeature = "DX Cluster" },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .widthIn(max = 320.dp)
                                                    .height(52.dp),
                                                shape = RoundedCornerShape(16.dp),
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
            
            if (!isTablet) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = 8.dp
                    ) {
                        Box(modifier = Modifier.padding(8.dp)) {
                            val isAnimated = settings?.animationsEnabled != false
                            val indicatorOffset by if (isAnimated) {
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
                                    onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(0) else pagerState.scrollToPage(0) } },
                                    icon = Icons.Default.List,
                                    label = "Recent",
                                    modifier = Modifier.width(48.dp),
                                    isAnimated = isAnimated
                                )
                                DockItem(
                                    selected = pagerState.currentPage == 1,
                                    onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(1) else pagerState.scrollToPage(1) } },
                                    icon = Icons.Default.Add,
                                    label = "Add",
                                    modifier = Modifier.width(48.dp),
                                    isAnimated = isAnimated
                                )
                                DockItem(
                                    selected = pagerState.currentPage == 2,
                                    onClick = {
                                        scope.launch { if (isAnimated) pagerState.animateScrollToPage(2) else pagerState.scrollToPage(2) }
                                    },
                                    icon = Icons.Default.Language,
                                    label = "Cluster",
                                    modifier = Modifier.width(48.dp),
                                    isAnimated = isAnimated,
                                    isLocked = !isPremium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Overlays over the whole scaffold content but inside Scaffold
        if (showPremiumDialogForFeature != null) {
                PremiumUpgradeDialog(
                    onDismissRequest = { showPremiumDialogForFeature = null },
                    onUpgradeSuccess = {
                        viewModel.unlockAllPremiumFeatures()
                        android.widget.Toast.makeText(context, "Welcome to RadioLog Pro Premium! All features unlocked.", android.widget.Toast.LENGTH_LONG).show()
                        showPremiumDialogForFeature = null
                    },
                    featureTitle = showPremiumDialogForFeature
                )
            }
            
            if (!isSplitScreen) {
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
        } // Scaffold end
    } // BoxWithConstraints end
}

@Composable
fun QsoItemCard(qso: Qso, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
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
        if (locale.displayCountry.equals(countryName, ignoreCase = true)) {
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
        "spain" to "ES",
        "canary islands" to "IC",
        "italy" to "IT",
        "sardinia" to "IT",
        "sicily" to "IT",
        "germany" to "DE",
        "fed. rep. of germany" to "DE",
        "france" to "FR",
        "japan" to "JP",
        "brazil" to "BR",
        "canada" to "CA",
        "australia" to "AU",
        "india" to "IN",
        "south africa" to "ZA",
        "czech republic" to "CZ",
        "slovak republic" to "SK",
        "netherlands" to "NL",
        "republic of korea" to "KR",
        "peoples rep. of china" to "CN",
        "alaska" to "US",
        "hawaii" to "US",
        "puerto rico" to "PR",
        "poland" to "PL",
        "switzerland" to "CH",
        "belgium" to "BE",
        "austria" to "AT",
        "portugal" to "PT",
        "greece" to "GR",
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
        "new zealand" to "NZ",
        "argentina" to "AR",
        "chile" to "CL",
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
