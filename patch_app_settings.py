import re

with open('app/src/main/java/com/example/data/AppSettings.kt', 'r') as f:
    content = f.read()

target = "val qrzPassword: String = \"\","
replacement = """val qrzPassword: String = "",
    val qrzApiKey: String = "","""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/data/AppSettings.kt', 'w') as f:
    f.write(content)
