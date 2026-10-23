import sys

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

old_code = """                if (isSplitScreen) {
                    // Split screen mode
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        EmbeddedQsoEditScreen(
                            viewModel = viewModel,
                            forceShowMore = false,
                            onSave = { 
                                 viewModel.resetCurrentQso()
                            }
                        )
                    }"""

new_code = """                if (isSplitScreen) {
                    // Split screen mode
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        EmbeddedQsoEditScreen(
                            viewModel = viewModel,
                            forceShowMore = false,
                            onSave = { 
                                 viewModel.resetCurrentQso()
                            }
                        )
                        
                        if (spotToLog != null) {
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
                        }
                    }"""

if old_code in content:
    with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
        f.write(content.replace(old_code, new_code))
    print("Patched split screen successfully")
else:
    print("Could not find split screen old code")
