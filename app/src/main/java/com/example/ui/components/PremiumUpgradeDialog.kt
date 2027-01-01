package com.example.ui.components

import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import com.example.ui.components.liquid.LiquidGlassButton as Button
import com.example.ui.components.liquid.LiquidGlassIconButton as IconButton
import com.example.ui.components.liquid.LiquidGlassOutlinedButton as OutlinedButton
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalContext
import com.example.billing.BillingManager
import com.example.network.PolicyUpdateChecker
import com.example.ui.components.ios.IosCloseButton
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LocalLiquidGlassAnimations
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.util.ExternalBrowserHelper

@Composable
fun PremiumUpgradeDialog(
    onDismissRequest: () -> Unit,
    onUpgradeSuccess: () -> Unit,
    featureTitle: String? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isInitialCheckRunning by remember { mutableStateOf(true) }
    val billingManager = remember {
        BillingManager(
            context = context,
            coroutineScope = coroutineScope,
            onPurchaseSuccess = {
                if (!isInitialCheckRunning) {
                    onUpgradeSuccess()
                }
            },
            autoQueryPurchasesOnInit = false
        )
    }

    LaunchedEffect(Unit) {
        val hasSub = try {
            billingManager.checkPurchasesAsync()
        } finally {
            isInitialCheckRunning = false
        }
        if (hasSub == true) {
            PremiumToastHelper.showPreviousPurchasesFound(context)
            onUpgradeSuccess()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            billingManager.endConnection()
        }
    }

    val animationsEnabled = LocalLiquidGlassAnimations.current
    val appearProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    var isDismissing by remember { mutableStateOf(false) }

    val animateOutAndPerform: (() -> Unit) -> Unit = { action ->
        if (!animationsEnabled) {
            action()
        } else if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                appearProgress.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
                action()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            appearProgress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 380f))
        } else {
            appearProgress.snapTo(1f)
        }
    }

    Dialog(
        onDismissRequest = { animateOutAndPerform(onDismissRequest) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f * appearProgress.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { animateOutAndPerform(onDismissRequest) }
                .padding(horizontal = 24.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val isIosDesign = LocalLiquidGlassEnabled.current

            Surface(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .graphicsLayer {
                        val p = appearProgress.value
                        val s = 0.86f + 0.14f * p
                        scaleX = s
                        scaleY = s
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {},
                shape = RoundedCornerShape(24.dp),
                color = if (isIosDesign) IosTokens.listRowBackground else MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 16.dp,
                border = if (isIosDesign) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    PremiumUpgradeContent(
                        featureTitle = featureTitle,
                        onDismissRequest = { animateOutAndPerform(onDismissRequest) },
                        onUpgradeSuccess = { animateOutAndPerform(onUpgradeSuccess) },
                        billingManager = billingManager,
                        showDismissButtons = true,
                        isCompact = true
                    )
                }
            }
        }
    }
}

