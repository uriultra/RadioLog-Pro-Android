with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

target = """    if (modeType == com.example.util.ModeType.RST) {
        var r by remember(rstValue) { mutableStateOf(if (rstValue.isNotEmpty() && rstValue[0].isDigit()) rstValue.substring(0, 1).toIntOrNull() ?: 5 else 5) }
        var s by remember(rstValue) { mutableStateOf(if (rstValue.length >= 2 && rstValue[1].isDigit()) rstValue.substring(1, 2).toIntOrNull() ?: 9 else 9) }
        var t by remember(rstValue) { mutableStateOf(if (rstValue.length >= 3 && rstValue[2].isDigit()) rstValue.substring(2, 3).toIntOrNull() ?: 9 else 9) }
        var plus by remember(rstValue) { 
            mutableStateOf(if (rstValue.contains("+")) rstValue.substringAfter("+").toIntOrNull() ?: 0 else 0) 
        }

        Column(modifier = modifier.padding(4.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Readability: $r", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = r.toFloat(),
                onValueChange = { 
                    r = it.toInt()
                    val plusStr = if (plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..5f,
                steps = 3,
                modifier = Modifier.height(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Strength: $s", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = s.toFloat(),
                onValueChange = { 
                    s = it.toInt()
                    val plusStr = if (plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..9f,
                steps = 7,
                modifier = Modifier.height(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Tone: $t", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = t.toFloat(),
                onValueChange = { 
                    t = it.toInt()
                    val plusStr = if (plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..9f,
                steps = 7,
                modifier = Modifier.height(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Text(if (plus > 0) "Extra: +$plus dB" else "Extra: 0 dB", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = plus.toFloat(),
                onValueChange = { 
                    plus = it.toInt()
                    val plusStr = if (plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 0f..50f,
                steps = 9,
                modifier = Modifier.height(24.dp)
            )
        }

    }"""

replacement = """    if (modeType == com.example.util.ModeType.RST) {
        var r by remember(rstValue) { mutableStateOf(if (rstValue.isNotEmpty() && rstValue[0].isDigit()) rstValue.substring(0, 1).toIntOrNull() ?: 5 else 5) }
        var s by remember(rstValue) { mutableStateOf(if (rstValue.length >= 2 && rstValue[1].isDigit()) rstValue.substring(1, 2).toIntOrNull() ?: 9 else 9) }
        var t by remember(rstValue) { mutableStateOf(if (rstValue.length >= 3 && rstValue[2].isDigit()) rstValue.substring(2, 3).toIntOrNull() ?: 9 else 9) }
        var plus by remember(rstValue) { 
            mutableStateOf(if (rstValue.contains("+")) rstValue.substringAfter("+").toIntOrNull() ?: 0 else 0) 
        }

        Column(modifier = modifier.padding(4.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Readability: $r", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = r.toFloat(),
                onValueChange = { 
                    r = it.toInt()
                    val plusStr = if (r == 5 && s == 9 && plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..5f,
                steps = 3,
                modifier = Modifier.height(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Strength: $s", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = s.toFloat(),
                onValueChange = { 
                    s = it.toInt()
                    val plusStr = if (r == 5 && s == 9 && plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..9f,
                steps = 7,
                modifier = Modifier.height(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Text("Tone: $t", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = t.toFloat(),
                onValueChange = { 
                    t = it.toInt()
                    val plusStr = if (r == 5 && s == 9 && plus > 0) "+$plus" else ""
                    onValueChange("$r$s$t$plusStr")
                },
                valueRange = 1f..9f,
                steps = 7,
                modifier = Modifier.height(24.dp)
            )
            
            androidx.compose.animation.AnimatedVisibility(visible = (r == 5 && s == 9)) {
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(if (plus > 0) "Extra: +$plus dB" else "Extra: 0 dB", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = plus.toFloat(),
                        onValueChange = { 
                            plus = it.toInt()
                            val plusStr = if (plus > 0) "+$plus" else ""
                            onValueChange("$r$s$t$plusStr")
                        },
                        valueRange = 0f..50f,
                        steps = 9,
                        modifier = Modifier.height(24.dp)
                    )
                }
            }
        }

    }"""

if target in content:
    content = content.replace(target, replacement)
else:
    print("TARGET NOT FOUND")

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
