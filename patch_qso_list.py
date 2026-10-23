with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "r") as f:
    content = f.read()

target1 = """                                                    SmallFloatingActionButton(
                                                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                                    ) {"""

replacement1 = """                                                    SmallFloatingActionButton(
                                                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                        elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp)
                                                    ) {"""

content = content.replace(target1, replacement1)

target2 = """                            Box(
                                modifier = Modifier
                                    .offset(x = indicatorOffset)
                                    .size(48.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            )"""

replacement2 = """                            Box(
                                modifier = Modifier
                                    .offset(x = indicatorOffset)
                                    .size(48.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )"""

content = content.replace(target2, replacement2)

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "w") as f:
    f.write(content)
