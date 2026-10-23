import re

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

target1 = """                        if (spotToLog != null) {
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

replacement1 = """                        androidx.compose.animation.AnimatedVisibility(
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

target2 = """            if (!isSplitScreen && spotToLog != null) {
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

replacement2 = """            if (!isSplitScreen) {
                androidx.compose.animation.AnimatedVisibility(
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
                }
            }"""

if target1 in content:
    content = content.replace(target1, replacement1)
    print("Replaced target1")
else:
    print("Could not find target1")

if target2 in content:
    content = content.replace(target2, replacement2)
    print("Replaced target2")
else:
    print("Could not find target2")

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
    f.write(content)

