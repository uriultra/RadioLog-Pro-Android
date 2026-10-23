import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """                        } else {
                            Button(onClick = { showPremiumDialogForFeature = "Premium Upgrade" }, modifier = Modifier.fillMaxWidth()) {
                                Text("Upgrade to Premium")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "If you already have the subsription on other devices / from previous uses of the app, make sure that the account that you have made the purchase on is set as the account for the Play Store, and then click on \"Upgrade to Premium.\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }"""
replacement = """                        } else {
                            com.example.ui.components.PremiumUpgradeContent(
                                featureTitle = "Premium Upgrade",
                                onDismissRequest = { currentPage = SettingsPage.MAIN },
                                onUpgradeSuccess = {
                                    viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = true))
                                    android.widget.Toast.makeText(context, "Welcome to RadioLog Pro Premium! All features unlocked.", android.widget.Toast.LENGTH_LONG).show()
                                    currentPage = SettingsPage.MAIN
                                },
                                billingManager = billingManager
                            )
                        }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
