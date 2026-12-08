package com.chetrao.figoobd.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import com.chetrao.figoobd.core.designsystem.icon.outlined.ErrorOutline
import com.chetrao.figoobd.core.designsystem.icon.outlined.HourglassEmpty
import com.chetrao.figoobd.core.designsystem.icon.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.preview.ComponentPreviews
import com.chetrao.figoobd.core.designsystem.preview.PreviewSurface
import com.chetrao.figoobd.core.designsystem.theme.CarPulse

/** Traffic-light verdict. Always shown as colour + shape + word, never colour alone. */
enum class Status(val label: String) {
    Good("Good"),
    Watch("Keep an eye"),
    Bad("Needs attention"),
    Unknown("No data yet"),
}

data class StatusStyle(val accent: Color, val onAccent: Color, val container: Color, val onContainer: Color, val icon: ImageVector)

@Composable
fun Status.style(): StatusStyle {
    val c = CarPulse.status
    return when (this) {
        Status.Good -> StatusStyle(c.good, c.onGood, c.goodContainer, c.onGoodContainer, Icons.Outlined.CheckCircle)
        Status.Watch -> StatusStyle(c.watch, c.onWatch, c.watchContainer, c.onWatchContainer, Icons.Outlined.WarningAmber)
        Status.Bad -> StatusStyle(c.bad, c.onBad, c.badContainer, c.onBadContainer, Icons.Outlined.ErrorOutline)
        Status.Unknown -> StatusStyle(c.unknown, c.unknownContainer, c.unknownContainer, c.onUnknownContainer, Icons.Outlined.HourglassEmpty)
    }
}

/** Pill with icon and word, e.g. [check] Good. */
@Composable
fun StatusBadge(status: Status, modifier: Modifier = Modifier, label: String = status.label) {
    val s = status.style()
    Row(
        modifier
            .background(s.container, CircleShape)
            .padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)
            .clearAndSetSemantics { contentDescription = "Status: $label" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(s.icon, contentDescription = null, tint = s.accent, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = s.onContainer)
    }
}

/** Small round status icon for dense lists. */
@Composable
fun StatusIcon(status: Status, modifier: Modifier = Modifier, size: Int = 24) {
    val s = status.style()
    Icon(s.icon, contentDescription = status.label, tint = s.accent, modifier = modifier.size(size.dp))
}

@ComponentPreviews
@Composable
private fun StatusBadgePreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Status.entries.forEach { StatusBadge(it) }
    }
}
