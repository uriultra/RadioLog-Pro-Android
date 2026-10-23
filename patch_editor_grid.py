with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "r") as f:
    content = f.read()

target = """        OutlinedTextField(
            value = gridSquare,
            onValueChange = { gridSquare = LocationHelper.filterGridSquare(it) },"""
replacement = """        OutlinedTextField(
            value = gridSquare,
            onValueChange = { newValue -> 
                val f = newValue.take(6)
                var valid = true
                var transformed = ""
                for (i in f.indices) {
                    val c = f[i]
                    if (i < 2) {
                        if (c.isLetter()) transformed += c.uppercaseChar() else valid = false
                    } else if (i < 4) {
                        if (c.isDigit()) transformed += c else valid = false
                    } else {
                        if (c.isLetter()) transformed += c.lowercaseChar() else valid = false
                    }
                }
                if (valid) {
                    gridSquare = transformed
                }
            },"""

content = content.replace(target, replacement)

with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "w") as f:
    f.write(content)
