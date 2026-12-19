package com.chetrao.figoobd

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import com.chetrao.figoobd.core.designsystem.icon.outlined.AutoAwesome
import kotlinx.coroutines.*
import org.json.JSONObject

/** Retain only this vehicle's current conversation in memory, never in saved instance state. */
internal class OwnerChatState {
    var visible by mutableStateOf(false)
    var draft by mutableStateOf("")
    var sample by mutableStateOf(false)
    var turns by mutableStateOf(listOf<OwnerTurn>())
    var followUp by mutableStateOf(false)
    var status by mutableStateOf("")
    fun clear(demo: Boolean = false) {
        sample = demo
        turns = emptyList()
        draft = ""
        status = ""
        followUp = false
    }
}

internal data class OwnerTurn(
    val exchange: Exchange,
    val notice: String = "",
    val previous: String = "",
    val general: Boolean = false,
) {
    fun payload(): String = JSONObject(exchange.payload()).apply {
        if (previous.isNotBlank()) put("earlierQuestion", previous)
        if (general) put("scope", "General car guidance only. No matching vehicle records. Ask for missing information.")
    }.toString()
}

internal fun chatTurn(question: String, hits: List<Passage>, notice: String, previous: String, demo: Boolean): OwnerTurn {
    // A missing source must never look like a vehicle-specific fact.
    val general = hits.isEmpty() && !demo && notice.isBlank()
    val guides = if (general) Evidence.retrieve(JSONObject(), question).map {
        Passage("General guidance · ${it.title}", it.text, 0.0)
    } else hits
    return OwnerTurn(Exchange(question, guides), notice, previous, general)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OwnerChatPopup(car: Car, state: OwnerChatState, open: (View) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val hasKey = remember { PrivateFiles.exists(context, PrivateFiles.API) }
    var busy by remember { mutableStateOf(false) }
    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        state.status = ""
        scope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: AiError) { state.status = e.hint }
            catch (_: Exception) { state.status = "Couldn’t complete the request. Check your records or connection and try again." }
            finally { busy = false }
        }
    }
    fun ask(question: String) {
        val q = question.trim()
        if (q.isBlank() || busy) return
        val previous = if (state.followUp) state.turns.lastOrNull()?.exchange?.question.orEmpty() else ""
        val demo = state.sample
        run {
            val turn = withContext(Dispatchers.IO) {
                val sources = if (demo) DocumentIndex.sample else ownerSources(context, car.id).let { it.first + it.second }
                val (matches, notice) = matchOwnerSources(context, car, q, sources, demo)
                val fallback = if (matches.isEmpty() && previous.isNotBlank() && notice.isBlank())
                    matchOwnerSources(context, car, previous, sources, demo) else matches to notice
                chatTurn(q, fallback.first, fallback.second, previous, demo)
            }
            state.turns = (state.turns + turn).takeLast(8)
            state.draft = ""
            state.followUp = false
        }
    }
    fun confirm() {
        val turn = state.turns.lastOrNull() ?: return
        if (!hasKey || turn.exchange.matches.isEmpty() || turn.exchange.reply.isNotEmpty()) return
        run {
            val result = withContext(Dispatchers.IO) {
                AnalysisClient.explain(context, ReviewMode.Standard, turn.payload()) {}
            }
            val response = turn.exchange.copy(reply = turn.exchange.checked(result))
            state.turns = state.turns.dropLast(1) + turn.copy(exchange = response)
        }
    }
    ModalBottomSheet(
        onDismissRequest = { state.visible = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = ModalBottomSheetProperties(securePolicy = SecureFlagPolicy.SecureOn),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        ChatWindow(car.label, state, hasKey, busy, open, ::ask, ::confirm)
    }
}

