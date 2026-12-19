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

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max

internal data class Bill(val items: String, val shop: String, val date: String, val odo: String,
    val cost: String, val next: String, val due: String)

internal fun billDraft(data: JSONObject): Bill {
    fun number(k: String) = data.optLong(k, -1).takeIf { it in 0..99999999 }?.toString().orEmpty()
    fun visible(k: String) = if (data.isNull(k)) "" else data.optString(k).trim().take(120)
    return Bill(visible("items"), visible("shop"), dateOf(visible("date"))?.toString().orEmpty(), number("odo"),
        data.optDouble("cost").takeIf { it in 0.0..100000000.0 }?.toString().orEmpty(),
        number("nextKm"), dateOf(visible("due"))?.toString().orEmpty())
}

private const val PROMPT = "Read the vehicle service invoice as JSON. Return only items (comma-separated completed work, no proposed work), " +
    "shop (business name only), date (YYYY-MM-DD), odo (integer kilometres), cost (numeric total in INR), " +
    "nextKm (printed next odometer), due (printed next date as YYYY-MM-DD). Use null when unclear or absent. Never invent intervals."

private fun preview(c: Context, uri: Uri): Bitmap {
    val resolver = c.contentResolver
    if (resolver.getType(uri) == "application/pdf") {
        return requireNotNull(resolver.openFileDescriptor(uri, "r")).use { fd ->
            PdfRenderer(fd).use { pdf ->
                pdf.openPage(0).use { page ->
                    val scale = 1600.0 / max(page.width, page.height)
                    Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888).also {
                        it.eraseColor(android.graphics.Color.WHITE)
                        page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    }
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val size = info.size
        val scale = minOf(1.0, 1600.0 / max(size.width, size.height))
        decoder.setTargetSize((size.width * scale).toInt(), (size.height * scale).toInt())
    }
}

@Composable
internal fun ReadBill(uri: Uri, apply: (Bill) -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<Bill?>(null) }
    Text("Attachment stays local unless you explicitly send the preview to OpenAI.")
    OutlinedButton({
        busy = true
        scope.launch {
            bitmap = withContext(Dispatchers.IO) { runCatching { preview(c, uri) }.getOrNull() }
            status = if (bitmap == null) "Could not preview this file. Enter the service manually." else ""
            busy = false
        }
    }, enabled = !busy) { Text("Preview bill for AI entry") }
    bitmap?.let { page ->
        Image(page.asImageBitmap(), "Invoice page to send", Modifier.fillMaxWidth())
        Text("Only this image is sent, including all visible personal data. Use a redacted copy. PDF preview covers page one only. Paid request, typically under ₹1 at the assumed rates.")
        if (!PrivateFiles.exists(c, PrivateFiles.API)) Text("Set up OpenAI in Garage first.")
        else Button({
            busy = true
            status = ""
            scope.launch {
                try {
                    draft = withContext(Dispatchers.IO) {
                        val out = ByteArrayOutputStream()
                        check(page.compress(Bitmap.CompressFormat.JPEG, 90, out))
                        val image = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        billDraft(JSONObject(AnalysisClient.explain(c, ReviewMode.Standard, PROMPT, image) {}))
                    }
                    bitmap = null
                } catch (e: AiError) { status = e.hint }
                catch (_: Exception) { status = "Could not read the invoice. Check usage before retrying." }
                finally { busy = false }
            }
        }, enabled = !busy) { Text("Send this image to OpenAI") }
    }
    if (busy) LinearProgressIndicator()
    if (status.isNotEmpty()) Text(status)
    draft?.let { bill ->
        Text("Check against the bill · ${bill.shop} · ${bill.date} · ${bill.odo} km · ₹${bill.cost}")
        Text(bill.items)
        OutlinedButton({ apply(bill); draft = null }) { Text("Use draft in form") }
    }
}
