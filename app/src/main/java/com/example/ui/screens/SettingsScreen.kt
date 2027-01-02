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
import com.example.ui.components.liquid.LiquidGlassButton as Button
import com.example.ui.components.liquid.LiquidGlassIconButton as IconButton
import com.example.ui.components.liquid.LiquidGlassOutlinedButton as OutlinedButton
import com.example.ui.components.liquid.LiquidGlassSegmentedControl
import com.example.ui.components.liquid.LiquidGlassSwitch as Switch
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew

import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LogProfile
import com.example.ui.components.ios.IosAlertDialog
import com.example.ui.components.ios.IosBackButton
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardInlineInputCell
import com.example.ui.components.ios.IosCardInlineValueCell
import com.example.ui.components.ios.IosCardTextRow
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosLiquidGlassPopupMenu
import com.example.ui.components.ios.IosModalSheet
import com.example.ui.components.ios.IosSettingsIconBadge
import com.example.ui.components.ios.IosTokens
import com.example.ui.theme.IosBadgeBlue
import com.example.ui.theme.IosBadgeGold
import com.example.ui.theme.IosBadgeGray
import com.example.ui.theme.IosBadgeGreen
import com.example.ui.theme.IosBadgeIndigo
import com.example.ui.theme.IosBadgePurple
import com.example.ui.theme.IosBadgeSkyBlue
import com.example.ui.theme.IosBadgeTeal
import com.example.util.CallsignHelper
import com.example.util.LocationHelper
import com.example.ui.QsoViewModel
import androidx.activity.compose.BackHandler

import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.components.PremiumUpgradeDialog
import com.example.ui.components.PremiumUpgradeContent
import com.example.ui.components.PremiumLockedContainer

import androidx.compose.ui.text.style.TextAlign

enum class SettingsPage {
    MAIN, PERSONAL, LOGS, EXTERNAL_SERVICES, QRZ, EQSL, LOTW, DISPLAY, BACKUP, ABOUT, PREMIUM
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: QsoViewModel,
    onNavigateBack: () -> Unit,
    onResetApp: () -> Unit = {},
    onPrivacyPolicyClick: (() -> Unit)? = null,
    onTermsClick: (() -> Unit)? = null,
    onSimulateUpdate: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val profiles by viewModel.allLogProfiles.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    
    val isQrzConnected = settings?.isPremium == true && (!settings?.qrzUsername.isNullOrBlank() && !settings?.qrzPassword.isNullOrBlank())

