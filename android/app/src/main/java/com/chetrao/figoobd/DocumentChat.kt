package com.chetrao.figoobd

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.chetrao.figoobd.manual.Outcome
import com.chetrao.figoobd.manual.PdfExtract
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private class LibraryError(val hint: String) : Exception()
private suspend fun readPages(c: Context, uri: Uri): List<String> {
    val bytes = c.readLimited(uri, 20 * 1024 * 1024)
    if (!String(bytes, 0, minOf(bytes.size, 5)).startsWith("%PDF-")) {
        if (bytes.size > 2_000_000 || bytes.contains(0)) throw LibraryError("Choose a text PDF or UTF-8 text file.")
        return listOf(bytes.decodeToString(throwOnInvalidSequence = true).trim())
    }
    val job = currentCoroutineContext().job
    return PdfExtract.extract(c, bytes, { _, _ -> }, { !job.isActive }).map { it.text }
}

private fun runFlow(endpoint: String, token: String, input: String): String {
    val url = URL(endpoint)
    if (url.protocol != "https" || url.host.isBlank() || url.userInfo != null || url.query != null ||
        url.ref != null || !url.path.matches(Regex("/api/v1/run/[a-zA-Z0-9_-]+")))
        throw LibraryError("Enter your trusted HTTPS Langflow run URL ending in /api/v1/run/flow-id.")
    val http = url.openConnection() as HttpsURLConnection
    try {
        http.instanceFollowRedirects = false
        http.connectTimeout = 10000
        http.readTimeout = 45000
        http.requestMethod = "POST"
        http.doOutput = true
        http.setRequestProperty("Content-Type", "application/json")
        http.setRequestProperty("x-api-key", token)
        val body = JSONObject().put("input_value", input).put("input_type", "chat").put("output_type", "chat")
            .put("session_id", java.util.UUID.randomUUID().toString())
        http.outputStream.use { it.write(body.toString().toByteArray()) }
        if (http.responseCode != 200) throw LibraryError("Langflow returned HTTP ${http.responseCode}. Check your flow and permissions.")
        val text = http.inputStream.bufferedReader().use { r ->
            val buf = CharArray(4096)
            val out = StringBuilder()
            while (true) {
                val count = r.read(buf)
                if (count < 0) break
                require(out.length + count <= 512000)
                out.append(buf, 0, count)
            }
            out.toString()
        }
        return JSONObject(text).getJSONArray("outputs").getJSONObject(0).getJSONArray("outputs")
            .getJSONObject(0).getJSONObject("results").getJSONObject("message").getString("text").take(3000)
    } finally { http.disconnect() }
}

internal fun ownerSources(c: Context, carId: String): Pair<List<Source>, List<Source>> {
    val file = "library_$carId"
    val library = if (PrivateFiles.exists(c, file))
        JSONArray(String(PrivateFiles.read(c, file))).rows().map { Source.from(it) }
    else emptyList()
    val entries = records(c, carId).filter { it.optString("kind") == "service" }.mapIndexed { i, r ->
        Source("Service ${i+1}", listOf(listOf(r.optString("date"), r.optString("odo") + " km",
            r.optString("title"), r.optString("notes")).joinToString(" • ")))
    }
    return library to entries
}

internal fun matchOwnerSources(c: Context, car: Car, question: String, sources: List<Source>,
                              sample: Boolean): Pair<List<Passage>, String> {
    val bills = DocumentIndex.search(sources, question)
    if (sample) return bills to ""
    val answer = Manuals.shelf(c).ask(car.id, Manuals.facts(car), question).second
    val pages = if (answer.outcome == Outcome.Answered) answer.sources.map {
        Passage("Manual · PDF p. ${it.page + 1}", it.quote, 1.0)
    } else emptyList()
    val notice = if (answer.outcome == Outcome.Clarify || answer.sources.any { it.warning })
        answer.message else ""
    return (bills.take(2) + pages + bills.drop(2)).take(5) to notice
}

