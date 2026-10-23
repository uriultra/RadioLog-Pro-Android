@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun RstInput(
    label: String,
    rstValue: String,
    onValueChange: (String) -> Unit,
    mode: String,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    val rstOptions = remember(mode) {
        com.example.util.ModeUtils.getReportOptionsForMode(mode)
    }
    
    val isSplit = rstOptions.any { it.contains("+") } && !rstOptions.any { it.startsWith("-") }
    
    if (isSplit) {
        val defaultBase = if (rstOptions.any { it.startsWith("599") }) "599" else "59"
        val parts = rstValue.split("+")
        val basePart = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: defaultBase
        val plusPart = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "0"
        
        val baseOptions = rstOptions.map { it.substringBefore("+") }.distinct()
        val plusOptions = listOf("0") + rstOptions.filter { it.contains("+") }.map { it.substringAfter("+") }.distinct()
        
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            var baseExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = baseExpanded,
                onExpandedChange = { baseExpanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = basePart,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(label) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = baseExpanded) },
                    singleLine = true,
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    isError = isError
                )
                ExposedDropdownMenu(
                    expanded = baseExpanded,
                    onDismissRequest = { baseExpanded = false }
                ) {
                    baseOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                val newPlus = if (plusPart == "0") "" else "+$plusPart"
                                onValueChange(option + newPlus)
                                baseExpanded = false
                            }
                        )
                    }
                }
            }
            
            var plusExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = plusExpanded,
                onExpandedChange = { plusExpanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = if (plusPart == "0") "0" else "+$plusPart",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("+XX") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = plusExpanded) },
                    singleLine = true,
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                val density = LocalDensity.current
                val scrollState = rememberScrollState()
                LaunchedEffect(plusExpanded) {
                    if (plusExpanded) {
                        val index = plusOptions.indexOf(plusPart)
                        if (index >= 0) {
                            withTimeoutOrNull(200) { snapshotFlow { scrollState.maxValue }.first { it > 0 } }
                            val itemHeightPx = with(density) { 48.dp.roundToPx() }
                            scrollState.scrollTo((index * itemHeightPx).coerceAtMost(scrollState.maxValue))
                        }
                    }
                }
                ExposedDropdownMenu(
                    expanded = plusExpanded,
                    onDismissRequest = { plusExpanded = false },
                    scrollState = scrollState,
                    modifier = Modifier.heightIn(max = (48 * 6).dp)
                ) {
                    plusOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(if (option == "0") "0" else "+$option") },
                            onClick = {
                                val newPlus = if (option == "0") "" else "+$option"
                                onValueChange(basePart + newPlus)
                                plusExpanded = false
                            }
                        )
                    }
                }
            }
        }
    } else {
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
                modifier = Modifier.menuAnchor().fillMaxWidth(),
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
            
            ExposedDropdownMenu(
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
