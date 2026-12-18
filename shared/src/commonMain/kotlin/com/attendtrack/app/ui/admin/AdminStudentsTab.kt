package com.attendtrack.app.ui.admin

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.attendtrack.app.model.StudentDailyStatus
import com.attendtrack.app.model.UserAccount
import com.attendtrack.app.ui.components.AttendanceStatusPill
import com.attendtrack.app.ui.components.EmptyStateCard
import com.attendtrack.app.ui.components.SectionHeader
import com.attendtrack.app.ui.components.UserAvatar
import com.attendtrack.app.ui.theme.LocalStatusColors
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_group
import com.attendtrack.shared.generated.resources.ic_search
import org.jetbrains.compose.resources.painterResource

@Composable
fun AdminStudentsTab(
    uiState: AdminUiState,
    onStudentClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val statusByStudent = remember(uiState.dailySummary) {
        uiState.dailySummary?.studentStatuses?.associateBy { it.student.id }.orEmpty()
    }

    val filteredStudents = remember(uiState.allStudents, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.allStudents
        } else {
            uiState.allStudents.filter { student ->
                student.fullName.lowercase().contains(q) ||
                    student.rollNumber.lowercase().contains(q) ||
                    student.department.lowercase().contains(q) ||
                    student.username.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search all students by name, roll ID, or dept...") },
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
            Spacer(modifier = Modifier.height(12.dp))
            SectionHeader(
                title = "All Students",
                trailing = "${filteredStudents.size} total"
            )
        }

        if (filteredStudents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Res.drawable.ic_group,
                    title = "No students found",
                    message = "Try a different search term or tap + Add Student to enroll someone new."
                )
            }
        } else {
            items(filteredStudents, key = { it.id }) { student ->
                StudentDirectoryRow(
                    student = student,
                    selectedDayStatus = statusByStudent[student.id],
                    selectedDateIso = uiState.selectedDateIso,
                    onClick = { onStudentClick(student.id) }
                )
            }
        }
    }
}

@Composable
private fun StudentDirectoryRow(
    student: UserAccount,
    selectedDayStatus: StudentDailyStatus?,
    selectedDateIso: String,
    onClick: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    val isPresent = selectedDayStatus?.isPresent == true
    val att = selectedDayStatus?.attendanceRecord

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatar(
                initials = student.initials,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
                Text(
                    text = if (att != null) {
                        "${DateTimeFormats.formatIsoDate(selectedDateIso, compact = true)}: In ${DateTimeFormats.formatTime(att.checkInEpochMillis)} · Out ${DateTimeFormats.formatTime(att.checkOutEpochMillis)}"
                    } else {
                        "Login: @${student.username} • ${student.email}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttendanceStatusPill(isPresent = isPresent)
                Text(
                    text = "History ›",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
