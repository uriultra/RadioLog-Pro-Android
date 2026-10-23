import re

with open("app/src/main/java/com/example/util/LocationHelper.kt", "r") as f:
    content = f.read()

new_format = """    fun filterGridSquare(input: String): String {
        var out = ""
        for (i in input.indices) {
            val c = input[i]
            when (i) {
                0, 1 -> if (c.isLetter()) out += c.uppercaseChar()
                2, 3 -> if (c.isDigit()) out += c
                4, 5 -> if (c.isLetter()) out += c.lowercaseChar()
            }
        }
        return out
    }
    
    fun formatGridSquare(grid: String): String {
        return grid.uppercase()
    }"""

content = content.replace("""    fun filterGridSquare(input: String): String {
        var out = ""
        for (i in input.indices) {
            val c = input[i]
            when (i) {
                0, 1 -> if (c.isLetter()) out += c.uppercaseChar()
                2, 3 -> if (c.isDigit()) out += c
                4, 5 -> if (c.isLetter()) out += c.lowercaseChar()
            }
        }
        return out
    }""", new_format)

with open("app/src/main/java/com/example/util/LocationHelper.kt", "w") as f:
    f.write(content)
