@file:Suppress("DEPRECATION")
package com.example.ui.screens
import androidx.compose.ui.platform.LocalFocusManager

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.BorderStroke

import androidx.compose.material3.*
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.onFocusChanged
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.filled.LocationOn

import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LogProfile
import com.example.util.CallsignHelper
import com.example.util.LocationHelper
import com.example.ui.QsoViewModel
import androidx.activity.compose.BackHandler

import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Lock
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.components.PremiumUpgradeDialog
import com.example.ui.components.PremiumUpgradeContent
import com.example.ui.components.PremiumLockedContainer
import com.example.ui.components.AppUpdateDialog
import com.example.network.AppUpdateChecker
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.ui.text.style.TextAlign

enum class SettingsPage {
    MAIN, PERSONAL, LOGS, QRZ, DISPLAY, ABOUT, SUPPORT, PREMIUM
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: QsoViewModel,
    onNavigateBack: () -> Unit,
    onResetApp: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    onTermsClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val profiles by viewModel.allLogProfiles.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    
    val isQrzConnected = (!settings?.qrzUsername.isNullOrBlank() && !settings?.qrzPassword.isNullOrBlank())

    var showNewProfileDialog by remember { mutableStateOf(false) }
    var showPremiumDialogForFeature by remember { mutableStateOf<String?>(null) }
    var showCancelSubscriptionDialog by remember { mutableStateOf(false) }
    var currentPage by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver(save = { it.name }, restore = { SettingsPage.valueOf(it) })) { mutableStateOf(SettingsPage.MAIN) }

    androidx.compose.runtime.LaunchedEffect(currentPage, settings?.isPremium) {
        if (settings?.isPremium != true) {
            if (currentPage == SettingsPage.DISPLAY) {
                currentPage = SettingsPage.MAIN
                showPremiumDialogForFeature = "Display and Style Settings"
            } else if (currentPage == SettingsPage.QRZ) {
                currentPage = SettingsPage.MAIN
                showPremiumDialogForFeature = "QRZ.com Integration"
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()
    var isAutoRenewing by remember { mutableStateOf<Boolean?>(null) }
    var purchaseTime by remember { mutableStateOf<Long?>(null) }
    
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val billingManager = remember { 
        com.example.billing.BillingManager(context, coroutineScope, onPurchaseSuccess = {
            com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            viewModel.unlockAllPremiumFeatures()
        }) 
    }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (billingManager.isBillingClientReady.value) {
                    billingManager.queryPurchases()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val job = coroutineScope.launch {
            billingManager.purchases.collect { purchases ->
                val activePurchase = purchases.find { it.purchaseState == com.android.billingclient.api.Purchase.PurchaseState.PURCHASED }
                if (activePurchase != null) {
                    isAutoRenewing = activePurchase.isAutoRenewing
                    purchaseTime = activePurchase.purchaseTime
                    com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
                    viewModel.unlockAllPremiumFeatures()
                }
            }
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            job.cancel()
            billingManager.endConnection()
        }
    }

    BackHandler(enabled = currentPage != SettingsPage.MAIN) {
        currentPage = SettingsPage.MAIN
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = when (currentPage) {
                            SettingsPage.MAIN -> "Settings"
                            
                            SettingsPage.PERSONAL -> "Personal Information"
                            SettingsPage.LOGS -> "Log Profiles"
                            SettingsPage.QRZ -> "QRZ.com Integration"
                            SettingsPage.DISPLAY -> "Display and Style"
                            SettingsPage.ABOUT -> "About"
                            SettingsPage.SUPPORT -> "Contact Support"
                            SettingsPage.PREMIUM -> "Premium Subscription"
                        },
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (currentPage == SettingsPage.MAIN) {
                            onNavigateBack()
                        } else {
                            currentPage = SettingsPage.MAIN
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        val focusManager = LocalFocusManager.current
        Box(modifier = Modifier.padding(padding).fillMaxSize().clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { focusManager.clearFocus() }, contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    if (settings?.animationsEnabled == false) {
                        androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                    } else if (targetState != SettingsPage.MAIN && initialState == SettingsPage.MAIN) {
                        (slideInHorizontally(animationSpec = tween(300)) { width -> width } + fadeIn(animationSpec = tween(300))).togetherWith(slideOutHorizontally(animationSpec = tween(300)) { width -> -width } + fadeOut(animationSpec = tween(300)))
                    } else {
                        (slideInHorizontally(animationSpec = tween(300)) { width -> -width } + fadeIn(animationSpec = tween(300))).togetherWith(slideOutHorizontally(animationSpec = tween(300)) { width -> width } + fadeOut(animationSpec = tween(300)))
                    }
                },
                label = "settings_page_anim"
            ) { page ->
                when (page) {
                SettingsPage.MAIN -> {
                    Column {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                ListItem(
                                    headlineContent = { Text("Premium Subscription") },
                                    supportingContent = { Text(if (settings?.isPremium == true) "Manage your subscription" else "Upgrade to Premium for exclusive features") },
                                    leadingContent = { Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    modifier = Modifier.clickable { currentPage = SettingsPage.PREMIUM },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                
                                ListItem(
                                    headlineContent = { Text("Personal Information") },
                                    supportingContent = { Text("Change your callsign, name, and grid square") },
                                    leadingContent = { Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    modifier = Modifier.clickable { currentPage = SettingsPage.PERSONAL },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                
                                ListItem(
                                    headlineContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Display and Style")
                                            if (settings?.isPremium != true) {
                                                Icon(
                                                    Icons.Default.Lock,
                                                    contentDescription = "Locked",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    },
                                    supportingContent = { Text(if (settings?.isPremium == true) "App theme and colors" else "App theme and colors (Premium Feature)") },
                                    leadingContent = { Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    modifier = Modifier.clickable {
                                        if (settings?.isPremium != true) {
                                            showPremiumDialogForFeature = "Display and Style Settings"
                                        } else {
                                            currentPage = SettingsPage.DISPLAY
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            
                                ListItem(
                                    headlineContent = { Text("Save Current Session") },
                                    supportingContent = { Text("Remember frequency, band and mode for next QSOs") },
                                    leadingContent = { Icon(Icons.Default.Save, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = {
                                        Switch(
                                            checked = settings?.saveCurrentSession ?: true,
                                            onCheckedChange = { viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(saveCurrentSession = it)) }
                                        )
                                    },
                                    modifier = Modifier.clickable { viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(saveCurrentSession = !(settings?.saveCurrentSession ?: true))) },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                
                                ListItem(
                                    headlineContent = { Text("Log Profiles") },
                                    supportingContent = { Text("Manage and switch between logs") },
                                    leadingContent = { Icon(Icons.Default.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    modifier = Modifier.clickable { currentPage = SettingsPage.LOGS },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                
                                ListItem(
                                    headlineContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("QRZ.com Integration")
                                            if (settings?.isPremium != true) {
                                                Icon(
                                                    Icons.Default.Lock,
                                                    contentDescription = "Locked",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    },
                                    supportingContent = { Text(if (settings?.isPremium == true) "Configure your XML Subscription" else "Configure your XML Subscription (Premium Feature)") },
                                    leadingContent = { Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    modifier = Modifier.clickable {
                                        if (settings?.isPremium != true) {
                                            showPremiumDialogForFeature = "QRZ.com Integration"
                                        } else {
                                            currentPage = SettingsPage.QRZ
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                
                                ListItem(
                                    headlineContent = { Text("Contact Support") },
                                    supportingContent = { Text("Get help or report an issue") },
                                    leadingContent = { Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    modifier = Modifier.clickable { currentPage = SettingsPage.SUPPORT },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                                HorizontalDivider()
                                ListItem(
                                    headlineContent = { Text("About RadioLog Pro") },
                                    supportingContent = { Text("Version and legal information") },
                                    leadingContent = { Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    modifier = Modifier.clickable { currentPage = SettingsPage.ABOUT },
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
                
                SettingsPage.PERSONAL -> {
                    currentProfile?.let { profile ->
                        ProfileEditor(
                            profile = profile,
                            allProfiles = profiles,
                            isQrzConnected = isQrzConnected,
                            onSave = { updated -> 
                                viewModel.updateProfile(updated) 
                                currentPage = SettingsPage.MAIN
                            }
                        )
                    }
                }
                
                SettingsPage.LOGS -> {
                    var profileToDelete by remember { mutableStateOf<com.example.data.LogProfile?>(null) }
                    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
                    var pendingImportName by remember { mutableStateOf("") }
                    var pendingImportApiKey by remember { mutableStateOf("") }
                    val context = LocalContext.current
                    
                    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) {
                            val defaultName = viewModel.getFileName(context, uri).take(20)
                            pendingImportName = defaultName
                            pendingImportApiKey = ""
                            pendingImportUri = uri
                        }
                    }

                    var profileForExport by remember { mutableStateOf<Int?>(null) }
                    var exportFormat by remember { mutableStateOf("adi") }
                    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
                        if (uri != null && profileForExport != null) {
                            if (exportFormat == "adi") {
                                viewModel.exportAdif(context, profileForExport!!, uri)
                            } else {
                                viewModel.exportCsv(context, profileForExport!!, uri)
                            }
                        }
                    }
                    var showExportOptionsForProfile by remember { mutableStateOf<Int?>(null) }

                    if (pendingImportUri != null) {
                        val normalizedPendingName = pendingImportName.trim().replace(Regex("\\s+"), " ")
                        val isNameDuplicate = profiles.any { it.logName.trim().replace(Regex("\\s+"), " ").equals(normalizedPendingName, ignoreCase = true) }
                        androidx.compose.ui.window.Dialog(
                            onDismissRequest = { pendingImportUri = null },
                            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(24.dp)) {
                                        Text(
                                            if (isNameDuplicate) "Duplicate Log Name" else "Import Log",
                                            style = MaterialTheme.typography.headlineSmall
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            if (isNameDuplicate) 
                                                "A log with this name already exists. Please enter a different name and optionally enter a QRZ Logbook API key for this log."
                                            else 
                                                "Enter a name and optional QRZ Logbook API key for the imported log.",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        
                                        OutlinedTextField(
                                            value = pendingImportName, 
                                            onValueChange = { if (it.length <= 25) pendingImportName = it }, 
                                            label = { Text("Log Name") }, 
                                            singleLine = true,
                                            isError = isNameDuplicate,
                                            modifier = Modifier.fillMaxWidth(),
                                            supportingText = {
                                                if (isNameDuplicate) {
                                                    Text("A log with that name already exists, please enter a different one", color = MaterialTheme.colorScheme.error)
                                                } else {
                                                    Text(
                                                        text = "${pendingImportName.length}/25",
                                                        modifier = Modifier.fillMaxWidth().offset(x = 12.dp),
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                                        color = if (pendingImportName.length == 25) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = pendingImportApiKey,
                                            onValueChange = { pendingImportApiKey = it },
                                            label = { Text("QRZ Logbook API Key (Optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(modifier = Modifier.height(24.dp))
                                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                            TextButton(onClick = { pendingImportUri = null }) {
                                                Text("Cancel")
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = { 
                                                    viewModel.importAdifAsNewProfile(
                                                        context = context,
                                                        uri = pendingImportUri!!,
                                                        profileName = pendingImportName.trim(),
                                                        apiKey = pendingImportApiKey.trim()
                                                    )
                                                    pendingImportUri = null
                                                },
                                                enabled = pendingImportName.trim().isNotBlank() && !isNameDuplicate
                                            ) {
                                                Text("Import")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Log Profiles", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        profiles.forEachIndexed { index, profile ->
                            val isLocked = index >= 2 && settings?.isPremium != true
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = if (isLocked) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(profile.logName, style = MaterialTheme.typography.bodyLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                                if (isLocked) Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            }
                                            Text(profile.callsign, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (profile.qrzApiKey.isNotBlank()) {
                                                Text("Logbook Sync Enabled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        AnimatedContent(
                                            targetState = settings?.currentLogProfileId == profile.id,
                                            transitionSpec = {
                                                if (settings?.animationsEnabled == false) {
                                                    androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                                } else {
                                                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                                                }
                                            },
                                            label = "switch_log_anim"
                                        ) { isCurrent ->
                                            if (isCurrent) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Check, contentDescription = "Current", tint = MaterialTheme.colorScheme.primary)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Current", color = MaterialTheme.colorScheme.primary)
                                                }
                                            } else {
                                                OutlinedButton(
                                                    onClick = {
                                                        if (isLocked) {
                                                            showPremiumDialogForFeature = "Unlock more Log Profiles"
                                                        } else {
                                                            viewModel.switchProfile(profile.id)
                                                        }
                                                    }
                                                ) {
                                                    Text(if (isLocked) "Locked" else "Switch")
                                                }
                                            }
                                        }
                                    }
                                    
                                    Spacer(modifier = Modifier.height(16.dp))
                                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                onClick = {
                                                    if (settings?.isPremium == true) {
                                                        showExportOptionsForProfile = profile.id
                                                    } else {
                                                        showPremiumDialogForFeature = "Exporting Logs"
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (settings?.isPremium != true) {
                                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    }
                                                    Text("Export")
                                                }
                                            }
                                            DropdownMenu(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
                                                expanded = showExportOptionsForProfile == profile.id,
                                                onDismissRequest = { showExportOptionsForProfile = null }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Export as ADI") },
                                                    onClick = { 
                                                        showExportOptionsForProfile = null
                                                        exportFormat = "adi"
                                                        profileForExport = profile.id
                                                        exportLauncher.launch("${profile.logName.replace(" ", "_")}_export.adi")
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Export as CSV") },
                                                    onClick = { 
                                                        showExportOptionsForProfile = null
                                                        exportFormat = "csv"
                                                        profileForExport = profile.id
                                                        exportLauncher.launch("${profile.logName.replace(" ", "_")}_export.csv")
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    
                                    if (settings?.currentLogProfileId != profile.id) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { profileToDelete = profile },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                        ) {
                                            Text("Delete Profile", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                        }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    if (profiles.size >= 2 && settings?.isPremium != true) {
                                        showPremiumDialogForFeature = "Create More Than 2 Logs"
                                    } else {
                                        showNewProfileDialog = true
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (profiles.size >= 2 && settings?.isPremium != true) {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                    }
                                    Text("Create New")
                                }
                            }
                            TextButton(
                                onClick = {
                                    if (settings?.isPremium == true) {
                                        importLauncher.launch("*/*")
                                    } else {
                                        showPremiumDialogForFeature = "Importing Logs"
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (settings?.isPremium != true) {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                    }
                                    Text("Upload Log")
                                }
                            }
                        }
                    }
                    
                    
                    if (profileToDelete != null) {
                        AlertDialog(
                            onDismissRequest = { profileToDelete = null },
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            title = { Text("Delete Log Profile", style = MaterialTheme.typography.headlineSmall) },
                            text = { Text("Are you sure you want to delete '${profileToDelete?.logName}'? This will also delete all QSOs associated with it. This action cannot be undone.") },
                            confirmButton = {
                                TextButton(onClick = { viewModel.deleteLogProfile(profileToDelete!!); profileToDelete = null }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { profileToDelete = null }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
                SettingsPage.QRZ -> {
                    val isAnimated = settings?.animationsEnabled != false
                    PremiumLockedContainer(
                        isLocked = settings?.isPremium != true,
                        featureTitle = "QRZ.com Integration",
                        onUpgradeClick = { showPremiumDialogForFeature = "QRZ.com Integration" }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                        val currentProfile = profiles.firstOrNull { it.id == settings?.currentLogProfileId }
                        val scope = rememberCoroutineScope()

                        // -------------------------------------------------------------
                        // 1. Callsign Lookups Section (Username and Password)
                        // -------------------------------------------------------------
                        val isCallbookConnected = !settings?.qrzUsername.isNullOrBlank() && !settings?.qrzPassword.isNullOrBlank()
                        var isEditingCallbook by remember { mutableStateOf(false) }
                        var callbookUser by remember { mutableStateOf(settings?.qrzUsername ?: "") }
                        var callbookPass by remember { mutableStateOf(settings?.qrzPassword ?: "") }
                        var callbookPassVisible by remember { mutableStateOf(false) }
                        var isCheckingCallbook by remember { mutableStateOf(false) }
                        var callbookError by remember { mutableStateOf<String?>(null) }
                        var showDisconnectCallbookDialog by remember { mutableStateOf(false) }

                        LaunchedEffect(settings?.qrzUsername, settings?.qrzPassword) {
                            if (!isEditingCallbook) {
                                callbookUser = settings?.qrzUsername ?: ""
                                callbookPass = settings?.qrzPassword ?: ""
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Callsign Lookups",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            AnimatedContent(
                                targetState = isCallbookConnected && !isEditingCallbook,
                                transitionSpec = {
                                    if (!isAnimated) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else if (targetState) {
                                        (fadeIn(animationSpec = tween(350)) + expandVertically(animationSpec = tween(350)) + slideInVertically(animationSpec = tween(350)) { -it / 6 })
                                            .togetherWith(fadeOut(animationSpec = tween(250)) + shrinkVertically(animationSpec = tween(250)))
                                    } else {
                                        (fadeIn(animationSpec = tween(350)) + expandVertically(animationSpec = tween(350)) + slideInVertically(animationSpec = tween(350)) { it / 6 })
                                            .togetherWith(fadeOut(animationSpec = tween(250)) + shrinkVertically(animationSpec = tween(250)))
                                    }
                                },
                                label = "CallbookStateTransition"
                            ) { isConnectedState ->
                                if (isConnectedState) {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                "Callbook connected as: ${settings?.qrzUsername}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        callbookUser = settings?.qrzUsername ?: ""
                                                        callbookPass = settings?.qrzPassword ?: ""
                                                        isEditingCallbook = true
                                                        callbookError = null
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Change")
                                                }
                                                Button(
                                                    onClick = { showDisconnectCallbookDialog = true },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Disconnect")
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = callbookUser,
                                            onValueChange = { 
                                                callbookUser = it.uppercase()
                                                callbookError = null
                                            },
                                            label = { Text("QRZ Username") },
                                            singleLine = true,
                                            isError = callbookError != null,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        OutlinedTextField(
                                            value = callbookPass,
                                            onValueChange = { 
                                                callbookPass = it
                                                callbookError = null
                                            },
                                            label = { Text("QRZ Password") },
                                            singleLine = true,
                                            isError = callbookError != null,
                                            modifier = Modifier.fillMaxWidth(),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Password,
                                                autoCorrectEnabled = false
                                            ),
                                            visualTransformation = if (callbookPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                val image = if (callbookPassVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                                val description = if (callbookPassVisible) "Hide password" else "Show password"
                                                IconButton(onClick = { callbookPassVisible = !callbookPassVisible }) {
                                                    Icon(imageVector = image, contentDescription = description)
                                                }
                                            }
                                        )

                                        AnimatedVisibility(
                                            visible = callbookError != null,
                                            enter = if (isAnimated) fadeIn(tween(200)) + expandVertically(tween(200)) else EnterTransition.None,
                                            exit = if (isAnimated) fadeOut(tween(200)) + shrinkVertically(tween(200)) else ExitTransition.None
                                        ) {
                                            callbookError?.let { err ->
                                                Text(
                                                    text = err,
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (isEditingCallbook) {
                                                OutlinedButton(
                                                    onClick = { 
                                                        isEditingCallbook = false
                                                        callbookError = null
                                                        callbookUser = settings?.qrzUsername ?: ""
                                                        callbookPass = settings?.qrzPassword ?: ""
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Cancel")
                                                }
                                            }

                                            Button(
                                                onClick = {
                                                    val u = callbookUser.trim()
                                                    val p = callbookPass.trim()
                                                    if (u.isBlank() || p.isBlank()) {
                                                        callbookError = "Please enter both username and password."
                                                        return@Button
                                                    }
                                                    if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                                                        callbookError = "You don't have an internet connection."
                                                        return@Button
                                                    }
                                                    scope.launch {
                                                        isCheckingCallbook = true
                                                        callbookError = null
                                                        val valid = viewModel.checkQrzConnection(u, p)
                                                        isCheckingCallbook = false
                                                        if (valid) {
                                                            viewModel.updateQrzCredentials(u, p)
                                                            isEditingCallbook = false
                                                        } else {
                                                            if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                                                                callbookError = "You don't have an internet connection."
                                                            } else {
                                                                callbookError = "Invalid QRZ username or password."
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                enabled = !isCheckingCallbook && callbookUser.isNotBlank() && callbookPass.isNotBlank()
                                            ) {
                                                AnimatedContent(
                                                    targetState = isCheckingCallbook,
                                                    transitionSpec = {
                                                        if (isAnimated) {
                                                            fadeIn(tween(200)).togetherWith(fadeOut(tween(200)))
                                                        } else {
                                                            EnterTransition.None togetherWith ExitTransition.None
                                                        }
                                                    },
                                                    label = "CallbookButtonState"
                                                ) { checking ->
                                                    if (checking) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(18.dp),
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                strokeWidth = 2.dp
                                                            )
                                                            Text("Verifying...")
                                                        }
                                                    } else {
                                                        Text(if (isEditingCallbook) "Save" else "Connect Callsign Lookups")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // -------------------------------------------------------------
                        // Separating Divider
                        // -------------------------------------------------------------
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        // -------------------------------------------------------------
                        // 2. Logbook Synchronization Section (API Key)
                        // -------------------------------------------------------------
                        val activeProfileApiKey = currentProfile?.qrzApiKey ?: ""
                        val defaultBaseCallsign = currentProfile?.let { com.example.util.CallsignHelper.extractBaseCallsign(it.callsign) } ?: ""
                        val activeProfileSyncCallsign = currentProfile?.qrzSyncCallsign?.ifBlank { defaultBaseCallsign } ?: defaultBaseCallsign
                        val isLogbookConnected = activeProfileApiKey.isNotBlank()
                        var isEditingLogbook by remember { mutableStateOf(false) }
                        var logbookApiKeyInput by remember { mutableStateOf(activeProfileApiKey) }
                        var logbookSyncCallsignInput by remember { mutableStateOf(activeProfileSyncCallsign) }
                        var isCheckingLogbook by remember { mutableStateOf(false) }
                        var logbookError by remember { mutableStateOf<String?>(null) }
                        var showDisconnectLogbookDialog by remember { mutableStateOf(false) }

                        LaunchedEffect(activeProfileApiKey, activeProfileSyncCallsign) {
                            if (!isEditingLogbook) {
                                logbookApiKeyInput = activeProfileApiKey
                                logbookSyncCallsignInput = activeProfileSyncCallsign
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Logbook Synchronization",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Requires a QRZ XML subscription.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Active Log: ${currentProfile?.logName ?: "Default"}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            AnimatedContent(
                                targetState = isLogbookConnected && !isEditingLogbook,
                                transitionSpec = {
                                    if (!isAnimated) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else if (targetState) {
                                        (fadeIn(animationSpec = tween(350)) + expandVertically(animationSpec = tween(350)) + slideInVertically(animationSpec = tween(350)) { -it / 6 })
                                            .togetherWith(fadeOut(animationSpec = tween(250)) + shrinkVertically(animationSpec = tween(250)))
                                    } else {
                                        (fadeIn(animationSpec = tween(350)) + expandVertically(animationSpec = tween(350)) + slideInVertically(animationSpec = tween(350)) { it / 6 })
                                            .togetherWith(fadeOut(animationSpec = tween(250)) + shrinkVertically(animationSpec = tween(250)))
                                    }
                                },
                                label = "LogbookSyncStateTransition"
                            ) { isConnectedState ->
                                if (isConnectedState) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Text(
                                                    "Logbook Sync connected for '${currentProfile?.logName}'",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("Logbook Callsign", style = MaterialTheme.typography.bodyMedium)
                                                        Text(activeProfileSyncCallsign, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("Auto-Sync New QSOs", style = MaterialTheme.typography.bodyMedium)
                                                        Text("Upload QSOs automatically upon logging", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    Switch(
                                                        checked = settings?.qrzLogSyncEnabled == true,
                                                        onCheckedChange = { 
                                                            settings?.let { s -> viewModel.updateSettings(s.copy(qrzLogSyncEnabled = it)) }
                                                        }
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            logbookApiKeyInput = activeProfileApiKey
                                                            logbookSyncCallsignInput = activeProfileSyncCallsign
                                                            isEditingLogbook = true
                                                            logbookError = null
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Change")
                                                    }
                                                    Button(
                                                        onClick = { showDisconnectLogbookDialog = true },
                                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Disconnect")
                                                    }
                                                }
                                            }
                                        }

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Info,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp).padding(top = 2.dp)
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "Sync Scope & QRZ Limitations",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        "Only newly logged QSOs will be synced to QRZ.com; old QSOs will not be synced. If a QSO is edited or deleted in the app, the app is not able to update or delete the QSO in your QRZ.com logbook.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = logbookApiKeyInput,
                                            onValueChange = { 
                                                logbookApiKeyInput = it.trim()
                                                logbookError = null
                                            },
                                            label = { Text("QRZ Logbook API Key") },
                                            singleLine = true,
                                            isError = logbookError != null,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        OutlinedTextField(
                                            value = logbookSyncCallsignInput,
                                            onValueChange = { 
                                                logbookSyncCallsignInput = CallsignHelper.filterCallsign(it, maxLength = 15)
                                                logbookError = null
                                            },
                                            label = { Text("Logbook Callsign") },
                                            singleLine = true,
                                            isError = logbookSyncCallsignInput.isNotBlank() && !CallsignHelper.isValidCallsign(logbookSyncCallsignInput),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Info,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp).padding(top = 2.dp)
                                                )
                                                Text(
                                                    text = "Please enter the callsign that is used for your qrz.com logbook. if you are using a special callsign (e.g. EA1XX/P) but want to sync your QSOs to your standard logbook, please enter your standard callsign, becuase qrz.com blocks synced QSOs if the synced QSOs don't have the exact operator callsign as the logbook's. If you are using a separate logbook for your special callsign that is set under the special callsign, please change the text here to you full special callsign",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        AnimatedVisibility(
                                            visible = logbookError != null,
                                            enter = if (isAnimated) fadeIn(tween(200)) + expandVertically(tween(200)) else EnterTransition.None,
                                            exit = if (isAnimated) fadeOut(tween(200)) + shrinkVertically(tween(200)) else ExitTransition.None
                                        ) {
                                            logbookError?.let { err ->
                                                Text(
                                                    text = err,
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (isEditingLogbook) {
                                                OutlinedButton(
                                                    onClick = { 
                                                        isEditingLogbook = false
                                                        logbookError = null
                                                        logbookApiKeyInput = activeProfileApiKey
                                                        logbookSyncCallsignInput = activeProfileSyncCallsign
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Cancel")
                                                }
                                            }

                                            Button(
                                                onClick = {
                                                    val key = logbookApiKeyInput.trim()
                                                    if (key.isBlank()) {
                                                        logbookError = "Please enter your QRZ Logbook API Key."
                                                        return@Button
                                                    }
                                                    if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                                                        logbookError = "You don't have an internet connection."
                                                        return@Button
                                                    }
                                                    val chosenCallsign = logbookSyncCallsignInput.trim().uppercase().ifBlank {
                                                        defaultBaseCallsign
                                                      }
                                                    scope.launch {
                                                        isCheckingLogbook = true
                                                        logbookError = null
                                                        val valid = viewModel.checkQrzApiKey(key)
                                                        isCheckingLogbook = false
                                                        if (valid) {
                                                            currentProfile?.let { prof ->
                                                                viewModel.updateProfile(prof.copy(qrzApiKey = key, qrzSyncCallsign = chosenCallsign))
                                                            }
                                                            settings?.let { s ->
                                                                viewModel.updateSettings(s.copy(qrzApiKey = key, qrzLogSyncEnabled = true))
                                                            }
                                                            isEditingLogbook = false
                                                        } else {
                                                            if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                                                                logbookError = "You don't have an internet connection."
                                                            } else {
                                                                logbookError = "Invalid QRZ Logbook API Key."
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                enabled = !isCheckingLogbook && logbookApiKeyInput.isNotBlank()
                                            ) {
                                                AnimatedContent(
                                                    targetState = isCheckingLogbook,
                                                    transitionSpec = {
                                                        if (isAnimated) {
                                                            fadeIn(tween(200)).togetherWith(fadeOut(tween(200)))
                                                        } else {
                                                            EnterTransition.None togetherWith ExitTransition.None
                                                        }
                                                    },
                                                    label = "LogbookButtonState"
                                                ) { checking ->
                                                    if (checking) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(18.dp),
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                strokeWidth = 2.dp
                                                            )
                                                            Text("Verifying...")
                                                        }
                                                    } else {
                                                        Text(if (isEditingLogbook) "Save" else "Connect Logbook Sync")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // -------------------------------------------------------------
                        // Disconnect Callsign Lookups Dialog
                        // -------------------------------------------------------------
                        if (showDisconnectCallbookDialog) {
                            AlertDialog(
                                onDismissRequest = { showDisconnectCallbookDialog = false },
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                title = { Text("Disconnect Callsign Lookups", style = MaterialTheme.typography.headlineSmall) },
                                text = { Text("Are you sure you want to disconnect QRZ.com Callsign Lookups? Auto-lookup of station details will be disabled.") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        callbookUser = ""
                                        callbookPass = ""
                                        isEditingCallbook = false
                                        viewModel.updateQrzCredentials("", "")
                                        showDisconnectCallbookDialog = false
                                    }) {
                                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDisconnectCallbookDialog = false }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }

                        // -------------------------------------------------------------
                        // Disconnect Logbook Sync Dialog
                        // -------------------------------------------------------------
                        if (showDisconnectLogbookDialog) {
                            AlertDialog(
                                onDismissRequest = { showDisconnectLogbookDialog = false },
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                title = { Text("Disconnect Logbook Sync", style = MaterialTheme.typography.headlineSmall) },
                                text = { Text("Are you sure you want to disconnect QRZ Logbook synchronization for '${currentProfile?.logName}'?") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        logbookApiKeyInput = ""
                                        isEditingLogbook = false
                                        currentProfile?.let { prof ->
                                            viewModel.updateProfile(prof.copy(qrzApiKey = ""))
                                        }
                                        settings?.let { s ->
                                            viewModel.updateSettings(s.copy(qrzApiKey = "", qrzLogSyncEnabled = false))
                                        }
                                        showDisconnectLogbookDialog = false
                                    }) {
                                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDisconnectLogbookDialog = false }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    }
                }
                }
                
                SettingsPage.DISPLAY -> {
                    PremiumLockedContainer(
                        isLocked = settings?.isPremium != true,
                        featureTitle = "Display and Style Settings",
                        onUpgradeClick = { showPremiumDialogForFeature = "Display and Style Settings" }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Theme Mode", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        
                        val themeMode = settings?.themeMode ?: 0
                        ThemeModeSelector(selectedMode = themeMode, animationsEnabled = settings?.animationsEnabled != false, onModeSelected = { viewModel.updateThemeMode(it) })


                        HorizontalDivider()

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        ) {
                            Column {
                                Text("UI Animations", style = MaterialTheme.typography.bodyLarge)
                                Text("Enable or disable app animations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = settings?.animationsEnabled ?: true,
                                onCheckedChange = { viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(animationsEnabled = it)) }
                            )
                        }


                        Text("Color Scheme", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        
                        var showColorPicker by remember { mutableStateOf(false) }

                        val isDarkTheme = when (settings?.themeMode) {
                            1 -> false
                            2 -> true
                            else -> androidx.compose.foundation.isSystemInDarkTheme()
                        }
                        
                        val currentPrimary = settings?.primaryColor ?: 0xFF0050D1L
                        val displayColor = if (currentPrimary == 0xFF0050D1L && isDarkTheme) 0xFF3584E4L else currentPrimary

                        Row(
                            verticalAlignment = Alignment.CenterVertically, 
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showColorPicker = true }
                                .padding(vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.sweepGradient(
                                            listOf(
                                                Color.Red,
                                                Color.Yellow,
                                                Color.Green,
                                                Color.Cyan,
                                                Color.Blue,
                                                Color.Magenta,
                                                Color.Red
                                            )
                                        ),
                                        shape = androidx.compose.foundation.shape.CircleShape
                                    )
                                    .padding(6.dp)
                                    .background(
                                        androidx.compose.ui.graphics.Color(displayColor), 
                                        shape = androidx.compose.foundation.shape.CircleShape
                                    )
                            )
                            Text("Change Primary Color", style = MaterialTheme.typography.bodyLarge)
                        }
                        
                        OutlinedButton(
                            onClick = {
                                viewModel.updatePrimaryColor(0xFF0050D1L)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reset to Default Color")
                        }

                        if (showColorPicker) {
                            AlertDialog(
                                onDismissRequest = { showColorPicker = false },
                                title = { Text("Pick a Color") }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        var customColorHex by remember(settings?.primaryColor, isDarkTheme) { 
                                            val primary = settings?.primaryColor ?: 0xFF0050D1L
                                            val hexColor = if (primary == 0xFF0050D1L && isDarkTheme) 0xFF3584E4L else primary
                                            mutableStateOf(String.format("#%06X", (0xFFFFFF and hexColor.toInt())))
                                        }

                                        OutlinedTextField(
                                            value = customColorHex,
                                            onValueChange = { 
                                                customColorHex = it.uppercase()
                                                if (customColorHex.matches(Regex("^#[0-9A-F]{6}\$"))) {
                                                    try {
                                                        val colorInt = android.graphics.Color.parseColor(customColorHex)
                                                        viewModel.updatePrimaryColor(colorInt.toLong() and 0xFFFFFFFFL)
                                                    } catch (e: Exception) {}
                                                }
                                            },
                                            label = { Text("Hex Color") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        
                                        val currentColor = displayColor
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(currentColor.toInt(), hsv)
                                        val currentHue = hsv[0] / 360f
                                        val currentSat = hsv[1]
                                        val currentBri = hsv[2]
                                        
                                        Text("Select Hue", style = MaterialTheme.typography.labelMedium)

                                        val spectrumColors = listOf(
                                            Color.Red,
                                            Color.Yellow,
                                            Color.Green,
                                            Color.Cyan,
                                            Color.Blue,
                                            Color.Magenta,
                                            Color.Red
                                        )

                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .pointerInput(Unit) {
                                                    detectTapGestures { offset ->
                                                        val progress = (offset.x / size.width).coerceIn(0f, 1f)
                                                        val color = android.graphics.Color.HSVToColor(floatArrayOf(progress * 360f, currentSat.coerceAtLeast(0.5f), currentBri.coerceAtLeast(0.5f)))
                                                        viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                    }
                                                }
                                                .pointerInput(Unit) {
                                                    detectDragGestures { change, _ ->
                                                        val progress = (change.position.x / size.width).coerceIn(0f, 1f)
                                                        val color = android.graphics.Color.HSVToColor(floatArrayOf(progress * 360f, currentSat.coerceAtLeast(0.5f), currentBri.coerceAtLeast(0.5f)))
                                                        viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                    }
                                                }
                                        ) {
                                            drawRect(
                                                brush = Brush.horizontalGradient(spectrumColors),
                                                size = size
                                            )
                                            drawLine(
                                                color = Color.White,
                                                start = Offset(currentHue * size.width, 0f),
                                                end = Offset(currentHue * size.width, size.height),
                                                strokeWidth = 4.dp.toPx()
                                            )
                                            drawLine(
                                                color = Color.Black,
                                                start = Offset(currentHue * size.width, 0f),
                                                end = Offset(currentHue * size.width, size.height),
                                                strokeWidth = 2.dp.toPx()
                                            )
                                        }

                                        Text("Select Brightness", style = MaterialTheme.typography.labelMedium)

                                        val pureHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), 1f)))
                                        val brightnessColors = listOf(Color.Black, pureHueColor)

                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .pointerInput(Unit) {
                                                    detectTapGestures { offset ->
                                                        val progress = (offset.x / size.width).coerceIn(0f, 1f)
                                                        val color = android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), progress))
                                                        viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                    }
                                                }
                                                .pointerInput(Unit) {
                                                    detectDragGestures { change, _ ->
                                                        val progress = (change.position.x / size.width).coerceIn(0f, 1f)
                                                        val color = android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), progress))
                                                        viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                    }
                                                }
                                        ) {
                                            drawRect(
                                                brush = Brush.horizontalGradient(brightnessColors),
                                                size = size
                                            )
                                            drawLine(
                                                color = Color.White,
                                                start = Offset(currentBri * size.width, 0f),
                                                end = Offset(currentBri * size.width, size.height),
                                                strokeWidth = 4.dp.toPx()
                                            )
                                            drawLine(
                                                color = Color.Black,
                                                start = Offset(currentBri * size.width, 0f),
                                                end = Offset(currentBri * size.width, size.height),
                                                strokeWidth = 2.dp.toPx()
                                            )
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showColorPicker = false }) {
                                        Text("Done")
                                    }
                                }
                            )
                        }
                    }
                }
                }
                
                SettingsPage.ABOUT -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "RadioLog Pro",
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        val context = LocalContext.current
                        val packageInfo = try {
                            context.packageManager.getPackageInfo(context.packageName, 0)
                        } catch (e: Exception) {
                            null
                        }
                        val versionName = packageInfo?.versionName ?: "1.0"
                        
                        Text(
                            text = "Version $versionName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        var isCheckingForUpdate by remember { mutableStateOf(false) }
                        var updateStatusMessage by remember { mutableStateOf<String?>(null) }
                        var localUpdateResult by remember { mutableStateOf<AppUpdateChecker.UpdateResult?>(null) }
                        val coroutineScope = rememberCoroutineScope()

                        if (localUpdateResult != null && localUpdateResult!!.isUpdateAvailable) {
                            AppUpdateDialog(
                                updateResult = localUpdateResult!!,
                                onRedirectToPlayStore = {
                                    AppUpdateChecker.openPlayStore(context)
                                }
                            )
                        }

                        Button(
                            onClick = {
                                isCheckingForUpdate = true
                                updateStatusMessage = null
                                coroutineScope.launch {
                                    val result = AppUpdateChecker.checkForUpdate(context)
                                    isCheckingForUpdate = false
                                    if (result.isUpdateAvailable) {
                                        localUpdateResult = result
                                    } else {
                                        updateStatusMessage = "You're using the latest version of RadioLog Pro (v$versionName)."
                                    }
                                }
                            },
                            enabled = !isCheckingForUpdate,
                            modifier = Modifier.fillMaxWidth(0.8f)
                        ) {
                            if (isCheckingForUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Checking for updates...")
                            } else {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Check for Updates")
                            }
                        }

                        if (updateStatusMessage != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = updateStatusMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))



                        Spacer(modifier = Modifier.height(32.dp))
                        
                        OutlinedButton(
                            onClick = onTermsClick,
                            modifier = Modifier.fillMaxWidth(0.8f)
                        ) {
                            Text("Terms & Conditions")
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        OutlinedButton(
                            onClick = onPrivacyPolicyClick,
                            modifier = Modifier.fillMaxWidth(0.8f)
                        ) {
                            Text("Privacy Policy")
                        }
                    }
                }
                
                SettingsPage.SUPPORT -> {
                    var email by remember { mutableStateOf("") }
                    var subject by remember { mutableStateOf("") }
                    var message by remember { mutableStateOf("") }
                    var isEmailValid by remember { mutableStateOf(true) }
                    var isEmailFocused by remember { mutableStateOf(false) }
                    var emailTouched by remember { mutableStateOf(false) }
                    var isSending by remember { mutableStateOf(false) }
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    val supportEmailAddress = "radiologpro.support@gmail.com"

                    val launchEmailApp: () -> Unit = {
                        try {
                            val metadataInfo = buildString {
                                appendLine("----------------------------------------")
                                appendLine("Diagnostic Metadata:")
                                appendLine("App Version: ${com.example.BuildConfig.VERSION_NAME} (${com.example.BuildConfig.VERSION_CODE})")
                                appendLine("Android OS: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
                                appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                                if (email.isNotBlank()) {
                                    appendLine("User Email: ${email.trim()}")
                                }
                                currentProfile?.let { prof ->
                                    if (prof.callsign.isNotBlank()) {
                                        appendLine("Callsign: ${prof.callsign}")
                                    }
                                }
                                append("----------------------------------------")
                            }

                            val userPrompt = if (message.isNotBlank()) {
                                message.trim()
                            } else {
                                "[Write your support request here]"
                            }

                            val fullBody = "$userPrompt\n\n$metadataInfo"

                            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:$supportEmailAddress")
                                putExtra(Intent.EXTRA_SUBJECT, if (subject.isNotBlank()) "[RadioLog Pro Support] $subject" else "[RadioLog Pro Support] Inquiry")
                                putExtra(Intent.EXTRA_TEXT, fullBody)
                            }
                            context.startActivity(Intent.createChooser(emailIntent, "Send Email via..."))
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(context, "No email client found. Please write to $supportEmailAddress", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {

                        OutlinedTextField(
                            value = email,
                            onValueChange = { 
                                email = it
                                isEmailValid = true
                            },
                            label = { Text("Your Email Address") },
                            placeholder = { Text("operator@example.com") },
                            isError = !isEmailValid || (emailTouched && !isEmailFocused && email.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()),
                            supportingText = if (!isEmailValid || (emailTouched && !isEmailFocused && email.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches())) { { Text("Please enter a valid email address", color = MaterialTheme.colorScheme.error) } } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
                                if (state.isFocused) emailTouched = true
                                isEmailFocused = state.isFocused
                            },
                            enabled = !isSending
                        )
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text("Subject") },
                            placeholder = { Text("Question, bug report, or feature request") },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isSending
                        )

                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            label = { Text("Message") },
                            placeholder = { Text("Describe your question or issue in detail...") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 5,
                            maxLines = 10,
                            enabled = !isSending
                        )

                        Button(
                            onClick = {
                                if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                                    isEmailValid = false
                                    return@Button
                                }
                                isSending = true
                                scope.launch {
                                    val rawKey = com.example.BuildConfig.RESEND_API_KEY
                                    val apiKey = rawKey.trim().removeSurrounding("\"").removeSurrounding("'")
                                    val result = com.example.network.SupportService(context).sendSupportEmail(
                                        email = email,
                                        subject = subject,
                                        message = message,
                                        apiKey = apiKey,
                                        appVersion = com.example.BuildConfig.VERSION_NAME,
                                        context = context
                                    )
                                    isSending = false
                                    if (result.isSuccess) {
                                        android.widget.Toast.makeText(context, "Support message sent successfully! We will get back to you shortly.", android.widget.Toast.LENGTH_LONG).show()
                                        subject = ""
                                        message = ""
                                    } else {
                                        val errorMsg = result.exceptionOrNull()?.message ?: "Network error"
                                        android.widget.Toast.makeText(context, "Direct send failed ($errorMsg). Launching email client...", android.widget.Toast.LENGTH_LONG).show()
                                        launchEmailApp()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() && subject.isNotBlank() && message.isNotBlank() && !isSending
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Send Support Message")
                            }
                        }

                        OutlinedButton(
                            onClick = launchEmailApp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open in Email App")
                        }

                        Text(
                            text = "Diagnostic metadata (App Version: ${com.example.BuildConfig.VERSION_NAME}, Android OS: ${android.os.Build.VERSION.RELEASE}) is sent with requests to assist troubleshooting.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Support tickets are usually answered in up to 48 hours, but usually in less than a day.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                
                SettingsPage.PREMIUM -> {
                    val formattedDate = remember(purchaseTime) {
                        if (purchaseTime != null) {
                            val calendar = java.util.Calendar.getInstance()
                            calendar.timeInMillis = purchaseTime!!
                            while(calendar.timeInMillis < System.currentTimeMillis()) {
                                calendar.add(java.util.Calendar.YEAR, 1)
                            }
                            val dateFormat = java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.getDefault())
                            dateFormat.format(calendar.time)
                        } else {
                            "Unknown"
                        }
                    }

                    val isSubscriptionPaused by com.example.billing.SubscriptionFailsafeManager.isPaused.collectAsStateWithLifecycle()
                    val offlineDays by com.example.billing.SubscriptionFailsafeManager.offlineDaysState.collectAsStateWithLifecycle()
                    val isOnline by com.example.util.NetworkMonitor.isOnline.collectAsStateWithLifecycle()

                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (isSubscriptionPaused) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.PauseCircle, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Text(
                                            text = "Subscription Paused (Offline Failsafe)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        text = "Your subscription was paused because this device hasn't had an internet connection for more than a week (7 days). Connect to the internet to verify your subscription and immediately restore all premium features.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Button(
                                        onClick = {
                                            com.example.billing.SubscriptionFailsafeManager.onDeviceOnline(
                                                context = context,
                                                coroutineScope = coroutineScope,
                                                isPremiumCurrent = false,
                                                onUnlock = { viewModel.unlockAllPremiumFeatures() },
                                                onLock = { viewModel.pauseSubscription() }
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Verify Subscription & Reactivate")
                                    }
                                }
                            }
                        }

                        if (settings?.isPremium == true) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Premium Subscription Active ✓",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (isAutoRenewing == false) {
                                        Text(
                                            text = "Cancels at the end of your current billing cycle\nEnds on: $formattedDate",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse("https://play.google.com/store/account/subscriptions?sku=${com.example.billing.BillingManager.PRODUCT_ID}&package=${context.packageName}")
                                                )
                                                try {
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    android.widget.Toast.makeText(context, "Could not open Play Store.", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Renew Subscription")
                                        }
                                    } else {
                                        Text(
                                            text = "Your subscription is currently active.\nNext charge: $formattedDate",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        OutlinedButton(
                                            onClick = { showCancelSubscriptionDialog = true },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Cancel Subscription")
                                        }
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Included with Your Subscription:",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        com.example.ui.components.PremiumFeatureItem(
                                            title = "Built-In DX Cluster",
                                            description = "Real-time cluster spots & filter by band"
                                        )
                                        com.example.ui.components.PremiumFeatureItem(
                                            title = "Display and Style Settings",
                                            description = "App themes, primary colors & animation toggles"
                                        )
                                        com.example.ui.components.PremiumFeatureItem(
                                            title = "QRZ.com integration:",
                                            description = "Callsign lookups and logbook synchronization"
                                        )
                                        com.example.ui.components.PremiumFeatureItem(
                                            title = "Unlimited Log Profiles",
                                            description = "Create and manage more than 2 logs"
                                        )
                                        com.example.ui.components.PremiumFeatureItem(
                                            title = "Export Logs",
                                            description = "Export your QSOs to ADIF (.adi) or CSV formats"
                                        )
                                        com.example.ui.components.PremiumFeatureItem(
                                            title = "Import Logs",
                                            description = "Upload and import external ADIF log files"
                                        )
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Offline Protection & Failsafe",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = if (isOnline) "Device is online. An automatic weekly background check verifies active subscription status. If offline for >7 days, subscription is paused until reconnected."
                                               else "Device is currently offline ($offlineDays day(s)). Connect within 7 days to verify subscription status and keep premium active.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            PremiumUpgradeContent(
                                featureTitle = null,
                                onDismissRequest = null,
                                onUpgradeSuccess = {
                                    viewModel.unlockAllPremiumFeatures()
                                },
                                billingManager = billingManager,
                                showDismissButtons = false,
                                bottomContent = {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    HorizontalDivider()
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "If you already have the subsription on other devices / from previous uses of the app, make sure that the account that you have made the purchase on is set as the account for the Play Store, and then click on \"Subscribe.\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
        }
        
        if (showNewProfileDialog) {
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            var pendingLocationRequest by remember { mutableStateOf(false) }
            val locationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
                    pendingLocationRequest = true
                }
            }
            var newLogName by remember { mutableStateOf("") }
            var newCallsign by remember { mutableStateOf("") }
            var newGrid by remember { mutableStateOf("") }
            var isNewCallsignFocused by remember { mutableStateOf(false) }
            var newCallsignTouched by remember { mutableStateOf(false) }
            var newApiKey by remember { mutableStateOf("") }

            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showNewProfileDialog = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text("New Log Profile", style = MaterialTheme.typography.headlineSmall)
                        Spacer(modifier = Modifier.height(16.dp))
                        val normalizedNewLogName = newLogName.trim().replace(Regex("\\s+"), " ")
                        val isNameDuplicate = profiles.any { it.logName.trim().replace(Regex("\\s+"), " ").equals(normalizedNewLogName, ignoreCase = true) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newLogName, 
                                onValueChange = { if (it.length <= 25) newLogName = it }, 
                                label = { Text("Log Name") }, 
                                singleLine = true,
                                isError = isNameDuplicate,
                                modifier = Modifier.fillMaxWidth(),
                                supportingText = {
                                    if (isNameDuplicate) {
                                        Text(
                                            text = "A log with that name already exists, please enter a different one",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else {
                                        Text(
                                            text = "${newLogName.length}/25",
                                            modifier = Modifier.fillMaxWidth().offset(x = 12.dp),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                            color = if (newLogName.length == 25) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            )
                            OutlinedTextField(
                                value = newCallsign, 
                                onValueChange = { newCallsign = CallsignHelper.filterCallsign(it, maxLength = 15) }, 
                                label = { Text("Callsign") }, 
                                singleLine = true,
                                isError = newCallsignTouched && !isNewCallsignFocused && newCallsign.isNotBlank() && !isValidCallsign(newCallsign),
                                modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
                                    if (state.isFocused) {
                                        newCallsignTouched = true
                                    }
                                    isNewCallsignFocused = state.isFocused
                                }
                            )
                            if (newCallsignTouched && !isNewCallsignFocused && newCallsign.isNotBlank() && !isValidCallsign(newCallsign)) {
                                Text("Please enter a valid callsign", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 16.dp))
                            }
                            OutlinedTextField(
                                value = newGrid,
                                onValueChange = { newValue -> 
                                    val f = newValue.take(6)
                                    var valid = true
                                    var transformed = ""
                                    for (i in f.indices) {
                                        val c = f[i]
                                        if (i < 2) {
                                            if (c.isLetter()) transformed += c.uppercaseChar() else valid = false
                                        } else if (i < 4) {
                                            if (c.isDigit()) transformed += c else valid = false
                                        } else {
                                            if (c.isLetter()) transformed += c.lowercaseChar() else valid = false
                                        }
                                    }
                                    if (valid) {
                                        newGrid = transformed
                                    }
                                },
                                label = { Text("Grid Square") },
                                singleLine = true,
                                isError = newGrid.isNotBlank() && !LocationHelper.isValidGridSquare(newGrid),
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            TextButton(
                                onClick = {
                                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (hasFine || hasCoarse) {
                                        scope.launch {
                                            val location = LocationHelper.getCurrentLocation(context)
                                            if (location != null) {
                                                newGrid = LocationHelper.getGridSquare(location.latitude, location.longitude)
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
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                androidx.compose.material3.Icon(
                                    Icons.Default.LocationOn, 
                                    contentDescription = "Use Location",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Find using location")
                            }
                            if (pendingLocationRequest) {
                                LaunchedEffect(Unit) {
                                    scope.launch {
                                        val location = LocationHelper.getCurrentLocation(context)
                                        if (location != null) {
                                            newGrid = LocationHelper.getGridSquare(location.latitude, location.longitude)
                                        }
                                        pendingLocationRequest = false
                                    }
                                }
                            }
                            
                            OutlinedTextField(
                                value = newApiKey,
                                onValueChange = { newApiKey = it },
                                label = { Text("QRZ Logbook API Key (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { showNewProfileDialog = false }) { Text("Cancel") }
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = {
                                viewModel.createProfileAndSetCurrent(
                                    logName = newLogName.trim().ifEmpty { "New Log" },
                                    callsign = newCallsign,
                                    name = "",
                                    gridSquare = newGrid,
                                    qrzApiKey = newApiKey
                                )
                                showNewProfileDialog = false
                            }, enabled = isValidCallsign(newCallsign) && newLogName.trim().isNotBlank() && !isNameDuplicate && LocationHelper.isValidGridSquare(newGrid)) {
                                Text("Create")
                            }
                        }
                    }
                }
            }
        }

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

        if (showCancelSubscriptionDialog) {
            AlertDialog(
                onDismissRequest = { showCancelSubscriptionDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                title = { Text("Cancel Premium Subscription", style = MaterialTheme.typography.headlineSmall) },
                text = { Text("To cancel your Premium subscription, you need to manage your subscriptions in the Google Play Store.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showCancelSubscriptionDialog = false
                            val intent = android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://play.google.com/store/account/subscriptions?sku=${com.example.billing.BillingManager.PRODUCT_ID}&package=${context.packageName}")
                            )
                            try {
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "Could not open Play Store.", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("Open Play Store", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCancelSubscriptionDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}
}

@Composable
fun ProfileEditor(
    profile: LogProfile, 
    allProfiles: List<LogProfile> = emptyList(),
    isQrzConnected: Boolean, 
    onSave: (LogProfile) -> Unit
) {
    var callsign by remember(profile) { mutableStateOf(profile.callsign) }
    var gridSquare by remember(profile) { mutableStateOf(profile.gridSquare) }
    var logName by remember(profile) { mutableStateOf(profile.logName) }
    var isCallsignFocused by remember { mutableStateOf(false) }
    var callsignTouched by remember { mutableStateOf(false) }

    val hasChanges = callsign != profile.callsign || gridSquare != profile.gridSquare || logName.trim() != profile.logName.trim()
    val normalizedLogName = logName.trim().replace(Regex("\\s+"), " ")
    val isNameDuplicate = allProfiles.any { it.id != profile.id && it.logName.trim().replace(Regex("\\s+"), " ").equals(normalizedLogName, ignoreCase = true) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            scope.launch {
                val location = LocationHelper.getCurrentLocation(context)
                if (location != null) {
                    gridSquare = LocationHelper.getGridSquare(location.latitude, location.longitude)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = logName,
            onValueChange = { if (it.length <= 25) logName = it },
            label = { Text("Log Name") },
            singleLine = true,
            isError = isNameDuplicate,
            modifier = Modifier.fillMaxWidth(),
            supportingText = {
                if (isNameDuplicate) {
                    Text("A log with that name already exists, please enter a different one", color = MaterialTheme.colorScheme.error)
                } else {
                    Text(
                        text = "${logName.length}/25",
                        modifier = Modifier.fillMaxWidth().offset(x = 12.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        color = if (logName.length == 25) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
        OutlinedTextField(
            value = callsign,
            onValueChange = { callsign = CallsignHelper.filterCallsign(it, maxLength = 15) },
            label = { Text("Callsign") },
            singleLine = true,
            isError = callsignTouched && !isCallsignFocused && callsign.isNotBlank() && !isValidCallsign(callsign),
            modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
                if (state.isFocused) {
                    callsignTouched = true
                }
                isCallsignFocused = state.isFocused
            }
        )
        if (callsignTouched && !isCallsignFocused && callsign.isNotBlank() && !isValidCallsign(callsign)) {
            Text("Please enter a valid callsign", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 16.dp))
        }
        OutlinedTextField(
            value = gridSquare,
            onValueChange = { newValue -> 
                val f = newValue.take(6)
                var valid = true
                var transformed = ""
                for (i in f.indices) {
                    val c = f[i]
                    if (i < 2) {
                        if (c.isLetter()) transformed += c.uppercaseChar() else valid = false
                    } else if (i < 4) {
                        if (c.isDigit()) transformed += c else valid = false
                    } else {
                        if (c.isLetter()) transformed += c.lowercaseChar() else valid = false
                    }
                }
                if (valid) {
                    gridSquare = transformed
                }
            },
            label = { Text("Grid Square") },
            singleLine = true,
            isError = gridSquare.isNotBlank() && !LocationHelper.isValidGridSquare(gridSquare),
            modifier = Modifier.fillMaxWidth()
        )
        
        TextButton(
            onClick = {
                val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (hasFine || hasCoarse) {
                    scope.launch {
                        val location = LocationHelper.getCurrentLocation(context)
                        if (location != null) {
                            gridSquare = LocationHelper.getGridSquare(location.latitude, location.longitude)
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
            modifier = Modifier.align(Alignment.Start)
        ) {
            androidx.compose.material3.Icon(
                Icons.Default.LocationOn, 
                contentDescription = "Use Location",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Find using location")
        }
        
        Button(
            onClick = { 
                onSave(profile.copy(callsign = callsign, gridSquare = gridSquare, logName = logName.trim())) 
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = logName.trim().isNotBlank() && !isNameDuplicate && isValidCallsign(callsign) && LocationHelper.isValidGridSquare(gridSquare)
        ) {
            Text("Update Profile", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
fun ThemeModeSelector(selectedMode: Int, animationsEnabled: Boolean = true, onModeSelected: (Int) -> Unit) {
    val modes = listOf("System", "Light", "Dark")
    var containerWidth by remember { mutableStateOf(0) }
    
    val targetOffset = with(LocalDensity.current) { if (containerWidth == 0) 0.dp else (containerWidth / 3 * selectedMode).toDp() }
    val indicatorOffset by if (animationsEnabled) {
        animateDpAsState(
            targetValue = targetOffset,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "indicatorOffset"
        )
    } else {
        androidx.compose.runtime.rememberUpdatedState(targetOffset)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(if (selectedMode == 1) Color.LightGray else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
            .onSizeChanged { containerWidth = it.width }
    ) {
        if (containerWidth > 0) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(with(LocalDensity.current) { (containerWidth / 3).toDp() })
                    .fillMaxHeight()
                    .padding(4.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
            )
        }
        
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            modes.forEachIndexed { index, title ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onModeSelected(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (selectedMode == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
