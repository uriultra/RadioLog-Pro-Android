import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

target = """                                    if (settings?.currentLogProfileId != profile.id) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { profileToDelete = profile },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                        ) {
                                            Text("Delete Profile", color = MaterialTheme.colorScheme.error)
                                        }
                                    }"""
replacement = """                                    Spacer(modifier = Modifier.height(8.dp))
                                    var apiKeyEditMode by remember { mutableStateOf(false) }
                                    if (apiKeyEditMode) {
                                        var editApiKey by remember { mutableStateOf(profile.qrzApiKey) }
                                        OutlinedTextField(
                                            value = editApiKey,
                                            onValueChange = { editApiKey = it },
                                            label = { Text("QRZ Logbook API Key") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                            TextButton(onClick = { apiKeyEditMode = false }) { Text("Cancel") }
                                            Spacer(Modifier.width(8.dp))
                                            TextButton(onClick = { 
                                                viewModel.updateLogProfile(profile.copy(qrzApiKey = editApiKey))
                                                apiKeyEditMode = false
                                            }) { Text("Save") }
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { apiKeyEditMode = true },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Edit API Key")
                                        }
                                    }

                                    if (settings?.currentLogProfileId != profile.id) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { profileToDelete = profile },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                        ) {
                                            Text("Delete Profile", color = MaterialTheme.colorScheme.error)
                                        }
                                    }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
