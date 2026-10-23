import sys

with open('app/src/main/java/com/example/ui/screens/DxClusterScreen.kt', 'r') as f:
    content = f.read()

old_code = """            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    viewModel.logDirectQso(qso) {
                        onSaved()
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Text("Save QSO")
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
            ) {
                Text("Cancel")
            }"""

new_code = """            Button(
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
            }"""

if old_code in content:
    with open('app/src/main/java/com/example/ui/screens/DxClusterScreen.kt', 'w') as f:
        f.write(content.replace(old_code, new_code))
    print("Patched spacer successfully")
else:
    print("Could not find old code")
