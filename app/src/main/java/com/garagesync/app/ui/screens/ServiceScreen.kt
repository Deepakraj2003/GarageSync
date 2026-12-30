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

fun nextServiceText(vehicle: Vehicle): String =
    listOfNotNull(vehicle.nextServiceDueKm?.let(::km), vehicle.nextServiceDueMillis?.let(::fullDate)).joinToString(" or ")

@Composable
fun ServiceScreen(viewModel: GarageSyncViewModel, data: VehicleData, go: (String) -> Unit) {
    val vehicle = data.vehicle
    var editingNext by rememberSaveable { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    val months = remember(data) { data.months(6) }
    var selected by rememberSaveable { mutableIntStateOf(5) }

    Page("Service", isTab = true, gap = 12.dp) {
        if (vehicle.hasNextService) {
            Hero(onClick = { editingNext = true }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    val left = data.kmToService
                    val days = vehicle.nextServiceDueMillis?.let { daysUntil(it) }
                    Ring(data.serviceProgress ?: 0f, Amber, colors.heroTrack, 11.dp, round = true) {
                        Figure(number(kotlin.math.abs(left ?: (days ?: 0).toDouble())), 31)
                        val unit = if (left != null) "km" else "days"
                        Label("$unit ${if ((left ?: (days ?: 0).toDouble()) < 0) "over" else "left"}", size = 14f, color = colors.heroMuted)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column {
                            Label(vehicle.serviceName, size = 20f, weight = 600, maxLines = 2)
                            Label(nextServiceText(vehicle), size = 14f, color = colors.heroMuted)
                        }
                        FilledButton("Mark as done", { go("new/service?done=true") }, height = 48.dp)
                    }
                }
            }
        } else {
            Hero(gap = 18.dp) {
                Column {
                    Label("Next service", size = 20f, weight = 600)
                    Label("Set the reading or date it is due and we'll remind you.", Modifier.padding(top = 2.dp), color = colors.heroMuted)
                }
                FilledButton("Set the next service", { editingNext = true })
            }
        }
        if (data.service.isEmpty()) {
            Panel {
                SectionTitle("No service entries yet")
                Label("Keep every job, cost and bill in one place.", Modifier.padding(top = 4.dp, bottom = 16.dp), color = colors.muted)
                FilledButton("Add service", { go("new/service") })
            }
        } else {
            val month = months[selected]
            Panel(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label("Service cost in ${month.month.longName()}", color = colors.muted)
                        Figure(money(month.service), 34, Modifier.padding(top = 2.dp))
                        val jobs = data.service.filter { java.time.YearMonth.from(it.dateMillis.toLocalDate()) == month.month }.map { it.description }
                        Label(
                            when {
                                jobs.isEmpty() -> "No service this month"
                                jobs.size == 1 -> jobs[0]
                                jobs.size == 2 -> "${jobs[0]} and ${jobs[1].replaceFirstChar(Char::lowercase)}"
                                else -> "${jobs[0]} and ${jobs.size - 1} more"
                            },
                            Modifier.padding(top = 3.dp), size = 14f, maxLines = 1,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Label(money(months.sumOf { it.service }), size = 16f, weight = 600)
                        Label("6 months", size = 14f, color = colors.muted)
                    }
                }
                BarChart(
                    months.map { Bar(it.month.shortName(), it.service, 0.0, "${it.month.longName()}, ${money(it.service)}") },
                    selected, { selected = it }, 112.dp, Modifier.padding(top = 8.dp), lowerOn = Amber, lowerOff = colors.amberSoft, showEmpty = true,
                )
            }
            Panel(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp)) {
                SectionTitle("History")
                (if (all) data.service else data.service.take(8)).forEachIndexed { i, entry ->
                    if (i > 0) Divider()
                    EntryRow(
                        entry.description, "${entryDate(entry.dateMillis)} at ${km(entry.odometerKm)}", money(entry.cost),
                        if (entry.isPending) "Syncing" else if (entry.billBase64.isNotBlank()) "Bill attached" else "No bill",
                    ) { go("service/${entry.id}") }
                }
                if (!all && data.service.size > 8) {
                    Divider()
                    TextTap("Show all ${data.service.size}", { all = true }, Modifier.fillMaxWidth())
                }
            }
        }
    }
    if (editingNext) NextServiceDialog(data, viewModel) { editingNext = false }
}

