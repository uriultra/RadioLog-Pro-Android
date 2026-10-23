import re

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

target = 'val call = spot.dxCall.removeSuffix("-@")'
replacement = 'val call = spot.dxCall?.removeSuffix("-@") ?: ""'

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
    f.write(content)
