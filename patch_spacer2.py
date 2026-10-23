import sys
import re

with open('app/src/main/java/com/example/ui/screens/DxClusterScreen.kt', 'r') as f:
    content = f.read()

pattern = r'Spacer\(modifier = Modifier\.height\(8\.dp\)\)\s*Button\(\s*onClick = \{\s*viewModel\.logDirectQso\(qso\) \{\s*onSaved\(\)\s*\}\s*\},.*?Text\("Cancel"\)\s*\}\s*\}'

match = re.search(pattern, content, re.DOTALL)
if match:
    new_str = """Button(
                onClick = {
                    viewModel.logDirectQso(qso) {
                        onSaved()
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text("Save QSO")
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text("Cancel")
            }
        }"""
    content = content[:match.start()] + new_str + content[match.end():]
    with open('app/src/main/java/com/example/ui/screens/DxClusterScreen.kt', 'w') as f:
        f.write(content)
    print("Patched with regex successfully")
else:
    print("No match found")

