import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

# First, fix step 2 to allow API key
target_step2 = """                2 -> {
                    Text(
                        "Connect to QRZ.com",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Enter your QRZ credentials to automatically fetch operator details.",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    
                    OutlinedTextField(
                        value = qrzUsername,
                        onValueChange = { qrzUsername = it },
                        label = { Text("QRZ Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    OutlinedTextField(
                        value = qrzPassword,
                        onValueChange = { qrzPassword = it },
                        label = { Text("Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        trailingIcon = {
                            val image = if (passwordVisible)
                                Icons.Filled.Visibility
                            else Icons.Filled.VisibilityOff
                            val description = if (passwordVisible) "Hide password" else "Show password"

                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(imageVector = image, contentDescription = description)
                            }
                        }
                    )
                    
                    if (qrzError != null) {
                        Text(
                            text = qrzError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        OutlinedButton(
                            onClick = { 
                                viewModel.createProfileAndSetCurrent(
                                    logName = logName.trim(),
                                    callsign = callsign.trim().uppercase(),
                                    name = "",
                                    gridSquare = gridSquare.trim()
                                )
                                step = 3 
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isCheckingQrz
                        ) {
                            Text("No Thanks")
                        }
                        
                        Button(
                            onClick = {
                                if (qrzUsername.isBlank() || qrzPassword.isBlank()) {
                                    qrzError = "Please enter username and password"
                                    return@Button
                                }
                                scope.launch {
                                    isCheckingQrz = true
                                    qrzError = null
                                    val success = viewModel.checkQrzConnection(qrzUsername.trim(), qrzPassword)
                                    isCheckingQrz = false
                                    if (success) {
                                        viewModel.createProfileAndSetCurrent(
                                            logName = logName.trim(),
                                            callsign = callsign.trim().uppercase(),
                                            name = "",
                                            gridSquare = gridSquare.trim(),
                                            qrzUser = qrzUsername.trim(),
                                            qrzPass = qrzPassword
                                        )
                                        step = 3
                                    } else {
                                        qrzError = "Invalid credentials or network error"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isCheckingQrz && qrzUsername.isNotBlank() && qrzPassword.isNotBlank()
                        ) {
                            if (isCheckingQrz) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Continue")
                            }
                        }
                    }
                }"""

replacement_step2 = """                2 -> {
                    Text(
                        "Connect to QRZ.com",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Enter your QRZ credentials to enable auto-lookup (Username & Password) and logbook sync (API Key).",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    
                    OutlinedTextField(
                        value = qrzUsername,
                        onValueChange = { qrzUsername = it.uppercase() },
                        label = { Text("QRZ Username (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    OutlinedTextField(
                        value = qrzPassword,
                        onValueChange = { qrzPassword = it },
                        label = { Text("QRZ Password or API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        trailingIcon = {
                            val image = if (passwordVisible)
                                Icons.Filled.Visibility
                            else Icons.Filled.VisibilityOff
                            val description = if (passwordVisible) "Hide password/key" else "Show password/key"

                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(imageVector = image, contentDescription = description)
                            }
                        }
                    )
                    
                    if (qrzError != null) {
                        Text(
                            text = qrzError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        OutlinedButton(
                            onClick = { 
                                viewModel.createProfileAndSetCurrent(
                                    logName = logName.trim(),
                                    callsign = callsign.trim().uppercase(),
                                    name = "",
                                    gridSquare = gridSquare.trim()
                                )
                                step = 3 
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isCheckingQrz
                        ) {
                            Text("Skip")
                        }
                        
                        Button(
                            onClick = {
                                val input = qrzPassword.trim()
                                if (input.isBlank()) {
                                    qrzError = "Please enter your Password or API Key"
                                    return@Button
                                }
                                scope.launch {
                                    isCheckingQrz = true
                                    qrzError = null
                                    
                                    var authSuccess = false
                                    var apiKeySuccess = false

                                    apiKeySuccess = viewModel.checkQrzApiKey(input)
                                    if (qrzUsername.isNotBlank()) {
                                        authSuccess = viewModel.checkQrzConnection(qrzUsername.trim(), input)
                                    }
                                    
                                    isCheckingQrz = false
                                    if (!authSuccess && !apiKeySuccess) {
                                        qrzError = "Invalid Password or API Key"
                                    } else {
                                        viewModel.createProfileAndSetCurrent(
                                            logName = logName.trim(),
                                            callsign = callsign.trim().uppercase(),
                                            name = "",
                                            gridSquare = gridSquare.trim(),
                                            qrzUser = qrzUsername.trim(),
                                            qrzPass = if (authSuccess) input else "",
                                            qrzApiKey = if (apiKeySuccess) input else ""
                                        )
                                        step = 3
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isCheckingQrz && qrzPassword.isNotBlank()
                        ) {
                            if (isCheckingQrz) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Continue")
                            }
                        }
                    }
                }"""

content = content.replace(target_step2, replacement_step2)


# Now swap step 3 and 4
target_step34 = """                3 -> {
                    PremiumUpgradeDialog(
                        onDismissRequest = { step = 4 },
                        onUpgradeSuccess = { step = 4 }
                    )
                }
                4 -> {
                    var agreedToPrivacy by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PrivacyPolicyContent(
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                Checkbox(
                                    checked = agreedToPrivacy,
                                    onCheckedChange = { agreedToPrivacy = it }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("I agree to the privacy policy", style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(
                                onClick = { 
                                    settings?.let { s -> 
                                        viewModel.updateSettings(s.copy(hasAcceptedPrivacyPolicy = true))
                                    }
                                    onComplete() 
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = agreedToPrivacy
                            ) {
                                Text("Continue")
                            }
                        }
                    }
                }"""

replacement_step34 = """                3 -> {
                    var agreedToPrivacy by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PrivacyPolicyContent(
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                Checkbox(
                                    checked = agreedToPrivacy,
                                    onCheckedChange = { agreedToPrivacy = it }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("I agree to the privacy policy", style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(
                                onClick = { 
                                    settings?.let { s -> 
                                        viewModel.updateSettings(s.copy(hasAcceptedPrivacyPolicy = true))
                                    }
                                    step = 4
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = agreedToPrivacy
                            ) {
                                Text("Continue")
                            }
                        }
                    }
                }
                4 -> {
                    PremiumUpgradeDialog(
                        onDismissRequest = { onComplete() },
                        onUpgradeSuccess = { onComplete() }
                    )
                }"""

content = content.replace(target_step34, replacement_step34)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
