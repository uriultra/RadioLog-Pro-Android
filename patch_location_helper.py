import re

with open("app/src/main/java/com/example/util/LocationHelper.kt", "r") as f:
    content = f.read()

new_is_valid = """    fun isValidGridSquare(grid: String): Boolean {
        return grid.matches(Regex("^[A-Z]{2}[0-9]{2}([a-z]{2})?$"))
    }"""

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
    }"""

content = re.sub(r"    fun isValidGridSquare.*?return false\n    }", new_is_valid, content, flags=re.DOTALL)
content = re.sub(r"    fun formatGridSquare.*?return grid.uppercase\(\)\n    }", new_format, content, flags=re.DOTALL)

with open("app/src/main/java/com/example/util/LocationHelper.kt", "w") as f:
    f.write(content)
