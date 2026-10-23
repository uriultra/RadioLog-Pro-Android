@Composable
fun RstInput(
    label: String,
    rstValue: String,
    onValueChange: (String) -> Unit,
    mode: String,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    val modeType = com.example.util.ModeUtils.getModeType(mode)

    if (modeType == com.example.util.ModeType.RS) {
        var r by remember(rstValue) { mutableStateOf(if (rstValue.isNotEmpty() && rstValue[0].isDigit()) rstValue.substring(0, 1).toIntOrNull() ?: 5 else 5) }
        var s by remember(rstValue) { mutableStateOf(if (rstValue.length >= 2 && rstValue[1].isDigit()) rstValue.substring(1, 2).toIntOrNull() ?: 9 else 9) }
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
                    onValueChange("$r$s$plusStr")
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
                    onValueChange("$r$s$plusStr")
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
                    onValueChange("$r$s$plusStr")
                },
                valueRange = 0f..50f,
                steps = 9,
                modifier = Modifier.height(24.dp)
            )
        }
    } else if (modeType == com.example.util.ModeType.RST) {
        val rstOptions = remember(mode) {
            val list = mutableListOf<String>()
            for (r in 1..5) {
                for (s in 1..9) {
                    for (t in 1..9) {
                        list.add("$r$s$t")
                    }
                }
            }
            for (i in 5..50 step 5) {
                list.add("599+$i")
            }
            list.add("599+50")
            list.distinct()
        }

        Column(modifier = modifier.padding(8.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(8.dp))
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            ) {
                val scrollState = rememberLazyListState()
                
                LaunchedEffect(rstValue) {
                    val index = rstOptions.indexOf(rstValue)
                    if (index >= 0) {
                        scrollState.scrollToItem(index)
                    }
                }

                LazyColumn(
                    state = scrollState,
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(rstOptions) { option ->
                        val isSelected = option == rstValue
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { onValueChange(option) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    } else {
        val rstOptions = remember(mode) {
            com.example.util.ModeUtils.getReportOptionsForMode(mode)
        }
        
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = modifier
        ) {
            OutlinedTextField(
                value = rstValue,
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                singleLine = true,
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth(),
                isError = isError
            )
            
            val density = LocalDensity.current
            val scrollState = rememberScrollState()
            LaunchedEffect(expanded) {
                if (expanded) {
                    val index = rstOptions.indexOf(rstValue)
                    if (index >= 0) {
                        withTimeoutOrNull(200) { snapshotFlow { scrollState.maxValue }.first { it > 0 } }
                        val itemHeightPx = with(density) { 48.dp.roundToPx() }
                        scrollState.scrollTo((index * itemHeightPx).coerceAtMost(scrollState.maxValue))
                    }
                }
            }
            
            ExposedDropdownMenu(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
                expanded = expanded,
                onDismissRequest = { expanded = false },
                scrollState = scrollState,
                modifier = Modifier.heightIn(max = (48 * 6).dp)
            ) {
                rstOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onValueChange(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
