package com.chetrao.figoobd.ui.household

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.R
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import com.chetrao.figoobd.core.designsystem.component.style
import com.chetrao.figoobd.core.designsystem.icon.outlined.DirectionsCar
import com.chetrao.figoobd.core.designsystem.icon.outlined.Lightbulb
import com.chetrao.figoobd.core.designsystem.icon.outlined.Receipt

/** Extra preview: the narrowest common phone with large text, drawn tall to show the whole page. */
@Preview(name = "5 small 320 font 1.5", device = "spec:width=320dp,height=3600dp,dpi=320", fontScale = 1.5f)
annotation class SmallPhonePreview

@Composable
internal fun rupees(amount: Long) = stringResource(R.string.bh_amount_rupees, DemoFormat.indian(amount))

@Composable
internal fun km(distance: Int) = stringResource(R.string.bh_distance_km, DemoFormat.indian(distance.toLong()))

/** "Bengaluru · Demo data". Shown at the top of every demo screen so sample data is never mistaken for real. */
@Composable
internal fun DemoBanner(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.bh_demo_banner), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.bh_demo_banner_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Small pill: icon + word. Colour is never the only signal. */
@Composable
internal fun Pill(text: String, icon: ImageVector, container: Color, content: Color, modifier: Modifier = Modifier, description: String = text) {
    Row(
        modifier
            .background(container, CircleShape)
            .padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = content)
    }
}

/** Which car a task belongs to. Every task carries one. */
@Composable
internal fun CarTag(car: DemoCar, modifier: Modifier = Modifier) {
    Pill(
        stringResource(R.string.bh_task_for, car.name), Icons.Outlined.DirectionsCar,
        MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, modifier,
    )
}

/** Inspected, recommended and replaced each get their own label, so one is never read as another. */
@Composable
internal fun WorkTypeLabel(work: WorkType, modifier: Modifier = Modifier) {
    val (text, icon) = when (work) {
        WorkType.Replaced -> R.string.bh_work_replaced to Icons.Outlined.Build
        WorkType.Inspected -> R.string.bh_work_inspected to Icons.Outlined.Search
        WorkType.Recommended -> R.string.bh_work_recommended to Icons.Outlined.Lightbulb
        WorkType.QuotedReplace -> R.string.bh_work_quoted_replace to Icons.Outlined.Receipt
        WorkType.QuotedService -> R.string.bh_work_quoted_service to Icons.Outlined.Receipt
    }
    val label = stringResource(text)
    val description = stringResource(R.string.bh_work_label, label)
    Row(
        modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** How an estimate line relates to the history. Only a possible repeat is shown as a warning. */
@Composable
internal fun FlagLabel(flag: LineFlag, modifier: Modifier = Modifier) {
    val text = stringResource(
        when (flag) {
            LineFlag.PossibleRepeat -> R.string.bh_flag_possible_repeat
            LineFlag.PriorInspection -> R.string.bh_flag_prior_inspection
            LineFlag.PriorRecommendation -> R.string.bh_flag_prior_recommendation
            LineFlag.NoPriorMatch -> R.string.bh_flag_no_match
        },
    )
    if (flag == LineFlag.PossibleRepeat) {
        val s = Status.Watch.style()
        Pill(text, s.icon, s.container, s.onContainer, modifier)
    } else {
        Pill(text, Icons.Outlined.Info, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant, modifier)
    }
}

/** A quoted line from a document, shown exactly as printed, with a rule on the left. */
@Composable
internal fun QuotedText(text: String, modifier: Modifier = Modifier) {
    Row(modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        Text("“$text”", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp))
    }
}

/** Bullet line with a small leading icon. */
@Composable
internal fun IconLine(icon: ImageVector, text: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(top = 2.dp).size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/**
 * The screen's one main action, pinned above the navigation bar so it stays on screen on a
 * narrow phone however long the page is. Buttons are at least 48 dp tall.
 */
@Composable
internal fun ActionBar(content: @Composable RowScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

@Composable
internal fun RowScope.PrimaryButton(label: String, onClick: () -> Unit, enabled: Boolean = true, icon: ImageVector? = null) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
        Text(label)
    }
}

/**
 * Status card for this demo. Unlike the shared StatusCard, the badge wraps under the title
 * instead of squeezing it, so long titles stay readable at 320 dp and font scale 1.5.
 */
@Composable
internal fun StateCard(
    title: String,
    icon: ImageVector,
    status: Status,
    verdict: String,
    modifier: Modifier = Modifier,
    badge: String = status.label,
    worry: String? = null,
    footnote: String? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val s = status.style()
    PlainCard(modifier) {
        // The accent bar is drawn behind the content: an intrinsic-height Row clips FlowRow content.
        Box(Modifier.fillMaxWidth().drawBehind { drawRect(s.accent, size = Size(6.dp.toPx(), size.height)) }) {
            Column(Modifier.padding(start = 22.dp, end = 16.dp, top = 16.dp, bottom = 16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
                    }
                    StatusBadge(status, label = badge)
                }
                Text(verdict, style = MaterialTheme.typography.bodyLarge)
                if (worry != null) Text(worry, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (footnote != null) Text(footnote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (actionLabel != null) {
                    val m = Modifier.heightIn(min = 48.dp)
                    if (status == Status.Bad || status == Status.Watch) FilledTonalButton(onAction, m) { Text(actionLabel) }
                    else OutlinedButton(onAction, m) { Text(actionLabel) }
                }
            }
        }
    }
}
