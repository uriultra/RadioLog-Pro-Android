import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """                4 -> {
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

replacement = """                4 -> {
                    var agreedToPrivacy by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        PrivacyPolicyContent(
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                Checkbox(
                                    checked = agreedToPrivacy,
                                    onCheckedChange = { agreedToPrivacy = it }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("I agree to the privacy policy", style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(
                                onClick = { 
                                    settings?.let { s -> 
                                        viewModel.updateSettings(s.copy(hasAcceptedPrivacyPolicy = true))
                                    }
                                    onComplete() 
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = agreedToPrivacy
                            ) {
                                Text("Continue")
                            }
                        }
                    }
                }"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
