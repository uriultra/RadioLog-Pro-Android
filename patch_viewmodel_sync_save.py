import re

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'r') as f:
    content = f.read()

target = """            val settings = appSettings.value
            val profile = currentLogProfile.value
            if (settings?.qrzLogSyncEnabled == true && settings.qrzApiKey.isNotBlank() && profile != null) {
                val adif = com.example.util.AdifHelper.exportToAdif(listOf(qsoToSave), profile.callsign)
                repository.insertQrzLogbook(adif, settings.qrzApiKey)
            }"""

replacement = """            val settings = appSettings.value
            val profile = currentLogProfile.value
            if (settings?.qrzLogSyncEnabled == true && profile != null && profile.qrzApiKey.isNotBlank()) {
                val adif = com.example.util.AdifHelper.exportToAdif(listOf(qsoToSave), profile.callsign)
                repository.insertQrzLogbook(adif, profile.qrzApiKey)
            }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'w') as f:
    f.write(content)
