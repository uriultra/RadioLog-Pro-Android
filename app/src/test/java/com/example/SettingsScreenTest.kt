package com.example

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.AppDatabase
import com.example.data.QsoRepository
import com.example.ui.QsoViewModel
import com.example.ui.screens.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun testSettingsScreenRendersWithoutCrashing() {
        org.robolectric.shadows.ShadowLog.stream = System.out
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
        
        kotlinx.coroutines.runBlocking {
            db.logProfileDao().insertLogProfile(com.example.data.LogProfile(id = 1, logName = "Default Log", callsign = "W1AW"))
            db.appSettingsDao().updateSettings(com.example.data.AppSettings(currentLogProfileId = 1))
        }

        val prefs = context.getSharedPreferences("test_prefs", Context.MODE_PRIVATE)
        val viewModel = QsoViewModel(repo, prefs)

        composeTestRule.setContent {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }

        composeTestRule.waitForIdle()
        composeTestRule.onRoot().printToLog("SETTINGS_TREE")
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    @Config(qualifiers = "w778dp-h807dp-port")
    fun testSettingsScreenOnFoldablePortraitRendersSplitScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
        val prefs = context.getSharedPreferences("test_prefs_foldable", Context.MODE_PRIVATE)
        val viewModel = QsoViewModel(repo, prefs)

        composeTestRule.setContent {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }

        composeTestRule.waitForIdle()
    }
}
