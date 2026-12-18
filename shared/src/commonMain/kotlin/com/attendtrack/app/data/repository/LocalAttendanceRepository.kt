package com.attendtrack.app.data.repository

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import com.attendtrack.app.data.local.AttendTrackDatabase
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_ADMIN_FEEDBACK
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_BLOCKERS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_CHECK_IN_MS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_CHECK_OUT_MS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_CREATED_AT_MS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_DATE_ISO
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_DEPARTMENT
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_EMAIL
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_FULL_NAME
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_HOURS_SPENT
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_ID
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_NOTES
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_PASSWORD_HASH
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_REVIEWED_AT_MS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_REVIEWED_BY_NAME
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_REVIEW_STATUS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_ROLE
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_ROLL_NUMBER
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_STUDENT_ID
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_SUBMITTED_AT_MS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_SUMMARY
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_TITLE
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_UPDATED_AT_MS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.COL_USERNAME
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.TABLE_ATTENDANCE
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.TABLE_TASK_REPORTS
import com.attendtrack.app.data.local.AttendTrackDatabase.Companion.TABLE_USERS
import com.attendtrack.app.data.local.PasswordHasher
import com.attendtrack.app.model.AdminDailySummary
import com.attendtrack.app.model.AttendanceRecord
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.StudentDailyStatus
import com.attendtrack.app.model.StudentHistoryEntry
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.model.TaskReportWithStudent
import com.attendtrack.app.model.UserAccount
import com.attendtrack.app.model.UserRole
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class, ExperimentalTime::class)
class LocalAttendanceRepository(
    private val database: AttendTrackDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AttendanceRepository {

    private val changeVersion = MutableStateFlow(0L)

    private fun notifyChanged() {
        changeVersion.value = changeVersion.value + 1L
    }

    override suspend fun authenticate(
        username: String,
        password: String,
        expectedRole: UserRole
    ): AuthResult = withContext(ioDispatcher) {
        val cleanUsername = username.trim()
        if (cleanUsername.isEmpty() || password.isEmpty()) {
            return@withContext AuthResult.Error("Please enter both username and password.")
        }

        database.withConnection { conn ->
            conn.prepare(
                """
                SELECT $USER_COLUMNS, $COL_PASSWORD_HASH
                FROM $TABLE_USERS
                WHERE $COL_USERNAME = ?
                LIMIT 1
                """.trimIndent()
            ).use { stmt ->
                stmt.bindText(1, cleanUsername)
                if (!stmt.step()) {
                    return@withConnection AuthResult.Error("No account found with username \"$cleanUsername\".")
                }
                val storedHash = stmt.getText(8)
                if (!PasswordHasher.verify(password, storedHash)) {
                    return@withConnection AuthResult.Error("Incorrect password. Please try again.")
                }
                val user = stmt.toUserAccount()
                if (user.role != expectedRole) {
                    val portalHint = if (user.role == UserRole.ADMIN) {
                        "This is an Admin account. Please sign in through the Admin Portal."
                    } else {
                        "Student accounts cannot access the Admin Portal. Please use the Student Portal."
                    }
                    return@withConnection AuthResult.Error(portalHint)
                }
                AuthResult.Success(user)
            }
        }
    }

    override suspend fun registerStudent(request: NewStudentRequest): OperationResult<UserAccount> =
        withContext(ioDispatcher) {
            val fullName = request.fullName.trim()
            val rollNumber = request.rollNumber.trim()
            val department = request.department.trim().ifEmpty { "General Studies" }
            val email = request.email.trim()
            val username = request.username.trim().lowercase()
            val password = request.password

            if (fullName.isEmpty() || rollNumber.isEmpty() || username.isEmpty() || password.length < 4) {
                return@withContext OperationResult.Error(
                    "Provide full name, roll ID, username, and a password of at least 4 characters."
                )
            }

            val result = database.withConnection { conn ->
                val exists = conn.prepare("SELECT $COL_ID FROM $TABLE_USERS WHERE $COL_USERNAME = ? LIMIT 1").use { stmt ->
                    stmt.bindText(1, username)
                    stmt.step()
                }
                if (exists) {
                    return@withConnection OperationResult.Error("Username \"$username\" is already taken.")
                }

                val now = DateTimeFormats.nowMillis()
                val newUser = UserAccount(
                    id = "stu-${Uuid.random()}",
                    username = username,
                    role = UserRole.STUDENT,
                    fullName = fullName,
                    rollNumber = rollNumber,
                    department = department,
                    email = email.ifEmpty { "$username@campus.edu" },
                    createdAtMillis = now
                )

                conn.prepare(
                    """
                    INSERT INTO $TABLE_USERS (
                        $COL_ID, $COL_USERNAME, $COL_PASSWORD_HASH, $COL_ROLE,
                        $COL_FULL_NAME, $COL_ROLL_NUMBER, $COL_DEPARTMENT, $COL_EMAIL, $COL_CREATED_AT_MS
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent()
                ).use { stmt ->
                    stmt.bindText(1, newUser.id)
                    stmt.bindText(2, newUser.username)
                    stmt.bindText(3, PasswordHasher.hash(password))
                    stmt.bindText(4, newUser.role.name)
                    stmt.bindText(5, newUser.fullName)
                    stmt.bindText(6, newUser.rollNumber)
                    stmt.bindText(7, newUser.department)
                    stmt.bindText(8, newUser.email)
                    stmt.bindLong(9, newUser.createdAtMillis)
                    stmt.step()
                }
                OperationResult.Success(newUser)
            }
            if (result is OperationResult.Success) {
                notifyChanged()
            }
            result
        }

    override fun observeStudentById(studentId: String): Flow<UserAccount?> =
        changeVersion.map {
            database.withConnection { conn -> queryUserById(conn, studentId, UserRole.STUDENT) }
        }.flowOn(ioDispatcher)

    override fun observeAdminById(adminId: String): Flow<UserAccount?> =
        changeVersion.map {
            database.withConnection { conn -> queryUserById(conn, adminId, UserRole.ADMIN) }
        }.flowOn(ioDispatcher)

    override fun observeTodayAttendance(studentId: String, dateIso: String): Flow<AttendanceRecord?> =
        changeVersion.map {
            database.withConnection { conn -> queryAttendanceForStudentDate(conn, studentId, dateIso) }
        }.flowOn(ioDispatcher)

    override fun observeStudentHistory(studentId: String, upToDateIso: String): Flow<List<StudentHistoryEntry>> =
        changeVersion.map {
            database.withConnection { conn ->
                val student = queryUserById(conn, studentId, UserRole.STUDENT) ?: return@withConnection emptyList()
                val recordsByDate = queryAttendanceByStudent(conn, studentId).associateBy { it.dateIso }
                val reportsByDate = queryReportsByStudent(conn, studentId).associateBy { it.dateIso }

                val upToDate = LocalDate.parse(upToDateIso)
                val createdDate = Instant.fromEpochMilliseconds(student.createdAtMillis)
                    .toLocalDateTime(TimeZone.currentSystemDefault())
                    .date
                val earliestRecordedDate = (recordsByDate.keys + reportsByDate.keys)
                    .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
                    .minOrNull()
                val startDate = listOfNotNull(createdDate, earliestRecordedDate, upToDate.minus(5, DateTimeUnit.DAY))
                    .minOrNull()
                    ?.let { if (it > upToDate) upToDate else it }
                    ?: upToDate

                val entries = mutableListOf<StudentHistoryEntry>()
                var cursorDate = upToDate
                while (cursorDate >= startDate) {
                    val iso = cursorDate.toString()
                    entries.add(
                        StudentHistoryEntry(
                            dateIso = iso,
                            attendanceRecord = recordsByDate[iso],
                            taskReport = reportsByDate[iso]
                        )
                    )
                    cursorDate = cursorDate.minus(1, DateTimeUnit.DAY)
                }
                entries
            }
        }.flowOn(ioDispatcher)

    override fun observeStudentReports(studentId: String): Flow<List<TaskReport>> =
        changeVersion.map {
            database.withConnection { conn -> queryReportsByStudent(conn, studentId) }
        }.flowOn(ioDispatcher)

    override suspend fun checkIn(
        studentId: String,
        dateIso: String,
        note: String
    ): OperationResult<AttendanceRecord> = withContext(ioDispatcher) {
        val result = database.withConnection { conn ->
            val existing = queryAttendanceForStudentDate(conn, studentId, dateIso)
            if (existing != null) {
                return@withConnection OperationResult.Error("You have already checked in for today.")
            }
            val now = DateTimeFormats.nowMillis()
            val record = AttendanceRecord(
                id = "att-${Uuid.random()}",
                studentId = studentId,
                dateIso = dateIso,
                checkInEpochMillis = now,
                checkOutEpochMillis = null,
                notes = note.trim()
            )
            conn.prepare(
                """
                INSERT INTO $TABLE_ATTENDANCE (
                    $COL_ID, $COL_STUDENT_ID, $COL_DATE_ISO, $COL_CHECK_IN_MS, $COL_CHECK_OUT_MS, $COL_NOTES
                ) VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { stmt ->
                stmt.bindText(1, record.id)
                stmt.bindText(2, record.studentId)
                stmt.bindText(3, record.dateIso)
                stmt.bindLong(4, record.checkInEpochMillis)
                stmt.bindNull(5)
                stmt.bindText(6, record.notes)
                stmt.step()
            }
            OperationResult.Success(record)
        }
        if (result is OperationResult.Success) {
            notifyChanged()
        }
        result
    }

    override suspend fun checkOut(
        studentId: String,
        dateIso: String,
        note: String
    ): OperationResult<AttendanceRecord> = withContext(ioDispatcher) {
        val result = database.withConnection { conn ->
            val existing = queryAttendanceForStudentDate(conn, studentId, dateIso)
                ?: return@withConnection OperationResult.Error("Please check in before checking out.")
            if (existing.isCheckedOut) {
                return@withConnection OperationResult.Error("You have already checked out for today.")
            }

            val now = maxOf(DateTimeFormats.nowMillis(), existing.checkInEpochMillis + 1_000L)
            val mergedNote = when {
                note.isBlank() -> existing.notes
                existing.notes.isBlank() -> note.trim()
                else -> "${existing.notes} • ${note.trim()}"
            }

            conn.prepare(
                """
                UPDATE $TABLE_ATTENDANCE
                SET $COL_CHECK_OUT_MS = ?, $COL_NOTES = ?
                WHERE $COL_ID = ?
                """.trimIndent()
            ).use { stmt ->
                stmt.bindLong(1, now)
                stmt.bindText(2, mergedNote)
                stmt.bindText(3, existing.id)
                stmt.step()
            }
            OperationResult.Success(existing.copy(checkOutEpochMillis = now, notes = mergedNote))
        }
        if (result is OperationResult.Success) {
            notifyChanged()
        }
        result
    }

    override suspend fun upsertTaskReport(
        studentId: String,
        draft: TaskReportDraft
    ): OperationResult<TaskReport> = withContext(ioDispatcher) {
        val cleanTitle = draft.title.trim()
        val cleanSummary = draft.summary.trim()
        if (cleanTitle.isEmpty() || cleanSummary.isEmpty()) {
            return@withContext OperationResult.Error("Please provide both a task title and work summary.")
        }
        if (draft.hoursSpent <= 0.0 || draft.hoursSpent > 24.0) {
            return@withContext OperationResult.Error("Hours spent must be between 0.5 and 24.0.")
        }

        val result = database.withConnection { conn ->
            val now = DateTimeFormats.nowMillis()
            val existing = queryReportForStudentDate(conn, studentId, draft.dateIso)

            val saved = if (existing == null) {
                val created = TaskReport(
                    id = "rep-${Uuid.random()}",
                    studentId = studentId,
                    dateIso = draft.dateIso,
                    title = cleanTitle,
                    summary = cleanSummary,
                    hoursSpent = draft.hoursSpent,
                    blockers = draft.blockers.trim(),
                    submittedAtMillis = now,
                    updatedAtMillis = now,
                    reviewStatus = ReviewStatus.PENDING,
                    adminFeedback = "",
                    reviewedAtMillis = null,
                    reviewedByName = null
                )
                conn.prepare(
                    """
                    INSERT INTO $TABLE_TASK_REPORTS (
                        $COL_ID, $COL_STUDENT_ID, $COL_DATE_ISO, $COL_TITLE, $COL_SUMMARY,
                        $COL_HOURS_SPENT, $COL_BLOCKERS, $COL_SUBMITTED_AT_MS, $COL_UPDATED_AT_MS,
                        $COL_REVIEW_STATUS, $COL_ADMIN_FEEDBACK, $COL_REVIEWED_AT_MS, $COL_REVIEWED_BY_NAME
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent()
                ).use { stmt ->
                    stmt.bindText(1, created.id)
                    stmt.bindText(2, created.studentId)
                    stmt.bindText(3, created.dateIso)
                    stmt.bindText(4, created.title)
                    stmt.bindText(5, created.summary)
                    stmt.bindDouble(6, created.hoursSpent)
                    stmt.bindText(7, created.blockers)
                    stmt.bindLong(8, created.submittedAtMillis)
                    stmt.bindLong(9, created.updatedAtMillis)
                    stmt.bindText(10, created.reviewStatus.name)
                    stmt.bindText(11, created.adminFeedback)
                    stmt.bindNull(12)
                    stmt.bindNull(13)
                    stmt.step()
                }
                created
            } else {
                val nextStatus = if (existing.reviewStatus == ReviewStatus.NEEDS_REVISION) {
                    ReviewStatus.PENDING
                } else {
                    existing.reviewStatus
                }
                val updated = existing.copy(
                    title = cleanTitle,
                    summary = cleanSummary,
                    hoursSpent = draft.hoursSpent,
                    blockers = draft.blockers.trim(),
                    updatedAtMillis = now,
                    reviewStatus = nextStatus
                )
                conn.prepare(
                    """
                    UPDATE $TABLE_TASK_REPORTS
                    SET $COL_TITLE = ?, $COL_SUMMARY = ?, $COL_HOURS_SPENT = ?,
                        $COL_BLOCKERS = ?, $COL_UPDATED_AT_MS = ?, $COL_REVIEW_STATUS = ?
                    WHERE $COL_ID = ?
                    """.trimIndent()
                ).use { stmt ->
                    stmt.bindText(1, updated.title)
                    stmt.bindText(2, updated.summary)
                    stmt.bindDouble(3, updated.hoursSpent)
                    stmt.bindText(4, updated.blockers)
                    stmt.bindLong(5, updated.updatedAtMillis)
                    stmt.bindText(6, updated.reviewStatus.name)
                    stmt.bindText(7, existing.id)
                    stmt.step()
                }
                updated
            }
            OperationResult.Success(saved)
        }
        if (result is OperationResult.Success) {
            notifyChanged()
        }
        result
    }

    override fun observeAllStudents(): Flow<List<UserAccount>> =
        changeVersion.map {
            database.withConnection { conn -> queryAllStudents(conn) }
        }.flowOn(ioDispatcher)

    override fun observeAdminDailySummary(dateIso: String): Flow<AdminDailySummary> =
        changeVersion.map {
            database.withConnection { conn ->
                val students = queryAllStudents(conn)
                val attendanceByStudent = queryAttendanceByDate(conn, dateIso).associateBy { it.studentId }
                val reportsByStudent = queryReportsByDate(conn, dateIso).associateBy { it.studentId }

                val dailyStatuses = students.map { student ->
                    StudentDailyStatus(
                        student = student,
                        dateIso = dateIso,
                        attendanceRecord = attendanceByStudent[student.id],
                        taskReport = reportsByStudent[student.id]
                    )
                }
                val presentCount = dailyStatuses.count { it.isPresent }
                val totalStudents = dailyStatuses.size
                val submittedReports = dailyStatuses.mapNotNull { it.taskReport }

                AdminDailySummary(
                    dateIso = dateIso,
                    totalStudents = totalStudents,
                    presentCount = presentCount,
                    absentCount = totalStudents - presentCount,
                    submittedReportsCount = submittedReports.size,
                    pendingReviewsCount = submittedReports.count { it.reviewStatus == ReviewStatus.PENDING },
                    studentStatuses = dailyStatuses
                )
            }
        }.flowOn(ioDispatcher)

    override fun observeAllTaskReports(dateIsoFilter: String?): Flow<List<TaskReportWithStudent>> =
        changeVersion.map {
            database.withConnection { conn ->
                val studentsById = queryAllStudents(conn).associateBy { it.id }
                val reports = queryReports(conn, dateIsoFilter)
                val attendanceByKey = queryAllAttendance(conn).associateBy { it.studentId to it.dateIso }

                reports.mapNotNull { report ->
                    val student = studentsById[report.studentId] ?: return@mapNotNull null
                    TaskReportWithStudent(
                        report = report,
                        student = student,
                        attendanceRecord = attendanceByKey[student.id to report.dateIso]
                    )
                }
            }
        }.flowOn(ioDispatcher)

    override suspend fun reviewTaskReport(
        reportId: String,
        status: ReviewStatus,
        feedback: String,
        reviewerName: String
    ): OperationResult<TaskReport> = withContext(ioDispatcher) {
        val result = database.withConnection { conn ->
            val existing = queryReportById(conn, reportId)
                ?: return@withConnection OperationResult.Error("Task report could not be found.")
            val now = DateTimeFormats.nowMillis()
            val cleanFeedback = feedback.trim()
            val reviewedAt = if (status == ReviewStatus.PENDING) null else now
            val reviewer = if (status == ReviewStatus.PENDING) null else reviewerName

            conn.prepare(
                """
                UPDATE $TABLE_TASK_REPORTS
                SET $COL_REVIEW_STATUS = ?, $COL_ADMIN_FEEDBACK = ?,
                    $COL_REVIEWED_AT_MS = ?, $COL_REVIEWED_BY_NAME = ?
                WHERE $COL_ID = ?
                """.trimIndent()
            ).use { stmt ->
                stmt.bindText(1, status.name)
                stmt.bindText(2, cleanFeedback)
                if (reviewedAt != null) stmt.bindLong(3, reviewedAt) else stmt.bindNull(3)
                if (reviewer != null) stmt.bindText(4, reviewer) else stmt.bindNull(4)
                stmt.bindText(5, reportId)
                stmt.step()
            }
            OperationResult.Success(
                existing.copy(
                    reviewStatus = status,
                    adminFeedback = cleanFeedback,
                    reviewedAtMillis = reviewedAt,
                    reviewedByName = reviewer
                )
            )
        }
        if (result is OperationResult.Success) {
            notifyChanged()
        }
        result
    }

    private fun queryUserById(conn: SQLiteConnection, userId: String, expectedRole: UserRole): UserAccount? {
        conn.prepare(
            "SELECT $USER_COLUMNS FROM $TABLE_USERS WHERE $COL_ID = ? AND $COL_ROLE = ? LIMIT 1"
        ).use { stmt ->
            stmt.bindText(1, userId)
            stmt.bindText(2, expectedRole.name)
            return if (stmt.step()) stmt.toUserAccount() else null
        }
    }

    private fun queryAllStudents(conn: SQLiteConnection): List<UserAccount> {
        val result = mutableListOf<UserAccount>()
        conn.prepare(
            "SELECT $USER_COLUMNS FROM $TABLE_USERS WHERE $COL_ROLE = ? ORDER BY $COL_FULL_NAME COLLATE NOCASE ASC"
        ).use { stmt ->
            stmt.bindText(1, UserRole.STUDENT.name)
            while (stmt.step()) {
                result.add(stmt.toUserAccount())
            }
        }
        return result
    }

    private fun queryAttendanceForStudentDate(
        conn: SQLiteConnection,
        studentId: String,
        dateIso: String
    ): AttendanceRecord? {
        conn.prepare(
            "SELECT $ATTENDANCE_COLUMNS FROM $TABLE_ATTENDANCE WHERE $COL_STUDENT_ID = ? AND $COL_DATE_ISO = ? LIMIT 1"
        ).use { stmt ->
            stmt.bindText(1, studentId)
            stmt.bindText(2, dateIso)
            return if (stmt.step()) stmt.toAttendanceRecord() else null
        }
    }

    private fun queryAttendanceByStudent(conn: SQLiteConnection, studentId: String): List<AttendanceRecord> {
        val result = mutableListOf<AttendanceRecord>()
        conn.prepare(
            "SELECT $ATTENDANCE_COLUMNS FROM $TABLE_ATTENDANCE WHERE $COL_STUDENT_ID = ? ORDER BY $COL_DATE_ISO DESC"
        ).use { stmt ->
            stmt.bindText(1, studentId)
            while (stmt.step()) {
                result.add(stmt.toAttendanceRecord())
            }
        }
        return result
    }

    private fun queryAttendanceByDate(conn: SQLiteConnection, dateIso: String): List<AttendanceRecord> {
        val result = mutableListOf<AttendanceRecord>()
        conn.prepare(
            "SELECT $ATTENDANCE_COLUMNS FROM $TABLE_ATTENDANCE WHERE $COL_DATE_ISO = ?"
        ).use { stmt ->
            stmt.bindText(1, dateIso)
            while (stmt.step()) {
                result.add(stmt.toAttendanceRecord())
            }
        }
        return result
    }

    private fun queryAllAttendance(conn: SQLiteConnection): List<AttendanceRecord> {
        val result = mutableListOf<AttendanceRecord>()
        conn.prepare(
            "SELECT $ATTENDANCE_COLUMNS FROM $TABLE_ATTENDANCE ORDER BY $COL_DATE_ISO DESC"
        ).use { stmt ->
            while (stmt.step()) {
                result.add(stmt.toAttendanceRecord())
            }
        }
        return result
    }

    private fun queryReportForStudentDate(
        conn: SQLiteConnection,
        studentId: String,
        dateIso: String
    ): TaskReport? {
        conn.prepare(
            "SELECT $REPORT_COLUMNS FROM $TABLE_TASK_REPORTS WHERE $COL_STUDENT_ID = ? AND $COL_DATE_ISO = ? LIMIT 1"
        ).use { stmt ->
            stmt.bindText(1, studentId)
            stmt.bindText(2, dateIso)
            return if (stmt.step()) stmt.toTaskReport() else null
        }
    }

    private fun queryReportById(conn: SQLiteConnection, reportId: String): TaskReport? {
        conn.prepare(
            "SELECT $REPORT_COLUMNS FROM $TABLE_TASK_REPORTS WHERE $COL_ID = ? LIMIT 1"
        ).use { stmt ->
            stmt.bindText(1, reportId)
            return if (stmt.step()) stmt.toTaskReport() else null
        }
    }

    private fun queryReportsByStudent(conn: SQLiteConnection, studentId: String): List<TaskReport> {
        val result = mutableListOf<TaskReport>()
        conn.prepare(
            "SELECT $REPORT_COLUMNS FROM $TABLE_TASK_REPORTS WHERE $COL_STUDENT_ID = ? ORDER BY $COL_DATE_ISO DESC, $COL_UPDATED_AT_MS DESC"
        ).use { stmt ->
            stmt.bindText(1, studentId)
            while (stmt.step()) {
                result.add(stmt.toTaskReport())
            }
        }
        return result
    }

    private fun queryReportsByDate(conn: SQLiteConnection, dateIso: String): List<TaskReport> =
        queryReports(conn, dateIso)

    private fun queryReports(conn: SQLiteConnection, dateIsoFilter: String?): List<TaskReport> {
        val result = mutableListOf<TaskReport>()
        val sql = if (dateIsoFilter != null) {
            "SELECT $REPORT_COLUMNS FROM $TABLE_TASK_REPORTS WHERE $COL_DATE_ISO = ? ORDER BY $COL_DATE_ISO DESC, $COL_UPDATED_AT_MS DESC"
        } else {
            "SELECT $REPORT_COLUMNS FROM $TABLE_TASK_REPORTS ORDER BY $COL_DATE_ISO DESC, $COL_UPDATED_AT_MS DESC"
        }
        conn.prepare(sql).use { stmt ->
            if (dateIsoFilter != null) {
                stmt.bindText(1, dateIsoFilter)
            }
            while (stmt.step()) {
                result.add(stmt.toTaskReport())
            }
        }
        return result
    }

    private fun SQLiteStatement.toUserAccount(): UserAccount {
        return UserAccount(
            id = getText(0),
            username = getText(1),
            role = UserRole.valueOf(getText(2)),
            fullName = getText(3),
            rollNumber = getText(4),
            department = getText(5),
            email = getText(6),
            createdAtMillis = getLong(7)
        )
    }

    private fun SQLiteStatement.toAttendanceRecord(): AttendanceRecord {
        return AttendanceRecord(
            id = getText(0),
            studentId = getText(1),
            dateIso = getText(2),
            checkInEpochMillis = getLong(3),
            checkOutEpochMillis = if (isNull(4)) null else getLong(4),
            notes = getText(5)
        )
    }

    private fun SQLiteStatement.toTaskReport(): TaskReport {
        val statusRaw = getText(9)
        return TaskReport(
            id = getText(0),
            studentId = getText(1),
            dateIso = getText(2),
            title = getText(3),
            summary = getText(4),
            hoursSpent = getDouble(5),
            blockers = getText(6),
            submittedAtMillis = getLong(7),
            updatedAtMillis = getLong(8),
            reviewStatus = runCatching { ReviewStatus.valueOf(statusRaw) }.getOrDefault(ReviewStatus.PENDING),
            adminFeedback = getText(10),
            reviewedAtMillis = if (isNull(11)) null else getLong(11),
            reviewedByName = if (isNull(12)) null else getText(12)
        )
    }

    private companion object {
        const val USER_COLUMNS =
            "$COL_ID, $COL_USERNAME, $COL_ROLE, $COL_FULL_NAME, $COL_ROLL_NUMBER, $COL_DEPARTMENT, $COL_EMAIL, $COL_CREATED_AT_MS"
        const val ATTENDANCE_COLUMNS =
            "$COL_ID, $COL_STUDENT_ID, $COL_DATE_ISO, $COL_CHECK_IN_MS, $COL_CHECK_OUT_MS, $COL_NOTES"
        const val REPORT_COLUMNS =
            "$COL_ID, $COL_STUDENT_ID, $COL_DATE_ISO, $COL_TITLE, $COL_SUMMARY, $COL_HOURS_SPENT, $COL_BLOCKERS, " +
                "$COL_SUBMITTED_AT_MS, $COL_UPDATED_AT_MS, $COL_REVIEW_STATUS, $COL_ADMIN_FEEDBACK, $COL_REVIEWED_AT_MS, $COL_REVIEWED_BY_NAME"
    }
}
