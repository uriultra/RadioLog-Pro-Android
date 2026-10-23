with open("app/src/main/java/com/example/ui/QsoViewModel.kt", "r") as f:
    content = f.read()

target = """                        val callsign = AdifHelper.parseStationCallsign(content)
                        val gridSquare = AdifHelper.parseGridSquare(content)
                        // Create new profile"""
replacement = """                        if (AdifHelper.checkConflictingCallsigns(content)) {
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                android.widget.Toast.makeText(context, "Log is invalid: Conflicting operated callsigns found.", android.widget.Toast.LENGTH_LONG).show()
                            }
                            return@withContext
                        }

                        val callsign = AdifHelper.parseStationCallsign(content)
                        val gridSquare = AdifHelper.parseGridSquare(content)
                        // Create new profile"""
content = content.replace(target, replacement)

with open("app/src/main/java/com/example/ui/QsoViewModel.kt", "w") as f:
    f.write(content)
