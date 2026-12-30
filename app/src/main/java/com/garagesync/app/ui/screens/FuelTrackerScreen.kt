package com.garagesync.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import com.garagesync.app.ui.theme.OrangePrimaryDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuelTrackerScreen(
    viewModel: GarageSyncViewModel,
    vehicleId: String,
    onBack: () -> Unit,
    onAddFuel: () -> Unit,
    onEditEntry: (String) -> Unit,
) {
    val entries by viewModel.fuelEntriesFlow(vehicleId).collectAsState(initial = emptyList())
    var viewingEntry by remember { mutableStateOf<FuelEntry?>(null) }

    val detailEntry = viewingEntry
    if (detailEntry != null) {
        FuelDetailScreen(
            entry = detailEntry,
            onBack = { viewingEntry = null },
            onEdit = { onEditEntry(detailEntry.id) },
        )
        return
    }

    val latestMileage = entries.firstOrNull { it.mileageKmPerLitre != null }?.mileageKmPerLitre
    val mileages = entries.mapNotNull { it.mileageKmPerLitre }
    val avgMileage = mileages.takeIf { it.isNotEmpty() }?.average()
    val bestMileage = mileages.maxOrNull()
    val lastOdometer = entries.firstOrNull()?.odometerKm
    val mileageSeries = remember(entries) {
        entries.asReversed().mapNotNull { entry -> entry.mileageKmPerLitre?.let { MileagePoint(entry.dateMillis, it) } }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Fuel Tracker", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddFuel, containerColor = OrangePrimaryDark) {
                Icon(Icons.Filled.Add, contentDescription = "Add fuel entry")
            }
        },
    ) { innerPadding ->
        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(80.dp))
                Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = OnSurfaceMutedDark, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("No fuel entries yet", color = OnSurfaceMutedDark)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Tap + to log your first fill-up and start tracking mileage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceMutedDark,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
            ) {
                item {
                    MileageOverviewCard(
                        latestMileage = latestMileage,
                        avgMileage = avgMileage,
                        bestMileage = bestMileage,
                        fillCount = entries.size,
                        lastOdometer = lastOdometer,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    MileageTrendCard(points = mileageSeries)
                    Spacer(modifier = Modifier.height(24.dp))
                    Text("Recent transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                }
                items(entries) { entry ->
                    FuelTrackerEntryRow(entry, onClick = { viewingEntry = entry })
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun FuelTrackerEntryRow(entry: FuelEntry, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .clickable(enabled = !entry.isPending, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(OrangePrimaryDark.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = OrangePrimaryDark, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.fuelStation.ifBlank { "Fuel fill-up" }, fontWeight = FontWeight.SemiBold)
                val dateText = entry.dateMillis.takeIf { it > 0 }?.let { formatDate(it) }
                if (dateText != null) {
                    Text(dateText, style = MaterialTheme.typography.labelMedium, color = OnSurfaceMutedDark)
                }
            }
            if (entry.isPending) {
                Text("Syncing\u2026", style = MaterialTheme.typography.labelMedium, color = OrangePrimaryDark)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FuelDetailScreen(entry: FuelEntry, onBack: () -> Unit, onEdit: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Fuel details", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Text(entry.fuelStation.ifBlank { "Fuel fill-up" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(20.dp))
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val dateText = entry.dateMillis.takeIf { it > 0 }?.let { formatDate(it) }
                    FuelDetailRow(label = "Date", value = dateText ?: "--")
                    FuelDetailRow(label = "Odometer", value = "${entry.odometerKm.roundToInt()} km")
                    FuelDetailRow(label = "Litres", value = "${entry.litres} L")
                    FuelDetailRow(label = "Amount paid", value = "\u20B9${entry.amount.roundToInt()}")
                    FuelDetailRow(
                        label = "Mileage",
                        value = entry.mileageKmPerLitre?.let { "${it.oneDecimal()} km/l" } ?: "First entry",
                    )
                    if (entry.costPerKm != null) {
                        FuelDetailRow(label = "Cost per km", value = "\u20B9${entry.costPerKm.oneDecimal()}")
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = OnSurfaceMutedDark)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MileageOverviewCard(
    latestMileage: Double?,
    avgMileage: Double?,
    bestMileage: Double?,
    fillCount: Int,
    lastOdometer: Double?,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                MileageCell(modifier = Modifier.weight(1f), label = "Latest mileage", value = latestMileage?.let { "${it.oneDecimal()} km/l" } ?: "--")
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                MileageCell(modifier = Modifier.weight(1f), label = "Average mileage", value = avgMileage?.let { "${it.oneDecimal()} km/l" } ?: "--")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                MileageCell(modifier = Modifier.weight(1f), label = "Best mileage", value = bestMileage?.let { "${it.oneDecimal()} km/l" } ?: "--")
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                MileageCell(modifier = Modifier.weight(1f), label = "Fill-ups logged", value = "$fillCount")
            }
            if (lastOdometer != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                MileageCell(modifier = Modifier.fillMaxWidth(), label = "Odometer", value = "${lastOdometer.roundToInt()} km")
            }
        }
    }
}

@Composable
private fun MileageCell(modifier: Modifier = Modifier, label: String, value: String) {
    Column(
        modifier = modifier.padding(vertical = 14.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMutedDark)
    }
}

private data class MileagePoint(val dateMillis: Long, val mileage: Double)

@Composable
private fun MileageTrendCard(points: List<MileagePoint>) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Mileage trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (points.size < 2) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Add more fill-ups to see your mileage trend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceMutedDark,
                )
            } else {
                Spacer(modifier = Modifier.height(14.dp))
                MileageLineChart(
                    points = points,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                )
            }
        }
    }
}

