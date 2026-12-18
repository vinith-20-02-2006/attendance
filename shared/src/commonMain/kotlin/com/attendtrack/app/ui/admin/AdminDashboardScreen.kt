package com.attendtrack.app.ui.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import com.attendtrack.app.model.TaskReportWithStudent
import com.attendtrack.shared.generated.resources.Res
import com.attendtrack.shared.generated.resources.ic_assignment
import com.attendtrack.shared.generated.resources.ic_calendar
import com.attendtrack.shared.generated.resources.ic_group
import com.attendtrack.shared.generated.resources.ic_logout
import com.attendtrack.shared.generated.resources.ic_person_add
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private enum class AdminTab(
    val label: String,
    val icon: DrawableResource
) {
    ATTENDANCE("Attendance", Res.drawable.ic_calendar),
    REPORTS("Reports", Res.drawable.ic_assignment),
    STUDENTS("Students", Res.drawable.ic_group)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminViewModel,
    onOpenStudentDetail: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(AdminTab.ATTENDANCE) }
    var reviewTarget by remember { mutableStateOf<TaskReportWithStudent?>(null) }
    var showAddStudentDialog by rememberSaveable { mutableStateOf(false) }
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
                            text = "Admin Console",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val adminName = uiState.admin?.fullName
                        if (!adminName.isNullOrBlank()) {
                            Text(
                                text = adminName,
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
        floatingActionButton = {
            if (selectedTab == AdminTab.STUDENTS) {
                ExtendedFloatingActionButton(
                    onClick = { showAddStudentDialog = true },
                    icon = {
                        Icon(
                            painter = painterResource(Res.drawable.ic_person_add),
                            contentDescription = null
                        )
                    },
                    text = { Text("Add Student") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                AdminTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            if (tab == AdminTab.REPORTS && uiState.pendingReportCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge { Text(uiState.pendingReportCount.toString()) }
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(tab.icon),
                                        contentDescription = tab.label
                                    )
                                }
                            } else {
                                Icon(
                                    painter = painterResource(tab.icon),
                                    contentDescription = tab.label
                                )
                            }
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
                AdminTab.ATTENDANCE -> AdminAttendanceTab(
                    uiState = uiState,
                    onSelectDate = viewModel::selectDate,
                    onStepDate = viewModel::stepDate,
                    onJumpToToday = viewModel::jumpToToday,
                    onStudentClick = onOpenStudentDetail,
                    modifier = Modifier.padding(innerPadding)
                )
                AdminTab.REPORTS -> AdminReportsTab(
                    uiState = uiState,
                    onReviewReport = { reviewTarget = it },
                    onStudentClick = onOpenStudentDetail,
                    modifier = Modifier.padding(innerPadding)
                )
                AdminTab.STUDENTS -> AdminStudentsTab(
                    uiState = uiState,
                    onStudentClick = onOpenStudentDetail,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }

    reviewTarget?.let { target ->
        ReviewReportSheet(
            report = target.report,
            student = target.student,
            attendance = target.attendanceRecord,
            isSaving = uiState.isMutating,
            onDismiss = { reviewTarget = null },
            onSaveReview = { status, feedback ->
                viewModel.reviewReport(
                    reportId = target.report.id,
                    status = status,
                    feedback = feedback,
                    onDone = { reviewTarget = null }
                )
            }
        )
    }

    if (showAddStudentDialog) {
        AddStudentDialog(
            isSaving = uiState.isMutating,
            errorMessage = uiState.errorMessage,
            onDismiss = {
                viewModel.clearMessages()
                showAddStudentDialog = false
            },
            onCreate = { request ->
                viewModel.addStudent(request) {
                    showAddStudentDialog = false
                }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log Out") },
            text = { Text("Sign out of the Admin Console?") },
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
