import re

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "r") as f:
    content = f.read()

# Fix the missing braces:
content = content.replace("            } // Row end\n            \n            if (!isTablet) {", "                            }\n                        }\n                    }\n                }\n            } // Row end\n            \n            if (!isTablet) {")

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "w") as f:
    f.write(content)
