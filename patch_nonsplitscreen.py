import sys

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

old_code = """                )
            }
        } // Scaffold end"""

new_code = """                )
            }
            
            if (!isSplitScreen && spotToLog != null) {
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
        } // Scaffold end"""

if old_code in content:
    with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
        f.write(content.replace(old_code, new_code))
    print("Patched non-split screen successfully")
else:
    print("Could not find non-split screen old code")
