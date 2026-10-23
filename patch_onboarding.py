import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """                2 -> {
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
                            enabled = !isCheckingQrz
                        ) {
                            if (isCheckingQrz) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            } else {
                                Text("Continue")
                            }
                        }
                    }
                }"""
replacement = """                2 -> {
                    var qrzApiKey by remember { mutableStateOf("") }
                    var apiKeyVisible by remember { mutableStateOf(false) }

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
                        label = { Text("QRZ Password (Optional)") },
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

                    OutlinedTextField(
                        value = qrzApiKey,
                        onValueChange = { qrzApiKey = it.uppercase() },
                        label = { Text("QRZ API Key (Optional)") },
                        visualTransformation = if (apiKeyVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            val image = if (apiKeyVisible)
                                Icons.Filled.Visibility
                            else Icons.Filled.VisibilityOff
                            val description = if (apiKeyVisible) "Hide API Key" else "Show API Key"

                            IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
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
                                val attemptedAuth = qrzUsername.isNotBlank() && qrzPassword.isNotBlank()
                                val attemptedApi = qrzApiKey.isNotBlank()

                                if (!attemptedAuth && !attemptedApi) {
                                    qrzError = "Please enter either Username/Password or API Key"
                                    return@Button
                                }
                                scope.launch {
                                    isCheckingQrz = true
                                    qrzError = null
                                    
                                    var authSuccess = true
                                    var apiKeySuccess = true

                                    if (attemptedAuth) {
                                        authSuccess = viewModel.checkQrzConnection(qrzUsername.trim(), qrzPassword)
                                    }
                                    if (attemptedApi) {
                                        apiKeySuccess = viewModel.checkQrzApiKey(qrzApiKey.trim())
                                    }
                                    
                                    isCheckingQrz = false
                                    if (attemptedAuth && !authSuccess) {
                                        qrzError = "Invalid Username or Password"
                                    } else if (attemptedApi && !apiKeySuccess) {
                                        qrzError = "Invalid API Key"
                                    } else {
                                        viewModel.createProfileAndSetCurrent(
                                            logName = logName.trim(),
                                            callsign = callsign.trim().uppercase(),
                                            name = "",
                                            gridSquare = gridSquare.trim(),
                                            qrzUser = qrzUsername.trim(),
                                            qrzPass = qrzPassword,
                                            qrzApiKey = qrzApiKey.trim()
                                        )
                                        step = 3
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isCheckingQrz && (qrzUsername.isNotBlank() || qrzApiKey.isNotBlank())
                        ) {
                            if (isCheckingQrz) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            } else {
                                Text("Continue")
                            }
                        }
                    }
                }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
