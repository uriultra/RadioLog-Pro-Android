                3 -> {
                    val coroutineScope = rememberCoroutineScope()
                    val billingManager = remember {
                        com.example.billing.BillingManager(context, coroutineScope, onPurchaseSuccess = {
                            viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = true))
                            onComplete()
                        })
                    }
                    val hasQueriedPurchases by billingManager.hasQueriedPurchases.collectAsState()
                    val purchases by billingManager.purchases.collectAsState()
                    var showDialog by remember { mutableStateOf(false) }

                    LaunchedEffect(hasQueriedPurchases, purchases) {
                        if (hasQueriedPurchases) {
                            val hasActive = purchases.any { it.purchaseState == com.android.billingclient.api.Purchase.PurchaseState.PURCHASED }
                            if (hasActive) {
                                viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = true))
                                android.widget.Toast.makeText(context, "Welcome to RadioLog Pro Premium! All features unlocked.", android.widget.Toast.LENGTH_LONG).show()
                                onComplete()
                            } else {
                                showDialog = true
                            }
                        }
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            billingManager.endConnection()
                        }
                    }

                    if (showDialog) {
                        PremiumUpgradeDialog(
                            onDismissRequest = { onComplete() },
                            onUpgradeSuccess = {
                                viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = true))
                                android.widget.Toast.makeText(context, "Welcome to RadioLog Pro Premium! All features unlocked.", android.widget.Toast.LENGTH_LONG).show()
                                onComplete()
                            }
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Checking purchases...")
                        }
                    }
                }
