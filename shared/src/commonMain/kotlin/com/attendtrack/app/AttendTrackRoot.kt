package com.attendtrack.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.attendtrack.app.ui.theme.AttendTrackTheme

@Composable
fun AttendTrackRoot(container: AppContainer) {
    AttendTrackTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            MainNavigation(container = container)
        }
    }
}
