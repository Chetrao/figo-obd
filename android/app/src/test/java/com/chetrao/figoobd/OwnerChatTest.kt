package com.chetrao.figoobd

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.LocalAskAI
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OwnerChatTest {
    @get:Rule val ui = createComposeRule()

    @Test fun tapLauncherAndAskWithoutAnAccount() {
        val state = OwnerChatState()
        ui.setContent {
            ScreenPreview {
                CompositionLocalProvider(LocalAskAI provides { state.visible = true }) {
                    AppShell(Tab.Home, "Ford Figo") { }
                }
                if (state.visible) OwnerChatPopup(Car(name = "Figo"), state) {}
            }
        }
        ui.onNodeWithText("Ask AI").assertIsDisplayed().performClick()
        ui.onNodeWithText("CarPulse AI").assertIsDisplayed()
        ui.onNodeWithContentDescription("Send question").assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextInput("Why is my car running hot?")
        ui.onNodeWithContentDescription("Send question").performClick()
        ui.waitUntil(10000) { state.turns.isNotEmpty() }
        ui.runOnIdle {
            assertTrue(state.turns.single().general)
            assertTrue(state.turns.single().exchange.reply.isEmpty())
        }
        ui.onNodeWithContentDescription("Close chat").performClick()
        ui.onNodeWithText("CarPulse AI").assertDoesNotExist()
        ui.onNodeWithText("Ask AI").performClick()
        ui.onNodeWithText("Follow up").assertExists()
    }
}
