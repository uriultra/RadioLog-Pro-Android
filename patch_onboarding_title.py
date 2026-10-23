import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """                    text = when (step) {
                        0 -> ""
                        1 -> "Profile Setup"
                        else -> "QRZ.com Integration"
                    },"""

replacement = """                    text = when (step) {
                        0 -> ""
                        1 -> "Profile Setup"
                        2 -> "QRZ.com Integration"
                        3 -> "Premium Upgrade"
                        4 -> "Privacy Policy"
                        else -> ""
                    },"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
