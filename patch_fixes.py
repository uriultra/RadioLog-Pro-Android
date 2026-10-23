import re

with open("app/src/main/java/com/example/ui/QsoViewModel.kt", "r") as f:
    content = f.read()
content = content.replace("withContext(kotlinx.coroutines.Dispatchers.Main)", "kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main)")
with open("app/src/main/java/com/example/ui/QsoViewModel.kt", "w") as f:
    f.write(content)

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

content = content.replace("@Composable\n@Composable\nfun RstInput", "@Composable\nfun RstInput")

imports = """import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Slider
"""

# add imports
content = content.replace("import androidx.compose.foundation.lazy.LazyColumn", imports)
content = content.replace("import androidx.compose.foundation.lazy.items\nimport androidx.compose.foundation.lazy.rememberLazyListState\nimport androidx.compose.material3.Slider\n", "")
# this is a bit messy, let's just do a clean replace

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
