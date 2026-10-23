import re

with open('app/src/main/java/com/example/ui/screens/PrivacyPolicyScreen.kt', 'r') as f:
    content = f.read()

target = """            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun PolicySection(title: String, content: String) {"""

replacement = """            Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun PolicySection(title: String, content: String) {"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/PrivacyPolicyScreen.kt', 'w') as f:
    f.write(content)
