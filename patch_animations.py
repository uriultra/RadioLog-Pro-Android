import sys

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

old_code_1 = """                        if (spotToLog != null) {
                            Surface(
                                modifier = Modifier.fillMaxSize().zIndex(10f),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                DxSpotLogPage(
                                    spot = spotToLog!!,
                                    viewModel = viewModel,
                                    onDismiss = { spotToLog = null },
                                    onSaved = {
                                        val call = spotToLog?.dxCall?.removeSuffix("-@") ?: ""
                                        android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                                        spotToLog = null
                                    }
                                )
                            }
                        }"""

new_code_1 = """                        val isAnimated = settings?.animationsEnabled != false
                        var lastSpotToLog by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
                        if (spotToLog != null) { lastSpotToLog = spotToLog }
                        
                        AnimatedVisibility(
                            visible = spotToLog != null,
                            enter = if (isAnimated) slideInVertically(initialOffsetY = { it }) + fadeIn() else EnterTransition.None,
                            exit = if (isAnimated) slideOutVertically(targetOffsetY = { it }) + fadeOut() else ExitTransition.None,
                            modifier = Modifier.fillMaxSize().zIndex(10f)
                        ) {
                            lastSpotToLog?.let { spot ->
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.background
                                ) {
                                    DxSpotLogPage(
                                        spot = spot,
                                        viewModel = viewModel,
                                        onDismiss = { spotToLog = null },
                                        onSaved = {
                                            val call = spot.dxCall?.removeSuffix("-@") ?: ""
                                            android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                                            spotToLog = null
                                        }
                                    )
                                }
                            }
                        }"""

old_code_2 = """            if (!isSplitScreen && spotToLog != null) {
                Surface(
                    modifier = Modifier.fillMaxSize().zIndex(10f),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DxSpotLogPage(
                        spot = spotToLog!!,
                        viewModel = viewModel,
                        onDismiss = { spotToLog = null },
                        onSaved = {
                            val call = spotToLog?.dxCall?.removeSuffix("-@") ?: ""
                            android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                            spotToLog = null
                        }
                    )
                }
            }"""

new_code_2 = """            val isAnimated = settings?.animationsEnabled != false
            var lastSpotToLogMain by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
            if (spotToLog != null) { lastSpotToLogMain = spotToLog }

            AnimatedVisibility(
                visible = !isSplitScreen && spotToLog != null,
                enter = if (isAnimated) slideInVertically(initialOffsetY = { it }) + fadeIn() else EnterTransition.None,
                exit = if (isAnimated) slideOutVertically(targetOffsetY = { it }) + fadeOut() else ExitTransition.None,
                modifier = Modifier.fillMaxSize().zIndex(10f)
            ) {
                lastSpotToLogMain?.let { spot ->
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        DxSpotLogPage(
                            spot = spot,
                            viewModel = viewModel,
                            onDismiss = { spotToLog = null },
                            onSaved = {
                                val call = spot.dxCall?.removeSuffix("-@") ?: ""
                                android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                                spotToLog = null
                            }
                        )
                    }
                }
            }"""

content = content.replace(old_code_1, new_code_1).replace(old_code_2, new_code_2)

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
    f.write(content)
print("Patched animations successfully")
