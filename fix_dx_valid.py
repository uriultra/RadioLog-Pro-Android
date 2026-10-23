import re

with open("app/src/main/java/com/example/ui/screens/DxClusterScreen.kt", "r") as f:
    content = f.read()

# Replace isValid calculation
old_is_valid = "val isValid = isValidCallsign(qso.callsign) && qso.frequency.isNotBlank() && (qso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(qso.gridSquare))"
new_is_valid = """val isValid = isValidCallsign(qso.callsign) && qso.frequency.isNotBlank() &&
            qso.band.isNotBlank() && isModeValid &&
            isValidRstSent && isValidRstRecv &&
            isValidZone(qso.dxcc, 999) && isValidZone(qso.ituZone, 90) && isValidZone(qso.cqZone, 40)"""

content = content.replace(old_is_valid, new_is_valid)

with open("app/src/main/java/com/example/ui/screens/DxClusterScreen.kt", "w") as f:
    f.write(content)
