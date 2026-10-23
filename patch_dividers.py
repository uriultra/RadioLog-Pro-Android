with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

content = content.replace("HorizontalDivider()", "Spacer(modifier = Modifier.height(8.dp))\n        HorizontalDivider()\n        Spacer(modifier = Modifier.height(8.dp))")
with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
