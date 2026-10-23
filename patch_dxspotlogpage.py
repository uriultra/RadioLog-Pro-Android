import sys

with open('app/src/main/java/com/example/ui/screens/DxClusterScreen.kt', 'r') as f:
    content = f.read()

old_code = """                    qso = qso.copy(
                        operatorName = response.name ?: qso.operatorName,
                        country = if (!response.country.isNullOrBlank()) response.country else qso.country,
                        dxcc = response.dxcc ?: qso.dxcc,
                        ituZone = response.itu ?: qso.ituZone,
                        cqZone = response.cq ?: qso.cqZone
                    )"""

new_code = """                    val currentCountry = qso.country
                    qso = qso.copy(
                        operatorName = response.name ?: qso.operatorName,
                        country = if (currentCountry.isNotBlank()) currentCountry else (response.country ?: qso.country),
                        dxcc = response.dxcc ?: qso.dxcc,
                        ituZone = response.itu ?: qso.ituZone,
                        cqZone = response.cq ?: qso.cqZone
                    )"""

if old_code in content:
    with open('app/src/main/java/com/example/ui/screens/DxClusterScreen.kt', 'w') as f:
        f.write(content.replace(old_code, new_code))
    print("Patched successfully")
else:
    print("Could not find old code")
