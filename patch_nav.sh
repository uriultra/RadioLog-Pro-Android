sed -i '136,149c\
                        NavigationRailItem(\
                            selected = pagerState.currentPage == 0,\
                            onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(0) else pagerState.scrollToPage(0) } },\
                            icon = { Icon(Icons.Default.List, contentDescription = "Recent") },\
                            label = { Text("Recent") },\
                            colors = railColors\
                        )\
                        NavigationRailItem(\
                            selected = pagerState.currentPage == 1,\
                            onClick = { scope.launch { if (isAnimated) pagerState.animateScrollToPage(1) else pagerState.scrollToPage(1) } },\
                            icon = { Icon(Icons.Default.Add, contentDescription = "Add") },\
                            label = { Text("Add") },\
                            colors = railColors\
                        )' app/src/main/java/com/example/ui/screens/QsoListScreen.kt
