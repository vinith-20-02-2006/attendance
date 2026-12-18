package com.attendtrack.app.ui.student

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.attendtrack.app.model.TaskReport
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_assignment
import com.attendtrack.shared.generated.resources.ic_history
import com.attendtrack.shared.generated.resources.ic_home
import com.attendtrack.shared.generated.resources.ic_logout
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private enum class StudentTab(
    val label: String,
    val icon: DrawableResource
) {
    TODAY("Today", Res.drawable.ic_home),
    HISTORY("History", Res.drawable.ic_history),
    REPORTS("Reports", Res.drawable.ic_assignment)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDashboardScreen(
    viewModel: StudentViewModel,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(StudentTab.TODAY) }
    var editingTarget by remember { mutableStateOf<Pair<String, TaskReport?>?>(null) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.actionMessage, uiState.errorMessage) {
        val message = uiState.actionMessage ?: uiState.errorMessage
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
                title = {
                    Column {
                        Text(
                            text = uiState.student?.fullName ?: "Student Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = uiState.student?.let { "${it.rollNumber} • ${it.department}" }
                        if (!meta.isNullOrBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showLogoutConfirm = true }) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_logout),
                            contentDescription = "Log out"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                StudentTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                painter = painterResource(tab.icon),
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            when (selectedTab) {
                StudentTab.TODAY -> StudentTodayTab(
                    uiState = uiState,
                    onCheckIn = viewModel::checkIn,
                    onCheckOut = viewModel::checkOut,
                    onOpenReportEditor = { existing ->
                        editingTarget = uiState.todayIso to existing
                    },
                    modifier = Modifier.padding(innerPadding)
                )
                StudentTab.HISTORY -> StudentHistoryTab(
                    uiState = uiState,
                    modifier = Modifier.padding(innerPadding)
                )
                StudentTab.REPORTS -> StudentReportsTab(
                    uiState = uiState,
                    onOpenReportEditor = { dateIso, existing ->
                        editingTarget = dateIso to existing
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }

    editingTarget?.let { (dateIso, existing) ->
        TaskReportEditorSheet(
            dateIso = dateIso,
            existingReport = existing,
            isSaving = uiState.isMutating,
            onDismiss = { editingTarget = null },
            onSave = { title, summary, hoursSpent, blockers ->
                viewModel.saveTaskReport(
                    dateIso = dateIso,
                    title = title,
                    summary = summary,
                    hoursSpent = hoursSpent,
                    blockers = blockers,
                    onSaved = { editingTarget = null }
                )
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log Out") },
            text = { Text("Sign out of your student account?") },
            confirmButton = {
                Button(onClick = {
                    showLogoutConfirm = false
                    onLogout()
                }) {
                    Text("Log Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Stay Signed In")
                }
            }
        )
    }
}
