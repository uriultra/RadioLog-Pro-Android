with open("app/src/main/java/com/example/util/AdifHelper.kt", "r") as f:
    content = f.read()

target = """                    cqZone = map["CQZ"] ?: "",
                    myGridSquare = map["MY_GRIDSQUARE"] ?: "",
                    gridSquare = map["GRIDSQUARE"] ?: ""
                )"""

replacement = """                    cqZone = map["CQZ"] ?: "",
                    myGridSquare = com.example.util.LocationHelper.filterGridSquare(map["MY_GRIDSQUARE"] ?: ""),
                    gridSquare = com.example.util.LocationHelper.filterGridSquare(map["GRIDSQUARE"] ?: "")
                )"""

if target in content:
    content = content.replace(target, replacement)
    with open("app/src/main/java/com/example/util/AdifHelper.kt", "w") as f:
        f.write(content)
    print("PATCH APPLIED")
else:
    print("TARGET NOT FOUND")
