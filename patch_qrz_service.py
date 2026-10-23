import re

with open('app/src/main/java/com/example/network/QrzService.kt', 'r') as f:
    content = f.read()

target = """    suspend fun checkQrzConnection(username: String, password: String): Boolean = withContext(Dispatchers.IO) {
        authenticate(username, password) != null
    }"""
replacement = """    suspend fun checkQrzConnection(username: String, password: String): Boolean = withContext(Dispatchers.IO) {
        authenticate(username, password) != null
    }

    suspend fun checkQrzApiKey(apiKey: String): Boolean = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext false
        val url = "https://logbook.qrz.com/api"
        val requestBody = okhttp3.FormBody.Builder()
            .add("KEY", apiKey)
            .add("ACTION", "STATUS")
            .build()
        val request = Request.Builder().url(url).post(requestBody).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext false
                return@withContext body.contains("RESULT=OK")
            }
        } catch (e: Exception) {
            Log.e("QrzService", "API Key Check Error", e)
            false
        }
    }

    suspend fun insertQso(adif: String, apiKey: String): Boolean = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || adif.isBlank()) return@withContext false
        val url = "https://logbook.qrz.com/api"
        val requestBody = okhttp3.FormBody.Builder()
            .add("KEY", apiKey)
            .add("ACTION", "INSERT")
            .add("ADIF", adif)
            .build()
        val request = Request.Builder().url(url).post(requestBody).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext false
                return@withContext body.contains("RESULT=OK")
            }
        } catch (e: Exception) {
            Log.e("QrzService", "Insert Error", e)
            false
        }
    }"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/network/QrzService.kt', 'w') as f:
    f.write(content)
