with open("app/src/main/java/com/example/ui/screens/DxClusterScreen.kt", "r") as f:
    content = f.read()

target1 = """                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                if (animationsEnabled) listState.animateScrollToItem(0) else listState.scrollToItem(0)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {"""

replacement1 = """                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                if (animationsEnabled) listState.animateScrollToItem(0) else listState.scrollToItem(0)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp)
                    ) {"""

content = content.replace(target1, replacement1)

with open("app/src/main/java/com/example/ui/screens/DxClusterScreen.kt", "w") as f:
    f.write(content)
