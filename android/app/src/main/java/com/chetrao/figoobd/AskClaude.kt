package com.chetrao.figoobd

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** Packages the car's data and hands it to the Claude app (or any app the user picks) with a ready-made question. */
object AskClaude {
    const val CLAUDE_PKG = "com.anthropic.claude"

    fun share(c: Context, days: Int, what: String) {
        try {
            val since = if (days <= 0) 0L else System.currentTimeMillis() - days * 86_400_000L
            val export = Store.buildExport(c, since)
            val trips = export.getJSONArray("trips").length()
            val dir = File(c.cacheDir, "shared").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "carpulse-${Store.stamp()}.json")
            file.writeText(export.toString())
            val uri = FileProvider.getUriForFile(c, c.packageName + ".files", file)
            val car = CarStore.active(c)
            val carDesc = car?.let { "${it.year} ${it.make} ${it.model} ${it.engineL} L ${it.fuel}".replace("  ", " ").trim() } ?: "my car"
            val odo = car?.let { "%,.0f km".format(CarStore.currentOdo(c, it)) } ?: "unknown km"
            val prompt = """This is CarPulse OBD-II data from my $carDesc (odometer about $odo): $what, $trips trip(s).
Please review my car's health from it:
1. What needs attention now, with the likely cause and how urgent it is.
2. What to ask my mechanic at the next service.
3. Anything that looks like an early warning of a bigger repair.
4. How I can drive more efficiently, based on the trips.
Keep it plain-English and practical."""
            val base = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, prompt)
                putExtra(Intent.EXTRA_SUBJECT, "CarPulse data for Claude")
                clipData = ClipData.newRawUri("CarPulse data", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                c.startActivity(Intent(base).setPackage(CLAUDE_PKG).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                try {
                    c.startActivity(Intent(base).setType("text/plain").setPackage(CLAUDE_PKG).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e2: ActivityNotFoundException) {
                    Toast.makeText(c, "Claude app not found: pick an app to send the file to.", Toast.LENGTH_LONG).show()
                    c.startActivity(Intent.createChooser(base, "Send CarPulse data to…").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        } catch (e: Exception) {
            Toast.makeText(c, "Could not prepare the data: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
