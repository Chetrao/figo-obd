package com.chetrao.figoobd

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.model.Fmt
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import android.content.Intent

@Composable
internal fun TripAnalysisScreen(car: Car, days: Int, back: () -> Unit) {
    val context = LocalContext.current.applicationContext
    PrivateScreen()
    val snapshot by produceState<AppBridge.ReviewData?>(null, car.id, days) {
        value = withContext(Dispatchers.IO) {
            try {
                AppBridge.readReview(context, car.id, days).also { result ->
                    val summary = result.payload
                    if (car.fuel in listOf("Diesel", "Petrol", "CNG")) summary?.put("fuelType", car.fuel)
                    if (car.year in 1900..2100) summary?.put("modelYear", car.year)
                    val count = runCatching { records(context, car.id).count { it.optString("kind") == "service" } }.getOrNull()
                    if (count != null) summary?.put("serviceRecordsAllTime", count)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { AppBridge.ReviewData(null, 0) }
        }
    }
    val period = when (days) { 1 -> "Last 24 hours"; 7 -> "Last 7 days"; else -> "All trips" }
    DetailShell("Trip review", subtitle = car.label, onBack = back) { modifier ->
        Column(modifier.imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(period, style = MaterialTheme.typography.headlineSmall)
            val loaded = snapshot
            if (loaded == null) { LinearProgressIndicator(Modifier.fillMaxWidth()); return@Column }
            val data = loaded.payload
            if (data == null) { Text("Could not read these trips. Reopen the review to retry."); return@Column }
            if (loaded.unreadable > 0) Text("Skipped unreadable files: ${loaded.unreadable}.")
            val count = data.getInt("trips")
            if (count == 0) {
                Text("No completed trips with a matching car ID in this period. Try a longer period or finish logging.")
                return@Column
            }
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("$count completed · ${Fmt.n1(data.optDouble("km"))} km",
                        style = MaterialTheme.typography.titleLarge)
                    Text("Estimated fuel   ${Fmt.n2(data.optDouble("estimatedLitres"))} L")
                    Text("Peak coolant   ${Fmt.n1(data.optDouble("peakC"))} °C")
                    Text("Check-engine light seen on ${data.getInt("lampOnTrips")} of ${data.getInt("lampChecked")} checked trips.")
                }
            }
            Text("Totals use available readings. A dash means no reading. Trips without a car ID are excluded.",
                style = MaterialTheme.typography.bodySmall)
            Questions(car, days, data)
        }
    }
}

