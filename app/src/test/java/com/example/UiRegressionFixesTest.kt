package com.example

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.effectiveLiquidGlassEnabled
import com.example.ui.DxClusterViewModel
import com.example.ui.components.CountryPickerDialog
import com.example.ui.components.ios.IosBackButton
import com.example.ui.components.ios.IosCardPopupPickerCell
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosModalSheet
import com.example.ui.components.ios.IosOverlayHost
import com.example.ui.components.ios.IosUtcDatePickerSheet
import com.example.ui.components.ios.IosUtcTimePickerSheet
import com.example.ui.components.liquid.LiquidGlassBottomDock
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Calendar
import java.util.TimeZone
import com.example.ui.components.liquid.LiquidGlassSwitch
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NetworkMonitor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class UiRegressionFixesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun countryPickerDialog_hidesClearButton_iosAndAndroid() {
        val useIos = mutableStateOf(true)
        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = useIos.value, animationsEnabled = false) {
                IosOverlayHost {
                    CountryPickerDialog(
                        selectedCountry = "United States",
                        onSelect = {},
                        onClear = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Cancel").assertExists()
        composeTestRule.onNodeWithText("Clear").assertDoesNotExist()

        useIos.value = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Cancel").assertExists()
        composeTestRule.onNodeWithText("Clear").assertDoesNotExist()
    }

    @Test
    fun liquidGlassSwitch_togglesAcrossEntireBounds_withoutParentRowDoubleToggle() {
        var checked = false
        var switchCallbacks = 0
        var parentClicks = 0

        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = true, animationsEnabled = false) {
                var state by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            parentClicks++
                            state = !state
                            checked = state
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Save Current Session", modifier = Modifier.weight(1f))
                    LiquidGlassSwitch(
                        checked = state,
                        onCheckedChange = { next ->
                            switchCallbacks++
                            state = next
                            checked = next
                        },
                        modifier = Modifier.testTag("lg_switch")
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val node = composeTestRule.onNodeWithTag("lg_switch")

        // Left edge tap
        node.performTouchInput { click(Offset(width * 0.1f, height * 0.5f)) }
        composeTestRule.waitForIdle()
        assertTrue("Left edge tap should toggle switch ON", checked)
        assertEquals(1, switchCallbacks)
        assertEquals(0, parentClicks)

        // Center tap
        node.performTouchInput { click(Offset(width * 0.5f, height * 0.5f)) }
        composeTestRule.waitForIdle()
        assertTrue("Center tap should toggle switch OFF", !checked)
        assertEquals(2, switchCallbacks)
        assertEquals(0, parentClicks)

        // Right edge tap
        node.performTouchInput { click(Offset(width * 0.9f, height * 0.5f)) }
        composeTestRule.waitForIdle()
        assertTrue("Right edge tap should toggle switch ON", checked)
        assertEquals(3, switchCallbacks)
        assertEquals(0, parentClicks)

        // Top edge tap (inside expanded 44dp touch target)
        node.performTouchInput { click(Offset(width * 0.5f, height * 0.08f)) }
        composeTestRule.waitForIdle()
        assertTrue("Top edge tap should toggle switch OFF", !checked)
        assertEquals(4, switchCallbacks)
        assertEquals(0, parentClicks)

        // Bottom edge tap (inside expanded 44dp touch target)
        node.performTouchInput { click(Offset(width * 0.5f, height * 0.92f)) }
        composeTestRule.waitForIdle()
        assertTrue("Bottom edge tap should toggle switch ON", checked)
        assertEquals(5, switchCallbacks)
        assertEquals(0, parentClicks)

        // Manual horizontal drag OFF then ON
        node.performTouchInput { swipeLeft(startX = width * 0.85f, endX = width * 0.1f) }
        composeTestRule.waitForIdle()
        assertTrue("Swipe left should drag switch OFF", !checked)
        assertEquals(6, switchCallbacks)
        assertEquals(0, parentClicks)

        node.performTouchInput { swipeRight(startX = width * 0.15f, endX = width * 0.9f) }
        composeTestRule.waitForIdle()
        assertTrue("Swipe right should drag switch ON", checked)
        assertEquals(7, switchCallbacks)
        assertEquals(0, parentClicks)
    }

    @Test
    fun liquidGlassSwitch_manualDragAndRelease_withAnimationsEnabled_neverGetsStuck() {
        var checked = true
        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = true, animationsEnabled = true) {
                var state by remember { mutableStateOf(true) }
                LiquidGlassSwitch(
                    checked = state,
                    onCheckedChange = { next ->
                        state = next
                        checked = next
                    },
                    modifier = Modifier.testTag("lg_switch_anim")
                )
            }
        }
        composeTestRule.waitForIdle()

        val node = composeTestRule.onNodeWithTag("lg_switch_anim")
        // Drag slowly from ON toward OFF across midpoint and release
        node.performTouchInput {
            down(Offset(width * 0.8f, height * 0.5f))
            moveBy(Offset(-width * 0.15f, 0f), delayMillis = 32)
            moveBy(Offset(-width * 0.25f, 0f), delayMillis = 32)
            moveBy(Offset(-width * 0.25f, 0f), delayMillis = 32)
            up()
        }
        composeTestRule.mainClock.advanceTimeBy(1200)
        composeTestRule.waitForIdle()
        assertTrue("Manual drag across midpoint should settle OFF", !checked)

        // Drag partially (< 50%) and release -> must snap cleanly back to OFF and remain interactive
        node.performTouchInput {
            down(Offset(width * 0.2f, height * 0.5f))
            moveBy(Offset(width * 0.12f, 0f), delayMillis = 32)
            up()
        }
        composeTestRule.mainClock.advanceTimeBy(1200)
        composeTestRule.waitForIdle()
        assertTrue("Partial drag under midpoint should revert OFF cleanly", !checked)

        // Tap immediately afterward to verify switch is never stuck
        node.performTouchInput { click(Offset(width * 0.5f, height * 0.5f)) }
        composeTestRule.mainClock.advanceTimeBy(1200)
        composeTestRule.waitForIdle()
        assertTrue("Switch should toggle ON cleanly after manual drags", checked)
    }

    @Test
    fun liquidGlassSwitchAndSlider_updateLiveDuringRapid120HzDrag_beforeRelease() {
        var sliderVal = 0f
        val sliderMidValues = mutableListOf<Float>()
        var switchVal = false

        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = true, animationsEnabled = true) {
                androidx.compose.foundation.layout.Column {
                    var sw by remember { mutableStateOf(false) }
                    LiquidGlassSwitch(
                        checked = sw,
                        onCheckedChange = {
                            sw = it
                            switchVal = it
                        },
                        modifier = Modifier.testTag("lg_switch_120hz")
                    )
                    var sl by remember { mutableStateOf(0f) }
                    com.example.ui.components.liquid.LiquidGlassSlider(
                        value = sl,
                        onValueChange = {
                            sl = it
                            sliderVal = it
                        },
                        valueRange = 0f..60f,
                        steps = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lg_slider_120hz")
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Drag switch in 8ms (120Hz) increments across midpoint and verify it completes cleanly
        val swNode = composeTestRule.onNodeWithTag("lg_switch_120hz")
        swNode.performTouchInput {
            down(Offset(width * 0.15f, height * 0.5f))
            repeat(12) {
                moveBy(Offset(width * 0.06f, 0f), delayMillis = 8)
            }
            up()
        }
        composeTestRule.mainClock.advanceTimeBy(800)
        composeTestRule.waitForIdle()
        assertTrue("120Hz drag across switch should toggle ON", switchVal)

        // Drag slider in 8ms (120Hz) increments and record live values BEFORE finger up()
        val slNode = composeTestRule.onNodeWithTag("lg_slider_120hz")
        var swDragWidth = 0
        slNode.performTouchInput {
            swDragWidth = width
            down(Offset(width * 0.05f, height * 0.5f))
        }
        repeat(12) {
            slNode.performTouchInput {
                moveBy(Offset(width * 0.05f, 0f), delayMillis = 8)
            }
            composeTestRule.mainClock.advanceTimeByFrame()
            sliderMidValues.add(sliderVal)
        }
        assertTrue("Slider (w=$swDragWidth, beforeUp=$sliderVal) must emit live updates BEFORE finger release, got $sliderMidValues", sliderMidValues.any { it >= 20f })
        slNode.performTouchInput { up() }
        composeTestRule.mainClock.advanceTimeBy(800)
        composeTestRule.waitForIdle()
        assertTrue("Slider should finish at stepped value >= 30f, got $sliderVal", sliderVal >= 30f)
    }

    @Test
    fun iosUtcTimePickerSheet_displaysFullUtcTitle() {
        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = true, animationsEnabled = false) {
                IosOverlayHost {
                    IosUtcTimePickerSheet(
                        title = "Start Time (UTC)",
                        initialMillis = 0L,
                        onDismiss = {},
                        onSelect = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Start Time (UTC)").assertExists()
    }

    @Test
    fun iosUtcDatePickerSheet_preservesSelectedDate_whenInitialMillisTicks() {
        val baseCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 15, 12, 0, 0)
        }
        val tickingMillis = mutableStateOf(baseCal.timeInMillis)
        var pickedMillis = -1L

        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = true, animationsEnabled = false) {
                IosOverlayHost {
                    IosUtcDatePickerSheet(
                        title = "Start Date (UTC)",
                        initialMillis = tickingMillis.value,
                        onDismiss = {},
                        onSelect = { pickedMillis = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // User picks day 5
        composeTestRule.onNodeWithText("5").performClick()
        composeTestRule.waitForIdle()

        // Simulate live UTC clock ticking forward by 2 seconds
        tickingMillis.value = baseCal.timeInMillis + 2_000L
        composeTestRule.waitForIdle()

        // Confirm OK and verify day 5 was NOT reset to day 15
        composeTestRule.onNodeWithText("OK").performClick()
        composeTestRule.waitForIdle()

        val resultCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = pickedMillis
        }
        assertEquals(2026, resultCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, resultCal.get(Calendar.MONTH))
        assertEquals(5, resultCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun liquidGlassBottomDock_supportsManualDragAndTapAcrossTabs() {
        var selectedTab by mutableIntStateOf(1)
        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = true, animationsEnabled = false) {
                val backdrop = rememberLayerBackdrop()
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    LiquidGlassBottomDock(
                        selectedTabIndex = selectedTab,
                        onTabSelected = { selectedTab = it },
                        tabsCount = 3,
                        backdrop = backdrop,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .testTag("lg_dock")
                    ) {
                        Text("Recent", modifier = Modifier.weight(1f))
                        Text("Add QSO", modifier = Modifier.weight(1f))
                        Text("Cluster", modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val dock = composeTestRule.onNodeWithTag("lg_dock")

        // Manual drag from middle tab (Add QSO) to right tab (Cluster)
        dock.performTouchInput { swipeRight(startX = width * 0.50f, endX = width * 0.88f) }
        composeTestRule.waitForIdle()
        assertEquals("Dragging right on dock should switch to Cluster (tab 2)", 2, selectedTab)

        // Manual drag from right tab (Cluster) all the way to left tab (Recent)
        dock.performTouchInput { swipeLeft(startX = width * 0.85f, endX = width * 0.12f) }
        composeTestRule.waitForIdle()
        assertEquals("Dragging left on dock should switch to Recent (tab 0)", 0, selectedTab)

        // Tap center tab (Add QSO)
        dock.performTouchInput { click(Offset(width * 0.50f, height * 0.50f)) }
        composeTestRule.waitForIdle()
        assertEquals("Tapping center on dock should switch to Add QSO (tab 1)", 1, selectedTab)
    }

    @Test
    fun iosBackButton_rendersInIosAndAndroidModes() {
        val useIos = mutableStateOf(true)
        var clicks = 0
        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = useIos.value, animationsEnabled = false) {
                IosBackButton(onClick = { clicks++ }, modifier = Modifier.testTag("back_btn"))
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("back_btn").performClick()
        assertEquals(1, clicks)

        useIos.value = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("back_btn").performClick()
        assertEquals(2, clicks)
    }

    @Test
    fun iosModalSheet_doesNotResize_whenPopupMenuOpensInside() {
        val options = (1..25).map { "Option $it" }
        var sheetHeightPx by mutableIntStateOf(0)

        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = true, animationsEnabled = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    IosOverlayHost {
                        IosModalSheet(
                            onDismissRequest = {},
                            title = "Filter DX Cluster",
                            leadingActionLabel = "Cancel",
                            trailingActionLabel = "Apply",
                            onTrailingAction = {}
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { sheetHeightPx = it.height }
                                    .padding(16.dp)
                            ) {
                                IosFormCard {
                                    IosCardPopupPickerCell(
                                        title = "Mode",
                                        displayValue = "Option 1",
                                        options = options,
                                        selectedId = "Option 1",
                                        onSelect = {},
                                        showUpDownChevron = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        val heightBefore = sheetHeightPx
        assertTrue("Sheet content height should be measured", heightBefore > 0)

        composeTestRule.onNodeWithText("Mode").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Option 2").assertExists()
        assertEquals("Opening popup menu must not resize the sheet", heightBefore, sheetHeightPx)
    }

    @Test
    fun dxClusterViewModel_backgroundDoesNotError_andResumeClearsErrorImmediately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prevLaunchFlag = DxClusterViewModel.isAppLaunchConnection
        val vm = DxClusterViewModel(autoStart = false)
        try {
            DxClusterViewModel.isAppLaunchConnection = false
            NetworkMonitor.setOnlineForTesting(false)

            vm.onAppBackgrounded()
            assertNull("Backgrounding must not set an error", vm.error.value)

            vm.refreshSpots()
            assertNotNull("Offline refresh should set connection error", vm.error.value)

            vm.onAppResumed(context)
            assertNull("Resuming must immediately clear stale connection error", vm.error.value)
            assertEquals("Connecting to Telnet cluster...", vm.connectionStatus.value)
        } finally {
            vm.stopTelnetSession()
            NetworkMonitor.setOnlineForTesting(null)
            DxClusterViewModel.isAppLaunchConnection = prevLaunchFlag
        }
    }

    @Test
    fun appDesignSelector_defaultsToAndroid_andSwitchesBetweenAndroidAndIos() {
        val defaultSettings = com.example.data.AppSettings()
        assertFalse("Default app design must be Android (liquidGlassEnabled = false)", defaultSettings.liquidGlassEnabled)
        assertFalse("Effective default design must be Android", defaultSettings.effectiveLiquidGlassEnabled)

        var selectedIos by mutableStateOf(false)
        composeTestRule.setContent {
            MyApplicationTheme(liquidGlassEnabled = selectedIos, animationsEnabled = false) {
                com.example.ui.screens.AppDesignSelector(
                    isIosDesignSelected = selectedIos,
                    animationsEnabled = false,
                    onDesignSelected = { selectedIos = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Android").assertExists()
        composeTestRule.onNodeWithText("iOS").assertExists()

        // Tap iOS to switch from Android design -> iOS design
        composeTestRule.onNodeWithText("iOS").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Selecting iOS must enable iOS design", selectedIos)

        // Tap Android to switch back from iOS design -> Android design
        composeTestRule.onNodeWithText("Android").performClick()
        composeTestRule.waitForIdle()
        assertFalse("Selecting Android must switch back to Android design", selectedIos)
    }

    @Test
    fun themeAndDesignPickers_applyManualDragOnlyOnRelease_andSingleTapMovesMark() {
        var mode by mutableIntStateOf(1) // Light
        val modeChanges = mutableListOf<Int>()
        var iosDesign by mutableStateOf(true)
        val designChanges = mutableListOf<Boolean>()

        composeTestRule.setContent {
            val isDark = mode == 2
            MyApplicationTheme(darkTheme = isDark, liquidGlassEnabled = iosDesign, animationsEnabled = true) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Box(modifier = Modifier.fillMaxWidth().testTag("theme_picker")) {
                        com.example.ui.screens.ThemeModeSelector(
                            selectedMode = mode,
                            animationsEnabled = true,
                            onModeSelected = {
                                mode = it
                                modeChanges.add(it)
                            }
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().testTag("design_picker")) {
                        com.example.ui.screens.AppDesignSelector(
                            isIosDesignSelected = iosDesign,
                            animationsEnabled = true,
                            onDesignSelected = {
                                iosDesign = it
                                designChanges.add(it)
                            }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Single tap on Dark must update themeMode immediately AND move the mark cleanly in one tap
        composeTestRule.onNodeWithText("Dark").performClick()
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()
        assertEquals("Single tap on Dark must select Dark (2)", 2, mode)
        assertEquals(listOf(2), modeChanges)

        // 2. Manual drag on ThemeModeSelector (iOS design): must NOT fire during drag, ONLY on pointer release
        modeChanges.clear()
        composeTestRule.onNodeWithTag("theme_picker").performTouchInput {
            down(Offset(width * 0.85f, height * 0.5f))
            moveTo(Offset(width * 0.50f, height * 0.5f))
            moveTo(Offset(width * 0.15f, height * 0.5f))
        }
        composeTestRule.waitForIdle()
        assertTrue("Dragging ThemeModeSelector must not change theme before pointer release", modeChanges.isEmpty())
        assertEquals("Theme must remain Dark while finger is still down", 2, mode)

        composeTestRule.onNodeWithTag("theme_picker").performTouchInput { up() }
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()
        assertEquals("Releasing ThemeModeSelector on System must commit System (0)", 0, mode)
        assertEquals(listOf(0), modeChanges)

        // 3. Manual drag on AppDesignSelector (iOS -> Android): must NOT fire during drag, ONLY on release
        designChanges.clear()
        composeTestRule.onNodeWithTag("design_picker").performTouchInput {
            down(Offset(width * 0.75f, height * 0.5f))
            moveTo(Offset(width * 0.20f, height * 0.5f))
        }
        composeTestRule.waitForIdle()
        assertTrue("Dragging AppDesignSelector must not change design before pointer release", designChanges.isEmpty())
        assertTrue("Design must remain iOS while finger is still down", iosDesign)

        composeTestRule.onNodeWithTag("design_picker").performTouchInput { up() }
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()
        assertFalse("Releasing AppDesignSelector on Android must commit Android design", iosDesign)
        assertEquals(listOf(false), designChanges)

        // 4. Manual drag on ThemeModeSelector in Android design: also must NOT fire until release
        modeChanges.clear()
        composeTestRule.onNodeWithTag("theme_picker").performTouchInput {
            down(Offset(width * 0.15f, height * 0.5f))
            moveTo(Offset(width * 0.50f, height * 0.5f))
            moveTo(Offset(width * 0.85f, height * 0.5f))
        }
        composeTestRule.waitForIdle()
        assertTrue("Dragging Android ThemeModeSelector must not change theme before release", modeChanges.isEmpty())

        composeTestRule.onNodeWithTag("theme_picker").performTouchInput { up() }
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()
        assertEquals("Releasing Android ThemeModeSelector on Dark must commit Dark (2)", 2, mode)
        assertEquals(listOf(2), modeChanges)
    }
}
