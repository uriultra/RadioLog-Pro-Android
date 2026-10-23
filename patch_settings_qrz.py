import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """    val isQrzConnected = (!settings?.qrzUsername.isNullOrBlank() && !settings?.qrzPassword.isNullOrBlank()) || !settings?.qrzApiKey.isNullOrBlank()"""
replacement = """    val isQrzConnected = (!settings?.qrzUsername.isNullOrBlank() && !settings?.qrzPassword.isNullOrBlank())"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
