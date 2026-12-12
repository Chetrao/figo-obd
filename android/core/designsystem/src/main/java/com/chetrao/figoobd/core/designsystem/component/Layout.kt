package com.chetrao.figoobd.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.preview.ComponentPreviews
import com.chetrao.figoobd.core.designsystem.preview.PreviewSurface
import com.chetrao.figoobd.core.designsystem.theme.MetricValueStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * The page layout every tab uses: one column on phones, more columns as the window widens
 * (cards are never narrower than [minCell]). Headers use [fullWidth] to span all columns.
 */
@Composable
fun AdaptiveGrid(
    modifier: Modifier = Modifier,
    minCell: Dp = 320.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minCell),
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** A grid item that spans the full row (section headers, hero cards). */
fun LazyGridScope.fullWidth(key: Any? = null, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/**
 * Dial gauge for the dashboard: 240° arc, a solid "normal" band, a needle. No gradients.
 */
@Composable
fun Gauge(
    label: String,
    value: Float,
    unit: String,
    min: Float,
    max: Float,
    modifier: Modifier = Modifier,
    normal: ClosedFloatingPointRange<Float>? = null,
    status: Status = Status.Good,
    format: (Float) -> String = { "%.0f".format(it) },
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val band = MaterialTheme.colorScheme.outlineVariant
    val needle = status.style().accent
    Column(
        modifier.clearAndSetSemantics { contentDescription = "$label ${format(value)} $unit, ${status.label}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.35f), contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1.35f)) {
                val stroke = size.width * 0.07f
                val d = size.width - stroke * 2
                val topLeft = Offset(stroke, stroke)
                val arc = Size(d, d)
                fun sweepOf(v: Float) = 240f * ((v - min) / (max - min)).coerceIn(0f, 1f)
                drawArc(track, 150f, 240f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Butt))
                if (normal != null) {
                    drawArc(band, 150f + sweepOf(normal.start), sweepOf(normal.endInclusive) - sweepOf(normal.start), false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Butt))
                }
                drawArc(needle, 150f, sweepOf(value), false, topLeft, arc, style = Stroke(stroke * 0.45f, cap = StrokeCap.Round))
                val a = Math.toRadians((150f + sweepOf(value)).toDouble())
                val c = Offset(size.width / 2, stroke + d / 2)
                val r = d / 2
                drawLine(needle, c + Offset((cos(a) * r * 0.70f).toFloat(), (sin(a) * r * 0.70f).toFloat()), c + Offset((cos(a) * r * 1.04f).toFloat(), (sin(a) * r * 1.04f).toFloat()), strokeWidth = stroke * 0.4f, cap = StrokeCap.Round)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 4.dp)) {
                Text(format(value), style = MetricValueStyle)
                Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
    }
}

@ComponentPreviews
@Composable
private fun GaugePreview() = PreviewSurface {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Gauge("Coolant", 96f, "°C", 40f, 130f, Modifier.weight(1f), normal = 85f..100f)
        Gauge("Battery", 12.2f, "V", 10f, 16f, Modifier.weight(1f), normal = 13.5f..14.8f, status = Status.Watch, format = { "%.1f".format(it) })
    }
}
