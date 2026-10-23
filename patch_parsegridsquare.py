with open("app/src/main/java/com/example/util/AdifHelper.kt", "r") as f:
    content = f.read()

target = """                val len = matcher.group(1)!!.toInt()
                return record.substring(matcher.end(), Math.min(matcher.end() + len, record.length)).trim().uppercase(Locale.US)"""

replacement = """                val len = matcher.group(1)!!.toInt()
                val parsed = record.substring(matcher.end(), Math.min(matcher.end() + len, record.length)).trim()
                return com.example.util.LocationHelper.filterGridSquare(parsed)"""

if target in content:
    content = content.replace(target, replacement)
    with open("app/src/main/java/com/example/util/AdifHelper.kt", "w") as f:
        f.write(content)
    print("PATCH APPLIED")
else:
    print("TARGET NOT FOUND")