    var showNewProfileDialog by remember { mutableStateOf(false) }
    var showPremiumDialogForFeature by remember { mutableStateOf<String?>(null) }
    var showCancelSubscriptionDialog by remember { mutableStateOf(false) }
    var pendingImportName by remember { mutableStateOf("") }
    var pendingAnalysis by remember { mutableStateOf<com.example.util.AdifHelper.AdifAnalysisResult?>(null) }
    var pendingImportQsos by remember { mutableStateOf<List<com.example.data.Qso>>(emptyList()) }
    var pendingOperatorCallsign by remember { mutableStateOf("") }
    var pendingOperatorGridSquare by remember { mutableStateOf("") }
    var showInvalidLogDialog by remember { mutableStateOf(false) }
    var showNoMatchingQsosDialog by remember { mutableStateOf(false) }
    var showPartialValidLogDialog by remember { mutableStateOf(false) }
    var showOperatorConflictDialog by remember { mutableStateOf(false) }
    var showFinalImportDialog by remember { mutableStateOf(false) }
    var currentPage by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver(save = { it.name }, restore = { SettingsPage.valueOf(it) })) { mutableStateOf(SettingsPage.MAIN) }

    androidx.compose.runtime.LaunchedEffect(currentPage, settings?.isPremium) {
        if (settings?.isPremium != true) {
            if (currentPage == SettingsPage.DISPLAY) {
                currentPage = SettingsPage.MAIN
                showPremiumDialogForFeature = "Display and Style Settings"
            } else if (currentPage == SettingsPage.QRZ) {
                currentPage = SettingsPage.EXTERNAL_SERVICES
                showPremiumDialogForFeature = "QRZ.com Integration"
            } else if (currentPage == SettingsPage.BACKUP) {
                currentPage = SettingsPage.MAIN
                showPremiumDialogForFeature = "Backup & Restore"
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val isOnline by com.example.util.NetworkMonitor.isOnline.collectAsStateWithLifecycle()
    val savedExpirationMs by com.example.billing.SubscriptionFailsafeManager.subscriptionExpirationMs.collectAsStateWithLifecycle()
    val savedWillRenew by com.example.billing.SubscriptionFailsafeManager.subscriptionWillRenew.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        com.example.billing.SubscriptionFailsafeManager.getSavedSubscriptionExpirationMs(context)
        com.example.billing.SubscriptionFailsafeManager.getSavedSubscriptionWillRenew(context)
    }
    
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val billingManager = remember { 
        com.example.billing.BillingManager(
            context = context,
            coroutineScope = coroutineScope,
            autoQueryPurchasesOnInit = false,
            onPurchaseSuccess = {
                if (com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                    com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
                    viewModel.unlockAllPremiumFeatures()
                } else if (!com.example.billing.SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context)) {
                    com.example.billing.SubscriptionFailsafeManager.recordActiveEntitlementSeenOffline(context)
                    viewModel.unlockAllPremiumFeatures()
                } else {
                    viewModel.pauseSubscription()
                }
            },
            onSubscriptionExpired = {
                if (com.example.util.NetworkMonitor.isCurrentlyOnline(context) ||
                    com.example.billing.SubscriptionFailsafeManager.isCanceledAndExpired(context)
                ) {
                    com.example.billing.SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
                    viewModel.pauseSubscription()
                }
            }
        )
    }
    val billingExpirationMs by billingManager.expirationDate.collectAsStateWithLifecycle()
    val billingWillRenew by billingManager.isAutoRenewing.collectAsStateWithLifecycle()
    val isAutoRenewing = if (settings?.isPremium == true) {
        savedWillRenew ?: billingWillRenew
    } else {
        null
    }
    val purchaseTime = if (settings?.isPremium == true) {
        listOfNotNull(billingExpirationMs, savedExpirationMs).maxOrNull()
    } else {
        null
    }
    var activeSubscriptionFetchCount by remember { mutableStateOf(0) }
    val isFetchingSubscriptionInfo = activeSubscriptionFetchCount > 0
    var hasExhaustedExpirationRetries by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (billingManager.isBillingClientReady.value) {
                    billingManager.queryPurchases(forceServerFetch = true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            billingManager.endConnection()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isSplitView = maxWidth >= 680.dp
    var initialPremiumCheckCompleted by remember(currentPage, isSplitView) { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(currentPage, isSplitView) {
        if (currentPage == SettingsPage.PREMIUM || isSplitView) {
            initialPremiumCheckCompleted = false
            activeSubscriptionFetchCount++
            try {
                val wasPremium = settings?.isPremium == true ||
                    viewModel.appSettings.value?.isPremium == true ||
                    (!com.example.billing.SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context) &&
                        com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context))
                val hasSub = billingManager.checkPurchasesAsync(forceServerFetch = true)
                if (hasSub == true) {
                    if (!wasPremium && !com.example.billing.SubscriptionFailsafeManager.hasEverHadSubscription(context)) {
                        com.example.ui.components.PremiumToastHelper.showPreviousPurchasesFound(context)
                    }
                    viewModel.unlockAllPremiumFeatures()
                } else if (hasSub == false) {
                    if (com.example.util.NetworkMonitor.isCurrentlyOnline(context) ||
                        com.example.billing.SubscriptionFailsafeManager.isCanceledAndExpired(context)
                    ) {
                        com.example.billing.SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
                        viewModel.pauseSubscription()
                    }
                }
            } finally {
                activeSubscriptionFetchCount = (activeSubscriptionFetchCount - 1).coerceAtLeast(0)
                initialPremiumCheckCompleted = true
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(
        currentPage,
        isSplitView,
        settings?.isPremium,
        isOnline,
        purchaseTime == null,
        initialPremiumCheckCompleted
    ) {
        if (initialPremiumCheckCompleted &&
            (currentPage == SettingsPage.PREMIUM || isSplitView) &&
            settings?.isPremium == true &&
            purchaseTime == null &&
            isOnline
        ) {
            hasExhaustedExpirationRetries = false
            activeSubscriptionFetchCount++
            try {
                var attempts = 0
                while (attempts < 3 &&
                    billingManager.expirationDate.value == null &&
                    com.example.billing.SubscriptionFailsafeManager.getSavedSubscriptionExpirationMs(context) == null
                ) {
                    if (!com.revenuecat.purchases.Purchases.isConfigured) break
                    kotlinx.coroutines.delay(1500L)
                    val hasSub = billingManager.checkPurchasesAsync(forceServerFetch = true)
                    if (hasSub == false) break
                    attempts++
                }
            } finally {
                activeSubscriptionFetchCount = (activeSubscriptionFetchCount - 1).coerceAtLeast(0)
                if (billingManager.expirationDate.value == null &&
                    com.example.billing.SubscriptionFailsafeManager.getSavedSubscriptionExpirationMs(context) == null
                ) {
                    hasExhaustedExpirationRetries = true
                }
            }
        } else if (purchaseTime != null) {
            hasExhaustedExpirationRetries = false
        }
    }

    androidx.compose.runtime.LaunchedEffect(purchaseTime, isAutoRenewing, settings?.isPremium) {
        val expTime = purchaseTime
        if (settings?.isPremium == true && expTime != null) {
            val remainingMs = expTime - System.currentTimeMillis()
            if (remainingMs > 0L) {
                kotlinx.coroutines.delay(remainingMs.coerceAtMost(24 * 60 * 60 * 1000L) + 1500L)
            }
            var hasSub = billingManager.checkPurchasesAsync(forceServerFetch = true)
            if (isAutoRenewing != false && hasSub != false) {
                var attempts = 0
                while (attempts < 20 &&
                    (listOfNotNull(
                        billingManager.expirationDate.value,
                        com.example.billing.SubscriptionFailsafeManager.subscriptionExpirationMs.value
                    ).maxOrNull() ?: expTime) <= expTime
                ) {
                    kotlinx.coroutines.delay(3000L)
                    hasSub = billingManager.checkPurchasesAsync(forceServerFetch = true)
                    if (hasSub == false) break
                    attempts++
                }
            }
            if (hasSub == false || (isAutoRenewing == false && System.currentTimeMillis() >= expTime)) {
                if (com.example.util.NetworkMonitor.isCurrentlyOnline(context) ||
                    com.example.billing.SubscriptionFailsafeManager.isCanceledAndExpired(context)
                ) {
                    com.example.billing.SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
                    viewModel.pauseSubscription()
                }
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(isSplitView) {
        if (isSplitView && currentPage == SettingsPage.MAIN) {
            currentPage = SettingsPage.PERSONAL
        }
    }

    val isExternalSubPage = currentPage in setOf(SettingsPage.QRZ, SettingsPage.EQSL, SettingsPage.LOTW)

    BackHandler(enabled = isExternalSubPage || (!isSplitView && currentPage != SettingsPage.MAIN)) {
        currentPage = if (isExternalSubPage) SettingsPage.EXTERNAL_SERVICES else SettingsPage.MAIN
    }

    val isIosDesign = LocalLiquidGlassEnabled.current

    @Composable
    fun SettingsLeftMenuList(isSplitViewMode: Boolean) {
        val openSupportEmail: () -> Unit = {
            val supportEmailAddress = "radiologpro.support@gmail.com"
            val callsignText = currentProfile?.callsign?.takeIf { it.isNotBlank() } ?: "N/A"
            val subjectText = "[RadioLog Pro Support] Inquiry"
            val bodyText = buildString {
                appendLine("[Please write your message here]")
                appendLine()
                appendLine("----------------------------------------")
                appendLine("Diagnostic Metadata:")
                appendLine("App Version: ${com.example.BuildConfig.VERSION_NAME} (${com.example.BuildConfig.VERSION_CODE})")
                appendLine("Android OS: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
                appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                appendLine("Callsign: $callsignText")
                append("----------------------------------------")
            }
            val uriString = "mailto:" + Uri.encode(supportEmailAddress) +
                "?subject=" + Uri.encode(subjectText) +
                "&body=" + Uri.encode(bodyText)
            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse(uriString)
                putExtra(Intent.EXTRA_EMAIL, arrayOf(supportEmailAddress))
                putExtra(Intent.EXTRA_SUBJECT, subjectText)
                putExtra(Intent.EXTRA_TEXT, bodyText)
            }
            try {
                context.startActivity(Intent.createChooser(emailIntent, "Send Email via..."))
            } catch (_: Exception) {
                android.widget.Toast.makeText(
                    context,
                    "No email client found. Please write to $supportEmailAddress",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }

        if (isIosDesign) {
            @Composable
            fun IosSettingsRow(
                title: String,
                subtitle: String,
                icon: androidx.compose.ui.graphics.vector.ImageVector,
                badgeColor: Color,
                selected: Boolean = false,
                showLock: Boolean = false,
                trailing: (@Composable () -> Unit)? = null,
                onClick: () -> Unit
            ) {
                val rowBg = if (isSplitViewMode && selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                } else {
                    Color.Transparent
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .clickable(onClick = onClick)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IosSettingsIconBadge(icon = icon, badgeColor = badgeColor)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (showLock) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = "Locked",
                                    tint = IosTokens.destructive,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = IosTokens.placeholder
                        )
                    }
                    if (trailing != null) {
                        trailing()
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = IosTokens.tertiaryLabel,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            val iosContent: @Composable ColumnScope.() -> Unit = {
                IosSettingsRow(
                    title = "Premium Subscription",
                    subtitle = if (settings?.isPremium == true) "Manage your subscription" else "Upgrade to Premium for exclusive features",
                    icon = Icons.Default.Star,
                    badgeColor = IosBadgeGold,
                    selected = currentPage == SettingsPage.PREMIUM,
                    onClick = { currentPage = SettingsPage.PREMIUM }
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "Personal Information",
                    subtitle = "Change your log's name and view your callsign and grid square",
                    icon = Icons.Default.Person,
                    badgeColor = IosBadgeBlue,
                    selected = currentPage == SettingsPage.PERSONAL,
                    onClick = { currentPage = SettingsPage.PERSONAL }
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "Display & Style",
                    subtitle = if (settings?.isPremium == true) "App theme, colors and design style" else "App theme, colors and design style (Premium Feature)",
                    icon = Icons.Default.Palette,
                    badgeColor = IosBadgePurple,
                    selected = currentPage == SettingsPage.DISPLAY,
                    showLock = settings?.isPremium != true,
                    onClick = {
                        if (settings?.isPremium != true) {
                            showPremiumDialogForFeature = "Display and Style Settings"
                        } else {
                            currentPage = SettingsPage.DISPLAY
                        }
                    }
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "Save Current Session",
                    subtitle = "Remember frequency, band and mode for next QSOs",
                    icon = Icons.Default.Save,
                    badgeColor = IosBadgeGreen,
                    trailing = {
                        Switch(
                            checked = settings?.saveCurrentSession ?: true,
                            onCheckedChange = { checked -> settings?.let { s -> viewModel.updateSettings(s.copy(saveCurrentSession = checked)) } }
                        )
                    },
                    onClick = { settings?.let { s -> viewModel.updateSettings(s.copy(saveCurrentSession = !s.saveCurrentSession)) } }
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "Log Profiles",
                    subtitle = "Manage and switch between logs",
                    icon = Icons.Default.List,
                    badgeColor = IosBadgeIndigo,
                    selected = currentPage == SettingsPage.LOGS,
                    onClick = { currentPage = SettingsPage.LOGS }
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "External Services",
                    subtitle = "QRZ.com, eQSL.cc, and LoTW",
                    icon = Icons.Default.CloudSync,
                    badgeColor = IosBadgeTeal,
                    selected = currentPage == SettingsPage.EXTERNAL_SERVICES || isExternalSubPage,
                    onClick = { currentPage = SettingsPage.EXTERNAL_SERVICES }
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "Backup & Restore",
                    subtitle = if (settings?.isPremium == true) "Full multi-log backup and restore" else "Full multi-log backup and restore (Premium Feature)",
                    icon = Icons.Default.Backup,
                    badgeColor = IosBadgeGreen,
                    selected = currentPage == SettingsPage.BACKUP,
                    showLock = settings?.isPremium != true,
                    onClick = {
                        if (settings?.isPremium != true) {
                            showPremiumDialogForFeature = "Backup & Restore"
                        } else {
                            currentPage = SettingsPage.BACKUP
                        }
                    }
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "Contact Support",
                    subtitle = "Get help, report an issue or suggest a feature",
                    icon = Icons.Filled.Email,
                    badgeColor = IosBadgeSkyBlue,
                    onClick = openSupportEmail
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                IosSettingsRow(
                    title = "About RadioLog Pro",
                    subtitle = "Version and legal information",
                    icon = Icons.Filled.Info,
                    badgeColor = IosBadgeGray,
                    selected = currentPage == SettingsPage.ABOUT,
                    onClick = { currentPage = SettingsPage.ABOUT }
                )
            }

            if (isSplitViewMode) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp), content = iosContent)
            } else {
                Column {
                    IosFormCard(content = iosContent)
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
            return
        }

        val menuContent = @Composable {
            ListItem(
                headlineContent = { Text("Premium Subscription") },
                supportingContent = { Text(if (settings?.isPremium == true) "Manage your subscription" else "Upgrade to Premium for exclusive features") },
                leadingContent = { Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { currentPage = SettingsPage.PREMIUM },
                colors = ListItemDefaults.colors(
                    containerColor = if (isSplitViewMode && currentPage == SettingsPage.PREMIUM) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            
            ListItem(
                headlineContent = { Text("Personal Information") },
                supportingContent = { Text("Change your log's name and view your callsign and grid square") },
                leadingContent = { Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { currentPage = SettingsPage.PERSONAL },
                colors = ListItemDefaults.colors(
                    containerColor = if (isSplitViewMode && currentPage == SettingsPage.PERSONAL) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                )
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
                supportingContent = { Text(if (settings?.isPremium == true) "App theme, colors and design style" else "App theme, colors and design style (Premium Feature)") },
                leadingContent = { Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable {
                    if (settings?.isPremium != true) {
                        showPremiumDialogForFeature = "Display and Style Settings"
                    } else {
                        currentPage = SettingsPage.DISPLAY
                    }
                },
                colors = ListItemDefaults.colors(
                    containerColor = if (isSplitViewMode && currentPage == SettingsPage.DISPLAY) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        
            ListItem(
                headlineContent = { Text("Save Current Session") },
                supportingContent = { Text("Remember frequency, band and mode for next QSOs") },
                leadingContent = { Icon(Icons.Default.Save, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = {
                    Switch(
                        checked = settings?.saveCurrentSession ?: true,
                        onCheckedChange = { checked -> settings?.let { s -> viewModel.updateSettings(s.copy(saveCurrentSession = checked)) } }
                    )
                },
                modifier = Modifier.clickable { settings?.let { s -> viewModel.updateSettings(s.copy(saveCurrentSession = !s.saveCurrentSession)) } },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            
            ListItem(
                headlineContent = { Text("Log Profiles") },
                supportingContent = { Text("Manage and switch between logs") },
                leadingContent = { Icon(Icons.Default.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { currentPage = SettingsPage.LOGS },
                colors = ListItemDefaults.colors(
                    containerColor = if (isSplitViewMode && currentPage == SettingsPage.LOGS) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            
            ListItem(
                headlineContent = { Text("External Services") },
                supportingContent = { Text("QRZ.com, eQSL.cc, and LoTW") },
                leadingContent = { Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { currentPage = SettingsPage.EXTERNAL_SERVICES },
                colors = ListItemDefaults.colors(
                    containerColor = if (isSplitViewMode && (currentPage == SettingsPage.EXTERNAL_SERVICES || isExternalSubPage)) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ListItem(
                headlineContent = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Backup & Restore")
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
                supportingContent = {
                    Text(if (settings?.isPremium == true) "Full multi-log backup and restore" else "Full multi-log backup and restore (Premium Feature)")
                },
                leadingContent = { Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable {
                    if (settings?.isPremium != true) {
                        showPremiumDialogForFeature = "Backup & Restore"
                    } else {
                        currentPage = SettingsPage.BACKUP
                    }
                },
                colors = ListItemDefaults.colors(
                    containerColor = if (isSplitViewMode && currentPage == SettingsPage.BACKUP) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            
            ListItem(
                headlineContent = { Text("Contact Support") },
                supportingContent = { Text("Get help, report an issue or suggest a feature") },
                leadingContent = { Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { openSupportEmail() },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            
            ListItem(
                headlineContent = { Text("About RadioLog Pro") },
                supportingContent = { Text("Version and legal information") },
                leadingContent = { Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { currentPage = SettingsPage.ABOUT },
                colors = ListItemDefaults.colors(
                    containerColor = if (isSplitViewMode && currentPage == SettingsPage.ABOUT) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                )
            )
        }

        if (isSplitViewMode) {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                menuContent()
            }
        } else {
            Column {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        menuContent()
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    @Composable
    fun RenderSettingsPageContent(page: SettingsPage) {
        if (isSplitView && page in setOf(SettingsPage.QRZ, SettingsPage.EQSL, SettingsPage.LOTW)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { currentPage = SettingsPage.EXTERNAL_SERVICES }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to External Services",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "External Services",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        when (page) {
            SettingsPage.MAIN -> {
                SettingsLeftMenuList(isSplitViewMode = false)
            }
            SettingsPage.PERSONAL -> {
                    currentProfile?.let { profile ->
                        ProfileEditor(
                            profile = profile,
                            allProfiles = profiles,
                            isQrzConnected = isQrzConnected,
                            onSave = { updated -> 
                                viewModel.updateProfile(updated) 
                                if (!isSplitView) currentPage = SettingsPage.MAIN
                            }
                        )
                    }
                }
                
                SettingsPage.LOGS -> {
                    var profileToDelete by remember { mutableStateOf<com.example.data.LogProfile?>(null) }
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    
                    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) {
                            val defaultName = viewModel.getFileName(context, uri).take(20)
                            scope.launch {
                                var fileTooLarge = false
                                val content = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    try {
                                        context.contentResolver.openInputStream(uri)?.use { com.example.util.AdifHelper.readBoundedText(it) } ?: ""
                                    } catch (e: IllegalArgumentException) {
                                        fileTooLarge = true
                                        ""
                                    } catch (e: Exception) {
                                        ""
                                    }
                                }
                                if (fileTooLarge) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "ADIF file is too large (maximum 20 MB).",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                    return@launch
                                }
                                val analysis = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    com.example.util.AdifHelper.analyzeAdif(content, 0)
                                }
                                pendingAnalysis = analysis
                                pendingImportName = defaultName
                                pendingOperatorCallsign = analysis.initialOperatorCallsign
                                pendingOperatorGridSquare = analysis.initialOperatorGridSquare
                                pendingImportQsos = analysis.validQsos.map { it.qso }

                                when {
                                    analysis.validQsos.isEmpty() -> {
                                        showInvalidLogDialog = true
                                    }
                                    analysis.invalidQsoCount > 0 -> {
                                        showPartialValidLogDialog = true
                                    }
                                    analysis.hasOperatorConflict -> {
                                        showOperatorConflictDialog = true
                                    }
                                    else -> {
                                        showFinalImportDialog = true
                                    }
                                }
                            }
                        }
                    }

                    var profileForExport by remember { mutableStateOf<Int?>(null) }
                    var exportFormat by remember { mutableStateOf("adi") }
                    var pendingCabrilloContest by remember { mutableStateOf("GENERAL") }
                    var pendingPotaActivation by remember { mutableStateOf<com.example.util.AdifHelper.PotaActivationSummary?>(null) }
                    var potaDialogActivations by remember { mutableStateOf<List<com.example.util.AdifHelper.PotaActivationSummary>?>(null) }
                    var potaDialogCallsign by remember { mutableStateOf("") }
                    var cabrilloDialogProfileId by remember { mutableStateOf<Int?>(null) }
                    var cabrilloDialogLogName by remember { mutableStateOf("") }
                    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
                        if (uri != null && profileForExport != null) {
                            when (exportFormat) {
                                "adi" -> viewModel.exportAdif(context, profileForExport!!, uri)
                                "csv" -> viewModel.exportCsv(context, profileForExport!!, uri)
                                "cbr" -> viewModel.exportCabrillo(context, profileForExport!!, pendingCabrilloContest, uri)
                                "pota" -> pendingPotaActivation?.let { act ->
                                    viewModel.exportPotaActivation(context, act.qsos, potaDialogCallsign, act.parkRef, uri)
                                }
                            }
                        }
                    }
                    var showExportOptionsForProfile by remember { mutableStateOf<Int?>(null) }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Log Profiles",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary
                        )
                        profiles.forEachIndexed { index, profile ->
                            val isLocked = index >= 2 && settings?.isPremium != true
                            val profileBody: @Composable ColumnScope.() -> Unit = {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 12.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = profile.logName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isLocked) Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            }
                                            Text(profile.callsign, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                            if (settings?.isPremium == true && profile.qrzApiKey.isNotBlank()) {
                                                Text("Logbook Sync Enabled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        AnimatedContent(
                                            targetState = settings?.currentLogProfileId == profile.id,
                                            transitionSpec = {
                                                if (settings?.isPremium == true && settings?.animationsEnabled == false) {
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
                                                    Text("Current", color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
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
                                                    Text(if (isLocked) "Locked" else "Switch", maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        var exportAnchorBounds by remember { mutableStateOf<Rect?>(null) }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned { coords ->
                                                    exportAnchorBounds = coords.boundsInRoot()
                                                }
                                        ) {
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
                                            if (isIosDesign) {
                                                IosLiquidGlassPopupMenu(
                                                    expanded = showExportOptionsForProfile == profile.id,
                                                    onDismissRequest = { showExportOptionsForProfile = null },
                                                    options = listOf("Export as ADI", "Export as CSV", "Export POTA Activation", "Export as Cabrillo"),
                                                    selectedId = "",
                                                    onSelect = { choice ->
                                                        showExportOptionsForProfile = null
                                                        when (choice) {
                                                            "Export as ADI" -> {
                                                                exportFormat = "adi"
                                                                profileForExport = profile.id
                                                                exportLauncher.launch("${profile.logName.replace(" ", "_")}_export.adi")
                                                            }
                                                            "Export as CSV" -> {
                                                                exportFormat = "csv"
                                                                profileForExport = profile.id
                                                                exportLauncher.launch("${profile.logName.replace(" ", "_")}_export.csv")
                                                            }
                                                            "Export POTA Activation" -> {
                                                                scope.launch {
                                                                    val profileQsos = viewModel.getQsosForProfileNow(profile.id)
                                                                    potaDialogCallsign = profile.callsign
                                                                    potaDialogActivations = com.example.util.AdifHelper.findPotaActivations(profileQsos, profile.callsign)
                                                                    profileForExport = profile.id
                                                                }
                                                            }
                                                            "Export as Cabrillo" -> {
                                                                cabrilloDialogProfileId = profile.id
                                                                cabrilloDialogLogName = profile.logName
                                                            }
                                                        }
                                                    },
                                                    alignEnd = false,
                                                    anchorBoundsInRoot = exportAnchorBounds
                                                )
                                            } else {
                                                DropdownMenu(
                                                    containerColor = MaterialTheme.colorScheme.surface,
                                                    tonalElevation = 0.dp,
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
                                                    DropdownMenuItem(
                                                        text = { Text("Export POTA Activation") },
                                                        onClick = {
                                                            showExportOptionsForProfile = null
                                                            scope.launch {
                                                                val profileQsos = viewModel.getQsosForProfileNow(profile.id)
                                                                potaDialogCallsign = profile.callsign
                                                                potaDialogActivations = com.example.util.AdifHelper.findPotaActivations(profileQsos, profile.callsign)
                                                                profileForExport = profile.id
                                                            }
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Export as Cabrillo") },
                                                        onClick = {
                                                            showExportOptionsForProfile = null
                                                            cabrilloDialogProfileId = profile.id
                                                            cabrilloDialogLogName = profile.logName
                                                        }
                                                    )
                                                }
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
                            if (isIosDesign) {
                                IosFormCard(content = profileBody)
                            } else {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = if (isLocked) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    content = profileBody
                                )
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
                    
                    
                    potaDialogActivations?.let { activations ->
                        com.example.ui.components.PotaActivationExportDialog(
                            activations = activations,
                            onSelectActivation = { act ->
                                potaDialogActivations = null
                                pendingPotaActivation = act
                                exportFormat = "pota"
                                exportLauncher.launch(act.suggestedFilename)
                            },
                            onDismiss = { potaDialogActivations = null }
                        )
                    }

                    cabrilloDialogProfileId?.let { pid ->
                        com.example.ui.components.CabrilloExportDialog(
                            onConfirm = { contest ->
                                cabrilloDialogProfileId = null
                                pendingCabrilloContest = contest
                                exportFormat = "cbr"
                                profileForExport = pid
                                exportLauncher.launch("${cabrilloDialogLogName.replace(" ", "_")}_${contest}.cbr")
                            },
                            onDismiss = { cabrilloDialogProfileId = null }
                        )
                    }

                    if (profileToDelete != null) {
                        if (isIosDesign) {
                            IosAlertDialog(
                                onDismissRequest = { profileToDelete = null },
                                title = "Delete Log Profile",
                                message = "Are you sure you want to delete '${profileToDelete?.logName}'? This will also delete all QSOs associated with it. This action cannot be undone.",
                                confirmText = "Delete",
                                confirmDestructive = true,
                                onConfirm = { viewModel.deleteLogProfile(profileToDelete!!); profileToDelete = null },
                                dismissText = "Cancel",
                                onDismiss = { profileToDelete = null }
                            )
                        } else {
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
                }
                SettingsPage.EXTERNAL_SERVICES -> {
                    com.example.ui.components.ExternalServicesListPage(
                        isQrzPremiumLocked = settings?.isPremium != true,
                        isQrzConnected = isQrzConnected,
                        qrzUsername = settings?.qrzUsername.orEmpty(),
                        onOpenQrz = {
                            if (settings?.isPremium != true) {
                                showPremiumDialogForFeature = "QRZ.com Integration"
                            } else {
                                currentPage = SettingsPage.QRZ
                            }
                        },
                        onOpenEqsl = { currentPage = SettingsPage.EQSL },
                        onOpenLotw = { currentPage = SettingsPage.LOTW }
                    )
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
                                        if (isIosDesign) {
                                            IosFormCard {
                                                IosCardInlineInputCell(
                                                    title = "Username",
                                                    value = callbookUser,
                                                    onValueChange = {
                                                        callbookUser = it.uppercase()
                                                        callbookError = null
                                                    },
                                                    placeholder = "",
                                                    isError = callbookError != null
                                                )
                                                IosCardHorizontalDivider()
                                                IosCardInlineInputCell(
                                                    title = "Password",
                                                    value = callbookPass,
                                                    onValueChange = {
                                                        callbookPass = it
                                                        callbookError = null
                                                    },
                                                    placeholder = "",
                                                    isError = callbookError != null,
                                                    keyboardOptions = KeyboardOptions(
                                                        keyboardType = KeyboardType.Password,
                                                        autoCorrectEnabled = false
                                                    ),
                                                    visualTransformation = if (callbookPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                    trailingContent = {
                                                        val image = if (callbookPassVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                                        val description = if (callbookPassVisible) "Hide password" else "Show password"
                                                        androidx.compose.material3.IconButton(
                                                            onClick = { callbookPassVisible = !callbookPassVisible },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(imageVector = image, contentDescription = description, tint = IosTokens.placeholder, modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                )
                                            }
                                        } else {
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
                                                    androidx.compose.material3.IconButton(onClick = { callbookPassVisible = !callbookPassVisible }) {
                                                        Icon(imageVector = image, contentDescription = description)
                                                    }
                                                }
                                            )
                                        }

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
                                        if (isIosDesign) {
                                            IosFormCard {
                                                IosCardInlineInputCell(
                                                    title = "API Key",
                                                    value = logbookApiKeyInput,
                                                    onValueChange = {
                                                        logbookApiKeyInput = it.trim()
                                                        logbookError = null
                                                    },
                                                    placeholder = "",
                                                    isError = logbookError != null
                                                )
                                                IosCardHorizontalDivider()
                                                IosCardInlineInputCell(
                                                    title = "Callsign",
                                                    value = logbookSyncCallsignInput,
                                                    onValueChange = {
                                                        logbookSyncCallsignInput = CallsignHelper.filterCallsign(it, maxLength = 30)
                                                        logbookError = null
                                                    },
                                                    placeholder = "",
                                                    isError = logbookSyncCallsignInput.isNotBlank() && !CallsignHelper.isValidCallsign(logbookSyncCallsignInput)
                                                )
                                            }
                                        } else {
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
                                                    logbookSyncCallsignInput = CallsignHelper.filterCallsign(it, maxLength = 30)
                                                    logbookError = null
                                                },
                                                label = { Text("Logbook Callsign") },
                                                singleLine = true,
                                                isError = logbookSyncCallsignInput.isNotBlank() && !CallsignHelper.isValidCallsign(logbookSyncCallsignInput),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }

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
                                                                viewModel.updateSettings(s.copy(qrzApiKey = "", qrzLogSyncEnabled = true))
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
                            if (isIosDesign) {
                                IosAlertDialog(
                                    onDismissRequest = { showDisconnectCallbookDialog = false },
                                    title = "Disconnect Callsign Lookups",
                                    message = "Are you sure you want to disconnect QRZ.com Callsign Lookups? Auto-lookup of station details will be disabled.",
                                    confirmText = "Disconnect",
                                    confirmDestructive = true,
                                    onConfirm = {
                                        callbookUser = ""
                                        callbookPass = ""
                                        isEditingCallbook = false
                                        viewModel.updateQrzCredentials("", "")
                                        showDisconnectCallbookDialog = false
                                    },
                                    dismissText = "Cancel",
                                    onDismiss = { showDisconnectCallbookDialog = false }
                                )
                            } else {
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
                        }

                        // -------------------------------------------------------------
                        // Disconnect Logbook Sync Dialog
                        // -------------------------------------------------------------
                        if (showDisconnectLogbookDialog) {
                            if (isIosDesign) {
                                IosAlertDialog(
                                    onDismissRequest = { showDisconnectLogbookDialog = false },
                                    title = "Disconnect Logbook Sync",
                                    message = "Are you sure you want to disconnect QRZ Logbook synchronization for '${currentProfile?.logName}'?",
                                    confirmText = "Disconnect",
                                    confirmDestructive = true,
                                    onConfirm = {
                                        logbookApiKeyInput = ""
                                        isEditingLogbook = false
                                        currentProfile?.let { prof ->
                                            viewModel.updateProfile(prof.copy(qrzApiKey = ""))
                                        }
                                        val hasOtherProfileApiKey = profiles.any { it.id != currentProfile?.id && it.qrzApiKey.isNotBlank() }
                                        settings?.let { s ->
                                            viewModel.updateSettings(s.copy(qrzApiKey = "", qrzLogSyncEnabled = hasOtherProfileApiKey))
                                        }
                                        showDisconnectLogbookDialog = false
                                    },
                                    dismissText = "Cancel",
                                    onDismiss = { showDisconnectLogbookDialog = false }
                                )
                            } else {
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
                                            val hasOtherProfileApiKey = profiles.any { it.id != currentProfile?.id && it.qrzApiKey.isNotBlank() }
                                            settings?.let { s ->
                                                viewModel.updateSettings(s.copy(qrzApiKey = "", qrzLogSyncEnabled = hasOtherProfileApiKey))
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
                }
                
                SettingsPage.DISPLAY -> {
                    PremiumLockedContainer(
                        isLocked = settings?.isPremium != true,
                        featureTitle = "Display and Style Settings",
                        onUpgradeClick = { showPremiumDialogForFeature = "Display and Style Settings" }
                    ) {
                        var showColorPicker by remember { mutableStateOf(false) }

                        val isDarkTheme = when (settings?.themeMode) {
                            1 -> false
                            2 -> true
                            else -> androidx.compose.foundation.isSystemInDarkTheme()
                        }

                        val currentPrimary = settings?.primaryColor ?: com.example.data.DEFAULT_PRIMARY_COLOR
                        val displayColor = if (currentPrimary == com.example.data.DEFAULT_PRIMARY_COLOR && isDarkTheme) 0xFF3584E4L else currentPrimary
                        val iosDesignOn = settings?.liquidGlassEnabled ?: false

                        Column(verticalArrangement = Arrangement.spacedBy(if (isIosDesign) 14.dp else 8.dp)) {
                            Text(
                                text = "Theme Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                                modifier = if (isIosDesign) Modifier.padding(start = 6.dp) else Modifier
                            )

                            val themeMode = settings?.themeMode ?: 1
                            ThemeModeSelector(
                                selectedMode = themeMode,
                                animationsEnabled = settings?.animationsEnabled != false,
                                onModeSelected = { viewModel.updateThemeMode(it) }
                            )

                            Text(
                                text = "App Design",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                                modifier = if (isIosDesign) Modifier.padding(start = 6.dp) else Modifier.padding(top = 4.dp)
                            )

                            AppDesignSelector(
                                isIosDesignSelected = iosDesignOn,
                                animationsEnabled = settings?.animationsEnabled != false,
                                onDesignSelected = { useIos ->
                                    settings?.let { s -> viewModel.updateSettings(s.copy(liquidGlassEnabled = useIos)) }
                                }
                            )

                            if (isIosDesign) {
                                IosFormCard {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                            Text("UI Animations", style = MaterialTheme.typography.bodyLarge)
                                            Text("Enable or disable app animations", style = MaterialTheme.typography.bodySmall, color = IosTokens.placeholder)
                                        }
                                        Switch(
                                            checked = settings?.animationsEnabled ?: true,
                                            onCheckedChange = { enabled -> settings?.let { s -> viewModel.updateSettings(s.copy(animationsEnabled = enabled)) } }
                                        )
                                    }
                                }

                                Text(
                                    text = "Color Scheme",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IosTokens.placeholder,
                                    modifier = Modifier.padding(start = 6.dp)
                                )

                                IosFormCard {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showColorPicker = true }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .border(
                                                    width = 2.dp,
                                                    brush = Brush.sweepGradient(
                                                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                                    ),
                                                    shape = CircleShape
                                                )
                                                .padding(5.dp)
                                                .background(Color(displayColor), shape = CircleShape)
                                        )
                                        Text("Change Primary Color", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = IosTokens.tertiaryLabel,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IosCardHorizontalDivider()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.updatePrimaryColor(0xFF0050D1L) }
                                            .padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Reset to Default Color",
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            } else {
                                HorizontalDivider()

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text("UI Animations", style = MaterialTheme.typography.bodyLarge)
                                        Text("Enable or disable app animations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = settings?.animationsEnabled ?: true,
                                        onCheckedChange = { enabled -> settings?.let { s -> viewModel.updateSettings(s.copy(animationsEnabled = enabled)) } }
                                    )
                                }

                                Text("Color Scheme", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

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
                                                    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                                ),
                                                shape = CircleShape
                                            )
                                            .padding(6.dp)
                                            .background(Color(displayColor), shape = CircleShape)
                                    )
                                    Text("Change Primary Color", style = MaterialTheme.typography.bodyLarge)
                                }

                                OutlinedButton(
                                    onClick = { viewModel.updatePrimaryColor(0xFF0050D1L) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Reset to Default Color")
                                }
                            }

                            if (showColorPicker) {
                                val currentColor = displayColor
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(currentColor.toInt(), hsv)
                                val currentHue = hsv[0] / 360f
                                val currentSat = hsv[1]
                                val currentBri = hsv[2]
                                val spectrumColors = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                val pureHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), 1f)))
                                val brightnessColors = listOf(Color.Black, pureHueColor)

                                var customColorHex by remember(settings?.primaryColor, isDarkTheme) {
                                    val primary = settings?.primaryColor ?: 0xFF0050D1L
                                    val hexColor = if (primary == 0xFF0050D1L && isDarkTheme) 0xFF3584E4L else primary
                                    mutableStateOf(String.format(java.util.Locale.ROOT, "#%06X", (0xFFFFFF and hexColor.toInt())))
                                }

                                val onHexChange: (String) -> Unit = { input ->
                                    customColorHex = input.uppercase()
                                    if (customColorHex.matches(Regex("^#[0-9A-F]{6}\$"))) {
                                        try {
                                            val colorInt = android.graphics.Color.parseColor(customColorHex)
                                            viewModel.updatePrimaryColor(colorInt.toLong() and 0xFFFFFFFFL)
                                        } catch (_: Exception) {}
                                    }
                                }

                                if (isIosDesign) {
                                    IosModalSheet(
                                        onDismissRequest = { showColorPicker = false },
                                        title = "Pick a Color",
                                        trailingActionLabel = "Done",
                                        onTrailingAction = { showColorPicker = false }
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                                .padding(bottom = 20.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            IosFormCard {
                                                IosCardInlineInputCell(
                                                    title = "Hex Color",
                                                    value = customColorHex,
                                                    onValueChange = onHexChange,
                                                    placeholder = "",
                                                    trailingContent = {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(26.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(displayColor))
                                                        )
                                                    }
                                                )
                                            }
                                            IosFormCard {
                                                Column(
                                                    modifier = Modifier.padding(16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Text("Select Hue", style = MaterialTheme.typography.labelMedium, color = IosTokens.placeholder)
                                                    Canvas(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(44.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .pointerInput(currentSat, currentBri) {
                                                                detectTapGestures { offset ->
                                                                    val progress = (offset.x / size.width).coerceIn(0f, 1f)
                                                                    val color = android.graphics.Color.HSVToColor(floatArrayOf(progress * 360f, currentSat.coerceAtLeast(0.5f), currentBri.coerceAtLeast(0.5f)))
                                                                    viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                                }
                                                            }
                                                            .pointerInput(currentSat, currentBri) {
                                                                detectDragGestures { change, _ ->
                                                                    val progress = (change.position.x / size.width).coerceIn(0f, 1f)
                                                                    val color = android.graphics.Color.HSVToColor(floatArrayOf(progress * 360f, currentSat.coerceAtLeast(0.5f), currentBri.coerceAtLeast(0.5f)))
                                                                    viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                                }
                                                            }
                                                    ) {
                                                        drawRect(brush = Brush.horizontalGradient(spectrumColors), size = size)
                                                        drawLine(color = Color.White, start = Offset(currentHue * size.width, 0f), end = Offset(currentHue * size.width, size.height), strokeWidth = 4.dp.toPx())
                                                        drawLine(color = Color.Black, start = Offset(currentHue * size.width, 0f), end = Offset(currentHue * size.width, size.height), strokeWidth = 2.dp.toPx())
                                                    }
                                                    Text("Select Brightness", style = MaterialTheme.typography.labelMedium, color = IosTokens.placeholder)
                                                    Canvas(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(44.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .pointerInput(currentHue, currentSat) {
                                                                detectTapGestures { offset ->
                                                                    val progress = (offset.x / size.width).coerceIn(0f, 1f)
                                                                    val color = android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), progress))
                                                                    viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                                }
                                                            }
                                                            .pointerInput(currentHue, currentSat) {
                                                                detectDragGestures { change, _ ->
                                                                    val progress = (change.position.x / size.width).coerceIn(0f, 1f)
                                                                    val color = android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), progress))
                                                                    viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                                }
                                                            }
                                                    ) {
                                                        drawRect(brush = Brush.horizontalGradient(brightnessColors), size = size)
                                                        drawLine(color = Color.White, start = Offset(currentBri * size.width, 0f), end = Offset(currentBri * size.width, size.height), strokeWidth = 4.dp.toPx())
                                                        drawLine(color = Color.Black, start = Offset(currentBri * size.width, 0f), end = Offset(currentBri * size.width, size.height), strokeWidth = 2.dp.toPx())
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    AlertDialog(
                                        onDismissRequest = { showColorPicker = false },
                                        title = { Text("Pick a Color") }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
                                        text = {
                                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                                OutlinedTextField(
                                                    value = customColorHex,
                                                    onValueChange = onHexChange,
                                                    label = { Text("Hex Color") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Text("Select Hue", style = MaterialTheme.typography.labelMedium)
                                                Canvas(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .pointerInput(currentSat, currentBri) {
                                                            detectTapGestures { offset ->
                                                                val progress = (offset.x / size.width).coerceIn(0f, 1f)
                                                                val color = android.graphics.Color.HSVToColor(floatArrayOf(progress * 360f, currentSat.coerceAtLeast(0.5f), currentBri.coerceAtLeast(0.5f)))
                                                                viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                            }
                                                        }
                                                        .pointerInput(currentSat, currentBri) {
                                                            detectDragGestures { change, _ ->
                                                                val progress = (change.position.x / size.width).coerceIn(0f, 1f)
                                                                val color = android.graphics.Color.HSVToColor(floatArrayOf(progress * 360f, currentSat.coerceAtLeast(0.5f), currentBri.coerceAtLeast(0.5f)))
                                                                viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                            }
                                                        }
                                                ) {
                                                    drawRect(brush = Brush.horizontalGradient(spectrumColors), size = size)
                                                    drawLine(color = Color.White, start = Offset(currentHue * size.width, 0f), end = Offset(currentHue * size.width, size.height), strokeWidth = 4.dp.toPx())
                                                    drawLine(color = Color.Black, start = Offset(currentHue * size.width, 0f), end = Offset(currentHue * size.width, size.height), strokeWidth = 2.dp.toPx())
                                                }
                                                Text("Select Brightness", style = MaterialTheme.typography.labelMedium)
                                                Canvas(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .pointerInput(currentHue, currentSat) {
                                                            detectTapGestures { offset ->
                                                                val progress = (offset.x / size.width).coerceIn(0f, 1f)
                                                                val color = android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), progress))
                                                                viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                            }
                                                        }
                                                        .pointerInput(currentHue, currentSat) {
                                                            detectDragGestures { change, _ ->
                                                                val progress = (change.position.x / size.width).coerceIn(0f, 1f)
                                                                val color = android.graphics.Color.HSVToColor(floatArrayOf(currentHue * 360f, currentSat.coerceAtLeast(0.5f), progress))
                                                                viewModel.updatePrimaryColor((0xFFL shl 24) or (color.toLong() and 0xFFFFFFL))
                                                            }
                                                        }
                                                ) {
                                                    drawRect(brush = Brush.horizontalGradient(brightnessColors), size = size)
                                                    drawLine(color = Color.White, start = Offset(currentBri * size.width, 0f), end = Offset(currentBri * size.width, size.height), strokeWidth = 4.dp.toPx())
                                                    drawLine(color = Color.Black, start = Offset(currentBri * size.width, 0f), end = Offset(currentBri * size.width, size.height), strokeWidth = 2.dp.toPx())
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
                }
                
                SettingsPage.BACKUP -> {
                    com.example.ui.components.BackupRestoreSettingsPage(
                        viewModel = viewModel,
                        isLocked = settings?.isPremium != true,
                        onUpgradeClick = { showPremiumDialogForFeature = "Backup & Restore" }
                    )
                }
                SettingsPage.EQSL -> {
                    val isAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true
                    com.example.ui.components.EqslSettingsPage(
                        viewModel = viewModel,
                        currentProfile = currentProfile,
                        isAnimated = isAnimated
                    )
                }
                SettingsPage.LOTW -> {
                    val isAnimated = if (settings?.isPremium == true) settings?.animationsEnabled != false else true
                    com.example.ui.components.LotwSettingsPage(
                        viewModel = viewModel,
                        currentProfile = currentProfile,
                        isAnimated = isAnimated
                    )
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
                        val versionName = packageInfo?.versionName ?: com.example.BuildConfig.VERSION_NAME
                        var tapCount by remember { mutableStateOf(0) }
                        
                        Text(
                            text = "Version $versionName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = if (com.example.BuildConfig.DEBUG) {
                                Modifier.clickable {
                                    tapCount++
                                    if (tapCount >= 5) {
                                        tapCount = 0
                                        com.example.network.AppUpdateChecker.setSimulateUpdate(context, true)
                                        android.widget.Toast.makeText(context, "Simulating update prompt...", android.widget.Toast.LENGTH_SHORT).show()
                                        onSimulateUpdate?.invoke()
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        if (isIosDesign) {
                            IosFormCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (onTermsClick != null) {
                                                onTermsClick()
                                            } else {
                                                com.example.util.ExternalBrowserHelper.openUrl(
                                                    context,
                                                    com.example.network.PolicyUpdateChecker.TERMS_CONDITIONS_URL
                                                )
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Terms & Conditions", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open in browser",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IosCardHorizontalDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (onPrivacyPolicyClick != null) {
                                                onPrivacyPolicyClick()
                                            } else {
                                                com.example.util.ExternalBrowserHelper.openUrl(
                                                    context,
                                                    com.example.network.PolicyUpdateChecker.PRIVACY_POLICY_URL
                                                )
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Privacy Policy", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open in browser",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    if (onTermsClick != null) {
                                        onTermsClick()
                                    } else {
                                        com.example.util.ExternalBrowserHelper.openUrl(
                                            context,
                                            com.example.network.PolicyUpdateChecker.TERMS_CONDITIONS_URL
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(0.8f)
                            ) {
                                Text("Terms & Conditions")
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open in browser",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedButton(
                                onClick = {
                                    if (onPrivacyPolicyClick != null) {
                                        onPrivacyPolicyClick()
                                    } else {
                                        com.example.util.ExternalBrowserHelper.openUrl(
                                            context,
                                            com.example.network.PolicyUpdateChecker.PRIVACY_POLICY_URL
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(0.8f)
                            ) {
                                Text("Privacy Policy")
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open in browser",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                
                SettingsPage.PREMIUM -> {
                    val isLoadingDate = purchaseTime == null &&
                        settings?.isPremium == true &&
                        (isFetchingSubscriptionInfo || (isOnline && !hasExhaustedExpirationRetries))
                    val formattedDate = remember(purchaseTime, isLoadingDate, isOnline) {
                        when {
                            purchaseTime != null -> {
                                val calendar = java.util.Calendar.getInstance()
                                calendar.timeInMillis = purchaseTime
                                val dateFormat = java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.getDefault())
                                dateFormat.format(calendar.time)
                            }
                            isLoadingDate -> "Loading..."
                            !isOnline -> "Connect to internet to view"
                            else -> "Unavailable"
                        }
                    }

                    val isSubscriptionPaused by com.example.billing.SubscriptionFailsafeManager.isPaused.collectAsStateWithLifecycle()
                    val isPausedDueToClockTamper by com.example.billing.SubscriptionFailsafeManager.isPausedDueToClockTamper.collectAsStateWithLifecycle()
                    val offlineDays by com.example.billing.SubscriptionFailsafeManager.offlineDaysState.collectAsStateWithLifecycle()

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
                                            text = if (isPausedDueToClockTamper) {
                                                "Subscription Paused (Date Tampered)"
                                            } else {
                                                "Subscription Paused (Offline Failsafe)"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    val durationText = if (offlineDays > 7) "more than 7 days" else "7 days"
                                    Text(
                                        text = if (isPausedDueToClockTamper) {
                                            "Your phone's date has been tampered with while offline, so your subscription will remain paused until you reconnect to the internet. Reconnect to the internet to verify your subscription and immediately restore all premium features."
                                        } else {
                                            "Your subscription was paused because this device hasn't had an internet connection for $durationText. Connect to the internet to verify your subscription and immediately restore all premium features."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Button(
                                        onClick = {
                                            if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Still offline. Please connect to the internet to verify and reactivate your subscription.",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                com.example.billing.SubscriptionFailsafeManager.onDeviceOnline(
                                                    context = context,
                                                    coroutineScope = coroutineScope,
                                                    isPremiumCurrent = false,
                                                    onUnlock = { viewModel.unlockAllPremiumFeatures() },
                                                    onLock = { viewModel.pauseSubscription() }
                                                )
                                            }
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
                                                com.example.billing.BillingManager.openPlayStoreSubscriptions(context)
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
                                            description = "App themes, primary colors, iOS design & animations"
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
                                    OutlinedButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                billingManager.restorePurchases { hasSub ->
                                                    if (hasSub) {
                                                        com.example.ui.components.PremiumToastHelper.showPreviousPurchasesFound(context)
                                                        viewModel.unlockAllPremiumFeatures()
                                                    } else {
                                                        android.widget.Toast.makeText(context, "No active subscription found for this Google account", android.widget.Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp),
                                        shape = CircleShape
                                    ) {
                                        Text("Restore Purchases")
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "If you already have the subscription on other devices / from previous uses of the app, make sure that the account that you have made the purchase on is set as the account for the Play Store, and click \"Restore Purchases\" or \"Subscribe.\"",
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = if (isSplitView) "Settings" else when (currentPage) {
                            SettingsPage.MAIN -> "Settings"
                            SettingsPage.PERSONAL -> "Personal Information"
                            SettingsPage.LOGS -> "Log Profiles"
                            SettingsPage.EXTERNAL_SERVICES -> "External Services"
                            SettingsPage.QRZ -> "QRZ.com"
                            SettingsPage.EQSL -> "eQSL.cc"
                            SettingsPage.LOTW -> "LoTW"
                            SettingsPage.DISPLAY -> "Display and Style"
                            SettingsPage.BACKUP -> "Backup & Restore"
                            SettingsPage.ABOUT -> "About"
                            SettingsPage.PREMIUM -> "Premium Subscription"
                        },
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    ) 
                },
                navigationIcon = {
                    IosBackButton(onClick = {
                        if (isExternalSubPage) {
                            currentPage = SettingsPage.EXTERNAL_SERVICES
                        } else if (isSplitView || currentPage == SettingsPage.MAIN) {
                            onNavigateBack()
                        } else {
                            currentPage = SettingsPage.MAIN
                        }
                    })
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        val focusManager = LocalFocusManager.current
        if (isSplitView) {
            Row(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isIosDesign) {
                    IosFormCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            SettingsLeftMenuList(isSplitViewMode = true)
                        }
                    }

                    IosFormCard(
                        useElevatedFill = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(IosTokens.groupedBackground)
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                                .imePadding(),
                            verticalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            RenderSettingsPageContent(currentPage)
                        }
                    }
                } else {
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            SettingsLeftMenuList(isSplitViewMode = true)
                        }
                    }

                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                                .imePadding(),
                            verticalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            RenderSettingsPageContent(currentPage)
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { focusManager.clearFocus() },
                contentAlignment = Alignment.TopCenter
            ) {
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
                            val externalSubs = setOf(SettingsPage.QRZ, SettingsPage.EQSL, SettingsPage.LOTW)
                            val isForward = (initialState == SettingsPage.MAIN && targetState != SettingsPage.MAIN) ||
                                (initialState == SettingsPage.EXTERNAL_SERVICES && targetState in externalSubs)
                            if (settings?.isPremium == true && settings?.animationsEnabled == false) {
                                androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                            } else if (isForward) {
                                (slideInHorizontally(animationSpec = tween(300)) { width -> width } + fadeIn(animationSpec = tween(300))).togetherWith(slideOutHorizontally(animationSpec = tween(300)) { width -> -width } + fadeOut(animationSpec = tween(300)))
                            } else {
                                (slideInHorizontally(animationSpec = tween(300)) { width -> -width } + fadeIn(animationSpec = tween(300))).togetherWith(slideOutHorizontally(animationSpec = tween(300)) { width -> width } + fadeOut(animationSpec = tween(300)))
                            }
                        },
                        label = "settings_page_anim"
                    ) { page ->
                        RenderSettingsPageContent(page)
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

            val normalizedNewLogName = newLogName.trim().replace(Regex("\\s+"), " ")
            val isNameDuplicate = profiles.any { it.logName.trim().replace(Regex("\\s+"), " ").equals(normalizedNewLogName, ignoreCase = true) }

            val canCreate = isValidCallsign(newCallsign) && newLogName.trim().isNotBlank() && !isNameDuplicate && LocationHelper.isValidGridSquare(newGrid)
            val triggerLocationLookup: () -> Unit = {
                val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (hasFine || hasCoarse) {
                    if (!LocationHelper.isLocationEnabled(context)) {
                        LocationHelper.promptEnableLocation(context)
                    } else {
                        scope.launch {
                            val location = LocationHelper.requestCurrentLocation(context)
                            if (location != null) {
                                newGrid = LocationHelper.getGridSquare(location.latitude, location.longitude)
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    "Could not get current location. Make sure GPS/Location is enabled.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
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
            }
            if (pendingLocationRequest) {
                LaunchedEffect(Unit) {
                    if (!LocationHelper.isLocationEnabled(context)) {
                        LocationHelper.promptEnableLocation(context)
                        pendingLocationRequest = false
                    } else {
                        scope.launch {
                            val location = LocationHelper.requestCurrentLocation(context)
                            if (location != null) {
                                newGrid = LocationHelper.getGridSquare(location.latitude, location.longitude)
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    "Could not get current location. Make sure GPS/Location is enabled.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                            pendingLocationRequest = false
                        }
                    }
                }
            }

            if (isIosDesign) {
                IosModalSheet(
                    onDismissRequest = { showNewProfileDialog = false },
                    title = "New Log Profile",
                    leadingActionLabel = "Cancel",
                    trailingActionLabel = "Create",
                    trailingEnabled = canCreate,
                    onTrailingAction = {
                        viewModel.createProfileAndSetCurrent(
                            logName = newLogName.trim().ifEmpty { "New Log" },
                            callsign = newCallsign,
                            name = "",
                            gridSquare = newGrid,
                            qrzApiKey = ""
                        )
                        showNewProfileDialog = false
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
                        IosFormCard(hasError = isNameDuplicate) {
                            IosCardTextRow {
                                Text(
                                    text = "Log Name",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = if (isNameDuplicate) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                                IosBorderlessTextField(
                                    value = newLogName,
                                    onValueChange = { if (it.length <= 25) newLogName = it },
                                    placeholder = "",
                                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${newLogName.length}/25",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (newLogName.length == 25) MaterialTheme.colorScheme.error else IosTokens.placeholder
                                )
                            }
                            IosCardHorizontalDivider()
                            IosCardTextRow {
                                Text(
                                    text = "Callsign",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = if (newCallsignTouched && newCallsign.isNotBlank() && !isValidCallsign(newCallsign)) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                IosBorderlessTextField(
                                    value = newCallsign,
                                    onValueChange = {
                                        newCallsignTouched = true
                                        newCallsign = CallsignHelper.filterCallsign(it, maxLength = 30)
                                    },
                                    placeholder = "",
                                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            IosCardHorizontalDivider()
                            IosCardTextRow {
                                Text(
                                    text = "Grid Square",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = if (newGrid.isNotBlank() && !LocationHelper.isValidGridSquare(newGrid)) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                IosBorderlessTextField(
                                    value = newGrid,
                                    onValueChange = { newGrid = LocationHelper.filterGridSquare(it) },
                                    placeholder = "",
                                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (isNameDuplicate) {
                            Text(
                                text = "A log with that name already exists",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                        TextButton(
                            onClick = triggerLocationLookup,
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = "Use Location", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find using location")
                        }
                    }
                }
            } else {
                AlertDialog(
                    onDismissRequest = { showNewProfileDialog = false },
                    modifier = Modifier.imePadding(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    title = {
                        Text("New Log Profile", style = MaterialTheme.typography.headlineSmall)
                    },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                onValueChange = { newCallsign = CallsignHelper.filterCallsign(it, maxLength = 30) },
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
                                onValueChange = { newGrid = LocationHelper.filterGridSquare(it) },
                                label = { Text("Grid Square") },
                                singleLine = true,
                                isError = newGrid.isNotBlank() && !LocationHelper.isValidGridSquare(newGrid),
                                modifier = Modifier.fillMaxWidth()
                            )

                            TextButton(
                                onClick = triggerLocationLookup,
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
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showNewProfileDialog = false }
                        ) { Text("Cancel") }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            viewModel.createProfileAndSetCurrent(
                                logName = newLogName.trim().ifEmpty { "New Log" },
                                callsign = newCallsign,
                                name = "",
                                gridSquare = newGrid,
                                qrzApiKey = ""
                            )
                            showNewProfileDialog = false
                        }, enabled = canCreate) {
                            Text("Create")
                        }
                    }
                )
            }
        }

        // ADIF Import Flow Dialogs (hoisted outside Scaffold/imePadding so WindowInsets.ime is unconsumed)
        if (showInvalidLogDialog) {
            val invalidCalls = pendingAnalysis?.invalidQsoCallsigns.orEmpty()
            if (isIosDesign) {
                IosAlertDialog(
                    onDismissRequest = {
                        showInvalidLogDialog = false
                        pendingAnalysis = null
                    },
                    title = "Invalid Log",
                    message = "This log is invalid because no valid QSOs were found.",
                    confirmText = "OK",
                    onConfirm = {
                        showInvalidLogDialog = false
                        pendingAnalysis = null
                    },
                    customContent = if (invalidCalls.isNotEmpty()) {
                        {
                            Text(
                                text = "Invalid QSO callsigns:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 160.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                invalidCalls.forEach { call ->
                                    Text(text = "• $call", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    } else null
                )
            } else {
                AlertDialog(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    onDismissRequest = {
                        showInvalidLogDialog = false
                        pendingAnalysis = null
                    },
                    title = { Text("Invalid Log") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("This log is invalid because no valid QSOs were found.")
                            if (invalidCalls.isNotEmpty()) {
                                Text(
                                    text = "Invalid QSO callsigns:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    invalidCalls.forEach { call ->
                                        Text(
                                            text = "• $call",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            showInvalidLogDialog = false
                            pendingAnalysis = null
                        }) {
                            Text("OK")
                        }
                    }
                )
            }
        }

        if (showNoMatchingQsosDialog) {
            if (isIosDesign) {
                IosAlertDialog(
                    onDismissRequest = {
                        showNoMatchingQsosDialog = false
                        pendingAnalysis = null
                    },
                    title = "No Matching QSOs Found",
                    message = "No QSOs with the entered operator callsign and grid square were found in the log, so it will not be uploaded.",
                    confirmText = "OK",
                    onConfirm = {
                        showNoMatchingQsosDialog = false
                        pendingAnalysis = null
                    }
                )
            } else {
                AlertDialog(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    onDismissRequest = {
                        showNoMatchingQsosDialog = false
                        pendingAnalysis = null
                    },
                    title = { Text("No Matching QSOs Found") },
                    text = { Text("No QSOs with the entered operator callsign and grid square were found in the log, so it will not be uploaded.") },
                    confirmButton = {
                        Button(onClick = {
                            showNoMatchingQsosDialog = false
                            pendingAnalysis = null
                        }) {
                            Text("OK")
                        }
                    }
                )
            }
        }

        if (showPartialValidLogDialog) {
            val invalidCalls = pendingAnalysis?.invalidQsoCallsigns.orEmpty()
            if (isIosDesign) {
                IosAlertDialog(
                    onDismissRequest = {
                        showPartialValidLogDialog = false
                        pendingAnalysis = null
                    },
                    title = "Invalid QSOs Found",
                    message = "Invalid QSOs were found in this log. All of the valid QSOs will be loaded.",
                    confirmText = "OK",
                    onConfirm = {
                        showPartialValidLogDialog = false
                        val analysis = pendingAnalysis
                        if (analysis?.hasOperatorConflict == true) {
                            showOperatorConflictDialog = true
                        } else {
                            showFinalImportDialog = true
                        }
                    },
                    dismissText = "Cancel",
                    onDismiss = {
                        showPartialValidLogDialog = false
                        pendingAnalysis = null
                    },
                    customContent = if (invalidCalls.isNotEmpty()) {
                        {
                            Text(
                                text = "Invalid QSO callsigns:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 160.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                invalidCalls.forEach { call ->
                                    Text(text = "• $call", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    } else null
                )
            } else {
                AlertDialog(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    onDismissRequest = {
                        showPartialValidLogDialog = false
                        pendingAnalysis = null
                    },
                    title = { Text("Invalid QSOs Found") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Invalid QSOs were found in this log. All of the valid QSOs will be loaded.")
                            if (invalidCalls.isNotEmpty()) {
                                Text(
                                    text = "Invalid QSO callsigns:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    invalidCalls.forEach { call ->
                                        Text(
                                            text = "• $call",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            showPartialValidLogDialog = false
                            val analysis = pendingAnalysis
                            if (analysis?.hasOperatorConflict == true) {
                                showOperatorConflictDialog = true
                            } else {
                                showFinalImportDialog = true
                            }
                        }) {
                            Text("OK")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showPartialValidLogDialog = false
                            pendingAnalysis = null
                        }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }

        if (showOperatorConflictDialog) {
            val isCallsignValid = com.example.util.CallsignHelper.isValidCallsign(pendingOperatorCallsign)
            val isGridValid = com.example.util.LocationHelper.isValidGridSquare(pendingOperatorGridSquare)
            if (isIosDesign) {
                IosModalSheet(
                    onDismissRequest = {
                        showOperatorConflictDialog = false
                        pendingAnalysis = null
                    },
                    title = "Operator Information",
                    leadingActionLabel = "Cancel",
                    trailingActionLabel = "Continue",
                    trailingEnabled = isCallsignValid && isGridValid,
                    onTrailingAction = {
                        val analysis = pendingAnalysis
                        showOperatorConflictDialog = false
                        if (analysis != null) {
                            val filtered = com.example.util.AdifHelper.filterQsosByOperatorInfo(
                                analysis = analysis,
                                targetCallsign = pendingOperatorCallsign,
                                targetGridSquare = pendingOperatorGridSquare
                            )
                            if (filtered.isEmpty()) {
                                showNoMatchingQsosDialog = true
                            } else {
                                pendingImportQsos = filtered
                                showFinalImportDialog = true
                            }
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "There is conflicting information about the operator across different QSOs in this log. Please enter the correct operator information below. Only QSOs with this operator information will be uploaded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IosTokens.placeholder
                        )
                        IosFormCard {
                            IosCardInlineInputCell(
                                title = "Callsign",
                                value = pendingOperatorCallsign,
                                onValueChange = { pendingOperatorCallsign = com.example.util.CallsignHelper.filterCallsign(it) },
                                placeholder = "",
                                isError = pendingOperatorCallsign.isNotBlank() && !isCallsignValid,
                                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters)
                            )
                            IosCardHorizontalDivider()
                            IosCardInlineInputCell(
                                title = "Grid Square",
                                value = pendingOperatorGridSquare,
                                onValueChange = { pendingOperatorGridSquare = com.example.util.LocationHelper.filterGridSquare(it) },
                                placeholder = "",
                                isError = pendingOperatorGridSquare.isNotBlank() && !isGridValid,
                                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters)
                            )
                        }
                    }
                }
            } else {
                AlertDialog(
                    onDismissRequest = {
                        showOperatorConflictDialog = false
                        pendingAnalysis = null
                    },
                    modifier = Modifier.imePadding(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    title = {
                        Text(
                            "Conflicting Operator Information",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                "There is conflicting information about the operator across different QSOs in this log. Please enter the correct operator information below. Only QSOs with this operator information will be uploaded.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = pendingOperatorCallsign,
                                onValueChange = { pendingOperatorCallsign = com.example.util.CallsignHelper.filterCallsign(it) },
                                label = { Text("Callsign") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters),
                                isError = pendingOperatorCallsign.isNotBlank() && !isCallsignValid,
                                supportingText = {
                                    if (pendingOperatorCallsign.isNotBlank() && !isCallsignValid) {
                                        Text("Invalid callsign", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = pendingOperatorGridSquare,
                                onValueChange = { pendingOperatorGridSquare = com.example.util.LocationHelper.filterGridSquare(it) },
                                label = { Text("Grid Square") },
                                singleLine = true,
                                isError = pendingOperatorGridSquare.isNotBlank() && !isGridValid,
                                supportingText = {
                                    if (pendingOperatorGridSquare.isNotBlank() && !isGridValid) {
                                        Text("Invalid grid square", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showOperatorConflictDialog = false
                            pendingAnalysis = null
                        }) {
                            Text("Cancel")
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val analysis = pendingAnalysis
                                showOperatorConflictDialog = false
                                if (analysis != null) {
                                    val filtered = com.example.util.AdifHelper.filterQsosByOperatorInfo(
                                        analysis = analysis,
                                        targetCallsign = pendingOperatorCallsign,
                                        targetGridSquare = pendingOperatorGridSquare
                                    )
                                    if (filtered.isEmpty()) {
                                        showNoMatchingQsosDialog = true
                                    } else {
                                        pendingImportQsos = filtered
                                        showFinalImportDialog = true
                                    }
                                }
                            },
                            enabled = isCallsignValid && isGridValid
                        ) {
                            Text("Continue")
                        }
                    }
                )
            }
        }

        if (showFinalImportDialog) {
            val normalizedPendingName = pendingImportName.trim().replace(Regex("\\s+"), " ")
            val isNameDuplicate = profiles.any { it.logName.trim().replace(Regex("\\s+"), " ").equals(normalizedPendingName, ignoreCase = true) }
            if (isIosDesign) {
                IosModalSheet(
                    onDismissRequest = {
                        showFinalImportDialog = false
                        pendingAnalysis = null
                    },
                    title = if (isNameDuplicate) "Duplicate Log Name" else "Import Log",
                    leadingActionLabel = "Cancel",
                    trailingActionLabel = "Import",
                    trailingEnabled = pendingImportName.trim().isNotBlank() && !isNameDuplicate,
                    onTrailingAction = {
                        viewModel.importValidatedQsosAsNewProfile(
                            qsosToImport = pendingImportQsos,
                            profileName = pendingImportName.trim(),
                            callsign = pendingOperatorCallsign.trim().ifBlank { "N0CALL" },
                            gridSquare = pendingOperatorGridSquare.trim(),
                            apiKey = ""
                        )
                        showFinalImportDialog = false
                        pendingAnalysis = null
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
                        Text(
                            if (isNameDuplicate) {
                                "A log with this name already exists. Please enter a different name for this log."
                            } else {
                                "Enter a name for the imported log."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = IosTokens.placeholder
                        )
                        IosFormCard(hasError = isNameDuplicate) {
                            IosCardInlineInputCell(
                                title = "Log Name",
                                value = pendingImportName,
                                onValueChange = { if (it.length <= 25) pendingImportName = it },
                                placeholder = "",
                                isError = isNameDuplicate
                            )
                        }
                        Text(
                            text = "${pendingImportName.length}/25",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pendingImportName.length == 25) MaterialTheme.colorScheme.error else IosTokens.placeholder,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth().padding(end = 12.dp)
                        )
                    }
                }
            } else {
                AlertDialog(
                    onDismissRequest = {
                        showFinalImportDialog = false
                        pendingAnalysis = null
                    },
                    modifier = Modifier.imePadding(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    title = {
                        Text(
                            if (isNameDuplicate) "Duplicate Log Name" else "Import Log",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                if (isNameDuplicate) {
                                    "A log with this name already exists. Please enter a different name for this log."
                                } else {
                                    "Enter a name for the imported log."
                                },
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
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showFinalImportDialog = false
                                pendingAnalysis = null
                            }
                        ) {
                            Text("Cancel")
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.importValidatedQsosAsNewProfile(
                                    qsosToImport = pendingImportQsos,
                                    profileName = pendingImportName.trim(),
                                    callsign = pendingOperatorCallsign.trim().ifBlank { "N0CALL" },
                                    gridSquare = pendingOperatorGridSquare.trim(),
                                    apiKey = ""
                                )
                                showFinalImportDialog = false
                                pendingAnalysis = null
                            },
                            enabled = pendingImportName.trim().isNotBlank() && !isNameDuplicate
                        ) {
                            Text("Import")
                        }
                    }
                )
            }
        }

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

        if (showCancelSubscriptionDialog) {
            if (isIosDesign) {
                IosAlertDialog(
                    onDismissRequest = { showCancelSubscriptionDialog = false },
                    title = "Cancel Premium Subscription",
                    message = "To cancel your Premium subscription, you need to manage your subscriptions in the Google Play Store.",
                    confirmText = "Open Play Store",
                    onConfirm = {
                        showCancelSubscriptionDialog = false
                        com.example.billing.BillingManager.openPlayStoreSubscriptions(context)
                    },
                    dismissText = "Close",
                    onDismiss = { showCancelSubscriptionDialog = false }
                )
            } else {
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
                                com.example.billing.BillingManager.openPlayStoreSubscriptions(context)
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
    var logName by remember(profile) { mutableStateOf(profile.logName) }

    val hasNameChanged = logName.trim() != profile.logName.trim()
    val normalizedLogName = logName.trim().replace(Regex("\\s+"), " ")
    val isNameDuplicate = allProfiles.any { it.id != profile.id && it.logName.trim().replace(Regex("\\s+"), " ").equals(normalizedLogName, ignoreCase = true) }

    val isIosDesign = LocalLiquidGlassEnabled.current
    if (isIosDesign) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            IosFormCard(hasError = isNameDuplicate) {
                IosCardInlineInputCell(
                    title = "Log Name",
                    value = logName,
                    onValueChange = { if (it.length <= 25) logName = it },
                    placeholder = "",
                    isError = isNameDuplicate
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (isNameDuplicate) {
                    Text(
                        text = "A log with that name already exists, please enter a different one",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).padding(start = 12.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Text(
                    text = "${logName.length}/25",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (logName.length == 25) MaterialTheme.colorScheme.error else IosTokens.placeholder,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }

            Button(
                onClick = { onSave(profile.copy(logName = logName.trim())) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = hasNameChanged && logName.trim().isNotBlank() && !isNameDuplicate
            ) {
                Text("Save", textAlign = TextAlign.Center)
            }

            IosFormCard {
                IosCardInlineValueCell(title = "Callsign", value = profile.callsign)
                IosCardHorizontalDivider()
                IosCardInlineValueCell(title = "Grid Square", value = profile.gridSquare)
            }
            Text(
                text = "Callsign and Grid Square cannot be changed after a log is created.",
                style = MaterialTheme.typography.bodySmall,
                color = IosTokens.placeholder,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        return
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
        Button(
            onClick = { 
                onSave(profile.copy(logName = logName.trim())) 
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = hasNameChanged && logName.trim().isNotBlank() && !isNameDuplicate
        ) {
            Text("Save", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        OutlinedTextField(
            value = profile.callsign,
            onValueChange = {},
            readOnly = true,
            label = { Text("Callsign") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = profile.gridSquare,
            onValueChange = {},
            readOnly = true,
            label = { Text("Grid Square") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Callsign and Grid Square cannot be changed after a log is created.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

@Composable
fun ThemeModeSelector(selectedMode: Int, animationsEnabled: Boolean = true, onModeSelected: (Int) -> Unit) {
    val modes = listOf("System", "Light", "Dark")
    if (LocalLiquidGlassEnabled.current) {
        LiquidGlassSegmentedControl(
            options = modes,
            selectedIndex = selectedMode,
            onSelected = onModeSelected,
            animationsEnabled = animationsEnabled
        )
        return
    }
    var containerWidth by remember { mutableStateOf(0) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val currentSelectedMode by rememberUpdatedState(selectedMode)
    val currentOnModeSelected by rememberUpdatedState(onModeSelected)
    val density = LocalDensity.current

    val activeFraction = dragFraction ?: selectedMode.coerceIn(0, 2).toFloat()
    val targetOffset = with(density) { if (containerWidth == 0) 0.dp else ((containerWidth / 3f) * activeFraction).toDp() }
    val indicatorOffset by if (animationsEnabled && dragFraction == null) {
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
            .pointerInput(containerWidth) {
                if (containerWidth <= 0) return@pointerInput
                val segW = (containerWidth / 3f).coerceAtLeast(1f)
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        dragFraction = ((startOffset.x / segW) - 0.5f).coerceIn(0f, 2f)
                    },
                    onDragEnd = {
                        val finalIdx = kotlin.math.round(dragFraction ?: currentSelectedMode.toFloat()).toInt().coerceIn(0, 2)
                        dragFraction = null
                        if (finalIdx != currentSelectedMode) {
                            currentOnModeSelected(finalIdx)
                        }
                    },
                    onDragCancel = {
                        dragFraction = null
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = ((dragFraction ?: currentSelectedMode.toFloat()) + dragAmount / segW).coerceIn(0f, 2f)
                        dragFraction = next
                    }
                )
            }
    ) {
        if (containerWidth > 0) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(with(density) { (containerWidth / 3).toDp() })
                    .fillMaxHeight()
                    .padding(4.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
            )
        }
        
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val visualIdx = kotlin.math.round(activeFraction).toInt().coerceIn(0, 2)
            modes.forEachIndexed { index, title ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { currentOnModeSelected(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (visualIdx == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun AppDesignSelector(
    isIosDesignSelected: Boolean,
    animationsEnabled: Boolean = true,
    onDesignSelected: (Boolean) -> Unit
) {
    val designs = listOf("Android", "iOS")
    val selectedIndex = if (isIosDesignSelected) 1 else 0
    if (LocalLiquidGlassEnabled.current) {
        LiquidGlassSegmentedControl(
            options = designs,
            selectedIndex = selectedIndex,
            onSelected = { onDesignSelected(it == 1) },
            animationsEnabled = animationsEnabled
        )
        return
    }
    var containerWidth by remember { mutableStateOf(0) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnDesignSelected by rememberUpdatedState(onDesignSelected)
    val density = LocalDensity.current
    val isLightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f

    val activeFraction = dragFraction ?: selectedIndex.toFloat()
    val targetOffset = with(density) { if (containerWidth == 0) 0.dp else ((containerWidth / 2f) * activeFraction).toDp() }
    val indicatorOffset by if (animationsEnabled && dragFraction == null) {
        animateDpAsState(
            targetValue = targetOffset,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "designIndicatorOffset"
        )
    } else {
        androidx.compose.runtime.rememberUpdatedState(targetOffset)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(if (isLightBackground) Color.LightGray else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
            .onSizeChanged { containerWidth = it.width }
            .pointerInput(containerWidth) {
                if (containerWidth <= 0) return@pointerInput
                val segW = (containerWidth / 2f).coerceAtLeast(1f)
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        dragFraction = ((startOffset.x / segW) - 0.5f).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        val finalIdx = kotlin.math.round(dragFraction ?: currentSelectedIndex.toFloat()).toInt().coerceIn(0, 1)
                        dragFraction = null
                        if (finalIdx != currentSelectedIndex) {
                            currentOnDesignSelected(finalIdx == 1)
                        }
                    },
                    onDragCancel = {
                        dragFraction = null
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = ((dragFraction ?: currentSelectedIndex.toFloat()) + dragAmount / segW).coerceIn(0f, 1f)
                        dragFraction = next
                    }
                )
            }
    ) {
        if (containerWidth > 0) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(with(density) { (containerWidth / 2).toDp() })
                    .fillMaxHeight()
                    .padding(4.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val visualIdx = kotlin.math.round(activeFraction).toInt().coerceIn(0, 1)
            designs.forEachIndexed { index, title ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { currentOnDesignSelected(index == 1) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (visualIdx == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
