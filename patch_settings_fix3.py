import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """            var newGrid by remember { mutableStateOf("") }
            var isNewCallsignFocused by remember { mutableStateOf(false) }
            var newCallsignTouched by remember { mutableStateOf(false) }"""
replacement = """            var newGrid by remember { mutableStateOf("") }
            var isNewCallsignFocused by remember { mutableStateOf(false) }
            var newCallsignTouched by remember { mutableStateOf(false) }
            var newApiKey by remember { mutableStateOf("") }"""
content = content.replace(target, replacement)

target_remove = """                            var newApiKey by remember { mutableStateOf("") }
                            OutlinedTextField(
                                value = newApiKey,"""
replacement_remove = """                            OutlinedTextField(
                                value = newApiKey,"""
content = content.replace(target_remove, replacement_remove)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