@Composable
internal fun Questions(car: Car, days: Int, data: JSONObject, demo: Boolean = false, initialQuestion: String? = null) {
    val ctx = LocalContext.current
    val c = ctx.applicationContext
    val scope = rememberCoroutineScope()
    val name = if (demo) "demoChat" else if (days == -1) "owner_${car.id}" else "chat_${car.id}"
    var chats by remember { mutableStateOf(listOf<JSONObject>()) }
    var message by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(name) {
        try {
            chats = withContext(Dispatchers.IO) {
                if (!PrivateFiles.exists(c, name)) emptyList()
                else JSONArray(String(PrivateFiles.read(c, name))).rows()
            }
            loaded = true
        } catch (_: Exception) { message = "Cannot read conversation. Clear local history to start again." }
    }
    var question by remember { mutableStateOf(initialQuestion ?: if (demo) "Which synthetic readings justify a cooling inspection?" else "What changed and what should I ask my mechanic?") }
    var mode by remember { mutableStateOf(ReviewMode.Standard) }
    var busy by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var forums by remember { mutableStateOf(false) }
    var followUp by remember { mutableStateOf(false) }
    val previous = chats.lastOrNull()?.takeIf { followUp && it.optInt("days") == days }
    val payload = remember(question, previous, data) { Evidence.input(data, question, previous) }
    var preview by remember(payload, mode, forums) { mutableStateOf(false) }
    val spent = AnalysisClient.spent(c)
    if (!demo) Panel("CarPulse field notes") {
        Evidence.retrieve(data, question).forEach { Text(it.toString()) }
        Text("General guidance only. Follow dashboard warnings and the vehicle manual.", style = MaterialTheme.typography.bodySmall)
    }
    Text(if (demo) "Ask about Van 07 · synthetic" else "Ask about this car", style = MaterialTheme.typography.titleLarge)
    Text("OpenAI receives only the preview below. Leave out personal details, identifiers and keys. Confirm concerns with a mechanic.")
    listOf("What should I ask my mechanic?", "How is my fuel use?", "Is there a cooling trend?").forEach {
        AssistChip(onClick = { question = it }, enabled = !busy, label = { Text(it) })
    }
    OutlinedTextField(question, { question = it.take(400) }, Modifier.fillMaxWidth(),
        enabled = !busy, label = { Text("Question") })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReviewMode.entries.forEach { m ->
            FilterChip(mode == m, { mode = m }, enabled = !busy, label = { Text(m.name) })
        }
    }
    if (chats.lastOrNull()?.optInt("days") == days) {
        Row {
            Checkbox(followUp, { followUp = it }, enabled = !busy)
            Text("Include the last question and answer", Modifier.padding(top = 12.dp))
        }
    }
    if (days == -1) {
        FilterChip(forums, { forums = !forums }, enabled = !busy, label = { Text("Search owner forums with OpenAI") })
        if (forums) Text("One web search with Reddit and Team-BHP. Search terms may go to search providers. Allow an extra ₹3 locally. Check sources and verify any claims.")
    }
    Text("${mode.model} · approx. ₹%.2f per question. ₹%.2f of ₹200 used this month.".format(
        (AnalysisClient.estimate(mode, payload) + if (forums) 300 else 0) / 100.0, spent / 100.0))
    if (spent >= 16000) Text("At least 80% of your local allowance is used.", color = MaterialTheme.colorScheme.error)
    if (!PrivateFiles.exists(c, PrivateFiles.API)) {
        Text("Save your key in Garage → AI configuration to ask OpenAI.")
    } else {
        OutlinedButton({ preview = !preview }, enabled = !busy) { Text(if (preview) "Hide preview" else "Preview data") }
        if (preview) {
            SelectionContainer { Text(payload, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = {
                if (busy) return@Button
                busy = true
                message = ""
                preview = false
                val q = question
                scope.launch {
                    try {
                        val answer = withContext(Dispatchers.IO) {
                            val job = currentCoroutineContext()
                            AnalysisClient.explain(c, mode, payload, forums = forums) { text ->
                                job.ensureActive()
                                scope.launch { partial = text }
                            }
                        }
                        val next = (chats + JSONObject().put("question", q).put("answer", answer).put("days", days)).takeLast(20)
                        chats = next
                        question = ""
                        followUp = false
                        try {
                            withContext(Dispatchers.IO) { PrivateFiles.save(c, name, JSONArray(next).toString().toByteArray()) }
                        } catch (_: Exception) { message = "Answer received but could not save history." }
                    } catch (e: CancellationException) { throw e }
                    catch (e: AiError) { message = e.hint }
                    catch (_: Exception) { message = "Connection interrupted. Check internet and OpenAI usage before retrying." }
                    finally { busy = false; partial = "" }
                }
            }, enabled = loaded && !busy && question.isNotBlank() && !question.contains("sk-") && spent < 20000) {
                Text("Send to OpenAI · paid request")
            }
        }
    }
    if (busy) { LinearProgressIndicator(); Text(partial.ifBlank { "Reviewing your trips…" }) }
    if (message.isNotBlank()) Text(message)
    if (chats.isNotEmpty() || (!loaded && message.isNotEmpty())) {
        TextButton(enabled = !busy, onClick = {
            runCatching { PrivateFiles.remove(c, name) }.onSuccess { chats = emptyList(); loaded = true; message = "" }
                .onFailure { message = "Could not clear history." }
        }) { Text("Clear this car’s chat history") }
        chats.asReversed().forEach { item ->
            Panel(item.optString("question")) {
                Text(when (item.optInt("days")) { -1 -> "Owner question"; 0 -> "All trips"; 1 -> "24 hours"; else -> "7 days" })
                val answer = item.optString("answer")
                SelectionContainer { Text(answer.substringBefore("\n\nSources\n")) }
                answer.substringAfter("\n\nSources\n", "").lines().filter { it.startsWith("https://") }.forEach { url ->
                    TextButton({
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                            .onFailure { toast(ctx, "No browser available.") }
                    }) { Text(url) }
                }
                TextButton({
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, answer), "Share answer"))
                }) { Text("Share answer") }
            }
        }
    }
}
