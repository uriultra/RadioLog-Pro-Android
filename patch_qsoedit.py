import re

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

# formatGridSquare -> filterGridSquare
content = content.replace('LocationHelper.formatGridSquare(it)', 'LocationHelper.filterGridSquare(it)')

# callsign 15 char limit (if there's a callsign field update logic)
old_call_update = 'if (it.uppercase() != currentQso.callsign) viewModel.updateCurrentQso(callsign = it.uppercase(), country = "", dxcc = "", ituZone = "", cqZone = "", operatorName = "", gridSquare = "")'
new_call_update = """val f = it.filter { c -> c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '/' }
                    if (f.length <= 15) {
                        if (f.uppercase() != currentQso.callsign) viewModel.updateCurrentQso(callsign = f.uppercase(), country = "", dxcc = "", ituZone = "", cqZone = "", operatorName = "", gridSquare = "")
                    }"""
content = content.replace(old_call_update, new_call_update)

# simplified isValid
old_is_valid = """val isValid = isValidCallsign(currentQso.callsign) && currentQso.frequency.isNotBlank() &&
                  currentQso.band.isNotBlank() && currentQso.mode.isNotBlank() &&
                  currentQso.rstSent.isNotBlank() && currentQso.rstReceived.isNotBlank() && (currentQso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare))"""
new_is_valid = "val isValid = isValidCallsign(currentQso.callsign) && currentQso.frequency.isNotBlank() && (currentQso.gridSquare.isBlank() || com.example.util.LocationHelper.isValidGridSquare(currentQso.gridSquare))"
content = content.replace(old_is_valid, new_is_valid)

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
