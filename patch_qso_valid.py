import re

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

# Replace isValid calculation
old_is_valid_regex = r"val isValid = isValidCallsign\(currentQso.callsign\) && currentQso\.frequency\.isNotBlank\(\) &&\s*currentQso\.band\.isNotBlank\(\) && currentQso\.mode\.isNotBlank\(\) &&\s*currentQso\.rstSent\.isNotBlank\(\) && currentQso\.rstReceived\.isNotBlank\(\) && \(currentQso\.gridSquare\.isBlank\(\) \|\| com\.example\.util\.LocationHelper\.isValidGridSquare\(currentQso\.gridSquare\)\)"
new_is_valid = "val isValid = isValidCallsign(currentQso.callsign) && currentQso.frequency.isNotBlank() && (currentQso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare))"

new_content = re.sub(old_is_valid_regex, new_is_valid, content, flags=re.MULTILINE)

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(new_content)
