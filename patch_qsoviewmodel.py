import sys

with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'r') as f:
    content = f.read()

old_code = """                updateCurrentQso(
                    operatorName = response.name?.takeIf { it.isNotBlank() } ?: "",
                    country = response.country?.takeIf { it.isNotBlank() } ?: "",
                    dxcc = response.dxcc?.takeIf { it.isNotBlank() } ?: "",
                    ituZone = response.itu?.takeIf { it.isNotBlank() } ?: "",
                    cqZone = response.cq?.takeIf { it.isNotBlank() } ?: "",
                    gridSquare = response.grid?.takeIf { it.isNotBlank() } ?: ""
                )"""

new_code = """                val currentCountry = currentQso.value.country
                updateCurrentQso(
                    operatorName = response.name?.takeIf { it.isNotBlank() } ?: "",
                    country = if (currentCountry.isNotBlank()) currentCountry else (response.country?.takeIf { it.isNotBlank() } ?: ""),
                    dxcc = response.dxcc?.takeIf { it.isNotBlank() } ?: "",
                    ituZone = response.itu?.takeIf { it.isNotBlank() } ?: "",
                    cqZone = response.cq?.takeIf { it.isNotBlank() } ?: "",
                    gridSquare = response.grid?.takeIf { it.isNotBlank() } ?: ""
                )"""

if old_code in content:
    with open('app/src/main/java/com/example/ui/QsoViewModel.kt', 'w') as f:
        f.write(content.replace(old_code, new_code))
    print("Patched successfully")
else:
    print("Could not find old code")
