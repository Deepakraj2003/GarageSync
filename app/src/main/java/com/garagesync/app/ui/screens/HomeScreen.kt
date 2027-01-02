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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
fun HomeScreen(viewModel: GarageSyncViewModel, data: VehicleData, go: (String) -> Unit) {
    val documents by viewModel.documents.collectAsState()
    val custom by viewModel.reminders.collectAsState()
    val name by viewModel.displayName.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val items = remember(data.vehicle, documents, custom) { reminderItems(data.vehicle, documents, custom) }
    NotificationPermission(needed = items.isNotEmpty())

    Column(
        Modifier.fillMaxSize().background(colors.background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { go("garage") },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Label(data.vehicle.name, Modifier.weight(1f, fill = false), size = 22f, weight = 600, maxLines = 1)
                    GlyphIcon(Glyph.ChevronDown, size = 20, stroke = 2f, tint = colors.muted)
                }
            }
            IconTap(Glyph.Bell, "Reminders", { go("reminders") }, stroke = 1.7f)
            Box(
                Modifier.offset(x = 6.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button) { go("profile") }.semantics { contentDescription = "Profile" },
                contentAlignment = Alignment.Center,
            ) { Initial(name.ifBlank { user.contact() }, 36.dp, 15f, colors.card, colors.ink, 600) }
        }
        if (data.fuel.isEmpty() && data.service.isEmpty()) {
            GettingStarted(data, documents.isNotEmpty(), viewModel, go)
        } else {
            Dashboard(data, items, go)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun Dashboard(data: VehicleData, items: List<ReminderItem>, go: (String) -> Unit) {
    Hero(Modifier.offset(y = (-4).dp), onClick = { go("service") }, gap = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Figure(number(data.odometer), 60)
                Label("km driven", size = 16f, weight = 500)
            }
            data.average?.let {
                Column(horizontalAlignment = Alignment.End) {
                    Figure(oneDecimal(it), 30)
                    Label("${data.vehicle.mileageUnit} average", size = 16f, weight = 500)
                }
            }
        }
        val left = data.kmToService
        val progress = data.serviceProgress
        if (left != null && progress != null) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Label(if (left >= 0) "Service in ${km(left)}" else "Service overdue by ${km(-left)}", Modifier.weight(1f), weight = 600)
                    Label("${(progress * 100).toInt()}%", Modifier.padding(start = 8.dp), weight = 600)
                }
                Meter(progress, Amber, colors.heroTrack, 6.dp)
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        listOf(
            Triple("Add fuel", Glyph.Fuel, "new/fuel"),
            Triple("Add service", Glyph.Wrench, "new/service"),
            Triple("Reminders", Glyph.Bell, "reminders"),
            Triple("Details", Glyph.Info, "details"),
        ).forEach { (label, glyph, route) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { go(route) }.padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(colors.card), contentAlignment = Alignment.Center) { GlyphIcon(glyph) }
                Label(label, size = 14f, weight = 500, maxLines = 1)
            }
        }
    }
    SpendingPanel(data, onOpen = { go("insights") })
    Panel(padding = PaddingValues(horizontal = 18.dp, vertical = 2.dp)) {
        val next = items.firstOrNull { it.dueMillis != null }
        val last = data.fuel.maxByOrNull { it.dateMillis }
        if (next != null) {
            val (value, note) = daysLeftText(next.dueMillis!!)
            EntryRow(next.title, fullDate(next.dueMillis), value, note, Glyph.Bell) { go("reminders") }
            if (last != null) Divider()
        }
        if (last != null) {
            EntryRow(
                "Last fill-up", "${shortDate(last.dateMillis)}, ${quantity(last.litres)} ${data.vehicle.fuelUnit}", money(last.amount),
                last.mileageKmPerLitre?.let { "${oneDecimal(it)} ${data.vehicle.mileageUnit}" } ?: "No mileage yet", Glyph.Fuel,
            ) { go("fuel/${last.id}") }
        }
        if (next == null) {
            if (last != null) Divider()
            EntryRow("No dates coming up", "Add insurance, PUC or your own reminder", glyph = Glyph.Bell) { go("reminders") }
        }
    }
}

fun daysLeftText(millis: Long): Pair<String, String> {
    val days = daysUntil(millis)
    return when {
        days == 0 -> "Today" to "due"
        days == 1 -> "1 day" to "left"
        days > 1 -> "$days days" to "left"
        days == -1 -> "1 day" to "overdue"
        else -> "${-days} days" to "overdue"
    }
}

