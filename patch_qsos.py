import re

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

target1 = """    val qsos by viewModel.qsos.collectAsStateWithLifecycle()"""
replacement1 = """    val qsos by viewModel.qsos.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()"""

target2 = """                                        if (filteredQsos.isEmpty()) {"""
replacement2 = """                                        if (isImporting) {
                                            Box(
                                                modifier = Modifier.fillMaxSize().weight(1f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                                    Text("Importing log...", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        } else if (filteredQsos.isEmpty()) {"""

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
