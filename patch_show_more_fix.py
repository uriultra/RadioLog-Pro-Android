with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

show_more_box = """        if (!forceShowMore) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .clickable { showMore = !showMore }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (showMore) "Show Less" else "Show More",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
"""

target = """        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = {"""

replacement = show_more_box + """        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = {"""

content = content.replace(target, replacement)
with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
