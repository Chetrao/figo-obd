package com.chetrao.figoobd.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.chetrao.figoobd.core.designsystem.icon.outlined.BatterySaver
import com.chetrao.figoobd.core.designsystem.icon.outlined.Bluetooth
import com.chetrao.figoobd.core.designsystem.icon.outlined.Cable
import androidx.compose.material.icons.outlined.Notifications
import com.chetrao.figoobd.core.designsystem.icon.outlined.Pin
import com.chetrao.figoobd.core.designsystem.icon.outlined.Power
import com.chetrao.figoobd.core.designsystem.icon.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.BrandMark
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusIcon
import com.chetrao.figoobd.core.designsystem.component.StepIndicator
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.shell.ScreenPreview

const val ONBOARDING_STEPS = 6

/**
 * Frame for every onboarding step: progress, a readable column (centred on tablets),
 * one primary button. "Skip" only where skipping is safe.
 */
@Composable
private fun StepFrame(
    step: Int,
    title: String,
    primary: String,
    secondary: String? = null,
    onPrimary: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (secondary != null) TextButton(onClick = {}) { Text(secondary) }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = onPrimary) { Text(primary) }
                    }
                }
            }
        },
    ) { p ->
        Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (step > 1) {
                    StepIndicator(step - 1, ONBOARDING_STEPS - 1)
                    Text("Step ${step - 1} of ${ONBOARDING_STEPS - 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(title, style = MaterialTheme.typography.headlineMedium)
                content()
            }
        }
    }
}

@Composable
fun WelcomeStep(primary: String = "Get started", restore: (() -> Unit)? = null, demo: (() -> Unit)? = null, onPrimary: () -> Unit = {}) = StepFrame(1, "Know how your car is doing", primary, onPrimary = onPrimary) {
    BrandMark(size = 96.dp)
    restore?.let { TextButton(it) { Text("Restore a backup") } }
    demo?.let { TextButton(it) { Text("Explore capstone demo") } }
    Text("A small plug-in adapter reads your car's own sensors. We turn that into plain answers:", style = MaterialTheme.typography.bodyLarge)
    listOf(
        "Is my car OK? Green, amber or red, in one sentence.",
        "Should I worry? What happens if you ignore it.",
        "What do I do next? One clear step, like what to tell the mechanic.",
    ).forEach { Bullet(it) }
    PlainCard {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Shield, null, tint = MaterialTheme.colorScheme.primary)
            Text("Read-only: the app never changes anything in your car.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
fun AddCarStep() = StepFrame(2, "Tell us about your car", "Next", secondary = "Back") {
    Text("This sets normal ranges and fuel cost. You can change it later.", style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField("Ford", {}, Modifier.fillMaxWidth(), label = { Text("Make") })
    OutlinedTextField("Figo", {}, Modifier.fillMaxWidth(), label = { Text("Model") })
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField("2014", {}, Modifier.weight(1f), label = { Text("Year") })
        OutlinedTextField("1.2", {}, Modifier.weight(1f), label = { Text("Engine (litres)") })
    }
    Text("Fuel", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Petrol", "Diesel", "CNG", "Hybrid").forEachIndexed { i, f -> FilterChip(selected = i == 0, onClick = {}, label = { Text(f) }) }
    }
    OutlinedTextField("84,250", {}, Modifier.fillMaxWidth(), label = { Text("Odometer now (km)") }, supportingText = { Text("The number on your dashboard") })
}

@Composable
fun PairAdapterStep() = StepFrame(3, "Connect the adapter", "I've paired it", secondary = "Back") {
    Text("Do this once, with the car parked.", style = MaterialTheme.typography.bodyMedium)
    NumberedStep(1, Icons.Outlined.Cable, "Plug the adapter in", "The socket is under the steering wheel, near your knees. It only fits one way.")
    NumberedStep(2, Icons.Outlined.Power, "Turn the key to ON", "Or start the engine. A light on the adapter comes on.")
    NumberedStep(3, Icons.Outlined.Bluetooth, "Pair it in phone Settings", "Open Bluetooth settings and tap the device named OBDII or similar.")
    NumberedStep(4, Icons.Outlined.Pin, "Enter the PIN", "Usually 1234. If that fails, try 0000.")
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Paired adapters on this phone", style = MaterialTheme.typography.titleSmall)
            LinearCheck("OBDII", "Looks like a car adapter", selected = true)
            LinearCheck("JBL Flip 5", "Speaker", selected = false)
        }
    }
}

@Composable
fun PermissionsStep() = StepFrame(4, "Two permissions", "Allow", secondary = "Back") {
    PermissionCard(Icons.Outlined.Bluetooth, "Nearby devices", "To talk to the adapter. We only connect to the one you picked, never scan for others.")
    PermissionCard(Icons.Outlined.Notifications, "Notifications", "A quiet note while a trip is recording, so Android doesn't stop it. And reminders for documents.")
    Text("We don't ask for location, contacts or photos.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun BatteryStep() = StepFrame(5, "Let trips record in the background", "Open battery settings", secondary = "Skip for now") {
    Text("Your phone (OnePlus) stops apps in the background to save battery. That cuts trips short.", style = MaterialTheme.typography.bodyLarge)
    NumberedStep(1, Icons.Outlined.BatterySaver, "Open battery settings", "We take you straight there.")
    NumberedStep(2, Icons.Outlined.BatterySaver, "Find this app", "Under Battery optimisation, tap All apps and pick it.")
    NumberedStep(3, Icons.Outlined.BatterySaver, "Choose \"Don't optimise\"", "Uses very little battery: about 2% per hour of driving.")
    Text("On Xiaomi, Vivo and Oppo the steps look slightly different. We show the right ones for your phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun FirstCheckStep() = StepFrame(6, "Your first health check", "Go to Home") {
    Text("Engine running, car parked. This takes about a minute.", style = MaterialTheme.typography.bodyMedium)
    listOf(
        Triple("Connected to adapter", Status.Good, "OBDII"),
        Triple("Found 11 readings your car reports", Status.Good, "Engine, fuel, battery, temperatures"),
        Triple("Fault codes", Status.Good, "None"),
        Triple("Battery and charging", Status.Good, "14.1 V"),
        Triple("Cooling", Status.Unknown, "Needs a few minutes of driving"),
    ).forEach { (t, s, d) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusIcon(s)
            Column(Modifier.padding(start = 12.dp)) {
                Text(t, style = MaterialTheme.typography.titleSmall)
                Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    PlainCard {
        Text(
            "Looks good so far. Drive normally: we'll learn your car over the next few trips and tell you if anything changes.",
            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun LinearCheck(name: String, hint: String, selected: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = {})
        Column(Modifier.padding(start = 4.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row {
        Box(Modifier.padding(top = 9.dp).size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun NumberedStep(n: Int, icon: ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text("$n. $title", style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PermissionCard(icon: ImageVector, title: String, why: String) {
    PlainCard {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(why, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@ScreenPreviews @Composable private fun WelcomePreview() = ScreenPreview { WelcomeStep() }
@ScreenPreviews @Composable private fun AddCarPreview() = ScreenPreview { AddCarStep() }
@ScreenPreviews @Composable private fun PairAdapterPreview() = ScreenPreview { PairAdapterStep() }
@ScreenPreviews @Composable private fun PermissionsPreview() = ScreenPreview { PermissionsStep() }
@ScreenPreviews @Composable private fun BatteryPreview() = ScreenPreview { BatteryStep() }
@ScreenPreviews @Composable private fun FirstCheckPreview() = ScreenPreview { FirstCheckStep() }
