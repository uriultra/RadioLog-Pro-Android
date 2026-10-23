import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """                3 -> {
                    PremiumUpgradeDialog(
                        onDismissRequest = { onComplete() },
                        onUpgradeSuccess = { onComplete() }
                    )
                }"""

replacement = """                3 -> {
                    PremiumUpgradeDialog(
                        onDismissRequest = { step = 4 },
                        onUpgradeSuccess = { step = 4 }
                    )
                }
                4 -> {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        PrivacyPolicyContent(
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onComplete() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text("Got it")
                        }
                    }
                }"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
