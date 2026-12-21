package com.example.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.example.ui.components.liquid.LiquidGlassButton as Button
import com.example.ui.components.liquid.LiquidGlassIconButton as IconButton
import com.example.ui.components.liquid.LiquidGlassOutlinedButton as OutlinedButton
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.util.CallsignHelper
import com.example.util.LocationHelper
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.SettingsInputAntenna
import com.example.ui.QsoViewModel
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight

import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import com.example.network.PolicyUpdateChecker
import com.example.util.ExternalBrowserHelper
import com.example.ui.components.PremiumUpgradeDialog
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardTextRow
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LocalLiquidGlassEnabled

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    viewModel: QsoViewModel,
    onComplete: () -> Unit
) {
    val settings = viewModel.appSettings.collectAsStateWithLifecycle().value
    var step by remember { 
        mutableIntStateOf(if (settings != null && settings.currentLogProfileId != -1 && !settings.hasAcceptedPrivacyPolicy) 2 else 0) 
    }
    var logName by remember { mutableStateOf("") }
    var isCallsignFocused by remember { mutableStateOf(false) }
    var callsignTouched by remember { mutableStateOf(false) }
    var callsign by remember { mutableStateOf("") }
    var gridSquare by remember { mutableStateOf("") }
    val context = LocalContext.current
    
    val scope = rememberCoroutineScope()
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false) ||
            permissions.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false)) {
            if (!LocationHelper.isLocationEnabled(context)) {
                LocationHelper.promptEnableLocation(context)
            } else {
                scope.launch {
                    val location = LocationHelper.requestCurrentLocation(context)
                    if (location != null) {
                        gridSquare = LocationHelper.getGridSquare(location.latitude, location.longitude)
                    } else {
                        android.widget.Toast.makeText(context, "Unable to determine location. Please enable GPS or enter grid square manually.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(
                    text = when (step) {
                        0 -> ""
                        1 -> "Profile Setup"
                        2 -> "Privacy & Terms"
                        3 -> "Premium Upgrade"
                        else -> ""
                    },
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                ) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        val settings by viewModel.appSettings.collectAsStateWithLifecycle()
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (settings?.animationsEnabled == false) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (targetState > initialState) {
                    (slideInHorizontally(animationSpec = tween(300)) { width -> width } + fadeIn(animationSpec = tween(300))).togetherWith(slideOutHorizontally(animationSpec = tween(300)) { width -> -width } + fadeOut(animationSpec = tween(300)))
                } else {
                    (slideInHorizontally(animationSpec = tween(300)) { width -> -width } + fadeIn(animationSpec = tween(300))).togetherWith(slideOutHorizontally(animationSpec = tween(300)) { width -> width } + fadeOut(animationSpec = tween(300)))
                }
            },
            label = "onboarding_step_anim",
            modifier = Modifier.fillMaxSize().padding(padding).imePadding()
        ) { targetStep ->
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val minContentHeight = (maxHeight - 48.dp).coerceAtLeast(0.dp)
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = minContentHeight),
                        verticalArrangement = if (targetStep == 0) Arrangement.SpaceBetween else Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                    when (targetStep) {
                0 -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                    val isIosDesign = LocalLiquidGlassEnabled.current
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(if (isIosDesign) RoundedCornerShape(24.dp) else CircleShape)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF00C6FF),
                                        Color(0xFF0072FF)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SettingsInputAntenna,
                            contentDescription = "App Logo",
                            tint = Color.White,
                            modifier = Modifier.size(60.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        "Welcome To RadioLog Pro!",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    Text(
                        "Your ultimate companion for amateur radio logging.",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { step = 1 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Get Started")
                    }
                }
                1 -> {
                    Text(
                        "Let's set up your first log profile!",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    
                    val isIosDesign = LocalLiquidGlassEnabled.current
                    if (isIosDesign) {
                        IosFormCard {
                            IosCardTextRow {
                                Text(
                                    text = "Log Name",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IosBorderlessTextField(
                                    value = logName,
                                    onValueChange = { if (it.length <= 25) logName = it },
                                    placeholder = "",
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${logName.length}/25",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (logName.length == 25) MaterialTheme.colorScheme.error else IosTokens.placeholder
                                )
                            }
                            IosCardHorizontalDivider()
                            IosCardTextRow {
                                Text(
                                    text = "Callsign",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = if (callsignTouched && callsign.isNotBlank() && !isValidCallsign(callsign)) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                IosBorderlessTextField(
                                    value = callsign,
                                    onValueChange = {
                                        callsignTouched = true
                                        callsign = CallsignHelper.filterCallsign(it, maxLength = 30)
                                    },
                                    placeholder = "",
                                    textAlign = TextAlign.End,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            IosCardHorizontalDivider()
                            IosCardTextRow {
                                Text(
                                    text = "Grid Square",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = if (gridSquare.isNotBlank() && !LocationHelper.isValidGridSquare(gridSquare)) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                IosBorderlessTextField(
                                    value = gridSquare,
                                    onValueChange = { gridSquare = LocationHelper.filterGridSquare(it) },
                                    placeholder = "",
                                    textAlign = TextAlign.End,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (callsignTouched && callsign.isNotBlank() && !isValidCallsign(callsign)) {
                            Text(
                                text = "Please enter a valid callsign",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = logName,
                            onValueChange = { if (it.length <= 25) logName = it },
                            label = { Text("Log Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            supportingText = {
                                Text(
                                    text = "${logName.length}/25",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End,
                                    color = if (logName.length == 25) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )

                        OutlinedTextField(
                            value = callsign,
                            onValueChange = { callsign = CallsignHelper.filterCallsign(it, maxLength = 30) },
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
                            Text(
                                text = "Please enter a valid callsign",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth().padding(end = 16.dp, top = 2.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.End
                            )
                        }

                        OutlinedTextField(
                            value = gridSquare,
                            onValueChange = { gridSquare = LocationHelper.filterGridSquare(it) },
                            label = { Text("Grid Square") },
                            singleLine = true,
                            isError = gridSquare.isNotBlank() && !LocationHelper.isValidGridSquare(gridSquare),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    
                    TextButton(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                if (!LocationHelper.isLocationEnabled(context)) {
                                    LocationHelper.promptEnableLocation(context)
                                } else {
                                    scope.launch {
                                        val location = LocationHelper.requestCurrentLocation(context)
                                        if (location != null) {
                                            gridSquare = LocationHelper.getGridSquare(location.latitude, location.longitude)
                                        } else {
                                            android.widget.Toast.makeText(context, "Unable to determine location. Please enable GPS or enter grid square manually.", android.widget.Toast.LENGTH_SHORT).show()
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
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Button(
                        onClick = {
                            viewModel.createProfileAndSetCurrent(
                                logName = logName.trim(),
                                callsign = callsign.trim().uppercase(),
                                name = "",
                                gridSquare = gridSquare.trim()
                            )
                            step = 2
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        enabled = logName.isNotBlank() && isValidCallsign(callsign) && LocationHelper.isValidGridSquare(gridSquare)
                    ) {
                        Text("Continue")
                    }
                }
                2 -> {
                    var agreedToPolicies by remember { mutableStateOf(false) }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Please review our Privacy Policy and Terms & Conditions before continuing:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (LocalLiquidGlassEnabled.current) {
                            IosFormCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.PRIVACY_POLICY_URL)
                                        }
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Privacy Policy",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open Privacy Policy",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IosCardHorizontalDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.TERMS_CONDITIONS_URL)
                                        }
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Terms & Conditions",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open Terms & Conditions",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            // 1. External Privacy Policy Link Card
                            OutlinedCard(
                                onClick = {
                                    ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.PRIVACY_POLICY_URL)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Privacy Policy",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open Privacy Policy",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            // 2. External Terms & Conditions Link Card
                            OutlinedCard(
                                onClick = {
                                    ExternalBrowserHelper.openUrl(context, PolicyUpdateChecker.TERMS_CONDITIONS_URL)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Terms & Conditions",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open Terms & Conditions",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { agreedToPolicies = !agreedToPolicies }
                        ) {
                            Checkbox(
                                checked = agreedToPolicies,
                                onCheckedChange = { agreedToPolicies = it }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "I have read and agreed to the Privacy Policy and Terms & Conditions",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Button(
                            onClick = { 
                                viewModel.acceptPrivacyPolicy()
                                PolicyUpdateChecker.recordDefaultBaseline(context)
                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    try {
                                        PolicyUpdateChecker.recordCurrentBaseline(context)
                                    } catch (_: Exception) {}
                                }
                                step = 3
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            enabled = agreedToPolicies
                        ) {
                            Text("Continue")
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
                3 -> {
                    PremiumUpgradeDialog(
                        onDismissRequest = { onComplete() },
                        onUpgradeSuccess = {
                            viewModel.unlockAllPremiumFeatures()
                            onComplete()
                        }
                    )
                }
            }
            }
            }
        }
    }
}
}
