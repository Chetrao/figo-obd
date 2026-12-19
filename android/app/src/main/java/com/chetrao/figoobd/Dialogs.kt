@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.chetrao.figoobd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

// Dialogs kept from the 0.3 app (same fields, same saving), plus small helpers the app root uses.

internal fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_LONG).show()

internal fun btAllowed(c: Context) = Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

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
    var category by remember { mutableStateOf(start.category) }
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
                save(start.copy(category = category, name = name.trim(), make = make.trim(), model = model.trim(), year = year.toIntOrNull() ?: start.year, fuel = fuel,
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
                Text("Vehicle type")
                androidx.compose.foundation.layout.FlowRow {
                    listOf("Car", "Traveller", "Bus", "Lorry", "Other").forEach { kind ->
                        FilterChip(category == kind, { category = kind }, { Text(kind) })
                    }
                }
                if (category != "Car") Text("For record keeping. Confirm compatible OBD-II hardware and vehicle support before logging.")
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
