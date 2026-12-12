package com.chetrao.figoobd.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chetrao.figoobd.core.designsystem.preview.ComponentPreviews
import com.chetrao.figoobd.core.designsystem.preview.PreviewSurface
import com.chetrao.figoobd.core.designsystem.theme.MetricValueLargeStyle

/**
 * Health score 0-100 as a 270° arc, solid colour by status. The number and the word sit
 * inside; screen readers hear "Car health 82 out of 100, Good".
 */
@Composable
fun ScoreRing(score: Int?, status: Status, modifier: Modifier = Modifier, size: Dp = 168.dp, caption: String = "out of 100") {
    val s = status.style()
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier.size(size).clearAndSetSemantics {
            contentDescription = if (score == null) "Car health: no data yet" else "Car health $score out of 100, ${status.label}"
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 0.085f
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (score != null) {
                drawArc(s.accent, 135f, 270f * score.coerceIn(0, 100) / 100f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(score?.toString() ?: "--", style = MetricValueLargeStyle.copy(fontSize = (size.value * 0.3f).sp, lineHeight = (size.value * 0.33f).sp))
            if (caption.isNotEmpty() && size >= 100.dp) Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Tiny trend line. No axes: it only shows direction. Optional band marks the normal range. */
@Composable
fun Sparkline(values: List<Float>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, normalRange: ClosedFloatingPointRange<Float>? = null) {
    val band = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height(40.dp)) {
        if (values.size < 2) return@Canvas
        val lo = minOf(values.min(), normalRange?.start ?: Float.MAX_VALUE)
        val hi = maxOf(values.max(), normalRange?.endInclusive ?: -Float.MAX_VALUE)
        val span = (hi - lo).takeIf { it > 0f } ?: 1f
        fun y(v: Float) = size.height - (v - lo) / span * size.height
        if (normalRange != null) {
            drawRect(band, Offset(0f, y(normalRange.endInclusive)), Size(size.width, y(normalRange.start) - y(normalRange.endInclusive)))
        }
        val step = size.width / (values.size - 1)
        val p = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(0f, y(v)) else lineTo(i * step, y(v)) }
        }
        drawPath(p, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, 3.dp.toPx(), Offset(size.width, y(values.last())))
    }
}

data class LiveValue(val label: String, val value: String, val unit: String)

/** Dark instrument strip shown while driving. Same look in light and dark themes, like a dashboard. */
@Composable
fun LiveStrip(values: List<LiveValue>, modifier: Modifier = Modifier, statusText: String = "Live") {
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Color(0xFF161B20)).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(Color(0xFF74D69C), CircleShape))
            Text(statusText, style = MaterialTheme.typography.labelMedium, color = Color(0xFFBAC4CC), modifier = Modifier.padding(start = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            values.forEach { v ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(v.value, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"), color = Color(0xFFEEF1F3))
                    Text("${v.label} ${v.unit}".trim(), style = MaterialTheme.typography.labelSmall, color = Color(0xFF9AA5AE), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** "Step 2 of 6" as segments, for onboarding. */
@Composable
fun StepIndicator(current: Int, total: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Step $current of $total" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(total) { i ->
            Box(
                Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (i < current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

/**
 * Brand artwork, shared with the launcher icon (res/drawable/ic_launcher_*.xml use the same
 * path strings): a car front with a health check in the grille. No text, so the name can change.
 */
object BrandPaths {
    const val CHECK_RAW = "M45,62.5L49.5,58L53,61.5L60.5,54L65,58.5L53,70.5Z"
    const val BODY =
        "M40,36H68Q72,36 73.5,39.5L80,51Q86,52 86,58V70Q86,74 82,74H80V79Q80,81 78,81H72Q70,81 70,79V74H38V79Q38,81 36,81H30Q28,81 28,79V74H26Q22,74 22,70V58Q22,52 28,51L34.5,39.5Q36,36 40,36Z" +
            "M41,41H67L72.5,50H35.5Z" +
            "M27,61a4,4 0,1 0,8 0a4,4 0,1 0,-8 0Z" +
            "M73,61a4,4 0,1 0,8 0a4,4 0,1 0,-8 0Z" +
            CHECK_RAW
}

@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 72.dp, tile: Color = MaterialTheme.colorScheme.primary, mark: Color = Color(0xFFF4F7F8), accent: Color = Color(0xFFF0581F)) {
    val vector = ImageVector.Builder(defaultWidth = size, defaultHeight = size, viewportWidth = 108f, viewportHeight = 108f).apply {
        addGroup(scaleX = 1.3f, scaleY = 1.3f, pivotX = 54f, pivotY = 54f, translationY = -5.9f) {
            addPath(PathParser().parsePathString(BrandPaths.BODY).toNodes(), pathFillType = PathFillType.EvenOdd, fill = SolidColor(mark))
            addPath(PathParser().parsePathString(BrandPaths.CHECK_RAW).toNodes(), fill = SolidColor(accent))
        }
    }.build()
    Box(modifier.size(size).background(tile, RoundedCornerShape(size * 0.28f))) {
        Image(vector, contentDescription = null, modifier = Modifier.size(size))
    }
}

private inline fun ImageVector.Builder.addGroup(
    scaleX: Float, scaleY: Float, pivotX: Float, pivotY: Float, translationY: Float, block: ImageVector.Builder.() -> Unit,
) {
    addGroup(scaleX = scaleX, scaleY = scaleY, pivotX = pivotX, pivotY = pivotY, translationY = translationY)
    block()
    clearGroup()
}

@ComponentPreviews
@Composable
private fun ScoreRingPreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        ScoreRing(82, Status.Good, size = 140.dp)
        ScoreRing(58, Status.Watch, size = 96.dp)
        ScoreRing(null, Status.Unknown, size = 72.dp, caption = "")
    }
}

@ComponentPreviews
@Composable
private fun SparkAndLivePreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Sparkline(listOf(88f, 90f, 93f, 96f, 99f, 101f, 103f, 105f), color = Status.Watch.style().accent, normalRange = 85f..100f)
        LiveStrip(listOf(LiveValue("Speed", "42", "km/h"), LiveValue("Coolant", "96", "°C"), LiveValue("Battery", "14.1", "V"), LiveValue("Mileage", "15.8", "km/L")))
        StepIndicator(2, 6)
    }
}

@ComponentPreviews
@Composable
private fun BrandMarkPreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        BrandMark(size = 108.dp)
        BrandMark(size = 48.dp)
        BrandMark(size = 48.dp, tile = MaterialTheme.colorScheme.primaryContainer, mark = MaterialTheme.colorScheme.onPrimaryContainer, accent = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
