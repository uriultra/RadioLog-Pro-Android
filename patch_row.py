with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    lines = f.readlines()

for i, line in enumerate(lines):
    if "modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)," in line and "horizontalArrangement = Arrangement.spacedBy(8.dp)" in lines[i+1]:
        # found the row
        row_idx = i - 1
        lines.insert(row_idx, """
        if (!forceShowMore) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 8.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .clickable { showMore = !showMore }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Text(
                        if (showMore) "Show Less" else "Show More",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
""")
        break

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.writelines(lines)
