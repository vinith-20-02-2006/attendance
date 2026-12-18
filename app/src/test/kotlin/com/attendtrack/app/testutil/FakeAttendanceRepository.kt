package com.attendtrack.app.testutil

import com.attendtrack.app.data.repository.AttendanceRepository
import com.attendtrack.app.data.repository.AuthResult
import com.attendtrack.app.data.repository.NewStudentRequest
import com.attendtrack.app.data.repository.OperationResult
import com.attendtrack.app.data.repository.TaskReportDraft
import com.attendtrack.app.model.AdminDailySummary
import com.attendtrack.app.model.AttendanceRecord
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.StudentDailyStatus
import com.attendtrack.app.model.StudentHistoryEntry
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.model.TaskReportWithStudent
import com.attendtrack.app.model.UserAccount
import com.attendtrack.app.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeAttendanceRepository : AttendanceRepository {

    private data class StoredUser(val account: UserAccount, val password: String)

    private val users = MutableStateFlow<List<StoredUser>>(
        listOf(
            StoredUser(
                UserAccount("admin-1", "admin", UserRole.ADMIN, "Dr. Elena Vance", "ADM-01", "Ops", "admin@campus.edu", 1_000L),
                "admin123"
            ),
            StoredUser(
                UserAccount("stu-1", "alex.m", UserRole.STUDENT, "Alex Mercer", "CS-01", "CS", "alex@campus.edu", 1_000L),
                "student123"
            ),
            StoredUser(
                UserAccount("stu-2", "priya.s", UserRole.STUDENT, "Priya Sharma", "CS-02", "CS", "priya@campus.edu", 1_000L),
                "student123"
            )
        )
    )

    private val attendance = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    private val reports = MutableStateFlow<List<TaskReport>>(emptyList())
    private var clock = 1_700_000_000_000L

    override suspend fun authenticate(username: String, password: String, expectedRole: UserRole): AuthResult {
        val found = users.value.firstOrNull { it.account.username.equals(username.trim(), ignoreCase = true) }
            ?: return AuthResult.Error("No account found.")
        if (found.password != password) return AuthResult.Error("Incorrect password.")
        if (found.account.role != expectedRole) return AuthResult.Error("Wrong portal for role ${found.account.role}.")
        return AuthResult.Success(found.account)
    }

    override suspend fun registerStudent(request: NewStudentRequest): OperationResult<UserAccount> {
        if (request.fullName.isBlank() || request.username.isBlank() || request.password.length < 4) {
            return OperationResult.Error("Invalid student details.")
        }
        val exists = users.value.any { it.account.username.equals(request.username.trim(), ignoreCase = true) }
        if (exists) return OperationResult.Error("Username already exists.")

        val created = UserAccount(
            id = "stu-${users.value.size + 1}",
            username = request.username.trim().lowercase(),
            role = UserRole.STUDENT,
            fullName = request.fullName.trim(),
            rollNumber = request.rollNumber.trim(),
            department = request.department.trim(),
            email = request.email.ifBlank { "${request.username}@campus.edu" },
            createdAtMillis = ++clock
        )
        users.value = users.value + StoredUser(created, request.password)
        return OperationResult.Success(created)
    }

    override fun observeStudentById(studentId: String): Flow<UserAccount?> =
        users.map { list -> list.firstOrNull { it.account.id == studentId && it.account.role == UserRole.STUDENT }?.account }

    override fun observeAdminById(adminId: String): Flow<UserAccount?> =
        users.map { list -> list.firstOrNull { it.account.id == adminId && it.account.role == UserRole.ADMIN }?.account }

    override fun observeTodayAttendance(studentId: String, dateIso: String): Flow<AttendanceRecord?> =
        attendance.map { list -> list.firstOrNull { it.studentId == studentId && it.dateIso == dateIso } }

    override fun observeStudentHistory(studentId: String, upToDateIso: String): Flow<List<StudentHistoryEntry>> =
        attendance.map { attList ->
            val repByDate = reports.value.filter { it.studentId == studentId }.associateBy { it.dateIso }
            val attByDate = attList.filter { it.studentId == studentId }.associateBy { it.dateIso }
            (attByDate.keys + repByDate.keys + upToDateIso)
                .distinct()
                .sortedDescending()
                .map { iso -> StudentHistoryEntry(iso, attByDate[iso], repByDate[iso]) }
        }

    override fun observeStudentReports(studentId: String): Flow<List<TaskReport>> =
        reports.map { list -> list.filter { it.studentId == studentId }.sortedByDescending { it.dateIso } }

    override suspend fun checkIn(studentId: String, dateIso: String, note: String): OperationResult<AttendanceRecord> {
        if (attendance.value.any { it.studentId == studentId && it.dateIso == dateIso }) {
            return OperationResult.Error("Already checked in.")
        }
        val rec = AttendanceRecord("att-${attendance.value.size + 1}", studentId, dateIso, ++clock, null, note)
        attendance.value = attendance.value + rec
        return OperationResult.Success(rec)
    }

    override suspend fun checkOut(studentId: String, dateIso: String, note: String): OperationResult<AttendanceRecord> {
        val current = attendance.value.firstOrNull { it.studentId == studentId && it.dateIso == dateIso }
            ?: return OperationResult.Error("Not checked in.")
        if (current.isCheckedOut) return OperationResult.Error("Already checked out.")
        clock += 3_600_000L
        val updated = current.copy(checkOutEpochMillis = clock)
        attendance.value = attendance.value.map { if (it.id == current.id) updated else it }
        return OperationResult.Success(updated)
    }

    override suspend fun upsertTaskReport(studentId: String, draft: TaskReportDraft): OperationResult<TaskReport> {
        val existing = reports.value.firstOrNull { it.studentId == studentId && it.dateIso == draft.dateIso }
        val saved = if (existing == null) {
            TaskReport(
                id = "rep-${reports.value.size + 1}",
                studentId = studentId,
                dateIso = draft.dateIso,
                title = draft.title,
                summary = draft.summary,
                hoursSpent = draft.hoursSpent,
                blockers = draft.blockers,
                submittedAtMillis = ++clock,
                updatedAtMillis = clock,
                reviewStatus = ReviewStatus.PENDING,
                adminFeedback = "",
                reviewedAtMillis = null,
                reviewedByName = null
            )
        } else {
            existing.copy(
                title = draft.title,
                summary = draft.summary,
                hoursSpent = draft.hoursSpent,
                blockers = draft.blockers,
                updatedAtMillis = ++clock,
                reviewStatus = if (existing.reviewStatus == ReviewStatus.NEEDS_REVISION) ReviewStatus.PENDING else existing.reviewStatus
            )
        }
        reports.value = if (existing == null) reports.value + saved else reports.value.map { if (it.id == saved.id) saved else it }
        return OperationResult.Success(saved)
    }

    override fun observeAllStudents(): Flow<List<UserAccount>> =
        users.map { list -> list.map { it.account }.filter { it.role == UserRole.STUDENT } }

    override fun observeAdminDailySummary(dateIso: String): Flow<AdminDailySummary> =
        kotlinx.coroutines.flow.combine(observeAllStudents(), attendance, reports) { students, att, reps ->
            val attMap = att.filter { it.dateIso == dateIso }.associateBy { it.studentId }
            val repMap = reps.filter { it.dateIso == dateIso }.associateBy { it.studentId }
            val statuses = students.map { StudentDailyStatus(it, dateIso, attMap[it.id], repMap[it.id]) }
            val present = statuses.count { it.isPresent }
            AdminDailySummary(
                dateIso = dateIso,
                totalStudents = students.size,
                presentCount = present,
                absentCount = students.size - present,
                submittedReportsCount = statuses.count { it.taskReport != null },
                pendingReviewsCount = statuses.count { it.taskReport?.reviewStatus == ReviewStatus.PENDING },
                studentStatuses = statuses
            )
        }

    override fun observeAllTaskReports(dateIsoFilter: String?): Flow<List<TaskReportWithStudent>> =
        kotlinx.coroutines.flow.combine(observeAllStudents(), attendance, reports) { students, att, reps ->
            val studentMap = students.associateBy { it.id }
            val attMap = att.associateBy { it.studentId to it.dateIso }
            reps.filter { dateIsoFilter == null || it.dateIso == dateIsoFilter }
                .mapNotNull { rep ->
                    val student = studentMap[rep.studentId] ?: return@mapNotNull null
                    TaskReportWithStudent(rep, student, attMap[student.id to rep.dateIso])
                }
        }

    override suspend fun reviewTaskReport(
        reportId: String,
        status: ReviewStatus,
        feedback: String,
        reviewerName: String
    ): OperationResult<TaskReport> {
        val existing = reports.value.firstOrNull { it.id == reportId }
            ?: return OperationResult.Error("Report not found.")
        val updated = existing.copy(
            reviewStatus = status,
            adminFeedback = feedback,
            reviewedAtMillis = ++clock,
            reviewedByName = reviewerName
        )
        reports.value = reports.value.map { if (it.id == reportId) updated else it }
        return OperationResult.Success(updated)
    }
}
