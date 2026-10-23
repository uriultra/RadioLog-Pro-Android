import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """                            var qrzUser by remember { mutableStateOf("") }
                            var qrzPass by remember { mutableStateOf("") }
                            var qrzApiKey by remember { mutableStateOf("") }
                            var passwordVisible by remember { mutableStateOf(false) }
                            var apiKeyVisible by remember { mutableStateOf(false) }"""
replacement = """                            var qrzUser by remember { mutableStateOf("") }
                            var qrzSecret by remember { mutableStateOf("") }
                            var secretVisible by remember { mutableStateOf(false) }"""
content = content.replace(target, replacement)

target2 = """                            OutlinedTextField(
                                value = qrzPass,
                                onValueChange = { qrzPass = it; errorMsg = null },
                                label = { Text("QRZ Password (Optional)") },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    autoCorrectEnabled = false
                                ),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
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
                                onValueChange = { qrzApiKey = it.uppercase(); errorMsg = null },
                                label = { Text("QRZ API Key (Optional)") },
                                visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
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
replacement2 = """                            OutlinedTextField(
                                value = qrzSecret,
                                onValueChange = { qrzSecret = it; errorMsg = null },
                                label = { Text("QRZ Password or API Key") },
                                visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    autoCorrectEnabled = false
                                ),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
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

target3 = """                                        var valid = false
                                        var authSuccess = false
                                        var apiKeySuccess = false

                                        if (qrzUser.isNotBlank() && qrzPass.isNotBlank()) {
                                            authSuccess = viewModel.checkQrzConnection(qrzUser.trim(), qrzPass.trim())
                                        } else {
                                            authSuccess = true // Skip auth if empty
                                        }

                                        if (qrzApiKey.isNotBlank()) {
                                            // Check API Key
                                            apiKeySuccess = viewModel.checkQrzApiKey(qrzApiKey.trim())
                                        } else {
                                            apiKeySuccess = true
                                        }

                                        isChecking = false
                                        
                                        val attemptedAuth = qrzUser.isNotBlank() && qrzPass.isNotBlank()
                                        val attemptedApi = qrzApiKey.isNotBlank()

                                        if (!attemptedAuth && !attemptedApi) {
                                            errorMsg = "Please enter either Username/Password or API Key."
                                            return@launch
                                        }

                                        if (attemptedAuth && !authSuccess) {
                                            errorMsg = "Invalid Username or Password."
                                        } else if (attemptedApi && !apiKeySuccess) {
                                            errorMsg = "Invalid API Key."
                                        } else {
                                            // Success
                                            viewModel.updateQrzCredentials(
                                                username = qrzUser.trim(), 
                                                password = qrzPass.trim(),
                                                apiKey = qrzApiKey.trim()
                                            )
                                        }"""
replacement3 = """                                        val input = qrzSecret.trim()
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

                                        isChecking = false
                                        
                                        if (!authSuccess && !apiKeySuccess) {
                                            errorMsg = "Invalid Password or API Key."
                                        } else {
                                            viewModel.updateQrzCredentials(
                                                username = qrzUser.trim(),
                                                password = if (authSuccess) input else "",
                                                apiKey = if (apiKeySuccess) input else ""
                                            )
                                        }"""
content = content.replace(target3, replacement3)

target4 = """enabled = !isChecking && (qrzUser.isNotBlank() || qrzApiKey.isNotBlank())"""
replacement4 = """enabled = !isChecking && qrzSecret.isNotBlank()"""
content = content.replace(target4, replacement4)


with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