@Composable
internal fun DocumentChat(car: Car, back: () -> Unit, manuals: () -> Unit) {
    PrivateScreen()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = "library_${car.id}"
    var library by remember { mutableStateOf<List<Source>>(emptyList()) }
    var entries by remember { mutableStateOf<List<Source>>(emptyList()) }
    var ready by remember { mutableStateOf(false) }
    var sample by remember { mutableStateOf(false) }
    var activeManual by remember { mutableStateOf("No active manual") }
    var pending by remember { mutableStateOf<Source?>(null) }
    var history by remember { mutableStateOf<List<Exchange>>(emptyList()) }
    var question by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var useFlow by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: AiError) { status = e.hint }
            catch (e: com.chetrao.figoobd.manual.ManualError) { status = e.message ?: "Check your PDF." }
            catch (e: LibraryError) { status = e.hint }
            catch (_: Exception) { status = "Could not complete this step. Check your files, connection or AI settings." }
            finally { busy = false }
        }
    }
    LaunchedEffect(file) {
        work {
            val sources = withContext(Dispatchers.IO) { ownerSources(c, car.id) }
            library = sources.first
            entries = sources.second
            activeManual = withContext(Dispatchers.IO) {
                Manuals.shelf(c).shelf(car.id).active?.let { "Active manual • ${it.pages} pages" } ?: "No active manual"
            }
            ready = true
        }
    }
    fun save(next: List<Source>) = work {
        withContext(Dispatchers.IO) {
            val bytes = JSONArray(next.map { it.json() }).toString().toByteArray()
            if (bytes.size > 6000000) throw LibraryError("Library full. Remove a document first.")
            if (next.isEmpty()) PrivateFiles.remove(c, file) else PrivateFiles.save(c, file, bytes)
        }
        history = emptyList()
        preview = false
        library = next
        pending = null
        status = "Library updated on this phone."
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work {
            val pages = withContext(Dispatchers.IO) { readPages(c, uri) }
            if (pages.all { it.isBlank() }) throw LibraryError("No readable text. Use OCR or add a service entry first.")
            if (library.any { it.pages == pages }) throw LibraryError("Already in this car’s library.")
            val label = "Bill " + generateSequence(1) { it + 1 }.first { n -> library.none { it.label == "Bill $n" } }
            pending = Source(label, pages)
        }
    }
    val types = arrayOf("application/pdf", "text/plain")
    Page("Manual & service chat", if (sample) "Synthetic Figo example" else "${car.name} • ${car.year} ${car.model}", back) {
        TextButton({
            sample = !sample
            preview = false
            history = emptyList()
            question = if (sample) "Was the air filter replaced?" else ""
            status = ""
        }, enabled = !busy) { Text(if (sample) "Exit sample" else "Try a synthetic Figo example") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
        if (sample || ready) {
            Panel(if (sample) "Sample guide + bill • fictional" else "${library.size} bills • ${entries.size} service entries") {
                if (!sample) {
                    Text(activeManual)
                    OutlinedButton(manuals, enabled = !busy) { Text("Add or manage owner manual") }
                }
                Text("Search on this phone. Ask one specific question per turn. Check the original before making a decision.")
                OutlinedTextField(question, { question = it.take(400) }, Modifier.fillMaxWidth(),
                    label = { Text("Ask about a part or symptom") }, enabled = !busy)
                Button({
                    val q = question.trim()
                    val sources = if (sample) DocumentIndex.sample else library + entries
                    work {
                        val (hits, notice) = withContext(Dispatchers.IO) {
                            matchOwnerSources(c, car, q, sources, sample)
                        }
                        status = notice
                        history = (listOf(Exchange(q, hits)) + history).take(5)
                        preview = false
                        question = ""
                    }
                }, enabled = question.isNotBlank() && !busy) { Text("Find evidence") }
            }
            history.firstOrNull()?.let { turn ->
                Panel(turn.question) {
                    if (turn.matches.isEmpty()) Text("No supporting passage. Check the selected car, add a source or try the part name.")
                    if (turn.reply.isNotBlank()) Text(turn.reply)
                    turn.matches.forEachIndexed { i, p ->
                        Text("[D${i+1}] ${p.source}", style = MaterialTheme.typography.labelLarge)
                        Text(p.text)
                    }
                    if (turn.matches.isNotEmpty()) {
                        Text("These are search matches. They cannot establish that a vehicle is safe to drive.")
                        OutlinedButton({ preview = !preview }, enabled = !busy) { Text(if (preview) "Cancel" else "Explain with AI or Langflow") }
                        if (preview) {
                            Text("Only the question and extracts above will be sent. Check for personal details. Your provider may retain data and charge fees.")
                            TextButton({ useFlow = !useFlow }, enabled = !busy) { Text(if (useFlow) "Switch to OpenAI" else "Use my Langflow server") }
                            if (useFlow) {
                                OutlinedTextField(endpoint, { endpoint = it.trim().take(512) }, label = { Text("Trusted HTTPS run URL") }, enabled = !busy)
                                OutlinedTextField(token, { token = it.trim().take(512) }, label = { Text("Langflow key • session only") },
                                    visualTransformation = PasswordVisualTransformation(), enabled = !busy)
                            } else Text("OpenAI Standard • estimated ₹${AnalysisClient.estimate(ReviewMode.Standard, turn.payload()) / 100.0} at indicative rates.")
                            Button({
                                work {
                                    val answer = withContext(Dispatchers.IO) {
                                        if (useFlow) runFlow(endpoint, token, turn.payload())
                                        else AnalysisClient.explain(c, ReviewMode.Standard, turn.payload()) {}
                                    }
                                    history = listOf(turn.copy(reply = turn.checked(answer))) + history.drop(1)
                                    preview = false
                                }
                            }, enabled = !busy && (!useFlow || (endpoint.isNotBlank() && token.isNotBlank()))) {
                                Text(if (useFlow) "Send to Langflow" else "Send to OpenAI")
                            }
                        }
                    }
                }
                history.drop(1).forEach { old -> Panel(old.question) {
                    Text(old.reply.ifBlank { old.matches.firstOrNull()?.text ?: "No supporting passage." })
                    old.matches.forEachIndexed { i, p -> Text("[D${i+1}] ${p.source}") }
                } }
                TextButton({ history = emptyList(); preview = false }, enabled = !busy) { Text("Clear conversation") }
            }
            if (!sample) Panel("Manage sources") {
                Text("Service bills • text PDFs up to 20 MiB or UTF-8 TXT. Extracted text is encrypted here and excluded from backup. Keep your originals. Scans require OCR.")
                OutlinedButton({ picker.launch(types) }, enabled = !busy) { Text("Add service bill") }
                library.forEach { doc ->
                    Text("${doc.label} • ${doc.pages.size} pages\n" + doc.pages.first { it.isNotBlank() }.take(90))
                    TextButton({ save(library - doc) }, enabled = !busy) { Text("Remove ${doc.label} from chat") }
                }
            }
        }
    }
    pending?.let { doc ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("Confirm ${doc.label} for ${car.name}") },
            text = { Text("Verify model, year and vehicle. This bill is used for chat only.\n\n" +
                doc.pages.first { it.isNotBlank() }.take(240) + "\n\n${doc.pages.count { it.isBlank() }} pages without text.") },
            confirmButton = { Button({ save(library.filterNot { it.label == doc.label } + doc) }, enabled = !busy) { Text("Confirm") } },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } })
    }
}
