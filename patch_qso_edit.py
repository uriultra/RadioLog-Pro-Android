with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

target1 = """        if (!forceShowMore) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMore = !showMore }
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (showMore) "Show Less" else "Show More",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }"""

replacement1 = """        if (!forceShowMore) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .clickable { showMore = !showMore }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (showMore) "Show Less" else "Show More",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }"""

content = content.replace(target1, replacement1)
content = content.replace("HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))", "HorizontalDivider()")

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
