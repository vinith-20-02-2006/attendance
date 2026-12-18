package com.attendtrack.app.data.local

import com.attendtrack.app.model.UserRole

data class UserSession(
    val userId: String,
    val role: UserRole
)

interface SessionStorage {
    fun saveSession(userId: String, role: UserRole)
    fun getCurrentSession(): UserSession?
    fun clearSession()
}

expect class PlatformContext

expect fun createDatabasePath(context: PlatformContext, dbName: String): String

expect fun createSessionStorage(context: PlatformContext): SessionStorage

expect fun randomBytes(size: Int): ByteArray
