package com.attendtrack.app.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

enum class UserRole {
    STUDENT,
    ADMIN
}

enum class ReviewStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    NEEDS_REVISION("Needs Revision")
}

data class UserAccount(
    val id: String,
    val username: String,
    val role: UserRole,
    val fullName: String,
    val rollNumber: String,
    val department: String,
    val email: String,
    val createdAtMillis: Long
) {
    val initials: String
        get() = fullName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { username.take(2).uppercase() }
}

data class AttendanceRecord(
    val id: String,
    val studentId: String,
    val dateIso: String,
    val checkInEpochMillis: Long,
    val checkOutEpochMillis: Long?,
    val notes: String = ""
) {
    val isCheckedOut: Boolean get() = checkOutEpochMillis != null

    fun durationMinutes(): Long? {
        val outMillis = checkOutEpochMillis ?: return null
        return ((outMillis - checkInEpochMillis) / 60_000L).coerceAtLeast(0L)
    }
}

data class TaskReport(
    val id: String,
    val studentId: String,
    val dateIso: String,
    val title: String,
    val summary: String,
    val hoursSpent: Double,
    val blockers: String,
    val submittedAtMillis: Long,
    val updatedAtMillis: Long,
    val reviewStatus: ReviewStatus,
    val adminFeedback: String,
    val reviewedAtMillis: Long?,
    val reviewedByName: String?
)

data class StudentDailyStatus(
    val student: UserAccount,
    val dateIso: String,
    val attendanceRecord: AttendanceRecord?,
    val taskReport: TaskReport?
) {
    val isPresent: Boolean get() = attendanceRecord != null
}

data class TaskReportWithStudent(
    val report: TaskReport,
    val student: UserAccount,
    val attendanceRecord: AttendanceRecord?
)

data class AdminDailySummary(
    val dateIso: String,
    val totalStudents: Int,
    val presentCount: Int,
    val absentCount: Int,
    val submittedReportsCount: Int,
    val pendingReviewsCount: Int,
    val studentStatuses: List<StudentDailyStatus>
)

data class StudentHistoryEntry(
    val dateIso: String,
    val attendanceRecord: AttendanceRecord?,
    val taskReport: TaskReport?
) {
    val isPresent: Boolean get() = attendanceRecord != null
}

@OptIn(ExperimentalTime::class)
object DateTimeFormats {
    fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

    fun todayDate(): LocalDate =
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    fun todayIso(): String = todayDate().toString()

    fun formatTime(epochMillis: Long?): String {
        if (epochMillis == null) return "—"
        val dt = Instant.fromEpochMilliseconds(epochMillis)
            .toLocalDateTime(TimeZone.currentSystemDefault())
        return format12HourTime(dt)
    }

    fun formatDateTime(epochMillis: Long?): String {
        if (epochMillis == null) return "—"
        val dt = Instant.fromEpochMilliseconds(epochMillis)
            .toLocalDateTime(TimeZone.currentSystemDefault())
        return "${shortMonthName(dt.month)} ${dt.day}, ${format12HourTime(dt)}"
    }

    fun formatIsoDate(dateIso: String, compact: Boolean = false): String {
        return runCatching {
            val date = LocalDate.parse(dateIso)
            val month = shortMonthName(date.month)
            if (compact) {
                "$month ${date.day}, ${date.year}"
            } else {
                "${shortDayName(date.dayOfWeek)}, $month ${date.day}, ${date.year}"
            }
        }.getOrDefault(dateIso)
    }

    fun formatDuration(minutes: Long?): String {
        if (minutes == null) return "In progress"
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
            hrs > 0 -> "${hrs}h 0m"
            else -> "${mins}m"
        }
    }

    private fun format12HourTime(dt: LocalDateTime): String {
        val hour24 = dt.hour
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val hh = hour12.toString().padStart(2, '0')
        val mm = dt.minute.toString().padStart(2, '0')
        return "$hh:$mm $amPm"
    }

    private fun shortDayName(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    private fun shortMonthName(month: Month): String = when (month) {
        Month.JANUARY -> "Jan"
        Month.FEBRUARY -> "Feb"
        Month.MARCH -> "Mar"
        Month.APRIL -> "Apr"
        Month.MAY -> "May"
        Month.JUNE -> "Jun"
        Month.JULY -> "Jul"
        Month.AUGUST -> "Aug"
        Month.SEPTEMBER -> "Sep"
        Month.OCTOBER -> "Oct"
        Month.NOVEMBER -> "Nov"
        Month.DECEMBER -> "Dec"
    }
}