@Composable
internal fun ChatWindow(
    car: String, state: OwnerChatState, hasKey: Boolean, busy: Boolean,
    open: (View) -> Unit, ask: (String) -> Unit, confirm: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var menu by remember { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    val latest = state.turns.lastOrNull()
    // Scroll to the newest exchange, keeping long messages readable from their first line.
    LaunchedEffect(latest, state.status) {
        if (latest != null) scroll.scrollToItem(state.turns.size)
    }
    fun send() {
        if (!busy && state.draft.isNotBlank()) {
            keyboard?.hide()
            ask(state.draft)
        }
    }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).fillMaxHeight(.9f).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text("CarPulse AI", style = MaterialTheme.typography.titleLarge)
                Text(if (state.sample) "Figo demo · fictional records" else car,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box {
                IconButton({ menu = true }, enabled = !busy) { Icon(Icons.Outlined.MoreVert, "Chat options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf("AI settings" to View.AI, "Owner manual" to View.Manuals,
                        "Service bills & Langflow" to View.Library, "Forums & local repair" to View.Ask).forEach { (label, route) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; open(route) })
                    }
                    DropdownMenuItem(text = { Text("Clear chat") }, onClick = { menu = false; state.clear() })
                }
            }
            IconButton({ state.visible = false }) { Icon(Icons.Outlined.Close, "Close chat") }
        }
        HorizontalDivider(Modifier.padding(top = 10.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state = scroll,
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Bubble(false) {
                    Text("What’s happening with your car?", style = MaterialTheme.typography.titleMedium)
                    Text("I can check the manual and service records on this phone. You choose what goes to OpenAI.")
                }
                if (!state.sample) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip({ open(View.Manuals) }, { Text("Manual") }, enabled = !busy)
                        AssistChip({ open(View.Library) }, { Text("Bills") }, enabled = !busy)
                        AssistChip({ open(View.AI) }, { Text(if (hasKey) "AI settings" else "Set up AI") }, enabled = !busy)
                    }
                    if (state.turns.isEmpty()) {
                        Text("Try a question", style = MaterialTheme.typography.labelLarge)
                        listOf("Why is my car running hot?", "Was my air filter replaced?").forEach { example ->
                            OutlinedButton({ ask(example) }, enabled = !busy) { Text(example) }
                        }
                        TextButton({ state.clear(true); ask("Was the air filter replaced?") },
                            enabled = !busy) { Text("Try the Figo demo") }
                    }
                }
            }
            items(state.turns.size) { index ->
                val turn = state.turns[index]
                val exchange = turn.exchange
                val last = index == state.turns.lastIndex
                Bubble(true) { Text(exchange.question) }
                Spacer(Modifier.height(10.dp))
                Bubble(false) {
                    if (turn.previous.isNotBlank()) Text("Following up on “${turn.previous}”", style = MaterialTheme.typography.bodySmall)
                    if (turn.notice.isNotBlank()) Text(turn.notice, color = MaterialTheme.colorScheme.error)
                    when {
                        exchange.reply.isNotBlank() -> {
                            Text("OpenAI", style = MaterialTheme.typography.labelLarge)
                            Text(exchange.reply)
                        }
                        turn.general -> Text("I couldn’t find a matching record for this car. Here’s general guidance.")
                        exchange.matches.isEmpty() -> Text("No supporting passage found. Try the part name or check your sources.")
                        else -> Text("Here’s what I found on this phone.", style = MaterialTheme.typography.titleSmall)
                    }
                    var expanded by remember(turn) { mutableStateOf(false) }
                    if (exchange.matches.isNotEmpty() && exchange.reply.isNotBlank()) {
                        TextButton({ expanded = !expanded }) { Text(if (expanded) "Hide sources" else "Show sources") }
                    }
                    if (expanded || exchange.reply.isBlank()) exchange.matches.forEachIndexed { i, p ->
                        Text("[D${i+1}] ${p.source}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(p.text, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (last && exchange.reply.isBlank() && exchange.matches.isNotEmpty()) {
                        if (hasKey) {
                            val price = AnalysisClient.estimate(ReviewMode.Standard, turn.payload()) / 100.0
                            Text("Send this question, any linked question and the extracts above to OpenAI? Estimated ₹$price.",
                                style = MaterialTheme.typography.bodySmall)
                            Button(confirm, enabled = !busy) { Text("Send to OpenAI") }
                        } else OutlinedButton({ open(View.AI) }, enabled = !busy) { Text("Set up OpenAI for AI replies") }
                    }
                }
            }
        }
        if (state.status.isNotBlank()) Text(state.status, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (latest != null || state.sample) Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (latest != null) FilterChip(state.followUp, { state.followUp = !state.followUp },
                label = { Text("Follow up") }, enabled = !busy)
            if (state.sample) TextButton({ state.clear() }, enabled = !busy) { Text("Exit demo") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(state.draft, { state.draft = it.take(400) }, Modifier.weight(1f),
                enabled = !busy, maxLines = 3, shape = RoundedCornerShape(22.dp),
                placeholder = { Text("Ask about your car…") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }))
            Spacer(Modifier.width(8.dp))
            FilledIconButton({ send() }, Modifier.size(48.dp), enabled = !busy && state.draft.isNotBlank()) {
                Icon(Icons.AutoMirrored.Outlined.Send, "Send question")
            }
        }
        Text("Use while parked. Chat can’t confirm it’s safe to drive.", Modifier.padding(start = 18.dp, bottom = 10.dp),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Bubble(own: Boolean, body: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
        Surface(Modifier.align(if (own) Alignment.TopEnd else Alignment.TopStart).widthIn(max = 520.dp)
            .padding(start = if (own) 32.dp else 0.dp, end = if (own) 0.dp else 14.dp),
            shape = RoundedCornerShape(18.dp, 18.dp, if (own) 4.dp else 18.dp, if (own) 18.dp else 4.dp),
            color = if (own) colors.primary else colors.surfaceContainerHigh) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = body)
        }
    }
}
