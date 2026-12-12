@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.chetrao.figoobd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Teal = Color(0xFF0F8B8D)
private val Orange = Color(0xFFF0581F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarStore.migrate(this)
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF4FC3C5), secondary = Orange) else lightColorScheme(primary = Teal, secondary = Orange)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { App() }
            }
        }
    }
}

private fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_LONG).show()
private fun f0(v: Double?) = if (v == null || v.isNaN()) "–" else "%.0f".format(v)
private fun f1(v: Double?) = if (v == null || v.isNaN()) "–" else "%.1f".format(v)
private fun f2(v: Double?) = if (v == null || v.isNaN()) "–" else "%.2f".format(v)
private fun rupees(v: Double) = "₹" + "%,.0f".format(v)
private fun dur(s: Double): String { val m = (s / 60).toInt(); return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m ${(s % 60).toInt()}s" }
private fun day(t: Long) = SimpleDateFormat("EEE d MMM, h:mm a", Locale.getDefault()).format(Date(t))

private fun btAllowed(c: Context) = Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

@Composable
fun App() {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    var dataVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { dataVersion++ }
    LaunchedEffect(Unit) {
        val need = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31 && !btAllowed(ctx)) need.add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) perms.launch(need.toTypedArray())
    }
    val refresh: () -> Unit = { dataVersion++ }
    val car = remember(dataVersion, tick / 15) { CarStore.active(ctx) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                val items = listOf("Home" to Icons.Filled.Home, "Trips" to Icons.Filled.DateRange, "Health" to Icons.Filled.Favorite, "Fuel" to Icons.Filled.ShoppingCart, "Garage" to Icons.Filled.Settings)
                items.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(icon, label) }, label = { Text(label) })
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (car == null && tab != 4) NoCar { tab = 4 }
            else when (tab) {
                0 -> HomeScreen(car!!, tick, refresh)
                1 -> TripsScreen(car!!, tick)
                2 -> HealthScreen(tick)
                3 -> FuelScreen(car!!, dataVersion, refresh)
                else -> GarageScreen(dataVersion, refresh)
            }
        }
    }
}

@Composable
fun NoCar(go: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Welcome to CarPulse", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Add your car and pick your OBD-II Bluetooth adapter to get started.")
        Spacer(Modifier.height(16.dp))
        Button(onClick = go) { Text("Add my car") }
    }
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
fun StatBox(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Column(modifier.padding(vertical = 4.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun StatRow(vararg items: Pair<String, String>) {
    Row(Modifier.fillMaxWidth()) { items.forEach { (k, v) -> StatBox(k, v, Modifier.weight(1f)) } }
}

@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), content = content)
}

