package com.chetrao.figoobd

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.ui.shell.DetailShell
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
internal fun Page(title: String, subtitle: String, back: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    DetailShell(title, subtitle = subtitle, onBack = back) { m ->
        Column(m.imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = body)
    }
}

@Composable
internal fun Panel(heading: String, body: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(heading, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            body()
        }
    }
}

@Composable
internal fun PrivateScreen() {
    val window = (LocalContext.current as? Activity)?.window
    DisposableEffect(window) {
        val secure = WindowManager.LayoutParams.FLAG_SECURE
        val wasSecure = window?.attributes?.flags?.and(secure) == secure
        window?.addFlags(secure)
        onDispose { if (!wasSecure) window?.clearFlags(secure) }
    }
}

@Composable
internal fun AiSettings(back: () -> Unit) {
    PrivateScreen()
    val c = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(PrivateFiles.exists(c, PrivateFiles.API)) }
    var key by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun run(done: String, action: () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                key = ""
                saved = PrivateFiles.exists(c, PrivateFiles.API)
                message = done
            } catch (e: CancellationException) { throw e }
            catch (e: AiError) { message = e.hint }
            catch (_: Exception) { message = "Could not complete this action. Check your internet or replace the stored key." }
            finally { busy = false }
        }
    }
    Page("AI configuration", "OpenAI · Personal use", back) {
        Panel(if (saved) "Key saved on this phone" else "Connect your OpenAI project") {
            Text("Your phone contacts OpenAI directly. Trip summaries work offline. Each paid question requires your confirmation.")
            if (BuildConfig.DEBUG) Text("Test build with a public signing key. Only install trusted updates. Use a separate restricted, revocable project key. A malicious update could read it.",
                color = MaterialTheme.colorScheme.error)
            Text("Android Keystore protects the key at rest. It stays out of backups. Clear your clipboard after pasting.")
            OutlinedTextField(key, { key = it.trim().take(510) }, Modifier.fillMaxWidth(),
                label = { Text(if (saved) "Replacement key" else "OpenAI API key") },
                singleLine = true, enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
            val valid = AnalysisClient.valid(key)
            if (key.isNotBlank() && !valid) Text("Check that you pasted the complete sk- key.")
            Button(enabled = !busy && valid, onClick = {
                val candidate = key
                run("Key saved.") { PrivateFiles.save(c, PrivateFiles.API, candidate.toByteArray()) }
            }) { Text(if (saved) "Replace saved key" else "Save key") }
            OutlinedButton(enabled = !busy && (valid || (saved && key.isBlank())), onClick = {
                val candidate = key
                run(if (valid) "Connected. Key saved." else "Connected to OpenAI.") {
                    AnalysisClient.test(candidate.ifBlank { String(PrivateFiles.read(c, PrivateFiles.API)) })
                    if (candidate.isNotBlank()) PrivateFiles.save(c, PrivateFiles.API, candidate.toByteArray())
                }
            }) { Text(if (valid) "Test connection & save" else "Test connection") }
            Text("The test checks model access without sending trips or generating a response.", style = MaterialTheme.typography.bodySmall)
            if (saved) TextButton(enabled = !busy, onClick = {
                run("Removed from this phone. Revoke it separately in OpenAI if needed.") { PrivateFiles.remove(c, PrivateFiles.API) }
            }) { Text("Remove key") }
            if (busy) LinearProgressIndicator()
            if (message.isNotBlank()) Text(message)
        }
        Panel("Monthly allowance") {
            Text("₹%.2f of ₹200 used on this phone".format(AnalysisClient.spent(c) / 100.0))
            Text("Estimated at ₹90 per USD. Timeouts can retain a reservation. Check actual charges in OpenAI. This local limit cannot cap your account bill.")
        }
    }
}
