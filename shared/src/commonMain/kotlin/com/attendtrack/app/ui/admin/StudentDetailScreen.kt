package com.attendtrack.app.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.attendtrack.app.model.AttendanceRecord
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.StudentHistoryEntry
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.model.UserAccount
import com.attendtrack.app.ui.components.AttendanceStatusPill
import com.attendtrack.app.ui.components.EmptyStateCard
import com.attendtrack.app.ui.components.ReviewStatusPill
import com.attendtrack.app.ui.components.SectionHeader
import com.attendtrack.app.ui.components.SummaryMetricCard
import com.attendtrack.app.ui.components.TimestampDetailBlock
import com.attendtrack.app.ui.components.UserAvatar
import com.attendtrack.app.ui.theme.LocalStatusColors
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_arrow_back
import com.attendtrack.shared.generated.resources.ic_assignment
import com.attendtrack.shared.generated.resources.ic_cancel
import com.attendtrack.shared.generated.resources.ic_check_circle
import com.attendtrack.shared.generated.resources.ic_edit
import com.attendtrack.shared.generated.resources.ic_history
import com.attendtrack.shared.generated.resources.ic_schedule
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDetailScreen(
    studentId: String,
    viewModel: AdminViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adminUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detailState by remember(studentId) {
        viewModel.observeStudentDetail(studentId)
    }.collectAsStateWithLifecycle(initialValue = StudentDetailUiState())

    val statusColors = LocalStatusColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var reviewingTarget by remember { mutableStateOf<Pair<TaskReport, AttendanceRecord?>?>(null) }

    LaunchedEffect(adminUiState.actionMessage, adminUiState.errorMessage) {
        val message = adminUiState.actionMessage ?: adminUiState.errorMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(detailState.student?.fullName ?: "Student Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_arrow_back),
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        val student = detailState.student
        if (student == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    StudentProfileBanner(student = student)
                }

                item {
                    val total = detailState.history.size
                    val rate = if (total == 0) 0 else (detailState.presentCount * 100) / total
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryMetricCard(
                            title = "Present",
                            value = detailState.presentCount.toString(),
                            subtitle = "days",
                            backgroundColor = statusColors.presentBg,
                            contentColor = statusColors.presentFg,
                            borderColor = statusColors.presentBorder,
                            icon = Res.drawable.ic_check_circle,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricCard(
                            title = "Absent",
                            value = detailState.absentCount.toString(),
                            subtitle = "days",
                            backgroundColor = statusColors.absentBg,
                            contentColor = statusColors.absentFg,
                            borderColor = statusColors.absentBorder,
                            icon = Res.drawable.ic_cancel,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricCard(
                            title = "Rate",
                            value = "$rate%",
                            subtitle = "${detailState.reports.size} reports",
                            backgroundColor = statusColors.infoBg,
                            contentColor = statusColors.infoFg,
                            borderColor = statusColors.cardBorder,
                            icon = Res.drawable.ic_assignment,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(
                        title = "Attendance & Daily Task Log",
                        trailing = "${detailState.history.size} days"
                    )
                }

                if (detailState.history.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Res.drawable.ic_history,
                            title = "No history available",
                            message = "This student has no recorded attendance logs yet."
                        )
                    }
                } else {
                    items(detailState.history, key = { it.dateIso }) { entry ->
                        StudentDetailDayCard(
                            entry = entry,
                            onReviewReport = { report ->
                                reviewingTarget = report to entry.attendanceRecord
                            }
                        )
                    }
                }
            }
        }
    }

    val currentStudent = detailState.student
    reviewingTarget?.let { (report, attendance) ->
        if (currentStudent != null) {
            ReviewReportSheet(
                report = report,
                student = currentStudent,
                attendance = attendance,
                isSaving = adminUiState.isMutating,
                onDismiss = { reviewingTarget = null },
                onSaveReview = { status, feedback ->
                    viewModel.reviewReport(
                        reportId = report.id,
                        status = status,
                        feedback = feedback,
                        onDone = { reviewingTarget = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun StudentProfileBanner(student: UserAccount) {
    val statusColors = LocalStatusColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            UserAvatar(
                initials = student.initials,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 54.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = student.fullName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${student.rollNumber} • ${student.department}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "@${student.username} • ${student.email}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StudentDetailDayCard(
    entry: StudentHistoryEntry,
    onReviewReport: (TaskReport) -> Unit
) {
    val statusColors = LocalStatusColors.current
    val record = entry.attendanceRecord
    val report = entry.taskReport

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
                Text(
                    text = DateTimeFormats.formatIsoDate(entry.dateIso),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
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
            } else {
                Text(
                    text = "Absent — no check-in or check-out recorded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.absentFg
                )
            }

            if (report != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, statusColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = report.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            ReviewStatusPill(status = report.reviewStatus)
                        }
                        Text(
                            text = report.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Hours: ${report.hoursSpent}h",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (report.adminFeedback.isNotBlank()) {
                            Text(
                                text = "Feedback: ${report.adminFeedback}",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.infoFg
                            )
                        }
                        Button(
                            onClick = { onReviewReport(report) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (report.reviewStatus == ReviewStatus.PENDING) "Review Report"
                                else "Update Review"
                            )
                        }
                    }
                }
            }
        }
    }
}
