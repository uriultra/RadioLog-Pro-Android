import re

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'r') as f:
    content = f.read()

target = """fun OnboardingScreen(
    viewModel: QsoViewModel,
    onComplete: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }"""

replacement = """fun OnboardingScreen(
    viewModel: QsoViewModel,
    onComplete: () -> Unit
) {
    val settings = viewModel.appSettings.collectAsStateWithLifecycle().value
    var step by remember { 
        mutableIntStateOf(if (settings != null && settings.currentLogProfileId != -1 && !settings.hasAcceptedPrivacyPolicy) 4 else 0) 
    }"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/OnboardingScreen.kt', 'w') as f:
    f.write(content)