// ======================================================================== HOME
@Composable
fun HomeScreen(car: Car, tick: Int, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val running = LoggerService.instance != null
    val live = LoggerService.liveMap
    val last = remember(tick / 10) { CarStore.trips(ctx).firstOrNull { it.carId == car.id } }
    Screen {
        Text(car.label, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("${"%,.0f".format(CarStore.currentOdo(ctx, car))} km · ${car.fuel} · ${car.engineL} L", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Section("Logging") {
            val st = if (running) LoggerService.status else "Off"
            Text(st, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = if (st == "Logging") Teal else if (running) Orange else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row {
                Button(onClick = {
                    if (!btAllowed(ctx)) { toast(ctx, "Allow Nearby devices for CarPulse in Settings"); return@Button }
                    if (car.adapter.isBlank()) { toast(ctx, "Pick your adapter in Garage first"); return@Button }
                    CarStore.sync(ctx, car)
                    ctx.startForegroundService(Intent(ctx, LoggerService::class.java)); refresh()
                }, enabled = !running) { Text("Start logging") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { ctx.stopService(Intent(ctx, LoggerService::class.java)); refresh() }, enabled = running) { Text("Stop") }
            }
            Text("Leave it on: it finds the adapter and records every drive by itself, even with the screen off.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (running && live.containsKey("0C")) {
            Section("Live") {
                Row(Modifier.fillMaxWidth()) {
                    StatBox("Engine", f0(live["0C"]) + " rpm", Modifier.weight(1f), Orange)
                    StatBox("Speed", f0(live["0D"]) + " km/h", Modifier.weight(1f), Teal)
                }
                StatRow("Coolant" to f0(live["05"]) + " °C", "Battery" to f1(live["volt"]) + " V", "Fuel" to f1(live["lph"]) + " L/h")
                if (live.containsKey("tripS")) StatRow("This trip" to dur(live["tripS"] ?: 0.0), "Distance" to f1(live["tripKm"]) + " km", "Cost" to rupees((live["tripL"] ?: 0.0) * car.price))
            }
        }
        if (last != null) {
            Section("Last trip · ${day(last.start)}") {
                StatRow("Distance" to f1(last.km) + " km", "Mileage" to (if (last.kmpl.isNaN()) "–" else f1(last.kmpl) + " km/L"), "Cost" to rupees(last.cost))
                StatRow("Time" to dur(last.mins * 60), "Idling" to dur(last.idleS), "Score" to (if (last.score < 0) "–" else last.score.toString()))
                last.tips.firstOrNull()?.let { Text("Tip: $it", fontSize = 14.sp) }
            }
        }
    }
}

// ======================================================================== TRIPS
@Composable
fun TripsScreen(car: Car, tick: Int) {
    val ctx = LocalContext.current
    var ver by remember { mutableIntStateOf(0) }
    val trips = remember(tick / 10, ver) { CarStore.trips(ctx).filter { it.carId == car.id } }
    var open by remember { mutableStateOf<TripSum?>(null) }
    val now = Calendar.getInstance()
    val weekStart = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, firstDayOfWeek); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }.timeInMillis
    val monthStart = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }.timeInMillis
    Screen {
        Text("Driving statistics", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        for ((name, from) in listOf("This week" to weekStart, "This month" to monthStart)) {
            val l = trips.filter { it.start >= from }
            val km = l.sumOf { it.km }; val fuel = l.sumOf { it.fuelL }
            val scored = l.filter { it.score >= 0 }
            Section("$name · ${l.size} trips") {
                StatRow("Distance" to f0(km) + " km", "Fuel" to f1(fuel) + " L", "Cost" to rupees(l.sumOf { it.cost }))
                StatRow("Mileage" to (if (fuel > 0.1) f1(km / fuel) + " km/L" else "–"), "Driving" to dur(l.sumOf { it.mins * 60 }), "Avg score" to (if (scored.isEmpty()) "–" else (scored.sumOf { it.score } / scored.size).toString()))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Trips", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (trips.isEmpty()) Text("No trips yet. Start logging and drive.")
        trips.take(60).forEach { t ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { open = t }, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(day(t.start), fontWeight = FontWeight.SemiBold)
                        Text("${f1(t.km)} km · ${dur(t.mins * 60)} · ${if (t.kmpl.isNaN()) "–" else f1(t.kmpl) + " km/L"} · ${rupees(t.cost)}", fontSize = 13.sp)
                    }
                    if (t.score >= 0) Text(t.score.toString(), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scoreColor(t.score))
                }
            }
        }
    }
    open?.let { t -> TripDialog(t, car, { open = null }, { CarStore.deleteTrip(ctx, t.id); open = null; ver++ }) }
}

fun scoreColor(s: Int) = when { s >= 80 -> Color(0xFF1D7F45); s >= 60 -> Color(0xFFB06000); else -> Color(0xFFD63A2F) }

@Composable
fun TripDialog(t: TripSum, car: Car, close: () -> Unit, delete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = close, confirmButton = { TextButton(onClick = close) { Text("Close") } },
        dismissButton = { TextButton(onClick = { if (confirm) delete() else confirm = true }) { Text(if (confirm) "Tap again to delete" else "Delete trip") } },
        title = { Text(day(t.start)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (t.score >= 0) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.score.toString(), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = scoreColor(t.score))
                    Text("  driving score", fontSize = 15.sp)
                }
                StatRow("Distance" to f1(t.km) + " km", "Fuel" to f2(t.fuelL) + " L", "Cost" to rupees(t.cost))
                StatRow("Mileage" to (if (t.kmpl.isNaN()) "–" else f1(t.kmpl)), "Top speed" to f0(t.maxSpd), "Idling" to dur(t.idleS))
                Spacer(Modifier.height(6.dp))
                Text("Harsh acceleration ${t.hardAcc} · harsh braking ${t.hardBrk}", fontSize = 13.sp)
                Text("Above ${"%,d".format(t.revThr)} rpm ${dur(t.overRevS)} · above 100 km/h ${dur(t.speedingS)} · lugging ${dur(t.lugS)}", fontSize = 13.sp)
                if (t.speeds.size > 2) { Spacer(Modifier.height(8.dp)); Text("Speed", fontSize = 12.sp); SpeedChart(t.speeds) }
                Spacer(Modifier.height(8.dp))
                t.tips.forEach { Text("• $it", fontSize = 14.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                if (t.score < 0) Text("Score needs at least 2 minutes of moving.", fontSize = 12.sp)
            }
        })
}

