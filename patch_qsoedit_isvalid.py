import re

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

# Replace isValid calculation
old_is_valid = """    val isValid = isValidCallsign(currentQso.callsign) && currentQso.frequency.isNotBlank() &&
                  currentQso.band.isNotBlank() && isModeValid &&
                  isValidRstSent && isValidRstRecv &&
                  isValidZone(currentQso.dxcc, 999) && isValidZone(currentQso.ituZone, 90) && isValidZone(currentQso.cqZone, 40) && (currentQso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare))"""
new_is_valid = "    val isValid = isValidCallsign(currentQso.callsign) && currentQso.frequency.isNotBlank() && (currentQso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare))"

content = content.replace(old_is_valid, new_is_valid)

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
