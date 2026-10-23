import re

with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'r') as f:
    content = f.read()

target = """            PremiumUpgradeContent(
                featureTitle = featureTitle,
                onDismissRequest = onDismissRequest,
                onUpgradeSuccess = onUpgradeSuccess,
                billingManager = billingManager
            )"""
replacement = """            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                PremiumUpgradeContent(
                    featureTitle = featureTitle,
                    onDismissRequest = onDismissRequest,
                    onUpgradeSuccess = onUpgradeSuccess,
                    billingManager = billingManager
                )
            }"""
content = content.replace(target, replacement)

target2 = """            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {"""
replacement2 = """            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {"""
content = content.replace(target2, replacement2)

with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'w') as f:
    f.write(content)
