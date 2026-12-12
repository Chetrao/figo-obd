package com.chetrao.figoobd.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Info
import com.chetrao.figoobd.core.designsystem.icon.outlined.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.preview.ComponentPreviews
import com.chetrao.figoobd.core.designsystem.preview.PreviewSurface
import com.chetrao.figoobd.core.designsystem.theme.CarPulse
import com.chetrao.figoobd.core.designsystem.theme.MetricValueStyle

/** Plain card with the app's surface colour and no elevation shadow. */
@Composable
fun PlainCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val shape = MaterialTheme.shapes.large
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, colors = colors) { content() }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors) { content() }
    }
}

/** "What is this?" button. Every metric has one. */
@Composable
fun InfoButton(topic: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = "What is $topic?" },
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("What is this?", modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * The core card: is it OK (badge + one sentence), should I worry, and one next action.
 * A coloured bar on the left repeats the status for quick scanning.
 */
@Composable
fun StatusCard(
    title: String,
    icon: ImageVector,
    status: Status,
    verdict: String,
    modifier: Modifier = Modifier,
    worry: String? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    onInfo: (() -> Unit)? = null,
    footnote: String? = null,
    statusLabel: String? = null,
) {
    val s = status.style()
    PlainCard(modifier) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(s.accent))
            Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    Text(
                        title, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp).weight(1f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    StatusBadge(status, label = statusLabel ?: status.label)
                }
                Text(verdict, style = MaterialTheme.typography.bodyLarge)
                if (worry != null) {
                    Text(worry, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (footnote != null) {
                    Text(footnote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (actionLabel != null || onInfo != null) {
                    FlowActions(actionLabel, onAction, onInfo, title, status)
                }
            }
        }
    }
}

@Composable
private fun FlowActions(actionLabel: String?, onAction: () -> Unit, onInfo: (() -> Unit)?, topic: String, status: Status) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (onInfo != null) InfoButton(topic, onInfo)
        if (actionLabel != null) {
            if (status == Status.Bad || status == Status.Watch) {
                FilledTonalButton(onClick = onAction) { Text(actionLabel) }
            } else {
                OutlinedButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

/** One number with its label, unit and optional status. */
@Composable
fun MetricTile(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    status: Status? = null,
    caption: String? = null,
    onInfo: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val faded = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    PlainCard(modifier) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (status != null) StatusIcon(status, Modifier.padding(end = 8.dp), size = 20)
            }
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                Text(value, style = MetricValueStyle, color = faded)
                Text(unit, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
            }
            if (caption != null) {
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
            }
            if (onInfo != null) InfoButton(label, onInfo, Modifier.padding(top = 0.dp)) else Box(Modifier.height(10.dp))
        }
    }
}

/** The single most important thing to do now. Used once per screen at most. */
@Composable
fun NextActionCard(title: String, body: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("NEXT STEP", style = MaterialTheme.typography.labelMedium)
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Box(Modifier.weight(1f))
                androidx.compose.material3.Button(onClick = onAction) {
                    Text(actionLabel)
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 6.dp).size(18.dp))
                }
            }
        }
    }
}

/** Heading above a group of cards, with an optional text action on the right. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

/** Shown when a list or card has nothing yet. Says why and what to do. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(64.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (actionLabel != null) FilledTonalButton(onClick = onAction, modifier = Modifier.padding(top = 8.dp)) { Text(actionLabel) }
    }
}

/** The three plain-English answers behind every "What is this?" button. */
@Composable
fun InfoSheetContent(title: String, whatIsThis: String, shouldIWorry: String?, whatToDo: String?, modifier: Modifier = Modifier, typical: String? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        InfoBlock("What is this?", whatIsThis)
        if (typical != null) InfoBlock("Normal range", typical)
        if (shouldIWorry != null) InfoBlock("Should I worry?", shouldIWorry)
        if (whatToDo != null) InfoBlock("What to do", whatToDo)
        Text(
            "Rule of thumb, not a diagnosis. A mechanic can confirm.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoBlock(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(heading, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}

@ComponentPreviews
@Composable
private fun StatusCardPreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(CarPulse.spacing.md)) {
        StatusCard(
            title = "Cooling", icon = Icons.Outlined.Thermostat, status = Status.Watch,
            verdict = "Engine got hot while standing still: 105 °C after 6 min at idle.",
            worry = "If ignored, the engine can overheat in traffic.",
            actionLabel = "What to check", onInfo = {},
        )
        StatusCard(
            title = "Battery", icon = Icons.Outlined.Thermostat, status = Status.Good,
            verdict = "Charging normally at 14.1 V.", onInfo = {},
        )
    }
}

@ComponentPreviews
@Composable
private fun MetricTilePreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricTile("Battery", "14.1", "V", Modifier.weight(1f), status = Status.Good, caption = "Charging", onInfo = {})
        MetricTile("Coolant", "105", "°C", Modifier.weight(1f), status = Status.Watch, caption = "Hot at idle", onInfo = {})
    }
}

@ComponentPreviews
@Composable
private fun NextActionPreview() = PreviewSurface {
    NextActionCard(
        title = "Check the radiator fan",
        body = "With the A/C on at idle, the fan behind the radiator should spin. Ask the mechanic if it doesn't.",
        actionLabel = "How to check", onAction = {},
    )
}

@ComponentPreviews
@Composable
private fun InfoSheetPreview() = PreviewSurface {
    InfoSheetContent(
        title = "Coolant temperature",
        whatIsThis = "How hot the liquid that cools your engine is.",
        typical = "85 to 100 °C once warmed up.",
        shouldIWorry = "Above 105 °C, or rising while you stand still, means the cooling system is struggling.",
        whatToDo = "Ask the mechanic to check the radiator fan and the coolant level.",
    )
}

@ComponentPreviews
@Composable
private fun EmptyStatePreview() = PreviewSurface {
    EmptyState(Icons.Outlined.Info, "No trips yet", "Trips appear here after your first drive with the adapter plugged in.", actionLabel = "How to start")
}
