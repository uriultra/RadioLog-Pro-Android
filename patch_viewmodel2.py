import re

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'r') as f:
    content = f.read()

target = """    suspend fun checkQrzConnection(username: String, password: String): Boolean {
        return repository.checkQrzConnection(username, password)
    }

    fun updateQrzCredentials(username: String, password: String) {
        viewModelScope.launch {
            val currentSettings = appSettings.value ?: AppSettings()
            repository.insertSettings(currentSettings.copy(qrzUsername = username, qrzPassword = password))"""
replacement = """    suspend fun checkQrzConnection(username: String, password: String): Boolean {
        return repository.checkQrzConnection(username, password)
    }

    suspend fun checkQrzApiKey(apiKey: String): Boolean {
        return repository.checkQrzApiKey(apiKey)
    }

    fun updateQrzCredentials(username: String, password: String, apiKey: String = "") {
        viewModelScope.launch {
            val currentSettings = appSettings.value ?: AppSettings()
            repository.insertSettings(currentSettings.copy(qrzUsername = username, qrzPassword = password, qrzApiKey = apiKey, qrzLogSyncEnabled = apiKey.isNotBlank()))"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'w') as f:
    f.write(content)
