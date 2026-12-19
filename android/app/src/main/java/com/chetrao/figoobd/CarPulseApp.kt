package com.chetrao.figoobd

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.chetrao.figoobd.ui.shell.LocalAskAI
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.chetrao.figoobd.ui.carfile.CarFileScreen
import com.chetrao.figoobd.ui.carfile.FuelActions
import com.chetrao.figoobd.ui.garage.GarageActions
import com.chetrao.figoobd.ui.garage.GarageScreen
import com.chetrao.figoobd.ui.garage.GarageState
import com.chetrao.figoobd.ui.health.HealthActions
import com.chetrao.figoobd.ui.health.HealthScreen
import com.chetrao.figoobd.ui.health.HealthState
import com.chetrao.figoobd.ui.home.HomeActions
import com.chetrao.figoobd.ui.home.HomeScreen
import com.chetrao.figoobd.ui.home.HomeState
import com.chetrao.figoobd.ui.model.CarItem
import com.chetrao.figoobd.ui.model.CheckItem
import com.chetrao.figoobd.ui.model.FillItem
import com.chetrao.figoobd.ui.model.HealthSummary
import com.chetrao.figoobd.ui.model.TankSummary
import com.chetrao.figoobd.ui.model.TripItem
import com.chetrao.figoobd.ui.model.TripTotals
import com.chetrao.figoobd.ui.onboarding.WelcomeStep
import com.chetrao.figoobd.ui.shell.Tab
import com.chetrao.figoobd.ui.trips.TripDetailScreen
import com.chetrao.figoobd.ui.trips.TripsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the screens show, read from the existing stores in one go. */
private data class AppData(
    val car: Car?,
    val carsRaw: List<Car>,
    val cars: List<CarItem>,
    val carDetail: String,
    val adapterName: String,
    val trips: List<TripItem>,
    val week: TripTotals,
    val month: TripTotals,
    val checks: List<CheckItem>,
    val summary: HealthSummary,
    val fills: List<FillItem>,
    val tank: TankSummary?,
    val reminders: List<String>,
    val batteryAllowed: Boolean,
)

/** Disk reads: runs on Dispatchers.IO. */
private fun load(c: Context): AppData {
    val car = AppBridge.activeCar(c)
    val raw = CarStore.cars(c)
    val trips = if (car == null) emptyList() else AppBridge.trips(c, car.id)
    val checks = AppBridge.checks(c)
    return AppData(
        car = car, carsRaw = raw, cars = AppBridge.cars(c),
        carDetail = car?.let { "${"%,.0f".format(CarStore.currentOdo(c, it))} km · ${it.fuel} · ${it.engineL} L" }.orEmpty(),
        adapterName = car?.let { AppBridge.adapterName(c, it.adapter) }.orEmpty(),
        trips = trips, week = AppBridge.totals(trips, AppBridge.weekStart()), month = AppBridge.totals(trips, AppBridge.monthStart()),
        checks = checks, summary = AppBridge.summary(c, checks),
        fills = if (car == null) emptyList() else AppBridge.fills(c, car.id),
        tank = car?.let { AppBridge.tankSummary(c, it) },
        reminders = car?.let {
            val km = CarStore.currentOdo(c, it)
            val recent = CarStore.trips(c).filter { t -> t.carId == it.id && t.complete }.take(5)
            buildList {
                if (recent.count { t -> t.heat || (t.maxCoolant ?: 0.0) > 102 } >= 2)
                    add("Repeated high coolant readings. Ask your workshop to check operating temperatures.")
                runCatching {
                    records(c, it.id).filterNot { r -> r.optBoolean("closed") }.forEach { r ->
                        due(r, km)?.let { note -> add(r.optString("title") + " · " + note) }
                    }
                }.onFailure { add("Service file unavailable") }
            }
        }.orEmpty(),
        batteryAllowed = AppBridge.batteryAllowed(c),
    )
}

