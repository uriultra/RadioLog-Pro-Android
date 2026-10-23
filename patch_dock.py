import re

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

# 1. HorizontalPager if/else conditions swap
content = content.replace("if (page == 0) {", "if (page == 1) {")
# Since we just changed page == 0 to page == 1, now there are two page == 1.
# Let's fix this safely with regex or direct replace of exact text.
