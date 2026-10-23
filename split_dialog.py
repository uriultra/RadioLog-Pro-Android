import re

with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'r') as f:
    content = f.read()

target = """    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        if (!hasQueriedPurchases) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Dialog
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {"""

replacement = """    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        if (!hasQueriedPurchases) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Dialog
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            PremiumUpgradeContent(
                featureTitle = featureTitle,
                onDismissRequest = onDismissRequest,
                onUpgradeSuccess = onUpgradeSuccess,
                billingManager = billingManager
            )
        }
    }
}

@Composable
fun PremiumUpgradeContent(
    featureTitle: String?,
    onDismissRequest: () -> Unit,
    onUpgradeSuccess: () -> Unit,
    billingManager: BillingManager
) {
    var selectedPlanIsYearly by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
"""
content = content.replace(target, replacement)

target_end = """@Composable
fun PremiumFeatureItem(title: String, description: String) {"""
replacement_end = """}

@Composable
fun PremiumFeatureItem(title: String, description: String) {"""
content = content.replace(target_end, replacement_end)

with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'w') as f:
    f.write(content)
