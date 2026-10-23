with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    content = f.read()

target = """        val sharedPrefsForPolicy = getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        var showPolicyUpdate by remember { androidx.compose.runtime.mutableStateOf(sharedPrefsForPolicy.getInt("policy_version", 1) < 2) }
        Surface("""

replacement = """        val sharedPrefsForPolicy = getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        var showPolicyUpdate by remember { androidx.compose.runtime.mutableStateOf(false) }

        androidx.compose.runtime.LaunchedEffect(settings) {
            if (settings != null) {
                val storedVersion = sharedPrefsForPolicy.getInt("policy_version", 0)
                if (storedVersion == 0) {
                    if (settings!!.currentLogProfileId == -1) {
                        // Fresh install, set version silently
                        sharedPrefsForPolicy.edit().putInt("policy_version", 2).apply()
                    } else {
                        // Existing user prior to policy tracking
                        showPolicyUpdate = true
                    }
                } else if (storedVersion < 2) {
                    showPolicyUpdate = true
                }
            }
        }
        
        Surface("""

content = content.replace(target, replacement)

with open("app/src/main/java/com/example/MainActivity.kt", "w") as f:
    f.write(content)
