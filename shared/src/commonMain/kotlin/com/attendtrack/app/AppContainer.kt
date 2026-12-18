package com.attendtrack.app

import com.attendtrack.app.data.local.AttendTrackDatabase
import com.attendtrack.app.data.local.PlatformContext
import com.attendtrack.app.data.local.SessionStorage
import com.attendtrack.app.data.local.createDatabasePath
import com.attendtrack.app.data.local.createSessionStorage
import com.attendtrack.app.data.repository.AttendanceRepository
import com.attendtrack.app.data.repository.LocalAttendanceRepository

class AppContainer(platformContext: PlatformContext) {
    val database: AttendTrackDatabase = AttendTrackDatabase(
        createDatabasePath(platformContext, AttendTrackDatabase.DATABASE_NAME)
    )
    val sessionStorage: SessionStorage = createSessionStorage(platformContext)
    val repository: AttendanceRepository = LocalAttendanceRepository(database)
}
