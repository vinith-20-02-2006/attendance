package com.attendtrack.app.data.local

import android.content.Context
import com.attendtrack.app.model.UserRole
import java.security.SecureRandom

actual class PlatformContext(val androidContext: Context)

actual fun createDatabasePath(context: PlatformContext, dbName: String): String {
    val dbFile = context.androidContext.applicationContext.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()
    return dbFile.absolutePath
}

actual fun createSessionStorage(context: PlatformContext): SessionStorage =
    AndroidSessionManager(context.androidContext.applicationContext)

actual fun randomBytes(size: Int): ByteArray {
    val bytes = ByteArray(size)
    SecureRandom().nextBytes(bytes)
    return bytes
}

private class AndroidSessionManager(context: Context) : SessionStorage {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun saveSession(userId: String, role: UserRole) {
        prefs.edit()
            .putString(KEY_USER_ID, userId)
            .putString(KEY_ROLE, role.name)
            .apply()
    }

    override fun getCurrentSession(): UserSession? {
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        val roleRaw = prefs.getString(KEY_ROLE, null) ?: return null
        val role = runCatching { UserRole.valueOf(roleRaw) }.getOrNull() ?: return null
        return UserSession(userId = userId, role = role)
    }

    override fun clearSession() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "attendtrack_session_prefs"
        private const val KEY_USER_ID = "logged_in_user_id"
        private const val KEY_ROLE = "logged_in_role"
    }
}
