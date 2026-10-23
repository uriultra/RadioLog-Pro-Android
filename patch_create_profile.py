import re

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'r') as f:
    content = f.read()

target = """    fun createProfileAndSetCurrent(
        logName: String, 
        callsign: String, 
        name: String, 
        gridSquare: String,
        qrzUser: String? = null,
        qrzPass: String? = null
    ) {
        viewModelScope.launch {
            var finalName = name
            var finalGrid = gridSquare
            val settings = appSettings.value
            
            val user = qrzUser ?: settings?.qrzUsername
            val pass = qrzPass ?: settings?.qrzPassword
            
            if (!user.isNullOrBlank() && !pass.isNullOrBlank()) {
                val response = repository.lookupCallsign(callsign.trim(), user, pass)
                if (response != null) {
                    if (finalName.isBlank() && !response.name.isNullOrBlank()) finalName = response.name
                    if (finalGrid.isBlank() && !response.grid.isNullOrBlank()) finalGrid = response.grid
                }
            }
            
            val newProfile = LogProfile(
                logName = logName,
                callsign = callsign.trim().uppercase(),
                name = finalName,
                gridSquare = finalGrid.trim()
            )
            val id = repository.insertLogProfile(newProfile)
            val currentSettings = settings ?: AppSettings()
            
            val updatedSettings = if (qrzUser != null && qrzPass != null) {
                currentSettings.copy(currentLogProfileId = id.toInt(), qrzUsername = qrzUser, qrzPassword = qrzPass)
            } else {
                currentSettings.copy(currentLogProfileId = id.toInt())
            }
            
            repository.insertSettings(updatedSettings)
        }
    }"""
replacement = """    fun createProfileAndSetCurrent(
        logName: String, 
        callsign: String, 
        name: String, 
        gridSquare: String,
        qrzUser: String? = null,
        qrzPass: String? = null,
        qrzApiKey: String? = null
    ) {
        viewModelScope.launch {
            var finalName = name
            var finalGrid = gridSquare
            val settings = appSettings.value
            
            val user = qrzUser ?: settings?.qrzUsername
            val pass = qrzPass ?: settings?.qrzPassword
            
            if (!user.isNullOrBlank() && !pass.isNullOrBlank()) {
                val response = repository.lookupCallsign(callsign.trim(), user, pass)
                if (response != null) {
                    if (finalName.isBlank() && !response.name.isNullOrBlank()) finalName = response.name
                    if (finalGrid.isBlank() && !response.grid.isNullOrBlank()) finalGrid = response.grid
                }
            }
            
            val newProfile = LogProfile(
                logName = logName,
                callsign = callsign.trim().uppercase(),
                name = finalName,
                gridSquare = finalGrid.trim()
            )
            val id = repository.insertLogProfile(newProfile)
            val currentSettings = settings ?: AppSettings()
            
            var updatedSettings = currentSettings.copy(currentLogProfileId = id.toInt())
            if (qrzUser != null && qrzPass != null) {
                updatedSettings = updatedSettings.copy(qrzUsername = qrzUser, qrzPassword = qrzPass)
            }
            if (qrzApiKey != null) {
                updatedSettings = updatedSettings.copy(qrzApiKey = qrzApiKey, qrzLogSyncEnabled = qrzApiKey.isNotBlank())
            }
            
            repository.insertSettings(updatedSettings)
        }
    }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'w') as f:
    f.write(content)
