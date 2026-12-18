package com.attendtrack.app.ui.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.attendtrack.app.model.DateTimeFormats
import com.attendtrack.app.model.TaskReport

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskReportEditorSheet(
    dateIso: String,
    existingReport: TaskReport?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, summary: String, hoursSpent: Double, blockers: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existingReport, dateIso) { mutableStateOf(existingReport?.title.orEmpty()) }
    var summary by remember(existingReport, dateIso) { mutableStateOf(existingReport?.summary.orEmpty()) }
    var hoursText by remember(existingReport, dateIso) {
        mutableStateOf(existingReport?.hoursSpent?.toString() ?: "6.0")
    }
    var blockers by remember(existingReport, dateIso) { mutableStateOf(existingReport?.blockers.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingReport == null) "Submit Task Report" else "Update Task Report",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = DateTimeFormats.formatIsoDate(dateIso),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    localError = null
                },
                label = { Text("Task Title / Focus Area*") },
                placeholder = { Text("e.g. Implemented attendance API & unit tests") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = summary,
                onValueChange = {
                    summary = it
                    localError = null
                },
                label = { Text("Work Completed Today*") },
                placeholder = { Text("Summarize what you completed, key progress, or milestones...") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Hours Spent",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("2.0", "4.0", "6.0", "7.5", "8.0").forEach { preset ->
                    FilterChip(
                        selected = hoursText == preset,
                        onClick = {
                            hoursText = preset
                            localError = null
                        },
                        label = { Text("${preset}h") }
                    )
                }
            }

            OutlinedTextField(
                value = hoursText,
                onValueChange = {
                    hoursText = it
                    localError = null
                },
                label = { Text("Custom Hours (0.5 - 24)*") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = blockers,
                onValueChange = { blockers = it },
                label = { Text("Blockers or Notes for Admin (Optional)") },
                placeholder = { Text("Any questions, blockers, or next-step notes") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!localError.isNullOrBlank()) {
                Text(
                    text = localError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        val parsedHours = hoursText.trim().toDoubleOrNull()
                        when {
                            title.isBlank() -> localError = "Please enter a task title."
                            summary.isBlank() -> localError = "Please summarize your work."
                            parsedHours == null || parsedHours < 0.5 || parsedHours > 24.0 -> {
                                localError = "Please enter hours between 0.5 and 24."
                            }
                            else -> onSave(title.trim(), summary.trim(), parsedHours, blockers.trim())
                        }
                    },
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                ) {
                    Text(
                        text = when {
                            isSaving -> "Saving..."
                            existingReport == null -> "Submit Report"
                            else -> "Update Report"
                        }
                    )
                }
            }
        }
    }
}
