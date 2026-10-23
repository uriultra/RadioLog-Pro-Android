import sys

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

old_code_1 = """                        AnimatedVisibility(
                            visible = spotToLog != null,
                            enter = if (isAnimated) slideInVertically(initialOffsetY = { it }) + fadeIn() else EnterTransition.None,
                            exit = if (isAnimated) slideOutVertically(targetOffsetY = { it }) + fadeOut() else ExitTransition.None,
                            modifier = Modifier.fillMaxSize().zIndex(10f)
                        ) {"""

new_code_1 = """                        androidx.compose.animation.AnimatedVisibility(
                            visible = spotToLog != null,
                            enter = if (isAnimated) slideInVertically(initialOffsetY = { it }) + fadeIn() else EnterTransition.None,
                            exit = if (isAnimated) slideOutVertically(targetOffsetY = { it }) + fadeOut() else ExitTransition.None,
                            modifier = Modifier.fillMaxSize().zIndex(10f)
                        ) {"""
                        
old_code_2 = """            AnimatedVisibility(
                visible = !isSplitScreen && spotToLog != null,
                enter = if (isAnimated) slideInVertically(initialOffsetY = { it }) + fadeIn() else EnterTransition.None,
                exit = if (isAnimated) slideOutVertically(targetOffsetY = { it }) + fadeOut() else ExitTransition.None,
                modifier = Modifier.fillMaxSize().zIndex(10f)
            ) {"""

new_code_2 = """            androidx.compose.animation.AnimatedVisibility(
                visible = !isSplitScreen && spotToLog != null,
                enter = if (isAnimated) slideInVertically(initialOffsetY = { it }) + fadeIn() else EnterTransition.None,
                exit = if (isAnimated) slideOutVertically(targetOffsetY = { it }) + fadeOut() else ExitTransition.None,
                modifier = Modifier.fillMaxSize().zIndex(10f)
            ) {"""

content = content.replace(old_code_1, new_code_1).replace(old_code_2, new_code_2)

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
    f.write(content)
print("Patched animations successfully")