@Composable
private fun MileageLineChart(points: List<MileagePoint>, modifier: Modifier = Modifier) {
    val lineColor = OrangePrimaryDark
    val gridColor = MaterialTheme.colorScheme.outline
    val labelColor = OnSurfaceMutedDark
    val textMeasurer = rememberTextMeasurer()

    val rawMin = points.minOf { it.mileage }
    val rawMax = points.maxOf { it.mileage }
    val span = (rawMax - rawMin).let { if (it < 1.0) 1.0 else it }
    val minValue = rawMin - span * 0.15
    val maxValue = rawMax + span * 0.15
    val xLabelIndices = remember(points) { decimateIndices(points.size) }

    Canvas(modifier = modifier) {
        val labelStyle = TextStyle(color = labelColor, fontSize = 10.sp)
        val leftAxisWidth = 44.dp.toPx()
        val bottomAxisHeight = 22.dp.toPx()
        val topPadding = 8.dp.toPx()
        val rightPadding = 8.dp.toPx()

        val plotLeft = leftAxisWidth
        val plotTop = topPadding
        val plotRight = size.width - rightPadding
        val plotBottom = size.height - bottomAxisHeight
        val plotWidth = plotRight - plotLeft
        val plotHeight = plotBottom - plotTop

        fun yFor(value: Double): Float {
            val ratio = ((value - minValue) / (maxValue - minValue)).toFloat()
            return plotBottom - ratio * plotHeight
        }

        fun xFor(index: Int): Float =
            if (points.size == 1) plotLeft else plotLeft + plotWidth * (index.toFloat() / (points.size - 1))

        // Horizontal grid lines + y-axis mileage labels.
        listOf(0f, 0.5f, 1f).forEach { fraction ->
            val value = minValue + (maxValue - minValue) * fraction
            val y = plotBottom - fraction * plotHeight
            drawLine(
                color = gridColor.copy(alpha = 0.3f),
                start = Offset(plotLeft, y),
                end = Offset(plotRight, y),
                strokeWidth = 1.dp.toPx(),
            )
            val label = "${value.oneDecimal()}"
            val measured = textMeasurer.measure(label, labelStyle)
            drawText(
                textMeasurer = textMeasurer,
                text = label,
                topLeft = Offset(leftAxisWidth - measured.size.width - 6.dp.toPx(), (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)),
                style = labelStyle,
            )
        }

        // Vertical grid lines + x-axis date labels.
        xLabelIndices.forEach { index ->
            val x = xFor(index)
            drawLine(
                color = gridColor.copy(alpha = 0.18f),
                start = Offset(x, plotTop),
                end = Offset(x, plotBottom),
                strokeWidth = 1.dp.toPx(),
            )
            val label = shortDate(points[index].dateMillis)
            val measured = textMeasurer.measure(label, labelStyle)
            drawText(
                textMeasurer = textMeasurer,
                text = label,
                topLeft = Offset((x - measured.size.width / 2f).coerceIn(0f, size.width - measured.size.width), plotBottom + 6.dp.toPx()),
                style = labelStyle,
            )
        }

        val offsets = points.mapIndexed { index, point -> Offset(xFor(index), yFor(point.mileage)) }
        val linePath = smoothPath(offsets)

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(offsets.last().x, plotBottom)
            lineTo(offsets.first().x, plotBottom)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.25f), lineColor.copy(alpha = 0f)),
                startY = plotTop,
                endY = plotBottom,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        offsets.forEachIndexed { index, offset ->
            val isLast = index == offsets.size - 1
            drawCircle(
                color = lineColor,
                radius = if (isLast) 5.dp.toPx() else 3.dp.toPx(),
                center = offset,
            )
        }
    }
}

/** Catmull-Rom spline through the points, converted to cubic Bezier segments for a smooth (non-sharp) curve. */
private fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 1) return path
    for (i in 0 until points.size - 1) {
        val p0 = if (i == 0) points[i] else points[i - 1]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = if (i + 2 < points.size) points[i + 2] else p2
        val cp1x = p1.x + (p2.x - p0.x) / 6f
        val cp1y = p1.y + (p2.y - p0.y) / 6f
        val cp2x = p2.x - (p3.x - p1.x) / 6f
        val cp2y = p2.y - (p3.y - p1.y) / 6f
        path.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
    }
    return path
}

/** Picks up to 4 evenly spread indices (always including the first and last) so x-axis labels don't overlap. */
private fun decimateIndices(count: Int): List<Int> {
    if (count <= 4) return (0 until count).toList()
    val maxLabels = 4
    val step = (count - 1).toFloat() / (maxLabels - 1)
    return (0 until maxLabels).map { (it * step).roundToInt() }.distinct()
}

private fun shortDate(millis: Long): String =
    SimpleDateFormat("d MMM yy", Locale.getDefault()).format(Date(millis))

private fun Double.oneDecimal(): Double = (this * 10).roundToInt() / 10.0
