package com.attendtrack.app.ui.admin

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.ReviewStatus
import com.attendtrack.app.model.TaskReportWithStudent
import com.attendtrack.app.ui.components.EmptyStateCard
import com.attendtrack.app.ui.components.ReviewStatusPill
import com.attendtrack.app.ui.components.SectionHeader
import com.attendtrack.app.ui.components.UserAvatar
import com.attendtrack.app.ui.theme.LocalStatusColors
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_assignment
import com.attendtrack.shared.generated.resources.ic_edit
import com.attendtrack.shared.generated.resources.ic_search
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminReportsTab(
    uiState: AdminUiState,
    onReviewReport: (TaskReportWithStudent) -> Unit,
    onStudentClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by rememberSaveable { mutableStateOf<ReviewStatus?>(null) }
    var onlySelectedDate by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val dateFiltered = remember(uiState.allReports, onlySelectedDate, uiState.selectedDateIso) {
        if (onlySelectedDate) {
            uiState.allReports.filter { it.report.dateIso == uiState.selectedDateIso }
        } else {
            uiState.allReports
        }
    }

    val filteredReports = remember(dateFiltered, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        dateFiltered.filter { item ->
            val matchesStatus = statusFilter == null || item.report.reviewStatus == statusFilter
            val matchesSearch = q.isEmpty() ||
                item.student.fullName.lowercase().contains(q) ||
                item.student.rollNumber.lowercase().contains(q) ||
                item.report.title.lowercase().contains(q) ||
                item.report.summary.lowercase().contains(q)
            matchesStatus && matchesSearch
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search reports by student or topic...") },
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
                        selected = !onlySelectedDate,
                        onClick = { onlySelectedDate = false },
                        label = { Text("All Dates") }
                    )
                    FilterChip(
                        selected = onlySelectedDate,
                        onClick = { onlySelectedDate = true },
                        label = {
                            Text(
                                if (uiState.selectedDateIso == uiState.todayIso) "Today Only"
                                else DateTimeFormats.formatIsoDate(uiState.selectedDateIso, compact = true)
                            )
                        }
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${dateFiltered.size})") }
                    )
                    ReviewStatus.entries.forEach { status ->
                        val count = dateFiltered.count { it.report.reviewStatus == status }
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { statusFilter = status },
                            label = { Text("${status.label} ($count)") }
                        )
                    }
                }

                SectionHeader(
                    title = "Submitted Task Reports",
                    trailing = "${filteredReports.size} shown"
                )
            }
        }

        if (filteredReports.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Res.drawable.ic_assignment,
                    title = "No matching task reports",
                    message = "Try clearing filters or selecting All Dates to view submitted student reports."
                )
            }
        } else {
            items(filteredReports, key = { it.report.id }) { item ->
                AdminTaskReportCard(
                    item = item,
                    onReviewClick = { onReviewReport(item) },
                    onStudentClick = { onStudentClick(item.student.id) }
                )
            }
        }
    }
}

@Composable
private fun AdminTaskReportCard(
    item: TaskReportWithStudent,
    onReviewClick: () -> Unit,
    onStudentClick: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    val report = item.report
    val student = item.student
    val att = item.attendanceRecord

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UserAvatar(
                    initials = student.initials,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    size = 40.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${student.rollNumber} • ${DateTimeFormats.formatIsoDate(report.dateIso, compact = true)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ReviewStatusPill(status = report.reviewStatus)
            }

            Text(
                text = report.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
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
                    text = "Hours: ${report.hoursSpent}h",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (att != null) {
                        "In: ${DateTimeFormats.formatTime(att.checkInEpochMillis)} · Out: ${DateTimeFormats.formatTime(att.checkOutEpochMillis)}"
                    } else {
                        "Absent on report date"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (att != null) statusColors.presentFg else statusColors.absentFg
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColors.infoBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Review Note (${report.reviewedByName ?: "Admin"})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = statusColors.infoFg
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = report.adminFeedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColors.infoFg
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onStudentClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Student Log")
                }
                Button(
                    onClick = onReviewClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_edit),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (report.reviewStatus == ReviewStatus.PENDING) "Review" else "Update Review")
                }
            }
        }
    }
}
