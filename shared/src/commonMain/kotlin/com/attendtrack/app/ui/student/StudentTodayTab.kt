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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.ui.components.AttendanceStatusPill
import com.attendtrack.app.ui.components.ReviewStatusPill
import com.attendtrack.app.ui.components.StatusPill
import com.attendtrack.app.ui.components.TimestampDetailBlock
import com.attendtrack.app.ui.theme.LocalStatusColors
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_add
import com.attendtrack.shared.generated.resources.ic_assignment
import com.attendtrack.shared.generated.resources.ic_check_circle
import com.attendtrack.shared.generated.resources.ic_edit
import com.attendtrack.shared.generated.resources.ic_logout
import com.attendtrack.shared.generated.resources.ic_schedule
import org.jetbrains.compose.resources.painterResource

@Composable
fun StudentTodayTab(
    uiState: StudentUiState,
    onCheckIn: (String) -> Unit,
    onCheckOut: (String) -> Unit,
    onOpenReportEditor: (TaskReport?) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current
    val todayAtt = uiState.todayAttendance
    val todayReport = uiState.todayReport

    var attendanceNote by rememberSaveable { mutableStateOf("") }
    var showCheckOutConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = DateTimeFormats.formatIsoDate(uiState.todayIso),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Welcome back, ${uiState.student?.fullName ?: "Student"}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Today's Check-In / Check-Out Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, statusColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Attendance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val pillLabel = when {
                            todayAtt == null -> "Absent · Not Checked In"
                            todayAtt.isCheckedOut -> "Present · Completed"
                            else -> "Present · Checked In"
                        }
                        AttendanceStatusPill(
                            isPresent = todayAtt != null,
                            labelOverride = pillLabel
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TimestampDetailBlock(
                            label = "Check-in Time",
                            value = DateTimeFormats.formatTime(todayAtt?.checkInEpochMillis),
                            icon = Res.drawable.ic_schedule,
                            accentColor = if (todayAtt != null) statusColors.presentFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TimestampDetailBlock(
                            label = "Check-out Time",
                            value = when {
                                todayAtt == null -> "—"
                                todayAtt.isCheckedOut -> DateTimeFormats.formatTime(todayAtt.checkOutEpochMillis)
                                else -> "Active session"
                            },
                            icon = Res.drawable.ic_schedule,
                            accentColor = if (todayAtt?.isCheckedOut == true) statusColors.presentFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (todayAtt != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Duration: ${DateTimeFormats.formatDuration(todayAtt.durationMinutes())}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (todayAtt.notes.isNotBlank()) {
                                Text(
                                    text = todayAtt.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (todayAtt == null || !todayAtt.isCheckedOut) {
                        OutlinedTextField(
                            value = attendanceNote,
                            onValueChange = { attendanceNote = it },
                            label = {
                                Text(
                                    if (todayAtt == null) "Check-in note (optional, e.g. Lab 3)"
                                    else "Check-out note (optional)"
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    when {
                        todayAtt == null -> {
                            Button(
                                enabled = !uiState.isMutating,
                                onClick = {
                                    onCheckIn(attendanceNote)
                                    attendanceNote = ""
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Icon(
                                    painter = painterResource(Res.drawable.ic_check_circle),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Check In for Today",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        !todayAtt.isCheckedOut -> {
                            Button(
                                enabled = !uiState.isMutating,
                                onClick = { showCheckOutConfirm = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Icon(
                                    painter = painterResource(Res.drawable.ic_logout),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Check Out for Today",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = statusColors.presentBg,
                                border = BorderStroke(1.dp, statusColors.presentBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(Res.drawable.ic_check_circle),
                                        contentDescription = null,
                                        tint = statusColors.presentFg,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Attendance logged for today (${DateTimeFormats.formatTime(todayAtt.checkInEpochMillis)} – ${DateTimeFormats.formatTime(todayAtt.checkOutEpochMillis)}).",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = statusColors.presentFg,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Today's Task Report Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, statusColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Task Report",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (todayReport != null) {
                            ReviewStatusPill(status = todayReport.reviewStatus)
                        } else {
                            StatusPill(
                                label = "Not Submitted",
                                icon = Res.drawable.ic_assignment,
                                backgroundColor = statusColors.pendingBg,
                                contentColor = statusColors.pendingFg,
                                borderColor = statusColors.pendingBorder
                            )
                        }
                    }

                    if (todayReport == null) {
                        Text(
                            text = "Document your progress, tasks completed, and hours spent for today. You can update your report anytime during the day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onOpenReportEditor(null) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Submit Today's Task Report")
                        }
                    } else {
                        Text(
                            text = todayReport.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = todayReport.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Hours: ${todayReport.hoursSpent}h",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Updated ${DateTimeFormats.formatTime(todayReport.updatedAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (todayReport.blockers.isNotBlank() && !todayReport.blockers.equals("None", ignoreCase = true)) {
                            Text(
                                text = "Blockers: ${todayReport.blockers}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (todayReport.adminFeedback.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = statusColors.infoBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Admin Feedback (${todayReport.reviewedByName ?: "Admin"})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColors.infoFg
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = todayReport.adminFeedback,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusColors.infoFg
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onOpenReportEditor(todayReport) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Update Today's Report")
                        }
                    }
                }
            }
        }
    }

    if (showCheckOutConfirm) {
        AlertDialog(
            onDismissRequest = { showCheckOutConfirm = false },
            title = { Text("Confirm Check Out") },
            text = {
                Text("Ready to record your check-out time for ${DateTimeFormats.formatIsoDate(uiState.todayIso)}?")
            },
            confirmButton = {
                Button(onClick = {
                    showCheckOutConfirm = false
                    onCheckOut(attendanceNote)
                    attendanceNote = ""
                }) {
                    Text("Check Out Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCheckOutConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
