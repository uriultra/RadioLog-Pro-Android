import re

with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'r') as f:
    content = f.read()

target = """                // Subscribe Button
                Button(
                    onClick = {
                        val activity = context.getActivity()
                        if (activity != null) {
                            val planId = if (selectedPlanIsYearly) BillingManager.PLAN_YEARLY else BillingManager.PLAN_MONTHLY
                            billingManager.launchBillingFlow(activity, planId)
                        } else {
                            // Fallback if not an activity context, though it should be
                            onUpgradeSuccess()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),"""
replacement = """                var isChecking by remember { mutableStateOf(false) }

                // Subscribe Button
                Button(
                    onClick = {
                        coroutineScope.launch {
                            isChecking = true
                            val hasSub = billingManager.checkPurchasesAsync()
                            isChecking = false
                            if (hasSub) {
                                android.widget.Toast.makeText(context, "Previous purchases were found, all premium features are unlocked", android.widget.Toast.LENGTH_LONG).show()
                                onUpgradeSuccess()
                            } else {
                                val activity = context.getActivity()
                                if (activity != null) {
                                    val planId = if (selectedPlanIsYearly) BillingManager.PLAN_YEARLY else BillingManager.PLAN_MONTHLY
                                    billingManager.launchBillingFlow(activity, planId)
                                } else {
                                    // Fallback if not an activity context, though it should be
                                    onUpgradeSuccess()
                                }
                            }
                        }
                    },
                    enabled = !isChecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),"""
content = content.replace(target, replacement)

target2 = """                        if (selectedPlanIsYearly) {
                            Text("Start Yearly Plan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("Start Monthly Plan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }"""
replacement2 = """                        if (isChecking) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            if (selectedPlanIsYearly) {
                                Text("Start Yearly Plan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Text("Start Monthly Plan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }"""
content = content.replace(target2, replacement2)


with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'w') as f:
    f.write(content)
