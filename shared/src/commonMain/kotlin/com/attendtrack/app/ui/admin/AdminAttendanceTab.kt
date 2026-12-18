package com.attendtrack.app.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.StudentDailyStatus
import com.attendtrack.app.ui.components.AttendanceStatusPill
import com.attendtrack.app.ui.components.EmptyStateCard
import com.attendtrack.app.ui.components.ReviewStatusPill
import com.attendtrack.app.ui.components.SectionHeader
import com.attendtrack.app.ui.components.SummaryMetricCard
import com.attendtrack.app.ui.components.TimestampDetailBlock
import com.attendtrack.app.ui.components.UserAvatar
import com.attendtrack.app.ui.theme.LocalStatusColors
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_calendar
import com.attendtrack.shared.generated.resources.ic_cancel
import com.attendtrack.shared.generated.resources.ic_check_circle
import com.attendtrack.shared.generated.resources.ic_chevron_left
import com.attendtrack.shared.generated.resources.ic_chevron_right
import com.attendtrack.shared.generated.resources.ic_group
import com.attendtrack.shared.generated.resources.ic_schedule
import com.attendtrack.shared.generated.resources.ic_search
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalTime::class)
@Composable
fun AdminAttendanceTab(
    uiState: AdminUiState,
    onSelectDate: (String) -> Unit,
    onStepDate: (Long) -> Unit,
    onJumpToToday: () -> Unit,
    onStudentClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current
    val summary = uiState.dailySummary ?: return

    var filter by rememberSaveable { mutableStateOf(AttendanceFilter.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val isToday = uiState.selectedDateIso == uiState.todayIso

    val visibleStudents = remember(summary.studentStatuses, filter, searchQuery) {
        val query = searchQuery.trim().lowercase()
        summary.studentStatuses.filter { item ->
            val matchesFilter = when (filter) {
                AttendanceFilter.ALL -> true
                AttendanceFilter.PRESENT -> item.isPresent
                AttendanceFilter.ABSENT -> !item.isPresent
            }
            val matchesQuery = query.isEmpty() ||
                item.student.fullName.lowercase().contains(query) ||
                item.student.rollNumber.lowercase().contains(query) ||
                item.student.department.lowercase().contains(query)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Date Navigation Bar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, statusColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { onStepDate(-1) }) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_chevron_left),
                            contentDescription = "Previous day"
                        )
                    }

                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_calendar),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = buildString {
                                    if (isToday) append("Today • ")
                                    append(DateTimeFormats.formatIsoDate(uiState.selectedDateIso, compact = true))
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isToday) {
                            TextButton(onClick = onJumpToToday) {
                                Text("Today")
                            }
                        }
                        IconButton(
                            onClick = { onStepDate(1) },
                            enabled = !isToday
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_chevron_right),
                                contentDescription = "Next day"
                            )
                        }
                    }
                }
            }
        }

        // Present vs Absent Summary Cards + Progress Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricCard(
                        title = "Total",
                        value = summary.totalStudents.toString(),
                        subtitle = "enrolled",
                        backgroundColor = statusColors.infoBg,
                        contentColor = statusColors.infoFg,
                        borderColor = statusColors.cardBorder,
                        icon = Res.drawable.ic_group,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "Present",
                        value = summary.presentCount.toString(),
                        subtitle = if (summary.totalStudents > 0) {
                            "${(summary.presentCount * 100) / summary.totalStudents}% rate"
                        } else "0%",
                        backgroundColor = statusColors.presentBg,
                        contentColor = statusColors.presentFg,
                        borderColor = statusColors.presentBorder,
                        icon = Res.drawable.ic_check_circle,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "Absent",
                        value = summary.absentCount.toString(),
                        subtitle = if (summary.absentCount == 1) "student" else "students",
                        backgroundColor = statusColors.absentBg,
                        contentColor = statusColors.absentFg,
                        borderColor = statusColors.absentBorder,
                        icon = Res.drawable.ic_cancel,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Visual Present vs Absent ratio bar
                val presentRatio = if (summary.totalStudents == 0) 0f
                else summary.presentCount.toFloat() / summary.totalStudents.toFloat()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, statusColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Daily Attendance Breakdown",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${summary.submittedReportsCount} task reports submitted",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(statusColors.absentBorder.copy(alpha = 0.45f))
                        ) {
                            if (presentRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(presentRatio)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(50))
                                        .background(statusColors.presentFg)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by student name, ID, or department...") },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(Res.drawable.ic_search),
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filter == AttendanceFilter.ALL,
                        onClick = { filter = AttendanceFilter.ALL },
                        label = { Text("All (${summary.totalStudents})") }
                    )
                    FilterChip(
                        selected = filter == AttendanceFilter.PRESENT,
                        onClick = { filter = AttendanceFilter.PRESENT },
                        label = { Text("Present (${summary.presentCount})") }
                    )
                    FilterChip(
                        selected = filter == AttendanceFilter.ABSENT,
                        onClick = { filter = AttendanceFilter.ABSENT },
                        label = { Text("Absent (${summary.absentCount})") }
                    )
                }

                SectionHeader(
                    title = "Student Roster",
                    trailing = "${visibleStudents.size} shown"
                )
            }
        }

        if (visibleStudents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Res.drawable.ic_group,
                    title = "No matching students",
                    message = "Adjust your search query or attendance filter to view students."
                )
            }
        } else {
            items(visibleStudents, key = { it.student.id }) { status ->
                AdminStudentDailyCard(
                    status = status,
                    onClick = { onStudentClick(status.student.id) }
                )
            }
        }
    }

    if (showDatePicker) {
        val todayUtcMillis = remember(uiState.todayIso) {
            LocalDate.parse(uiState.todayIso).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        }
        val initialMillis = remember(uiState.selectedDateIso) {
            LocalDate.parse(uiState.selectedDateIso).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= todayUtcMillis
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val pickedDate = Instant.fromEpochMilliseconds(millis)
                            .toLocalDateTime(TimeZone.UTC)
                            .date
                        onSelectDate(pickedDate.toString())
                    }
                    showDatePicker = false
                }) {
                    Text("View Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun AdminStudentDailyCard(
    status: StudentDailyStatus,
    onClick: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    val student = status.student
    val record = status.attendanceRecord
    val report = status.taskReport

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserAvatar(
                    initials = student.initials,
                    containerColor = if (status.isPresent) statusColors.presentBg else statusColors.absentBg,
                    contentColor = if (status.isPresent) statusColors.presentFg else statusColors.absentFg
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${student.rollNumber} • ${student.department}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AttendanceStatusPill(isPresent = status.isPresent)
            }

            if (record != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimestampDetailBlock(
                        label = "Checked In",
                        value = DateTimeFormats.formatTime(record.checkInEpochMillis),
                        icon = Res.drawable.ic_schedule,
                        accentColor = statusColors.presentFg,
                        modifier = Modifier.weight(1f)
                    )
                    TimestampDetailBlock(
                        label = "Checked Out",
                        value = if (record.isCheckedOut) {
                            DateTimeFormats.formatTime(record.checkOutEpochMillis)
                        } else {
                            "Not checked out"
                        },
                        icon = Res.drawable.ic_schedule,
                        accentColor = if (record.isCheckedOut) statusColors.presentFg else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColors.absentBg.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No check-in or check-out recorded on this date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.absentFg,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (report != null) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReviewStatusPill(status = report.reviewStatus)
                        Text(
                            text = report.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "No task report submitted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Details ›",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
