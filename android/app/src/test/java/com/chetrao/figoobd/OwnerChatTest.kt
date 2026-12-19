package com.chetrao.figoobd

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.dp
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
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
@Config(qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OwnerChatTest {
    @get:Rule val ui = createComposeRule()

    @Test fun tapLauncherAndAskWithoutAnAccount() {
        val state = OwnerChatState()
        ui.setContent {
            ScreenPreview {
                CompositionLocalProvider(LocalAskAI provides { state.visible = true }) {
                    AppShell(Tab.Home, "Ford Figo") { Box(it) }
                }
                if (state.visible) OwnerChatPopup(Car(name = "Figo"), state) {}
            }
        }
        ui.waitForIdle()
        ui.onNodeWithText("Ask AI", useUnmergedTree = true).assertIsDisplayed()
        val launcher = ui.onNodeWithContentDescription("Ask AI")
        launcher.assertHasClickAction()
        launcher.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        launcher.performClick()
        ui.runOnIdle { assertTrue(state.visible) }
        ui.onNodeWithText("CarPulse AI").assertIsDisplayed()
        ui.onNode(hasSetTextAction()).assertIsEnabled().assertWidthIsAtLeast(48.dp)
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
        launcher.performClick()
        ui.onNodeWithText("Follow up").assertExists()
    }
}
