package com.attendtrack.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute : NavKey

@Serializable
data object Portal : AppRoute

@Serializable
data object StudentLogin : AppRoute

@Serializable
data object AdminLogin : AppRoute

@Serializable
data class StudentDashboard(val studentId: String) : AppRoute

@Serializable
data class AdminDashboard(val adminId: String) : AppRoute

@Serializable
data class AdminStudentDetail(val studentId: String) : AppRoute
