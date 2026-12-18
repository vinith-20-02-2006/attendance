package com.attendtrack.app.ui.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.attendtrack.app.data.repository.AttendanceRepository
import com.attendtrack.app.data.repository.OperationResult
import com.attendtrack.app.data.repository.TaskReportDraft
import com.attendtrack.app.model.AttendanceRecord
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.StudentHistoryEntry
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.model.UserAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentUiState(
    val isLoading: Boolean = true,
    val student: UserAccount? = null,
    val todayIso: String = DateTimeFormats.todayIso(),
    val todayAttendance: AttendanceRecord? = null,
    val todayReport: TaskReport? = null,
    val history: List<StudentHistoryEntry> = emptyList(),
    val reports: List<TaskReport> = emptyList(),
    val presentDaysCount: Int = 0,
    val absentDaysCount: Int = 0,
    val attendancePercent: Int = 0,
    val isMutating: Boolean = false,
    val actionMessage: String? = null,
    val errorMessage: String? = null
)

private data class StudentActionState(
    val isMutating: Boolean = false,
    val actionMessage: String? = null,
    val errorMessage: String? = null
)

class StudentViewModel(
    private val studentId: String,
    private val repository: AttendanceRepository,
    private val todayProvider: () -> String = { DateTimeFormats.todayIso() }
) : ViewModel() {

    private val actionState = MutableStateFlow(StudentActionState())
    private val todayIso: String = todayProvider()

    val uiState: StateFlow<StudentUiState> = combine(
        repository.observeStudentById(studentId),
        repository.observeTodayAttendance(studentId, todayIso),
        repository.observeStudentHistory(studentId, todayIso),
        repository.observeStudentReports(studentId),
        actionState
    ) { student, todayAtt, history, reports, act ->
        val presentCount = history.count { it.isPresent }
        val totalDays = history.size
        val absentCount = (totalDays - presentCount).coerceAtLeast(0)
        val pct = if (totalDays == 0) 0 else ((presentCount * 100.0) / totalDays).toInt()

        StudentUiState(
            isLoading = false,
            student = student,
            todayIso = todayIso,
            todayAttendance = todayAtt,
            todayReport = reports.firstOrNull { it.dateIso == todayIso },
            history = history,
            reports = reports,
            presentDaysCount = presentCount,
            absentDaysCount = absentCount,
            attendancePercent = pct,
            isMutating = act.isMutating,
            actionMessage = act.actionMessage,
            errorMessage = act.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudentUiState(todayIso = todayIso)
    )

    fun checkIn(note: String = "") {
        if (actionState.value.isMutating) return
        actionState.update { it.copy(isMutating = true, actionMessage = null, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.checkIn(studentId, todayIso, note)) {
                is OperationResult.Success -> {
                    val timeText = DateTimeFormats.formatTime(result.data.checkInEpochMillis)
                    actionState.update {
                        it.copy(isMutating = false, actionMessage = "Checked in at $timeText")
                    }
                }
                is OperationResult.Error -> {
                    actionState.update {
                        it.copy(isMutating = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun checkOut(note: String = "") {
        if (actionState.value.isMutating) return
        actionState.update { it.copy(isMutating = true, actionMessage = null, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.checkOut(studentId, todayIso, note)) {
                is OperationResult.Success -> {
                    val timeText = DateTimeFormats.formatTime(result.data.checkOutEpochMillis)
                    actionState.update {
                        it.copy(isMutating = false, actionMessage = "Checked out at $timeText")
                    }
                }
                is OperationResult.Error -> {
                    actionState.update {
                        it.copy(isMutating = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun saveTaskReport(
        dateIso: String,
        title: String,
        summary: String,
        hoursSpent: Double,
        blockers: String,
        onSaved: () -> Unit
    ) {
        if (actionState.value.isMutating) return
        actionState.update { it.copy(isMutating = true, actionMessage = null, errorMessage = null) }
        viewModelScope.launch {
            val isUpdate = uiState.value.reports.any { it.dateIso == dateIso }
            val result = repository.upsertTaskReport(
                studentId = studentId,
                draft = TaskReportDraft(
                    dateIso = dateIso,
                    title = title,
                    summary = summary,
                    hoursSpent = hoursSpent,
                    blockers = blockers
                )
            )
            when (result) {
                is OperationResult.Success -> {
                    actionState.update {
                        it.copy(
                            isMutating = false,
                            actionMessage = if (isUpdate) "Task report updated" else "Task report submitted"
                        )
                    }
                    onSaved()
                }
                is OperationResult.Error -> {
                    actionState.update {
                        it.copy(isMutating = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun clearMessages() {
        actionState.update { it.copy(actionMessage = null, errorMessage = null) }
    }
}