@Composable
fun SpeedChart(pts: List<Pair<Float, Float>>) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val tMax = pts.last().first.coerceAtLeast(1f)
        val vMax = (pts.maxOf { it.second }).coerceAtLeast(20f) * 1.1f
        for (g in 1..3) { val y = size.height * g / 4f; drawLine(grid, Offset(0f, y), Offset(size.width, y)) }
        val p = Path()
        pts.forEachIndexed { i, (t, v) ->
            val x = t / tMax * size.width; val y = size.height - v / vMax * size.height
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, color, style = Stroke(width = 4f))
    }
}

// ======================================================================== HEALTH
@Composable
fun HealthScreen(tick: Int) {
    val ctx = LocalContext.current
    val running = LoggerService.instance != null
    val rows = remember(tick / 3) { HealthBoard.build(ctx) }
    Screen {
        Text("Health", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("🟢 healthy · 🟡 keep an eye on · 🔴 needs attention · ⚪ not measured yet. A guide, not a mechanic's diagnosis.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Section("Ask Claude about my car") {
            Text("Sends your data and a ready-made question straight to the Claude app for a full health review. Nothing to save or upload.", fontSize = 13.sp)
            Row {
                Button(onClick = { AskClaude.share(ctx, 1, "the last 24 hours") }, Modifier.weight(1f).padding(end = 4.dp)) { Text("Today") }
                Button(onClick = { AskClaude.share(ctx, 7, "the last 7 days") }, Modifier.weight(1f).padding(end = 4.dp)) { Text("7 days") }
                Button(onClick = { AskClaude.share(ctx, 0, "all recorded trips") }, Modifier.weight(1f)) { Text("All") }
            }
        }
        Section("Run a test") {
            fun need(): Boolean { if (!running) toast(ctx, "Start logging first (Home tab)"); return running }
            Button(onClick = { if (need()) { LoggerService.snapshotRequested = true; toast(ctx, "Health check requested") } }, Modifier.fillMaxWidth()) { Text("Full health check") }
            OutlinedButton(onClick = { if (need()) { LoggerService.o2Requested = true; toast(ctx, "O2 test: hold about 2,000 rpm for 8 seconds") } }, Modifier.fillMaxWidth()) { Text("O2 sensor test (8 s, engine warm)") }
            Row {
                OutlinedButton(onClick = { if (need()) { LoggerService.acCancel = false; LoggerService.acRequested = true } }, Modifier.weight(2f)) { Text("A/C test (7 min, parked)") }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { LoggerService.acCancel = true }, Modifier.weight(1f)) { Text("Cancel") }
            }
            if (LoggerService.acText.isNotBlank()) Text(LoggerService.acText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Orange)
        }
        rows.forEach { r ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(r.icon() + "  " + r.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(r.verdict, fontSize = 14.sp)
                    Text(r.about, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ======================================================================== FUEL
@Composable
fun FuelScreen(car: Car, version: Int, refresh: () -> Unit) {
    val ctx = LocalContext.current
    var adding by remember { mutableStateOf(false) }
    val fills = remember(version) { CarStore.fills(ctx, car.id).reversed() }
    val tanks = remember(version) { CarStore.tanks(ctx, car) }
    Screen {
        Text("Fuel", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Button(onClick = { adding = true }, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Add, null); Text("  Log a fill-up") }
        Section("Real mileage (tank to tank)") {
            if (tanks.isEmpty()) Text("Fill to full, log it, and log the next full fill. Real mileage appears after the second full tank.")
            else {
                val km = tanks.sumOf { it.km }; val l = tanks.sumOf { it.litres }; val cost = tanks.sumOf { it.cost }
                StatRow("Average" to f1(km / l) + " km/L", "Last tank" to f1(tanks.first().kmpl) + " km/L", "Cost/km" to "₹" + f2(cost / km))
                val t = tanks.first()
                if (t.estL > 1) {
                    val factor = t.litres / t.estL * car.cal
                    Text("The app estimated ${f1(t.estL)} L for that tank; the pump says ${f1(t.litres)} L.", fontSize = 13.sp)
                    if (kotlin.math.abs(factor - car.cal) > 0.03) TextButton(onClick = {
                        CarStore.upsert(ctx, car.copy(cal = Math.round(factor * 100) / 100.0)); CarStore.setActive(ctx, car.id); refresh(); toast(ctx, "Fuel estimate calibrated")
                    }) { Text("Calibrate fuel estimate (×${f2(factor)})") }
                }
            }
        }
        Text("Fill-ups", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (fills.isEmpty()) Text("None logged yet.")
        fills.forEach { x ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(x.time))} · ${"%,.0f".format(x.odo)} km", fontWeight = FontWeight.SemiBold)
                        Text("${f2(x.litres)} L · ${rupees(x.total)} · ₹${f2(if (x.litres > 0) x.total / x.litres else 0.0)}/L${if (x.full) " · full" else " · partial"}", fontSize = 13.sp)
                    }
                    IconButton(onClick = { CarStore.deleteFill(ctx, car.id, x.id); refresh() }) { Icon(Icons.Filled.Delete, "Delete") }
                }
            }
        }
    }
    if (adding) FillDialog(car, { adding = false }) { f -> CarStore.addFill(ctx, car.id, f); adding = false; refresh() }
}

@Composable
fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier.fillMaxWidth().padding(vertical = 2.dp))
}

