with open("app/src/main/java/com/example/ui/QsoViewModel.kt", "r") as f:
    content = f.read()

target = """        viewModelScope.launch {
            if (qsoToSave.id == 0) {
                repository.insert(qsoToSave)
            } else {
                repository.update(qsoToSave)
            }
        }"""
replacement = """        viewModelScope.launch {
            if (qsoToSave.id == 0) {
                var finalQso = qsoToSave
                if (finalQso.country.isBlank() && appSettings.value?.qrzUsername?.isNotBlank() == true) {
                    val response = repository.lookupCallsign(finalQso.callsign, appSettings.value!!.qrzUsername, appSettings.value!!.qrzPassword)
                    if (response != null) {
                        finalQso = finalQso.copy(
                            operatorName = finalQso.operatorName.ifBlank { response.name ?: "" },
                            country = finalQso.country.ifBlank { response.country ?: "" },
                            dxcc = finalQso.dxcc.ifBlank { response.dxcc ?: "" },
                            ituZone = finalQso.ituZone.ifBlank { response.itu ?: "" },
                            cqZone = finalQso.cqZone.ifBlank { response.cq ?: "" },
                            gridSquare = finalQso.gridSquare.ifBlank { response.grid ?: "" }
                        )
                    }
                }
                repository.insert(finalQso)
            } else {
                repository.update(qsoToSave)
            }
        }"""
content = content.replace(target, replacement)

with open("app/src/main/java/com/example/ui/QsoViewModel.kt", "w") as f:
    f.write(content)
