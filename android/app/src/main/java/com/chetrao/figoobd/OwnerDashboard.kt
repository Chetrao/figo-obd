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

import com.chetrao.figoobd.ui.dashboard.*
import java.io.File

internal object OwnerDashboard {
    private val presets = mapOf(
        Preset.Simple to "kmpl,cost,volt,05",
        Preset.Driver to "0D,kmpl,cost,idle,km,lph",
        Preset.Enthusiast to "05:Gauge,0C:Gauge,07:Wide,04,0B,volt,0F")
    fun selected(c: Context, id: String) =
        Store.p0(c).getString("tiles_$id", presets.getValue(Preset.Simple)).orEmpty()
            .split(",").filter { it.isNotBlank() }
    private val extra = mapOf("kmpl" to ("Trip economy" to "km/L"), "cost" to ("Trip cost" to "₹"),
        "idle" to ("Idling time" to "min"), "km" to ("Trip" to "km"), "volt" to ("Adapter voltage" to "V"),
        "lph" to ("Fuel rate" to "L/h"), "co2" to ("Approx. CO₂" to "kg"))
    private val descriptions = mapOf("05" to "Coolant carries heat away from the engine.",
        "04" to "Share of available engine capacity in use.", "0C" to "Engine revolutions per minute.",
        "06" to "Immediate correction to injected fuel.", "07" to "Learned correction to injected fuel.",
        "0B" to "Air pressure in the intake manifold.", "volt" to "Voltage seen by the scanner.",
        "kmpl" to "Distance divided by estimated fuel used.", "co2" to "Fuel estimate × 2.31 kg/L petrol or 2.68 diesel.")
    private fun label(k: String) = extra[k]?.first ?: Obd.PIDS[k]?.name ?: k
    private fun unit(k: String) = extra[k]?.second ?: Obd.PIDS[k]?.unit?.let { if (it == "C") "°C" else it }.orEmpty()
    fun widgets(car: Car, keys: List<String>): List<Widget> {
        val live = LoggerService.liveMap
        val fuel = live["tripL"]
        val km = live["tripKm"]
        return keys.map { entry ->
            val k = entry.substringBefore(":")
            val value = when (k) {
                "kmpl" -> if (km != null && fuel != null && fuel > 0.01) km / fuel else null
                "cost" -> fuel?.times(car.price)
                "idle" -> live["tripIdleS"]?.div(60)
                "co2" -> when (car.fuel) { "Diesel" -> fuel?.times(2.68); "Petrol" -> fuel?.times(2.31); else -> null }
                "km" -> km
                else -> live[k]
            }
            val size = WidgetSize.entries.firstOrNull { it.name == entry.substringAfter(":") } ?: WidgetSize.Small
            val gaugeMax = when (k) { "0C" -> 8000f; "0D" -> 240f; "05" -> 140f; "volt" -> 18f; else -> 100f }
            Widget(k, label(k), value?.let { "%.1f".format(it) } ?: "—", unit(k),
                if (value == null && size == WidgetSize.Gauge) WidgetSize.Small else size,
                raw = value?.toFloat() ?: 0f, max = gaugeMax, caption = if (size == WidgetSize.Wide) descriptions[k] else null)
        }
    }

    @Composable
    fun Editor(car: Car, latest: String?, back: () -> Unit) {
        val c = LocalContext.current
        var keys by remember(car.id) { mutableStateOf(selected(c, car.id)) }
        val support by produceState<Set<String>?>(null, latest) {
            value = withContext(Dispatchers.IO) {
                latest?.let { Store.read(File(Store.dir(c), "$it.json"))?.optJSONArray("supported") }
                    ?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() }
            }
        }
        fun save(items: List<String>) {
            keys = items
            Store.p0(c).edit().putString("tiles_${car.id}", items.joinToString(",")).apply()
        }
        Page("My dashboard", car.label, back) {
            Text("Choose a starting layout. Changes save automatically for this vehicle. Edit only while parked.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { (preset, list) -> OutlinedButton({ save(list.split(",")) }) { Text(preset.label) } }
            }
            keys.forEachIndexed { i, entry ->
                val k = entry.substringBefore(":")
                Panel("${i + 1}  ·  ${label(k)}") {
                    Text(descriptions[k] ?: "Reported by the vehicle in ${unit(k).ifBlank { "sensor units" }}.")
                    FlowRow {
                        TextButton({ save(keys.toMutableList().apply { add(i - 1, removeAt(i)) }) }, enabled = i > 0) { Text("Up") }
                        TextButton({ save(keys.toMutableList().apply { add(i + 1, removeAt(i)) }) }, enabled = i < keys.lastIndex) { Text("Down") }
                        TextButton({ save(keys - entry) }) { Text("Remove") }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        WidgetSize.entries.filter { it != WidgetSize.Gauge || k in listOf("05","0C","0D","04","volt","11","2F") }.forEach { size ->
                            FilterChip(entry.substringAfter(":", "Small") == size.name, {
                                save(keys.toMutableList().apply { set(i, "$k:${size.name}") })
                            }, label = { Text(size.label) })
                        }
                    }
                }
            }
            Text("What my car reports", style = MaterialTheme.typography.titleLarge)
            Text("Support comes from the last recorded trip. A dash means no live value.")
            (extra.keys + Obd.PIDS.keys).filter { id -> keys.none { it.substringBefore(":") == id } }.forEach { k ->
                val missing = k !in extra && support?.contains(k) == false && !LoggerService.liveMap.containsKey(k)
                val w = widgets(car, listOf(k)).first()
                OutlinedButton({ save(keys + k) }, enabled = !missing, modifier = Modifier.fillMaxWidth()) {
                    Text(if (missing) "${label(k)} · unavailable" else "+ ${w.label}   ${w.value} ${w.unit}")
                }
            }
        }
    }
}
