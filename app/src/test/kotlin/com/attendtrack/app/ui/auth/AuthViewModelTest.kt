package com.attendtrack.app.ui.auth

import com.attendtrack.app.model.UserAccount
import com.attendtrack.app.model.UserRole
import com.attendtrack.app.testutil.FakeAttendanceRepository
import com.attendtrack.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun studentSignIn_rejectsAdminAccountInStudentPortal() = runTest {
        val vm = AuthViewModel(FakeAttendanceRepository())
        var loggedIn: UserAccount? = null

        vm.signIn("admin", "admin123", UserRole.STUDENT) { loggedIn = it }

        assertNull(loggedIn)
        assertNotNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun adminSignIn_succeedsWithAdminCredentials() = runTest {
        val vm = AuthViewModel(FakeAttendanceRepository())
        var loggedIn: UserAccount? = null

        vm.signIn("admin", "admin123", UserRole.ADMIN) { loggedIn = it }

        assertEquals(UserRole.ADMIN, loggedIn?.role)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun studentSignIn_succeedsWithStudentCredentials() = runTest {
        val vm = AuthViewModel(FakeAttendanceRepository())
        var loggedIn: UserAccount? = null

        vm.signIn("alex.m", "student123", UserRole.STUDENT) { loggedIn = it }

        assertEquals("stu-1", loggedIn?.id)
        assertEquals(UserRole.STUDENT, loggedIn?.role)
    }
}
