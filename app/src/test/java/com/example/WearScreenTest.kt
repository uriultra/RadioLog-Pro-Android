package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.data.QsoRepository
import com.example.ui.QsoViewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.wear.WearRadioLogApp
import com.example.ui.wear.WearScreenShapeOverride
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class WearScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    @Config(qualifiers = "w210dp-h210dp-round-watch")
    fun testWearAppOnCircularScreenRendersAndNavigates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())

            runBlocking {
                val profileId = repo.insertLogProfile(
                    LogProfile(logName = "Field Log", callsign = "4X4HQ", gridSquare = "KM72jb")
                ).toInt()
                repo.insertSettings(
                    AppSettings(currentLogProfileId = profileId, hasAcceptedPrivacyPolicy = true)
                )
                repo.insert(
                    Qso(
                        id = 1,
                        logProfileId = profileId,
                        callsign = "W1AW",
                        band = "20m",
                        mode = "SSB",
                        frequency = "14200",
                        rstSent = "59",
                        rstReceived = "59",
                        country = "United States"
                    )
                )
            }

            val prefs = context.getSharedPreferences("wear_test_round", Context.MODE_PRIVATE)
            val viewModel = QsoViewModel(repo, prefs, wasSetupCompleted = true)
            val shapeState = mutableStateOf(WearScreenShapeOverride.ROUND)

            composeTestRule.setContent {
                MyApplicationTheme(darkTheme = true) {
                    WearRadioLogApp(
                        viewModel = viewModel,
                        shapeOverrideState = shapeState
                    )
                }
            }

            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Log New QSO").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText("QSO Log").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText("DX Cluster").performScrollTo().assertIsDisplayed()

            // Navigate to New QSO logger on Circular screen
            composeTestRule.onNodeWithText("Log New QSO").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("New QSO").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    @Config(qualifiers = "w200dp-h200dp-notround-watch")
    fun testWearAppOnSquareScreenRendersAndNavigates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())

            runBlocking {
                val profileId = repo.insertLogProfile(
                    LogProfile(logName = "Square Log", callsign = "W1AW", gridSquare = "FN31pr")
                ).toInt()
                repo.insertSettings(
                    AppSettings(currentLogProfileId = profileId, hasAcceptedPrivacyPolicy = true)
                )
            }

            val prefs = context.getSharedPreferences("wear_test_square", Context.MODE_PRIVATE)
            val viewModel = QsoViewModel(repo, prefs, wasSetupCompleted = true)
            val shapeState = mutableStateOf(WearScreenShapeOverride.SQUARE)

            composeTestRule.setContent {
                MyApplicationTheme(darkTheme = true) {
                    WearRadioLogApp(
                        viewModel = viewModel,
                        shapeOverrideState = shapeState
                    )
                }
            }

            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("RadioLog Pro").assertIsDisplayed()
            composeTestRule.onNodeWithText("Log New QSO").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText("Settings").performScrollTo().assertIsDisplayed()

            // Navigate to Settings on Square screen
            composeTestRule.onNodeWithText("Settings").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Save").performScrollTo().assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
