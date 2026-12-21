package com.example.ui.components

import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalContext
import com.example.billing.BillingManager
import com.example.ui.components.ios.IosCloseButton
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LocalLiquidGlassEnabled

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

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val screenHeight = maxHeight
            val isCompact = screenHeight < 760.dp

            val isIosDesign = LocalLiquidGlassEnabled.current
            Surface(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight),
                shape = RoundedCornerShape(if (isIosDesign) 28.dp else 24.dp),
                color = if (isIosDesign) IosTokens.listRowBackground else MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = if (isIosDesign) 14.dp else 8.dp,
                border = if (isIosDesign) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    PremiumUpgradeContent(
                        featureTitle = featureTitle,
                        onDismissRequest = onDismissRequest,
                        onUpgradeSuccess = onUpgradeSuccess,
                        billingManager = billingManager,
                        showDismissButtons = true,
                        isCompact = isCompact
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (showDismissButtons) 18.dp else 0.dp,
                vertical = if (showDismissButtons) (if (isCompact) 10.dp else 14.dp) else 0.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top close button row / Badge row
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
                        modifier = Modifier.size(if (isCompact) 14.dp else 16.dp)
                    )
                    Text(
                        text = if (hasFreeTrial) "1-WEEK FREE TRIAL" else "PREMIUM",
                        style = if (isCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (showDismissButtons && onDismissRequest != null) {
                if (LocalLiquidGlassEnabled.current) {
                    IosCloseButton(onClick = onDismissRequest)
                } else {
                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.size(if (isCompact) 32.dp else 36.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(if (isCompact) 18.dp else 22.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 8.dp))

        // Title
        Text(
            text = if (hasFreeTrial) "Try Premium Free for $freeTrialDays Days" else "Upgrade to Premium",
            style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        if (!featureTitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(if (isCompact) 3.dp else 6.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = if (isCompact) 2.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(if (isCompact) 12.dp else 14.dp)
                    )
                    Text(
                        text = "$featureTitle is a Premium feature",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 3.dp else 6.dp))

        Text(
            text = if (hasFreeTrial) "Enjoy full access free for 1 week. Cancel anytime before trial ends without being charged."
                   else "Unlock full functionality for your amateur radio operations:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 8.dp))

        // Feature List (concise and dynamically sized)
        if (isCompact) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CompactFeatureItem("Built-In DX Cluster with real-time spots")
                CompactFeatureItem("Display & style customization (themes, colors, iOS design)")
                CompactFeatureItem("QRZ.com integration & log synchronization")
                CompactFeatureItem("Unlimited log profiles (manage > 2 logs)")
                CompactFeatureItem("Export & import ADIF / CSV log files")
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 8.dp))

        Text(
            text = "Choose Your Subscription Plan:",
            style = if (isCompact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(if (isCompact) 3.dp else 6.dp))

        // Plan Cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 96.dp else 106.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Monthly Card
            PlanCard(
                title = "Monthly",
                price = monthlyPrice.ifBlank { "$3.00" },
                subtitle = "Billed monthly",
                badgeText = null,
                isSelected = !selectedPlanIsYearly,
                onClick = { selectedPlanIsYearly = false },
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            // Yearly Card
            PlanCard(
                title = "Yearly",
                price = yearlyPrice.ifBlank { "$24.90" },
                subtitle = "Billed annually",
                badgeText = "SAVE ~30%",
                isSelected = selectedPlanIsYearly,
                onClick = { selectedPlanIsYearly = true },
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 8.dp))

        // Subscribe Button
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
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 42.dp else 46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            val targetPrice = if (selectedPlanIsYearly) "${yearlyPrice.ifBlank { "$24.90" }}/yr" else "${monthlyPrice.ifBlank { "$3.00" }}/mo"
            val buttonText = if (hasFreeTrial) {
                "Start $freeTrialDays-Day Free Trial"
            } else {
                "Subscribe for $targetPrice"
            }
            Text(
                text = buttonText,
                style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (hasFreeTrial) {
            Spacer(modifier = Modifier.height(4.dp))
            val targetPeriodPrice = if (selectedPlanIsYearly) "${yearlyPrice.ifBlank { "$24.90" }}/year" else "${monthlyPrice.ifBlank { "$3.00" }}/month"
            Text(
                text = "Then $targetPeriodPrice after $freeTrialDays days. Cancel anytime.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))
        Text(
            text = if (hasFreeTrial) "No charge today. You can cancel anytime in Google Play at least 24 hours before the trial ends."
                   else "Cancel anytime in Google Play Store.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        if (showDismissButtons) {
            TextButton(
                onClick = {
                    billingManager.restorePurchases { hasSub ->
                        if (hasSub) {
                            PremiumToastHelper.showPreviousPurchasesFound(context)
                            onUpgradeSuccess()
                        } else {
                            android.widget.Toast.makeText(context, "No active subscription found for this Google account", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text(
                    text = "Restore Purchases",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (showDismissButtons && onDismissRequest != null) {
            Spacer(modifier = Modifier.height(if (isCompact) 6.dp else 10.dp))

            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 32.dp else 36.dp)
            ) {
                Text(
                    text = "Maybe Later",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (bottomContent != null) {
            bottomContent()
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
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp).padding(top = 2.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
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
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .border(2.dp, borderColor, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = if (isCompact) 4.dp else 6.dp)
        ) {
            if (badgeText != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(top = if (badgeText != null) 16.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = price,
                    style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
