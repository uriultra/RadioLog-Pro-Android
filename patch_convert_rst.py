with open("app/src/main/java/com/example/util/ModeUtils.kt", "r") as f:
    content = f.read()

target = """    fun convertRstForMode(rst: String, newMode: String, oldMode: String): String {
        val newType = getModeType(newMode)
        val oldType = getModeType(oldMode)
        if (newType == oldType) return rst

        return when (newType) {
            ModeType.DB -> "-15"
            ModeType.RST -> {
                if (oldType == ModeType.DB) "599"
                else {
                    if (rst.length >= 2) rst.substring(0, 2) + "9" + rst.substring(2) else "599"
                }
            }
            ModeType.RS -> {
                if (oldType == ModeType.DB) "59"
                else {
                    if (rst.length >= 3) rst.substring(0, 2) + rst.substring(3) else "59"
                }
            }
        }
    }"""

replacement = """    fun convertRstForMode(rst: String, newMode: String, oldMode: String): String {
        val newType = getModeType(newMode)
        val oldType = getModeType(oldMode)
        if (newType == oldType) return rst

        if (newType == ModeType.DB) return "-15"
        
        val parts = rst.split("+")
        val base = parts[0]
        val plusStr = if (parts.size > 1) "+" + parts[1] else ""
        
        return when (newType) {
            ModeType.RST -> {
                val newBase = if (base.length >= 3) base.substring(0, 3)
                              else if (base.length == 2) base + "9"
                              else "599"
                newBase + plusStr
            }
            ModeType.RS -> {
                val newBase = if (base.length >= 2) base.substring(0, 2) else "59"
                newBase + plusStr
            }
            else -> "-15"
        }
    }"""

if target in content:
    content = content.replace(target, replacement)
    with open("app/src/main/java/com/example/util/ModeUtils.kt", "w") as f:
        f.write(content)
    print("PATCH APPLIED")
else:
    print("TARGET NOT FOUND")
