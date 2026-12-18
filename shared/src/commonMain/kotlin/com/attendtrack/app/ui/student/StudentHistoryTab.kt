package com.attendtrack.app.ui.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.StudentHistoryEntry
import com.attendtrack.app.ui.components.AttendanceStatusPill
import com.attendtrack.app.ui.components.EmptyStateCard
import com.attendtrack.app.ui.components.ReviewStatusPill
import com.attendtrack.app.ui.components.SectionHeader
import com.attendtrack.app.ui.components.SummaryMetricCard
import com.attendtrack.app.ui.components.TimestampDetailBlock
import com.attendtrack.app.ui.theme.LocalStatusColors
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_calendar
import com.attendtrack.shared.generated.resources.ic_cancel
import com.attendtrack.shared.generated.resources.ic_check_circle
import com.attendtrack.shared.generated.resources.ic_history
import com.attendtrack.shared.generated.resources.ic_schedule

@Composable
fun StudentHistoryTab(
    uiState: StudentUiState,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryMetricCard(
                    title = "Present",
                    value = uiState.presentDaysCount.toString(),
                    subtitle = "days logged",
                    backgroundColor = statusColors.presentBg,
                    contentColor = statusColors.presentFg,
                    borderColor = statusColors.presentBorder,
                    icon = Res.drawable.ic_check_circle,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricCard(
                    title = "Absent",
                    value = uiState.absentDaysCount.toString(),
                    subtitle = "days missed",
                    backgroundColor = statusColors.absentBg,
                    contentColor = statusColors.absentFg,
                    borderColor = statusColors.absentBorder,
                    icon = Res.drawable.ic_cancel,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricCard(
                    title = "Rate",
                    value = "${uiState.attendancePercent}%",
                    subtitle = "${uiState.history.size} days",
                    backgroundColor = statusColors.infoBg,
                    contentColor = statusColors.infoFg,
                    borderColor = statusColors.cardBorder,
                    icon = Res.drawable.ic_calendar,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Check-In & Check-Out History",
                trailing = "${uiState.history.size} days"
            )
        }

        if (uiState.history.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Res.drawable.ic_history,
                    title = "No attendance records yet",
                    message = "Your daily check-ins and check-outs will appear here."
                )
            }
        } else {
            items(uiState.history, key = { it.dateIso }) { entry ->
                StudentHistoryRowCard(
                    entry = entry,
                    isToday = entry.dateIso == uiState.todayIso
                )
            }
        }
    }
}

@Composable
private fun StudentHistoryRowCard(
    entry: StudentHistoryEntry,
    isToday: Boolean
) {
    val statusColors = LocalStatusColors.current
    val record = entry.attendanceRecord

    Surface(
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(DateTimeFormats.formatIsoDate(entry.dateIso))
                            if (isToday) append(" (Today)")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (record != null) {
                        Text(
                            text = "Duration: ${DateTimeFormats.formatDuration(record.durationMinutes())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AttendanceStatusPill(isPresent = entry.isPresent)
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
                if (record.notes.isNotBlank()) {
                    Text(
                        text = "Note: ${record.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = if (isToday) "You have not checked in yet today." else "No attendance check-in recorded for this day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.absentFg
                )
            }

            val report = entry.taskReport
            if (report != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Report: ${report.title}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    ReviewStatusPill(status = report.reviewStatus)
                }
            }
        }
    }
}
