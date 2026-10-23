import re

with open("app/src/main/java/com/example/ui/screens/DxClusterScreen.kt", "r") as f:
    content = f.read()

old_regex = r"val isValid = isValidCallsign\(qso\.callsign\) && qso\.frequency\.isNotBlank\(\) &&\s*qso\.band\.isNotBlank\(\) && isModeValid &&\s*isValidRstSent && isValidRstRecv &&\s*isValidZone\(qso\.dxcc, 999\) && isValidZone\(qso\.ituZone, 90\) && isValidZone\(qso\.cqZone, 40\)"
new_is_valid = "val isValid = isValidCallsign(qso.callsign) && qso.frequency.isNotBlank() && (qso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(qso.gridSquare))"

new_content = re.sub(old_regex, new_is_valid, content, flags=re.MULTILINE)

with open("app/src/main/java/com/example/ui/screens/DxClusterScreen.kt", "w") as f:
    f.write(new_content)
