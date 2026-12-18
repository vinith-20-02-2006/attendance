package com.attendtrack.app.ui.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.TaskReport
import com.attendtrack.app.ui.components.EmptyStateCard
import com.attendtrack.app.ui.components.ReviewStatusPill
import com.attendtrack.app.ui.components.SectionHeader
import com.attendtrack.app.ui.theme.LocalStatusColors
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_add
import com.attendtrack.shared.generated.resources.ic_assignment
import com.attendtrack.shared.generated.resources.ic_edit
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentReportsTab(
    uiState: StudentUiState,
    onOpenReportEditor: (dateIso: String, existing: TaskReport?) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by rememberSaveable { mutableStateOf<ReviewStatus?>(null) }
    val filteredReports = if (selectedFilter == null) {
        uiState.reports
    } else {
        uiState.reports.filter { it.reviewStatus == selectedFilter }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.todayReport == null) {
            item {
                Button(
                    onClick = { onOpenReportEditor(uiState.todayIso, null) },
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
            }
        }

        item {
            SectionHeader(
                title = "Your Task Reports",
                trailing = "${filteredReports.size} shown"
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All (${uiState.reports.size})") }
                )
                ReviewStatus.entries.forEach { status ->
                    val count = uiState.reports.count { it.reviewStatus == status }
                    FilterChip(
                        selected = selectedFilter == status,
                        onClick = { selectedFilter = status },
                        label = { Text("${status.label} ($count)") }
                    )
                }
            }
        }

        if (filteredReports.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Res.drawable.ic_assignment,
                    title = "No task reports found",
                    message = if (selectedFilter == null) {
                        "Submit your daily task report to track progress and receive admin feedback."
                    } else {
                        "No reports match the selected status filter."
                    }
                )
            }
        } else {
            items(filteredReports, key = { it.id }) { report ->
                StudentReportCard(
                    report = report,
                    isToday = report.dateIso == uiState.todayIso,
                    canEdit = report.dateIso == uiState.todayIso || report.reviewStatus == ReviewStatus.NEEDS_REVISION,
                    onEdit = { onOpenReportEditor(report.dateIso, report) }
                )
            }
        }
    }
}

@Composable
private fun StudentReportCard(
    report: TaskReport,
    isToday: Boolean,
    canEdit: Boolean,
    onEdit: () -> Unit
) {
    val statusColors = LocalStatusColors.current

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
                    text = buildString {
                        append(DateTimeFormats.formatIsoDate(report.dateIso))
                        if (isToday) append(" • Today")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                ReviewStatusPill(status = report.reviewStatus)
            }

            Text(
                text = report.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = report.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Hours logged: ${report.hoursSpent}h",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Updated ${DateTimeFormats.formatDateTime(report.updatedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (report.blockers.isNotBlank() && !report.blockers.equals("None", ignoreCase = true)) {
                Text(
                    text = "Blockers: ${report.blockers}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (report.adminFeedback.isNotBlank()) {
                val feedbackBg = if (report.reviewStatus == ReviewStatus.NEEDS_REVISION) {
                    statusColors.revisionBg
                } else {
                    statusColors.infoBg
                }
                val feedbackFg = if (report.reviewStatus == ReviewStatus.NEEDS_REVISION) {
                    statusColors.revisionFg
                } else {
                    statusColors.infoFg
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = feedbackBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Admin Review (${report.reviewedByName ?: "Admin"})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = feedbackFg
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = report.adminFeedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = feedbackFg
                        )
                    }
                }
            }

            if (canEdit) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_edit),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (report.reviewStatus == ReviewStatus.NEEDS_REVISION) "Revise & Resubmit"
                        else "Update Report"
                    )
                }
            }
        }
    }
}
