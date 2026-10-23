import re

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "r") as f:
    content = f.read()

# Fix the onClick for QsoItemCard
bad_click = """                                                            viewModel.selectQso(qso)
                                                            isSplitScreen = true
                                                            showPremiumDialogForFeature = null
                                                            scope.launch { if (isAnimated) rightPagerState.animateScrollToPage(1) else rightPagerState.scrollToPage(1) }"""

good_click = """                                                            viewModel.setCurrentQso(qso)
                                                            showPremiumDialogForFeature = null
                                                            val isAnim = settings?.animationsEnabled != false
                                                            scope.launch { if (isAnim) pagerState.animateScrollToPage(1) else pagerState.scrollToPage(1) }"""
                                                            
content = content.replace(bad_click, good_click)

with open("app/src/main/java/com/example/ui/screens/QsoListScreen.kt", "w") as f:
    f.write(content)

