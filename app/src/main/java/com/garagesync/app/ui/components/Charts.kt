package com.garagesync.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garagesync.app.ui.theme.Amber
import com.garagesync.app.ui.theme.Anek
import com.garagesync.app.ui.theme.Navy
import com.garagesync.app.ui.theme.colors
import com.garagesync.app.util.quantity
import kotlin.math.floor

data class Bar(val label: String, val lower: Double, val upper: Double = 0.0, val description: String)

@Composable
private fun Modifier.pick(description: String, on: Boolean, onClick: () -> Unit) =
    clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        .semantics { contentDescription = description; selected = on }

@Composable
fun BarChart(
    bars: List<Bar>,
    selected: Int,
    onSelect: (Int) -> Unit,
    barArea: Dp,
    modifier: Modifier = Modifier,
    lowerOn: Color = colors.strong,
    lowerOff: Color = colors.barMuted,
    showEmpty: Boolean = false,
) {
    val max = bars.maxOfOrNull { it.lower + it.upper }?.takeIf { it > 0 } ?: 1.0
    Row(modifier.fillMaxWidth().height(barArea + 26.dp)) {
        bars.forEachIndexed { i, bar ->
            val on = i == selected
            Column(
                Modifier.weight(1f).fillMaxHeight().pick(bar.description, on) { onSelect(i) },
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                @Composable
                fun Piece(value: Double, color: Color) {
                    if (value > 0) {
                        val h = maxOf(4.dp, (barArea - 6.dp) * (value / max).toFloat())
                        Box(Modifier.size(30.dp, h).clip(RoundedCornerShape(minOf(8.dp, h / 2))).background(color))
                    }
                }
                if (showEmpty && bar.lower + bar.upper <= 0) {
                    Box(Modifier.size(30.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(if (on) lowerOn else lowerOff))
                }
                Piece(bar.upper, if (on) Amber else colors.amberSoft)
                if (bar.upper > 0 && bar.lower > 0) Box(Modifier.height(2.dp))
                Piece(bar.lower, if (on) lowerOn else lowerOff)
                Label(
                    bar.label, Modifier.height(26.dp).padding(top = 6.dp), size = 13f, weight = if (on) 700 else 400,
                    color = if (on) colors.ink else colors.muted, maxLines = 1,
                )
            }
        }
    }
}

data class Point(val label: String, val value: Double, val description: String)

/** Three round gridlines that hold every value. */
fun axisFor(values: List<Double>): List<Double> {
    val min = values.min()
    val max = values.max()
    var step = 1.0
    while (true) {
        for (factor in listOf(1.0, 2.0, 5.0)) {
            val low = floor(min / (step * factor)) * step * factor
            if (low + 2 * step * factor >= max) return listOf(low, low + step * factor, low + 2 * step * factor)
        }
        step *= 10
    }
}

@Composable
fun LineChart(points: List<Point>, average: Double?, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val axis = remember(points, average) { axisFor(points.map { it.value } + listOfNotNull(average)) }
    val measurer = rememberTextMeasurer()
    val c = colors
    BoxWithConstraints(modifier.fillMaxWidth().height(176.dp)) {
        val left = 52.dp
        val right = maxWidth - 24.dp
        val top = 10.dp
        val bottom = 140.dp
        fun x(i: Int): Dp = if (points.size == 1) (left + right) / 2 else left + (right - left) * i / (points.size - 1)
        fun y(v: Double): Dp = bottom - (bottom - top) * ((v - axis[0]) / (axis[2] - axis[0])).toFloat()

        Canvas(Modifier.fillMaxSize()) {
            val labelStyle = TextStyle(color = c.muted, fontSize = 13.sp, fontFamily = Anek)
            axis.forEach { v ->
                val gy = y(v).toPx()
                drawLine(c.line, Offset(30.dp.toPx(), gy), Offset(size.width, gy), 1.dp.toPx())
                val layout = measurer.measure(quantity(v), labelStyle)
                drawText(layout, topLeft = Offset(0f, gy - layout.size.height / 2f))
            }
            val at = points.mapIndexed { i, p -> Offset(x(i).toPx(), y(p.value).toPx()) }
            val line = Path().apply {
                moveTo(at[0].x, at[0].y)
                at.zipWithNext { a, b ->
                    val mid = (a.x + b.x) / 2
                    cubicTo(mid, a.y, mid, b.y, b.x, b.y)
                }
            }
            val floorY = bottom.toPx()
            if (at.size > 1) {
                val area = Path().apply {
                    addPath(line)
                    lineTo(at.last().x, floorY)
                    lineTo(at.first().x, floorY)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(c.ink.copy(alpha = 0.22f), c.ink.copy(alpha = 0f)), at.minOf { it.y }, floorY))
            }
            if (average != null) {
                val ay = y(average).toPx()
                drawLine(
                    c.muted, Offset(30.dp.toPx(), ay), Offset(size.width, ay), 1.5.dp.toPx(), StrokeCap.Round,
                    PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())),
                )
            }
            drawPath(line, c.ink, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round))
            at.getOrNull(selected)?.let { drawLine(c.ink, it, Offset(it.x, floorY), 1.dp.toPx()) }
            at.forEachIndexed { i, o ->
                val r = (if (i == selected) 10.5.dp else 7.dp).toPx()
                drawCircle(if (i == selected && c.ink != Navy) c.card else c.ink, r, o)
                drawCircle(if (i == selected) Amber else c.card, r - 2.5.dp.toPx(), o)
            }
        }
        val slot = if (points.size > 1) (right - left) / (points.size - 1) else 80.dp
        points.forEachIndexed { i, p ->
            val on = i == selected
            Box(Modifier.offset(x = x(i) - slot / 2).width(slot).fillMaxHeight().pick(p.description, on) { onSelect(i) }, contentAlignment = Alignment.BottomCenter) {
                Label(
                    p.label, size = 13f, weight = if (on) 700 else 500, color = if (on) c.ink else c.muted, align = TextAlign.Center, maxLines = 1,
                )
            }
        }
    }
}

/** A ring with one highlighted arc, starting from the top. */
@Composable
fun Ring(
    fraction: Float,
    color: Color,
    track: Color,
    stroke: Dp,
    round: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = Box(modifier.size(132.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
        val w = stroke.toPx()
        val style = Stroke(w, cap = if (round) StrokeCap.Round else StrokeCap.Butt)
        val box = Size(size.width - w, size.height - w)
        drawArc(track, 0f, 360f, false, Offset(w / 2, w / 2), box, style = Stroke(w))
        if (fraction > 0f) drawArc(color, -90f, 360f * fraction, false, Offset(w / 2, w / 2), box, style = style)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
}

@Composable
fun Meter(fraction: Float, color: Color, track: Color, height: Dp, modifier: Modifier = Modifier) = Box(
    modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height / 2)).background(track),
) {
    Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(RoundedCornerShape(height / 2)).background(color))
}

@Composable
fun SplitBar(parts: List<Pair<Double, Color>>) = Row(
    Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp).height(14.dp).clip(RoundedCornerShape(7.dp)),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
) {
    parts.filter { it.first > 0 }.forEach { (value, color) ->
        Box(Modifier.weight(value.toFloat()).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(color))
    }
}
