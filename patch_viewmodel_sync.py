import re

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'r') as f:
    content = f.read()

target = """            val currentSettings = settings ?: AppSettings()
            repository.updateSettings(
                currentSettings.copy(
                    currentLogProfileId = newProfileId.toInt(),
                    qrzUsername = user ?: currentSettings.qrzUsername,
                    qrzPassword = pass ?: currentSettings.qrzPassword,
                    qrzApiKey = apiKey ?: currentSettings.qrzApiKey
                )
            )"""
replacement = """            val currentSettings = settings ?: AppSettings()
            repository.updateSettings(
                currentSettings.copy(
                    currentLogProfileId = newProfileId.toInt(),
                    qrzUsername = user ?: currentSettings.qrzUsername,
                    qrzPassword = pass ?: currentSettings.qrzPassword
                )
            )"""
content = content.replace(target, replacement)

target2 = """            val profile = LogProfile(
                logName = logName,
                callsign = callsign,
                name = finalName,
                gridSquare = finalGrid
            )"""
replacement2 = """            val profile = LogProfile(
                logName = logName,
                callsign = callsign,
                name = finalName,
                gridSquare = finalGrid,
                qrzApiKey = apiKey ?: ""
            )"""
content = content.replace(target2, replacement2)

target3 = """    fun updateQrzCredentials(username: String, password: String, apiKey: String = "") {
        viewModelScope.launch {
            val currentSettings = appSettings.value ?: AppSettings()
            repository.insertSettings(currentSettings.copy(qrzUsername = username, qrzPassword = password, qrzApiKey = apiKey, qrzLogSyncEnabled = apiKey.isNotBlank()))"""
replacement3 = """    fun updateQrzCredentials(username: String, password: String, apiKey: String = "") {
        viewModelScope.launch {
            val currentSettings = appSettings.value ?: AppSettings()
            repository.insertSettings(currentSettings.copy(qrzUsername = username, qrzPassword = password))"""
content = content.replace(target3, replacement3)

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'w') as f:
    f.write(content)
