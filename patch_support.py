with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "r") as f:
    content = f.read()

content = content.replace('text = "Send a message to our support team. We answer inquiries within 12 to 48 hours.",', 'text = "Send a message to our support team. We answer inquiries in up to 48 hours.",')

target_support_column = """                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {"""
replacement_support_column = """                    Column(
                        modifier = Modifier
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {"""
content = content.replace(target_support_column, replacement_support_column)

with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "w") as f:
    f.write(content)
