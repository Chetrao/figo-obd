package com.chetrao.figoobd.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import com.chetrao.figoobd.core.designsystem.icon.outlined.CheckBox
import com.chetrao.figoobd.core.designsystem.icon.outlined.CheckBoxOutlineBlank
import com.chetrao.figoobd.core.designsystem.icon.outlined.ContentCopy
import com.chetrao.figoobd.core.designsystem.icon.outlined.Key
import androidx.compose.material.icons.outlined.Share
import com.chetrao.figoobd.core.designsystem.icon.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusIcon
import com.chetrao.figoobd.core.designsystem.component.style
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

data class Msg(val fromUser: Boolean, val text: String, val cost: String? = null, val streaming: Boolean = false)

enum class ChatProblem { None, Offline, BadKey, BudgetNear }

private val sampleConversation = listOf(
    Msg(true, "Is my car OK for a long trip to Goa next week?"),
    Msg(
        false,
        "Mostly yes. Your battery, engine and fuel economy look normal. One thing to sort out first: on your last trips the engine got hot while idling (up to 105 °C), which points to the radiator fan not switching on.\n\nOn a highway the air flow keeps the engine cool, but in ghat traffic or toll queues it could overheat.\n\nBefore you go:\n1. Do the bonnet check: A/C on at idle, the fan should spin.\n2. If it doesn't, ask the mechanic to check the fan relay and fuse. Usually a small job.",
        cost = "≈ ₹1.10",
    ),
    Msg(true, "What should I ask my mechanic exactly?"),
    Msg(false, "Say: \"The engine heats up to 105 °C at idle and the radiator fan doesn't seem to come on. Can you check the fan motor, relay and", streaming = true),
)

/** In-app chat. Standard or Deep analysis, cost per question, budget, and clear failure states. */
@Composable
fun ChatScreen(messages: List<Msg>, problem: ChatProblem = ChatProblem.None, onBack: () -> Unit = {}) {
    DetailShell(
        "Ask about my car", subtitle = Sample.CAR, onBack = onBack,
        bottomBar = { Composer(problem) },
    ) { m ->
        Column(m.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Answers are advice, not a diagnosis. A mechanic should confirm before any repair.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (messages.isEmpty()) Suggestions()
            messages.forEach { Bubble(it) }
            when (problem) {
                ChatProblem.Offline -> ProblemCard(Icons.Outlined.WifiOff, "No internet", "Your question is saved. We'll send it when you're back online.", "Try again")
                ChatProblem.BadKey -> ProblemCard(Icons.Outlined.Key, "Your API key didn't work", "It may have been revoked or typed wrong. Nothing was charged.", "Update key")
                else -> {}
            }
            Box(Modifier.padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun Suggestions() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Try asking", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Is my car OK for a long trip?", "What should I ask my mechanic?",
                "Why is my mileage lower this month?", "Is the engine heating normal?",
            ).forEach { SuggestionChip(onClick = {}, label = { Text(it) }) }
        }
    }
}

@Composable
private fun Bubble(msg: Msg) {
    val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 560.dp).background(
                if (msg.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, shape,
            ).padding(14.dp),
        ) {
            Text(msg.text + if (msg.streaming) " ▍" else "", style = MaterialTheme.typography.bodyLarge)
            if (!msg.fromUser && !msg.streaming) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Cost ${msg.cost}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    IconButton(onClick = {}) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy answer", Modifier.size(18.dp)) }
                    IconButton(onClick = {}) { Icon(Icons.Outlined.Share, contentDescription = "Share answer", Modifier.size(18.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ProblemCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, action: String) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Status.Bad.style().accent)
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 10.dp))
            }
            Text(body, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = {}) { Text(action) }
        }
    }
}

@Composable
private fun Composer(problem: ChatProblem) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (problem == ChatProblem.BudgetNear) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusIcon(Status.Watch, size = 18)
                    Text("₹164 of your ₹200 monthly budget used", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp))
                }
                LinearProgressIndicator(progress = { 0.82f }, modifier = Modifier.fillMaxWidth(), color = Status.Watch.style().accent)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Standard  ≈ ₹1", "Deep analysis  ≈ ₹4").forEachIndexed { i, l ->
                    SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 2), label = { Text(l, maxLines = 1) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField("", {}, Modifier.weight(1f), placeholder = { Text("Ask about your car") }, maxLines = 4)
                FilledIconButton(onClick = {}, modifier = Modifier.padding(start = 8.dp)) { Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send") }
            }
        }
    }
}

/** First time only: exactly what leaves the phone, and the user's choice of what to include. */
@Composable
fun ChatConsentScreen(onBack: () -> Unit = {}) {
    DetailShell(
        "Before you ask", onBack = onBack,
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {}, Modifier.weight(1f)) { Text("Not now") }
                    Button(onClick = {}, Modifier.weight(1f)) { Text("Agree and continue") }
                }
            }
        },
    ) { m ->
        Column(m.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your question goes to Claude, an AI by Anthropic, with a short summary of your car so the answer fits it.", style = MaterialTheme.typography.bodyLarge)
            Text("What will be sent", style = MaterialTheme.typography.titleMedium)
            PlainCard {
                Column(Modifier.padding(vertical = 8.dp)) {
                    SendRow("Car: make, model, year, fuel, km", true)
                    SendRow("Latest health check", true)
                    SendRow("Summary of last 10 trips (no locations)", true)
                    SendRow("A/C and cooling results", true)
                    SendRow("Service history", false)
                }
            }
            Text("Never sent: your name, phone number, documents, exact locations, or second-by-second data.", style = MaterialTheme.typography.bodyMedium)
            Text("Uses your own API key, stored encrypted on this phone. Each question costs about ₹1 (Deep analysis about ₹4), charged to your Anthropic account.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SendRow(text: String, on: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {}) {
            Icon(if (on) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, contentDescription = if (on) "Included" else "Not included", tint = MaterialTheme.colorScheme.primary)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@ScreenPreviews
@Composable
private fun ChatPreview() = ScreenPreview { ChatScreen(sampleConversation, ChatProblem.BudgetNear) }

@Preview(name = "empty, suggestions", device = "spec:width=360dp,height=800dp,dpi=420")
@Composable
private fun ChatEmptyPreview() = ScreenPreview { ChatScreen(emptyList()) }

@Preview(name = "offline", device = "spec:width=360dp,height=800dp,dpi=420")
@Composable
private fun ChatOfflinePreview() = ScreenPreview { ChatScreen(sampleConversation.take(1), ChatProblem.Offline) }

@Preview(name = "bad key", device = "spec:width=360dp,height=800dp,dpi=420")
@Composable
private fun ChatBadKeyPreview() = ScreenPreview { ChatScreen(sampleConversation.take(1), ChatProblem.BadKey) }

@ScreenPreviews
@Composable
private fun ChatConsentPreview() = ScreenPreview { ChatConsentScreen() }
