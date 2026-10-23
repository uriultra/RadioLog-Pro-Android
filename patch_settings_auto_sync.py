import re

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'r') as f:
    content = f.read()

# Settings should still have the switch for qrzLogSyncEnabled, but maybe placed under the Log Profiles section?
# The user said: "We will move the logbook synchronization to the part when creating a log, so every log will have its own api key. This will be changed in the initial setup and the settings page"
# Actually, qrzLogSyncEnabled is still global, or is it per profile? The db migration didn't add it per profile, just global.
# Let's add the API key field in SettingsScreen for editing existing profiles.

target = """                                                if (isLocked) Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            }
                                            Text(profile.callsign, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }"""
replacement = """                                                if (isLocked) Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            }
                                            Text(profile.callsign, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (profile.qrzApiKey.isNotBlank()) {
                                                Text("Logbook Sync Enabled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }"""
content = content.replace(target, replacement)


# Adding a switch to globally enable/disable logbook sync in Settings
target2 = """                        Text("Log Profiles", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)"""
replacement2 = """                        Text("Log Profiles", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Logbook Auto-Sync", style = MaterialTheme.typography.bodyLarge)
                                Text("Sync new QSOs to QRZ Logbook automatically (if API key is set)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = settings?.qrzLogSyncEnabled == true,
                                onCheckedChange = { 
                                    settings?.let { s -> viewModel.updateSettings(s.copy(qrzLogSyncEnabled = it)) }
                                }
                            )
                        }"""
content = content.replace(target2, replacement2)

with open('app/src/main/java/com/example/ui/screens/SettingsScreen.kt', 'w') as f:
    f.write(content)
