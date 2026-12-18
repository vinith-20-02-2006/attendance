package com.attendtrack.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.attendtrack.app.model.UserRole
import com.attendtrack.app.ui.admin.AdminDashboardScreen
import com.attendtrack.app.ui.admin.AdminViewModel
import com.attendtrack.app.ui.admin.StudentDetailScreen
import com.attendtrack.app.ui.auth.AuthViewModel
import com.attendtrack.app.ui.auth.PortalSelectionScreen
import com.attendtrack.app.ui.auth.RoleLoginScreen
import com.attendtrack.app.ui.student.StudentDashboardScreen
import com.attendtrack.app.ui.student.StudentViewModel
import kotlinx.serialization.json.Json

private val backStackSaver = Saver<SnapshotStateList<AppRoute>, String>(
    save = { stateList -> Json.encodeToString(stateList.toList()) },
    restore = { json -> Json.decodeFromString<List<AppRoute>>(json).toMutableStateList() }
)

@Composable
fun MainNavigation(container: AppContainer) {
    val initialKey: AppRoute = remember(container) {
        val session = container.sessionStorage.getCurrentSession()
        when (session?.role) {
            UserRole.STUDENT -> StudentDashboard(session.userId)
            UserRole.ADMIN -> AdminDashboard(session.userId)
            null -> Portal
        }
    }

    val backStack = rememberSaveable(saver = backStackSaver) {
        SnapshotStateList<AppRoute>().apply { add(initialKey) }
    }

    fun replaceRoot(destination: AppRoute) {
        backStack.clear()
        backStack.add(destination)
    }

    NavDisplay(
        backStack = backStack,
        onBack = {
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        },
        entryProvider = entryProvider {
            entry<Portal> {
                PortalSelectionScreen(
                    onSelectStudentPortal = { backStack.add(StudentLogin) },
                    onSelectAdminPortal = { backStack.add(AdminLogin) }
                )
            }

            entry<StudentLogin> {
                val authVm: AuthViewModel = viewModel(key = "auth_student") {
                    AuthViewModel(container.repository, container.sessionStorage)
                }
                RoleLoginScreen(
                    role = UserRole.STUDENT,
                    viewModel = authVm,
                    onBack = { backStack.removeLastOrNull() },
                    onLoginSuccess = { user -> replaceRoot(StudentDashboard(user.id)) }
                )
            }

            entry<AdminLogin> {
                val authVm: AuthViewModel = viewModel(key = "auth_admin") {
                    AuthViewModel(container.repository, container.sessionStorage)
                }
                RoleLoginScreen(
                    role = UserRole.ADMIN,
                    viewModel = authVm,
                    onBack = { backStack.removeLastOrNull() },
                    onLoginSuccess = { user -> replaceRoot(AdminDashboard(user.id)) }
                )
            }

            entry<StudentDashboard> { key ->
                val studentVm: StudentViewModel = viewModel(key = "student_${key.studentId}") {
                    StudentViewModel(key.studentId, container.repository)
                }
                StudentDashboardScreen(
                    viewModel = studentVm,
                    onLogout = {
                        container.sessionStorage.clearSession()
                        replaceRoot(Portal)
                    }
                )
            }

            entry<AdminDashboard> { key ->
                val adminVm: AdminViewModel = viewModel(key = "admin_${key.adminId}") {
                    AdminViewModel(key.adminId, container.repository)
                }
                AdminDashboardScreen(
                    viewModel = adminVm,
                    onOpenStudentDetail = { studentId ->
                        backStack.add(AdminStudentDetail(studentId))
                    },
                    onLogout = {
                        container.sessionStorage.clearSession()
                        replaceRoot(Portal)
                    }
                )
            }

            entry<AdminStudentDetail> { detailKey ->
                val adminId = container.sessionStorage.getCurrentSession()?.userId ?: "admin-1"
                val adminVm: AdminViewModel = viewModel(key = "admin_$adminId") {
                    AdminViewModel(adminId, container.repository)
                }
                StudentDetailScreen(
                    studentId = detailKey.studentId,
                    viewModel = adminVm,
                    onBack = { backStack.removeLastOrNull() }
                )
            }
        }
    )
}
