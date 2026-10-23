with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    content = f.read()

content = content.replace("import androidx.compose.runtime.getValue", "import androidx.compose.runtime.getValue\nimport androidx.compose.runtime.setValue")

with open("app/src/main/java/com/example/MainActivity.kt", "w") as f:
    f.write(content)
