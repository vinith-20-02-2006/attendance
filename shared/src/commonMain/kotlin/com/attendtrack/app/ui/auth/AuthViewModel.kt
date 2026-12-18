package com.attendtrack.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.attendtrack.app.data.local.SessionStorage
import com.attendtrack.app.data.repository.AttendanceRepository
import com.attendtrack.app.data.repository.AuthResult
import com.attendtrack.app.data.repository.NewStudentRequest
import com.attendtrack.app.data.repository.OperationResult
import com.attendtrack.app.model.UserAccount
import com.attendtrack.app.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val registrationError: String? = null
)

class AuthViewModel(
    private val repository: AttendanceRepository,
    private val sessionStorage: SessionStorage? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun clearErrors() {
        _uiState.update { it.copy(errorMessage = null, registrationError = null) }
    }

    fun signIn(
        username: String,
        password: String,
        expectedRole: UserRole,
        onAuthenticated: (UserAccount) -> Unit
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            when (val result = repository.authenticate(username, password, expectedRole)) {
                is AuthResult.Success -> {
                    sessionStorage?.saveSession(result.user.id, result.user.role)
                    _uiState.update { it.copy(isLoading = false, errorMessage = null) }
                    onAuthenticated(result.user)
                }
                is AuthResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun registerStudent(
        request: NewStudentRequest,
        onRegistered: (UserAccount) -> Unit
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, registrationError = null) }

        viewModelScope.launch {
            when (val result = repository.registerStudent(request)) {
                is OperationResult.Success -> {
                    sessionStorage?.saveSession(result.data.id, result.data.role)
                    _uiState.update { it.copy(isLoading = false, registrationError = null) }
                    onRegistered(result.data)
                }
                is OperationResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, registrationError = result.message) }
                }
            }
        }
    }
}
