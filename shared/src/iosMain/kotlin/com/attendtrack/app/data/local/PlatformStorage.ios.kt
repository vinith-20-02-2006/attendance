package com.attendtrack.app.data.local

import com.attendtrack.app.model.UserRole
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault
import kotlin.random.Random

actual class PlatformContext

@OptIn(ExperimentalForeignApi::class)
actual fun createDatabasePath(context: PlatformContext, dbName: String): String {
    val urls = NSFileManager.defaultManager.URLsForDirectory(
        directory = NSDocumentDirectory,
        inDomains = NSUserDomainMask
    )
    val documentsPath = urls.firstOrNull()?.let { url ->
        (url as? platform.Foundation.NSURL)?.path
    } ?: ""
    return if (documentsPath.isEmpty()) dbName else "$documentsPath/$dbName"
}

actual fun createSessionStorage(context: PlatformContext): SessionStorage = IosSessionManager()

@OptIn(ExperimentalForeignApi::class)
actual fun randomBytes(size: Int): ByteArray {
    if (size <= 0) return ByteArray(0)
    val bytes = ByteArray(size)
    val status = bytes.usePinned { pinned ->
        SecRandomCopyBytes(kSecRandomDefault, size.convert(), pinned.addressOf(0))
    }
    return if (status == errSecSuccess) bytes else Random.nextBytes(size)
}

private class IosSessionManager : SessionStorage {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun saveSession(userId: String, role: UserRole) {
        defaults.setObject(userId, forKey = KEY_USER_ID)
        defaults.setObject(role.name, forKey = KEY_ROLE)
        defaults.synchronize()
    }

    override fun getCurrentSession(): UserSession? {
        val userId = defaults.stringForKey(KEY_USER_ID) ?: return null
        val roleRaw = defaults.stringForKey(KEY_ROLE) ?: return null
        val role = runCatching { UserRole.valueOf(roleRaw) }.getOrNull() ?: return null
        return UserSession(userId = userId, role = role)
    }

    override fun clearSession() {
        defaults.removeObjectForKey(KEY_USER_ID)
        defaults.removeObjectForKey(KEY_ROLE)
        defaults.synchronize()
    }

    companion object {
        private const val KEY_USER_ID = "logged_in_user_id"
        private const val KEY_ROLE = "logged_in_role"
    }
}
