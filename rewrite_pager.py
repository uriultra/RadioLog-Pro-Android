import re

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "r") as f:
    content = f.read()

# Update Pager order for non-tablet:
# Page 0 = Cluster
# Page 1 = Add QSO
# Page 2 = Recent QSOs

content = re.sub(
    r"(val pagerState = rememberPagerState\(initialPage = )1(\))",
    r"\g<1>1\g<2>",
    content
)

# For the Dock item updating, let's find the bottom dock rendering
dock_regex = r"(if \(!isTablet\) \{.*?Box\(\s*modifier = Modifier\s*\.fillMaxWidth\(\)\s*\.align\(Alignment\.BottomCenter\).*?\}\s*\}) // Row end"
# Wait, the comment "// Row end" is above the dock. Let's look at the tail of QsoListScreen.kt

