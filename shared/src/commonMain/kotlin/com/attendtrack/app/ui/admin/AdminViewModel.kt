package com.attendtrack.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.attendtrack.app.data.repository.AttendanceRepository
import com.attendtrack.app.data.repository.NewStudentRequest
import com.attendtrack.app.data.repository.OperationResult
import com.attendtrack.app.model.AdminDailySummary
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.StudentHistoryEntry
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.model.TaskReportWithStudent
import com.attendtrack.app.model.UserAccount
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

enum class AttendanceFilter(val label: String) {
    ALL("All"),
    PRESENT("Present"),
    ABSENT("Absent")
}

data class AdminUiState(
    val isLoading: Boolean = true,
    val admin: UserAccount? = null,
    val selectedDateIso: String = DateTimeFormats.todayIso(),
    val todayIso: String = DateTimeFormats.todayIso(),
    val dailySummary: AdminDailySummary? = null,
    val allStudents: List<UserAccount> = emptyList(),
    val allReports: List<TaskReportWithStudent> = emptyList(),
    val pendingReportCount: Int = 0,
    val isMutating: Boolean = false,
    val actionMessage: String? = null,
    val errorMessage: String? = null
)

data class StudentDetailUiState(
    val student: UserAccount? = null,
    val history: List<StudentHistoryEntry> = emptyList(),
    val reports: List<TaskReport> = emptyList(),
    val presentCount: Int = 0,
    val absentCount: Int = 0
)

private data class AdminActionState(
    val isMutating: Boolean = false,
    val actionMessage: String? = null,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val adminId: String,
    private val repository: AttendanceRepository,
    private val todayProvider: () -> String = { DateTimeFormats.todayIso() }
) : ViewModel() {

    private val todayIso: String = todayProvider()
    private val selectedDateFlow = MutableStateFlow(todayIso)
    private val actionState = MutableStateFlow(AdminActionState())

    private val dailySummaryFlow = selectedDateFlow.flatMapLatest { dateIso ->
        repository.observeAdminDailySummary(dateIso)
    }

    val uiState: StateFlow<AdminUiState> = combine(
        repository.observeAdminById(adminId),
        selectedDateFlow,
        dailySummaryFlow,
        repository.observeAllStudents(),
        repository.observeAllTaskReports(dateIsoFilter = null),
        actionState
    ) { values ->
        val admin = values[0] as UserAccount?
        val selectedDate = values[1] as String
        val summary = values[2] as AdminDailySummary
        @Suppress("UNCHECKED_CAST")
        val students = values[3] as List<UserAccount>
        @Suppress("UNCHECKED_CAST")
        val reports = values[4] as List<TaskReportWithStudent>
        val act = values[5] as AdminActionState

        AdminUiState(
            isLoading = false,
            admin = admin,
            selectedDateIso = selectedDate,
            todayIso = todayIso,
            dailySummary = summary,
            allStudents = students,
            allReports = reports,
            pendingReportCount = reports.count { it.report.reviewStatus == ReviewStatus.PENDING },
            isMutating = act.isMutating,
            actionMessage = act.actionMessage,
            errorMessage = act.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AdminUiState(selectedDateIso = todayIso, todayIso = todayIso)
    )

    fun observeStudentDetail(studentId: String): Flow<StudentDetailUiState> = combine(
        repository.observeStudentById(studentId),
        repository.observeStudentHistory(studentId, todayIso),
        repository.observeStudentReports(studentId)
    ) { student, history, reports ->
        val present = history.count { it.isPresent }
        StudentDetailUiState(
            student = student,
            history = history,
            reports = reports,
            presentCount = present,
            absentCount = (history.size - present).coerceAtLeast(0)
        )
    }

    fun selectDate(dateIso: String) {
        selectedDateFlow.value = dateIso
    }

    fun stepDate(deltaDays: Long) {
        val current = runCatching { LocalDate.parse(selectedDateFlow.value) }
            .getOrDefault(DateTimeFormats.todayDate())
        val next = current.plus(deltaDays.toInt(), DateTimeUnit.DAY)
        val maxDate = LocalDate.parse(todayIso)
        if (next <= maxDate) {
            selectedDateFlow.value = next.toString()
        }
    }

    fun jumpToToday() {
        selectedDateFlow.value = todayIso
    }

    fun reviewReport(
        reportId: String,
        status: ReviewStatus,
        feedback: String,
        onDone: () -> Unit
    ) {
        if (actionState.value.isMutating) return
        val reviewer = uiState.value.admin?.fullName ?: "Admin"
        actionState.update { it.copy(isMutating = true, actionMessage = null, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.reviewTaskReport(reportId, status, feedback, reviewer)) {
                is OperationResult.Success -> {
                    actionState.update {
                        it.copy(
                            isMutating = false,
                            actionMessage = "Report marked as ${status.label}"
                        )
                    }
                    onDone()
                }
                is OperationResult.Error -> {
                    actionState.update {
                        it.copy(isMutating = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun addStudent(
        request: NewStudentRequest,
        onAdded: () -> Unit
    ) {
        if (actionState.value.isMutating) return
        actionState.update { it.copy(isMutating = true, actionMessage = null, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.registerStudent(request)) {
                is OperationResult.Success -> {
                    actionState.update {
                        it.copy(
                            isMutating = false,
                            actionMessage = "Added student ${result.data.fullName}"
                        )
                    }
                    onAdded()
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
