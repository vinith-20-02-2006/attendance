package com.attendtrack.app.data.repository

import com.attendtrack.app.model.AdminDailySummary
import com.attendtrack.app.model.AttendanceRecord
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.StudentHistoryEntry
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.model.TaskReportWithStudent
import com.attendtrack.app.model.UserAccount
import com.attendtrack.app.model.UserRole
import kotlinx.coroutines.flow.Flow

sealed interface AuthResult {
    data class Success(val user: UserAccount) : AuthResult
    data class Error(val message: String) : AuthResult
}

sealed interface OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>
    data class Error(val message: String) : OperationResult<Nothing>
}

data class NewStudentRequest(
    val fullName: String,
    val rollNumber: String,
    val department: String,
    val email: String,
    val username: String,
    val password: String
)

data class TaskReportDraft(
    val dateIso: String,
    val title: String,
    val summary: String,
    val hoursSpent: Double,
    val blockers: String
)

interface AttendanceRepository {
    suspend fun authenticate(username: String, password: String, expectedRole: UserRole): AuthResult

    suspend fun registerStudent(request: NewStudentRequest): OperationResult<UserAccount>

    fun observeStudentById(studentId: String): Flow<UserAccount?>

    fun observeAdminById(adminId: String): Flow<UserAccount?>

    fun observeTodayAttendance(studentId: String, dateIso: String): Flow<AttendanceRecord?>

    fun observeStudentHistory(studentId: String, upToDateIso: String): Flow<List<StudentHistoryEntry>>

    fun observeStudentReports(studentId: String): Flow<List<TaskReport>>

    suspend fun checkIn(studentId: String, dateIso: String, note: String = ""): OperationResult<AttendanceRecord>

    suspend fun checkOut(studentId: String, dateIso: String, note: String = ""): OperationResult<AttendanceRecord>

    suspend fun upsertTaskReport(studentId: String, draft: TaskReportDraft): OperationResult<TaskReport>

    fun observeAllStudents(): Flow<List<UserAccount>>

    fun observeAdminDailySummary(dateIso: String): Flow<AdminDailySummary>

    fun observeAllTaskReports(dateIsoFilter: String? = null): Flow<List<TaskReportWithStudent>>

    suspend fun reviewTaskReport(
        reportId: String,
        status: ReviewStatus,
        feedback: String,
        reviewerName: String
    ): OperationResult<TaskReport>
}