@Composable
private fun SpendingPanel(data: VehicleData, onOpen: () -> Unit) {
    val months = remember(data) { data.months(6) }
    var selected by rememberSaveable { mutableIntStateOf(5) }
    val month = months[selected]
    val previous = months.getOrNull(selected - 1)
    Panel(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp)) {
        // The badge drops below the amount when the two don't fit side by side.
        FlowRow(Modifier.fillMaxWidth().clickable(onClick = onOpen), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column {
                Label("Spent in ${month.month.longName()}", color = colors.muted)
                Figure(money(month.total), 34, Modifier.padding(top = 2.dp))
            }
            val diff = previous?.let { month.total - it.total }
            when {
                diff == null -> Pill("First month shown", colors.background, colors.ink, small = true)
                diff == 0.0 -> Pill("Same as ${previous.month.shortName()}", colors.chip, colors.ink, small = true)
                diff > 0 -> Pill("${money(diff)} more than ${previous.month.shortName()}", colors.chip, colors.ink, small = true)
                else -> Pill("${money(-diff)} less than ${previous.month.shortName()}", colors.good, colors.onGood, small = true)
            }
        }
        BarChart(
            months.map { Bar(it.month.shortName(), it.fuel, it.service, "${it.month.longName()}, ${money(it.total)}") },
            selected, { selected = it }, barArea = 114.dp, Modifier.padding(top = 10.dp), showEmpty = true,
        )
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Legend(colors.strong, "Fuel", money(month.fuel), size = 14f)
            Legend(Amber, "Service", money(month.service), size = 14f)
        }
    }
}

@Composable
private fun GettingStarted(data: VehicleData, hasPapers: Boolean, viewModel: GarageSyncViewModel, go: (String) -> Unit) {
    var settingService by rememberSaveable { mutableStateOf(false) }
    val vehicle = data.vehicle
    data class Step(val title: String, val note: String, val done: Boolean, val open: () -> Unit)
    val steps = listOf(
        Step("Vehicle added", listOf(vehicle.name, km(data.odometer)).joinToString(", "), true) { go("details") },
        Step("Log your first fill-up", "Starts your mileage", false) { go("new/fuel") },
        Step(
            "Set the next service", if (vehicle.hasNextService) nextServiceText(vehicle) else "Get a reminder before it is due", vehicle.hasNextService,
        ) { settingService = true },
        Step("Save your papers", "RC, insurance, PUC and licence", hasPapers) { go("vault") },
    )
    val done = steps.count { it.done }
    Hero(gap = 16.dp) {
        Column {
            Figure("Your ${vehicle.type.lowercase()} is ready", 32)
            Label("A few quick steps and GarageSync starts working for you.", Modifier.padding(top = 6.dp), size = 16f, color = colors.heroMuted)
        }
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(steps.size) { Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(if (it < done) Amber else colors.heroTrack)) }
            }
            Label("$done of ${steps.size} done", Modifier.padding(top = 8.dp), size = 14f, color = colors.heroMuted)
        }
    }
    Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
        steps.forEachIndexed { i, step ->
            if (i > 0) Divider()
            Row(
                Modifier.fillMaxWidth().clickable(onClick = step.open).heightIn(min = 68.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (step.done) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Amber), contentAlignment = Alignment.Center) {
                        GlyphIcon(Glyph.Check, size = 20, stroke = 2.4f, tint = Navy)
                    }
                } else {
                    Box(Modifier.size(34.dp).border(2.dp, colors.outline, CircleShape))
                }
                Column(Modifier.weight(1f)) {
                    Label(step.title, size = 16f, weight = 600)
                    Label(step.note, size = 14f, color = colors.muted)
                }
                if (!step.done) GlyphIcon(Glyph.ChevronRight, size = 22, stroke = 2f)
            }
        }
    }
    Panel {
        Row(Modifier.fillMaxWidth().height(92.dp).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            listOf(38, 58, 46, 70, 52, 88).forEach { Box(Modifier.size(30.dp, it.dp).clip(RoundedCornerShape(8.dp)).background(colors.line)) }
        }
        Spacer(Modifier.height(8.dp))
        Divider()
        Label("Your spending graph will show here", Modifier.padding(top = 12.dp), size = 16f, weight = 600)
        Label("It appears after your first entry.", size = 14f, color = colors.muted)
    }
    if (settingService) NextServiceDialog(data, viewModel) { settingService = false }
}

@Composable
fun NoVehicleScreen(viewModel: GarageSyncViewModel, go: (String) -> Unit) {
    var joining by rememberSaveable { mutableStateOf(false) }
    Page("GarageSync", isTab = true, trailing = { TextTap("Profile", { go("profile") }) }) {
        Hero(gap = 18.dp) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Amber), contentAlignment = Alignment.Center) {
                GlyphIcon(Glyph.Car, size = 34, stroke = 1.9f, tint = Navy)
            }
            Column {
                Figure("Add your first vehicle", 32)
                Label("Then log fuel and service, and keep its papers safe.", Modifier.padding(top = 6.dp), size = 16f, color = colors.heroMuted)
            }
            FilledButton("Add vehicle", { go("vehicle") })
        }
        OutlineButton("Join with an invite code", Glyph.Plus, { joining = true })
    }
    if (joining) JoinDialog(viewModel) { joining = false }
}
