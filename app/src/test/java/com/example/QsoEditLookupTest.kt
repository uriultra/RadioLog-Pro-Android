package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.data.QsoRepository
import com.example.ui.QsoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QsoEditLookupTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        com.example.util.NetworkMonitor.setOnlineForTesting(false)
    }

    @After
    fun tearDown() {
        com.example.util.NetworkMonitor.setOnlineForTesting(true)
        Dispatchers.resetMain()
    }

    private fun createViewModel(): Pair<QsoViewModel, AppDatabase> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
        runBlocking {
            db.logProfileDao().insertLogProfile(LogProfile(id = 1, logName = "Default Log", callsign = "4X4HQ"))
            db.appSettingsDao().updateSettings(AppSettings(currentLogProfileId = 1))
        }
        val prefs = context.getSharedPreferences("test_qso_lookup_prefs", Context.MODE_PRIVATE)
        val viewModel = QsoViewModel(repo, prefs)
        testDispatcher.scheduler.runCurrent()
        return Pair(viewModel, db)
    }

    @Test
    fun testEditQsoOnLoadDoesNotDeleteOrChangeManualNameAndGrid() = runBlocking {
        val (viewModel, _) = createViewModel()

        val existingQso = Qso(
            id = 42,
            callsign = "4X4HQ",
            operatorName = "Uri Boiman",
            gridSquare = "KM72KD",
            frequency = "14200",
            band = "20m",
            mode = "USB"
        )

        viewModel.setCurrentQso(existingQso)
        assertFalse(viewModel.isCallsignChangedByUser)
        assertTrue(viewModel.isNameManuallyEntered)
        assertTrue(viewModel.isGridManuallyEntered)

        // Simulate lookup when edit page loads without callsign change
        viewModel.lookupCallsign("4X4HQ")
        testDispatcher.scheduler.advanceTimeBy(500)
        testDispatcher.scheduler.runCurrent()

        // Name and grid square must remain completely unchanged!
        val current = viewModel.currentQso.value
        assertEquals("Uri Boiman", current.operatorName)
        assertEquals("KM72KD", current.gridSquare)
    }

    @Test
    fun testManualNameIsNotOverwrittenWhenUserChangesCallsign() = runBlocking {
        val (viewModel, _) = createViewModel()

        val existingQso = Qso(
            id = 42,
            callsign = "4X4HQ",
            operatorName = "Uri",
            gridSquare = "KM72",
            frequency = "14200",
            band = "20m",
            mode = "USB"
        )
        viewModel.setCurrentQso(existingQso)

        // User changes callsign
        viewModel.onCallsignInputChanged("W1AW")
        assertTrue(viewModel.isCallsignChangedByUser)

        // User enters a custom name manually for this new callsign
        viewModel.setOperatorNameManually("Custom Name")
        assertTrue(viewModel.isNameManuallyEntered)
        assertFalse(viewModel.isGridManuallyEntered)

        // Lookup finishes
        viewModel.lookupCallsign("W1AW")
        testDispatcher.scheduler.advanceTimeBy(500)
        testDispatcher.scheduler.runCurrent()

        val current = viewModel.currentQso.value
        // Name must not be overwritten by lookup
        assertEquals("Custom Name", current.operatorName)
    }

    @Test
    fun testManualGridIsNotOverwrittenWhenUserChangesCallsign() = runBlocking {
        val (viewModel, _) = createViewModel()

        viewModel.resetCurrentQso()
        viewModel.onCallsignInputChanged("W1AW")
        viewModel.setGridSquareManually("FN31")
        assertTrue(viewModel.isGridManuallyEntered)
        assertFalse(viewModel.isNameManuallyEntered)

        viewModel.lookupCallsign("W1AW")
        testDispatcher.scheduler.advanceTimeBy(500)
        testDispatcher.scheduler.runCurrent()

        val current = viewModel.currentQso.value
        // Grid square must not be overwritten
        assertEquals("FN31", current.gridSquare)
    }

    @Test
    fun testCallsignEditWhenQrzNotConnectedDoesNotResetName() = runBlocking {
        val (viewModel, _) = createViewModel()

        val existingQso = Qso(
            id = 10,
            callsign = "W1AW",
            operatorName = "Hiram Percy Maxim",
            gridSquare = "FN31pr"
        )
        viewModel.setCurrentQso(existingQso)

        // User edits the callsign when QRZ is not connected
        viewModel.onCallsignInputChanged("4X4HQ")

        // Name must not be reset on typing/changing callsign
        assertEquals("Hiram Percy Maxim", viewModel.currentQso.value.operatorName)

        // Lookup finishes (QRZ not connected)
        viewModel.lookupCallsign("4X4HQ")
        testDispatcher.scheduler.advanceTimeBy(500)
        testDispatcher.scheduler.runCurrent()

        // Name must still not be reset!
        assertEquals("Hiram Percy Maxim", viewModel.currentQso.value.operatorName)
    }

    @Test
    fun testCallsignClearedDoesNotResetName() = runBlocking {
        val (viewModel, _) = createViewModel()

        viewModel.resetCurrentQso()
        viewModel.setOperatorNameManually("My Operator")
        assertEquals("My Operator", viewModel.currentQso.value.operatorName)

        // User temporarily clears the callsign field while editing
        viewModel.onCallsignInputChanged("")
        assertEquals("My Operator", viewModel.currentQso.value.operatorName)

        // User types another callsign
        viewModel.onCallsignInputChanged("DL/4X4HQ")
        assertEquals("My Operator", viewModel.currentQso.value.operatorName)

        viewModel.lookupCallsign("DL/4X4HQ")
        testDispatcher.scheduler.advanceTimeBy(500)
        testDispatcher.scheduler.runCurrent()

        assertEquals("My Operator", viewModel.currentQso.value.operatorName)
    }
}
