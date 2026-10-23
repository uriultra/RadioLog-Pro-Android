import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """                                            TextButton(onClick = { 
                                                viewModel.updateLogProfile(profile.copy(qrzApiKey = editApiKey))
                                                apiKeyEditMode = false
                                            }) { Text("Save") }"""
replacement = """                                            TextButton(onClick = { 
                                                viewModel.updateProfile(profile.copy(qrzApiKey = editApiKey))
                                                apiKeyEditMode = false
                                            }) { Text("Save") }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
