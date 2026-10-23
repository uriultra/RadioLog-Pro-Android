import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

# First fix SettingsPage.QRZ (it should only handle Callbook/Username+Password)
target = """                            if (!settings?.qrzUsername.isNullOrBlank()) {
                                Text("Username: ${settings?.qrzUsername}", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (!settings?.qrzApiKey.isNullOrBlank()) {
                                Text("API Key configured for Logbook Sync.", style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Logbook Auto-Sync", style = MaterialTheme.typography.bodyLarge)
                                        Text("Sync new QSOs to QRZ Logbook automatically", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = settings?.qrzLogSyncEnabled == true,
                                        onCheckedChange = { 
                                            settings?.let { s -> viewModel.updateSettings(s.copy(qrzLogSyncEnabled = it)) }
                                        }
                                    )
                                }
                            }"""
replacement = """                            if (!settings?.qrzUsername.isNullOrBlank()) {
                                Text("Callbook connected as: ${settings?.qrzUsername}", style = MaterialTheme.typography.bodyMedium)
                            }"""
content = content.replace(target, replacement)

target2 = """                        if (isQrzConnected) {
                            Text("You are currently connected to QRZ.com.", style = MaterialTheme.typography.bodyLarge)"""
replacement2 = """                        val isCallbookConnected = !settings?.qrzUsername.isNullOrBlank() && !settings?.qrzPassword.isNullOrBlank()
                        if (isCallbookConnected) {
                            Text("You are currently connected to QRZ.com Callbook for operator auto-lookup.", style = MaterialTheme.typography.bodyLarge)"""
content = content.replace(target2, replacement2)

# Update disconnect logic
target3 = """                                onClick = { showDisconnectDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Disconnect QRZ.com Account")
                            }
                        } else {
                            Text("Enter your QRZ.com credentials to enable auto-lookup (Username & Password) and logbook sync (API Key).", style = MaterialTheme.typography.bodyMedium)"""

replacement3 = """                                onClick = { showDisconnectDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Disconnect QRZ.com Callbook")
                            }
                        } else {
                            Text("Enter your QRZ.com credentials to enable auto-lookup for operator details when entering a callsign.", style = MaterialTheme.typography.bodyMedium)"""
content = content.replace(target3, replacement3)

# Update the input fields
target4 = """                            OutlinedTextField(
                                value = qrzUser,
                                onValueChange = { qrzUser = it.uppercase(); errorMsg = null },
                                label = { Text("QRZ Username (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            OutlinedTextField(
                                value = qrzSecret,
                                onValueChange = { qrzSecret = it; errorMsg = null },
                                label = { Text("QRZ Password or API Key") },"""

replacement4 = """                            OutlinedTextField(
                                value = qrzUser,
                                onValueChange = { qrzUser = it.uppercase(); errorMsg = null },
                                label = { Text("QRZ Username") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            OutlinedTextField(
                                value = qrzSecret,
                                onValueChange = { qrzSecret = it; errorMsg = null },
                                label = { Text("QRZ Password") },"""
content = content.replace(target4, replacement4)

target_hide_key = """                                    val description = if (secretVisible) "Hide password/key" else "Show password/key" """
replacement_hide_key = """                                    val description = if (secretVisible) "Hide password" else "Show password" """
content = content.replace(target_hide_key, replacement_hide_key)

target5 = """                                        val input = qrzSecret.trim()
                                        if (input.isBlank()) {
                                            errorMsg = "Please enter your Password or API Key."
                                            isChecking = false
                                            return@launch
                                        }

                                        var authSuccess = false
                                        var apiKeySuccess = false

                                        apiKeySuccess = viewModel.checkQrzApiKey(input)
                                        if (qrzUser.isNotBlank()) {
                                            authSuccess = viewModel.checkQrzConnection(qrzUser.trim(), input)
                                        }
                                        
                                        if (authSuccess || apiKeySuccess) {
                                            settings?.let { s -> 
                                                viewModel.updateSettings(
                                                    s.copy(
                                                        qrzUsername = qrzUser.trim(), 
                                                        qrzPassword = if (authSuccess) input else s.qrzPassword,
                                                        qrzApiKey = if (apiKeySuccess) input else s.qrzApiKey
                                                    )
                                                ) 
                                            }
                                        } else {
                                            errorMsg = "Invalid Password or API Key."
                                        }
                                        isChecking = false"""
replacement5 = """                                        if (qrzUser.isBlank() || qrzSecret.isBlank()) {
                                            errorMsg = "Please enter both username and password."
                                            isChecking = false
                                            return@launch
                                        }

                                        val authSuccess = viewModel.checkQrzConnection(qrzUser.trim(), qrzSecret)
                                        
                                        if (authSuccess) {
                                            settings?.let { s -> 
                                                viewModel.updateSettings(
                                                    s.copy(
                                                        qrzUsername = qrzUser.trim(), 
                                                        qrzPassword = qrzSecret
                                                    )
                                                ) 
                                            }
                                        } else {
                                            errorMsg = "Invalid username or password."
                                        }
                                        isChecking = false"""
content = content.replace(target5, replacement5)

# disconnect dialog update
target6 = """                                        settings?.let { s -> 
                                            viewModel.updateSettings(s.copy(qrzUsername = "", qrzPassword = "", qrzApiKey = "")) 
                                        }
                                        showDisconnectDialog = false"""
replacement6 = """                                        settings?.let { s -> 
                                            viewModel.updateSettings(s.copy(qrzUsername = "", qrzPassword = "")) 
                                        }
                                        showDisconnectDialog = false"""
content = content.replace(target6, replacement6)


with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
