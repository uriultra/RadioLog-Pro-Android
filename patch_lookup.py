import sys

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'r') as f:
    content = f.read()

old_code = """        viewModelScope.launch {
            _isLookupLoading.value = true
            val response = repository.lookupCallsign(callsign.trim(), settings.qrzUsername, settings.qrzPassword)
            if (response != null) {
                val currentCountry = currentQso.value.country
                updateCurrentQso(
                    operatorName = response.name?.takeIf { it.isNotBlank() } ?: "",
                    country = if (currentCountry.isNotBlank()) currentCountry else (response.country?.takeIf { it.isNotBlank() } ?: ""),
                    dxcc = response.dxcc?.takeIf { it.isNotBlank() } ?: "",
                    ituZone = response.itu?.takeIf { it.isNotBlank() } ?: "",
                    cqZone = response.cq?.takeIf { it.isNotBlank() } ?: "",
                    gridSquare = response.grid?.takeIf { it.isNotBlank() } ?: ""
                )
            } else {
                updateCurrentQso(
                    operatorName = "",
                    country = "",
                    dxcc = "",
                    ituZone = "",
                    cqZone = "",
                    gridSquare = ""
                )
            }
            _isLookupLoading.value = false
        }"""

new_code = """        viewModelScope.launch {
            _isLookupLoading.value = true
            val response = repository.lookupCallsign(callsign.trim(), settings.qrzUsername, settings.qrzPassword)
            
            // Check if the current callsign still matches what we looked up.
            // If the user cleared the form or started typing a new callsign, we abort updating.
            if (_currentQso.value.callsign.trim().uppercase() == callsign.trim().uppercase()) {
                if (response != null) {
                    val currentCountry = currentQso.value.country
                    updateCurrentQso(
                        operatorName = response.name?.takeIf { it.isNotBlank() } ?: "",
                        country = if (currentCountry.isNotBlank()) currentCountry else (response.country?.takeIf { it.isNotBlank() } ?: ""),
                        dxcc = response.dxcc?.takeIf { it.isNotBlank() } ?: "",
                        ituZone = response.itu?.takeIf { it.isNotBlank() } ?: "",
                        cqZone = response.cq?.takeIf { it.isNotBlank() } ?: "",
                        gridSquare = response.grid?.takeIf { it.isNotBlank() } ?: ""
                    )
                } else {
                    updateCurrentQso(
                        operatorName = "",
                        country = "",
                        dxcc = "",
                        ituZone = "",
                        cqZone = "",
                        gridSquare = ""
                    )
                }
            }
            _isLookupLoading.value = false
        }"""

if old_code in content:
    with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'w') as f:
        f.write(content.replace(old_code, new_code))
    print("Patched successfully")
else:
    print("Could not find old code")
