package com.chetrao.figoobd

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.model.Fmt
import kotlinx.coroutines.*

@Composable
internal fun TripAnalysisScreen(car: Car, days: Int, back: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val snapshot by produceState<AppBridge.ReviewData?>(null, car.id, days) {
        value = withContext(Dispatchers.IO) {
            try {
                AppBridge.readReview(context, car.id, days)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { AppBridge.ReviewData(null, 0) }
        }
    }
    val period = when (days) { 1 -> "Last 24 hours"; 7 -> "Last 7 days"; else -> "All trips" }
    var preview by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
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
            Text("AI explanation", style = MaterialTheme.typography.titleLarge)
            Text("OpenAI can explain recurring readings and suggest questions for your mechanic. This uses paid API credit. No data is sent until you confirm.")
            Text("Your computer relays these totals and the latest ${data.getJSONArray("recentNewestFirst").length()} trip summaries. No names, VIN, timestamps or raw samples.")
            OutlinedButton(onClick = { preview = !preview }, enabled = !busy) {
                Text(if (preview) "Hide data" else "Review data before sending")
            }
            if (preview) {
                SelectionContainer { Text(data.toString(2), style = MaterialTheme.typography.bodySmall) }
                Text("Connect by USB and start the CarPulse relay on your computer. Enter its temporary eight-digit code here. Never enter an API key.")
                OutlinedTextField(value = code, onValueChange = { s ->
                    if (s.length <= 8 && s.all { it in '0'..'9' }) code = s
                }, enabled = !busy, label = { Text("Relay code") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth())
                Button(enabled = code.length == 8 && !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                    val pin = code
                    busy = true
                    report = null
                    code = ""
                    scope.launch {
                        try {
                            report = withContext(Dispatchers.IO) { AnalysisClient.explain(data.toString(), pin) }
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) {
                            report = "Could not get a report. Check the USB relay and internet connection. A timed-out request may still incur a charge."
                        } finally { busy = false; preview = false }
                    }
                }) { Text("Send summary to OpenAI") }
            }
            if (busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Reviewing your trips…") }
            report?.let {
                SelectionContainer { Text(it, style = MaterialTheme.typography.bodyLarge) }
                Text("Confirm concerns with a qualified mechanic. Follow dashboard warnings and the owner’s manual.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
