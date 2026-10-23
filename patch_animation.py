import re

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

# Patch 1: Add activeSpot and LaunchedEffect
target1 = "    var spotToLog by remember { mutableStateOf<com.example.network.DxSpot?>(null) }"
replacement1 = """    var spotToLog by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
    var activeSpot by remember { mutableStateOf<com.example.network.DxSpot?>(null) }
    androidx.compose.runtime.LaunchedEffect(spotToLog) {
        if (spotToLog != null) {
            activeSpot = spotToLog
        }
    }"""
content = content.replace(target1, replacement1)

# Patch 2: First AnimatedVisibility
target2 = """                        androidx.compose.animation.AnimatedVisibility(
                            visible = spotToLog != null,
                            enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
                            exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
                            modifier = Modifier.fillMaxSize().zIndex(10f)
                        ) {
                            if (spotToLog != null) {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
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
                            }
                        }"""
replacement2 = """                        androidx.compose.animation.AnimatedVisibility(
                            visible = spotToLog != null,
                            enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
                            exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
                            modifier = Modifier.fillMaxSize().zIndex(10f)
                        ) {
                            activeSpot?.let { spot ->
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.background
                                ) {
                                    DxSpotLogPage(
                                        spot = spot,
                                        viewModel = viewModel,
                                        onDismiss = { spotToLog = null },
                                        onSaved = {
                                            val call = spot.dxCall.removeSuffix("-@")
                                            android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                                            spotToLog = null
                                        }
                                    )
                                }
                            }
                        }"""
content = content.replace(target2, replacement2)

# Patch 3: Second AnimatedVisibility (near end of file)
target3 = """                androidx.compose.animation.AnimatedVisibility(
                    visible = spotToLog != null,
                    enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
                    exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
                    modifier = Modifier.fillMaxSize().zIndex(10f)
                ) {
                    if (spotToLog != null) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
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
                    }
                }"""
replacement3 = """                androidx.compose.animation.AnimatedVisibility(
                    visible = spotToLog != null,
                    enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
                    exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
                    modifier = Modifier.fillMaxSize().zIndex(10f)
                ) {
                    activeSpot?.let { spot ->
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            DxSpotLogPage(
                                spot = spot,
                                viewModel = viewModel,
                                onDismiss = { spotToLog = null },
                                onSaved = {
                                    val call = spot.dxCall.removeSuffix("-@")
                                    android.widget.Toast.makeText(context, "QSO with $call logged!", android.widget.Toast.LENGTH_SHORT).show()
                                    spotToLog = null
                                }
                            )
                        }
                    }
                }"""
content = content.replace(target3, replacement3)

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
    f.write(content)

print("Patch applied")
