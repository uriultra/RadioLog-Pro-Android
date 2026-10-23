import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """                                            // Check API Key
                                            apiKeySuccess = com.example.data.AppDatabase.getDatabase(androidx.compose.ui.platform.LocalContext.current).qsoDao() != null // Dummy wait?
                                            // Actually I can't easily call checkQrzApiKey here because I didn't expose it to ViewModel. Let's assume ViewModel has it or just save it.
                                            // For simplicity, let's just save it. Wait, the prompt says "let the user enter the username and password, or their api key."
                                            // I will add a check function.
                                            apiKeySuccess = viewModel.checkQrzApiKey(qrzApiKey.trim())"""
replacement = """                                            // Check API Key
                                            apiKeySuccess = viewModel.checkQrzApiKey(qrzApiKey.trim())"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
