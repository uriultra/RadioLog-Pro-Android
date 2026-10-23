import sys

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'r') as f:
    content = f.read()

old_code_1 = """                                            onSpotClick = { spot ->
                                                viewModel.updateCurrentQso(
                                                    callsign = spot.dxCall,
                                                    frequency = spot.frequency.toString(),
                                                    band = getBandFromFreq(spot.frequency.toString()),
                                                    comment = spot.info ?: "", country = spot.dxCountry ?: ""
                                                )
                                                
                                            }"""

new_code_1 = """                                            onSpotClick = { spot ->
                                                spotToLog = spot
                                            }"""

old_code_2 = """                                            onSpotClick = { spot ->
                                                viewModel.updateCurrentQso(
                                                    callsign = spot.dxCall,
                                                    frequency = spot.frequency.toString(),
                                                    band = getBandFromFreq(spot.frequency.toString()),
                                                    comment = spot.info ?: "", country = spot.dxCountry ?: ""
                                                )
                                                scope.launch {
                                                    if (settings?.animationsEnabled != false) pagerState.animateScrollToPage(0) else pagerState.scrollToPage(0)
                                                }
                                            }"""

new_code_2 = """                                            onSpotClick = { spot ->
                                                spotToLog = spot
                                            }"""

content = content.replace(old_code_1, new_code_1).replace(old_code_2, new_code_2)

with open('app/src/main/java/com/example/ui/screens/QsoListScreen.kt', 'w') as f:
    f.write(content)
print("Patched onSpotClick successfully")
