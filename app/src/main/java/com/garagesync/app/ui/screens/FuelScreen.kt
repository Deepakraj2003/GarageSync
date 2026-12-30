package com.garagesync.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import com.garagesync.app.data.logic.*
import com.garagesync.app.data.model.*
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.components.*
import com.garagesync.app.ui.theme.*
import com.garagesync.app.util.*
import java.time.LocalDate
import java.time.YearMonth

private const val COLLAPSED_ROWS = 8

@Composable
fun FuelScreen(data: VehicleData, go: (String) -> Unit) {
    val unit = data.vehicle.mileageUnit
    val now = YearMonth.now()
    var showCost by rememberSaveable { mutableStateOf(false) }
    var halfYear by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable(showCost, halfYear) { mutableIntStateOf(-1) }

    Page("Fuel", isTab = true, gap = 12.dp) {
        Segments(listOf("Mileage", "Fuel cost"), if (showCost) 1 else 0, { showCost = it == 1 }, height = 44.dp)
        if (data.fuel.isEmpty()) {
            Panel {
                SectionTitle("No fill-ups yet")
                Label("Log one now and another at your next full tank to see your mileage.", Modifier.padding(top = 4.dp, bottom = 16.dp), color = colors.muted)
                FilledButton("Add fill-up", { go("new/fuel") })
            }
            return@Page
        }
        Panel(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp)) {
            val points = remember(data, showCost, halfYear) { fuelPoints(data, showCost, halfYear, now) }
            val selected = if (picked in points.indices) picked else points.lastIndex
            val point = points.getOrNull(selected)
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    when {
                        point == null -> Figure("\u2013", 48)
                        showCost -> Figure(money(point.value), if (point.value >= 100_000) 36 else 48)
                        else -> FigureWithUnit(oneDecimal(point.value), unit, 48, 20)
                    }
                    if (point != null) {
                        Label(point.label + if (!halfYear) " fill-up" else if (showCost) " total" else " average", color = colors.muted)
                    }
                }
                Row(Modifier.offset(x = 8.dp)) {
                    listOf("Month", "6 months").forEachIndexed { i, text ->
                        Choice(
                            text, halfYear == (i == 1), { halfYear = i == 1 }, Modifier.width(if (i == 0) 66.dp else 84.dp), 44.dp,
                            background = if (halfYear == (i == 1)) colors.field else Color.Transparent, ink = colors.ink, size = 14f,
                        )
                    }
                }
            }
            if (point == null) {
                Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                    Label(
                        if (showCost) "No fill-ups in ${now.longName()} yet."
                        else if (halfYear) "Mileage shows after two full tanks." else "No full-tank mileage in ${now.longName()} yet.",
                        color = colors.muted,
                    )
                }
            } else {
                Row(Modifier.padding(vertical = 12.dp)) { ComparisonPill(points, selected, showCost, data.average) }
                if (showCost) {
                    BarChart(points.map { Bar(it.label, it.value, 0.0, it.description) }, selected, { picked = it }, 150.dp, showEmpty = true)
                } else {
                    LineChart(points, data.average, selected, { picked = it })
                }
            }
        }
        Panel(padding = PaddingValues(start = 22.dp, end = 22.dp, top = 13.dp, bottom = 11.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(data.average?.let { "${oneDecimal(it)} $unit" } ?: "\u2013", "Average")
                Stat(data.fuel.mapNotNull { it.mileageKmPerLitre }.maxOrNull()?.let { "${oneDecimal(it)} $unit" } ?: "\u2013", "Best")
                Stat(averageCostPerKm(data.fuel)?.let(::moneyExact) ?: "\u2013", "Per km")
            }
        }
        Panel(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp)) {
            val entries = remember(data.fuel) { data.fuel.sortedByDescending { it.dateMillis } }
            var all by rememberSaveable { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Recent fill-ups")
                Label("${money(data.months(1).single().fuel)} in ${now.longName()}", size = 14f, color = colors.muted)
            }
            (if (all) entries else entries.take(COLLAPSED_ROWS)).forEachIndexed { i, entry ->
                if (i > 0) Divider()
                EntryRow(
                    entryDate(entry.dateMillis), "${quantity(entry.litres)} ${data.vehicle.fuelUnit} at ${km(entry.odometerKm)}", money(entry.amount),
                    when {
                        entry.isPending -> "Syncing"
                        entry.mileageKmPerLitre != null -> "${oneDecimal(entry.mileageKmPerLitre)} $unit"
                        !entry.filledToTop -> "Part fill"
                        else -> "First fill"
                    },
                ) { go("fuel/${entry.id}") }
            }
            if (!all && entries.size > COLLAPSED_ROWS) {
                Divider()
                TextTap("Show all ${entries.size}", { all = true }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The year is only worth showing once it isn't the current one. */
fun entryDate(millis: Long): String =
    if (millis.toLocalDate().year == LocalDate.now().year) shortDate(millis) else fullDate(millis)

private fun fuelPoints(data: VehicleData, cost: Boolean, halfYear: Boolean, now: YearMonth): List<Point> {
    val unit = data.vehicle.mileageUnit
    if (halfYear) {
        if (cost) return data.months(6, now).map { Point(it.month.shortName(), it.fuel, "${it.month.longName()}, ${money(it.fuel)}") }
        return (5 downTo 0).mapNotNull { back ->
            val month = now.minusMonths(back.toLong())
            averageMileage(data.fuel.filter { YearMonth.from(it.dateMillis.toLocalDate()) == month })
                ?.let { Point(month.shortName(), it, "${month.longName()}, ${oneDecimal(it)} $unit") }
        }
    }
    return data.fuel.filter { YearMonth.from(it.dateMillis.toLocalDate()) == now && (cost || it.mileageKmPerLitre != null) }
        .sortedBy { it.dateMillis }.takeLast(6).map {
            val value = if (cost) it.amount else it.mileageKmPerLitre!!
            Point(shortDate(it.dateMillis), value, "${shortDate(it.dateMillis)}, ${if (cost) money(value) else "${oneDecimal(value)} $unit"}")
        }
}

@Composable
private fun ComparisonPill(points: List<Point>, selected: Int, cost: Boolean, average: Double?) {
    val value = points[selected].value
    val (text, good) = if (cost) {
        val before = points.getOrNull(selected - 1)
        val diff = before?.let { value - it.value }
        when {
            diff == null -> "First in this view" to false
            diff == 0.0 -> "Same as ${before.label}" to true
            diff > 0 -> "${money(diff)} more than ${before.label}" to false
            else -> "${money(-diff)} less than ${before.label}" to true
        }
    } else {
        val diff = value - (average ?: value)
        when {
            diff > -0.05 && diff < 0.05 -> "Same as your average" to true
            diff > 0 -> "${oneDecimal(diff)} above your average" to true
            else -> "${oneDecimal(-diff)} below your average" to false
        }
    }
    Pill(text, if (good) colors.good else colors.chip, if (good) colors.onGood else colors.ink)
}

@Composable
fun FuelDetailScreen(viewModel: GarageSyncViewModel, data: VehicleData, entryId: String, onBack: () -> Unit, go: (String) -> Unit) {
    val entry = data.fuel.firstOrNull { it.id == entryId }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val vehicle = data.vehicle
    Page(
        "Fill-up", onBack,
        trailing = { if (entry != null) IconTap(Glyph.Pencil, "Edit", { go("new/fuel?id=$entryId") }, background = colors.card, size = 22) },
    ) {
        if (entry == null) {
            Label("This entry is no longer here.", color = colors.muted)
            return@Page
        }
        val month = YearMonth.from(entry.dateMillis.toLocalDate())
        val inMonth = data.fuel.filter { it.mileageKmPerLitre != null && YearMonth.from(it.dateMillis.toLocalDate()) == month }
        val isBest = inMonth.size > 1 && inMonth.maxByOrNull { it.mileageKmPerLitre!! }?.id == entry.id
        Hero(gap = 18.dp) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    if (entry.mileageKmPerLitre != null) {
                        FigureWithUnit(oneDecimal(entry.mileageKmPerLitre), vehicle.mileageUnit, 54, 22)
                    } else {
                        Figure(if (entry.filledToTop) "First fill-up" else "Part fill", 40)
                    }
                    Label(longDate(entry.dateMillis), Modifier.padding(top = 4.dp), color = colors.heroMuted)
                }
                if (isBest) Pill("Best in ${month.longName()}", Amber, Navy)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.heroTrack))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(money(entry.amount), "Paid", colors.heroMuted)
                Stat("${quantity(entry.litres)} ${vehicle.fuelUnit}", "Fuel added", colors.heroMuted)
                Stat(entry.distanceKm?.let(::km) ?: "\u2013", "Distance", colors.heroMuted)
            }
        }
        if (entry.mileageKmPerLitre != null) {
            val before = data.fuel.filter { it.odometerKm < entry.odometerKm }.firstNotNullOfOrNull { it.mileageKmPerLitre }
            val rows = listOfNotNull(
                Triple("This one", entry.mileageKmPerLitre, Amber),
                before?.let { Triple("Last one", it, colors.strong) },
                data.average?.let { Triple("Average", it, colors.slate) },
            )
            val scale = rows.maxOf { it.second } * 1.08
            Panel {
                SectionTitle("How it compares")
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { (label, value, color) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Label(label, Modifier.width(92.dp))
                            Meter((value / scale).toFloat(), color, colors.field, 12.dp, Modifier.weight(1f))
                            Label(oneDecimal(value), Modifier.width(40.dp), weight = 600, align = androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                }
            }
        }
        FactPanel(
            listOfNotNull(
                entry.fuelStation.takeIf { it.isNotBlank() }?.let { "Fuel station" to it },
                "Price per ${vehicle.fuelUnitWord}" to (if (entry.litres > 0) moneyExact(entry.amount / entry.litres) else "\u2013"),
                "Odometer" to km(entry.odometerKm),
                entry.costPerKm?.let { "Fuel cost per km" to moneyExact(it) },
                "Filled to the top" to if (entry.filledToTop) "Yes" else "No",
            ),
            minHeight = 42.dp,
        )
        if (entry.billBase64.isNotBlank()) {
            val bill = Attachment(entry.billBase64, entry.billMimeType, "Fuel bill")
            BillCard("Fuel bill", bill.isPdf) { viewModel.openAttachment = bill; go("viewer") }
        }
        TextTap("Delete entry", { confirming = true }, Modifier.fillMaxWidth(), colors.danger)
    }
    if (confirming) {
        ConfirmDialog(
            "Delete this fill-up?", "Mileage for the next fill-up will be worked out again without it. This can't be undone.", "Delete",
            { onBack(); viewModel.deleteFuel(vehicle.id, entryId) }, { confirming = false },
        )
    }
}
