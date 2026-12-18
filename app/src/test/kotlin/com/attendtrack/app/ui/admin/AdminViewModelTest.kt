package com.attendtrack.app.ui.admin

import com.attendtrack.app.data.repository.TaskReportDraft
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.testutil.FakeAttendanceRepository
import com.attendtrack.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun dailySummary_countsPresentAndAbsentStudentsAndReviewsReport() = runTest {
        val repo = FakeAttendanceRepository()
        repo.checkIn("stu-1", "2026-12-17", "On site")
        val reportResult = repo.upsertTaskReport(
            "stu-1",
            TaskReportDraft("2026-12-17", "Build UI", "Created dashboard", 5.0, "")
        )

        val vm = AdminViewModel("admin-1", repo) { "2026-12-17" }
        val collectJob = launch(UnconfinedTestDispatcher()) { vm.uiState.collect() }

        val summary = vm.uiState.value.dailySummary!!
        assertEquals(2, summary.totalStudents)
        assertEquals(1, summary.presentCount)
        assertEquals(1, summary.absentCount)
        assertEquals(1, vm.uiState.value.pendingReportCount)

        val reportId = (reportResult as com.attendtrack.app.data.repository.OperationResult.Success).data.id
        vm.reviewReport(reportId, ReviewStatus.APPROVED, "Nice work!") {}

        assertEquals(0, vm.uiState.value.pendingReportCount)
        assertEquals(ReviewStatus.APPROVED, vm.uiState.value.allReports.first().report.reviewStatus)

        collectJob.cancel()
    }
}
