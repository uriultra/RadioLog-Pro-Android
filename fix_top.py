import os

for file in ["app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "app/src/main/java/com/example/ui/screens/SettingsScreen.kt"]:
    with open(file, "r") as f:
        content = f.read()
    
    # Try to fix the broken top line that has no newlines
    # Find where the first normal newline is
    first_newline = content.find('\n')
    if first_newline != -1:
        top_line = content[:first_newline]
        rest = content[first_newline:]
        
        # Now insert newlines before every "import" and "package" in the top_line
        top_line = top_line.replace('package', '\npackage')
        top_line = top_line.replace('import', '\nimport')
        top_line = top_line.replace('@file', '\n@file')
        
        # Remove any leading newlines and write back
        content = top_line.lstrip() + rest
        
        with open(file, "w") as f:
            f.write(content)
