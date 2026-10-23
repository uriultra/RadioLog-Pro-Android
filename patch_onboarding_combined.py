import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """                2 -> {
                    var qrzApiKey by remember { mutableStateOf("") }
                    var apiKeyVisible by remember { mutableStateOf(false) }"""
replacement = """                2 -> {
                    var qrzSecret by remember { mutableStateOf("") }
                    var secretVisible by remember { mutableStateOf(false) }"""
content = content.replace(target, replacement)

target2 = """                    OutlinedTextField(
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
                    )"""
replacement2 = """                    OutlinedTextField(
                        value = qrzSecret,
                        onValueChange = { qrzSecret = it },
                        label = { Text("QRZ Password or API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        visualTransformation = if (secretVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        trailingIcon = {
                            val image = if (secretVisible)
                                Icons.Filled.Visibility
                            else Icons.Filled.VisibilityOff
                            val description = if (secretVisible) "Hide password/key" else "Show password/key"

                            IconButton(onClick = { secretVisible = !secretVisible }) {
                                Icon(imageVector = image, contentDescription = description)
                            }
                        }
                    )"""
content = content.replace(target2, replacement2)

target3 = """                        Button(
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
                        ) {"""
replacement3 = """                        Button(
                            onClick = {
                                val input = qrzSecret.trim()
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
                            enabled = !isCheckingQrz && qrzSecret.isNotBlank()
                        ) {"""
content = content.replace(target3, replacement3)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
