import re

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "r") as f:
    lines = f.readlines()

out = []
in_pager = False
in_dock = False

for line in lines:
    if "HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->" in line:
        in_pager = True
        out.append(line)
        out.append("""                                if (page == 1) {
                                    EmbeddedQsoEditScreen(
                                        viewModel = viewModel,
                                        forceShowMore = false,
                                        onSave = { 
                                            viewModel.resetCurrentQso()
                                        }
                                    )
                                } else if (page == 2) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            placeholder = { Text("Search QSOs...") },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                                            singleLine = true,
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        )
                                        if (filteredQsos.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .weight(1f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("No QSOs logged yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        } else {
                                            LazyColumn(
                                                state = listState,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .weight(1f),
                                                contentPadding = PaddingValues(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                items(filteredQsos, key = { it.id }) { qso ->
                                                    QsoItemCard(
                                                        qso = qso,
                                                        onClick = {
                                                            viewModel.selectQso(qso)
                                                            isSplitScreen = true
                                                            showPremiumDialogForFeature = null
                                                            scope.launch { if (isAnimated) rightPagerState.animateScrollToPage(1) else rightPagerState.scrollToPage(1) }
                                                        }
                                                    )
                                                }
                                                item { Spacer(modifier = Modifier.height(80.dp)) }
                                            }
                                        }
                                    }
                                } else if (page == 0) {
                                    if (settings?.isPremium == true) {
                                        EmbeddedDxClusterScreen(
                                            viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
                                            onSpotClick = { spot ->
                                                spotToLog = spot
                                            }
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                                                Text("DX Cluster is a Pro feature.", style = MaterialTheme.typography.titleLarge)
                                                Button(onClick = { showPremiumDialogForFeature = "DX Cluster" }) { Text("Upgrade to Pro") }
                                            }
                                        }
                                    }
                                }
""")
        continue
        
    if in_pager:
        if "} // Row end" in line:
            in_pager = False
            out.append(line)
        continue
        
    if "Box(modifier = Modifier.padding(6.dp)) {" in line and "isTablet" not in line: # Found dock inner box
        in_dock = True
        out.append("""                        NavigationBar(
                            modifier = Modifier.height(72.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(32.dp)),
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp
                        ) {
                            val isAnimated = settings?.animationsEnabled != false
                            NavigationBarItem(
                                selected = pagerState.currentPage == 0,
                                onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(0) else pagerState.scrollToPage(0) } },
                                icon = { Icon(Icons.Default.Language, contentDescription = "Cluster") },
                                label = { Text("Cluster") },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha=0.3f))
                            )
                            NavigationBarItem(
                                selected = pagerState.currentPage == 1,
                                onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(1) else pagerState.scrollToPage(1) } },
                                icon = { Icon(Icons.Default.Add, contentDescription = "Add") },
                                label = { Text("Add QSO") },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha=0.3f))
                            )
                            NavigationBarItem(
                                selected = pagerState.currentPage == 2,
                                onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(2) else pagerState.scrollToPage(2) } },
                                icon = { Icon(Icons.Default.List, contentDescription = "Recent") },
                                label = { Text("Recent") },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha=0.3f))
                            )
                        }
""")
        continue
        
    if in_dock:
        if "}" in line and "    } // BoxWithConstraints end" not in line and "}" == line.strip():
            # count braces to skip old dock content...
            # Actually, I know the dock ends before the overlay. Let's just track until "if (showPremiumDialogForFeature != null) {"
            pass
        if "if (showPremiumDialogForFeature != null) {" in line:
            in_dock = False
            out.append("                    }\n                }\n            }\n        }\n\n        // Overlays over the whole scaffold content but inside Scaffold\n        " + line)
        continue
        
    out.append(line)

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "w") as f:
    f.write("".join(out))
