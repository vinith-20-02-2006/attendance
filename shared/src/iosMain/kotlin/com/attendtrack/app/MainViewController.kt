package com.attendtrack.app

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import com.attendtrack.app.data.local.PlatformContext
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController = ComposeUIViewController {
    val container = remember { AppContainer(PlatformContext()) }
    AttendTrackRoot(container = container)
}
