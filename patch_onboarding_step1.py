import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """                        OutlinedTextField(
                            value = gridSquare,
                            onValueChange = { newValue -> 
                                val f = newValue.take(6)
                                var valid = true
                                var transformed = ""
                                for (i in f.indices) {
                                    val c = f[i]
                                    if (i < 2) {
                                        if (c.isLetter()) transformed += c.uppercaseChar() else valid = false
                                    } else if (i < 4) {
                                        if (c.isDigit()) transformed += c else valid = false
                                    } else {
                                        if (c.isLetter()) transformed += c.lowercaseChar() else valid = false
                                    }
                                }
                                if (valid) gridSquare = transformed 
                            },
                            label = { Text("Grid Square") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                pendingLocationRequest = true
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Default.LocationOn, 
                                contentDescription = "Use Location",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find")
                        }
                    }
                    if (pendingLocationRequest) {
                        LaunchedEffect(Unit) {
                            scope.launch {
                                val location = LocationHelper.getCurrentLocation(context)
                                if (location != null) {
                                    gridSquare = LocationHelper.getGridSquare(location.latitude, location.longitude)
                                }
                                pendingLocationRequest = false
                            }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { step = 2 },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = logName.isNotBlank() && isValidCallsign(callsign) && LocationHelper.isValidGridSquare(gridSquare)
                    ) {
                        Text("Continue")
                    }"""

replacement = """                        OutlinedTextField(
                            value = gridSquare,
                            onValueChange = { newValue -> 
                                val f = newValue.take(6)
                                var valid = true
                                var transformed = ""
                                for (i in f.indices) {
                                    val c = f[i]
                                    if (i < 2) {
                                        if (c.isLetter()) transformed += c.uppercaseChar() else valid = false
                                    } else if (i < 4) {
                                        if (c.isDigit()) transformed += c else valid = false
                                    } else {
                                        if (c.isLetter()) transformed += c.lowercaseChar() else valid = false
                                    }
                                }
                                if (valid) gridSquare = transformed 
                            },
                            label = { Text("Grid Square") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                pendingLocationRequest = true
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Default.LocationOn, 
                                contentDescription = "Use Location",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find")
                        }
                    }
                    if (pendingLocationRequest) {
                        LaunchedEffect(Unit) {
                            scope.launch {
                                val location = LocationHelper.getCurrentLocation(context)
                                if (location != null) {
                                    gridSquare = LocationHelper.getGridSquare(location.latitude, location.longitude)
                                }
                                pendingLocationRequest = false
                            }
                        }
                    }
                    
                    var newApiKey by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = newApiKey,
                        onValueChange = { newApiKey = it },
                        label = { Text("QRZ Logbook API Key (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            // Save to settings or pass to step 2? Actually we can't easily pass state to step 2 if we use local variables,
                            // but wait, newApiKey is local to step 1. Let's make it a hoisted state variable in OnboardingScreen.
                            // However, we can just hoist it if we patch the top.
                            step = 2 
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = logName.isNotBlank() && isValidCallsign(callsign) && LocationHelper.isValidGridSquare(gridSquare)
                    ) {
                        Text("Continue")
                    }"""

content = content.replace(target, replacement)

target_hoist = """    var logName by remember { mutableStateOf("") }
    var isCallsignFocused by remember { mutableStateOf(false) }
    var callsignTouched by remember { mutableStateOf(false) }
    var callsign by remember { mutableStateOf("") }
    var gridSquare by remember { mutableStateOf("") }
    val context = LocalContext.current"""

replacement_hoist = """    var logName by remember { mutableStateOf("") }
    var isCallsignFocused by remember { mutableStateOf(false) }
    var callsignTouched by remember { mutableStateOf(false) }
    var callsign by remember { mutableStateOf("") }
    var gridSquare by remember { mutableStateOf("") }
    var qrzApiKey by remember { mutableStateOf("") }
    val context = LocalContext.current"""

content = content.replace(target_hoist, replacement_hoist)

# Now fix the button in step 1 to use qrzApiKey (which is hoisted)
target_step1_btn = """                    var newApiKey by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = newApiKey,
                        onValueChange = { newApiKey = it },
                        label = { Text("QRZ Logbook API Key (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )"""

replacement_step1_btn = """                    OutlinedTextField(
                        value = qrzApiKey,
                        onValueChange = { qrzApiKey = it },
                        label = { Text("QRZ Logbook API Key (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )"""

content = content.replace(target_step1_btn, replacement_step1_btn)

# Now fix step 2 logic where we call createProfileAndSetCurrent
target_step2 = """                        OutlinedButton(
                            onClick = { 
                                viewModel.createProfileAndSetCurrent(
                                    logName = logName.trim(),
                                    callsign = callsign.trim().uppercase(),
                                    name = "",
                                    gridSquare = gridSquare.trim()
                                )
                                step = 3 
                            },"""

replacement_step2 = """                        OutlinedButton(
                            onClick = { 
                                viewModel.createProfileAndSetCurrent(
                                    logName = logName.trim(),
                                    callsign = callsign.trim().uppercase(),
                                    name = "",
                                    gridSquare = gridSquare.trim(),
                                    qrzApiKey = qrzApiKey.trim()
                                )
                                step = 3 
                            },"""

content = content.replace(target_step2, replacement_step2)

target_step2_2 = """                                        viewModel.createProfileAndSetCurrent(
                                            logName = logName.trim(),
                                            callsign = callsign.trim().uppercase(),
                                            name = "",
                                            gridSquare = gridSquare.trim(),
                                            qrzUser = qrzUsername.trim(),
                                            qrzPass = qrzPassword
                                        )"""
replacement_step2_2 = """                                        viewModel.createProfileAndSetCurrent(
                                            logName = logName.trim(),
                                            callsign = callsign.trim().uppercase(),
                                            name = "",
                                            gridSquare = gridSquare.trim(),
                                            qrzUser = qrzUsername.trim(),
                                            qrzPass = qrzPassword,
                                            qrzApiKey = qrzApiKey.trim()
                                        )"""

content = content.replace(target_step2_2, replacement_step2_2)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
