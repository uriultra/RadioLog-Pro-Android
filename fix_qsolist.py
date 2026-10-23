import re

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "r") as f:
    content = f.read()

# Add Color import
if "import androidx.compose.ui.graphics.Color" not in content:
    content = content.replace("import androidx.compose.ui.graphics.vector.ImageVector", "import androidx.compose.ui.graphics.vector.ImageVector\nimport androidx.compose.ui.graphics.Color")

# Fix missing closing brace
# Count the braces before QsoItemCard
parts = content.split("@Composable\nfun QsoItemCard")
if len(parts) == 2:
    # Let's count { and } in parts[0]
    opens = parts[0].count("{")
    closes = parts[0].count("}")
    if opens > closes:
        diff = opens - closes
        # Insert closing braces at the end of parts[0]
        parts[0] = parts[0] + ("}" * diff) + "\n"
        content = "@Composable\nfun QsoItemCard".join(parts)

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "w") as f:
    f.write(content)

