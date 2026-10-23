import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

target = """            val startDestination = remember { if (settings!!.currentLogProfileId == -1) "onboarding" else "list" }"""
replacement = """            val startDestination = remember { if (settings!!.currentLogProfileId == -1 || !settings!!.hasAcceptedPrivacyPolicy) "onboarding" else "list" }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
