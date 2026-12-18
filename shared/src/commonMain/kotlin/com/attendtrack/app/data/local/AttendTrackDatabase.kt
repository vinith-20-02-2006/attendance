package com.attendtrack.app.data.local

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.UserRole
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class AttendTrackDatabase(
    private val dbPath: String
) {
    private val mutex = Mutex()
    private var connection: SQLiteConnection? = null

    suspend fun <T> withConnection(block: (SQLiteConnection) -> T): T = mutex.withLock {
        val conn = getOrOpenConnectionLocked()
        block(conn)
    }

    private fun getOrOpenConnectionLocked(): SQLiteConnection {
        connection?.let { return it }
        val conn = BundledSQLiteDriver().open(dbPath)
        conn.execSQL("PRAGMA foreign_keys = ON;")
        val version = queryUserVersion(conn)
        if (version < DATABASE_VERSION) {
            if (version > 0) {
                conn.execSQL("DROP TABLE IF EXISTS $TABLE_TASK_REPORTS")
                conn.execSQL("DROP TABLE IF EXISTS $TABLE_ATTENDANCE")
                conn.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
            }
            createSchema(conn)
            seedInitialData(conn)
            conn.execSQL("PRAGMA user_version = $DATABASE_VERSION;")
        }
        connection = conn
        return conn
    }

    private fun queryUserVersion(conn: SQLiteConnection): Int {
        conn.prepare("PRAGMA user_version;").use { stmt ->
            return if (stmt.step()) stmt.getInt(0) else 0
        }
    }

    private fun createSchema(conn: SQLiteConnection) {
        conn.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_USERS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_USERNAME TEXT NOT NULL UNIQUE COLLATE NOCASE,
                $COL_PASSWORD_HASH TEXT NOT NULL,
                $COL_ROLE TEXT NOT NULL,
                $COL_FULL_NAME TEXT NOT NULL,
                $COL_ROLL_NUMBER TEXT NOT NULL,
                $COL_DEPARTMENT TEXT NOT NULL,
                $COL_EMAIL TEXT NOT NULL,
                $COL_CREATED_AT_MS INTEGER NOT NULL
            )
            """.trimIndent()
        )

        conn.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ATTENDANCE (
                $COL_ID TEXT PRIMARY KEY,
                $COL_STUDENT_ID TEXT NOT NULL REFERENCES $TABLE_USERS($COL_ID) ON DELETE CASCADE,
                $COL_DATE_ISO TEXT NOT NULL,
                $COL_CHECK_IN_MS INTEGER NOT NULL,
                $COL_CHECK_OUT_MS INTEGER,
                $COL_NOTES TEXT NOT NULL DEFAULT '',
                UNIQUE($COL_STUDENT_ID, $COL_DATE_ISO)
            )
            """.trimIndent()
        )
        conn.execSQL("CREATE INDEX IF NOT EXISTS idx_attendance_date ON $TABLE_ATTENDANCE($COL_DATE_ISO)")
        conn.execSQL("CREATE INDEX IF NOT EXISTS idx_attendance_student ON $TABLE_ATTENDANCE($COL_STUDENT_ID, $COL_DATE_ISO)")

        conn.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TASK_REPORTS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_STUDENT_ID TEXT NOT NULL REFERENCES $TABLE_USERS($COL_ID) ON DELETE CASCADE,
                $COL_DATE_ISO TEXT NOT NULL,
                $COL_TITLE TEXT NOT NULL,
                $COL_SUMMARY TEXT NOT NULL,
                $COL_HOURS_SPENT REAL NOT NULL,
                $COL_BLOCKERS TEXT NOT NULL DEFAULT '',
                $COL_SUBMITTED_AT_MS INTEGER NOT NULL,
                $COL_UPDATED_AT_MS INTEGER NOT NULL,
                $COL_REVIEW_STATUS TEXT NOT NULL,
                $COL_ADMIN_FEEDBACK TEXT NOT NULL DEFAULT '',
                $COL_REVIEWED_AT_MS INTEGER,
                $COL_REVIEWED_BY_NAME TEXT,
                UNIQUE($COL_STUDENT_ID, $COL_DATE_ISO)
            )
            """.trimIndent()
        )
        conn.execSQL("CREATE INDEX IF NOT EXISTS idx_reports_student ON $TABLE_TASK_REPORTS($COL_STUDENT_ID, $COL_DATE_ISO)")
    }

    private fun seedInitialData(conn: SQLiteConnection) {
        val zone = TimeZone.currentSystemDefault()
        val today = DateTimeFormats.todayDate()
        val nowMillis = DateTimeFormats.nowMillis()
        val createdDate = today.minus(7, DateTimeUnit.DAY)
        val createdMillis = LocalDateTime(
            createdDate.year,
            createdDate.month,
            createdDate.day,
            8,
            0
        ).toInstant(zone).toEpochMilliseconds()

        val adminHash = PasswordHasher.hash("admin123")
        val studentHash = PasswordHasher.hash("student123")

        val users = listOf(
            SeedUser("admin-1", "admin", adminHash, UserRole.ADMIN, "Dr. Elena Vance", "ADM-01", "Academic Operations", "elena.vance@campus.edu"),
            SeedUser("stu-1", "alex.m", studentHash, UserRole.STUDENT, "Alex Mercer", "CS-2026-01", "Computer Science", "alex.mercer@campus.edu"),
            SeedUser("stu-2", "priya.s", studentHash, UserRole.STUDENT, "Priya Sharma", "CS-2026-02", "Computer Science", "priya.sharma@campus.edu"),
            SeedUser("stu-3", "marcus.c", studentHash, UserRole.STUDENT, "Marcus Chen", "SE-2026-03", "Software Engineering", "marcus.chen@campus.edu"),
            SeedUser("stu-4", "sara.k", studentHash, UserRole.STUDENT, "Sara Khan", "DS-2026-04", "Data Science", "sara.khan@campus.edu"),
            SeedUser("stu-5", "liam.o", studentHash, UserRole.STUDENT, "Liam O'Connor", "CS-2026-05", "Computer Science", "liam.oconnor@campus.edu"),
            SeedUser("stu-6", "zoya.p", studentHash, UserRole.STUDENT, "Zoya Patel", "AI-2026-06", "AI & Robotics", "zoya.patel@campus.edu")
        )

        users.forEach { user ->
            conn.prepare(
                """
                INSERT INTO $TABLE_USERS (
                    $COL_ID, $COL_USERNAME, $COL_PASSWORD_HASH, $COL_ROLE,
                    $COL_FULL_NAME, $COL_ROLL_NUMBER, $COL_DEPARTMENT, $COL_EMAIL, $COL_CREATED_AT_MS
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { stmt ->
                stmt.bindText(1, user.id)
                stmt.bindText(2, user.username)
                stmt.bindText(3, user.passwordHash)
                stmt.bindText(4, user.role.name)
                stmt.bindText(5, user.fullName)
                stmt.bindText(6, user.rollNumber)
                stmt.bindText(7, user.department)
                stmt.bindText(8, user.email)
                stmt.bindLong(9, createdMillis)
                stmt.step()
            }
        }

        fun dayMillis(date: LocalDate, hour: Int, minute: Int, fallbackMinutesAgo: Long = 30L): Long {
            val target = LocalDateTime(date.year, date.month, date.day, hour, minute)
                .toInstant(zone)
                .toEpochMilliseconds()
            return if (date == today && target > nowMillis) {
                (nowMillis - fallbackMinutesAgo * 60_000L).coerceAtLeast(
                    date.atStartOfDayIn(zone).toEpochMilliseconds() + 60_000L
                )
            } else {
                target
            }
        }

        fun insertAttendance(
            id: String,
            studentId: String,
            date: LocalDate,
            inHour: Int,
            inMinute: Int,
            outHour: Int?,
            outMinute: Int?,
            notes: String = ""
        ) {
            val checkInMs = dayMillis(date, inHour, inMinute, fallbackMinutesAgo = 95L)
            val checkOutMs = if (outHour != null && outMinute != null) {
                val rawOut = dayMillis(date, outHour, outMinute, fallbackMinutesAgo = 15L)
                maxOf(rawOut, checkInMs + 20 * 60_000L)
            } else {
                null
            }
            conn.prepare(
                """
                INSERT INTO $TABLE_ATTENDANCE (
                    $COL_ID, $COL_STUDENT_ID, $COL_DATE_ISO, $COL_CHECK_IN_MS, $COL_CHECK_OUT_MS, $COL_NOTES
                ) VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { stmt ->
                stmt.bindText(1, id)
                stmt.bindText(2, studentId)
                stmt.bindText(3, date.toString())
                stmt.bindLong(4, checkInMs)
                if (checkOutMs != null) stmt.bindLong(5, checkOutMs) else stmt.bindNull(5)
                stmt.bindText(6, notes)
                stmt.step()
            }
        }

        fun insertReport(
            id: String,
            studentId: String,
            date: LocalDate,
            title: String,
            summary: String,
            hours: Double,
            blockers: String,
            status: ReviewStatus,
            feedback: String = "",
            reviewer: String? = null
        ) {
            val submitted = dayMillis(date, 16, 45, fallbackMinutesAgo = 12L)
            val reviewed = if (status != ReviewStatus.PENDING) submitted + 25 * 60_000L else null
            conn.prepare(
                """
                INSERT INTO $TABLE_TASK_REPORTS (
                    $COL_ID, $COL_STUDENT_ID, $COL_DATE_ISO, $COL_TITLE, $COL_SUMMARY,
                    $COL_HOURS_SPENT, $COL_BLOCKERS, $COL_SUBMITTED_AT_MS, $COL_UPDATED_AT_MS,
                    $COL_REVIEW_STATUS, $COL_ADMIN_FEEDBACK, $COL_REVIEWED_AT_MS, $COL_REVIEWED_BY_NAME
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { stmt ->
                stmt.bindText(1, id)
                stmt.bindText(2, studentId)
                stmt.bindText(3, date.toString())
                stmt.bindText(4, title)
                stmt.bindText(5, summary)
                stmt.bindDouble(6, hours)
                stmt.bindText(7, blockers)
                stmt.bindLong(8, submitted)
                stmt.bindLong(9, submitted)
                stmt.bindText(10, status.name)
                stmt.bindText(11, feedback)
                if (reviewed != null) stmt.bindLong(12, reviewed) else stmt.bindNull(12)
                if (reviewer != null) stmt.bindText(13, reviewer) else stmt.bindNull(13)
                stmt.step()
            }
        }

        insertAttendance("att-today-2", "stu-2", today, 8, 54, null, null, "On campus - Lab B")
        insertAttendance("att-today-3", "stu-3", today, 9, 2, 16, 40, "Completed sprint demo")
        insertAttendance("att-today-4", "stu-4", today, 9, 18, null, null, "Data engineering workshop")

        insertReport(
            id = "rep-today-2",
            studentId = "stu-2",
            date = today,
            title = "REST API pagination & unit tests",
            summary = "Implemented cursor pagination on the student endpoint and added 12 JUnit test cases covering edge states.",
            hours = 6.0,
            blockers = "Waiting for staging DB snapshot update.",
            status = ReviewStatus.PENDING
        )
        insertReport(
            id = "rep-today-3",
            studentId = "stu-3",
            date = today,
            title = "Offline cache sync prototype",
            summary = "Built local repository caching layer, verified persistence across restarts, and presented demo to lab mentor.",
            hours = 7.5,
            blockers = "None",
            status = ReviewStatus.APPROVED,
            feedback = "Clean architecture and thorough validation.",
            reviewer = "Dr. Elena Vance"
        )

        val d1 = today.minus(1, DateTimeUnit.DAY)
        val d2 = today.minus(2, DateTimeUnit.DAY)
        val d3 = today.minus(3, DateTimeUnit.DAY)
        val d4 = today.minus(4, DateTimeUnit.DAY)

        insertAttendance("att-d1-1", "stu-1", d1, 9, 4, 17, 12, "Android Compose lab")
        insertAttendance("att-d1-2", "stu-2", d1, 8, 58, 17, 5)
        insertAttendance("att-d1-3", "stu-3", d1, 9, 10, 16, 55)
        insertAttendance("att-d1-4", "stu-4", d1, 9, 22, 17, 30)
        insertAttendance("att-d1-6", "stu-6", d1, 9, 15, 16, 48)

        insertReport(
            id = "rep-d1-1",
            studentId = "stu-1",
            date = d1,
            title = "SQLite schema & login validation",
            summary = "Created local SQLite tables for users, attendance, and task reports with PBKDF2 password hashing and form validation.",
            hours = 6.5,
            blockers = "None",
            status = ReviewStatus.PENDING
        )
        insertReport(
            id = "rep-d1-6",
            studentId = "stu-6",
            date = d1,
            title = "Vision model inference benchmark",
            summary = "Ran quantized TFLite model on test image batch and recorded average memory usage.",
            hours = 5.0,
            blockers = "Need comparison against baseline FP16 model.",
            status = ReviewStatus.NEEDS_REVISION,
            feedback = "Please attach exact p95 latency numbers in ms and compare with the baseline run.",
            reviewer = "Dr. Elena Vance"
        )

        insertAttendance("att-d2-2", "stu-2", d2, 8, 51, 17, 8)
        insertAttendance("att-d2-3", "stu-3", d2, 9, 6, 17, 20)
        insertAttendance("att-d2-4", "stu-4", d2, 9, 14, 16, 52)
        insertAttendance("att-d2-5", "stu-5", d2, 9, 30, 17, 15)
        insertAttendance("att-d2-6", "stu-6", d2, 9, 8, 17, 2)

        insertReport(
            id = "rep-d2-2",
            studentId = "stu-2",
            date = d2,
            title = "Database indexing & query tuning",
            summary = "Added composite indexes on date and student columns; query latency dropped from 42ms to 6ms.",
            hours = 7.0,
            blockers = "None",
            status = ReviewStatus.APPROVED,
            feedback = "Great measurable improvement.",
            reviewer = "Dr. Elena Vance"
        )

        insertAttendance("att-d3-1", "stu-1", d3, 8, 57, 17, 18)
        insertAttendance("att-d3-2", "stu-2", d3, 9, 3, 17, 10)
        insertAttendance("att-d3-5", "stu-5", d3, 9, 12, 16, 50)
        insertAttendance("att-d4-1", "stu-1", d4, 9, 1, 17, 4)
        insertAttendance("att-d4-3", "stu-3", d4, 8, 55, 17, 22)

        insertReport(
            id = "rep-d3-1",
            studentId = "stu-1",
            date = d3,
            title = "Material 3 accessible color tokens",
            summary = "Defined high-contrast semantic colors for Present vs Absent pills and tested legibility across light and dark modes.",
            hours = 6.0,
            blockers = "None",
            status = ReviewStatus.APPROVED,
            feedback = "Excellent accessibility contrast ratios.",
            reviewer = "Dr. Elena Vance"
        )
        insertReport(
            id = "rep-d4-1",
            studentId = "stu-1",
            date = d4,
            title = "Navigation & portal flow wireframe",
            summary = "Mapped separate login flows for students and admins plus interactive dashboard navigation.",
            hours = 5.5,
            blockers = "None",
            status = ReviewStatus.APPROVED,
            feedback = "Clear separation between Student and Admin portals.",
            reviewer = "Dr. Elena Vance"
        )
    }

    private data class SeedUser(
        val id: String,
        val username: String,
        val passwordHash: String,
        val role: UserRole,
        val fullName: String,
        val rollNumber: String,
        val department: String,
        val email: String
    )

    companion object {
        const val DATABASE_NAME = "attendtrack.db"
        const val DATABASE_VERSION = 1

        const val TABLE_USERS = "users"
        const val TABLE_ATTENDANCE = "attendance_records"
        const val TABLE_TASK_REPORTS = "task_reports"

        const val COL_ID = "id"
        const val COL_USERNAME = "username"
        const val COL_PASSWORD_HASH = "password_hash"
        const val COL_ROLE = "role"
        const val COL_FULL_NAME = "full_name"
        const val COL_ROLL_NUMBER = "roll_number"
        const val COL_DEPARTMENT = "department"
        const val COL_EMAIL = "email"
        const val COL_CREATED_AT_MS = "created_at_ms"

        const val COL_STUDENT_ID = "student_id"
        const val COL_DATE_ISO = "date_iso"
        const val COL_CHECK_IN_MS = "check_in_ms"
        const val COL_CHECK_OUT_MS = "check_out_ms"
        const val COL_NOTES = "notes"

        const val COL_TITLE = "title"
        const val COL_SUMMARY = "summary"
        const val COL_HOURS_SPENT = "hours_spent"
        const val COL_BLOCKERS = "blockers"
        const val COL_SUBMITTED_AT_MS = "submitted_at_ms"
        const val COL_UPDATED_AT_MS = "updated_at_ms"
        const val COL_REVIEW_STATUS = "review_status"
        const val COL_ADMIN_FEEDBACK = "admin_feedback"
        const val COL_REVIEWED_AT_MS = "reviewed_at_ms"
        const val COL_REVIEWED_BY_NAME = "reviewed_by_name"
    }
}
