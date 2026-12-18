package com.attendtrack.app.ui.auth

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.attendtrack.app.ui.theme.AttendTrackTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class PortalSelectionScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setup() {
        composeTestRule.setContent {
            AttendTrackTheme {
                PortalSelectionScreen(
                    onSelectStudentPortal = {},
                    onSelectAdminPortal = {}
                )
            }
        }
    }

    @Test
    fun bothLoginPortals_areVisible() {
        composeTestRule.onNodeWithText("Student Portal").assertExists()
        composeTestRule.onNodeWithText("Admin Portal").assertExists()
    }
}