@Composable
fun CarPulseApp(sharedAmount: Double? = null, consumed: () -> Unit = {}) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var tick by remember { mutableIntStateOf(0) }
    var dataVersion by remember { mutableIntStateOf(0) }
    var openTrip by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Car?>(null) }
    var addingFill by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    val refresh: () -> Unit = { dataVersion++ }

    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    LaunchedEffect(Unit) {
        val need = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31 && !btAllowed(ctx)) need.add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) perms.launch(need.toTypedArray())
    }

    // Stored data reloads every 10 s and after every change; live values come from the service each second.
    val data by produceState<AppData?>(null, dataVersion, tick / 10) { value = withContext(Dispatchers.IO) { load(ctx) } }
    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    val car = d.car

    editing?.let { c ->
        CarDialog(
            c, d.carsRaw.any { it.id == c.id }, { editing = null },
            { saved -> CarStore.upsert(ctx, saved); if (d.carsRaw.isEmpty()) CarStore.setActive(ctx, saved.id); editing = null; refresh() },
            { CarStore.delete(ctx, c.id); editing = null; refresh() },
        )
    }

    if (car == null) {
        var page by remember { mutableStateOf<View?>(null) }
        val done: () -> Unit = { page = null; refresh() }
        BackHandler(enabled = page != null) { done() }
        when (page) {
            View.Backup -> Restore(done)
            View.Demo -> Capstone(done)
            else -> WelcomeStep(primary = "Add my car", restore = { page = View.Backup }, demo = { page = View.Demo }) { editing = Car() }
        }
        return
    }

    if (addingFill) FillDialog(car, { addingFill = false }) { f -> CarStore.addFill(ctx, car.id, f); addingFill = false; refresh() }

    val live = AppBridge.live(car)
    val testText = AppBridge.testText
    var showCheck by rememberSaveable(car.id) { mutableStateOf(false) }
    fun requestTest(kind: ManualCheck.Kind) {
        if (!live.logging) { toast(ctx, "Start logging first (Home tab)"); return }
        if (!live.engineOn || live.speed != 0.0) {
            toast(ctx, "Wait for live engine and stationary speed readings while parked.")
            return
        }
        AppBridge.requestTest(kind)
        showCheck = true
    }
    if (showCheck) {
        val dismiss = { showCheck = false; refresh() }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Diagnostics · ${car.label}") },
            text = { Text(testText.ifBlank { "No test in progress. Check logging on Home." }) },
            confirmButton = { TextButton(onClick = dismiss) { Text("Close panel") } },
            dismissButton = {
                if (AppBridge.testRunning) TextButton(onClick = AppBridge::cancelAcTest) { Text("Stop A/C test") }
            },
        )
    }
    val uiScope = androidx.compose.runtime.rememberCoroutineScope()
    val start: () -> Unit = {
        if (!btAllowed(ctx)) toast(ctx, "Allow Nearby devices for CarPulse in Settings")
        else AppBridge.startLogging(ctx, car)?.let { toast(ctx, it) }
        refresh()
    }
    var route by remember(car.id) { mutableStateOf<View?>(null) }
    var suggested by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(sharedAmount) {
        if (sharedAmount != null) {
            suggested = sharedAmount
            route = View.Payment
            consumed()
        }
    }
    var fleetCar by remember(car.id) { mutableStateOf<Car?>(null) }
    val close: () -> Unit = {
        if (fleetCar != null && route != View.Fleet) { route = View.Fleet; fleetCar = null }
        else { route = null; fleetCar = null }
        refresh()
    }
    fun idle(action: () -> Unit) {
        if (LoggerService.instance != null) toast(ctx, "Stop logging before changing vehicles or trips.")
        else action()
    }
    val open: (View) -> Unit = { route = it }
    val vehicle = fleetCar ?: car
    val chat = remember(car.id) { OwnerChatState() }
    if (route != null) {
        BackHandler { close() }
        when (route) {
            View.Payment -> Payment(d.carsRaw, car, suggested, close)
            View.Maintenance -> Maintenance(d.carsRaw, close)
            View.Ask -> AskOwner(car, close) { open(View.Library) }
            View.Library -> DocumentChat(vehicle, close) { open(View.Manuals) }
            View.Nearby -> Nearby(car, close)
            View.Seller -> Seller(car, close)
            View.AI -> AiSettings(close)
            View.Fleet -> Fleet(d.carsRaw, { fleetCar = it; route = View.Workshop }, close)
            View.Workshop -> Workshop(vehicle, { route = View.Service }, close)
            View.Service, View.Documents -> FileScreen(vehicle, route == View.Documents, close)
            View.Dashboard -> OwnerDashboard.Editor(car, d.trips.firstOrNull()?.id, close)
            View.Demo -> Capstone(close)
            View.Backup -> Restore(close)
            View.Trips -> JourneyEditor(car, openTrip, close)
            View.Manuals -> ManualsRoute(car, close)
            null -> Unit
        }
        return
    }
    var reportDays by rememberSaveable(car.id) { mutableStateOf<Int?>(null) }
    reportDays?.let { days ->
        BackHandler { reportDays = null }
        TripAnalysisScreen(car, days) { reportDays = null }
        return
    }

    val trip = openTrip?.let { id -> d.trips.firstOrNull { it.id == id } }
    if (trip != null) {
        BackHandler { openTrip = null }
        TripDetailScreen(trip, onEdit = { route = View.Trips }, onBack = { openTrip = null }, onDelete = { idle { AppBridge.deleteTrip(ctx, trip.id); openTrip = null; refresh() } })
        return
    }

    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }
    val select: (Tab) -> Unit = { tab = it }
    val askAI = remember(chat) { { chat.visible = true } }
    if (chat.visible) OwnerChatPopup(car, chat, open)
    CompositionLocalProvider(LocalAskAI provides askAI) {
        when (tab) {
            Tab.Home -> HomeScreen(
                HomeState(car.label, d.carDetail, car.adapter.isNotBlank(), live, d.summary, d.checks, d.trips.firstOrNull()),
                HomeActions(
                    onAsk = askAI,
                    widgets = OwnerDashboard.widgets(car, OwnerDashboard.selected(ctx, car.id)),
                    reminders = d.reminders,
                    onDashboard = { route = View.Dashboard },
                    onStart = start,
                    onStop = { AppBridge.stopLogging(ctx); refresh() },
                    onFullCheck = { requestTest(ManualCheck.Kind.FULL) },
                    onAcTest = { requestTest(ManualCheck.Kind.AC) },
                    onPickAdapter = { idle { editing = car } },
                    onOpenTrip = { openTrip = it.id },
                    onAnalyze = { reportDays = 7 },
                ),
                select,
            )
            Tab.Trips -> TripsScreen(car.label, d.trips, d.week, d.month, onOpen = { openTrip = it.id }, onSelect = select)
            Tab.Health -> HealthScreen(
                HealthState(car.label, d.summary, d.checks, live.logging, testText, AppBridge.testRunning),
                HealthActions(
                    onAskOwner = askAI,
                    onWorkshop = { route = View.Workshop },
                    onFullCheck = { requestTest(ManualCheck.Kind.FULL) },
                    onO2Test = { requestTest(ManualCheck.Kind.O2) },
                    onAcTest = { requestTest(ManualCheck.Kind.AC) },
                    onCancelTest = { AppBridge.cancelAcTest() },
                    onAnalyze = { reportDays = it },
                ),
                select,
            )
            Tab.CarFile -> CarFileScreen(
                car.label, d.fills, d.tank,
                FuelActions(
                    onOpen = open,
                    onPayment = { suggested = null; route = View.Payment },
                    onAddFill = { addingFill = true },
                    onDeleteFill = { f -> AppBridge.deleteFill(ctx, car.id, f.id); refresh() },
                    onCalibrate = { factor -> AppBridge.calibrate(ctx, car, factor); toast(ctx, "Fuel estimate calibrated"); refresh() },
                ),
                onSelect = select,
            )
            Tab.Garage -> GarageScreen(
                GarageState(
                    cars = d.cars, adapterName = d.adapterName, logging = live.logging, loggingStatus = live.statusText,
                    batteryAllowed = d.batteryAllowed, version = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    log = if (showLog) AppBridge.adapterLog() else null,
                ),
                GarageActions(
                    onOpen = open,
                    onSelectCar = { id -> idle { AppBridge.setActiveCar(ctx, id); refresh() } },
                    onEditCar = { id -> idle { editing = d.carsRaw.firstOrNull { it.id == id } } },
                    onAddCar = { idle { editing = Car() } },
                    onChangeAdapter = { idle { editing = car } },
                    onToggleLog = { showLog = !showLog },
                    onSaveLog = { try { toast(ctx, "Saved " + AppBridge.exportLog(ctx)) } catch (e: Exception) { toast(ctx, "Failed: " + e.message) } },
                    onBattery = { AppBridge.openBatterySettings(ctx) },
                    onExport = { idle { uiScope.launch {
                        try { toast(ctx, "Saved " + withContext(Dispatchers.IO) { AppBridge.exportAll(ctx) } + " in Downloads") }
                        catch (_: Exception) { toast(ctx, "Could not export. Check available storage.") }
                    } } },
                ),
                select,
            )
        }
    }
}
