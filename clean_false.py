with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "r") as f:
    content = f.read()

target = """    } else if (false) {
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
        }"""

replacement = """"""

content = content.replace(target, replacement)

with open("app/src/main/java/com/example/ui/screens/QsoEditScreen.kt", "w") as f:
    f.write(content)
