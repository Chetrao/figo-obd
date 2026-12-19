package com.chetrao.figoobd.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.chetrao.figoobd.ChatWindow
import com.chetrao.figoobd.DocumentIndex
import com.chetrao.figoobd.OwnerChatState
import com.chetrao.figoobd.chatTurn

@Preview(name = "Ask AI window", widthDp = 390, heightDp = 780, showBackground = true)
@Composable
private fun ChatWindowPreview() = ScreenPreview {
    ChatWindow("Ford Figo", remember { OwnerChatState() }, false, false, {}, {}, {})
}

@Preview(name = "Ask AI sample conversation", widthDp = 390, heightDp = 780, showBackground = true)
@Composable
private fun ChatAnswerPreview() = ScreenPreview {
    val state = remember {
        val q = "Was the air filter replaced?"
        OwnerChatState().apply {
            sample = true
            turns = listOf(chatTurn(q, DocumentIndex.search(DocumentIndex.sample, q), "", "", true))
        }
    }
    ChatWindow("Ford Figo", state, true, false, {}, {}, {})
}
