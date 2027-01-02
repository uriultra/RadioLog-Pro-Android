package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LogProfile
import com.example.network.ExternalLogbookService
import com.example.network.ExternalUploadResult
import com.example.security.SecureCredentialsStore
import com.example.ui.QsoViewModel
import com.example.ui.components.ios.IosAlertDialog
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardInlineInputCell
import com.example.ui.components.ios.IosCardTextRow
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosModalSheet
import com.example.ui.components.ios.IosSettingsIconBadge
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LiquidGlassButton as Button
import com.example.ui.components.liquid.LiquidGlassOutlinedButton as OutlinedButton
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.ui.theme.IosBadgeBlue
import com.example.ui.theme.IosBadgeIndigo
import com.example.ui.theme.IosBadgeTeal
import com.example.util.AdifHelper
import com.example.util.ExternalBrowserHelper
import com.example.util.NetworkMonitor
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
internal fun BackupRestoreSettingsPage(
    viewModel: QsoViewModel,
    isLocked: Boolean,
    onUpgradeClick: () -> Unit
) {
    val context = LocalContext.current
    val isIosDesign = LocalLiquidGlassEnabled.current
    var isWorking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            isWorking = true
            statusMessage = null
            viewModel.exportFullBackup(context, uri) { result ->
                isWorking = false
                result.onSuccess { msg ->
                    statusIsError = false
                    statusMessage = msg
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    statusIsError = true
                    statusMessage = err.localizedMessage ?: "Failed to create backup."
                    Toast.makeText(context, statusMessage, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    PremiumLockedContainer(
        isLocked = isLocked,
        featureTitle = "Backup & Restore",
        onUpgradeClick = onUpgradeClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val infoContent: @Composable ColumnScope.() -> Unit = {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Full Multi-Log Backup",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Save all log profiles, QSOs, display preferences, and locked station presets into a single ZIP backup file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp).padding(top = 1.dp)
                        )
                        Text(
                            text = "For security, account passwords and API keys (QRZ, eQSL, LoTW) are excluded from backups.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isIosDesign) {
                IosFormCard(content = infoContent)
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    content = infoContent
                )
            }

            Button(
                onClick = {
                    val dateFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    exportBackupLauncher.launch("RadioLogPro_Backup_${dateFmt.format(Date())}.zip")
                },
                enabled = !isWorking,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Working...")
                } else {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Full Backup")
                }
            }

            OutlinedButton(
                onClick = {
                    importBackupLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                },
                enabled = !isWorking,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Restore from Backup")
            }

            statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (statusIsError) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    } else {
                        Color(0xFF2E7D32).copy(alpha = 0.14f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (statusIsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (statusIsError) MaterialTheme.colorScheme.error else Color(0xFF2E7D32),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (statusIsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        val runRestore: (Boolean) -> Unit = { replaceAll ->
            pendingRestoreUri = null
            isWorking = true
            statusMessage = null
            viewModel.restoreFullBackup(context, uri, replaceExisting = replaceAll) { result ->
                isWorking = false
                result.onSuccess { summary ->
                    val msg = "Restored ${summary.profilesRestored} log(s) and ${summary.qsosRestored} QSO(s)" +
                        if (summary.duplicatesSkipped > 0) " (${summary.duplicatesSkipped} duplicates skipped)." else "."
                    statusIsError = false
                    statusMessage = msg
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    statusIsError = true
                    statusMessage = err.localizedMessage ?: "Restore failed."
                    Toast.makeText(context, statusMessage, Toast.LENGTH_LONG).show()
                }
            }
        }

        if (isIosDesign) {
            IosModalSheet(
                onDismissRequest = { pendingRestoreUri = null },
                title = "Restore Backup",
                leadingActionLabel = "Cancel"
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Choose how to restore this backup archive:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { runRestore(false) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Merge with Existing Logs")
                    }
                    OutlinedButton(
                        onClick = { runRestore(true) },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Replace All Logs", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        } else {
            AlertDialog(
                onDismissRequest = { pendingRestoreUri = null },
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                title = { Text("Restore Backup", fontWeight = FontWeight.Bold) },
                text = {
                    Text("Would you like to merge the backup with your existing logs (skipping duplicates) or replace all current logs?")
                },
                confirmButton = {
                    Button(onClick = { runRestore(false) }, shape = CircleShape) {
                        Text("Merge")
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { pendingRestoreUri = null }) {
                            Text("Cancel")
                        }
                        TextButton(onClick = { runRestore(true) }) {
                            Text("Replace All", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    }
}

@Composable
internal fun ExternalServicesListPage(
    isQrzPremiumLocked: Boolean,
    isQrzConnected: Boolean,
    qrzUsername: String,
    onOpenQrz: () -> Unit,
    onOpenEqsl: () -> Unit,
    onOpenLotw: () -> Unit
) {
    val context = LocalContext.current
    val isIosDesign = LocalLiquidGlassEnabled.current
    val credVersion by SecureCredentialsStore.version.collectAsStateWithLifecycle()

    val eqslUser = remember(credVersion) { SecureCredentialsStore.getEqslUsername(context) }
    val eqslPass = remember(credVersion) { SecureCredentialsStore.getEqslPassword(context) }
    val eqslNick = remember(credVersion) { SecureCredentialsStore.getEqslQthNickname(context) }
    val isEqslConnected = eqslUser.isNotBlank() && eqslPass.isNotBlank()

    val lotwUser = remember(credVersion) { SecureCredentialsStore.getLotwUsername(context) }
    val lotwPass = remember(credVersion) { SecureCredentialsStore.getLotwPassword(context) }
    val isLotwConnected = lotwUser.isNotBlank() && lotwPass.isNotBlank()

    val qrzSubtitle = when {
        isQrzPremiumLocked -> "Callsign lookups and logbook sync (Premium Feature)"
        isQrzConnected -> "Connected as ${qrzUsername.uppercase(Locale.US)}"
        else -> "Callsign lookups and logbook synchronization"
    }
    val eqslSubtitle = if (isEqslConnected) {
        if (eqslNick.isNotBlank()) "Connected as $eqslUser • $eqslNick" else "Connected as $eqslUser"
    } else {
        "Validate account and upload QSOs to eQSL.cc"
    }
    val lotwSubtitle = if (isLotwConnected) {
        "Connected as $lotwUser"
    } else {
        "ARRL LoTW confirmations and .tq8 upload"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isIosDesign) {
            @Composable
            fun ServiceRow(
                title: String,
                subtitle: String,
                icon: ImageVector,
                badgeColor: Color,
                showLock: Boolean = false,
                onClick: () -> Unit
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = IosTokens.tertiaryLabel,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            IosFormCard {
                ServiceRow(
                    title = "QRZ.com",
                    subtitle = qrzSubtitle,
                    icon = Icons.Default.Language,
                    badgeColor = IosBadgeTeal,
                    showLock = isQrzPremiumLocked,
                    onClick = onOpenQrz
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                ServiceRow(
                    title = "eQSL.cc",
                    subtitle = eqslSubtitle,
                    icon = Icons.Default.CloudUpload,
                    badgeColor = IosBadgeIndigo,
                    onClick = onOpenEqsl
                )
                IosCardHorizontalDivider(startIndent = 58.dp, endIndent = 0.dp)
                ServiceRow(
                    title = "LoTW",
                    subtitle = lotwSubtitle,
                    icon = Icons.Default.CloudSync,
                    badgeColor = IosBadgeBlue,
                    onClick = onOpenLotw
                )
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("QRZ.com")
                                if (isQrzPremiumLocked) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        supportingContent = { Text(qrzSubtitle) },
                        leadingContent = {
                            Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable(onClick = onOpenQrz),
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text("eQSL.cc") },
                        supportingContent = { Text(eqslSubtitle) },
                        leadingContent = {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable(onClick = onOpenEqsl),
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text("LoTW") },
                        supportingContent = { Text(lotwSubtitle) },
                        leadingContent = {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable(onClick = onOpenLotw),
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                }
            }
        }

        Text(
            text = "External service credentials are encrypted on-device with Android KeyStore and never stored in the log database.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (isIosDesign) Modifier.padding(horizontal = 6.dp) else Modifier
        )
    }
}

@Composable
internal fun EqslSettingsPage(
    viewModel: QsoViewModel,
    currentProfile: LogProfile?,
    isAnimated: Boolean
) {
    val context = LocalContext.current
    val isIosDesign = LocalLiquidGlassEnabled.current
    val scope = rememberCoroutineScope()
    val credVersion by SecureCredentialsStore.version.collectAsStateWithLifecycle()

    val savedUser = remember(credVersion) { SecureCredentialsStore.getEqslUsername(context) }
    val savedPass = remember(credVersion) { SecureCredentialsStore.getEqslPassword(context) }
    val savedNick = remember(credVersion) { SecureCredentialsStore.getEqslQthNickname(context) }
    val isConnected = savedUser.isNotBlank() && savedPass.isNotBlank()

    var isEditing by remember { mutableStateOf(false) }
    var userInput by remember { mutableStateOf(savedUser) }
    var passInput by remember { mutableStateOf(savedPass) }
    var nickInput by remember { mutableStateOf(savedNick) }
    var passVisible by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDisconnectDialog by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadResult by remember { mutableStateOf<ExternalUploadResult?>(null) }

    LaunchedEffect(savedUser, savedPass, savedNick) {
        if (!isEditing) {
            userInput = savedUser
            passInput = savedPass
            nickInput = savedNick
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "eQSL.cc Account",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary
        )

        AnimatedContent(
            targetState = isConnected && !isEditing,
            transitionSpec = {
                if (!isAnimated) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (targetState) {
                    (fadeIn(tween(350)) + expandVertically(tween(350)) + slideInVertically(tween(350)) { -it / 6 })
                        .togetherWith(fadeOut(tween(250)) + shrinkVertically(tween(250)))
                } else {
                    (fadeIn(tween(350)) + expandVertically(tween(350)) + slideInVertically(tween(350)) { it / 6 })
                        .togetherWith(fadeOut(tween(250)) + shrinkVertically(tween(250)))
                }
            },
            label = "EqslConnectionStateTransition"
        ) { connectedState ->
            if (connectedState) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val connectedContent: @Composable ColumnScope.() -> Unit = {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF2E7D32),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "eQSL.cc Connected",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Username / Callsign",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = savedUser,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = "QTH Nickname",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = savedNick.ifBlank { "Default" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        userInput = savedUser
                                        passInput = savedPass
                                        nickInput = savedNick
                                        validationError = null
                                        isEditing = true
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Change")
                                }
                                Button(
                                    onClick = { showDisconnectDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Disconnect")
                                }
                            }
                        }
                    }

                    if (isIosDesign) {
                        IosFormCard(content = connectedContent)
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            content = connectedContent
                        )
                    }

                    Button(
                        onClick = {
                            val profile = currentProfile ?: return@Button
                            isUploading = true
                            uploadResult = null
                            viewModel.uploadProfileToEqsl(context, profile.id) { res ->
                                isUploading = false
                                uploadResult = res
                            }
                        },
                        enabled = !isUploading && currentProfile != null,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Uploading to eQSL...")
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload '${currentProfile?.logName ?: "Current Log"}' to eQSL")
                        }
                    }
                    uploadResult?.let { UploadResultBanner(it) }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isIosDesign) {
                        IosFormCard {
                            IosCardInlineInputCell(
                                title = "Username",
                                value = userInput,
                                onValueChange = {
                                    userInput = it.uppercase(Locale.US)
                                    validationError = null
                                },
                                placeholder = "",
                                isError = validationError != null,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                            )
                            IosCardHorizontalDivider()
                            IosCardInlineInputCell(
                                title = "Password",
                                value = passInput,
                                onValueChange = {
                                    passInput = it
                                    validationError = null
                                },
                                placeholder = "",
                                isError = validationError != null,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    autoCorrectEnabled = false
                                ),
                                visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingContent = {
                                    androidx.compose.material3.IconButton(
                                        onClick = { passVisible = !passVisible },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            if (passVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle password visibility",
                                            tint = IosTokens.placeholder,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                            IosCardHorizontalDivider()
                            IosCardInlineInputCell(
                                title = "QTH Nickname",
                                value = nickInput,
                                onValueChange = {
                                    nickInput = it
                                    validationError = null
                                },
                                placeholder = ""
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = userInput,
                            onValueChange = {
                                userInput = it.uppercase(Locale.US)
                                validationError = null
                            },
                            label = { Text("eQSL Username / Callsign") },
                            singleLine = true,
                            isError = validationError != null,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = {
                                passInput = it
                                validationError = null
                            },
                            label = { Text("eQSL Password") },
                            singleLine = true,
                            isError = validationError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false
                            ),
                            visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                androidx.compose.material3.IconButton(onClick = { passVisible = !passVisible }) {
                                    Icon(
                                        if (passVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle password visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = nickInput,
                            onValueChange = {
                                nickInput = it
                                validationError = null
                            },
                            label = { Text("QTH Nickname (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AnimatedVisibility(
                        visible = validationError != null,
                        enter = if (isAnimated) fadeIn(tween(200)) + expandVertically(tween(200)) else EnterTransition.None,
                        exit = if (isAnimated) fadeOut(tween(200)) + shrinkVertically(tween(200)) else ExitTransition.None
                    ) {
                        validationError?.let { err ->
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
                        if (isEditing) {
                            OutlinedButton(
                                onClick = {
                                    isEditing = false
                                    validationError = null
                                    userInput = savedUser
                                    passInput = savedPass
                                    nickInput = savedNick
                                },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                        }

                        Button(
                            onClick = {
                                val u = userInput.trim().uppercase(Locale.US)
                                val p = passInput
                                val n = nickInput.trim()
                                if (u.isBlank() || p.isBlank()) {
                                    validationError = "Please enter both username/callsign and password."
                                    return@Button
                                }
                                if (!NetworkMonitor.isCurrentlyOnline(context)) {
                                    validationError = "You don't have an internet connection."
                                    return@Button
                                }
                                scope.launch {
                                    isChecking = true
                                    validationError = null
                                    val res = viewModel.validateEqslCredentials(u, p, n)
                                    isChecking = false
                                    if (res.success) {
                                        SecureCredentialsStore.setEqslUsername(u, context)
                                        SecureCredentialsStore.setEqslPassword(p, context)
                                        SecureCredentialsStore.setEqslQthNickname(n, context)
                                        isEditing = false
                                        uploadResult = null
                                        Toast.makeText(context, "eQSL.cc connected.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        validationError = if (!NetworkMonitor.isCurrentlyOnline(context)) {
                                            "You don't have an internet connection."
                                        } else {
                                            res.message.ifBlank { "Invalid eQSL.cc credentials." }
                                        }
                                    }
                                }
                            },
                            enabled = !isChecking && userInput.isNotBlank() && passInput.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Verifying...")
                            } else {
                                Text(if (isEditing) "Save" else "Connect")
                            }
                        }
                    }
                }
            }
        }

        if (showDisconnectDialog) {
            val doDisconnect = {
                SecureCredentialsStore.clearEqslCredentials(context)
                userInput = ""
                passInput = ""
                nickInput = ""
                isEditing = false
                validationError = null
                uploadResult = null
                showDisconnectDialog = false
            }
            if (isIosDesign) {
                IosAlertDialog(
                    onDismissRequest = { showDisconnectDialog = false },
                    title = "Disconnect eQSL.cc",
                    message = "Are you sure you want to disconnect your eQSL.cc account?",
                    confirmText = "Disconnect",
                    confirmDestructive = true,
                    onConfirm = doDisconnect,
                    dismissText = "Cancel",
                    onDismiss = { showDisconnectDialog = false }
                )
            } else {
                AlertDialog(
                    onDismissRequest = { showDisconnectDialog = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    title = { Text("Disconnect eQSL.cc") },
                    text = { Text("Are you sure you want to disconnect your eQSL.cc account?") },
                    confirmButton = {
                        TextButton(onClick = doDisconnect) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDisconnectDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
internal fun LotwSettingsPage(
    viewModel: QsoViewModel,
    currentProfile: LogProfile?,
    isAnimated: Boolean
) {
    val context = LocalContext.current
    val isIosDesign = LocalLiquidGlassEnabled.current
    val scope = rememberCoroutineScope()
    val credVersion by SecureCredentialsStore.version.collectAsStateWithLifecycle()

    val savedUser = remember(credVersion) { SecureCredentialsStore.getLotwUsername(context) }
    val savedPass = remember(credVersion) { SecureCredentialsStore.getLotwPassword(context) }
    val savedLastQsl = remember(credVersion) { SecureCredentialsStore.getLotwLastQsl(context) }
    val isConnected = savedUser.isNotBlank() && savedPass.isNotBlank()

    var isEditing by remember { mutableStateOf(false) }
    var userInput by remember { mutableStateOf(savedUser) }
    var passInput by remember { mutableStateOf(savedPass) }
    var passVisible by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDisconnectDialog by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncResult by remember { mutableStateOf<ExternalUploadResult?>(null) }
    var isUploadingTq8 by remember { mutableStateOf(false) }
    var uploadTq8Result by remember { mutableStateOf<ExternalUploadResult?>(null) }

    val tq8PickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isUploadingTq8 = true
            uploadTq8Result = null
            viewModel.uploadLotwTq8Uri(context, uri) { res ->
                isUploadingTq8 = false
                uploadTq8Result = res
            }
        }
    }

    LaunchedEffect(savedUser, savedPass) {
        if (!isEditing) {
            userInput = savedUser
            passInput = savedPass
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isAnimated) Modifier.animateContentSize() else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "ARRL LoTW Account",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary
        )

        AnimatedContent(
            targetState = isConnected && !isEditing,
            transitionSpec = {
                if (!isAnimated) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (targetState) {
                    (fadeIn(tween(350)) + expandVertically(tween(350)) + slideInVertically(tween(350)) { -it / 6 })
                        .togetherWith(fadeOut(tween(250)) + shrinkVertically(tween(250)))
                } else {
                    (fadeIn(tween(350)) + expandVertically(tween(350)) + slideInVertically(tween(350)) { it / 6 })
                        .togetherWith(fadeOut(tween(250)) + shrinkVertically(tween(250)))
                }
            },
            label = "LotwConnectionStateTransition"
        ) { connectedState ->
            if (connectedState) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val connectedContent: @Composable ColumnScope.() -> Unit = {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF2E7D32),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "LoTW Connected",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Username",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = savedUser,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (savedLastQsl.isNotBlank()) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "Last QSL",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = savedLastQsl,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        userInput = savedUser
                                        passInput = savedPass
                                        validationError = null
                                        isEditing = true
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Change")
                                }
                                Button(
                                    onClick = { showDisconnectDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Disconnect")
                                }
                            }
                        }
                    }

                    if (isIosDesign) {
                        IosFormCard(content = connectedContent)
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            content = connectedContent
                        )
                    }

                    Button(
                        onClick = {
                            val profile = currentProfile ?: return@Button
                            isSyncing = true
                            syncResult = null
                            viewModel.syncProfileLotwConfirmations(context, profile.id) { res ->
                                isSyncing = false
                                syncResult = ExternalUploadResult(res.success, res.message)
                            }
                        },
                        enabled = !isSyncing && currentProfile != null,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Syncing with LoTW...")
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sync LoTW Confirmations")
                        }
                    }
                    syncResult?.let { UploadResultBanner(it) }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isIosDesign) {
                        IosFormCard {
                            IosCardInlineInputCell(
                                title = "Username",
                                value = userInput,
                                onValueChange = {
                                    userInput = it
                                    validationError = null
                                },
                                placeholder = ""
                            )
                            IosCardHorizontalDivider()
                            IosCardInlineInputCell(
                                title = "Password",
                                value = passInput,
                                onValueChange = {
                                    passInput = it
                                    validationError = null
                                },
                                placeholder = "",
                                isError = validationError != null,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    autoCorrectEnabled = false
                                ),
                                visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingContent = {
                                    androidx.compose.material3.IconButton(
                                        onClick = { passVisible = !passVisible },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            if (passVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle password visibility",
                                            tint = IosTokens.placeholder,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = userInput,
                            onValueChange = {
                                userInput = it
                                validationError = null
                            },
                            label = { Text("LoTW Username") },
                            singleLine = true,
                            isError = validationError != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = {
                                passInput = it
                                validationError = null
                            },
                            label = { Text("LoTW Password") },
                            singleLine = true,
                            isError = validationError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false
                            ),
                            visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                androidx.compose.material3.IconButton(onClick = { passVisible = !passVisible }) {
                                    Icon(
                                        if (passVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle password visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AnimatedVisibility(
                        visible = validationError != null,
                        enter = if (isAnimated) fadeIn(tween(200)) + expandVertically(tween(200)) else EnterTransition.None,
                        exit = if (isAnimated) fadeOut(tween(200)) + shrinkVertically(tween(200)) else ExitTransition.None
                    ) {
                        validationError?.let { err ->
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
                        if (isEditing) {
                            OutlinedButton(
                                onClick = {
                                    isEditing = false
                                    validationError = null
                                    userInput = savedUser
                                    passInput = savedPass
                                },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                        }
                        Button(
                            onClick = {
                                val u = userInput.trim()
                                val p = passInput
                                if (u.isBlank() || p.isBlank()) {
                                    validationError = "Please enter both LoTW username and password."
                                    return@Button
                                }
                                if (!NetworkMonitor.isCurrentlyOnline(context)) {
                                    validationError = "You don't have an internet connection."
                                    return@Button
                                }
                                scope.launch {
                                    isChecking = true
                                    validationError = null
                                    val res = viewModel.validateLotwCredentials(u, p)
                                    isChecking = false
                                    if (res.success) {
                                        SecureCredentialsStore.setLotwUsername(u, context)
                                        SecureCredentialsStore.setLotwPassword(p, context)
                                        isEditing = false
                                        syncResult = null
                                        Toast.makeText(context, "LoTW connected.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        validationError = if (!NetworkMonitor.isCurrentlyOnline(context)) {
                                            "You don't have an internet connection."
                                        } else {
                                            res.message.ifBlank { "Invalid LoTW username or password." }
                                        }
                                    }
                                }
                            },
                            enabled = !isChecking && userInput.isNotBlank() && passInput.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Verifying...")
                            } else {
                                Text(if (isEditing) "Save" else "Connect")
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        Text(
            text = "Signed Log Upload (.tq8)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary
        )

        val infoContent: @Composable ColumnScope.() -> Unit = {
            Row(
                modifier = Modifier.padding(14.dp),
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
                    text = "ARRL LoTW requires QSOs to be cryptographically signed into a .tq8 file using ARRL TrustedQSL (TQSL) before uploading. Export your log as ADIF, sign it in TQSL, then upload the .tq8 file here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (isIosDesign) {
            IosFormCard(content = infoContent)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                content = infoContent
            )
        }

        OutlinedButton(
            onClick = { tq8PickerLauncher.launch(arrayOf("*/*")) },
            enabled = !isUploadingTq8,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isUploadingTq8) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Uploading .tq8...")
            } else {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Upload Signed .tq8 File")
            }
        }
        uploadTq8Result?.let { UploadResultBanner(it) }

        OutlinedButton(
            onClick = { ExternalBrowserHelper.openUrl(context, ExternalLogbookService.LOTW_PORTAL_URL) },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Open LoTW Website")
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        }

        if (showDisconnectDialog) {
            val doDisconnect = {
                SecureCredentialsStore.clearLotwCredentials(context)
                userInput = ""
                passInput = ""
                isEditing = false
                validationError = null
                syncResult = null
                showDisconnectDialog = false
            }
            if (isIosDesign) {
                IosAlertDialog(
                    onDismissRequest = { showDisconnectDialog = false },
                    title = "Disconnect LoTW",
                    message = "Are you sure you want to disconnect your ARRL LoTW account?",
                    confirmText = "Disconnect",
                    confirmDestructive = true,
                    onConfirm = doDisconnect,
                    dismissText = "Cancel",
                    onDismiss = { showDisconnectDialog = false }
                )
            } else {
                AlertDialog(
                    onDismissRequest = { showDisconnectDialog = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    title = { Text("Disconnect LoTW") },
                    text = { Text("Are you sure you want to disconnect your ARRL LoTW account?") },
                    confirmButton = {
                        TextButton(onClick = doDisconnect) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDisconnectDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun UploadResultBanner(result: ExternalUploadResult) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (result.success) Color(0xFF2E7D32).copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (result.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (result.success) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = result.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun PotaActivationExportDialog(
    activations: List<AdifHelper.PotaActivationSummary>,
    onSelectActivation: (AdifHelper.PotaActivationSummary) -> Unit,
    onDismiss: () -> Unit
) {
    val isIosDesign = LocalLiquidGlassEnabled.current
    val content: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activations.isEmpty()) {
                Text(
                    text = "No POTA activations found in this log. Add your park reference in 'My Park / Summit Ref' when logging QSOs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                activations.forEach { act ->
                    val cardBody: @Composable ColumnScope.() -> Unit = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectActivation(act) }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${act.parkRef} • ${act.utcDate}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${act.qsos.size} QSO${if (act.qsos.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = act.suggestedFilename,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            act.validationIssues.forEach { issue ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                    Text(issue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            act.warnings.forEach { warn ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Warning, null, tint = Color(0xFFE65100), modifier = Modifier.size(14.dp))
                                    Text(warn, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE65100))
                                }
                            }
                        }
                    }
                    if (isIosDesign) {
                        IosFormCard(content = cardBody)
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            content = cardBody
                        )
                    }
                }
            }
        }
    }

    if (isIosDesign) {
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = "Export POTA Activation",
            leadingActionLabel = "Close",
            content = content
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = { Text("Export POTA Activation", fontWeight = FontWeight.Bold) },
            text = { Column { content() } },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        )
    }
}

@Composable
internal fun CabrilloExportDialog(
    initialContest: String = "GENERAL",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var contestName by remember { mutableStateOf(initialContest) }
    val isIosDesign = LocalLiquidGlassEnabled.current
    if (isIosDesign) {
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = "Cabrillo Contest Export",
            leadingActionLabel = "Cancel",
            trailingActionLabel = "Export",
            onTrailingAction = { onConfirm(contestName.trim().ifBlank { "GENERAL" }) },
            dismissOnTrailingAction = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IosFormCard {
                    IosCardTextRow(minHeight = 50.dp) {
                        IosBorderlessTextField(
                            value = contestName,
                            onValueChange = { contestName = it.uppercase().take(40) },
                            placeholder = "Contest Name",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = { Text("Cabrillo Contest Export", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = contestName,
                    onValueChange = { contestName = it.uppercase().take(40) },
                    label = { Text("Contest Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { onConfirm(contestName.trim().ifBlank { "GENERAL" }) },
                    shape = CircleShape
                ) {
                    Text("Export")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        )
    }
}
