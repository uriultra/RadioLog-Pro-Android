import re

def fix(filename):
    with open(filename, "r") as f:
        content = f.read()
    
    # replace any lack of newlines after package or imports
    content = re.sub(r'(@file:Suppress\("DEPRECATION"\))(package )', r'\1\n\2', content)
    content = re.sub(r'(package com\.example\.ui\.screens)(import )', r'\1\n\2', content)
    content = re.sub(r'(import androidx\.compose\.ui\.platform\.LocalFocusManager)(@file:)', r'\1\n\2', content)
    
    with open(filename, "w") as f:
        f.write(content)

fix("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt")
fix("app/src/main/java/com/example/ui/screens/SettingsScreen.kt")
