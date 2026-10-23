import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

# Add qrzApiKey text field to the Profile creation modal
target = """                            OutlinedTextField(
                                value = newGrid,
                                onValueChange = { newValue -> """
replacement = """                            OutlinedTextField(
                                value = newGrid,
                                onValueChange = { newValue -> """
# But we need a separate field. Let's find pendingLocationRequest
target2 = """                            if (pendingLocationRequest) {
                                LaunchedEffect(Unit) {
                                    scope.launch {
                                        val location = LocationHelper.getCurrentLocation(context)
                                        if (location != null) {
                                            newGrid = LocationHelper.getGridSquare(location.latitude, location.longitude)
                                        }
                                        pendingLocationRequest = false
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {"""
replacement2 = """                            if (pendingLocationRequest) {
                                LaunchedEffect(Unit) {
                                    scope.launch {
                                        val location = LocationHelper.getCurrentLocation(context)
                                        if (location != null) {
                                            newGrid = LocationHelper.getGridSquare(location.latitude, location.longitude)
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
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {"""
content = content.replace(target2, replacement2)

target3 = """                                viewModel.createProfileAndSetCurrent(
                                    logName = newLogName.ifEmpty { "New Log" },
                                    callsign = newCallsign,
                                    name = "",
                                    gridSquare = newGrid
                                )
                                showNewProfileDialog = false"""
replacement3 = """                                // Can't easily pass newApiKey to createProfileAndSetCurrent if it's not defined, let's look at signature.
                                // Actually we added it to createProfileAndSetCurrent
                                viewModel.createProfileAndSetCurrent(
                                    logName = newLogName.ifEmpty { "New Log" },
                                    callsign = newCallsign,
                                    name = "",
                                    gridSquare = newGrid,
                                    qrzApiKey = newApiKey
                                )
                                showNewProfileDialog = false"""
content = content.replace(target3, replacement3)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