@Composable
fun FillDialog(car: Car, close: () -> Unit, save: (Fill) -> Unit) {
    val ctx = LocalContext.current
    var odo by remember { mutableStateOf("%.0f".format(CarStore.currentOdo(ctx, car))) }
    var litres by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    var full by remember { mutableStateOf(true) }
    AlertDialog(onDismissRequest = close, title = { Text("Log a fill-up") },
        confirmButton = {
            TextButton(onClick = {
                val o = odo.toDoubleOrNull(); val l = litres.toDoubleOrNull(); val tt = total.toDoubleOrNull()
                if (o == null || l == null || l <= 0) { toast(ctx, "Enter odometer and litres"); return@TextButton }
                save(Fill(UUID.randomUUID().toString().take(8), System.currentTimeMillis(), o, l, tt ?: l * car.price, full))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        text = {
            Column {
                NumField("Odometer (km)", odo, { odo = it })
                NumField("Litres", litres, { litres = it })
                NumField("Amount paid (₹)", total, { total = it })
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(full, { full = it }); Text("Filled to full") }
                Text("Odometer is pre-filled from your trips; correct it from the dashboard if needed.", fontSize = 12.sp)
            }
        })
}

// ======================================================================== GARAGE
@SuppressLint("MissingPermission")
@Composable
fun GarageScreen(version: Int, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val cars = remember(version) { CarStore.cars(ctx) }
    val activeId = remember(version) { CarStore.activeId(ctx) }
    var editing by remember { mutableStateOf<Car?>(null) }
    var showLog by remember { mutableStateOf(false) }
    Screen {
        Text("Garage", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        cars.forEach { c ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = c.id == activeId, onClick = { CarStore.setActive(ctx, c.id); refresh() })
                    Column(Modifier.weight(1f)) {
                        Text(c.label, fontWeight = FontWeight.SemiBold)
                        Text("${c.year} · ${c.fuel} · ${c.engineL} L · ${"%,.0f".format(CarStore.currentOdo(ctx, c))} km", fontSize = 13.sp)
                        Text(if (c.adapter.isBlank()) "No adapter picked" else "Adapter ${c.adapter}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { editing = c }) { Icon(Icons.Filled.Edit, "Edit") }
                }
            }
        }
        Button(onClick = { editing = Car() }, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Add, null); Text("  Add a car") }
        Section("Phone settings") {
            Text("Android phones (especially OnePlus, Xiaomi, Vivo, Oppo) stop background apps. Allow CarPulse to run in the background and set its battery use to Unrestricted.", fontSize = 13.sp)
            OutlinedButton(onClick = { askBattery(ctx) }) { Text("Allow background running") }
        }
        Section("Data") {
            OutlinedButton(onClick = { try { toast(ctx, "Saved " + Store.exportAll(ctx) + " in Downloads") } catch (e: Exception) { toast(ctx, "Export failed: " + e.message) } }, Modifier.fillMaxWidth()) { Text("Export all data to Downloads") }
            OutlinedButton(onClick = { try { toast(ctx, "Saved " + Store.exportLog(ctx)) } catch (e: Exception) { toast(ctx, "Failed: " + e.message) } }, Modifier.fillMaxWidth()) { Text("Save adapter log to Downloads") }
            TextButton(onClick = { showLog = !showLog }) { Text(if (showLog) "Hide adapter log" else "Show adapter log") }
            if (showLog) Text(LoggerService.logText().takeLast(4000), fontSize = 10.sp)
        }
        Text("Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · read-only: never clears codes or writes to the car.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    editing?.let { c -> CarDialog(c, cars.any { it.id == c.id }, { editing = null }, { saved -> CarStore.upsert(ctx, saved); if (cars.isEmpty()) CarStore.setActive(ctx, saved.id); editing = null; refresh() }, { CarStore.delete(ctx, c.id); editing = null; refresh() }) }
}

private fun askBattery(ctx: Context) {
    val pm = ctx.getSystemService(PowerManager::class.java)
    try {
        if (!pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
            @SuppressLint("BatteryLife") val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))
            ctx.startActivity(i)
        } else {
            toast(ctx, "Already allowed. Also check App info → Battery → Unrestricted.")
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
        }
    } catch (e: Exception) {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
    }
}

@SuppressLint("MissingPermission")
private fun bonded(ctx: Context): List<Pair<String, String>> {
    if (!btAllowed(ctx)) return emptyList()
    val ad = ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
    if (!ad.isEnabled) return emptyList()
    return ad.bondedDevices.map { (it.name ?: it.address) to it.address }
        .sortedByDescending { val u = it.first.uppercase(); u.contains("OBD") || u.contains("ELM") || u.contains("LINK") }
}

@Composable
fun CarDialog(start: Car, exists: Boolean, close: () -> Unit, save: (Car) -> Unit, delete: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(start.name) }
    var make by remember { mutableStateOf(start.make) }
    var model by remember { mutableStateOf(start.model) }
    var year by remember { mutableStateOf(start.year.toString()) }
    var fuel by remember { mutableStateOf(start.fuel) }
    var engine by remember { mutableStateOf(start.engineL.toString()) }
    var tank by remember { mutableStateOf(start.tankL.toString()) }
    var price by remember { mutableStateOf(start.price.toString()) }
    var odo by remember { mutableStateOf(if (exists) "%.0f".format(CarStore.currentOdo(ctx, start)) else "") }
    var adapter by remember { mutableStateOf(start.adapter) }
    var confirmDel by remember { mutableStateOf(false) }
    val devices = remember { bonded(ctx) }
    AlertDialog(onDismissRequest = close, title = { Text(if (exists) "Edit car" else "Add a car") },
        confirmButton = {
            TextButton(onClick = {
                val o = odo.toDoubleOrNull() ?: 0.0
                save(start.copy(name = name.trim(), make = make.trim(), model = model.trim(), year = year.toIntOrNull() ?: start.year, fuel = fuel,
                    engineL = engine.toDoubleOrNull() ?: start.engineL, tankL = tank.toDoubleOrNull() ?: start.tankL, price = price.toDoubleOrNull() ?: start.price,
                    odoBase = o, odoBaseTime = System.currentTimeMillis(), adapter = adapter))
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (exists) TextButton(onClick = { if (confirmDel) delete() else confirmDel = true }) { Text(if (confirmDel) "Confirm delete" else "Delete") }
                TextButton(onClick = close) { Text("Cancel") }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Nickname (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row {
                    OutlinedTextField(make, { make = it }, label = { Text("Make") }, singleLine = true, modifier = Modifier.weight(1f).padding(end = 4.dp))
                    OutlinedTextField(model, { model = it }, label = { Text("Model") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row {
                    NumField("Year", year, { year = it }, Modifier.weight(1f).padding(end = 4.dp))
                    NumField("Engine (L)", engine, { engine = it }, Modifier.weight(1f))
                }
                Text("Fuel", fontSize = 12.sp)
                Row { listOf("Petrol", "Diesel", "CNG").forEach { o -> FilterChip(selected = fuel == o, onClick = { fuel = o }, label = { Text(o) }, modifier = Modifier.padding(end = 6.dp)) } }
                Row {
                    NumField("Tank (L)", tank, { tank = it }, Modifier.weight(1f).padding(end = 4.dp))
                    NumField("Fuel ₹/L", price, { price = it }, Modifier.weight(1f))
                }
                NumField("Odometer now (km)", odo, { odo = it })
                Spacer(Modifier.height(6.dp))
                Text("OBD-II adapter (pair it in Bluetooth settings first)", fontSize = 12.sp)
                if (devices.isEmpty()) Text("No paired devices found. Pair the adapter (PIN 1234 or 0000), allow Nearby devices, then reopen this.", fontSize = 12.sp)
                devices.forEach { (n, a) ->
                    Row(Modifier.fillMaxWidth().clickable { adapter = a }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = adapter == a, onClick = { adapter = a })
                        Text("$n  ($a)", fontSize = 13.sp)
                    }
                }
            }
        })
}