@Composable
fun NextServiceDialog(data: VehicleData, viewModel: GarageSyncViewModel, onDismiss: () -> Unit) {
    val vehicle = data.vehicle
    var note by rememberSaveable { mutableStateOf(vehicle.serviceName) }
    var dueKm by rememberSaveable { mutableStateOf(vehicle.nextServiceDueKm?.let(::quantity).orEmpty()) }
    var dueMillis by rememberSaveable { mutableStateOf(vehicle.nextServiceDueMillis) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val kmValue = parseNumber(dueKm)
    val validKm = dueKm.isBlank() || (kmValue != null && kmValue > 0)
    fun save(km: Double?, millis: Long?) {
        viewModel.saveVehicle(
            vehicle.copy(
                nextServiceDueKm = km, nextServiceDueMillis = millis, nextServiceNote = note.trim(),
                nextServiceFromKm = if (km == vehicle.nextServiceDueKm) vehicle.nextServiceFromKm else null,
            ),
        )
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Next service") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Name", note, { note = it }, onPanel = true)
                Field(
                    "Due at", dueKm, { dueKm = it }, onPanel = true, unit = "km", placeholder = quantity(data.odometer + DEFAULT_SERVICE_INTERVAL_KM),
                    helper = "Now at ${km(data.odometer)}", keyboard = androidx.compose.ui.text.input.KeyboardType.Decimal,
                )
                OutlineButton(dueMillis?.let { "Or by ${fullDate(it)}" } ?: "Add a date too", Glyph.Bell, { pickingDate = true })
                if (dueMillis != null) TextTap("Remove date", { dueMillis = null })
            }
        },
        confirmButton = {
            TextButton(onClick = { save(kmValue, dueMillis) }, enabled = validKm && (kmValue != null || dueMillis != null)) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (vehicle.hasNextService) TextButton(onClick = { save(null, null) }) { Text("Remove", color = colors.danger) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
    if (pickingDate) DateDialog(dueMillis ?: LocalDate.now().plusMonths(6).toMillis(), { dueMillis = it }) { pickingDate = false }
}

@Composable
fun ServiceDetailScreen(viewModel: GarageSyncViewModel, data: VehicleData, entryId: String, onBack: () -> Unit, go: (String) -> Unit) {
    val entry = data.service.firstOrNull { it.id == entryId }
    var confirming by rememberSaveable { mutableStateOf(false) }
    Page(
        "Service details", onBack,
        trailing = { if (entry != null) IconTap(Glyph.Pencil, "Edit", { go("new/service?id=$entryId") }, background = colors.card, size = 22) },
    ) {
        if (entry == null) {
            Label("This entry is no longer here.", color = colors.muted)
            return@Page
        }
        Hero {
            Label(entry.description, size = 18f, weight = 500)
            Figure(money(entry.cost), 54, Modifier.padding(top = 6.dp))
            Label(longDate(entry.dateMillis), Modifier.padding(top = 4.dp), color = colors.heroMuted)
        }
        val labour = entry.labourCost
        if (labour != null && entry.cost > 0) {
            val parts = (entry.cost - labour).coerceAtLeast(0.0)
            Panel {
                SectionTitle("What you paid for")
                SplitBar(listOf(parts to colors.strong, labour to Amber))
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    Legend(colors.strong, "Parts", money(parts))
                    Legend(Amber, "Labour", money(labour))
                }
            }
        }
        FactPanel(
            listOfNotNull(
                entry.location.takeIf { it.isNotBlank() }?.let { "Workshop" to it },
                "Odometer" to km(entry.odometerKm),
                entry.nextCheckKm?.let { "Next check" to km(it) },
            ),
        )
        if (entry.billBase64.isNotBlank()) {
            val bill = Attachment(entry.billBase64, entry.billMimeType, "Service bill")
            BillCard("Service bill", bill.isPdf) { viewModel.openAttachment = bill; go("viewer") }
        }
        if (entry.note.isNotBlank()) {
            Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
                Label("Note", size = 14f, color = colors.muted)
                Label(entry.note, Modifier.padding(top = 2.dp), size = 16f)
            }
        }
        TextTap("Delete entry", { confirming = true }, Modifier.fillMaxWidth(), colors.danger)
    }
    if (confirming) {
        ConfirmDialog(
            "Delete this service entry?", "Its bill will be deleted too. This can't be undone.", "Delete",
            { onBack(); viewModel.deleteService(data.vehicle.id, entryId) }, { confirming = false },
        )
    }
}
