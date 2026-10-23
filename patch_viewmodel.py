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
            val pass = qrzPass ?: settings?.qrzPassword"""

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
            val apiKey = qrzApiKey ?: settings?.qrzApiKey"""

content = content.replace(target, replacement)

target2 = """            val currentSettings = settings ?: AppSettings()
            repository.updateSettings(
                currentSettings.copy(
                    currentLogProfileId = newProfileId.toInt(),
                    qrzUsername = user ?: currentSettings.qrzUsername,
                    qrzPassword = pass ?: currentSettings.qrzPassword
                )
            )"""

replacement2 = """            val currentSettings = settings ?: AppSettings()
            repository.updateSettings(
                currentSettings.copy(
                    currentLogProfileId = newProfileId.toInt(),
                    qrzUsername = user ?: currentSettings.qrzUsername,
                    qrzPassword = pass ?: currentSettings.qrzPassword,
                    qrzApiKey = apiKey ?: currentSettings.qrzApiKey
                )
            )"""

content = content.replace(target2, replacement2)

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'w') as f:
    f.write(content)
