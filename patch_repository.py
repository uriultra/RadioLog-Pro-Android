import re

with open('app/src/main/java/com/example/data/QsoRepository.kt', 'r') as f:
    content = f.read()

target = "suspend fun checkQrzConnection(username: String, password: String) = qrzService.checkQrzConnection(username, password)"
replacement = """suspend fun checkQrzConnection(username: String, password: String) = qrzService.checkQrzConnection(username, password)
    suspend fun checkQrzApiKey(apiKey: String) = qrzService.checkQrzApiKey(apiKey)
    suspend fun insertQrzLogbook(adif: String, apiKey: String) = qrzService.insertQso(adif, apiKey)"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/data/QsoRepository.kt', 'w') as f:
    f.write(content)
