import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """                4 -> {
                    var agreedToPrivacy by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        PrivacyPolicyContent(
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {"""

replacement = """                4 -> {
                    var agreedToPrivacy by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PrivacyPolicyContent(
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
