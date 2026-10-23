import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """                SettingsPage.LOGS -> {
                    var profileToDelete by remember { mutableStateOf<com.example.data.LogProfile?>(null) }
                    val context = LocalContext.current
                    
                    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) {
                            viewModel.importAdifAsNewProfile(context, uri)
                        }
                    }"""

replacement = """                SettingsPage.LOGS -> {
                    var profileToDelete by remember { mutableStateOf<com.example.data.LogProfile?>(null) }
                    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
                    var pendingImportName by remember { mutableStateOf("") }
                    val context = LocalContext.current
                    
                    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) {
                            val defaultName = viewModel.getFileName(context, uri).take(20)
                            if (profiles.any { it.logName.equals(defaultName, ignoreCase = true) }) {
                                pendingImportName = defaultName
                                pendingImportUri = uri
                            } else {
                                viewModel.importAdifAsNewProfile(context, uri)
                            }
                        }
                    }"""
content = content.replace(target, replacement)

target2 = """                    var showExportOptionsForProfile by remember { mutableStateOf<Int?>(null) }"""

replacement2 = """                    var showExportOptionsForProfile by remember { mutableStateOf<Int?>(null) }

                    if (pendingImportUri != null) {
                        androidx.compose.ui.window.Dialog(onDismissRequest = { pendingImportUri = null }) {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                                Column(modifier = Modifier.padding(24.dp)) {
                                    Text("Duplicate Log Name", style = MaterialTheme.typography.headlineSmall)
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text("A log with this name already exists. Please enter a different name for the imported log.", style = MaterialTheme.typography.bodyMedium)
                                    Spacer(modifier = Modifier.height(16.dp))
                                    
                                    val isNameDuplicate = profiles.any { it.logName.equals(pendingImportName, ignoreCase = true) }
                                    
                                    OutlinedTextField(
                                        value = pendingImportName, 
                                        onValueChange = { if (it.length <= 25) pendingImportName = it }, 
                                        label = { Text("Log Name") }, 
                                        singleLine = true,
                                        isError = isNameDuplicate,
                                        modifier = Modifier.fillMaxWidth(),
                                        supportingText = {
                                            if (isNameDuplicate) {
                                                Text("A log with that name already exists, please enter a different one", color = MaterialTheme.colorScheme.error)
                                            } else {
                                                Text(
                                                    text = "${pendingImportName.length}/25",
                                                    modifier = Modifier.fillMaxWidth().offset(x = 12.dp),
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                                    color = if (pendingImportName.length == 25) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        TextButton(onClick = { pendingImportUri = null }) {
                                            Text("Cancel")
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = { 
                                                viewModel.importAdifAsNewProfile(context, pendingImportUri!!, pendingImportName)
                                                pendingImportUri = null
                                            },
                                            enabled = pendingImportName.isNotBlank() && !isNameDuplicate
                                        ) {
                                            Text("Import")
                                        }
                                    }
                                }
                            }
                        }
                    }"""
content = content.replace(target2, replacement2)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
