import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """                            var newApiKey by remember { mutableStateOf("") }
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
# newApiKey is scoped inside the Column block, but used in the Row block right after it.
# We need to hoist newApiKey

replacement = """                            OutlinedTextField(
                                value = newApiKey,
                                onValueChange = { newApiKey = it },
                                label = { Text("QRZ Logbook API Key (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {"""

target_hoist = """    if (showNewProfileDialog) {
        var newLogName by remember { mutableStateOf("") }
        var newCallsign by remember { mutableStateOf("") }
        var newCallsignTouched by remember { mutableStateOf(false) }
        var isNewCallsignFocused by remember { mutableStateOf(false) }
        var newGrid by remember { mutableStateOf("") }
        var pendingLocationRequest by remember { mutableStateOf(false) }"""
replacement_hoist = """    if (showNewProfileDialog) {
        var newLogName by remember { mutableStateOf("") }
        var newCallsign by remember { mutableStateOf("") }
        var newCallsignTouched by remember { mutableStateOf(false) }
        var isNewCallsignFocused by remember { mutableStateOf(false) }
        var newGrid by remember { mutableStateOf("") }
        var newApiKey by remember { mutableStateOf("") }
        var pendingLocationRequest by remember { mutableStateOf(false) }"""

content = content.replace(target, replacement)
content = content.replace(target_hoist, replacement_hoist)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
