import re

with open('app/src/main/java/com/example/data/LogProfile.kt', 'r') as f:
    content = f.read()

target = """    val gridSquare: String = ""
)"""
replacement = """    val gridSquare: String = "",
    val qrzApiKey: String = ""
)"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/data/LogProfile.kt', 'w') as f:
    f.write(content)