@Composable
fun PremiumUpgradeContent(
    featureTitle: String?,
    onDismissRequest: (() -> Unit)? = null,
    onUpgradeSuccess: () -> Unit,
    billingManager: BillingManager,
    showDismissButtons: Boolean = true,
    isCompact: Boolean = false,
    bottomContent: (@Composable () -> Unit)? = null
) {
    var selectedPlanIsYearly by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val monthlyPrice by billingManager.monthlyPrice.collectAsState()
    val yearlyPrice by billingManager.yearlyPrice.collectAsState()
    val hasFreeTrial by billingManager.hasFreeTrial.collectAsState()
    val freeTrialDays by billingManager.freeTrialDays.collectAsState()
    val animationsEnabled = LocalLiquidGlassAnimations.current
    val isIosDesign = LocalLiquidGlassEnabled.current
    val effectiveTrialDays = freeTrialDays.coerceAtLeast(1)
    val uniformButtonHeight = if (isCompact) 40.dp else 42.dp
    val badgeLabel = when {
        !hasFreeTrial -> "PREMIUM"
        effectiveTrialDays == 7 -> "1-WEEK FREE TRIAL"
        else -> "$effectiveTrialDays-DAY FREE TRIAL"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (showDismissButtons) 14.dp else 0.dp,
                vertical = if (showDismissButtons) (if (isCompact) 10.dp else 14.dp) else 0.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 10.dp)
    ) {
        // Top badge & close button row matching PremiumUpgradeView.swift
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (showDismissButtons && onDismissRequest != null) Arrangement.SpaceBetween else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isCompact) 3.dp else 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(if (isCompact) 12.dp else 14.dp)
                    )
                    Text(
                        text = badgeLabel,
                        fontSize = if (isCompact) 11.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (showDismissButtons && onDismissRequest != null) {
                if (isIosDesign) {
                    IosCloseButton(onClick = onDismissRequest)
                } else {
                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Title
        Text(
            text = if (hasFreeTrial) "Try Premium Free for $effectiveTrialDays Days" else "Upgrade to Premium",
            fontSize = if (isCompact) 19.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        if (!featureTitle.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$featureTitle is a Premium feature",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        Text(
            text = "Unlock full functionality for your amateur radio operations:",
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )

        // Feature List (concise in popup to keep dialog compact; detailed on full page)
        if (isCompact) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CompactFeatureItem("Built-In DX Cluster with real-time spots")
                CompactFeatureItem("Display & style (themes, colors, iOS design)")
                CompactFeatureItem("QRZ.com integration & log synchronization")
                CompactFeatureItem("Unlimited log profiles (manage > 2 logs)")
                CompactFeatureItem("Export & import ADIF / CSV log files")
                CompactFeatureItem("Full multi-log backup & restore")
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PremiumFeatureItem(
                    title = "Built-In DX Cluster",
                    description = "Real-time cluster spots & filter by band"
                )
                PremiumFeatureItem(
                    title = "Display and Style Settings",
                    description = "App themes, primary colors, iOS design & animations"
                )
                PremiumFeatureItem(
                    title = "QRZ.com integration:",
                    description = "Callsign lookups and logbook synchronization"
                )
                PremiumFeatureItem(
                    title = "Unlimited Log Profiles",
                    description = "Create and manage more than 2 logs"
                )
                PremiumFeatureItem(
                    title = "Export Logs",
                    description = "Export your QSOs to ADIF (.adi) or CSV formats"
                )
                PremiumFeatureItem(
                    title = "Import Logs",
                    description = "Upload and import external ADIF log files"
                )
                PremiumFeatureItem(
                    title = "Backup & Restore",
                    description = "Create full multi-log backups and restore anytime"
                )
            }
        }

        Text(
            text = "Choose Your Subscription Plan:",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        )

        // Plan Cards matching iOS subtitles and selection scale, compact height in popup
        val displayMonthly = monthlyPrice.ifBlank { "—" }
        val displayYearly = yearlyPrice.ifBlank { "—" }
        val selectedPriceLoaded = if (selectedPlanIsYearly) yearlyPrice.isNotBlank() else monthlyPrice.isNotBlank()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 98.dp else 112.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlanCard(
                title = "Monthly",
                price = displayMonthly,
                subtitle = if (hasFreeTrial) "$effectiveTrialDays days free, then billed monthly" else "Billed monthly",
                badgeText = null,
                isSelected = !selectedPlanIsYearly,
                onClick = { selectedPlanIsYearly = false },
                animationsEnabled = animationsEnabled,
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            PlanCard(
                title = "Yearly",
                price = displayYearly,
                subtitle = if (hasFreeTrial) "$effectiveTrialDays days free, then billed annually" else "Billed annually",
                badgeText = "SAVE ~30%",
                isSelected = selectedPlanIsYearly,
                onClick = { selectedPlanIsYearly = true },
                animationsEnabled = animationsEnabled,
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // 1. Primary CTA Button (uniform height with Maybe Later & Restore Purchases)
        Button(
            onClick = {
                val activity = context.getActivity()
                if (activity != null) {
                    val planId = if (selectedPlanIsYearly) BillingManager.PLAN_YEARLY else BillingManager.PLAN_MONTHLY
                    billingManager.launchBillingFlow(activity, planId)
                } else {
                    android.widget.Toast.makeText(
                        context,
                        "Unable to start Google Play purchase flow. Please try again.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            },
            enabled = selectedPriceLoaded || monthlyPrice.isBlank() && yearlyPrice.isBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(uniformButtonHeight),
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            val targetPrice = if (selectedPlanIsYearly) "${yearlyPrice.ifBlank { "$24.90" }}/yr" else "${monthlyPrice.ifBlank { "$3.00" }}/mo"
            val buttonText = when {
                hasFreeTrial -> "Start $effectiveTrialDays-Day Free Trial"
                !selectedPriceLoaded -> "Loading..."
                else -> "Subscribe for $targetPrice"
            }
            Text(
                text = buttonText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // 2. Renewal summary caption matching iOS copy adapted for Google Play
        val targetPeriodPrice = if (selectedPlanIsYearly) "$displayYearly/year" else "$displayMonthly/month"
        Text(
            text = if (hasFreeTrial) {
                "After $effectiveTrialDays-day free trial, $targetPeriodPrice is charged to your Google Play account. Subscriptions renew automatically unless canceled at least 24 hours before the end of the current period in Google Play Store."
            } else {
                "Payment of $targetPeriodPrice is charged to your Google Play account. Subscriptions renew automatically unless canceled at least 24 hours before the end of the current period in Google Play Store."
            },
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // 3. "Maybe Later" BEFORE "Restore Purchases" — identical button size
        if (showDismissButtons && onDismissRequest != null) {
            OutlinedButton(
                onClick = onDismissRequest,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(uniformButtonHeight)
            ) {
                Text(
                    text = "Maybe Later",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // 4. "Restore Purchases" full-width capsule button — identical button size
        if (showDismissButtons) {
            OutlinedButton(
                onClick = {
                    billingManager.restorePurchases { hasSub ->
                        if (hasSub) {
                            PremiumToastHelper.showPreviousPurchasesFound(context)
                            onUpgradeSuccess()
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                "No active subscription found for this Google account",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(uniformButtonHeight)
            ) {
                Text(
                    text = "Restore Purchases",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (bottomContent != null) {
            bottomContent()
        }

        // 5. Legal links / buttons (Android design shows explicit capsule buttons; iOS shows sleek links)
        if (!isIosDesign) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.PRIVACY_POLICY_URL)
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(uniformButtonHeight)
                ) {
                    Text(
                        text = "Privacy Policy",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp)
                    )
                }
                OutlinedButton(
                    onClick = {
                        ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.TERMS_CONDITIONS_URL)
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(uniformButtonHeight)
                ) {
                    Text(
                        text = "Terms & Conditions",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.PRIVACY_POLICY_URL)
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Privacy Policy",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(11.dp)
                    )
                }
                Text(
                    text = "•",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.TERMS_CONDITIONS_URL)
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Terms & Conditions",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CompactFeatureItem(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun PremiumFeatureItem(
    title: String,
    description: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp).padding(top = 2.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlanCard(
    title: String,
    price: String,
    subtitle: String,
    badgeText: String?,
    isSelected: Boolean,
    onClick: () -> Unit,
    animationsEnabled: Boolean = true,
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
    val cardScale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.97f,
        animationSpec = if (animationsEnabled) spring(dampingRatio = 0.78f, stiffness = 450f) else tween(0),
        label = "planCardScale"
    )

    Card(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .border(2.dp, borderColor, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = if (isCompact) 5.dp else 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (badgeText != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = TextStyle(
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
            }

            Text(
                text = title,
                fontSize = if (isCompact) 11.5.sp else 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = price,
                fontSize = if (isCompact) 17.5.sp else 20.sp,
                lineHeight = if (isCompact) 22.sp else 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                fontSize = 9.5.sp,
                lineHeight = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

fun android.content.Context.getActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.getActivity()
    else -> null
}

object PremiumToastHelper {
    private var lastToastTime = 0L

    fun showPreviousPurchasesFound(context: android.content.Context) {
        val now = System.currentTimeMillis()
        if (now - lastToastTime > 4000) {
            lastToastTime = now
            android.widget.Toast.makeText(
                context,
                "Previous purchases were found, all premium features are unlocked",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    fun showWelcomePremium(context: android.content.Context) {
        val now = System.currentTimeMillis()
        if (now - lastToastTime > 4000) {
            lastToastTime = now
            android.widget.Toast.makeText(
                context,
                "Welcome to RadioLog Pro Premium! All features unlocked.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }
}
