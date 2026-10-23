import re
with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "r") as f:
    content = f.read()

content = re.sub(r'import androidx.compose.ui.platform.LocalFocusManager\n?@file:Suppress\("DEPRECATION"\)\n?package com.example.ui.screens\n?', '@file:Suppress("DEPRECATION")\npackage com.example.ui.screens\nimport androidx.compose.ui.platform.LocalFocusManager\n', content)

with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "w") as f:
    f.write(content)
