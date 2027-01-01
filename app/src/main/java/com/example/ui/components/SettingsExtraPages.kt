package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.LogProfile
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
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LiquidGlassButton as Button
import com.example.ui.components.liquid.LiquidGlassOutlinedButton as OutlinedButton
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.util.AdifHelper
import com.example.util.CallsignHelper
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
                            text = "For security, account passwords and API keys (QRZ, Club Log, eQSL) are excluded from backups.",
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
internal fun ExternalLogbooksSettingsPage(
    viewModel: QsoViewModel,
    currentProfile: LogProfile?
) {
    val context = LocalContext.current
    val isIosDesign = LocalLiquidGlassEnabled.current

    // eQSL state (stored encrypted in SecureCredentialsStore)
    var eqslUser by remember { mutableStateOf(SecureCredentialsStore.getEqslUsername(context)) }
    var eqslPass by remember { mutableStateOf(SecureCredentialsStore.getEqslPassword(context)) }
    var eqslNick by remember { mutableStateOf(SecureCredentialsStore.getEqslQthNickname(context)) }
    var eqslPassVisible by remember { mutableStateOf(false) }
    var eqslUploading by remember { mutableStateOf(false) }
    var eqslResult by remember { mutableStateOf<ExternalUploadResult?>(null) }

    // Club Log state (stored encrypted in SecureCredentialsStore)
    var clubEmail by remember { mutableStateOf(SecureCredentialsStore.getClubLogEmail(context)) }
    var clubPass by remember { mutableStateOf(SecureCredentialsStore.getClubLogPassword(context)) }
    var clubCall by remember {
        mutableStateOf(
            SecureCredentialsStore.getClubLogCallsign(context).ifBlank { currentProfile?.callsign.orEmpty() }
        )
    }
    var clubApiKey by remember { mutableStateOf(SecureCredentialsStore.getClubLogApiKey(context)) }
    var clubPassVisible by remember { mutableStateOf(false) }
    var clubUploading by remember { mutableStateOf(false) }
    var clubResult by remember { mutableStateOf<ExternalUploadResult?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "Credentials are encrypted on-device with Android KeyStore and never stored in the log database.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // eQSL.cc section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "eQSL.cc",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary
            )
            if (isIosDesign) {
                IosFormCard {
                    IosCardInlineInputCell(
                        title = "Username",
                        value = eqslUser,
                        onValueChange = { eqslUser = it.uppercase() },
                        placeholder = "",
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                    )
                    IosCardHorizontalDivider()
                    IosCardInlineInputCell(
                        title = "Password",
                        value = eqslPass,
                        onValueChange = { eqslPass = it },
                        placeholder = "",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        visualTransformation = if (eqslPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            androidx.compose.material3.IconButton(
                                onClick = { eqslPassVisible = !eqslPassVisible },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    if (eqslPassVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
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
                        value = eqslNick,
                        onValueChange = { eqslNick = it },
                        placeholder = ""
                    )
                }
            } else {
                OutlinedTextField(
                    value = eqslUser,
                    onValueChange = { eqslUser = it.uppercase() },
                    label = { Text("eQSL Username / Callsign") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = eqslPass,
                    onValueChange = { eqslPass = it },
                    label = { Text("eQSL Password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    visualTransformation = if (eqslPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        androidx.compose.material3.IconButton(onClick = { eqslPassVisible = !eqslPassVisible }) {
                            Icon(
                                if (eqslPassVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = eqslNick,
                    onValueChange = { eqslNick = it },
                    label = { Text("QTH Nickname (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        SecureCredentialsStore.setEqslUsername(eqslUser, context)
                        SecureCredentialsStore.setEqslPassword(eqslPass, context)
                        SecureCredentialsStore.setEqslQthNickname(eqslNick, context)
                        Toast.makeText(context, "eQSL credentials saved securely.", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                OutlinedButton(
                    onClick = {
                        SecureCredentialsStore.clearEqslCredentials(context)
                        eqslUser = ""
                        eqslPass = ""
                        eqslNick = ""
                        eqslResult = null
                        Toast.makeText(context, "eQSL credentials cleared.", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear")
                }
            }

            OutlinedButton(
                onClick = {
                    val profile = currentProfile ?: return@OutlinedButton
                    SecureCredentialsStore.setEqslUsername(eqslUser, context)
                    SecureCredentialsStore.setEqslPassword(eqslPass, context)
                    SecureCredentialsStore.setEqslQthNickname(eqslNick, context)
                    eqslUploading = true
                    eqslResult = null
                    viewModel.uploadProfileToEqsl(context, profile.id) { res ->
                        eqslUploading = false
                        eqslResult = res
                    }
                },
                enabled = !eqslUploading && currentProfile != null && eqslUser.isNotBlank() && eqslPass.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (eqslUploading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Uploading to eQSL...")
                } else {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload Current Log to eQSL")
                }
            }
            eqslResult?.let { UploadResultBanner(it) }
        }

        // Club Log section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Club Log",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary
            )
            if (isIosDesign) {
                IosFormCard {
                    IosCardInlineInputCell(
                        title = "Email",
                        value = clubEmail,
                        onValueChange = { clubEmail = it.trim() },
                        placeholder = "",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    IosCardHorizontalDivider()
                    IosCardInlineInputCell(
                        title = "Password",
                        value = clubPass,
                        onValueChange = { clubPass = it },
                        placeholder = "",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        visualTransformation = if (clubPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            androidx.compose.material3.IconButton(
                                onClick = { clubPassVisible = !clubPassVisible },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    if (clubPassVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle password visibility",
                                    tint = IosTokens.placeholder,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                    IosCardHorizontalDivider()
                    IosCardInlineInputCell(
                        title = "Callsign",
                        value = clubCall,
                        onValueChange = { clubCall = CallsignHelper.filterCallsign(it, maxLength = 20) },
                        placeholder = ""
                    )
                    IosCardHorizontalDivider()
                    IosCardInlineInputCell(
                        title = "API Key",
                        value = clubApiKey,
                        onValueChange = { clubApiKey = it.trim() },
                        placeholder = ""
                    )
                }
            } else {
                OutlinedTextField(
                    value = clubEmail,
                    onValueChange = { clubEmail = it.trim() },
                    label = { Text("Club Log Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clubPass,
                    onValueChange = { clubPass = it },
                    label = { Text("Club Log Password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    visualTransformation = if (clubPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        androidx.compose.material3.IconButton(onClick = { clubPassVisible = !clubPassVisible }) {
                            Icon(
                                if (clubPassVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clubCall,
                    onValueChange = { clubCall = CallsignHelper.filterCallsign(it, maxLength = 20) },
                    label = { Text("Club Log Callsign") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clubApiKey,
                    onValueChange = { clubApiKey = it.trim() },
                    label = { Text("Club Log API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        SecureCredentialsStore.setClubLogEmail(clubEmail, context)
                        SecureCredentialsStore.setClubLogPassword(clubPass, context)
                        SecureCredentialsStore.setClubLogCallsign(clubCall, context)
                        SecureCredentialsStore.setClubLogApiKey(clubApiKey, context)
                        Toast.makeText(context, "Club Log credentials saved securely.", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                OutlinedButton(
                    onClick = {
                        SecureCredentialsStore.clearClubLogCredentials(context)
                        clubEmail = ""
                        clubPass = ""
                        clubCall = ""
                        clubApiKey = ""
                        clubResult = null
                        Toast.makeText(context, "Club Log credentials cleared.", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear")
                }
            }

            OutlinedButton(
                onClick = {
                    val profile = currentProfile ?: return@OutlinedButton
                    SecureCredentialsStore.setClubLogEmail(clubEmail, context)
                    SecureCredentialsStore.setClubLogPassword(clubPass, context)
                    SecureCredentialsStore.setClubLogCallsign(clubCall, context)
                    SecureCredentialsStore.setClubLogApiKey(clubApiKey, context)
                    clubUploading = true
                    clubResult = null
                    viewModel.uploadProfileToClubLog(context, profile.id) { res ->
                        clubUploading = false
                        clubResult = res
                    }
                },
                enabled = !clubUploading && currentProfile != null && clubEmail.isNotBlank() && clubPass.isNotBlank() && clubCall.isNotBlank() && clubApiKey.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (clubUploading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Uploading to Club Log...")
                } else {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload Current Log to Club Log")
                }
            }
            clubResult?.let { UploadResultBanner(it) }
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
