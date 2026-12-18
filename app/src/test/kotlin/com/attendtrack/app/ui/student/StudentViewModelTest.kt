package com.attendtrack.app.ui.student

import com.attendtrack.app.testutil.FakeAttendanceRepository
import com.attendtrack.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StudentViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun checkInAndCheckOut_updatesTodayAttendanceAndHistory() = runTest {
        val repo = FakeAttendanceRepository()
        val vm = StudentViewModel("stu-1", repo) { "2026-12-17" }
        val collectJob = launch(UnconfinedTestDispatcher()) { vm.uiState.collect() }

        vm.checkIn("Lab 1")
        assertNotNull(vm.uiState.value.todayAttendance)
        assertEquals(false, vm.uiState.value.todayAttendance?.isCheckedOut)

        vm.checkOut("Done")
        assertEquals(true, vm.uiState.value.todayAttendance?.isCheckedOut)
        assertEquals(1, vm.uiState.value.presentDaysCount)

        collectJob.cancel()
    }

    @Test
    fun submitAndUpdateTaskReport_persistsLatestVersion() = runTest {
        val repo = FakeAttendanceRepository()
        val vm = StudentViewModel("stu-1", repo) { "2026-12-17" }
        val collectJob = launch(UnconfinedTestDispatcher()) { vm.uiState.collect() }

        var savedCalled = false
        vm.saveTaskReport("2026-12-17", "Initial Title", "Initial summary", 4.0, "") {
            savedCalled = true
        }
        assertTrue(savedCalled)
        assertEquals("Initial Title", vm.uiState.value.todayReport?.title)

        vm.saveTaskReport("2026-12-17", "Updated Title", "Expanded summary", 6.5, "None") {}
        assertEquals("Updated Title", vm.uiState.value.todayReport?.title)
        assertEquals(6.5, vm.uiState.value.todayReport?.hoursSpent ?: 0.0, 0.01)

        collectJob.cancel()
    }
}
